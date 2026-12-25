package com.rrbofficial.rstarassistant.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.LifecycleOwner
import com.rrbofficial.rstarassistant.gesture.GesturePrediction
import com.rrbofficial.rstarassistant.gesture.GestureRecognizerEngine
import java.util.concurrent.Executors

/**
 * A CameraX analysis frame and Preview share one viewport. Map the rotated
 * MediaPipe image landmarks through CameraX's transform, including front-camera
 * mirroring and preview crop. The Drawable is a visual-only overlay.
 */
@android.annotation.SuppressLint("UnsafeOptInUsageError")
class GestureCameraController(
    private val context: Context, private val owner: LifecycleOwner,
    private val view: PreviewView, private val prediction: (GesturePrediction, Long) -> Unit,
    private val error: (String) -> Unit
) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = ContextCompat.getMainExecutor(context)
    private val hand = HandSkeletonDrawable(context.resources.displayMetrics.density)
    @Volatile private var closed = false
    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var analysis: ImageAnalysis? = null
    private var engine: GestureRecognizerEngine? = null
    private var last = 0L

    fun start() {
        view.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        view.overlay.add(hand)
        worker.execute {
            try {
                engine = GestureRecognizerEngine(context.applicationContext)
                main.execute {
                    if (!closed) view.doOnLayout { if (!closed) bind() }
                }
            } catch (_: Throwable) {
                main.execute { if (!closed) error("Gesture model could not load.") }
            }
        }
    }

    private fun bind() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (closed) return@addListener
            try {
                val p = future.get(); provider = p
                val selector = if (p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA))
                    CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                val pv = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val an = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                preview = pv; analysis = an

                val transformFactory = ImageProxyTransformFactory().apply {
                    setUsingRotationDegrees(true)
                    setUsingCropRect(false)
                }
                an.setAnalyzer(worker) { proxy ->
                    var raw: Bitmap? = null
                    var rotated: Bitmap? = null
                    try {
                        val now = SystemClock.elapsedRealtime()
                        if (!closed && now - last >= 65) {
                            last = now
                            val source = transformFactory.getOutputTransform(proxy)
                            val original = proxy.toBitmap()
                            raw = original
                            val angle = proxy.imageInfo.rotationDegrees
                            val input = if (angle == 0) original else Bitmap.createBitmap(
                                original, 0, 0, original.width, original.height,
                                Matrix().apply { postRotate(angle.toFloat()) }, true
                            )
                            rotated = input
                            val result = engine?.predict(input, now)
                            if (result != null) {
                                val points = FloatArray(result.landmarks.size * 2)
                                result.landmarks.forEachIndexed { index, point ->
                                    points[index * 2] = point.x * input.width
                                    points[index * 2 + 1] = point.y * input.height
                                }
                                main.execute {
                                    if (closed) return@execute
                                    hand.setBounds(0, 0, view.width, view.height)
                                    val target = view.outputTransform
                                    if (target != null && points.size == 42) {
                                        try {
                                            CoordinateTransform(source, target).mapPoints(points)
                                            hand.update(points)
                                        } catch (_: Exception) { hand.update(FloatArray(0)) }
                                    } else hand.update(FloatArray(0))
                                    prediction(result, now)
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        main.execute { if (!closed) error("Camera analysis failed. Check availability and restart.") }
                    } finally {
                        if (rotated != null && rotated !== raw) rotated.recycle()
                        raw?.recycle()
                        proxy.close()
                    }
                }
                val viewport = view.viewPort ?: throw IllegalStateException("Camera preview has no viewport.")
                val group = UseCaseGroup.Builder().setViewPort(viewport)
                    .addUseCase(pv).addUseCase(an).build()
                p.bindToLifecycle(owner, selector, group)
            } catch (_: Exception) {
                if (!closed) error("Camera unavailable or permission denied.")
            }
        }, main)
    }

    override fun close() {
        if (closed) return
        closed = true
        hand.update(FloatArray(0))
        view.overlay.remove(hand)
        analysis?.clearAnalyzer()
        val useCases = listOfNotNull(preview, analysis).toTypedArray()
        if (useCases.isNotEmpty()) provider?.unbind(*useCases)
        worker.execute { runCatching { engine?.close() }; engine = null }
        worker.shutdown()
    }
}

/** The standard 21-point MediaPipe hand topology, drawn in Rstar green. */
private class HandSkeletonDrawable(private val density: Float) : Drawable() {
    private var points = FloatArray(0)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val edges = intArrayOf(
        0,1, 1,2, 2,3, 3,4,
        0,5, 5,6, 6,7, 7,8,
        5,9, 9,10, 10,11, 11,12,
        9,13, 13,14, 14,15, 15,16,
        13,17, 0,17, 17,18, 18,19, 19,20
    )
    fun update(value: FloatArray) { points = value; invalidateSelf() }
    override fun draw(canvas: Canvas) {
        if (points.size != 42 || points.any { !it.isFinite() }) return
        val save = canvas.save()
        canvas.clipRect(bounds)
        fun drawEdges() {
            for (i in edges.indices step 2) {
                val a = edges[i] * 2; val b = edges[i+1] * 2
                canvas.drawLine(points[a], points[a+1], points[b], points[b+1], paint)
            }
        }
        paint.color = 0xBB000000.toInt()
        paint.strokeWidth = 4.2f * density
        drawEdges()
        paint.color = Color.rgb(26, 218, 58)
        paint.strokeWidth = 2.1f * density
        drawEdges()
        for (i in points.indices step 2) {
            paint.color = 0xCC000000.toInt()
            canvas.drawCircle(points[i], points[i+1], 3.7f * density, paint)
            paint.color = Color.rgb(26, 218, 58)
            canvas.drawCircle(points[i], points[i+1], 2.6f * density, paint)
        }
        canvas.restoreToCount(save)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
