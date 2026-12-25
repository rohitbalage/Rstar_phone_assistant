package com.rrbofficial.rstarassistant.assistant

import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.rrbofficial.rstarassistant.data.AssistantPreferences
import com.rrbofficial.rstarassistant.hotword.HotwordListeningService

/** One mic owner at a time; the default VoiceInteractionService shows the real floating panel. */
object AssistantBridge {
    var voiceService: RstarVoiceInteractionService? = null
    var standby: HotwordListeningService? = null
    private val owners = mutableSetOf<Any>()
    private val handler = Handler(Looper.getMainLooper())
    private var waking = false
    private var wakeEpoch = 0

    fun canListen() = owners.isEmpty() && !waking

    fun acquire(owner: Any) {
        if (owner in owners) return
        owners.add(owner)
        waking = false; wakeEpoch++
        standby?.pause()
    }

    fun release(owner: Any) {
        if (owners.remove(owner) && canListen()) {
            handler.postDelayed({ if (canListen()) standby?.arm() }, 450)
        }
    }

    fun wake(context: Context) {
        if (!canListen()) return
        waking = true
        val epoch = ++wakeEpoch
        val app = context.applicationContext
        standby?.notifyStatus("Hey Rstar detected · opening assistant")
        Log.i("RstarWake", "Wake phrase accepted")
        attempt(app, epoch, 0)
        handler.postDelayed({
            if (waking && epoch == wakeEpoch) wakeFailed("Assistant panel did not open. Tap Open panel in the notification.")
        }, 7000)
    }

    private fun attempt(context: Context, epoch: Int, tries: Int) {
        if (!waking || epoch != wakeEpoch || owners.isNotEmpty()) return
        val service = voiceService
        if (service == null) {
            // An active role may be reported before Android calls onReady().
            if (tries < 8) handler.postDelayed({ attempt(context, epoch, tries + 1) }, 250)
            else wakeFailed("Default assistant service is not ready. Tap Open panel in the notification.")
            return
        }
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val locked = keyguard.isKeyguardLocked || keyguard.isDeviceLocked
        if (locked && !AssistantPreferences(context).locked) {
            wakeFailed("Wake detected. Unlock or enable limited lock-screen mode.")
            return
        }
        try {
            if (locked) {
                if (!service.launchLockedPanel()) wakeFailed("Lock-screen panel unavailable on this device.")
            } else {
                service.showSession(Bundle().apply { putString("source", "wake") }, 0)
            }
        } catch (e: Exception) {
            Log.w("RstarWake", "Session launch failed: " + e.javaClass.simpleName)
            wakeFailed("Android blocked the assistant panel. Tap Open panel in the notification.")
        }
    }

    fun wakeFailed(message: String) {
        if (!waking) return
        waking = false; wakeEpoch++
        standby?.notifyStatus(message)
        // Keep the failure visible briefly, then safely restore standby.
        handler.postDelayed({ if (canListen()) standby?.arm() }, 3500)
    }
}
