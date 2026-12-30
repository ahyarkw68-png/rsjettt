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
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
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
import space.rsjettt.control.capture.CaptureActivity
import space.rsjettt.control.capture.CaptureService
import space.rsjettt.control.data.NoticeStore
import space.rsjettt.control.data.cleanRam
import space.rsjettt.control.data.DeviceMonitor
import space.rsjettt.control.data.formatBytes
import space.rsjettt.control.data.DeviceSnapshot
import space.rsjettt.control.data.GameMonitor
import space.rsjettt.control.data.SessionControl
import space.rsjettt.control.data.SettingsRepository
import space.rsjettt.control.data.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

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
    private lateinit var monitor: DeviceMonitor
    private val handler = Handler(Looper.getMainLooper())
    private val clock = SimpleDateFormat("HH:mm", Locale.US)
    private var handle: View? = null
    private var panel: View? = null
    private var notices: View? = null
    private var hud: View? = null
    private var hudButton: View? = null
    private val hudValues = mutableListOf<TextView>()
    private var stats: TextView? = null
    private var timer: TextView? = null
    private var hudTimer: TextView? = null
    private var sessionStart = 0L
    private val scope: CoroutineScope = MainScope()

    private fun elapsed() =
        if (sessionStart > 0L) formatDuration(System.currentTimeMillis() - sessionStart) else "00:00:00"

    /** Berdetak tiap detik hanya selama panel atau Info Monitor terlihat. */
    private val second = object : Runnable {
        override fun run() {
            timer?.text = "DURASI BERMAIN  ${elapsed()}"
            hudTimer?.text = elapsed()
            if (timer != null || hudTimer != null) handler.postDelayed(this, 1_000)
        }
    }

    private fun tickTimer() {
        handler.removeCallbacks(second)
        handler.post(second)
    }
    private var temperatureGauge: GaugeView? = null
    private var ramGauge: GaugeView? = null
    private var tileWidth = 0
    private var category = 0
    private var game = ""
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
            if (hud != null) {
                // Urutannya sama dengan HUD_ICONS.
                listOf(
                    "${(s.ram.fraction * 100).toInt()}%",
                    GameMonitor.cpuMhz()?.let { "${it}M" } ?: "—",
                    pingMs?.let { "${it}ms" } ?: "—",
                    "${s.battery.percent ?: "—"}%",
                    s.battery.temperatureC?.let { "${it.roundToInt()}°C" } ?: "—",
                    clock.format(Date()),
                ).forEachIndexed { i, value -> hudValues.getOrNull(i)?.text = value }
            }
            updateMonitor(s)
            // Skala suhu 20–50 °C agar perubahannya terlihat.
            temperatureGauge?.show(s.battery.temperatureC?.let { (it - 20f) / 30f }, temp)
            ramGauge?.show(s.ram.fraction, "${(s.ram.fraction * 100).toInt()}%")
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
        val mhz = GameMonitor.cpuMhz()?.let { "$it MHz" } ?: "Not Supported"
        val current = GameMonitor.batteryMilliAmps(this)?.let { " • $it mA" } ?: ""
        set("FPS", "Not Supported")
        set("Ping", ping?.let { "$it ms*" } ?: "—", 300f)
        set("CPU", mhz)
        set("GPU", "Not Supported")
        set("RAM", "${ram.toInt()}%")
        set("Suhu", s.battery.temperatureC?.let { "$it °C" } ?: "Not Supported", 60f)
        set("Baterai", "${s.battery.percent ?: "—"}%$current")
        set("Jaringan", "↓ $speed")
    }

    /** Tiga bacaan ringkas di tengah HUD. */
    private fun monitorPanel() = LinearLayout(ui).apply {
        rows.clear()
        listOf("Ping", "CPU", "Jaringan").forEach { name ->
            val label = text("$name  …", 9f, Color.LTGRAY).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(2), 0, dp(2))
            }
            rows[name] = label to null
            addView(label, LinearLayout.LayoutParams(0, -2, 1f))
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
        game = prefs.getString("active_game", "").orEmpty()
        scope.launch(Dispatchers.Main) {
            SettingsRepository(applicationContext).settings.collect {
                sessionStart = it.sessionStart
                tickTimer()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_GAME)?.let {
            game = it
            prefs.edit().putString("active_game", it).apply()
            handler.post { applyProfile(Profile.of(this, it)) }
        }
        startInForeground()
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            if (intent?.action == ACTION_STOP) SessionControl.end(this)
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
            closeNotices()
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
        scope.cancel()
        handler.removeCallbacksAndMessages(null)
        network.shutdownNow()
        restoreBrightness()
        listOfNotNull(handle, panel, hud, hudButton, notices).forEach { runCatching { windows.removeViewImmediate(it) } }
        handle = null
        panel = null
        notices = null
        hud = null
        hudButton = null
        restoreOriginal()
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
            .setContentText("Geser tab neon di tepi kiri ke kanan")
            .addAction(Notification.Action.Builder(null, "Akhiri Sesi", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, notification)
        }
    }

    /** Warna panel mengikuti tema aplikasi. */
    private fun applyInk() {
        val color = style(this).getInt(KEY_INK, Color.WHITE)
        Ink = color
        Smoke = Color.rgb(Color.red(color) / 2, Color.green(color) / 2, Color.blue(color) / 2)
    }

    @Suppress("DEPRECATION")
    private fun screenBounds(): Rect = if (Build.VERSION.SDK_INT >= 30) {
        windows.currentWindowMetrics.bounds
    } else {
        val metrics = android.util.DisplayMetrics().also { windows.defaultDisplay.getRealMetrics(it) }
        Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
    }

    /** Menyimpan setelan asli sekali, sebelum profil mengubahnya. */
    private var original: Triple<Int, Int, Int>? = null

    private fun applyProfile(profile: Profile) {
        val notifications = getSystemService(NotificationManager::class.java)
        if (original == null) {
            original = Triple(
                readSetting(Settings.System.SCREEN_BRIGHTNESS, 128),
                readSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, 0),
                notifications.currentInterruptionFilter,
            )
        }
        highRefresh = profile.highRefresh
        keepAwake = profile.keepAwake
        if (notifications.isNotificationPolicyAccessGranted) {
            notifications.setInterruptionFilter(profile.filter ?: original!!.third)
        }
        if (profile.brightness != null) {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            writeSetting(Settings.System.SCREEN_BRIGHTNESS, profile.brightness)
        } else {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS, original!!.first)
            writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, original!!.second)
        }
        applyWindowOptions()
    }

    private fun restoreOriginal() {
        val (brightness, mode, filter) = original ?: return
        writeSetting(Settings.System.SCREEN_BRIGHTNESS, brightness)
        writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, mode)
        val notifications = getSystemService(NotificationManager::class.java)
        if (notifications.isNotificationPolicyAccessGranted) notifications.setInterruptionFilter(filter)
        original = null
    }

    private fun dp(value: Int) = (value * ui.resources.displayMetrics.density).toInt()

    private fun params(width: Int, height: Int, gravity: Int, touchable: Boolean = true): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT,
        ).also {
            it.gravity = gravity
            it.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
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
        applyInk()
        val height = dp(110)
        val screen = screenBounds()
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
                    setColor(Ink)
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
        timer = null
        temperatureGauge = null
        ramGauge = null
        rows.clear()
        handle?.visibility = View.VISIBLE
    }

    private fun openPanel() {
        if (panel != null) return
        applyInk()
        handle?.visibility = View.INVISIBLE
        val screen = screenBounds()
        val landscape = screen.width() > screen.height()
        val width = minOf(screen.width() - dp(16), dp(680))
        // Portrait: enam kolom tombol harus muat di antara dua pengukur.
        tileWidth = if (landscape) dp(52) else (width - dp(2 * 26 + 24)) / 6

        val left = GridLayout(ui).apply { columnCount = 2 }
        val right = GridLayout(ui).apply { columnCount = 2 }
        fillTiles(left, right)

        val center = LinearLayout(ui).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }
        center.addView(
            ImageView(ui).apply {
                setImageResource(R.drawable.wordmark)
                contentDescription = "jett Space"
                setColorFilter(Color.WHITE)
            },
            LinearLayout.LayoutParams(-1, dp(24)),
        )
        stats = text("Membaca…", 12f, Ink).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)
        }
        center.addView(stats, LinearLayout.LayoutParams(-1, -2))
        timer = text("DURASI BERMAIN  ${elapsed()}", 11f).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(2))
        }
        center.addView(timer, LinearLayout.LayoutParams(-1, -2))
        tickTimer()
        fun chips(names: List<String>, selected: () -> Int, onPick: (Int) -> Unit) {
            val row = LinearLayout(ui).apply { gravity = Gravity.CENTER }
            fun draw() {
                row.removeAllViews()
                names.forEachIndexed { i, name ->
                    val on = i == selected()
                    row.addView(text(name, 9f, if (on) Color.BLACK else Color.WHITE).apply {
                        background = rounded(if (on) Color.WHITE else Color.argb(60, 255, 255, 255), 8)
                        setPadding(dp(9), dp(4), dp(9), dp(4))
                        setOnClickListener {
                            onPick(i)
                            draw()
                        }
                    }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
                }
            }
            draw()
            center.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        chips(CATEGORIES, { category }) {
            category = it
            fillTiles(left, right)
        }
        chips(Profile.entries.map { it.label }, { Profile.of(this, game).ordinal }) {
            val profile = Profile.entries[it]
            Profile.save(this, game, profile)
            applyProfile(profile)
            fillTiles(left, right)
        }
        center.addView(monitorPanel(), LinearLayout.LayoutParams(-1, -2))
        addSliders(center)
        val footer = LinearLayout(ui).apply { gravity = Gravity.CENTER }
        fun TextView.chamfer() {
            background = NeonShape(
                dp(8).toFloat(), Color.argb(120, 45, 45, 45), Color.argb(160, 8, 8, 8), dp(1).toFloat(),
            )
        }
        footer.addView(text("▾  TUTUP", 11f).apply {
            chamfer()
            setPadding(dp(16), dp(6), dp(16), dp(4))
            setOnClickListener { closePanel() }
        })
        footer.addView(text("⏻  AKHIRI SESI", 11f, DANGER).apply {
            chamfer()
            setPadding(dp(16), dp(6), dp(16), dp(4))
            setOnClickListener {
                SessionControl.end(this@OverlayService)
                stopSelf()
            }
        })
        center.addView(footer, LinearLayout.LayoutParams(-1, -2))

        val temperature = GaugeView(ui, "SUHU", mirrored = false).also { temperatureGauge = it }
        val ram = GaugeView(ui, "RAM", mirrored = true).also { ramGauge = it }
        if (!style(this).getBoolean(KEY_GAUGES, true)) {
            temperature.visibility = View.INVISIBLE
            ram.visibility = View.INVISIBLE
        }
        val wings = LinearLayout(ui).apply { gravity = Gravity.CENTER_VERTICAL }
        wings.addView(temperature, LinearLayout.LayoutParams(dp(26), dp(112)))
        wings.addView(left, LinearLayout.LayoutParams(-2, -2))
        if (landscape) {
            wings.addView(center, LinearLayout.LayoutParams(0, -2, 1f))
        } else {
            wings.addView(View(ui), LinearLayout.LayoutParams(0, 1, 1f))
        }
        wings.addView(right, LinearLayout.LayoutParams(-2, -2))
        wings.addView(ram, LinearLayout.LayoutParams(dp(26), dp(112)))

        val body = LinearLayout(ui).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(6))
        }
        if (!landscape) body.addView(center, LinearLayout.LayoutParams(-1, -2))
        body.addView(wings, LinearLayout.LayoutParams(-1, -2))

        val alpha = (style(this).getFloat(KEY_OPACITY, 0.9f) * 255).toInt()
        val card = ScrollView(ui).apply {
            background = HudShape(
                dp(18).toFloat(), dp(14).toFloat(),
                Color.argb(alpha, 24, 24, 24), Color.argb(alpha, 0, 0, 0), dp(1).toFloat(),
            )
            isClickable = true
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        val scrim = FrameLayout(ui).apply {
            val place = FrameLayout.LayoutParams(width, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            place.setMargins(0, dp(8), 0, dp(4))
            addView(card, place)
            setOnClickListener { closePanel() }
        }
        windows.addView(scrim, params(-1, -1, Gravity.TOP or Gravity.LEFT))
        panel = scrim
        card.translationY = dp(240).toFloat()
        card.animate().translationY(0f).setDuration(260).setInterpolator(OvershootInterpolator(0.8f)).start()
        refreshNow()
    }

    private fun text(value: String, size: Float, color: Int = Color.WHITE) = TextView(ui).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(0, dp(5), 0, dp(5))
    }

    private fun fillTiles(left: GridLayout, right: GridLayout) {
        left.removeAllViews()
        right.removeAllViews()
        var placed = 0
        fun tile(group: Int, label: String, icon: String, active: Boolean, onClick: () -> Unit) {
            if (group != category) return
            val grid = if (placed++ % 2 == 0) left else right
            val cell = LinearLayout(ui).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(4), 0, 0)
                setOnClickListener {
                    it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                    if (panel != null) fillTiles(left, right)
                }
            }
            cell.addView(TileIcon(ui, icon, active), LinearLayout.LayoutParams(dp(36), dp(36)))
            cell.addView(text(label, 8f).apply {
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding(0, dp(2), 0, 0)
            })
            grid.addView(cell, ViewGroup.LayoutParams(tileWidth, dp(64)))
        }

        tile(0, "Info Monitor", ICON_INFO, hud != null) { toggleHud() }

        val notifications = getSystemService(NotificationManager::class.java)
        val quiet = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        tile(2, "Jangan Ganggu", ICON_MOON, quiet) {
            if (notifications.isNotificationPolicyAccessGranted) {
                notifications.setInterruptionFilter(
                    if (quiet) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                )
            } else {
                toast("Izin belum aktif. Aktifkan di aplikasi jett Space sebelum main.")
            }
        }

        val rotationLocked = readSetting(Settings.System.ACCELEROMETER_ROTATION, 1) == 0
        tile(1, "Kunci Rotasi", ICON_ROTATE, rotationLocked) {
            writeSetting(Settings.System.ACCELEROMETER_ROTATION, if (rotationLocked) 1 else 0)
        }

        val manual = Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        val brightnessLocked = readSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, manual) == manual
        tile(1, "Kunci Cerah", ICON_SUN, brightnessLocked) {
            writeSetting(Settings.System.SCREEN_BRIGHTNESS_MODE, if (brightnessLocked) 1 else manual)
        }

        val hz = handle?.display?.refreshRate?.roundToInt()
        tile(1, "Hz Tinggi ${hz ?: "—"}", ICON_SCREEN, highRefresh) {
            highRefresh = !highRefresh
            applyWindowOptions()
            toast(if (highRefresh) "Meminta refresh rate tertinggi. HP atau game bisa menolaknya." else "Refresh rate kembali normal")
        }
        val blocked = notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS
        tile(2, "Blokir Notif", ICON_BLOCK, blocked) {
            if (notifications.isNotificationPolicyAccessGranted) {
                notifications.setInterruptionFilter(
                    if (blocked) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_ALARMS,
                )
            } else {
                toast("Izin belum aktif. Aktifkan di aplikasi jett Space sebelum main.")
            }
        }

        val alert = prefs.getBoolean(KEY_ALERT, true)
        tile(0, "Heat Alert", ICON_HEAT, alert) { prefs.edit().putBoolean(KEY_ALERT, !alert).apply() }
        val cooling = prefs.getBoolean(KEY_COOLING, false)
        tile(0, "Screen Cooling", ICON_SNOW, cooling) {
            if (!cooling && !Settings.System.canWrite(this)) {
                toast("Izin kecerahan belum aktif. Aktifkan di aplikasi jett Space.")
            } else {
                prefs.edit().putBoolean(KEY_COOLING, !cooling).apply()
                refreshNow()
            }
        }

        tile(1, "Layar Nyala", ICON_AWAKE, keepAwake) {
            keepAwake = !keepAwake
            applyWindowOptions()
        }

        tile(3, "Screenshot", ICON_CAMERA, false) {
            if (CaptureService.recording) {
                toast("Hentikan rekaman dulu")
            } else {
                closePanel()
                CaptureActivity.start(this, record = false, mic = false)
            }
        }
        val recording = CaptureService.recording
        val mic = prefs.getBoolean(KEY_MIC, true)
        tile(3, if (recording) "Stop Rekam" else "Rekam Layar", ICON_RECORD, recording) {
            closePanel()
            if (recording) {
                startService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_STOP))
            } else {
                CaptureActivity.start(this, record = true, mic = mic)
            }
        }
        tile(3, "Mic Rekam", ICON_MIC, mic) {
            prefs.edit().putBoolean(KEY_MIC, !mic).apply()
            if (recording) toast("Berlaku untuk rekaman berikutnya")
        }
        tile(3, "Clean RAM", ICON_CLEAN, false) { cleanRam(game) { toast(it) } }
        tile(2, "Notif Masuk", ICON_BELL, false) {
            if (NoticeStore.allowed(this)) {
                closePanel()
                openNotices()
            } else {
                toast("Izinkan dulu di aplikasi jett Space: Pengaturan › Notifikasi Masuk")
            }
        }
    }

    private fun closeNotices() {
        notices?.let { windows.removeView(it) }
        notices = null
    }

    /** Daftar singkat notifikasi di atas game. Ketuk untuk menutup. */
    private fun openNotices() {
        closeNotices()
        val list = LinearLayout(ui).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(10))
            background = rounded(Color.argb(230, 0, 0, 0), 14)
            addView(text("NOTIFIKASI  •  ketuk untuk tutup", 10f, Color.LTGRAY))
            if (NoticeStore.items.isEmpty()) addView(text("Tidak ada", 11f))
            NoticeStore.items.take(5).forEach {
                addView(text("${it.app}: ${it.title} — ${it.text}", 11f).apply { maxLines = 2 })
            }
            setOnClickListener { closeNotices() }
        }
        windows.addView(list, params(dp(340), -2, Gravity.CENTER))
        notices = list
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

    private fun addSliders(body: LinearLayout) {
        val container = LinearLayout(ui).apply {
            orientation = LinearLayout.VERTICAL
        }
        fun slider(label: String, max: Int, value: Int, onChange: (Int) -> Unit) {
            val row = LinearLayout(ui).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(text(label.uppercase(Locale.US), 9f, Ink))
            row.addView(
                SeekBar(ui).apply {
                    this.max = max
                    progress = value
                    progressTintList = ColorStateList.valueOf(Ink)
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
            container.addView(row, LinearLayout.LayoutParams(-1, -2))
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
            toast("Izin belum aktif. Aktifkan di aplikasi jett Space sebelum main.")
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    /** Bar tipis di atas layar. Hanya tombol + yang menerima sentuhan. */
    private fun toggleHud() {
        applyInk()
        hud?.let {
            windows.removeView(it)
            hudButton?.let { button -> windows.removeView(button) }
            hud = null
            hudButton = null
            hudTimer = null
            hudValues.clear()
            return
        }
        val itemWidth = dp(52)
        val buttonSize = dp(24)
        val timerWidth = dp(68)
        val barWidth = itemWidth * HUD_ICONS.size + timerWidth + dp(8)
        val left = ((screenBounds().width() - barWidth - buttonSize) / 2).coerceAtLeast(0)

        val bar = LinearLayout(ui).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            background = rounded(Color.argb(170, 0, 0, 0), 6)
        }
        HUD_ICONS.forEach { path ->
            val item = LinearLayout(ui).apply { gravity = Gravity.CENTER }
            item.addView(LineIcon(ui, path), LinearLayout.LayoutParams(dp(12), dp(12)))
            val value = text("…", 9f).apply {
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                setPadding(dp(2), 0, 0, 0)
            }
            hudValues.add(value)
            item.addView(value)
            bar.addView(item, LinearLayout.LayoutParams(itemWidth, -1))
        }
        hudTimer = text(elapsed(), 9f).apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(0, 0, 0, 0)
        }
        bar.addView(hudTimer, LinearLayout.LayoutParams(timerWidth, -1))
        tickTimer()
        val button = text("+", 14f, Color.BLACK).apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
            background = rounded(Ink, 6)
            contentDescription = "Buka panel"
            setOnClickListener { openPanel() }
        }
        val barPlace = params(barWidth, buttonSize, Gravity.TOP or Gravity.LEFT, touchable = false)
        barPlace.x = left + buttonSize
        barPlace.y = dp(2)
        val buttonPlace = params(buttonSize, buttonSize, Gravity.TOP or Gravity.LEFT)
        buttonPlace.x = left
        buttonPlace.y = dp(2)
        windows.addView(bar, barPlace)
        windows.addView(button, buttonPlace)
        hud = bar
        hudButton = button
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
        // RAM, CPU, ping, baterai, suhu, jam.
        private val HUD_ICONS = listOf(
            "M3 7h18v10H3z M7 17v3 M12 17v3 M17 17v3 M7 10v4 M12 10v4 M17 10v4",
            "M7 7h10v10H7z M9 3v4 M15 3v4 M9 17v4 M15 17v4 M3 9h4 M3 15h4 M17 9h4 M17 15h4",
            "M2 9a15 15 0 0 1 20 0 M5.5 13a10 10 0 0 1 13 0 M9 16.5a5 5 0 0 1 6 0 M12 20h.01",
            "M8 6h8v15H8z M10 3h4v3",
            "M10 14V5a2 2 0 0 1 4 0v9a4 4 0 1 1-4 0z",
            "M12 3a9 9 0 1 0 0.01 0z M12 7v5l3 2",
        )
        private const val ICON_BLOCK = "M12 3a9 9 0 1 0 0.01 0z M5.6 5.6l12.8 12.8"
        private const val ICON_HEAT = "M12 3l10 18H2z M12 10v5 M12 18h.01"
        private const val ICON_SNOW = "M12 2v20 M3.5 7l17 10 M20.5 7l-17 10"
        private val METAL = Color.rgb(190, 190, 190)
        private val DANGER = Color.rgb(170, 170, 170)

        private const val ICON_INFO = "M12 3a9 9 0 1 0 0.01 0z M12 11v6 M12 7.5h.01"
        private const val ICON_MOON = "M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z"
        private const val ICON_ROTATE = "M5 9a8 8 0 0 1 14-2 M19 3v4h-4 M19 15a8 8 0 0 1-14 2 M5 21v-4h4"
        private const val ICON_SUN = "M12 8a4 4 0 1 0 0.01 0z M12 2v2 M12 20v2 M2 12h2 M20 12h2 M5 5l1.5 1.5 M17.5 17.5L19 19 M19 5l-1.5 1.5 M6.5 17.5L5 19"
        private const val ICON_SCREEN = "M3 5h18v12H3z M9 21h6 M12 17v4"
        private const val ICON_AWAKE = "M2 12c3-5 6-7 10-7s7 2 10 7c-3 5-6 7-10 7s-7-2-10-7z M12 9a3 3 0 1 0 0.01 0z"

        private const val ICON_CAMERA = "M3 8h4l2-3h6l2 3h4v11H3z M12 10a3.5 3.5 0 1 0 0.01 0z"
        private const val ICON_RECORD = "M12 3a9 9 0 1 0 0.01 0z M12 8a4 4 0 1 0 0.01 0z"
        private const val ICON_MIC = "M9 5a3 3 0 0 1 6 0v6a3 3 0 0 1-6 0z M5 11a7 7 0 0 0 14 0 M12 18v3"
        private const val ICON_CLEAN = "M14 3l-4 9 M6 12h10l2 9H5z M10 16v5 M14 16v5"
        private const val ICON_BELL = "M6 16V10a6 6 0 0 1 12 0v6l2 2H4z M10 21h4"
        private const val KEY_MIC = "record_mic"
        const val KEY_SOUND = "launch_sound"

        const val EXTRA_GAME = "game"
        private val CATEGORIES = listOf("MONITOR", "LAYAR", "FOKUS", "ALAT")
        const val KEY_INK = "ink"
        const val KEY_GAUGES = "gauges"
        const val KEY_OPACITY = "opacity"

        fun style(context: Context): SharedPreferences = context.getSharedPreferences("overlay", Context.MODE_PRIVATE)

        fun setInk(context: Context, color: Int) = style(context).edit().putInt(KEY_INK, color).apply()

        fun start(context: Context, game: String? = null) {
            context.startForegroundService(Intent(context, OverlayService::class.java).putExtra(EXTRA_GAME, game))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
