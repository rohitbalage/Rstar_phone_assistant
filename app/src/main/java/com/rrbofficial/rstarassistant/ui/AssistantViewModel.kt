package com.rrbofficial.rstarassistant.ui

import android.content.Context
import com.rrbofficial.rstarassistant.device.DeviceCategory
import com.rrbofficial.rstarassistant.device.DeviceContextCollector

/** Local answers only for narrowly recognized measurement questions. Never send readings implicitly. */
class LocalDeviceAnswers(private val context: Context) {
    fun answer(question: String): String? {
        val q = question.lowercase().trim()
        if (q.contains("battery") && (q.contains("temperature") || q.contains("hot"))) {
            val value = battery().opt("battery_temperature_celsius")
            return if (value is Number) "Battery temperature is " + value + " degrees Celsius." else "Battery temperature unavailable."
        }
        if (q.contains("battery") && (q.contains("percent") || q.contains("level") || q.contains("how much") || q.contains("charge"))) {
            val value = battery().opt("charge_percent")
            return if (value is Number) "Battery charge is " + value.toInt() + " percent." else "Battery charge unavailable."
        }
        if (q.contains("android version")) {
            val value = DeviceContextCollector(context).collect(setOf(DeviceCategory.SYSTEM)).optJSONObject("device")
            return "Android version " + (value?.optString("android_release") ?: "unavailable")
        }
        if (q.contains("storage") && (q.contains("free") || q.contains("available") || q.contains("left"))) {
            val bytes = DeviceContextCollector(context).collect(setOf(DeviceCategory.MEMORY_STORAGE))
                .optJSONObject("memory_and_storage")?.optLong("data_partition_available_bytes", -1) ?: -1
            return if (bytes >= 0) "Available internal storage is %.1f gigabytes.".format(bytes / 1e9) else "Storage data unavailable."
        }
        if (q.contains("ram") && (q.contains("free") || q.contains("available") || q.contains("left"))) {
            val bytes = DeviceContextCollector(context).collect(setOf(DeviceCategory.MEMORY_STORAGE))
                .optJSONObject("memory_and_storage")?.optLong("available_ram_bytes", -1) ?: -1
            return if (bytes >= 0) "Available RAM is %.1f gigabytes.".format(bytes / 1e9) else "RAM data unavailable."
        }
        return null
    }
    private fun battery() = DeviceContextCollector(context).collect(setOf(DeviceCategory.BATTERY))
        .optJSONObject("battery") ?: org.json.JSONObject()
}
