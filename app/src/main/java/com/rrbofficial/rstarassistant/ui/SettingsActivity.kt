package com.rrbofficial.rstarassistant.ui

import android.Manifest
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.rrbofficial.rstarassistant.action.RstarDeviceAdminReceiver
import com.rrbofficial.rstarassistant.assistant.RstarVoiceInteractionService
import com.rrbofficial.rstarassistant.data.ActivationMode
import com.rrbofficial.rstarassistant.data.AssistantPreferences
import com.rrbofficial.rstarassistant.databinding.ActivitySettingsBinding
import com.rrbofficial.rstarassistant.hotword.HotwordListeningService
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {
    private lateinit var b: ActivitySettingsBinding
    private lateinit var prefs: AssistantPreferences
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() { render(); handler.postDelayed(this, 800) }
    }
    private val request = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { render() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(); b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root); applyRstarInsets(b.root)
        b.toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
        b.toolbar.setNavigationOnClickListener { finish() }
        prefs = AssistantPreferences(this)
        b.permissionButton.setOnClickListener {
            request.launch(buildList {
                add(Manifest.permission.CAMERA); add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            }.toTypedArray())
        }
        b.modeSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, ActivationMode.entries)
        b.modeSpinner.setSelection(prefs.mode.ordinal)
        b.modeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { prefs.mode = ActivationMode.entries[position] }
        }
        b.lockSwitch.isChecked = prefs.locked
        b.lockSwitch.setOnCheckedChangeListener { _, on -> prefs.locked = on }
        b.autoSendSwitch.isChecked = prefs.autoSend
        b.autoSendSwitch.setOnCheckedChangeListener { _, on -> prefs.autoSend = on }
        b.speakSwitch.isChecked = prefs.speak
        b.speakSwitch.setOnCheckedChangeListener { _, on -> prefs.speak = on }
        b.standbyButton.setOnClickListener {
            if(HotwordListeningService.running) stopService(Intent(this, HotwordListeningService::class.java))
            else if (!has(Manifest.permission.RECORD_AUDIO) || (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS))) toast("Grant microphone and notification permissions first.")
            else if (!VoiceInteractionService.isActiveService(this, ComponentName(this, RstarVoiceInteractionService::class.java))) toast("Select Rstar as the default assistant first.")
            else MaterialAlertDialogBuilder(this).setTitle("Enable Hey Rstar?")
                .setMessage("The microphone stays active while standby runs. Offline English speech is processed on this device. No audio recording is saved. Battery usage and false triggers are possible. Stop at any time using the notification.")
                .setNegativeButton("Cancel", null).setPositiveButton("Start") { _, _ ->
                    runCatching { ContextCompat.startForegroundService(this, Intent(this, HotwordListeningService::class.java)) }
                        .onFailure { toast("Android blocked standby. Retry with the app open.") }
                }.show()
        }
        b.dndButton.setOnClickListener { open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        b.adminButton.setOnClickListener {
            val dpm = getSystemService(DevicePolicyManager::class.java)
            val component = ComponentName(this, RstarDeviceAdminReceiver::class.java)
            if (dpm.isAdminActive(component)) {
                dpm.removeActiveAdmin(component); toast("Lock permission removed.")
            } else open(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Allows only the user-mapped Lock phone gesture."))
        }
        render()
    }
    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    private fun render() {
        b.standbyStatus.text = HotwordListeningService.status
        b.standbyButton.text = if (HotwordListeningService.running) "Stop Hey Rstar" else "Start Hey Rstar"
        b.permissionStatus.text = "Camera: " + yes(Manifest.permission.CAMERA) + " · Microphone: " + yes(Manifest.permission.RECORD_AUDIO) +
            if (Build.VERSION.SDK_INT >= 33) " · Notifications: " + yes(Manifest.permission.POST_NOTIFICATIONS) else ""
        b.dndButton.text = if (getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted) "Manage Do Not Disturb access" else "Grant Do Not Disturb access"
        b.adminButton.text = if (getSystemService(DevicePolicyManager::class.java).isAdminActive(ComponentName(this, RstarDeviceAdminReceiver::class.java))) "Remove Lock phone permission" else "Enable Lock phone permission"
    }
    private fun has(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
    private fun yes(p: String) = if (has(p)) "Granted" else "Not granted"
    private fun open(i: Intent) { runCatching { startActivity(i) }.onFailure { toast("Settings unavailable.") } }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
