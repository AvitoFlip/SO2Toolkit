package com.so2.toolkit

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val TAB_HOME = 0
const val TAB_CROSSHAIR = 1
const val TAB_MONITOR = 2
const val TAB_SCREEN = 3
const val TAB_TOUCH = 4
const val TAB_SETTINGS = 5

object Opts {
    val styleNames = listOf("Крест", "Т-образный", "Точка", "Крест + точка", "Круг", "Круг + точка")
    val colorValues = intArrayOf(
        Color.parseColor("#00FF00"), Color.parseColor("#FF2D2D"), Color.parseColor("#00E5FF"),
        Color.parseColor("#FFFFFF"), Color.parseColor("#FFEB3B"), Color.parseColor("#FF4DFF"),
        Color.parseColor("#FF9800")
    )
    val aspectNames = listOf("Оригинал (только масштаб)", "4:3", "5:4", "16:10", "3:2", "Свои W×H")
    val aspectRatios = listOf(0.0, 4.0 / 3, 5.0 / 4, 16.0 / 10, 3.0 / 2, 0.0)
    val animNames = listOf("1x", "0.5x", "0.25x", "Выкл")
    val animValues = listOf("1.0", "0.5", "0.25", "0")
    val nsList = listOf("system", "secure", "global")
}

class RevertRequest(val title: String, val revert: () -> Unit)

class ToolkitState(private val act: ComponentActivity) {

    companion object {
        const val GAME = "com.axlebolt.standoff2"
        const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
        const val REQ_SHIZUKU = 100
        const val REQ_NOTIF = 101
    }

    val prefs: SharedPreferences = Prefs.get(act)
    var haptics: Haptics? = null

    // ── навигация / оформление ──
    var tab by mutableIntStateOf(TAB_HOME)
    var themeMode by mutableIntStateOf(prefs.getInt("ui_theme", 0))
        private set
    var accentIdx by mutableIntStateOf(prefs.getInt("ui_accent", 0))
        private set
    var vibration by mutableStateOf(prefs.getBoolean("ui_vibe", true))
        private set

    fun updateThemeMode(i: Int) {
        themeMode = i
        prefs.edit().putInt("ui_theme", i).apply()
    }

    fun setAccent(i: Int) {
        accentIdx = i
        prefs.edit().putInt("ui_accent", i).apply()
    }

    fun updateVibration(on: Boolean) {
        vibration = on
        prefs.edit().putBoolean("ui_vibe", on).apply()
    }

    // ── статус ──
    var binderUp by mutableStateOf(false)
        private set
    var shizukuGranted by mutableStateOf(false)
        private set
    var overlayAllowed by mutableStateOf(false)
        private set
    var overlayOn by mutableStateOf(OverlayService.running)
    private var overlayGrace = 0L

    // ── монитор (FPS / CPU / GPU / температура) ──
    var mon by mutableStateOf(MonitorConfig.load(prefs))
        private set
    var monitorOn by mutableStateOf(MonitorService.running)
    private var monGrace = 0L

    var physW by mutableIntStateOf(0)
        private set
    var physH by mutableIntStateOf(0)
        private set
    var physDpi by mutableIntStateOf(0)
        private set

    // ── прицел ──
    var cfg by mutableStateOf(CrosshairConfig.load(prefs))
        private set
    var hexText by mutableStateOf(hexOf(cfg.color))
        private set

    // ── разрешение ──
    var aspectIdx by mutableIntStateOf(prefs.getInt("res_aspect", 0))
        private set
    var resScale by mutableIntStateOf(prefs.getInt("res_scale", 100))
        private set
    var customW by mutableStateOf(prefs.getString("res_w", "") ?: "")
        private set
    var customH by mutableStateOf(prefs.getString("res_h", "") ?: "")
        private set
    var dpiText by mutableStateOf(prefs.getString("res_dpi", "") ?: "")
        private set

