package com.so2.toolkit

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.DisplayMetrics
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : Activity() {

    companion object {
        private const val GAME = "com.axlebolt.standoff2"
        private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
        private const val REQ_SHIZUKU = 100
        private const val REQ_NOTIF = 101
    }

    private lateinit var ui: Ui
    private lateinit var prefs: SharedPreferences
    private lateinit var cfg: CrosshairConfig

    private lateinit var preview: CrosshairView
    private lateinit var swOverlay: Switch
    private lateinit var swOutline: Switch
    private lateinit var spStyle: Spinner
    private lateinit var spColor: Spinner
    private lateinit var editHex: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvPhys: TextView
    private lateinit var tvTarget: TextView
    private lateinit var tvLog: TextView
    private lateinit var editW: EditText
    private lateinit var editH: EditText
    private lateinit var editDpi: EditText
    private lateinit var rowCustom: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private val seeks = mutableMapOf<String, SeekHandle>()
    private var guard = false
    private var hexGuard = false
    private var physW = 0
    private var physH = 0
    private var physDpi = 0

    private val styleNames = listOf("Крест", "Т-образный", "Точка", "Крест + точка", "Круг", "Круг + точка")
    private val colorNames = listOf("Зелёный", "Красный", "Голубой", "Белый", "Жёлтый", "Розовый", "Оранжевый", "Свой (HEX)")
    private val colorValues = intArrayOf(
        Color.parseColor("#00FF00"), Color.parseColor("#FF2D2D"), Color.parseColor("#00E5FF"),
        Color.parseColor("#FFFFFF"), Color.parseColor("#FFEB3B"), Color.parseColor("#FF4DFF"),
        Color.parseColor("#FF9800")
    )
    private val aspectNames = listOf(
        "Оригинал (только масштаб)", "4:3", "5:4", "16:10", "3:2", "Свои W×H"
    )
    private val aspectRatios = listOf(0.0, 4.0 / 3, 5.0 / 4, 16.0 / 10, 3.0 / 2, 0.0)
    private val animNames = listOf("1x (по умолчанию)", "0.5x", "0.25x", "Выкл")
    private val animValues = listOf("1.0", "0.5", "0.25", "0")

    private val binderReceived = Shizuku.OnBinderReceivedListener { runOnUiThread { onShizukuChanged() } }
    private val binderDead = Shizuku.OnBinderDeadListener { runOnUiThread { onShizukuChanged() } }
    private val permResult = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { onShizukuChanged() }
    }

    // ───────────────────────── lifecycle ─────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        prefs = Prefs.get(this)
        cfg = CrosshairConfig.load(prefs)

        val root = ui.vbox().apply { setPadding(ui.dp(14), ui.dp(16), ui.dp(14), ui.dp(32)) }
        root.addView(ui.text("SO2 Toolkit", 26f, Theme.TEXT, true))
        root.addView(ui.hint("Standoff 2: прицел, разрешение, отклик — через Shizuku / ADB"))

        buildStatusCard(root)
        buildCrosshairCard(root)
        buildResolutionCard(root)
        buildTouchCard(root)
        buildQuickCard(root)
        buildLogCard(root)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Theme.BG)
            addView(root)
        })

        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
            Shizuku.addRequestPermissionResultListener(permResult)
        } catch (t: Throwable) {
            log("Shizuku: ${t.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        guard = true
        swOverlay.isChecked = OverlayService.running
        guard = false
        refreshPhysical()
    }

    override fun onDestroy() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permResult)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    private fun onShizukuChanged() {
        refreshStatus()
        refreshPhysical()
    }

    // ───────────────────────── cards ─────────────────────────

    private fun buildStatusCard(root: LinearLayout) {
        val c = ui.card("⚙️ Подключение")
        tvStatus = ui.text("…", 14f)
        c.addView(tvStatus)
        c.addView(ui.button("Запросить доступ Shizuku", primary = true) { requestShizuku() })
        c.addView(ui.row(
            ui.button("Открыть Shizuku") { openShizuku() },
            ui.button("Оверлей-право") { openOverlaySettings() }
        ))
        c.addView(ui.button("Выдать права приложению (Shizuku)") { grantSelfPermissions() })
        c.addView(ui.hint("Без Shizuku приложение само команды не выполняет: оно копирует готовые ADB-команды (карточка «Лог / ADB» внизу), которые запускаются с ПК."))
        root.addView(c)
    }

    private fun buildCrosshairCard(root: LinearLayout) {
        val c = ui.card("🎯 Прицел (оверлей)")

        preview = CrosshairView(this).apply {
            config = cfg
            fixedUnit = realMinSide() / 1000f
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2B3340"))
                cornerRadius = ui.dp(10).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(MATCH, ui.dp(170)).apply { topMargin = ui.dp(8) }
        }
        c.addView(preview)

        swOverlay = ui.toggle("Показывать прицел поверх игры", OverlayService.running) { on ->
            if (guard) return@toggle
            if (on) {
                if (!startOverlay()) {
                    guard = true
                    swOverlay.isChecked = false
                    guard = false
                }
            } else {
                stopOverlay()
            }
        }
        c.addView(swOverlay)
        c.addView(ui.hint("Размеры задаются в ‰ от меньшей стороны экрана — прицел сам подстраивается под любое разрешение и поворот и всегда стоит по центру."))

        c.addView(ui.text("Стиль", 13f))
        spStyle = ui.spinner(styleNames, cfg.style) { i ->
            if (i != cfg.style) mutate { it.copy(style = i) }
        }
        c.addView(spStyle)

        c.addView(ui.text("Цвет", 13f))
        val presetIdx = colorValues.indexOfFirst { (it and 0xFFFFFF) == (cfg.color and 0xFFFFFF) }
        spColor = ui.spinner(colorNames, if (presetIdx >= 0) presetIdx else colorNames.size - 1) { i ->
            if (i < colorValues.size) {
                mutate { it.copy(color = colorValues[i]) }
                setHex(colorValues[i])
            }
        }
        c.addView(spColor)
        editHex = ui.edit("HEX, например 00FF00", hexOf(cfg.color))
        editHex.onChanged { s ->
            if (!hexGuard) {
                val t = s.trim().removePrefix("#")
                if (t.length == 6) {
                    try {
                        val col = Color.parseColor("#$t")
                        mutate { it.copy(color = col) }
                    } catch (_: IllegalArgumentException) {
                    }
                }
            }
        }
        c.addView(editHex)

        fun addSeek(
            key: String, title: String, lo: Int, hi: Int, value: Int,
            suffix: String = "", upd: (CrosshairConfig, Int) -> CrosshairConfig
        ) {
            val h = ui.seek(title, lo, hi, value, suffix) { v -> mutate { upd(it, v) } }
            seeks[key] = h
            c.addView(h.view)
        }
        addSeek("len", "Длина линий", 1, 100, cfg.length) { x, v -> x.copy(length = v) }
        addSeek("th", "Толщина", 1, 20, cfg.thickness) { x, v -> x.copy(thickness = v) }
        addSeek("gap", "Зазор в центре", 0, 60, cfg.gap) { x, v -> x.copy(gap = v) }
        addSeek("dot", "Размер точки", 1, 30, cfg.dot) { x, v -> x.copy(dot = v) }
        addSeek("rad", "Радиус круга", 5, 100, cfg.radius) { x, v -> x.copy(radius = v) }
        addSeek("op", "Прозрачность", 10, 100, cfg.opacity, "%") { x, v -> x.copy(opacity = v) }
        addSeek("ox", "Смещение X", -100, 100, cfg.offsetX) { x, v -> x.copy(offsetX = v) }
        addSeek("oy", "Смещение Y", -100, 100, cfg.offsetY) { x, v -> x.copy(offsetY = v) }

        swOutline = ui.toggle("Чёрная обводка", cfg.outline) { on -> mutate { it.copy(outline = on) } }
        c.addView(swOutline)

        c.addView(ui.button("Сбросить прицел") {
            cfg = CrosshairConfig()
            cfg.save(prefs)
            preview.config = cfg
            spStyle.setSelection(cfg.style)
            spColor.setSelection(0)
            setHex(cfg.color)
            seeks["len"]?.set(cfg.length)
            seeks["th"]?.set(cfg.thickness)
            seeks["gap"]?.set(cfg.gap)
            seeks["dot"]?.set(cfg.dot)
            seeks["rad"]?.set(cfg.radius)
            seeks["op"]?.set(cfg.opacity)
            seeks["ox"]?.set(cfg.offsetX)
            seeks["oy"]?.set(cfg.offsetY)
            swOutline.isChecked = cfg.outline
        })
        root.addView(c)
    }

    private fun buildResolutionCard(root: LinearLayout) {
        val c = ui.card("📐 Разрешение / растяжка")
        tvPhys = ui.text("Физическое: …", 13f)
        c.addView(tvPhys)

        c.addView(ui.text("Пропорции", 13f))
        c.addView(ui.spinner(aspectNames, prefs.getInt("res_aspect", 0)) { i ->
            prefs.edit().putInt("res_aspect", i).apply()
            if (::rowCustom.isInitialized) {
                rowCustom.visibility = if (i == 5) android.view.View.VISIBLE else android.view.View.GONE
            }
            updateTarget()
        })

        c.addView(ui.seek("Масштаб разрешения (FPS)", 50, 100, prefs.getInt("res_scale", 100), "%") { v ->
            prefs.edit().putInt("res_scale", v).apply()
            updateTarget()
        }.view)

        editW = ui.edit("Ширина W", prefs.getString("res_w", "") ?: "", InputType.TYPE_CLASS_NUMBER)
        editH = ui.edit("Высота H", prefs.getString("res_h", "") ?: "", InputType.TYPE_CLASS_NUMBER)
        editW.onChanged { prefs.edit().putString("res_w", it).apply(); updateTarget() }
        editH.onChanged { prefs.edit().putString("res_h", it).apply(); updateTarget() }
        rowCustom = ui.row(editW, editH)
        rowCustom.visibility = if (prefs.getInt("res_aspect", 0) == 5) android.view.View.VISIBLE else android.view.View.GONE
        c.addView(rowCustom)

        tvTarget = ui.text("Итог: —", 15f, Theme.ACCENT, true)
        c.addView(tvTarget)

        c.addView(ui.button("Применить разрешение", primary = true) { applyResolution() })
        c.addView(ui.button("Сбросить разрешение") { resetResolution() })
        c.addView(ui.hint("Автооткат: после применения у тебя 15 секунд, чтобы нажать «Оставить», иначе всё вернётся само. Вручную: adb shell wm size reset"))
        c.addView(ui.hint("⚠ Если прошивка не растягивает картинку, а рисует чёрные полосы — используй пропорции «Оригинал» и только масштаб."))

        c.addView(ui.text("Плотность (DPI)", 13f))
        editDpi = ui.edit("DPI, например 420", prefs.getString("res_dpi", "") ?: "", InputType.TYPE_CLASS_NUMBER)
        editDpi.onChanged { prefs.edit().putString("res_dpi", it).apply() }
        c.addView(editDpi)
        c.addView(ui.row(
            ui.button("Применить DPI") { applyDensity() },
            ui.button("Сбросить DPI") { runShell(listOf("wm density reset")) { refreshPhysical() } }
        ))
        root.addView(c)
    }

    private fun buildTouchCard(root: LinearLayout) {
        val c = ui.card("👆 Сенса / отклик")
        c.addView(ui.hint("В Android нет общей настройки чувствительности тача. Здесь то, что реально меняется через shell: скорость указателя (мышь/тачпад), задержка долгого нажатия, анимации интерфейса и игровой режим Performance. Для ключей конкретной прошивки есть своё поле ниже."))

        c.addView(ui.seek("Скорость указателя", -7, 7, prefs.getInt("t_pointer", 0)) { v ->
            prefs.edit().putInt("t_pointer", v).apply()
        }.view)
        c.addView(ui.seek("Долгое нажатие, мс (обычно 400)", 150, 800, prefs.getInt("t_longpress", 400)) { v ->
            prefs.edit().putInt("t_longpress", v).apply()
        }.view)
        c.addView(ui.text("Скорость анимаций", 13f))
        c.addView(ui.spinner(animNames, prefs.getInt("t_anim", 0)) { i ->
            prefs.edit().putInt("t_anim", i).apply()
        })
        c.addView(ui.toggle("Игровой режим Performance для Standoff 2", prefs.getBoolean("t_game", false)) { on ->
            prefs.edit().putBoolean("t_game", on).apply()
        })

        c.addView(ui.button("Применить отклик", primary = true) { runShell(touchCommands()) })

        c.addView(ui.text("Свой параметр (settings put)", 13f))
        var ns = "system"
        val nsList = listOf("system", "secure", "global")
        val keyEdit = ui.edit("ключ", "")
        val valEdit = ui.edit("значение", "")
        c.addView(ui.spinner(nsList, 0) { i -> ns = nsList[i] })
        c.addView(ui.row(keyEdit, valEdit))
        c.addView(ui.button("Применить параметр") {
            val re = Regex("[A-Za-z0-9_.\\-]+")
            val k = keyEdit.text.toString().trim()
            val v = valEdit.text.toString().trim()
            if (!re.matches(k) || !re.matches(v)) {
                toast("Только буквы, цифры и _ . -")
            } else {
                runShell(listOf("settings put $ns $k $v"))
            }
        })
        root.addView(c)
    }

    private fun buildQuickCard(root: LinearLayout) {
        val c = ui.card("🚀 Быстрый запуск")
        c.addView(ui.button("▶ Запустить Standoff 2 (с настройками отклика)", primary = true) { launchGame() })
        c.addView(ui.button("Сбросить ВСЁ (разрешение, DPI, отклик, прицел)") { resetAll() })
        root.addView(c)
    }

    private fun buildLogCard(root: LinearLayout) {
        val c = ui.card("🧾 Лог / ADB")
        c.addView(ui.button("Скопировать ADB-команды для ПК") {
            copyToClipboard(adbScript())
            toast("Скопировано. Вставь в терминал на ПК")
        })
        c.addView(ui.button("Очистить лог") { tvLog.text = "" })
        tvLog = TextView(this).apply {
            textSize = 11f
            setTextColor(Theme.SUB)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = ui.dp(8) }
        }
        c.addView(tvLog)
        root.addView(c)
    }

    // ───────────────────────── Shizuku / permissions ─────────────────────────

    private fun refreshStatus() {
        if (!::tvStatus.isInitialized) return
        val binder = try { Shizuku.pingBinder() } catch (t: Throwable) { false }
        val granted = Shell.ready()
        val shizuku = when {
            granted -> "Shizuku: подключён ✅"
            binder -> "Shizuku: запущен, нужно разрешение ⚠️"
            else -> "Shizuku: не запущен ❌"
        }
        val overlay = if (Settings.canDrawOverlays(this)) "Оверлей: разрешён ✅" else "Оверлей: нет разрешения ⚠️"
        tvStatus.text = shizuku + "\n" + overlay
    }

    private fun requestShizuku() {
        try {
            when {
                !Shizuku.pingBinder() -> toast("Сначала запусти Shizuku")
                Shizuku.isPreV11() -> toast("Нужна Shizuku версии 11+")
                Shell.ready() -> toast("Доступ уже есть")
                else -> Shizuku.requestPermission(REQ_SHIZUKU)
            }
        } catch (t: Throwable) {
            toast("Shizuku недоступен")
        }
    }

    private fun openShizuku() {
        val i = packageManager.getLaunchIntentForPackage(SHIZUKU_PKG)
        if (i == null) toast("Shizuku не установлена") else startActivity(i)
    }

    private fun openOverlaySettings() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun grantSelfPermissions() {
        val cmds = mutableListOf("appops set $packageName SYSTEM_ALERT_WINDOW allow")
        if (Build.VERSION.SDK_INT >= 33) {
            cmds += "pm grant $packageName android.permission.POST_NOTIFICATIONS"
        }
        runShell(cmds) { refreshStatus() }
    }

    // ───────────────────────── overlay ─────────────────────────

    private fun startOverlay(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            toast("Разреши показ поверх других окон")
            openOverlaySettings()
            return false
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
        startForegroundService(Intent(this, OverlayService::class.java))
        return true
    }

    private fun stopOverlay() {
        stopService(Intent(this, OverlayService::class.java))
    }

    private fun mutate(f: (CrosshairConfig) -> CrosshairConfig) {
        cfg = f(cfg)
        cfg.save(prefs)
        preview.config = cfg
    }

    private fun hexOf(color: Int): String = String.format("%06X", color and 0xFFFFFF)

    private fun setHex(color: Int) {
        hexGuard = true
        editHex.setText(hexOf(color))
        hexGuard = false
    }

    @Suppress("DEPRECATION")
    private fun realMinSide(): Int {
        val dm = DisplayMetrics()
        windowManager.defaultDisplay.getRealMetrics(dm)
        return min(dm.widthPixels, dm.heightPixels)
    }

    // ───────────────────────── resolution ─────────────────────────

    @Suppress("DEPRECATION")
    private fun refreshPhysical() {
        thread {
            var w = 0
            var h = 0
            var dpi = 0
            if (Shell.ready()) {
                val r = Shell.exec("wm size")
                Regex("Physical size:\\s*(\\d+)x(\\d+)").find(r.out)?.let {
                    w = it.groupValues[1].toInt()
                    h = it.groupValues[2].toInt()
                }
                val d = Shell.exec("wm density")
                Regex("Physical density:\\s*(\\d+)").find(d.out)?.let {
                    dpi = it.groupValues[1].toInt()
                }
            }
            if (w == 0 || h == 0) {
                val dm = DisplayMetrics()
                windowManager.defaultDisplay.getRealMetrics(dm)
                w = min(dm.widthPixels, dm.heightPixels)
                h = max(dm.widthPixels, dm.heightPixels)
                dpi = dm.densityDpi
            }
            runOnUiThread {
                physW = w
                physH = h
                physDpi = dpi
                if (::tvPhys.isInitialized) tvPhys.text = "Физическое: ${w}x${h}, ${dpi} dpi"
                updateTarget()
            }
        }
    }

    private fun even(v: Double): Int {
        val r = v.roundToInt()
        return r - (r % 2)
    }

    private fun computeTarget(): Pair<Int, Int>? {
        val idx = prefs.getInt("res_aspect", 0)
        if (idx == 5) {
            if (!::editW.isInitialized) return null
            val w = editW.text.toString().toIntOrNull() ?: return null
            val h = editH.text.toString().toIntOrNull() ?: return null
            return w to h
        }
        if (physW <= 0 || physH <= 0) return null
        val ratio = aspectRatios[idx]
        var bw = physW.toDouble()
        var bh = physH.toDouble()
        if (ratio > 0.0) {
            // короткая сторона остаётся, длинная считается по выбранным пропорциям
            if (physW <= physH) bh = physW * ratio else bw = physH * ratio
        }
        val s = prefs.getInt("res_scale", 100) / 100.0
        return even(bw * s) to even(bh * s)
    }

    private fun updateTarget() {
        if (!::tvTarget.isInitialized) return
        val t = computeTarget()
        tvTarget.text = if (t == null) "Итог: —" else "Итог: ${t.first}x${t.second}"
    }

    private fun applyResolution() {
        val t = computeTarget()
        if (t == null) {
            toast("Размер не определён")
            return
        }
        val (w, h) = t
        if (w < 320 || h < 320) {
            toast("Слишком маленькое разрешение")
            return
        }
        if (!Shell.ready()) {
            runShell(listOf("wm size ${w}x${h}"))
            return
        }
        thread {
            val r = sh("wm size ${w}x${h}")
            runOnUiThread {
                if (r.ok) {
                    showRevertDialog("Оставить разрешение ${w}x${h}?") { runShell(listOf("wm size reset")) { refreshPhysical() } }
                } else {
                    toast("Не удалось: ${r.err}")
                }
            }
        }
    }

    private fun resetResolution() {
        runShell(listOf("wm size reset")) { refreshPhysical() }
    }

    private fun applyDensity() {
        val d = editDpi.text.toString().toIntOrNull()
        if (d == null || d < 120 || d > 800) {
            toast("DPI от 120 до 800")
            return
        }
        if (!Shell.ready()) {
            runShell(listOf("wm density $d"))
            return
        }
        thread {
            val r = sh("wm density $d")
            runOnUiThread {
                if (r.ok) {
                    showRevertDialog("Оставить плотность $d dpi?") { runShell(listOf("wm density reset")) { refreshPhysical() } }
                } else {
                    toast("Не удалось: ${r.err}")
                }
            }
        }
    }

    private fun showRevertDialog(title: String, revert: () -> Unit) {
        var left = 15
        val msg = { "Если экран стал неудобным — просто подожди, всё вернётся само через $left с." }
        val dlg = AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(msg())
            .setCancelable(false)
            .setPositiveButton("Оставить") { _, _ -> }
            .setNegativeButton("Вернуть сейчас") { _, _ -> revert() }
            .create()
        val tick = object : Runnable {
            override fun run() {
                left--
                try {
                    if (left <= 0) {
                        dlg.dismiss()
                        revert()
                    } else {
                        dlg.setMessage(msg())
                        handler.postDelayed(this, 1000)
                    }
                } catch (t: Throwable) {
                    revert()
                }
            }
        }
        dlg.setOnDismissListener { handler.removeCallbacks(tick) }
        try {
            dlg.show()
            handler.postDelayed(tick, 1000)
        } catch (t: Throwable) {
            revert()
        }
    }

    // ───────────────────────── touch / response ─────────────────────────

    private fun touchCommands(): List<String> {
        val anim = animValues[prefs.getInt("t_anim", 0).coerceIn(0, animValues.size - 1)]
        val l = mutableListOf(
            "settings put system pointer_speed ${prefs.getInt("t_pointer", 0)}",
            "settings put secure long_press_timeout ${prefs.getInt("t_longpress", 400)}",
            "settings put global window_animation_scale $anim",
            "settings put global transition_animation_scale $anim",
            "settings put global animator_duration_scale $anim"
        )
        if (prefs.getBoolean("t_game", false)) l += "cmd game mode performance $GAME"
        return l
    }

    private fun resetCommands(): List<String> = listOf(
        "wm size reset",
        "wm density reset",
        "settings put system pointer_speed 0",
        "settings put secure long_press_timeout 400",
        "settings put global window_animation_scale 1.0",
        "settings put global transition_animation_scale 1.0",
        "settings put global animator_duration_scale 1.0",
        "cmd game mode standard $GAME"
    )

    private fun launchGame() {
        val intent = packageManager.getLaunchIntentForPackage(GAME)
        if (intent == null) {
            toast("Standoff 2 не найден на устройстве")
            return
        }
        if (Shell.ready()) thread { touchCommands().forEach { sh(it) } }
        startActivity(intent)
    }

    private fun resetAll() {
        stopOverlay()
        guard = true
        swOverlay.isChecked = false
        guard = false
        runShell(resetCommands()) { refreshPhysical() }
    }

    private fun adbScript(): String {
        val sb = StringBuilder("# Выполни на ПК (отладка по USB включена):\n")
        computeTarget()?.let { sb.append("adb shell wm size ${it.first}x${it.second}\n") }
        val d = editDpi.text.toString().toIntOrNull()
        if (d != null && d in 120..800) sb.append("adb shell wm density $d\n")
        touchCommands().forEach { sb.append("adb shell $it\n") }
        sb.append("\n# Сброс:\n")
        resetCommands().forEach { sb.append("adb shell $it\n") }
        return sb.toString()
    }

    // ───────────────────────── shell helpers ─────────────────────────

    /** Только из фонового потока. */
    private fun sh(cmd: String): Shell.Result {
        log("$ $cmd")
        val r = Shell.exec(cmd)
        if (r.out.isNotEmpty()) log(r.out)
        if (r.err.isNotEmpty()) log("! ${r.err}")
        return r
    }

    private fun runShell(cmds: List<String>, after: () -> Unit = {}) {
        if (!Shell.ready()) {
            val script = cmds.joinToString("\n") { "adb shell $it" }
            cmds.forEach { log("adb shell $it") }
            copyToClipboard(script)
            toast("Shizuku не подключён — ADB-команды скопированы в буфер")
            return
        }
        thread {
            cmds.forEach { sh(it) }
            runOnUiThread {
                toast("Готово")
                after()
            }
        }
    }

    private fun log(s: String) {
        runOnUiThread {
            if (::tvLog.isInitialized) {
                tvLog.append(s + "\n")
                if (tvLog.length() > 6000) tvLog.text = tvLog.text.takeLast(4000)
            }
        }
    }

    private fun copyToClipboard(s: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("adb", s))
    }

    private fun toast(s: String) {
        runOnUiThread { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
    }

    private fun EditText.onChanged(block: (String) -> Unit) {
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                block(s?.toString() ?: "")
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }
}
