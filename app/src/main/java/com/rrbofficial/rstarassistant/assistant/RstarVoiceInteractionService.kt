package com.rrbofficial.rstarassistant.assistant

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.util.Log
import com.rrbofficial.rstarassistant.data.AssistantPreferences
import com.rrbofficial.rstarassistant.hotword.HotwordListeningService

class RstarVoiceInteractionService : VoiceInteractionService() {
    private var destroyed = false

    override fun onReady() {
        super.onReady()
        if (destroyed) return
        setDisabledShowContext(VoiceInteractionSession.SHOW_WITH_ASSIST or VoiceInteractionSession.SHOW_WITH_SCREENSHOT)
        AssistantBridge.voiceService = this
        Log.i("RstarWake", "Default assistant service ready")
    }

    override fun onShowSessionFailed(args: Bundle) {
        super.onShowSessionFailed(args)
        AssistantBridge.wakeFailed("Android could not show the assistant panel. Tap Open panel in the notification.")
    }

    override fun onLaunchVoiceAssistFromKeyguard() { launchLockedPanel() }

    internal fun launchLockedPanel(): Boolean {
        if (destroyed || !AssistantPreferences(this).locked) return false
        return runCatching {
            startActivity(Intent(this, LockScreenAssistantActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }.isSuccess
    }

    override fun onShutdown() {
        if (AssistantBridge.voiceService === this) AssistantBridge.voiceService = null
        stopService(Intent(this, HotwordListeningService::class.java))
        super.onShutdown()
    }

    override fun onDestroy() {
        destroyed = true
        if (AssistantBridge.voiceService === this) AssistantBridge.voiceService = null
        super.onDestroy()
    }
}
