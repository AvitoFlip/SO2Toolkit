package com.so2.toolkit

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.SystemClock
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import kotlin.math.max

/** Настройки плашки-монитора. Позиция (x, y) — в пикселях экрана. */
data class MonitorConfig(
    val fps: Boolean = true,
    val cpu: Boolean = true,
    val gpu: Boolean = true,
    val temp: Boolean = true,
    val opacity: Int = 85,
    val textSize: Int = 13,
    val x: Int = DEF_X,
    val y: Int = DEF_Y
) {
    fun save(p: SharedPreferences) {
        p.edit()
            .putBoolean("mon_fps", fps)
            .putBoolean("mon_cpu", cpu)
            .putBoolean("mon_gpu", gpu)
            .putBoolean("mon_temp", temp)
            .putInt("mon_opacity", opacity)
            .putInt("mon_text", textSize)
            .putInt("mon_x", x)
            .putInt("mon_y", y)
            .apply()
    }

    companion object {
        const val DEF_X = 24
        const val DEF_Y = 140

        fun load(p: SharedPreferences): MonitorConfig {
            val d = MonitorConfig()
            return MonitorConfig(
                fps = p.getBoolean("mon_fps", d.fps),
                cpu = p.getBoolean("mon_cpu", d.cpu),
                gpu = p.getBoolean("mon_gpu", d.gpu),
                temp = p.getBoolean("mon_temp", d.temp),
                opacity = p.getInt("mon_opacity", d.opacity),
                textSize = p.getInt("mon_text", d.textSize),
                x = p.getInt("mon_x", d.x),
                y = p.getInt("mon_y", d.y)
            )
        }
    }
}

class MonitorRow(val label: String, val value: String)

/**
 * Плашка с метриками. Сама рисует текст и сама обрабатывает перетаскивание:
 * наружу отдаёт смещение пальца относительно точки касания.
 */
class MonitorView(context: Context) : View(context) {

    private var rows: List<MonitorRow> = emptyList()
    private var textPx = 0f
    private val dens = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 14, 12, 18) }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D0BCFF")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val rect = RectF()
    private var labelW = 0f
    private var valueW = 0f

    var onDragStart: (() -> Unit)? = null
    var onDrag: ((Int, Int) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null
    private var downX = 0f
    private var downY = 0f

    fun setData(newRows: List<MonitorRow>, textSizeSp: Int, accent: Int) {
        rows = newRows
        textPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, textSizeSp.toFloat(), resources.displayMetrics
        )
        labelPaint.textSize = textPx * 0.85f
        valuePaint.textSize = textPx
        labelPaint.color = accent
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val pad = 10f * dens
        val gap = 8f * dens
        labelW = rows.maxOfOrNull { labelPaint.measureText(it.label) } ?: 0f
        // Минимальная ширина значения — чтобы плашка не «дрожала», когда 9 → 10.
        valueW = max(rows.maxOfOrNull { valuePaint.measureText(it.value) } ?: 0f, valuePaint.measureText("100%"))
        val lineH = textPx * 1.4f
        val w = pad * 2 + labelW + gap + valueW
        val h = pad * 2 + lineH * max(rows.size, 1)
        setMeasuredDimension(w.toInt() + 1, h.toInt() + 1)
    }

    override fun onDraw(canvas: Canvas) {
        val pad = 10f * dens
        val gap = 8f * dens
        val lineH = textPx * 1.4f
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, 12f * dens, 12f * dens, bgPaint)
        rows.forEachIndexed { i, r ->
            val baseline = pad + lineH * (i + 1) - (lineH - textPx) / 2f - valuePaint.descent()
            canvas.drawText(r.label, pad, baseline, labelPaint)
            canvas.drawText(r.value, pad + labelW + gap, baseline, valuePaint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                onDragStart?.invoke()
            }
            MotionEvent.ACTION_MOVE -> onDrag?.invoke((e.rawX - downX).toInt(), (e.rawY - downY).toInt())
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onDragEnd?.invoke()
        }
        return true
    }
}

