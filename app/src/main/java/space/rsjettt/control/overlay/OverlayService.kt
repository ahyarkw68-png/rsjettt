package space.rsjettt.control.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.concurrent.Executors
import android.content.SharedPreferences
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import space.rsjettt.control.R
import space.rsjettt.control.data.DeviceMonitor
import space.rsjettt.control.data.formatBytes
import space.rsjettt.control.data.DeviceSnapshot
import space.rsjettt.control.data.GameMonitor

/**
 * Panel dalam game: geser tab di tepi kiri ke kanan.
 * Hanya jendela overlay Android biasa; tidak membaca atau mengubah game.
 */
class OverlayService : Service() {
    private lateinit var windows: WindowManager
    /** Context jendela: ukurannya mengikuti rotasi layar. */
    private lateinit var ui: Context
    private var handleY = -1
    private var highRefresh = false
    private var keepAwake = false
    private var tempGauge: GaugeView? = null
    private var ramGauge: GaugeView? = null
    private lateinit var monitor: DeviceMonitor
    private val handler = Handler(Looper.getMainLooper())
    private val clock = SimpleDateFormat("HH:mm", Locale.US)
    private var handle: View? = null
    private var panel: View? = null
    private var hud: TextView? = null
    private var stats: TextView? = null
    private val network = Executors.newSingleThreadExecutor()
    private lateinit var prefs: SharedPreferences
    @Volatile private var pingMs: Int? = null
    @Volatile private var pinging = false
    private var hot = false
    private val rows = mutableMapOf<String, Pair<TextView, SparklineView?>>()
    private val series = mutableMapOf<String, ArrayDeque<Float>>()

    private val ticker = object : Runnable {
        override fun run() {
            val s = monitor.read()
            val temp = s.battery.temperatureC?.let { "$it °C" } ?: "—"
            // Ping hanya dikirim saat angkanya terlihat, agar hemat baterai dan data.
            if (panel != null || hud != null) measurePing()
            checkHeat(s.battery.temperatureC)
            stats?.text = "${clock.format(Date())}  •  ${s.battery.percent ?: "—"}%  •  $temp"
            tempGauge?.fraction = (s.battery.temperatureC ?: 0f) / 60f
            ramGauge?.fraction = s.ram.fraction
            hud?.text = "Ping ${pingMs?.let { "$it ms" } ?: "—"}  •  RAM ${(s.ram.fraction * 100).toInt()}%  •  " +
                "${s.battery.percent ?: "—"}%  •  $temp"
            updateMonitor(s)
            // Saat hanya tab yang tampil, cukup periksa suhu tiap 10 detik.
            handler.postDelayed(this, if (panel != null || hud != null) 2_000 else 10_000)
        }
    }

    private fun measurePing() {
        if (pinging) return
        pinging = true
        network.execute {
            pingMs = GameMonitor.ping()
            pinging = false
        }
    }

