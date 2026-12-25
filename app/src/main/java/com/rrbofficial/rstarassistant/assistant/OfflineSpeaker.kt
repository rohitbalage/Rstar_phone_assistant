package com.rrbofficial.rstarassistant.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class OfflineSpeaker(context: Context) : AutoCloseable {
    private var ready = false
    private var pending: String? = null
    private var closed = false
    private var tts: TextToSpeech? = null
    init {
        tts = TextToSpeech(context.applicationContext) { result ->
            if (!closed && result == TextToSpeech.SUCCESS) {
                val engine = tts
                val voice = engine?.voices?.firstOrNull { it.locale.language == Locale.ENGLISH.language && !it.isNetworkConnectionRequired }
                if (voice != null) { engine.voice = voice; ready = true; pending?.let { speak(it) } }
                pending = null
            }
        }
    }
    fun speak(text: String) {
        if (closed) return
        if (ready) tts?.speak(text.take(TextToSpeech.getMaxSpeechInputLength()), TextToSpeech.QUEUE_FLUSH, null, "rstar")
        else pending = text
    }
    override fun close() { closed = true; pending = null; tts?.stop(); tts?.shutdown(); tts = null }
}
