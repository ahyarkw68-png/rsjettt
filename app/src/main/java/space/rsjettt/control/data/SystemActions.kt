package space.rsjettt.control.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import space.rsjettt.control.MainActivity
import space.rsjettt.control.R

private val gamePackages = listOf("com.dts.freefireth", "com.dts.freefiremax")

fun Context.gameLaunchIntent(): Intent? =
    gamePackages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }

/** Membuka game seperti dari launcher. Tidak menyentuh file atau proses game. */
fun Context.launchGame(): Boolean {
    val intent = gameLaunchIntent() ?: return false
    return try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

fun Context.openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

object SessionNotifier {
    private const val CHANNEL = "session"
    private const val ID = 1

    fun show(context: Context, startedAt: Long) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        // Sebelum Android 13 izin ini belum ada, notifikasi aktif secara default.
        if (android.os.Build.VERSION.SDK_INT >= 33 && granted != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Sesi gaming", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_session)
            .setContentTitle("Sesi gaming aktif")
            .setContentText("Ketuk untuk kembali ke RSJETTT SPACE")
            .setWhen(startedAt)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        manager.notify(ID, notification)
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(ID)
    }
}
