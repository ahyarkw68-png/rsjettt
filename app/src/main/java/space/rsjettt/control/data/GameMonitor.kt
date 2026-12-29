package space.rsjettt.control.data

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

/** Data tambahan untuk panel game. Nilai yang tidak bisa dibaca bernilai null. */
object GameMonitor {
    /**
     * Waktu sambung TCP ke server DNS publik Cloudflare. Ini bukan ping ke server game.
     * Memblokir thread; panggil di luar thread utama.
     */
    fun ping(): Int? = try {
        Socket().use {
            val start = SystemClock.elapsedRealtime()
            it.connect(InetSocketAddress("1.1.1.1", 443), 1500)
            (SystemClock.elapsedRealtime() - start).toInt()
        }
    } catch (_: Exception) {
        null
    }

    /** Frekuensi tertinggi di antara inti CPU (MHz). Ini kecepatan, bukan persentase pemakaian. */
    fun cpuMhz(): Int? = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull { core ->
        try {
            File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq").readText().trim().toInt() / 1000
        } catch (_: Exception) {
            null
        }
    }.maxOrNull()

    /** Arus baterai (mA). Satuan dari produsen tidak selalu seragam, jadi ini perkiraan. */
    fun batteryMilliAmps(context: Context): Int? {
        val raw = context.getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (raw == Int.MIN_VALUE || raw == 0) return null
        val value = abs(raw)
        return if (value > 20_000) value / 1000 else value
    }

    fun thermalSevere(context: Context) =
        context.getSystemService(PowerManager::class.java).currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE

    fun powerSave(context: Context) = context.getSystemService(PowerManager::class.java).isPowerSaveMode
}
