package com.rrbofficial.rstarassistant.action

import android.app.admin.DevicePolicyManager
import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.rrbofficial.rstarassistant.data.GestureBinding

class RstarDeviceAdminReceiver : DeviceAdminReceiver()
class ActionExecutor(private val context: Context) {
    fun execute(binding: GestureBinding, locked: Boolean): ActionResult {
        val a = binding.action
        if (ActionPolicy.requiresUnlock(a, locked)) return ActionResult.Unlock
        return try {
            val audio = context.getSystemService(AudioManager::class.java)
            when (a) {
                ActionType.NONE -> ActionResult.Message("No action assigned.")
                ActionType.OPEN_APP, ActionType.OPEN_YOUTUBE -> {
                    val pkg = if (a == ActionType.OPEN_YOUTUBE) "com.google.android.youtube" else binding.packageName
                    val intent = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
                    intent?.let { ActionResult.Launch(it) } ?: ActionResult.Message("Selected app is unavailable.")
                }
                ActionType.OPEN_CAMERA -> ActionResult.Launch(Intent(if (locked)
                    MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                ActionType.OPEN_SMS -> ActionResult.Launch(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
                ActionType.SILENT, ActionType.VIBRATE, ActionType.NORMAL -> {
                    val mode = when (a) { ActionType.SILENT -> AudioManager.RINGER_MODE_SILENT
                        ActionType.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                        else -> AudioManager.RINGER_MODE_NORMAL }
                    audio.ringerMode = mode
                    ActionResult.Message("Ringer: " + a.title)
                }
                ActionType.VOLUME_UP, ActionType.VOLUME_DOWN -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        if(a == ActionType.VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI)
                    ActionResult.Message(a.title)
                }
                ActionType.FLASHLIGHT_ON, ActionType.FLASHLIGHT_OFF -> {
                    val camera = context.getSystemService(CameraManager::class.java)
                    val id = camera.cameraIdList.firstOrNull {
                        camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    }
                    if (id == null) ActionResult.Message("No flashlight available.")
                    else { camera.setTorchMode(id, a == ActionType.FLASHLIGHT_ON); ActionResult.Message(a.title) }
                }
                ActionType.OPEN_WIFI_SETTINGS -> ActionResult.Launch(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                ActionType.OPEN_BLUETOOTH_SETTINGS -> ActionResult.Launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                ActionType.LOCK_PHONE -> {
                    val dpm = context.getSystemService(DevicePolicyManager::class.java)
                    if (!dpm.isAdminActive(ComponentName(context, RstarDeviceAdminReceiver::class.java)))
                        ActionResult.Message("Enable Lock phone permission in Assistant settings.")
                    else { dpm.lockNow(); ActionResult.Message("Phone locked.") }
                }
                ActionType.UNLOCK_PHONE -> if (locked) ActionResult.Unlock else ActionResult.Message("Phone is already unlocked.")
                ActionType.START_RECORDING -> ActionResult.ConfirmRecording
            }
        } catch (_: SecurityException) {
            ActionResult.Message("Action blocked. Check Android permission or Do Not Disturb access.")
        } catch (_: Exception) { ActionResult.Message("Action unavailable on this device.") }
    }
}