/** Один замер. null — значение недоступно на этом устройстве / без Shizuku. */
data class Sample(
    val fps: Float?,
    val fpsIsGame: Boolean,
    val cpu: Int?,
    val gpu: Int?,
    val cpuTemp: Float?,
    val battTemp: Float?
)

/**
 * Собирает метрики. Всё, что требует прав shell (SurfaceFlinger, /proc/stat, kgsl, thermal),
 * читается через Shizuku; без неё те же команды запускаются от имени приложения
 * и на большинстве прошивок вернут пустоту — тогда показывается «—».
 */
class MonitorSampler(private val ctx: Context) {

    private var prevTotal = 0L
    private var prevIdle = 0L
    private var layer: String? = null
    private var lastDiscover = 0L

    fun sample(c: MonitorConfig): Sample {
        val viaShizuku = Shell.ready()

        var fps: Float? = null
        var isGame = false
        if (c.fps) {
            val now = SystemClock.elapsedRealtime()
            if (layer == null && now - lastDiscover > 5000) {
                lastDiscover = now
                layer = findLayer(viaShizuku)
            }
            val l = layer
            if (l != null) {
                val out = run("dumpsys SurfaceFlinger --latency '${l.replace("'", "'\\''")}'", viaShizuku)
                val f = fpsFrom(out)
                if (f == null) {
                    layer = null
                } else {
                    fps = f
                    isGame = true
                }
            }
        }

        var cpu: Int? = null
        var gpu: Int? = null
        var cpuTemp: Float? = null
        if (c.cpu || c.gpu || c.temp) {
            val sections = parse(run(buildScript(c), viaShizuku))
            if (c.cpu) cpu = cpuLoad(sections["stat"])
            if (c.gpu) gpu = gpuLoad(sections)
            if (c.temp) cpuTemp = cpuTemperature(sections["thermal"])
        }
        val batt = if (c.temp) batteryTemp() else null
        return Sample(fps, isGame, cpu, gpu, cpuTemp, batt)
    }

    // ───────────── shell ─────────────

    private fun buildScript(c: MonitorConfig): String {
        val sb = StringBuilder()
        if (c.cpu) sb.append("echo '@stat'; head -n 1 /proc/stat\n")
        if (c.gpu) {
            sb.append("echo '@gpu'; cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage\n")
            sb.append("echo '@gpubusy'; cat /sys/class/kgsl/kgsl-3d0/gpubusy\n")
            sb.append("echo '@mali'; cat /sys/class/misc/mali0/device/utilisation; cat /sys/kernel/gpu/gpu_busy\n")
        }
        if (c.temp) {
            sb.append("echo '@thermal'; for z in /sys/class/thermal/thermal_zone*; do ")
            sb.append("t=$(cat \$z/type); v=$(cat \$z/temp); echo \"\$t=\$v\"; done\n")
        }
        return sb.toString()
    }

    private fun run(script: String, viaShizuku: Boolean): String {
        val full = "( $script ) 2>/dev/null"
        return if (viaShizuku) {
            Shell.exec(full).out
        } else {
            try {
                val p = Runtime.getRuntime().exec(arrayOf("sh", "-c", full))
                val out = p.inputStream.bufferedReader().readText()
                p.waitFor()
                out
            } catch (t: Throwable) {
                ""
            }
        }
    }

    private fun parse(out: String): Map<String, List<String>> {
        val map = HashMap<String, MutableList<String>>()
        var cur: MutableList<String>? = null
        for (raw in out.lines()) {
            val line = raw.trim()
            if (line.startsWith("@")) {
                cur = map.getOrPut(line.substring(1)) { ArrayList() }
            } else if (line.isNotEmpty()) {
                cur?.add(line)
            }
        }
        return map
    }

    // ───────────── FPS ─────────────

