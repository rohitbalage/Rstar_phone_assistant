package com.rrbofficial.rstarassistant.assistant

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.rrbofficial.rstarassistant.action.*
import com.rrbofficial.rstarassistant.camera.GestureCameraController
import com.rrbofficial.rstarassistant.data.*
import com.rrbofficial.rstarassistant.databinding.SessionAssistantBinding
import com.rrbofficial.rstarassistant.gesture.GestureStabilizer
import com.rrbofficial.rstarassistant.hotword.HotwordEngine
import com.rrbofficial.rstarassistant.hotword.WakePhraseMatcher
import com.rrbofficial.rstarassistant.llm.LlmGateway
import com.rrbofficial.rstarassistant.ui.AssistantChatActivity
import com.rrbofficial.rstarassistant.ui.LocalDeviceAnswers
import kotlinx.coroutines.*

/** All entry points share this bounded, visible session. LLM text never executes actions. */
class AssistantCoordinator(
    private val context: Context, private val b: SessionAssistantBinding,
    private val launch: (Intent) -> Unit, private val closePanel: () -> Unit,
    private val requestUnlock: () -> Unit, private val allowLocked: Boolean
) : AutoCloseable, LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = AssistantPreferences(context)
    private val mappings = GestureRepository(context)
    private val stabilizer = GestureStabilizer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var camera: GestureCameraController? = null
    private var listening = false
    private var active = false
    private var working = false
    private var actionPending = false
    private var question = ""
    private var speaker: OfflineSpeaker? = null
    private val timeout = Runnable { if (active && !working) closePanel() }
    private fun scheduleClose(ms: Long) { handler.removeCallbacks(timeout); handler.postDelayed(timeout, ms) }
    private val guard = object : Runnable {
        override fun run() {
            if (!active) return
            if (!canInteract() || !context.getSystemService(android.os.PowerManager::class.java).isInteractive) {
                closePanel(); return
            }
            handler.postDelayed(this, 350)
        }
    }
    private fun locked() = context.getSystemService(KeyguardManager::class.java).let { it.isKeyguardLocked || it.isDeviceLocked }
    private fun canInteract() = active && (!locked() || (allowLocked && prefs.locked))
    private fun status(text: String) { b.sessionStatus.text = text }
    private fun has(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    fun start(forceBoth: Boolean = false) {
        active = true
        registry.currentState = Lifecycle.State.RESUMED
        AssistantBridge.acquire(this)
        b.closeSessionButton.setOnClickListener { closePanel() }
        b.unlockButton.setOnClickListener { requestUnlock() }
        b.gestureButton.setOnClickListener { if (!working && !actionPending) { stopInputs(); begin(ActivationMode.GESTURE) } }
        b.voiceButton.setOnClickListener { if (!working && !actionPending) { stopInputs(); begin(ActivationMode.VOICE) } }
        b.askAiButton.setOnClickListener {
            if (locked()) { requestUnlock(); return@setOnClickListener }
            if (actionPending || working) return@setOnClickListener
            stopInputs()
            runCatching { launch(Intent(context, AssistantChatActivity::class.java).putExtra("question", question)); closePanel() }
                .onFailure { status("Open Rstar from the launcher.") }
        }
        b.sendVoiceButton.setOnClickListener { if (question.isNotBlank()) ask(question) }
        b.recordButton.setOnClickListener {
            b.recordButton.visibility = View.GONE
            if (locked() || !has(Manifest.permission.RECORD_AUDIO) || (android.os.Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS))) { status("Unlock and grant microphone and notification permissions first."); return@setOnClickListener }
            stopInputs()
            try { ContextCompat.startForegroundService(context, Intent(context, AudioRecordingService::class.java))
                status("Recording requested. Use the recording notification to stop and save."); closePanel()
            } catch (_: Exception) { status("Recording blocked. Open Rstar and retry.") }
        }
        b.recordButton.visibility = View.GONE
        b.sendVoiceButton.visibility = View.GONE
        b.unlockButton.visibility = if (locked()) View.VISIBLE else View.GONE
        b.askAiButton.visibility = if (locked()) View.GONE else View.VISIBLE
        b.voiceButton.visibility = if (locked()) View.GONE else View.VISIBLE
        b.preview.visibility = View.GONE
        b.answerText.text = ""
        if (!canInteract()) { status("Unlock to use Rstar Assistant."); return }
        handler.postDelayed(guard, 1500)
        begin(if (locked()) ActivationMode.GESTURE else if (forceBoth) ActivationMode.BOTH else prefs.mode)
    }
    private fun begin(mode: ActivationMode) {
        if (!canInteract()) { status("Unlock to continue."); return }
        speaker?.close(); speaker = null
        question = ""
        b.answerText.text = ""
        b.sendVoiceButton.visibility = View.GONE
        b.recordButton.visibility = View.GONE
        b.gestureResult.text = if (mode == ActivationMode.VOICE) "Voice mode" else "Show your hand"
        scheduleClose(35000)
        if (mode != ActivationMode.VOICE) {
            if (!has(Manifest.permission.CAMERA)) status("Grant camera permission in Assistant settings.")
            else {
                stabilizer.reset()
                b.preview.visibility = View.VISIBLE
                status("Show a mapped hand gesture or ask a question.")
                camera = GestureCameraController(context, this, b.preview, { p, now ->
                    if (!canInteract()) { closePanel(); return@GestureCameraController }
                    if (actionPending || working) return@GestureCameraController
                    b.gestureResult.text = p.type?.let { it.title + " · " + (p.score * 100).toInt() + "%" } ?: "Show your hand"
                    stabilizer.update(p, now)?.let { g ->
                        val binding = mappings.get(g)
                        if (binding.action == ActionType.NONE) status(g.title + ": no action mapped.")
                        else { actionPending = true; stopInputs(); execute(binding) }
                    }
                }, { message -> camera?.close(); camera = null; b.preview.visibility = View.GONE; status(message) }).also { it.start() }
            }
        }
        if (mode != ActivationMode.GESTURE && !locked()) startVoice()
    }
    private fun startVoice() {
        if (AudioRecordingService.running) { status("Stop the current recording before asking a voice question."); return }
        if (!has(Manifest.permission.RECORD_AUDIO)) { status("Grant microphone permission in Assistant settings."); return }
        speaker?.close(); speaker = null
        listening = true
        HotwordEngine.start(context, false, { if (active) status(it) }, { text ->
            if (!active || locked() || actionPending) { stopInputs(); return@start }
            listening = false
            // Do not send the wake phrase itself as a question if the user repeats it.
            if (WakePhraseMatcher.matches(text)) { startVoice(); return@start }
            stopInputs(); question = text; b.answerText.text = "You: " + text
            val local = LocalDeviceAnswers(context).answer(text)
            if (local != null) showAnswer(local)
            else if (prefs.autoSend) ask(text)
            else { status("Review your question before sending to the selected AI provider."); b.sendVoiceButton.visibility = View.VISIBLE; scheduleClose(60000) }
        }, { message -> listening = false; if (active) status(message) })
    }
    private fun ask(text: String) {
        if (!active || working || actionPending || locked()) { if (locked()) requestUnlock(); return }
        stopInputs(); b.sendVoiceButton.visibility = View.GONE
        val config = try { val store = AiCredentialStore(context); store.config(store.selectedProvider()) }
        catch (_: Exception) { status("Configure an AI provider and key, then try again."); scheduleClose(15000); return }
        working = true; status("Asking " + config.provider.displayName + "…")
        scope.launch {
            try {
                val answer = LlmGateway().ask(config, text, null)
                if (active && !locked()) showAnswer(answer) else closePanel()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (active) { status("AI request failed. Check your key, model, network and quota."); scheduleClose(20000) } }
            finally { working = false }
        }
    }
    private fun showAnswer(answer: String) {
        if (locked() || !active) return
        b.answerText.text = answer; status("Answer ready")
        scheduleClose(90000)
        if (prefs.speak) { speaker?.close(); speaker = OfflineSpeaker(context).also { it.speak(answer) } }
    }
    private fun execute(binding: GestureBinding) {
        if (!canInteract()) return
        val isLocked = locked()
        if (ActionPolicy.requiresUnlock(binding.action, isLocked)) {
            status("Unlock your phone, then repeat the gesture."); requestUnlock(); return
        }
        // App/ringer/volume actions execute at once. Only camera-related actions
        // need a short opportunity for CameraX to release its hardware.
        val cameraAction = binding.action in setOf(
            ActionType.OPEN_CAMERA, ActionType.FLASHLIGHT_ON, ActionType.FLASHLIGHT_OFF
        )
        val runAction = Runnable {
            if (!canInteract()) return@Runnable
            when (val result = ActionExecutor(context).execute(binding, locked())) {
                is ActionResult.Message -> {
                    status(result.text)
                    scheduleClose(2200)
                }
                is ActionResult.Launch -> {
                    runCatching { launch(result.intent); closePanel() }.onFailure {
                        status("Could not open this app or system control.")
                        scheduleClose(2500)
                    }
                }
                ActionResult.Unlock -> requestUnlock()
                ActionResult.ConfirmRecording -> {
                    status("Confirm recording. Audio is saved locally in Music/Rstar Assistant.")
                    b.recordButton.visibility = View.VISIBLE
                    scheduleClose(20000)
                }
            }
        }
        if (cameraAction) handler.postDelayed(runAction, 200) else runAction.run()
    }
    private fun stopInputs() {
        handler.removeCallbacks(timeout)
        camera?.close(); camera = null
        b.preview.visibility = View.GONE
        if (listening) { listening = false; HotwordEngine.stop() }
    }
    override fun close() {
        if (!active) return
        active = false
        handler.removeCallbacksAndMessages(null)
        stopInputs(); speaker?.close(); speaker = null
        scope.cancel(); registry.currentState = Lifecycle.State.DESTROYED
        question = ""; b.answerText.text = ""
        AssistantBridge.release(this)
    }
}
