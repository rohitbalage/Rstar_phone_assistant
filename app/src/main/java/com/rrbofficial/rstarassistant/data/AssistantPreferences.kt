package com.rrbofficial.rstarassistant.data

import android.content.Context
enum class ActivationMode(val title: String) { BOTH("Gesture and voice"), GESTURE("Gesture only"), VOICE("Voice only");
    override fun toString() = title }
class AssistantPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("assistant_options", Context.MODE_PRIVATE)
    var locked: Boolean
        get() = prefs.getBoolean("locked", false)
        set(v) { prefs.edit().putBoolean("locked", v).apply() }
    var autoSend: Boolean
        get() = prefs.getBoolean("auto_send", false)
        set(v) { prefs.edit().putBoolean("auto_send", v).apply() }
    var speak: Boolean
        get() = prefs.getBoolean("speak", true)
        set(v) { prefs.edit().putBoolean("speak", v).apply() }
    var mode: ActivationMode
        get() = runCatching { ActivationMode.valueOf(prefs.getString("mode", "BOTH")!!) }.getOrDefault(ActivationMode.BOTH)
        set(v) { prefs.edit().putString("mode", v.name).apply() }
}
