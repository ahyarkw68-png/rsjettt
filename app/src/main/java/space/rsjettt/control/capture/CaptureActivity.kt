package space.rsjettt.control.capture

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast

/** Layar tembus pandang: hanya meminta izin Android sebelum menangkap layar. */
class CaptureActivity : Activity() {
    private val record get() = intent.getBooleanExtra(EXTRA_RECORD, false)
    private var mic = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        mic = record && intent.getBooleanExtra(EXTRA_MIC, true)
        if (mic && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
        } else {
            askProjection()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, results: IntArray) {
        if (results.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            mic = false
            Toast.makeText(this, "Izin mikrofon ditolak, merekam tanpa suara", Toast.LENGTH_LONG).show()
        }
        askProjection()
    }

    private fun askProjection() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK && data != null) {
            startForegroundService(
                Intent(this, CaptureService::class.java)
                    .putExtra(EXTRA_RECORD, record)
                    .putExtra(EXTRA_MIC, mic)
                    .putExtra(CaptureService.EXTRA_CODE, resultCode)
                    .putExtra(CaptureService.EXTRA_DATA, data),
            )
        }
        finish()
    }

    companion object {
        const val EXTRA_RECORD = "record"
        const val EXTRA_MIC = "mic"
        private const val REQUEST_MIC = 1
        private const val REQUEST_SCREEN = 2

        fun start(context: Context, record: Boolean, mic: Boolean) {
            context.startActivity(
                Intent(context, CaptureActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(EXTRA_RECORD, record)
                    .putExtra(EXTRA_MIC, mic),
            )
        }
    }
}
