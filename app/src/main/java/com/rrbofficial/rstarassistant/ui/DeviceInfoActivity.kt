package com.rrbofficial.rstarassistant.ui

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.rrbofficial.rstarassistant.R
import com.rrbofficial.rstarassistant.databinding.ActivityDeviceInfoBinding
import com.rrbofficial.rstarassistant.device.DeviceCategory
import com.rrbofficial.rstarassistant.device.DeviceContextCollector
import org.json.JSONObject
import java.util.Locale

class DeviceInfoActivity : AppCompatActivity() {
    private lateinit var binding: ActivityDeviceInfoBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityDeviceInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyRstarInsets(binding.root)
        binding.toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.refreshButton.setOnClickListener { renderSnapshot() }
        renderSnapshot()
    }
    private fun renderSnapshot() {
        val snapshot = DeviceContextCollector(this).collect(DeviceCategory.entries.toSet())
        binding.infoContainer.removeAllViews()
        val groups = listOf("battery" to "Battery and thermal status", "device" to "Device and Android",
            "memory_and_storage" to "Memory and storage", "connectivity" to "Connectivity")
        for ((key, title) in groups) {
            addLine(title, true)
            val group = snapshot.optJSONObject(key) ?: continue
            for (field in group.keys()) {
                val value = group.opt(field)
                val display = when {
                    value == null || value == JSONObject.NULL -> "Unavailable"
                    field.endsWith("_bytes") && value is Number ->
                        String.format(Locale.US, "%.2f GiB", value.toDouble() / 1073741824.0)
                    field == "charge_percent" && value is Number -> String.format(Locale.US, "%.0f%%", value)
                    field == "battery_temperature_celsius" && value is Number -> String.format(Locale.US, "%.1f °C", value)
                    else -> value.toString()
                }
                val label = field.removeSuffix("_bytes").replace('_', ' ').replaceFirstChar { it.uppercase() }
                addLine("$label: $display", false)
            }
        }
        addLine("Updated: ${snapshot.optString("captured_at_utc")}", false)
    }
    private fun addLine(value: String, heading: Boolean) {
        binding.infoContainer.addView(TextView(this).apply {
            text = value
            textSize = if (heading) 18f else 14f
            setTextColor(ContextCompat.getColor(this@DeviceInfoActivity, if (heading) R.color.rstar_green else R.color.rstar_white))
            setPadding(0, if (heading) dp(16) else dp(3), 0, dp(5))
            setTextIsSelectable(!heading)
        }, LinearLayout.LayoutParams(-1, -2))
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
