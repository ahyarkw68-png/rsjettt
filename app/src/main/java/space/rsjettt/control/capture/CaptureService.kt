package space.rsjettt.control.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.Display
import android.widget.Toast
import space.rsjettt.control.R

/** Screenshot dan rekam layar lewat MediaProjection resmi Android. Hasil masuk Galeri. */
class CaptureService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var recorder: MediaRecorder? = null
    private var file: ParcelFileDescriptor? = null
    private var video: Uri? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY
        val record = intent.getBooleanExtra(CaptureActivity.EXTRA_RECORD, false)
        val mic = intent.getBooleanExtra(CaptureActivity.EXTRA_MIC, false)
        try {
            startInForeground(record, mic)
            @Suppress("DEPRECATION")
            val data = intent.getParcelableExtra<Intent>(EXTRA_DATA)!!
            val manager = getSystemService(MediaProjectionManager::class.java)
            val active = manager.getMediaProjection(intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED), data)!!
            projection = active
            // Android 14 mewajibkan callback terpasang sebelum layar virtual dibuat.
            active.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() = stopSelf()
            }, handler)
            if (record) startRecording(active, mic) else takeScreenshot(active)
        } catch (_: Exception) {
            toast(if (record) "Rekam layar gagal di HP ini" else "Screenshot gagal")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startInForeground(record: Boolean, mic: Boolean) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Tangkap layar", NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, CaptureService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_session)
            .setContentTitle(if (record) "Merekam layar" else "Mengambil screenshot")
        if (record) builder.addAction(Notification.Action.Builder(null, "Stop rekam", stop).build())
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (mic && Build.VERSION.SDK_INT >= 30) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        startForeground(ID, builder.build(), type)
    }

    @Suppress("DEPRECATION")
    private fun metrics() = DisplayMetrics().also {
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(it)
    }

    private fun takeScreenshot(active: MediaProjection) {
        val m = metrics()
        val images = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 2)
        reader = images
        display = active.createVirtualDisplay(
            "jett-shot", m.widthPixels, m.heightPixels, m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, images.surface, null, handler,
        )
        fun grab(attempt: Int) {
            val image = images.acquireLatestImage()
            if (image == null) {
                if (attempt < 10) handler.postDelayed({ grab(attempt + 1) }, 200) else {
                    toast("Screenshot gagal")
                    stopSelf()
                }
                return
            }
            try {
                val plane = image.planes[0]
                val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                save(Bitmap.createBitmap(padded, 0, 0, image.width, image.height))
                toast("Screenshot tersimpan di Galeri")
            } catch (_: Exception) {
                toast("Screenshot gagal disimpan")
            } finally {
                image.close()
                stopSelf()
            }
        }
        // Jeda agar dialog izin sudah hilang dari layar.
        handler.postDelayed({ grab(0) }, 700)
    }

    private fun save(bitmap: Bitmap) {
        val uri = create(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/png", "Pictures/JettSpace", "png")
        contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        publish(uri)
    }

    private fun create(collection: Uri, mime: String, folder: String, extension: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "jett_${System.currentTimeMillis()}.$extension")
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return contentResolver.insert(collection, values)!!
    }

    private fun publish(uri: Uri) {
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }

    private fun startRecording(active: MediaProjection, mic: Boolean) {
        val m = metrics()
        // Sisi terpanjang dibatasi 1280 piksel agar ringan saat bermain.
        val scale = minOf(1f, 1280f / maxOf(m.widthPixels, m.heightPixels))
        val width = (m.widthPixels * scale).toInt() / 16 * 16
        val height = (m.heightPixels * scale).toInt() / 16 * 16
        val uri = create(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video/mp4", "Movies/JettSpace", "mp4")
        video = uri
        val output = contentResolver.openFileDescriptor(uri, "w")!!
        file = output
        @Suppress("DEPRECATION")
        val media = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
        media.apply {
            if (mic) setAudioSource(MediaRecorder.AudioSource.MIC)
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (mic) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
            }
            setVideoSize(width, height)
            setVideoFrameRate(30)
            setVideoEncodingBitRate(6_000_000)
            setOutputFile(output.fileDescriptor)
            prepare()
        }
        display = active.createVirtualDisplay(
            "jett-record", width, height, m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, media.surface, null, handler,
        )
        media.start()
        recorder = media
        recording = true
        toast(if (mic) "Merekam layar + mikrofon" else "Merekam layar tanpa suara")
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        val media = recorder
        recorder = null
        val saved = media != null && runCatching { media.stop() }.isSuccess
        media?.release()
        display?.release()
        reader?.close()
        file?.close()
        video?.let {
            if (saved) {
                publish(it)
                toast("Video tersimpan di Galeri")
            } else {
                contentResolver.delete(it, null, null)
                toast("Rekaman terlalu singkat, tidak disimpan")
            }
        }
        video = null
        val active = projection
        projection = null
        active?.stop()
        recording = false
        super.onDestroy()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        const val ACTION_STOP = "space.rsjettt.control.STOP_CAPTURE"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "capture"
        private const val ID = 3

        @Volatile var recording = false
    }
}
