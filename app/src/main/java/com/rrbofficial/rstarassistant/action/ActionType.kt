package com.rrbofficial.rstarassistant.action

enum class ActionType(val title: String) {
    NONE("No action"), OPEN_APP("Open selected app"), OPEN_YOUTUBE("Open YouTube"),
    OPEN_CAMERA("Open camera"), OPEN_SMS("Open SMS"), SILENT("Silent"),
    VIBRATE("Vibration"), NORMAL("Normal ringer"), VOLUME_UP("Volume up"),
    VOLUME_DOWN("Volume down"), FLASHLIGHT_ON("Flashlight on"), FLASHLIGHT_OFF("Flashlight off"),
    OPEN_WIFI_SETTINGS("Wi-Fi controls"), OPEN_BLUETOOTH_SETTINGS("Bluetooth controls"),
    LOCK_PHONE("Lock phone"), UNLOCK_PHONE("Request system unlock"), START_RECORDING("Record audio");
    override fun toString() = title
}
