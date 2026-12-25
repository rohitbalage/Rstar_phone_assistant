package com.rrbofficial.rstarassistant.gesture

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer

class GestureRecognizerEngine(context: Context) : AutoCloseable {
    private val recognizer = GestureRecognizer.createFromOptions(context,
        GestureRecognizer.GestureRecognizerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("gesture_recognizer.task").build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumHands(1)
            .setMinHandDetectionConfidence(.5f)
            .setMinHandPresenceConfidence(.5f)
            .setMinTrackingConfidence(.5f)
            .build())
    fun predict(bitmap: Bitmap, time: Long): GesturePrediction {
        val image = BitmapImageBuilder(bitmap).build()
        try {
            val result = recognizer.recognizeForVideo(image, time)
            val top = result.gestures()
                .firstOrNull()?.maxByOrNull { it.score() }
            val points = result.landmarks().firstOrNull()?.map { HandPoint(it.x(), it.y()) }.orEmpty()
            return GesturePrediction(top?.categoryName()?.let(GestureType::fromModel), top?.score() ?: 0f, points)
        } finally { image.close() }
    }
    override fun close() = recognizer.close()
}
