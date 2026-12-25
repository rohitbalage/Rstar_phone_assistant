package com.rrbofficial.rstarassistant.hotword

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import android.util.Log
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

object WakePhraseMatcher {
    // The small English model already knows these component words.
    val grammarPhrases = listOf("hey r star", "hey are star", "hey our star", "hey ah star")
    // Recognize competing phrases without activating on them. The grammar is not
    // limited to only positive phrases, which can otherwise force false matches.
    val recognizerGrammar = grammarPhrases + listOf(
        "hey rock star", "hey a star", "hey all star", "hey google", "hey siri",
        "hey alexa", "hey star", "hey there", "hey how are you", "hello", "[unk]"
    )
    fun matches(text: String): Boolean {
        val normalized = text.lowercase(java.util.Locale.ROOT).trim()
            .replace(Regex("[.,!?]+$"), "")
            .replace(Regex("\\s+"), " ")
        return normalized in grammarPhrases || normalized in setOf("hey rstar", "hey r-star")
    }
}

/** A finalized exact phrase or two successive complete partial hypotheses. */
class WakePhraseGate {
    private var complete = 0
    private var accepted = false
    fun update(text: String, final: Boolean): Boolean {
        if (accepted) return false
        if (!WakePhraseMatcher.matches(text)) { complete = 0; return false }
        complete++
        if (final || complete >= 2) { accepted = true; return true }
        return false
    }
}
/** Shared serialized mic engine. Vosk receives PCM in memory; no audio file is created. */
object HotwordEngine {
    private const val RATE = 16000
    private const val MODEL = "vosk-model-small-en-us-0.15"
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val generation = AtomicInteger()
    private val lock = Any()
    private var recorder: AudioRecord? = null
    private var model: Model? = null
    fun stop() {
        generation.incrementAndGet()
        synchronized(lock) { runCatching { recorder?.stop() } }
    }
    private fun ensureModel(context: Context): Model {
        model?.let { return it }
        val dst = File(context.noBackupFilesDir, MODEL)
        if (!File(dst, "am/final.mdl").isFile || !File(dst, "conf/model.conf").isFile) {
            dst.deleteRecursively()
            val tmp = File(context.noBackupFilesDir, MODEL + ".tmp")
            tmp.deleteRecursively(); check(tmp.mkdirs())
            ZipInputStream(context.assets.open(MODEL + ".zip")).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val path = e.name.removePrefix(MODEL + "/")
                    if (e.name.startsWith(MODEL + "/") && path.isNotEmpty()) {
                        val out = File(tmp, path)
                        check(out.canonicalPath.startsWith(tmp.canonicalPath + File.separator))
                        if (e.isDirectory) out.mkdirs()
                        else { out.parentFile?.mkdirs(); out.outputStream().use { zip.copyTo(it) } }
                    }
                    zip.closeEntry()
                }
            }
            check(File(tmp, "am/final.mdl").isFile && File(tmp, "conf/model.conf").isFile)
            check(tmp.renameTo(dst))
        }
        return Model(dst.absolutePath).also { model = it }
    }
    @SuppressLint("MissingPermission")
    fun start(
        context: Context, wake: Boolean, status: (String) -> Unit,
        result: (String) -> Unit, error: (String) -> Unit
    ) {
        stop()
        val id = generation.get()
        fun active() = generation.get() == id
        fun post(block: () -> Unit) { main.post { if (active()) block() } }
        worker.execute {
            var audio: AudioRecord? = null
            var recognizer: Recognizer? = null
            var answer: String? = null
            var failure: String? = null
            try {
                if (!active()) return@execute
                post { status("Preparing offline speech model…") }
                val m = ensureModel(context.applicationContext)
                if (!active()) return@execute
                val rec = if (wake) {
                    val grammar = JSONArray(WakePhraseMatcher.recognizerGrammar).toString()
                    Recognizer(m, RATE.toFloat(), grammar)
                } else Recognizer(m, RATE.toFloat())
                recognizer = rec
                // Do not apply the old per-word confidence threshold to a complete wake phrase.
                rec.setWords(!wake)
                val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                check(min > 0)
                synchronized(lock) {
                    if (!active()) return@execute
                    // Some OEMs reject VOICE_RECOGNITION. Try the standard mic input if needed.
                    for (source in listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)) {
                        var candidate: AudioRecord? = null
                        try {
                            candidate = AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO,
                                AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 8192))
                            check(candidate.state == AudioRecord.STATE_INITIALIZED)
                            candidate.startRecording()
                            check(candidate.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                            audio = candidate
                            recorder = candidate
                            break
                        } catch (_: Exception) {
                            runCatching { candidate?.stop() }
                            runCatching { candidate?.release() }
                        }
                    }
                }
                val ar = checkNotNull(audio) { "Microphone could not be started" }
                val ready = if (wake) "Listening for Hey Rstar" else "Listening… ask your question"
                Log.i("RstarWake", if (wake) "Standby microphone started" else "Question microphone started")
                post { status(ready) }
                val deadline = if (wake) Long.MAX_VALUE else SystemClock.elapsedRealtime() + 25000
                val buffer = ShortArray(1024)
                val gate = WakePhraseGate()
                var silenced = false
                var lastCheck = 0L
                while (active() && SystemClock.elapsedRealtime() < deadline) {
                    val n = ar.read(buffer, 0, buffer.size)
                    if (!active()) break
                    if (n < 0) throw IllegalStateException("Microphone read failed")
                    if (n == 0) continue
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastCheck >= 1000L) {
                        lastCheck = now
                        val muted = runCatching { ar.activeRecordingConfiguration?.isClientSilenced == true }.getOrDefault(false)
                        if (muted != silenced) {
                            silenced = muted
                            post { status(if (muted) "Microphone silenced by Android; close other recording apps." else ready) }
                        }
                    }
                    val final = rec.acceptWaveForm(buffer, n)
                    if (wake) {
                        val json = JSONObject(if (final) rec.result else rec.partialResult)
                        val phrase = json.optString(if (final) "text" else "partial")
                        if (!silenced && gate.update(phrase, final)) {
                            answer = "Hey Rstar"
                            break
                        }
                    } else if (final) {
                        val spoken = JSONObject(rec.result).optString("text").trim()
                        if (spoken.isNotEmpty()) { answer = spoken; break }
                    }
                }
                if (active() && answer == null && !wake) {
                    answer = JSONObject(rec.finalResult).optString("text").trim().takeIf { it.isNotEmpty() }
                    if (answer == null) failure = "No speech recognized. Show a gesture or tap Voice to retry."
                }
            } catch (e: Throwable) {
                Log.w("RstarWake", "Speech engine error: " + e.javaClass.simpleName)
                if (active()) failure = "Offline speech unavailable. Check model and microphone access."
            } finally {
                synchronized(lock) {
                    if (recorder === audio) recorder = null
                    runCatching { audio?.stop() }
                    runCatching { audio?.release() }
                }
                runCatching { recognizer?.close() }
            }
            // Release the microphone first, then open the session or hand off to voice recognition.
            answer?.let { spoken -> post { result(spoken) } }
                ?: failure?.let { message -> post { error(message) } }
        }
    }
}