    private fun refreshNow() {
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun record(name: String, value: Float?) {
        if (value == null) return
        val list = series.getOrPut(name) { ArrayDeque() }
        list.addLast(value)
        while (list.size > 30) list.removeFirst()
    }

    private fun updateMonitor(s: DeviceSnapshot) {
        val ping = pingMs
        val ram = s.ram.fraction * 100
        record("Ping", ping?.toFloat())
        record("RAM", ram)
        record("Suhu", s.battery.temperatureC)
        if (rows.isEmpty()) return
        fun set(name: String, value: String, scale: Float = 100f) {
            val (label, graph) = rows[name] ?: return
            label.text = "$name  $value"
            graph?.show(series[name].orEmpty().toList(), scale)
        }
        val speed = s.network.rxPerSecond?.let { "${formatBytes(it)}/s" } ?: "—"
        val mhz = GameMonitor.cpuMhz()?.let { "$it MHz • " } ?: ""
        val current = GameMonitor.batteryMilliAmps(this)?.let { " • ± $it mA" } ?: ""
        set("FPS", "Not Supported")
        set("Ping", ping?.let { "$it ms (server publik)" } ?: "—", 300f)
        set("CPU", "${mhz}pemakaian: Not Supported")
        set("GPU", "Not Supported")
        set("RAM", "${ram.toInt()}% • ${formatBytes(s.ram.used)}")
        set("Suhu", s.battery.temperatureC?.let { "$it °C (baterai)" } ?: "Not Supported", 60f)
        set("Baterai", "${s.battery.percent ?: "—"}% • ${s.battery.status}$current")
        set("Jaringan", "${s.network.type} • ↓ $speed")
    }

    private fun monitorPanel() = LinearLayout(ui).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(6), 0, dp(6))
        rows.clear()
        listOf("FPS", "Ping", "CPU", "GPU", "RAM", "Suhu", "Baterai", "Jaringan").forEach { name ->
            val row = LinearLayout(ui).apply { gravity = Gravity.CENTER_VERTICAL }
            val label = text("$name  …", 10f)
            label.setPadding(0, dp(2), dp(8), dp(2))
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            val graph = if (name in listOf("Ping", "RAM", "Suhu")) SparklineView(ui) else null
            graph?.let { row.addView(it, LinearLayout.LayoutParams(dp(80), dp(20))) }
            rows[name] = label to graph
            addView(row, LinearLayout.LayoutParams(-1, -2))
        }
    }

    /** Peringatan panas, dengan jeda 40–43 °C agar tidak berulang-ulang. */
    private fun checkHeat(temperature: Float?) {
        val severe = GameMonitor.thermalSevere(this)
        val value = temperature ?: 0f
        if (!hot && (value >= 43f || severe)) {
            hot = true
            if (prefs.getBoolean(KEY_ALERT, true)) {
                toast("HP terlalu panas. Istirahat sebentar, lepas casing, dan hindari bermain sambil mengisi daya.")
            }
        } else if (hot && value <= 40f && !severe) {
            hot = false
        }
        if (hot && prefs.getBoolean(KEY_COOLING, false)) cool() else restoreBrightness()
    }

    /** Meredupkan layar selama panas, lalu mengembalikan setelan semula. */
    private fun cool() {
        if (prefs.contains(KEY_SAVED) || !Settings.System.canWrite(this)) return
        val level = readSetting(Settings.System.SCREEN_BRIGHTNESS, 128)
        val mode = readSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
        prefs.edit().putInt(KEY_SAVED, level).putInt(KEY_SAVED_MODE, mode).apply()
        writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        writeSetting(Settings.System.SCREEN_BRIGHTNESS, minOf(level, 70))
    }

    private fun restoreBrightness() {
        if (!prefs.contains(KEY_SAVED) || !Settings.System.canWrite(this)) return
        writeSetting(Settings.System.SCREEN_BRIGHTNESS, prefs.getInt(KEY_SAVED, 128))
        writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, prefs.getInt(KEY_SAVED_MODE, 0))
        prefs.edit().remove(KEY_SAVED).remove(KEY_SAVED_MODE).apply()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        ui = createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        windows = ui.getSystemService(WindowManager::class.java)
        monitor = DeviceMonitor(this)
        prefs = getSharedPreferences("overlay", Context.MODE_PRIVATE)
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
        // Bila sistem mematikan layanan saat game berat berjalan, hidupkan lagi.
        return START_STICKY
    }

    /** Game landscape memutar layar: pasang ulang jendela agar posisinya benar. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (handle == null) return
        handler.postDelayed({
            if (handle == null) return@postDelayed
            closePanel()
            handle?.let { windows.removeView(it) }
            handle = null
            handleY = -1
            showHandle()
            if (hud != null) {
                toggleHud()
                toggleHud()
            }
        }, 300)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        network.shutdownNow()
        restoreBrightness()
        listOfNotNull(handle, panel, hud).forEach { windows.removeView(it) }
        handle = null
        panel = null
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
            .setContentText("Geser tab perak di tepi kiri ke kanan")
            .addAction(Notification.Action.Builder(null, "Matikan", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, notification)
        }
    }

    private fun dp(value: Int) = (value * ui.resources.displayMetrics.density).toInt()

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
        val height = dp(110)
        val screen = windows.currentWindowMetrics.bounds
        // Sengaja di seperempat atas: bagian tengah tepi kiri sering tertutup kamera saat landscape.
        if (handleY < 0) handleY = (screen.height() * 0.18f).toInt()
        val view = FrameLayout(ui)
        view.addView(
            TextView(ui).apply {
                text = "›"
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(Color.BLACK)
                background = GradientDrawable().apply {
                    setColor(METAL)
                    setStroke(dp(1), Color.WHITE)
                    val r = dp(14).toFloat()
                    cornerRadii = floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                }
            },
            FrameLayout.LayoutParams(dp(14), dp(72), Gravity.LEFT or Gravity.CENTER_VERTICAL),
        )
        val layout = params(dp(30), height, Gravity.TOP or Gravity.LEFT)
        layout.y = handleY
        var downX = 0f
        var downY = 0f
        var startY = 0
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startY = layout.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (dx > dp(30) && dx > abs(dy)) {
                        openPanel()
                    } else if (abs(dy) > dp(12) && abs(dy) > dx && v.isAttachedToWindow) {
                        // Geser naik/turun untuk memindahkan tab.
                        layout.y = (startY + dy.toInt()).coerceIn(0, (screen.height() - height).coerceAtLeast(0))
                        handleY = layout.y
                        windows.updateViewLayout(v, layout)
                    }
                }
            }
            true
        }
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
        }
        windows.addView(view, layout)
        handle = view
        view.post { if (handle === view) applyWindowOptions() }
    }

    private fun closePanel() {
        panel?.let { windows.removeView(it) }
        panel = null
        stats = null
        rows.clear()
        tempGauge = null
        ramGauge = null
        handle?.visibility = View.VISIBLE
    }

    private fun openPanel() {
        if (panel != null) return
        handle?.visibility = View.INVISIBLE
        val screen = windows.currentWindowMetrics.bounds
        val wide = screen.width() > screen.height()

        val body = LinearLayout(ui).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        body.addView(
            text("GS-MODE", 12f).apply {
                gravity = Gravity.CENTER
                letterSpacing = 0.2f
                background = NeonShape(dp(10).toFloat(), Color.rgb(100, 104, 112), Color.rgb(45, 48, 54), dp(1).toFloat())
                setPadding(dp(34), dp(3), dp(34), dp(3))
            },
            LinearLayout.LayoutParams(-2, -2),
        )

        tempGauge = GaugeView(ui)
        ramGauge = GaugeView(ui)
        val left = LinearLayout(ui)
        val right = LinearLayout(ui)
        fillTiles(left, right)

        val main = LinearLayout(ui).apply { gravity = Gravity.CENTER_VERTICAL }
        if (wide) {
            main.addView(gauge(tempGauge!!, "SUHU"))
            main.addView(left)
            main.addView(emblem(), LinearLayout.LayoutParams(dp(150), -2))
            main.addView(right)
            main.addView(gauge(ramGauge!!, "RAM"))
            body.addView(main, LinearLayout.LayoutParams(-2, -2))
        } else {
            main.addView(gauge(tempGauge!!, "SUHU"))
            main.addView(emblem(), LinearLayout.LayoutParams(dp(170), -2))
            main.addView(gauge(ramGauge!!, "RAM"))
            body.addView(main, LinearLayout.LayoutParams(-2, -2))
            body.addView(left, LinearLayout.LayoutParams(-2, -2))
            body.addView(right, LinearLayout.LayoutParams(-2, -2))
        }
        body.addView(monitorPanel(), LinearLayout.LayoutParams(-1, -2))
        addSliders(body, wide)

        val footer = LinearLayout(ui).apply { gravity = Gravity.CENTER }
        footer.addView(text("▾  Tutup", 12f).apply {
            setPadding(dp(20), dp(6), dp(20), dp(6))
            setOnClickListener { closePanel() }
        })
        footer.addView(text("⏻  Matikan", 12f, DANGER).apply {
            setPadding(dp(20), dp(6), dp(20), dp(6))
            setOnClickListener { stopSelf() }
        })
        body.addView(footer, LinearLayout.LayoutParams(-2, -2))

        val card = ScrollView(ui).apply {
            background = NeonShape(
                dp(28).toFloat(), Color.argb(238, 34, 36, 40), Color.argb(238, 6, 6, 8), dp(2).toFloat(),
            )
            isClickable = true
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        val width = minOf(screen.width() - dp(16), dp(if (wide) 640 else 340))
        val scrim = FrameLayout(ui).apply {
            val place = FrameLayout.LayoutParams(width, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            place.bottomMargin = dp(8)
            addView(card, place)
            setOnClickListener { closePanel() }
        }
        windows.addView(scrim, params(-1, -1, Gravity.TOP or Gravity.LEFT))
        panel = scrim
        card.translationX = -screen.width().toFloat()
        card.animate().translationX(0f).setDuration(220).start()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    /** Lambang tengah: segi enam RSJETTT, jam, baterai, dan suhu. */
    private fun emblem() = LinearLayout(ui).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(
            ImageView(ui).apply { setImageResource(R.drawable.logo) },
            LinearLayout.LayoutParams(dp(60), dp(60)),
        )
        addView(text("rsjettt", 18f).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            setPadding(0, 0, 0, 0)
        })
        addView(text("space", 9f, METAL).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.4f
            setPadding(0, 0, 0, 0)
        })
        stats = text("Membaca…", 9f, Color.LTGRAY).apply { gravity = Gravity.CENTER }
        addView(stats)
    }

    private fun gauge(view: GaugeView, label: String) = LinearLayout(ui).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(view, LinearLayout.LayoutParams(dp(24), dp(70)))
        addView(text(label, 9f, METAL).apply { gravity = Gravity.CENTER })
    }

    private fun text(value: String, size: Float, color: Int = Color.WHITE) = TextView(ui).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(0, dp(5), 0, dp(5))
    }

    private fun fillTiles(left: LinearLayout, right: LinearLayout) {
        left.removeAllViews()
        right.removeAllViews()
        fun tile(row: LinearLayout, label: String, icon: String, active: Boolean, onClick: () -> Unit) {
            val cell = LinearLayout(ui).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(6), 0, dp(2))
                setOnClickListener {
                    onClick()
                    if (panel != null) fillTiles(left, right)
                }
            }
            cell.addView(TileIcon(ui, icon, active), LinearLayout.LayoutParams(dp(42), dp(42)))
            cell.addView(text(label, 9f).apply {
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding(0, dp(3), 0, 0)
            })
            row.addView(cell, LinearLayout.LayoutParams(dp(64), -2))
        }

        tile(left, "Info Monitor", ICON_INFO, hud != null) { toggleHud() }

        val notifications = getSystemService(NotificationManager::class.java)
        val quiet = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        tile(left, "Jangan Ganggu", ICON_MOON, quiet) {
            if (notifications.isNotificationPolicyAccessGranted) {
                notifications.setInterruptionFilter(
                    if (quiet) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                )
            } else {
                toast("Izin belum aktif. Aktifkan di aplikasi rsjettt space sebelum main.")
            }
        }

        val rotationLocked = readSetting(Settings.System.ACCELEROMETER_ROTATION, 1) == 0
        tile(left, "Kunci Rotasi", ICON_ROTATE, rotationLocked) {
            writeSetting(Settings.System.ACCELEROMETER_ROTATION, if (rotationLocked) 1 else 0)
        }

        val manual = Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        val brightnessLocked = readSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, manual) == manual
        tile(right, "Kunci Cerah", ICON_SUN, brightnessLocked) {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, if (brightnessLocked) 1 else manual)
        }

        val hz = handle?.display?.refreshRate?.roundToInt()
        tile(right, "Hz Tinggi ${hz ?: "—"}", ICON_SCREEN, highRefresh) {
            highRefresh = !highRefresh
            applyWindowOptions()
            toast(if (highRefresh) "Meminta refresh rate tertinggi. HP atau game bisa menolaknya." else "Refresh rate kembali normal")
        }
        val blocked = notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS
        tile(left, "Blokir Notif", ICON_BLOCK, blocked) {
            if (notifications.isNotificationPolicyAccessGranted) {
                notifications.setInterruptionFilter(
                    if (blocked) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_ALARMS,
                )
            } else {
                toast("Izin belum aktif. Aktifkan di aplikasi rsjettt space sebelum main.")
            }
        }

        val alert = prefs.getBoolean(KEY_ALERT, true)
        tile(right, "Heat Alert", ICON_HEAT, alert) { prefs.edit().putBoolean(KEY_ALERT, !alert).apply() }
        val cooling = prefs.getBoolean(KEY_COOLING, false)
        tile(right, "Screen Cooling", ICON_SNOW, cooling) {
            if (!cooling && !Settings.System.canWrite(this)) {
                toast("Izin kecerahan belum aktif. Aktifkan di aplikasi rsjettt space.")
            } else {
                prefs.edit().putBoolean(KEY_COOLING, !cooling).apply()
                refreshNow()
            }
        }

        tile(right, "Layar Nyala", ICON_AWAKE, keepAwake) {
            keepAwake = !keepAwake
            applyWindowOptions()
        }
    }

    /** Opsi ditempelkan ke jendela tab, sehingga berlaku selama overlay aktif. */
    private fun applyWindowOptions() {
        val view = handle ?: return
        val layout = view.layoutParams as WindowManager.LayoutParams
        layout.flags = if (keepAwake) {
            layout.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        } else {
            layout.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        }
        val fastest = view.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
        layout.preferredRefreshRate = if (highRefresh) fastest else 0f
        windows.updateViewLayout(view, layout)
    }

    private fun addSliders(body: LinearLayout, wide: Boolean) {
        val container = LinearLayout(ui).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        fun slider(label: String, max: Int, value: Int, onChange: (Int) -> Unit) {
            val row = LinearLayout(ui).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(text(label, 10f, METAL))
            row.addView(
                SeekBar(ui).apply {
                    this.max = max
                    progress = value
                    progressTintList = ColorStateList.valueOf(METAL)
                    thumbTintList = ColorStateList.valueOf(Color.WHITE)
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                            if (fromUser) onChange(progress)
                        }

                        override fun onStartTrackingTouch(bar: SeekBar) = Unit
                        override fun onStopTrackingTouch(bar: SeekBar) = Unit
                    })
                },
                LinearLayout.LayoutParams(0, -2, 1f),
            )
            container.addView(
                row,
                if (wide) LinearLayout.LayoutParams(0, -2, 1f) else LinearLayout.LayoutParams(-1, -2),
            )
        }
        slider("Cerah", 255, readSetting(Settings.System.SCREEN_BRIGHTNESS, 128).coerceIn(0, 255)) {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS, it.coerceAtLeast(5))
        }
        val audio = getSystemService(AudioManager::class.java)
        slider(
            "Volume",
            audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            audio.getStreamVolume(AudioManager.STREAM_MUSIC),
        ) { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
        body.addView(container, LinearLayout.LayoutParams(-1, -2))
    }

    private fun readSetting(name: String, fallback: Int) = Settings.System.getInt(contentResolver, name, fallback)

    private fun writeSetting(name: String, value: Int) {
        if (Settings.System.canWrite(this)) {
            Settings.System.putInt(contentResolver, name, value)
        } else {
            toast("Izin belum aktif. Aktifkan di aplikasi rsjettt space sebelum main.")
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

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
        refreshNow()
    }

    companion object {
        private const val ACTION_STOP = "space.rsjettt.control.STOP_OVERLAY"
        private const val CHANNEL = "overlay"
        private const val ID = 2
        private const val KEY_ALERT = "heat_alert"
        private const val KEY_COOLING = "screen_cooling"
        private const val KEY_SAVED = "saved_brightness"
        private const val KEY_SAVED_MODE = "saved_mode"
        private const val ICON_BLOCK = "M12 3a9 9 0 1 0 0.01 0z M5.6 5.6l12.8 12.8"
        private const val ICON_HEAT = "M12 3l10 18H2z M12 10v5 M12 18h.01"
        private const val ICON_SNOW = "M12 2v20 M3.5 7l17 10 M20.5 7l-17 10"
        private val METAL = Color.rgb(184, 190, 200)
        private val DANGER = Color.rgb(255, 92, 122)

        private const val ICON_INFO = "M12 3a9 9 0 1 0 0.01 0z M12 11v6 M12 7.5h.01"
        private const val ICON_MOON = "M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z"
        private const val ICON_ROTATE = "M5 9a8 8 0 0 1 14-2 M19 3v4h-4 M19 15a8 8 0 0 1-14 2 M5 21v-4h4"
        private const val ICON_SUN = "M12 8a4 4 0 1 0 0.01 0z M12 2v2 M12 20v2 M2 12h2 M20 12h2 M5 5l1.5 1.5 M17.5 17.5L19 19 M19 5l-1.5 1.5 M6.5 17.5L5 19"
        private const val ICON_SCREEN = "M3 5h18v12H3z M9 21h6 M12 17v4"
        private const val ICON_AWAKE = "M2 12c3-5 6-7 10-7s7 2 10 7c-3 5-6 7-10 7s-7-2-10-7z M12 9a3 3 0 1 0 0.01 0z"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
