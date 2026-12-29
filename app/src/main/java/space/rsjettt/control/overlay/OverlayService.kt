package space.rsjettt.control.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import space.rsjettt.control.R
import space.rsjettt.control.data.DeviceMonitor
import space.rsjettt.control.data.formatBytes

/**
 * Panel dalam game: geser tab di tepi kiri ke kanan.
 * Hanya jendela overlay Android biasa; tidak membaca atau mengubah game.
 */
class OverlayService : Service() {
    private lateinit var windows: WindowManager
    private lateinit var monitor: DeviceMonitor
    private val handler = Handler(Looper.getMainLooper())
    private var handle: View? = null
    private var panel: View? = null
    private var crosshair: View? = null
    private var hud: TextView? = null
    private var stats: TextView? = null

    private val ticker = object : Runnable {
        override fun run() {
            val s = monitor.read()
            val temp = s.battery.temperatureC?.let { "$it °C" } ?: "—"
            val line = "RAM ${(s.ram.fraction * 100).toInt()}%  •  Baterai ${s.battery.percent ?: "—"}%  •  $temp"
            val speed = s.network.rxPerSecond?.let { "${formatBytes(it)}/s" } ?: "—"
            stats?.text = line
            hud?.text = "$line  •  ↓ $speed"
            handler.postDelayed(this, 2_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windows = getSystemService(WindowManager::class.java)
        monitor = DeviceMonitor(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (handle == null) {
            showHandle()
            handler.post(ticker)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        listOfNotNull(handle, panel, crosshair, hud).forEach { windows.removeView(it) }
        handle = null
        panel = null
        crosshair = null
        hud = null
        super.onDestroy()
    }

    private fun startInForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Panel dalam game", NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, OverlayService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_session)
            .setContentTitle("Panel dalam game aktif")
            .setContentText("Geser tab biru di tepi kiri ke kanan")
            .addAction(Notification.Action.Builder(null, "Matikan", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, notification)
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun params(width: Int, height: Int, gravity: Int, touchable: Boolean = true): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT,
        ).also {
            it.gravity = gravity
            it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            // Android 12+ memblokir sentuhan yang menembus overlay dengan opasitas di atas 0,8.
            if (!touchable) it.alpha = 0.8f
        }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showHandle() {
        val view = FrameLayout(this)
        view.addView(
            View(this).apply { background = rounded(BLUE, 4) },
            FrameLayout.LayoutParams(dp(5), dp(64), Gravity.START or Gravity.CENTER_VERTICAL),
        )
        var downX = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> downX = event.rawX
                MotionEvent.ACTION_MOVE -> if (event.rawX - downX > dp(36)) openPanel()
            }
            true
        }
        // Agar geseran tidak dianggap gestur "kembali" oleh sistem.
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
        }
        windows.addView(view, params(dp(28), dp(140), Gravity.START or Gravity.CENTER_VERTICAL))
        handle = view
    }

    private fun closePanel() {
        panel?.let { windows.removeView(it) }
        panel = null
        stats = null
        handle?.visibility = View.VISIBLE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun openPanel() {
        if (panel != null) return
        handle?.visibility = View.INVISIBLE
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        body.addView(text("RSJETTT SPACE", 16f, BLUE))
        stats = text("Membaca…", 11f)
        body.addView(stats)

        val grid = GridLayout(this).apply { columnCount = 3 }
        fillTiles(grid)
        body.addView(grid)
        addSliders(body)
        body.addView(text("Tutup panel", 13f).apply { setOnClickListener { closePanel() } })
        body.addView(text("Matikan overlay", 13f, DANGER).apply { setOnClickListener { stopSelf() } })

        val card = ScrollView(this).apply {
            background = rounded(Color.argb(235, 6, 14, 34), 18)
            isClickable = true
            addView(body)
        }
        val scrim = FrameLayout(this).apply {
            addView(card, FrameLayout.LayoutParams(dp(300), -2, Gravity.START or Gravity.CENTER_VERTICAL))
            setOnClickListener { closePanel() }
        }
        windows.addView(scrim, params(-1, -1, Gravity.START))
        panel = scrim
        card.translationX = -dp(300).toFloat()
        card.animate().translationX(0f).setDuration(180).start()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun text(value: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(0, dp(5), 0, dp(5))
    }

    private fun fillTiles(grid: GridLayout) {
        grid.removeAllViews()
        fun tile(label: String, active: Boolean = false, available: Boolean = true, onClick: () -> Unit) {
            val view = text(label, 11f, if (available) Color.WHITE else Color.GRAY).apply {
                gravity = Gravity.CENTER
                background = rounded(if (active) BLUE else Color.argb(40, 255, 255, 255), 12)
                setOnClickListener {
                    onClick()
                    if (panel != null) fillTiles(grid)
                }
            }
            grid.addView(
                view,
                GridLayout.LayoutParams().apply {
                    width = dp(84)
                    height = dp(56)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                },
            )
        }

        tile("Crosshair", active = crosshair != null) { toggleCrosshair() }
        tile("Info Monitor", active = hud != null) { toggleHud() }

        val notifications = getSystemService(NotificationManager::class.java)
        val quiet = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        tile("Jangan Ganggu", active = quiet) {
            if (notifications.isNotificationPolicyAccessGranted) {
                notifications.setInterruptionFilter(
                    if (quiet) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                )
            } else {
                openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, false)
            }
        }

        val rotationLocked = readSetting(Settings.System.ACCELEROMETER_ROTATION, 1) == 0
        tile("Kunci Rotasi", active = rotationLocked) {
            writeSetting(Settings.System.ACCELEROMETER_ROTATION, if (rotationLocked) 1 else 0)
        }

        val manual = Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        val brightnessLocked = readSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, manual) == manual
        tile("Kunci Kecerahan", active = brightnessLocked) {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, if (brightnessLocked) 1 else manual)
        }

        val hz = handle?.display?.refreshRate?.toInt()
        tile("Refresh Rate\n${hz ?: "—"} Hz") { openSettings(Settings.ACTION_DISPLAY_SETTINGS, false) }
        tile("Tuner DNS") {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("DNS", "one.one.one.one"))
            toast("one.one.one.one disalin. Tempel di menu DNS Pribadi.")
            openSettings(Settings.ACTION_WIRELESS_SETTINGS, false)
        }
        tile("Screenshot", available = false) { toast("Pakai Power + Volume bawah") }
        tile("Rekam Layar", available = false) { toast("Pakai Perekam Layar di panel notifikasi HP") }
        listOf("Boost Cepat", "Akselerasi Sentuh", "Kalibrasi Gyro").forEach { name ->
            tile(name, available = false) { toast("$name tidak tersedia tanpa akses sistem") }
        }
    }

    private fun addSliders(body: LinearLayout) {
        fun slider(label: String, max: Int, value: Int, onChange: (Int) -> Unit) {
            body.addView(text(label, 11f))
            body.addView(
                SeekBar(this).apply {
                    this.max = max
                    progress = value
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                            if (fromUser) onChange(progress)
                        }

                        override fun onStartTrackingTouch(bar: SeekBar) = Unit
                        override fun onStopTrackingTouch(bar: SeekBar) = Unit
                    })
                },
            )
        }
        val audio = getSystemService(AudioManager::class.java)
        slider(
            "Volume media",
            audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            audio.getStreamVolume(AudioManager.STREAM_MUSIC),
        ) { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
        slider("Kecerahan", 255, readSetting(Settings.System.SCREEN_BRIGHTNESS, 128).coerceIn(0, 255)) {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS, it.coerceAtLeast(5))
        }
    }

    private fun readSetting(name: String, fallback: Int) = Settings.System.getInt(contentResolver, name, fallback)

    private fun writeSetting(name: String, value: Int) {
        if (Settings.System.canWrite(this)) {
            Settings.System.putInt(contentResolver, name, value)
        } else {
            openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, true)
        }
    }

    private fun openSettings(action: String, forThisApp: Boolean) {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (forThisApp) intent.data = Uri.parse("package:$packageName")
        closePanel()
        runCatching { startActivity(intent) }.onFailure { toast("Menu ini tidak tersedia di HP ini") }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun toggleCrosshair() {
        crosshair?.let {
            windows.removeView(it)
            crosshair = null
            return
        }
        val view = CrosshairView(this)
        windows.addView(view, params(dp(40), dp(40), Gravity.CENTER, touchable = false))
        crosshair = view
    }

    private fun toggleHud() {
        hud?.let {
            windows.removeView(it)
            hud = null
            return
        }
        val view = text("Membaca…", 10f).apply {
            background = rounded(Color.argb(180, 0, 0, 0), 8)
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        windows.addView(view, params(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL, touchable = false))
        hud = view
    }

    private class CrosshairView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 229, 255)
            strokeWidth = 2 * resources.displayMetrics.density
        }

        override fun onDraw(canvas: Canvas) {
            val c = width / 2f
            val gap = width * 0.12f
            val end = width * 0.38f
            canvas.drawCircle(c, c, paint.strokeWidth, paint)
            canvas.drawLine(c - end, c, c - gap, c, paint)
            canvas.drawLine(c + gap, c, c + end, c, paint)
            canvas.drawLine(c, c - end, c, c - gap, paint)
            canvas.drawLine(c, c + gap, c, c + end, paint)
        }
    }

    companion object {
        private const val ACTION_STOP = "space.rsjettt.control.STOP_OVERLAY"
        private const val CHANNEL = "overlay"
        private const val ID = 2
        private val BLUE = Color.rgb(30, 139, 255)
        private val DANGER = Color.rgb(255, 92, 122)

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
