package space.rsjettt.control.data

import android.content.Context
import android.content.Intent
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import space.rsjettt.control.capture.CaptureService
import space.rsjettt.control.overlay.OverlayService

/** Satu pintu untuk mengakhiri sesi, dipakai aplikasi, panel, dan notifikasi. Game tidak disentuh. */
object SessionControl {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun end(context: Context) {
        val app = context.applicationContext
        // Menghentikan layanan menghapus semua overlay lewat onDestroy. Rekaman ikut disimpan.
        app.stopService(Intent(app, CaptureService::class.java))
        OverlayService.stop(app)
        SessionNotifier.cancel(app)
        scope.launch {
            runCatching {
                val repository = SettingsRepository(app)
                val current = repository.settings.first()
                if (!current.sessionActive) return@launch
                val now = System.currentTimeMillis()
                repository.stopSession(now, DeviceMonitor(app).battery().percent ?: -1, current.has(Feature.GAMING_DASHBOARD))
                withContext(Dispatchers.Main) {
                    val total = formatDuration(now - current.sessionStart)
                    Toast.makeText(app, "Sesi berakhir • Durasi bermain $total", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
