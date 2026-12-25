package com.rrbofficial.rstarassistant

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rrbofficial.rstarassistant.assistant.LockScreenAssistantActivity
import com.rrbofficial.rstarassistant.assistant.RstarVoiceInteractionService
import com.rrbofficial.rstarassistant.databinding.ActivityMainBinding
import com.rrbofficial.rstarassistant.hotword.HotwordListeningService
import com.rrbofficial.rstarassistant.ui.AiSettingsActivity
import com.rrbofficial.rstarassistant.ui.AssistantChatActivity
import com.rrbofficial.rstarassistant.ui.DeviceInfoActivity
import com.rrbofficial.rstarassistant.ui.GestureMappingActivity
import com.rrbofficial.rstarassistant.ui.GestureTestActivity
import com.rrbofficial.rstarassistant.ui.SettingsActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    private var assistantRefreshJob: Job? = null
    private val wakePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasWakePermissions()) {
            if (!hasPermission(Manifest.permission.CAMERA)) toast("Grant camera permission to use hand gestures.")
            confirmWakeStart()
        } else toast("Microphone and notification permissions are required for wake standby.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
        binding.versionText.text = getString(R.string.version_format, BuildConfig.VERSION_NAME)

        binding.manualPanelButton.setOnClickListener { startActivity(Intent(this, LockScreenAssistantActivity::class.java).putExtra("manual_panel", true)) }
        binding.gestureTestButton.setOnClickListener { startActivity(Intent(this, GestureTestActivity::class.java)) }
        binding.mappingButton.setOnClickListener { startActivity(Intent(this, GestureMappingActivity::class.java)) }
        binding.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.askAiButton.setOnClickListener { startActivity(Intent(this, AssistantChatActivity::class.java)) }
        binding.deviceInfoButton.setOnClickListener { startActivity(Intent(this, DeviceInfoActivity::class.java)) }
        binding.aiSettingsButton.setOnClickListener { startActivity(Intent(this, AiSettingsActivity::class.java)) }
        binding.defaultAssistantButton.setOnClickListener { configureAssistant() }
        binding.testAssistantButton.setOnClickListener { testAssistantPanel() }
        binding.standbyToggleButton.setOnClickListener { toggleWakeStandby() }

        binding.rateButton.setOnClickListener {
            if (!openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))) {
                openUrl("https://play.google.com/store/apps/details?id=$packageName")
            }
        }
        binding.moreButton.setOnClickListener { openUrl(getString(R.string.developer_url)) }
        binding.privacyButton.setOnClickListener {
            val url = getString(R.string.privacy_url).trim()
            if (url.startsWith("https://")) openUrl(url)
            else MaterialAlertDialogBuilder(this)
                .setTitle("Privacy")
                .setMessage(R.string.privacy_summary)
                .setPositiveButton("Close", null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAssistantState()
        refreshWakeState()
        // Keep the standby state live while this screen is visible.
        assistantRefreshJob?.cancel()
        assistantRefreshJob = lifecycleScope.launch {
            var ticks = 0
            while (isActive) {
                if (ticks < 6 || ticks % 5 == 0) refreshAssistantState()
                refreshWakeState()
                ticks++
                delay(500)
            }
        }
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun hasWakePermissions() = hasPermission(Manifest.permission.RECORD_AUDIO) &&
        (Build.VERSION.SDK_INT < 33 || hasPermission(Manifest.permission.POST_NOTIFICATIONS))

    private fun toggleWakeStandby() {
        if (HotwordListeningService.running) {
            stopService(Intent(this, HotwordListeningService::class.java))
            return
        }
        if (!isRstarActive()) {
            configureAssistant()
            return
        }
        val missing = buildList {
            if (!hasPermission(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (!hasPermission(Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 33 && !hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isNotEmpty()) wakePermissions.launch(missing.toTypedArray())
        else confirmWakeStart()
    }

    private fun confirmWakeStart() {
        if (!isRstarActive()) { toast("Select Rstar as the default assistant first."); return }
        if (HotwordListeningService.running) return
        MaterialAlertDialogBuilder(this)
            .setTitle("Enable Hey Rstar?")
            .setMessage("Rstar will listen for the wake phrase using on-device speech recognition. " +
                "The microphone notification stays visible. Say Hey Rstar to open the camera and voice panel. " +
                "Stop listening at any time from this screen or the notification.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Start") { _, _ ->
                runCatching {
                    ContextCompat.startForegroundService(this, Intent(this, HotwordListeningService::class.java))
                }.onFailure {
                    toast("Android blocked microphone standby. Try again with the app open.")
                }
            }.show()
    }

    private fun refreshWakeState() {
        binding.wakeState.text = HotwordListeningService.status
        binding.standbyToggleButton.text =
            if (HotwordListeningService.running) "Stop Hey Rstar" else "Enable Hey Rstar"
    }

    override fun onPause() {
        assistantRefreshJob?.cancel()
        assistantRefreshJob = null
        super.onPause()
    }

    private fun roleManager(): RoleManager? =
        getSystemService(RoleManager::class.java)

    private fun isRstarActive(): Boolean = runCatching {
        VoiceInteractionService.isActiveService(
            this,
            ComponentName(this, RstarVoiceInteractionService::class.java)
        )
    }.getOrDefault(false)

    private fun refreshAssistantState() {
        val roles = roleManager()
        val available = runCatching {
            roles?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true
        }.getOrDefault(false)
        val active = isRstarActive()
        val selected = active || (available && runCatching {
            roles?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        }.getOrDefault(false))

        binding.assistantStatus.setText(
            when {
                active -> R.string.role_selected
                selected -> R.string.role_initializing
                !available -> R.string.role_unsupported
                else -> R.string.role_missing
            }
        )
        binding.assistantStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (active) R.color.rstar_green else R.color.rstar_white
            )
        )
        binding.defaultAssistantButton.setText(
            if (selected) R.string.manage_assistant else R.string.set_assistant
        )

        // OEMs may provide a settings picker even if the role API reports unavailable.
        binding.defaultAssistantButton.isEnabled = true
        binding.testAssistantButton.isEnabled = active
    }

    private fun configureAssistant() {
        if (isRstarActive()) {
            openDefaultAssistantSettings()
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Set Rstar as default assistant?")
            .setMessage(
                "Android requires you to select your assistant in system settings. " +
                    "Choose Digital assistant app, then select Rstar Assistant. " +
                    "Return to this app after confirming your choice."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                openDefaultAssistantSettings()
            }
            .show()
    }

    private fun openDefaultAssistantSettings() {
        // ROLE_ASSISTANT is non-requestable on AOSP; use the public settings UI.
        if (openIntent(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))) return

        // Alternative for devices with a separate Assist & voice input page.
        if (openIntent(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))) return

        // Last resort: open Settings and provide the manual navigation path.
        toast("Go to Settings → Apps → Default apps → Digital assistant app.")
        if (!openIntent(Intent(Settings.ACTION_SETTINGS))) {
            toast("Open your phone's Settings manually to select Rstar Assistant.")
        }
    }

    private fun testAssistantPanel() {
        refreshAssistantState()
        if (!isRstarActive()) {
            toast("Rstar is not active yet. Check Default apps, then retry.")
            return
        }
        if (!isLocalVoiceInteractionSupported) {
            toast("Use the system assistant shortcut on this device.")
            return
        }
        try {
            startLocalVoiceInteraction(Bundle().apply { putString("source", "main_activity_test") })
        } catch (_: Exception) {
            toast("Could not launch the local session. Use the system assistant shortcut.")
        }
    }

    private fun openIntent(intent: Intent): Boolean =
        try { startActivity(intent); true } catch (_: Exception) { false }

    private fun openUrl(url: String) {
        if (!openIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)))) toast("No compatible application found.")
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
