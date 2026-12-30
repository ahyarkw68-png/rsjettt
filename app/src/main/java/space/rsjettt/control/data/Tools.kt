package space.rsjettt.control.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.sin

/**
 * Meminta Android menutup proses latar aplikasi lain.
 * Android 14 ke atas tidak mengizinkannya lagi, jadi kita katakan apa adanya.
 */
fun Context.cleanRam(keep: String, onDone: (String) -> Unit) {
    if (Build.VERSION.SDK_INT >= 34) {
        onDone("Android 14 ke atas melarang aplikasi menutup aplikasi lain")
        return
    }
    val manager = getSystemService(ActivityManager::class.java)
    fun free() = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }.availMem
    val before = free()
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    packageManager.queryIntentActivities(launcher, 0).map { it.activityInfo.packageName }.distinct()
        .filter { it != packageName && it != keep }
        .forEach { manager.killBackgroundProcesses(it) }
    Handler(Looper.getMainLooper()).postDelayed({
        val gained = free() - before
        onDone(if (gained > 0) "RAM bertambah ${formatBytes(gained)}" else "Tidak ada proses yang perlu ditutup")
    }, 1_000)
}

/** Bunyi pendek bernada naik saat game diluncurkan, dibuat di HP (tanpa file suara). */
fun playLaunchSound() {
    runCatching {
        val rate = 22_050
        var phase = 0.0
        val samples = ShortArray(rate * 9 / 10) { i ->
            val p = i / (rate * 0.9)
            phase += 2 * PI * (90 + 700 * p * p) / rate
            val fade = minOf(1.0, p * 8, (1 - p) * 3)
            (sin(phase) * fade * 9_000).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Handler(Looper.getMainLooper()).postDelayed({ track.release() }, 1_500)
    }
}