    // ── отклик ──
    var pointerSpeed by mutableIntStateOf(prefs.getInt("t_pointer", 0))
        private set
    var longPress by mutableIntStateOf(prefs.getInt("t_longpress", 400))
        private set
    var animIdx by mutableIntStateOf(prefs.getInt("t_anim", 0))
        private set
    var gameMode by mutableStateOf(prefs.getBoolean("t_game", false))
        private set
    var nsIdx by mutableIntStateOf(0)
    var customKey by mutableStateOf("")
    var customVal by mutableStateOf("")

    // ── диалог автоотката и лог ──
    var revert by mutableStateOf<RevertRequest?>(null)
    val logLines = mutableStateListOf<String>()

    // ───────────────────────── lifecycle ─────────────────────────

    fun onResume() {
        refreshStatus()
        overlayOn = OverlayService.running
        monitorOn = MonitorService.running
        refreshPhysical()
    }

    fun onShizukuChanged() {
        refreshStatus()
        refreshPhysical()
    }

    fun syncOverlay() {
        val now = SystemClock.elapsedRealtime()
        if (now > overlayGrace) overlayOn = OverlayService.running
        if (now > monGrace) monitorOn = MonitorService.running
    }

    fun refreshStatus() {
        binderUp = try {
            Shizuku.pingBinder()
        } catch (t: Throwable) {
            false
        }
        shizukuGranted = Shell.ready()
        overlayAllowed = Settings.canDrawOverlays(act)
    }

    // ───────────────────────── Shizuku / права ─────────────────────────

    fun requestShizuku() {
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

    fun openShizuku() {
        val i = act.packageManager.getLaunchIntentForPackage(SHIZUKU_PKG)
        if (i == null) toast("Shizuku не установлена") else act.startActivity(i)
    }

    fun openOverlaySettings() {
        act.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${act.packageName}"))
        )
    }

    fun grantSelfPermissions() {
        val cmds = mutableListOf("appops set ${act.packageName} SYSTEM_ALERT_WINDOW allow")
        if (Build.VERSION.SDK_INT >= 33) {
            cmds += "pm grant ${act.packageName} android.permission.POST_NOTIFICATIONS"
        }
        runShell(cmds) { refreshStatus() }
    }

    // ───────────────────────── оверлей ─────────────────────────

    fun toggleOverlay() = setOverlay(!overlayOn)

    fun setOverlay(on: Boolean) {
        if (on) {
            if (startOverlay()) {
                overlayOn = true
                overlayGrace = SystemClock.elapsedRealtime() + 1500
            } else {
                overlayOn = false
            }
        } else {
            stopOverlay()
            overlayOn = false
            overlayGrace = SystemClock.elapsedRealtime() + 800
        }
    }

