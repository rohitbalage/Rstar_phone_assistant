package com.rrbofficial.rstarassistant.action

import android.app.*
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import com.rrbofficial.rstarassistant.R
import com.rrbofficial.rstarassistant.assistant.AssistantBridge
import java.text.SimpleDateFormat
import java.util.*

/** Explicitly confirmed visible recording, bounded to 30 minutes. Saved to shared Music. */
class AudioRecordingService : Service() {
    private var recorder: MediaRecorder? = null
    private var uri: Uri? = null
    private var fd: ParcelFileDescriptor? = null
    private var recording = false
    private val timer = Handler(Looper.getMainLooper())
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == STOP) { stopSelf(); return START_NOT_STICKY }
        if (recording) return START_NOT_STICKY
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("rstar_record", "Audio recording", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 9, Intent(this, javaClass).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "rstar_record").setSmallIcon(R.drawable.ic_rstar_gesture)
            .setContentTitle("Rstar is recording audio").setContentText("Tap Stop to save in Music/Rstar Assistant")
            .setOngoing(true).addAction(Notification.Action.Builder(null, "Stop and save", stop).build()).build()
        try {
            startForeground(312, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            AssistantBridge.acquire(this)
            val name = "Rstar_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".m4a"
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, name); put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Rstar Assistant"); put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val dest = contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: error("Storage unavailable")
            uri = dest
            val file = contentResolver.openFileDescriptor(dest, "w") ?: error("Storage unavailable")
            fd = file
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            recorder = r
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); r.setAudioSamplingRate(44100)
            r.setOutputFile(file.fileDescriptor); r.prepare(); r.start(); recording = true; running = true
            timer.postDelayed({ stopSelf() }, 30 * 60 * 1000L)
        } catch (_: Exception) { stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        val saved = recording && runCatching { recorder?.stop() }.isSuccess
        runCatching { recorder?.release() }; runCatching { fd?.close() }; running = false
        uri?.let { u -> runCatching {
            if (saved) contentResolver.update(u, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            else contentResolver.delete(u, null, null)
        } }
        AssistantBridge.release(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    companion object { var running = false; private set; const val STOP = "com.rrbofficial.rstarassistant.STOP_RECORD" }
}
