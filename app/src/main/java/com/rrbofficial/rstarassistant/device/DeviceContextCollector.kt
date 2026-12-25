package com.rrbofficial.rstarassistant.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import org.json.JSONObject
import java.time.Instant

enum class DeviceCategory(val title: String) {
    BATTERY("Battery and thermal status"),
    SYSTEM("Device and Android version"),
    MEMORY_STORAGE("RAM and internal storage"),
    CONNECTIVITY("Connectivity status");

    override fun toString() = title
}

/** A fresh, local, allowlisted snapshot. No identifiers, location or private content. */
class DeviceContextCollector(private val context: Context) {
    fun collect(categories: Set<DeviceCategory>): JSONObject {
        val result = JSONObject().put("captured_at_utc", Instant.now().toString())
        if (DeviceCategory.BATTERY in categories) result.put("battery", safe { battery() })
        if (DeviceCategory.SYSTEM in categories) result.put("device", safe { system() })
        if (DeviceCategory.MEMORY_STORAGE in categories) result.put("memory_and_storage", safe { memory() })
        if (DeviceCategory.CONNECTIVITY in categories) result.put("connectivity", safe { connectivity() })
        return result
    }

    private fun safe(block: () -> JSONObject): JSONObject =
        try { block() } catch (_: Exception) { JSONObject().put("status", "Unavailable") }

    private fun battery(): JSONObject {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val power = context.getSystemService(PowerManager::class.java)
        val rawLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        return JSONObject().apply {
            put("charge_percent", if (rawLevel >= 0 && scale > 0 && rawLevel <= scale) rawLevel * 100.0 / scale else JSONObject.NULL)
            put("charging_status", when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
                else -> "Unknown"
            })
            put("battery_temperature_celsius", if (rawTemp in -500..1500) rawTemp / 10.0 else JSONObject.NULL)
            put("battery_reported_health_status", when (health) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good (not measured capacity)"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Overvoltage"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> "Unknown or unspecified"
            })
            put("power_saver", power.isPowerSaveMode)
            put("system_thermal_status", when (power.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "None"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
                else -> "Unknown"
            })
        }
    }

    private fun system() = JSONObject()
        .put("manufacturer", Build.MANUFACTURER)
        .put("model", Build.MODEL)
        .put("android_release", Build.VERSION.RELEASE)
        .put("sdk_int", Build.VERSION.SDK_INT)
        .put("security_patch", Build.VERSION.SECURITY_PATCH)
        .put("available_logical_processors", Runtime.getRuntime().availableProcessors())

    private fun memory(): JSONObject {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        val disk = StatFs(Environment.getDataDirectory().absolutePath)
        return JSONObject().put("total_ram_bytes", info.totalMem)
            .put("available_ram_bytes", info.availMem)
            .put("low_memory", info.lowMemory)
            .put("data_partition_total_bytes", disk.totalBytes)
            .put("data_partition_available_bytes", disk.availableBytes)
    }

    private fun connectivity(): JSONObject {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val net = manager.activeNetwork
        val capabilities = manager.getNetworkCapabilities(net)
        val transport = when {
            capabilities == null -> "Unknown or no active network"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        return JSONObject().put("active_transport", transport)
            .put("validated_internet", capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ?: false)
            .put("wifi_enabled", wifi?.isWifiEnabled ?: JSONObject.NULL)
    }
}