    /** Общие проверки для обоих оверлеев: право «поверх окон» и уведомления. */
    private fun overlayPrereq(): Boolean {
        if (!Settings.canDrawOverlays(act)) {
            toast("Разреши показ поверх других окон")
            openOverlaySettings()
            return false
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            act.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            act.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
        return true
    }

    private fun startOverlay(): Boolean {
        if (!overlayPrereq()) return false
        act.startForegroundService(Intent(act, OverlayService::class.java))
        return true
    }

    private fun stopOverlay() {
        act.stopService(Intent(act, OverlayService::class.java))
    }

    // ───────────────────────── монитор ─────────────────────────

    fun toggleMonitor() = setMonitor(!monitorOn)

    fun setMonitor(on: Boolean) {
        if (on) {
            if (overlayPrereq()) {
                act.startForegroundService(Intent(act, MonitorService::class.java))
                monitorOn = true
                monGrace = SystemClock.elapsedRealtime() + 1500
            } else {
                monitorOn = false
            }
        } else {
            act.stopService(Intent(act, MonitorService::class.java))
            monitorOn = false
            monGrace = SystemClock.elapsedRealtime() + 800
        }
    }

    /** Берём актуальный конфиг из prefs: позицию плашки пишет сервис при перетаскивании. */
    fun monMutate(f: (MonitorConfig) -> MonitorConfig) {
        mon = f(MonitorConfig.load(prefs))
        mon.save(prefs)
    }

    fun resetMonitorPos() {
        monMutate { it.copy(x = MonitorConfig.DEF_X, y = MonitorConfig.DEF_Y) }
    }

    // ───────────────────────── прицел ─────────────────────────

    private fun hexOf(color: Int): String = String.format("%06X", color and 0xFFFFFF)

    fun mutate(f: (CrosshairConfig) -> CrosshairConfig) {
        cfg = f(cfg)
        cfg.save(prefs)
    }

    fun pickColor(color: Int) {
        mutate { it.copy(color = color) }
        hexText = hexOf(color)
    }

    fun onHexInput(raw: String) {
        val t = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
        hexText = t
        if (t.length == 6) {
            try {
                val col = Color.parseColor("#$t")
                mutate { it.copy(color = col) }
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    fun resetCrosshair() {
        cfg = CrosshairConfig()
        cfg.save(prefs)
        hexText = hexOf(cfg.color)
    }

    @Suppress("DEPRECATION")
    fun realMinSide(): Int {
        val dm = DisplayMetrics()
        act.windowManager.defaultDisplay.getRealMetrics(dm)
        return min(dm.widthPixels, dm.heightPixels)
    }

    // ───────────────────────── разрешение ─────────────────────────

    @Suppress("DEPRECATION")
    fun refreshPhysical() {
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
                act.windowManager.defaultDisplay.getRealMetrics(dm)
                w = min(dm.widthPixels, dm.heightPixels)
                h = max(dm.widthPixels, dm.heightPixels)
                dpi = dm.densityDpi
            }
            act.runOnUiThread {
                physW = w
                physH = h
                physDpi = dpi
            }
        }
    }

    fun setAspect(i: Int) {
        aspectIdx = i
        prefs.edit().putInt("res_aspect", i).apply()
    }

    fun setScale(v: Int) {
        resScale = v
        prefs.edit().putInt("res_scale", v).apply()
    }

    fun updateCustomW(s: String) {
        customW = s.filter { it.isDigit() }.take(5)
        prefs.edit().putString("res_w", customW).apply()
    }

    fun updateCustomH(s: String) {
        customH = s.filter { it.isDigit() }.take(5)
        prefs.edit().putString("res_h", customH).apply()
    }

    fun updateDpiText(s: String) {
        dpiText = s.filter { it.isDigit() }.take(4)
        prefs.edit().putString("res_dpi", dpiText).apply()
    }

    private fun even(v: Double): Int {
        val r = v.roundToInt()
        return r - (r % 2)
    }

    fun computeTarget(): Pair<Int, Int>? {
        if (aspectIdx == 5) {
            val w = customW.toIntOrNull() ?: return null
            val h = customH.toIntOrNull() ?: return null
            return w to h
        }
        if (physW <= 0 || physH <= 0) return null
        val ratio = Opts.aspectRatios[aspectIdx.coerceIn(0, Opts.aspectRatios.lastIndex)]
        var bw = physW.toDouble()
        var bh = physH.toDouble()
        if (ratio > 0.0) {
            // короткая сторона остаётся, длинная считается по выбранным пропорциям
            if (physW <= physH) bh = physW * ratio else bw = physH * ratio
        }
        val s = resScale / 100.0
        return even(bw * s) to even(bh * s)
    }

    fun applyResolution() {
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
            act.runOnUiThread {
                if (r.ok) {
                    haptics?.confirm()
                    revert = RevertRequest("Оставить разрешение ${w}x${h}?") {
                        runShell(listOf("wm size reset")) { refreshPhysical() }
                    }
                } else {
                    toast("Не удалось: ${r.err}")
                }
            }
        }
    }

    fun resetResolution() {
        runShell(listOf("wm size reset")) { refreshPhysical() }
    }

    fun applyDensity() {
        val d = dpiText.toIntOrNull()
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
            act.runOnUiThread {
                if (r.ok) {
                    haptics?.confirm()
                    revert = RevertRequest("Оставить плотность $d dpi?") {
                        runShell(listOf("wm density reset")) { refreshPhysical() }
                    }
                } else {
                    toast("Не удалось: ${r.err}")
                }
            }
        }
    }

