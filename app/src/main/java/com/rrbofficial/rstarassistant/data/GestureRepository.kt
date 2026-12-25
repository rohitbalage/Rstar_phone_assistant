package com.rrbofficial.rstarassistant.data

import android.content.Context
import com.rrbofficial.rstarassistant.action.ActionType
import com.rrbofficial.rstarassistant.gesture.GestureType

class GestureRepository(context: Context) {
    private val prefs = context.getSharedPreferences("gesture_mappings", Context.MODE_PRIVATE)
    fun get(type: GestureType): GestureBinding = GestureBinding(
        runCatching { ActionType.valueOf(prefs.getString(type.name, "NONE")!!) }.getOrDefault(ActionType.NONE),
        prefs.getString(type.name + "_package", null))
    fun save(type: GestureType, binding: GestureBinding) {
        prefs.edit().putString(type.name, binding.action.name)
            .putString(type.name + "_package", binding.packageName).apply()
    }
}
