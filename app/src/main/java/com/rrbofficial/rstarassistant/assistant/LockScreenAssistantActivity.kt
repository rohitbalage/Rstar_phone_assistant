package com.rrbofficial.rstarassistant.assistant

import android.app.KeyguardManager
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.rrbofficial.rstarassistant.data.AssistantPreferences
import com.rrbofficial.rstarassistant.databinding.SessionAssistantBinding
import com.rrbofficial.rstarassistant.ui.applyRstarInsets

/** Shows only a limited panel above keyguard; Android owns authentication. */
class LockScreenAssistantActivity : AppCompatActivity() {
    private lateinit var binding: SessionAssistantBinding
    private var controller: AssistantCoordinator? = null
    private val manual get() = intent.getBooleanExtra("manual_panel", false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (manual) {
            if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) { finish(); return }
            setShowWhenLocked(false)
        } else {
            if (!AssistantPreferences(this).locked) { finish(); return }
            setShowWhenLocked(true); setTurnScreenOn(true)
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        binding = SessionAssistantBinding.inflate(layoutInflater)
        setContentView(binding.root); applyRstarInsets(binding.root)
    }
    override fun onStart() {
        super.onStart()
        if (!::binding.isInitialized || isFinishing) return
        controller = AssistantCoordinator(this, binding, { startActivity(it) }, { finish() }, {
            getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() { finish() }
                })
        }, !manual).also { it.start() }
    }
    override fun onStop() { controller?.close(); controller = null; super.onStop(); finish() }
}
