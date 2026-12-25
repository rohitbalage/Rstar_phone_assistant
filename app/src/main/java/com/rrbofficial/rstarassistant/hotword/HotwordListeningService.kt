package com.rrbofficial.rstarassistant.hotword

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.service.voice.VoiceInteractionService
import androidx.core.content.ContextCompat
import com.rrbofficial.rstarassistant.MainActivity
import com.rrbofficial.rstarassistant.R
import com.rrbofficial.rstarassistant.assistant.AssistantBridge
import com.rrbofficial.rstarassistant.assistant.LockScreenAssistantActivity
import com.rrbofficial.rstarassistant.assistant.RstarVoiceInteractionService

class HotwordListeningService : Service() {
    private var listening = false
    private var started = false
    private var terminalError: String? = null

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { stopSelf(); return START_NOT_STICKY }
        if (started) return START_NOT_STICKY
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Wake-word standby", NotificationManager.IMPORTANCE_LOW))
        try {
            startForeground(ID, notification("Starting offline standby"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (_: Exception) {
            fail("Android blocked microphone standby. Open Rstar and grant microphone access.")
            return START_NOT_STICKY
        }
        started = true; running = true
        if (!isAssistant()) {
            fail("Select Rstar as the default assistant first.")
            return START_NOT_STICKY
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            fail("Microphone permission required.")
            return START_NOT_STICKY
        }
        AssistantBridge.standby = this
        if (AssistantBridge.canListen()) arm() else notifyStatus("Paused during assistant activity")
        return START_NOT_STICKY
    }

    private fun isAssistant() = runCatching {
        VoiceInteractionService.isActiveService(this, ComponentName(this, RstarVoiceInteractionService::class.java))
    }.getOrDefault(false)

    fun arm() {
        if (!started || listening || !AssistantBridge.canListen()) return
        if (!isAssistant()) { fail("Rstar is no longer the default assistant."); return }
        listening = true
        HotwordEngine.start(this, true, ::notifyStatus, {
            listening = false
            // The audio worker has already released the microphone before reporting the phrase.
            AssistantBridge.wake(this)
        }, {
            listening = false
            fail(it)
        })
    }

    fun pause() {
        if (listening) { listening = false; HotwordEngine.stop() }
        if (started) notifyStatus("Paused during assistant activity")
    }

    private fun fail(message: String) {
        terminalError = message
        notifyStatus(message)
        stopSelf()
    }

    private fun notification(message: String): Notification {
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val panel = PendingIntent.getActivity(this, 3,
            Intent(this, LockScreenAssistantActivity::class.java).putExtra("manual_panel", true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 2, Intent(this, javaClass).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_rstar_gesture)
            .setContentTitle("Rstar Assistant").setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message)).setContentIntent(open)
            .setOnlyAlertOnce(true).setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Open panel", panel).build())
            .addAction(Notification.Action.Builder(null, "Stop listening", stop).build()).build()
    }

    fun notifyStatus(message: String) {
        status = message
        if (started) runCatching { getSystemService(NotificationManager::class.java).notify(ID, notification(message)) }
    }

    override fun onDestroy() {
        pause(); started = false; running = false
        status = terminalError ?: "Standby off"
        if (AssistantBridge.standby === this) AssistantBridge.standby = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "rstar_wake"
        private const val ID = 311
        const val STOP = "com.rrbofficial.rstarassistant.STOP_WAKE"
        var running = false; private set
        var status = "Standby off"; private set
    }
}
