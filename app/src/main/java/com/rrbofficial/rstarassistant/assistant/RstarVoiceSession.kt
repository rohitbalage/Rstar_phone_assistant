package com.rrbofficial.rstarassistant.assistant

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.service.voice.VoiceInteractionSession
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import com.rrbofficial.rstarassistant.R
import com.rrbofficial.rstarassistant.databinding.SessionAssistantBinding
import com.rrbofficial.rstarassistant.data.AssistantPreferences
import com.rrbofficial.rstarassistant.ui.applyRstarInsets

class RstarVoiceSession(context: Context) : VoiceInteractionSession(context) {
    private var binding: SessionAssistantBinding? = null
    private var controller: AssistantCoordinator? = null
    override fun onCreateContentView(): View {
        val b = SessionAssistantBinding.inflate(LayoutInflater.from(ContextThemeWrapper(context, R.style.Theme_RstarAssistant)))
        binding = b
        applyRstarInsets(b.root)
        return b.root
    }
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Log.i("RstarWake", "Assistant session shown")
        controller?.close(); controller = null
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked || keyguard.isDeviceLocked) {
            if (AssistantPreferences(context).locked) runCatching {
                startAssistantActivity(Intent(context, LockScreenAssistantActivity::class.java))
            }
            hide()
            return
        }
        binding?.let { b ->
            controller = AssistantCoordinator(context, b, { startAssistantActivity(it) }, { hide() },
                { hide() }, false).also { it.start(forceBoth = args?.getString("source") == "wake") }
        }
    }
    override fun onHide() { controller?.close(); controller = null; super.onHide() }
    override fun onDestroy() { controller?.close(); controller = null; binding = null; super.onDestroy() }
}