    fun resetDensity() {
        runShell(listOf("wm density reset")) { refreshPhysical() }
    }

    // ───────────────────────── отклик ─────────────────────────

    fun setPointer(v: Int) {
        pointerSpeed = v
        prefs.edit().putInt("t_pointer", v).apply()
    }

    fun updateLongPress(v: Int) {
        longPress = v
        prefs.edit().putInt("t_longpress", v).apply()
    }

    fun setAnim(i: Int) {
        animIdx = i
        prefs.edit().putInt("t_anim", i).apply()
    }

    fun updateGameMode(on: Boolean) {
        gameMode = on
        prefs.edit().putBoolean("t_game", on).apply()
    }

    private fun touchCommands(): List<String> {
        val anim = Opts.animValues[animIdx.coerceIn(0, Opts.animValues.lastIndex)]
        val l = mutableListOf(
            "settings put system pointer_speed $pointerSpeed",
            "settings put secure long_press_timeout $longPress",
            "settings put global window_animation_scale $anim",
            "settings put global transition_animation_scale $anim",
            "settings put global animator_duration_scale $anim"
        )
        if (gameMode) l += "cmd game mode performance $GAME"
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

    fun applyTouch() = runShell(touchCommands())

    fun applyCustomSetting() {
        val re = Regex("[A-Za-z0-9_.\\-]+")
        val k = customKey.trim()
        val v = customVal.trim()
        if (!re.matches(k) || !re.matches(v)) {
            toast("Только буквы, цифры и _ . -")
        } else {
            runShell(listOf("settings put ${Opts.nsList[nsIdx]} $k $v"))
        }
    }

    fun launchGame() {
        val intent = act.packageManager.getLaunchIntentForPackage(GAME)
        if (intent == null) {
            toast("Standoff 2 не найден на устройстве")
            return
        }
        if (Shell.ready()) thread { touchCommands().forEach { sh(it) } }
        act.startActivity(intent)
    }

    fun resetAll() {
        stopOverlay()
        overlayOn = false
        overlayGrace = SystemClock.elapsedRealtime() + 800
        act.stopService(Intent(act, MonitorService::class.java))
        monitorOn = false
        monGrace = SystemClock.elapsedRealtime() + 800
        runShell(resetCommands()) { refreshPhysical() }
    }

    // ───────────────────────── ADB / лог ─────────────────────────

    private fun adbScript(): String {
        val sb = StringBuilder("# Выполни на ПК (отладка по USB включена):\n")
        computeTarget()?.let { sb.append("adb shell wm size ${it.first}x${it.second}\n") }
        val d = dpiText.toIntOrNull()
        if (d != null && d in 120..800) sb.append("adb shell wm density $d\n")
        touchCommands().forEach { sb.append("adb shell $it\n") }
        sb.append("\n# Сброс:\n")
        resetCommands().forEach { sb.append("adb shell $it\n") }
        return sb.toString()
    }

    fun copyAdb() {
        copyToClipboard(adbScript())
        toast("Скопировано. Вставь в терминал на ПК")
    }

    fun clearLog() {
        logLines.clear()
    }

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
            act.runOnUiThread {
                haptics?.confirm()
                toast("Готово")
                after()
            }
        }
    }

    private fun log(s: String) {
        act.runOnUiThread {
            logLines.add(s)
            while (logLines.size > 80) logLines.removeAt(0)
        }
    }

    private fun copyToClipboard(s: String) {
        val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("adb", s))
    }

    fun toast(s: String) {
        act.runOnUiThread { Toast.makeText(act, s, Toast.LENGTH_SHORT).show() }
    }
}
