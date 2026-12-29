package space.rsjettt.control.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock

data class Battery(val percent: Int?, val status: String, val temperatureC: Float?, val present: Boolean)

data class Network(
    val type: String,
    val validated: Boolean,
    val downKbps: Int?,
    val upKbps: Int?,
    val rxPerSecond: Long?,
    val txPerSecond: Long?,
)

data class Usage(val used: Long, val total: Long) {
    val free get() = (total - used).coerceAtLeast(0L)
    val fraction get() = if (total > 0) used.toFloat() / total else 0f
}

data class DeviceSnapshot(
    val battery: Battery,
    val ram: Usage,
    val storage: Usage,
    val network: Network,
    val thermal: String?,
)

/** Semua angka berasal dari API Android publik. Nilai yang tidak tersedia bernilai null. */
class DeviceMonitor(private val context: Context) {
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastTime = 0L

    val hasTouchscreen = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)

    fun read() = DeviceSnapshot(battery(), ram(), storage(), network(), thermal())

    fun battery(): Battery {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val present = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, false) == true
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Mengisi daya"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Digunakan"
            BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Tidak mengisi"
            else -> "Tidak diketahui"
        }
        return Battery(
            percent = if (present && level >= 0 && scale > 0) level * 100 / scale else null,
            status = status,
            temperatureC = if (present && tenths > 0) tenths / 10f else null,
            present = present,
        )
    }

    private fun ram(): Usage {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return Usage(info.totalMem - info.availMem, info.totalMem)
    }

    private fun storage(): Usage {
        val stat = StatFs(Environment.getDataDirectory().path)
        return Usage(stat.totalBytes - stat.availableBytes, stat.totalBytes)
    }

    private fun network(): Network {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val caps = manager.getNetworkCapabilities(manager.activeNetwork)
        val type = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Lainnya"
        }
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastTime
        // Selisih hanya dihitung bila sampel sebelumnya masih baru.
        val fresh = lastTime > 0 && elapsed in 500..10_000 && rx >= 0 && tx >= 0
        val rxRate = if (fresh) (rx - lastRx).coerceAtLeast(0) * 1000 / elapsed else null
        val txRate = if (fresh) (tx - lastTx).coerceAtLeast(0) * 1000 / elapsed else null
        lastRx = rx
        lastTx = tx
        lastTime = now
        return Network(
            type = type,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            downKbps = caps?.linkDownstreamBandwidthKbps?.takeIf { it > 0 },
            upKbps = caps?.linkUpstreamBandwidthKbps?.takeIf { it > 0 },
            rxPerSecond = rxRate,
            txPerSecond = txRate,
        )
    }

    private fun thermal(): String? =
        when (context.getSystemService(PowerManager::class.java).currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Hangat"
            PowerManager.THERMAL_STATUS_MODERATE -> "Sedang"
            PowerManager.THERMAL_STATUS_SEVERE -> "Panas"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Kritis"
            PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN -> "Darurat"
            else -> null
        }
}
