package com.so2.toolkit

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.math.max
import kotlin.math.roundToInt

/** Оверлей-монитор: FPS / CPU / GPU / температура. Плашку можно свободно таскать пальцем. */
class MonitorService : Service() {

    companion object {
        const val ACTION_STOP = "com.so2.toolkit.STOP_MONITOR"
        private const val CHANNEL_ID = "monitor"
        private const val NOTIF_ID = 1002

        @Volatile
        var running = false
    }

    private val main = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private var wm: WindowManager? = null
    private var view: MonitorView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var cfg = MonitorConfig()
    private var last: Sample? = null

    @Volatile
    private var alive = false
    private var worker: Thread? = null

    private var startX = 0
    private var startY = 0

    // Запасной FPS: частота экрана (если игру в SurfaceFlinger найти не удалось).
    @Volatile
    private var displayFps = 0f
    private var needDisplay = false
    private var cbRunning = false
    private var frames = 0
    private var lastT = 0L

    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!alive || !needDisplay) {
                cbRunning = false
                frames = 0
                lastT = 0L
                return
            }
            if (lastT == 0L) {
                lastT = frameTimeNanos
                frames = 0
            } else {
                frames++
                val dt = frameTimeNanos - lastT
                if (dt >= 1_000_000_000L) {
                    displayFps = frames * 1e9f / dt
                    frames = 0
                    lastT = frameTimeNanos
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key.startsWith("mon_")) main.post { applyConfig() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs.get(this)
        createChannel()
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        cfg = MonitorConfig.load(prefs)
        if (!addOverlay()) {
            stopSelf()
            return
        }
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        running = true
        alive = true
        applyConfig()
        startWorker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        alive = false
        running = false
        worker?.interrupt()
        main.removeCallbacksAndMessages(null)
        if (::prefs.isInitialized) prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        removeOverlay()
        super.onDestroy()
    }

    // ───────────── окно ─────────────

    private fun addOverlay(): Boolean {
        if (!Settings.canDrawOverlays(this)) return false
        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        val v = MonitorView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Без FLAG_NOT_TOUCHABLE: плашку нужно таскать. Касания мимо неё уходят в игру.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = cfg.x
        params.y = cfg.y
        if (Build.VERSION.SDK_INT >= 30) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        params.title = "so2-monitor"

        v.onDragStart = {
            startX = params.x
            startY = params.y
        }
        v.onDrag = { dx, dy ->
            params.x = clampX(startX + dx)
            params.y = clampY(startY + dy)
            try {
                manager.updateViewLayout(v, params)
            } catch (_: Throwable) {
            }
        }
        v.onDragEnd = {
            prefs.edit().putInt("mon_x", params.x).putInt("mon_y", params.y).apply()
        }

        return try {
            manager.addView(v, params)
            wm = manager
            view = v
            lp = params
            true
        } catch (t: Throwable) {
            false
        }
    }

    private fun removeOverlay() {
        try {
            view?.let { wm?.removeView(it) }
        } catch (_: Throwable) {
        }
        view = null
    }

    @Suppress("DEPRECATION")
    private fun screenSize(): Pair<Int, Int> {
        val dm = DisplayMetrics()
        wm?.defaultDisplay?.getRealMetrics(dm)
        return dm.widthPixels to dm.heightPixels
    }

    private fun clampX(x: Int): Int {
        val (w, _) = screenSize()
        val vw = view?.width ?: 0
        return x.coerceIn(0, max(0, w - vw))
    }

    private fun clampY(y: Int): Int {
        val (_, h) = screenSize()
        val vh = view?.height ?: 0
        return y.coerceIn(0, max(0, h - vh))
    }

    // ───────────── конфиг и отрисовка ─────────────

    private fun applyConfig() {
        val v = view ?: return
        val params = lp ?: return
        cfg = MonitorConfig.load(prefs)
        v.alpha = cfg.opacity.coerceIn(10, 100) / 100f
        render()
        if (params.x != cfg.x || params.y != cfg.y) {
            params.x = cfg.x
            params.y = cfg.y
            try {
                wm?.updateViewLayout(v, params)
            } catch (_: Throwable) {
            }
        }
    }

    private fun render() {
        val v = view ?: return
        val s = last
        val rows = ArrayList<MonitorRow>()

        if (cfg.fps) {
            val text = when {
                s != null && s.fps != null && s.fpsIsGame -> "${s.fps.roundToInt()}"
                displayFps > 0f -> "${displayFps.roundToInt()}*"
                else -> "—"
            }
            rows += MonitorRow("FPS", text)
        }
        if (cfg.cpu) rows += MonitorRow("CPU", s?.cpu?.let { "$it%" } ?: "—")
        if (cfg.gpu) rows += MonitorRow("GPU", s?.gpu?.let { "$it%" } ?: "—")
        if (cfg.temp) {
            rows += MonitorRow("ТЕМП", s?.cpuTemp?.let { "${it.roundToInt()}°" } ?: "—")
            rows += MonitorRow("АКБ", s?.battTemp?.let { "${it.roundToInt()}°" } ?: "—")
        }
        if (rows.isEmpty()) rows += MonitorRow("MON", "—")

        v.setData(rows, cfg.textSize.coerceIn(8, 28), Color.parseColor("#D0BCFF"))

        needDisplay = cfg.fps && (s == null || !s.fpsIsGame)
        if (needDisplay && !cbRunning) {
            cbRunning = true
            lastT = 0L
            frames = 0
            Choreographer.getInstance().postFrameCallback(frameCb)
        }
    }

    // ───────────── замеры в фоне ─────────────

    private fun startWorker() {
        worker = Thread {
            val sampler = MonitorSampler(applicationContext)
            while (alive) {
                val t0 = SystemClock.elapsedRealtime()
                val c = MonitorConfig.load(prefs)
                val s = try {
                    sampler.sample(c)
                } catch (t: Throwable) {
                    null
                }
                if (!alive) break
                main.post {
                    if (alive) {
                        last = s
                        render()
                    }
                }
                val dt = SystemClock.elapsedRealtime() - t0
                try {
                    Thread.sleep(max(300L, 1000L - dt))
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.also {
            it.isDaemon = true
            it.name = "so2-monitor"
            it.start()
        }
    }

    // ───────────── уведомление ─────────────

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "Монитор", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
    }

    private fun buildNotification(): Notification {
        val stopPi = PendingIntent.getService(
            this, 2,
            Intent(this, MonitorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 3,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Монитор включён")
            .setContentText("Нажми «Выключить», чтобы убрать плашку")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(0, "Выключить", stopPi)
            .build()
    }
}
