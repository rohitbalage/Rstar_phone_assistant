package com.rrbofficial.rstarassistant.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.rrbofficial.rstarassistant.camera.GestureCameraController
import com.rrbofficial.rstarassistant.databinding.ActivityGestureTestBinding
import com.rrbofficial.rstarassistant.gesture.GestureStabilizer
import com.rrbofficial.rstarassistant.gesture.GestureType

class GestureTestActivity : AppCompatActivity() {
    private lateinit var b: ActivityGestureTestBinding
    private var camera: GestureCameraController? = null
    private val stabilizer = GestureStabilizer()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) startCamera() else b.testStatus.text = "Camera permission denied." }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(); b = ActivityGestureTestBinding.inflate(layoutInflater)
        setContentView(b.root); applyRstarInsets(b.root)
        b.toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
        b.toolbar.setNavigationOnClickListener { finish() }
        b.testStatus.text = "Show a hand to see live joint tracking and fast recognition. No actions are executed here."
        b.startButton.setOnClickListener {
            if (camera != null) { stopCamera(); b.testStatus.text = "Camera stopped." }
            else if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
            else permission.launch(Manifest.permission.CAMERA)
        }
        b.gestureGuide.text = GestureType.entries.joinToString(" · ") { it.title }
    }
    private fun startCamera() {
        if (camera != null || isFinishing) return
        stabilizer.reset(); b.startButton.text = "Stop camera"
        camera = GestureCameraController(this, this, b.preview, { p, now ->
            b.testStatus.text = p.type?.let { it.title + " · " + (p.score * 100).toInt() + "%" } ?: "No supported gesture"
            stabilizer.update(p, now)?.let { b.stableResult.text = "Action-ready match: " + it.title }
        }, { message -> stopCamera(); b.testStatus.text = message }).also { it.start() }
    }
    private fun stopCamera() { camera?.close(); camera = null; b.startButton.text = "Start camera" }
    override fun onPause() { stopCamera(); super.onPause() }
}