    private fun findLayer(viaShizuku: Boolean): String? {
        val out = run("dumpsys SurfaceFlinger --list | grep -F '${ToolkitState.GAME}' | grep -v -i background", viaShizuku)
        val lines = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return lines.firstOrNull { it.contains("SurfaceView", ignoreCase = true) } ?: lines.firstOrNull()
    }

    /** Вывод `dumpsys SurfaceFlinger --latency`: 1-я строка — период, дальше тройки таймстемпов (нс). */
    private fun fpsFrom(out: String): Float? {
        val ts = ArrayList<Long>()
        val lines = out.lines()
        for (i in 1 until lines.size) {
            val parts = lines[i].trim().split(Regex("\\s+"))
            if (parts.size < 3) continue
            val v = parts[1].toLongOrNull() ?: continue
            if (v <= 0L || v == Long.MAX_VALUE) continue
            ts.add(v)
        }
        if (ts.size < 2) return null
        val last = ts.maxOrNull() ?: return null
        val now = System.nanoTime()
        if (now - last > 2_500_000_000L) return 0f // игра свёрнута или стоит на паузе
        val window = ts.filter { it >= last - 1_000_000_000L }.sorted()
        if (window.size < 2) return null
        val span = window.last() - window.first()
        if (span <= 0L) return null
        return ((window.size - 1) * 1e9f / span).coerceIn(0f, 240f)
    }

    // ───────────── CPU / GPU ─────────────

    private fun cpuLoad(lines: List<String>?): Int? {
        val line = lines?.firstOrNull { it.startsWith("cpu") } ?: return null
        val n = line.split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (n.size < 5) return null
        val total = n.take(8).sum()
        val idle = n[3] + n[4]
        val dTotal = total - prevTotal
        val dIdle = idle - prevIdle
        val first = prevTotal == 0L
        prevTotal = total
        prevIdle = idle
        if (first || dTotal <= 0L) return null
        return (((dTotal - dIdle) * 100f) / dTotal).toInt().coerceIn(0, 100)
    }

    private fun firstInt(lines: List<String>?): Int? {
        val l = lines ?: return null
        for (s in l) {
            val m = Regex("\\d+").find(s)
            if (m != null) return m.value.toIntOrNull()
        }
        return null
    }

    private fun gpuLoad(s: Map<String, List<String>>): Int? {
        firstInt(s["gpu"])?.let { return it.coerceIn(0, 100) }
        val pair = s["gpubusy"]?.firstOrNull()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }
        if (pair != null && pair.size >= 2 && pair[1] > 0L) {
            return ((pair[0] * 100f) / pair[1]).toInt().coerceIn(0, 100)
        }
        firstInt(s["mali"])?.let { return it.coerceIn(0, 100) }
        return null
    }

    // ───────────── температура ─────────────

    private val cpuZone = Regex("cpu|soc|mtktscpu|cluster|big|little|tsens_tz_sensor")
    private val badZone = Regex("gpu|battery|batt|skin|xo|pa-|bms|usb|quiet|wifi|modem|mdm|pm8|pmic|charger|flash")

    private fun normTemp(raw: Double): Double? {
        val v = when {
            raw >= 1000.0 -> raw / 1000.0
            raw >= 150.0 -> raw / 10.0
            else -> raw
        }
        return if (v in 10.0..120.0) v else null
    }

    private fun cpuTemperature(lines: List<String>?): Float? {
        if (lines == null) return null
        var best: Double? = null
        for (l in lines) {
            val i = l.indexOf('=')
            if (i <= 0) continue
            val type = l.substring(0, i).lowercase()
            if (!cpuZone.containsMatchIn(type) || badZone.containsMatchIn(type)) continue
            val raw = l.substring(i + 1).trim().toDoubleOrNull() ?: continue
            val t = normTemp(raw) ?: continue
            if (best == null || t > best) best = t
        }
        return best?.toFloat()
    }

    private fun batteryTemp(): Float? {
        val i: Intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return if (t == Int.MIN_VALUE) null else t / 10f
    }
}
