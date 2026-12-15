package com.so2.toolkit

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

// ───────────────────────── каркас страницы ─────────────────────────

@Composable
fun Page(
    scroll: ScrollState,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        AppHeader(Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(20.dp))
        Box(Modifier.padding(horizontal = 4.dp)) { PageTitle(title, subtitle) }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        Spacer(Modifier.height(220.dp))
    }
}

// ───────────────────────── главная ─────────────────────────

@Composable
fun HomeScreen(s: ToolkitState, scroll: ScrollState) {
    val p = LocalPal.current
    val ready = s.shizukuGranted
    Page(scroll, "Главная", "Standoff 2 · Shizuku / ADB") {
        HeroCard(
            brush = Brush.linearGradient(
                listOf(p.primaryContainer, p.tertiaryContainer),
                start = Offset(0f, 0f),
                end = Offset(900f, 1100f)
            )
        ) {
            Column(Modifier.padding(26.dp)) {
                Badge(
                    icon = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    text = when {
                        ready -> "Shizuku подключена"
                        s.binderUp -> "Shizuku: нужен доступ"
                        else -> "Shizuku не запущена"
                    }
                )
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(
                            if (ready) "Готов к игре" else "Почти готово",
                            34, FontWeight.Medium, p.onPrimaryContainer, lineHeight = 40
                        )
                        Spacer(Modifier.height(8.dp))
                        Txt(
                            if (ready) "Прицел, разрешение и отклик применяются в одно касание."
                            else "Без Shizuku команды копируются в буфер для ADB с ПК.",
                            16, color = p.onPrimaryContainer.copy(alpha = 0.78f), lineHeight = 22
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    CookieBadge(
                        Modifier.size(104.dp),
                        color = p.primary,
                        icon = Icons.Rounded.GpsFixed,
                        iconTint = p.onPrimary
                    )
                }
                Spacer(Modifier.height(22.dp))
                BigButton(
                    "Запустить Standoff 2",
                    Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.PlayArrow,
                    kind = Btn.PRIMARY
                ) { s.launchGame() }
            }
        }

        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Shizuku",
                if (ready) "Вкл" else "Выкл", "",
                when {
                    ready -> "Подключена"
                    s.binderUp -> "Нажми — выдать доступ"
                    else -> "Запусти приложение"
                },
                Modifier.weight(1f).fillMaxHeight(),
                onClick = { s.requestShizuku() }
            )
            StatTile(
                "Оверлей",
                if (s.overlayAllowed) "Да" else "Нет", "",
                if (s.overlayAllowed) "Показ поверх окон" else "Нажми — разрешить",
                Modifier.weight(1f).fillMaxHeight(),
                onClick = { s.openOverlaySettings() }
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Экран",
                if (s.physW > 0) "${s.physW}×${s.physH}" else "—", "",
                "Физическое разрешение",
                Modifier.weight(1f).fillMaxHeight()
            )
            StatTile(
                "Плотность",
                if (s.physDpi > 0) "${s.physDpi}" else "—", "dpi",
                "Физический DPI",
                Modifier.weight(1f).fillMaxHeight()
            )
        }

        SectionCard(Icons.Rounded.Link, "Подключение") {
            BigButton(
                "Запросить доступ Shizuku",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Security,
                kind = Btn.PRIMARY
            ) { s.requestShizuku() }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Открыть Shizuku", Modifier.weight(1f)) { s.openShizuku() }
                BigButton("Оверлей-право", Modifier.weight(1f)) { s.openOverlaySettings() }
            }
            BigButton("Выдать права приложению", Modifier.fillMaxWidth()) { s.grantSelfPermissions() }
            Hint("Без Shizuku приложение само команды не выполняет: оно копирует готовые ADB-команды (вкладка «Настройки» → «Лог и ADB»), которые запускаются с ПК.")
        }

        SectionCard(Icons.Rounded.RestartAlt, "Сброс") {
            Hint("Вернёт разрешение, DPI, настройки отклика и выключит прицел.")
            BigButton(
                "Сбросить ВСЁ",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.RestartAlt,
                kind = Btn.DANGER
            ) { s.resetAll() }
        }
    }
}

// ───────────────────────── прицел ─────────────────────────

@Composable
fun CrosshairScreen(s: ToolkitState, scroll: ScrollState) {
    val p = LocalPal.current
    val cfg = s.cfg
    val unit = remember { s.realMinSide() / 1000f }
    Page(scroll, "Прицел", "Оверлей поверх игры") {
        Panel {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF3A465C), Color(0xFF1B212C))))
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val line = Color.White.copy(alpha = 0.06f)
                    val step = size.width / 8f
                    for (i in 1..7) {
                        drawLine(line, Offset(step * i, 0f), Offset(step * i, size.height), 2f)
                    }
                    val rows = (size.height / step).toInt()
                    for (j in 1..rows) {
                        drawLine(line, Offset(0f, step * j), Offset(size.width, step * j), 2f)
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        CrosshairView(ctx).apply {
                            fixedUnit = unit
                            config = cfg
                        }
                    },
                    update = { it.config = cfg }
                )
            }
            Spacer(Modifier.height(16.dp))
            ToggleRow(
                Icons.Rounded.Visibility,
                "Показывать поверх игры",
                "Размеры в ‰ от меньшей стороны экрана",
                s.overlayOn
            ) { s.setOverlay(it) }
        }

        SectionCard(Icons.Rounded.GpsFixed, "Стиль") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0..2) {
                    StyleTile(i, Opts.styleNames[i], cfg.style == i, Modifier.weight(1f)) {
                        s.mutate { it.copy(style = i) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 3..5) {
                    StyleTile(i, Opts.styleNames[i], cfg.style == i, Modifier.weight(1f)) {
                        s.mutate { it.copy(style = i) }
                    }
                }
            }
        }

        SectionCard(Icons.Rounded.Palette, "Цвет") {
            val colors = Opts.colorValues.map { Color(it) }
            val sel = Opts.colorValues.indexOfFirst { (it and 0xFFFFFF) == (cfg.color and 0xFFFFFF) }
            SwatchRow(colors, sel) { s.pickColor(Opts.colorValues[it]) }
            FieldBox(
                label = "Свой цвет (HEX)",
                value = s.hexText,
                onChange = { s.onHexInput(it) },
                modifier = Modifier.fillMaxWidth(),
                hint = "00FF00",
                prefix = "#",
                caps = true,
                mono = true
            )
            ToggleRow(
                Icons.Rounded.Tune,
                "Чёрная обводка",
                "Лучше видно на светлых сценах",
                cfg.outline
            ) { on -> s.mutate { it.copy(outline = on) } }
        }

        SectionCard(Icons.Rounded.Tune, "Форма") {
            XSlider("Длина линий", "${cfg.length} ‰", cfg.length, 1, 100) { v -> s.mutate { it.copy(length = v) } }
            XSlider("Толщина", "${cfg.thickness} ‰", cfg.thickness, 1, 20) { v -> s.mutate { it.copy(thickness = v) } }
            XSlider("Зазор в центре", "${cfg.gap} ‰", cfg.gap, 0, 60) { v -> s.mutate { it.copy(gap = v) } }
            XSlider("Размер точки", "${cfg.dot} ‰", cfg.dot, 1, 30) { v -> s.mutate { it.copy(dot = v) } }
            XSlider("Радиус круга", "${cfg.radius} ‰", cfg.radius, 5, 100) { v -> s.mutate { it.copy(radius = v) } }
            XSlider("Прозрачность", "${cfg.opacity}%", cfg.opacity, 10, 100) { v -> s.mutate { it.copy(opacity = v) } }
        }

        SectionCard(Icons.Rounded.AspectRatio, "Положение") {
            XSlider("Смещение X", "${cfg.offsetX}", cfg.offsetX, -100, 100) { v -> s.mutate { it.copy(offsetX = v) } }
            XSlider("Смещение Y", "${cfg.offsetY}", cfg.offsetY, -100, 100) { v -> s.mutate { it.copy(offsetY = v) } }
            BigButton(
                "Сбросить прицел",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.RestartAlt,
                kind = Btn.TONAL
            ) { s.resetCrosshair() }
        }
    }
}

// ───────────────────────── монитор ─────────────────────────

/** Макет плашки: показывает, какие строки включены, и применяет прозрачность и размер текста. */
@Composable
fun MonitorPreview(m: MonitorConfig) {
    val accent = Color(0xFFD0BCFF)
    val rows = buildList {
        if (m.fps) add("FPS" to "60")
        if (m.cpu) add("CPU" to "37%")
        if (m.gpu) add("GPU" to "45%")
        if (m.temp) {
            add("ТЕМП" to "41°")
            add("АКБ" to "33°")
        }
    }
    val labelSize = (m.textSize * 0.85f).toInt().coerceAtLeast(8)
    Box(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3A465C), Color(0xFF1B212C))))
    ) {
        Column(
            Modifier
                .padding(16.dp)
                .graphicsLayer { alpha = m.opacity / 100f }
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xBE0E0C12))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (rows.isEmpty()) {
                Txt("Ничего не выбрано", m.textSize, FontWeight.Bold, Color.White, mono = true)
            }
            rows.forEach { (label, value) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(
                        label, labelSize, FontWeight.Bold, accent, mono = true,
                        modifier = Modifier.width((labelSize * 0.62 * 4).dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Txt(value, m.textSize, FontWeight.Bold, Color.White, mono = true)
                }
            }
        }
    }
}

@Composable
fun MonitorScreen(s: ToolkitState, scroll: ScrollState) {
    val m = s.mon
    Page(scroll, "Монитор", "FPS, нагрузка и температура") {
        Panel {
            MonitorPreview(m)
            Spacer(Modifier.height(16.dp))
            ToggleRow(
                Icons.Rounded.Visibility,
                "Показывать поверх игры",
                "Плашку можно таскать пальцем",
                s.monitorOn
            ) { s.setMonitor(it) }
        }

        SectionCard(Icons.Rounded.Tune, "Что показывать") {
            ToggleRow(Icons.Rounded.Speed, "FPS", "Кадры в секунду игры", m.fps) { v ->
                s.monMutate { it.copy(fps = v) }
            }
            ToggleRow(Icons.Rounded.Memory, "Процессор", "Загрузка CPU, %", m.cpu) { v ->
                s.monMutate { it.copy(cpu = v) }
            }
            ToggleRow(Icons.Rounded.DeveloperBoard, "Видеокарта", "Загрузка GPU, %", m.gpu) { v ->
                s.monMutate { it.copy(gpu = v) }
            }
            ToggleRow(Icons.Rounded.Thermostat, "Температура", "Процессор и батарея", m.temp) { v ->
                s.monMutate { it.copy(temp = v) }
            }
            Hint("Хочешь только FPS — выключи остальные три пункта.")
        }

        SectionCard(Icons.Rounded.Tune, "Вид") {
            XSlider("Прозрачность", "${m.opacity}%", m.opacity, 20, 100) { v ->
                s.monMutate { it.copy(opacity = v) }
            }
            XSlider("Размер текста", "${m.textSize} sp", m.textSize, 10, 24) { v ->
                s.monMutate { it.copy(textSize = v) }
            }
            BigButton(
                "Вернуть в угол",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.RestartAlt
            ) { s.resetMonitorPos() }
            Hint("Положение запоминается. Двигай плашку пальцем прямо поверх игры.")
        }

        InfoCard(
            Icons.Rounded.Info,
            "FPS игры, загрузка CPU и GPU и температура процессора читаются только через Shizuku. Без неё вместо FPS игры будет частота экрана (со звёздочкой), а температура — только батареи. Если на твоей прошивке какого-то датчика нет, покажется «—»."
        )
    }
}

// ───────────────────────── экран ─────────────────────────

@Composable
fun ScreenScreen(s: ToolkitState, scroll: ScrollState) {
    val p = LocalPal.current
    val target = s.computeTarget()
    Page(scroll, "Экран", "Разрешение, пропорции и DPI") {
        HeroCard(
            shape = RoundedCornerShape(topStart = 48.dp, topEnd = 28.dp, bottomEnd = 96.dp, bottomStart = 28.dp),
            brush = Brush.linearGradient(listOf(p.primaryContainer, p.primaryContainer))
        ) {
            Column(Modifier.padding(start = 28.dp, top = 28.dp, end = 28.dp, bottom = 36.dp)) {
                Txt("Физическое разрешение", 16, color = p.onPrimaryContainer.copy(alpha = 0.75f))
                Spacer(Modifier.height(6.dp))
                Txt(
                    if (s.physW > 0) "${s.physW}×${s.physH}" else "—",
                    46, FontWeight.Medium, p.onPrimaryContainer
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinePill(if (s.physDpi > 0) "${s.physDpi} dpi" else "dpi —")
                    OutlinePill("Android ${Build.VERSION.RELEASE}")
                }
            }
        }

        SectionCard(Icons.Rounded.AspectRatio, "Разрешение") {
            Txt("Пропорции", 16, FontWeight.Medium, p.textSub)
            ChipGroup(Opts.aspectNames, s.aspectIdx) { s.setAspect(it) }
            XSlider("Масштаб разрешения (FPS)", "${s.resScale}%", s.resScale, 50, 100) { s.setScale(it) }
            if (s.aspectIdx == 5) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FieldBox(
                        "Ширина W", s.customW, { s.updateCustomW(it) },
                        Modifier.weight(1f), hint = "1920", keyboard = KeyboardType.Number
                    )
                    FieldBox(
                        "Высота H", s.customH, { s.updateCustomH(it) },
                        Modifier.weight(1f), hint = "1080", keyboard = KeyboardType.Number
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(p.tertiaryContainer)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Txt("Итог", 17, color = p.onTertiaryContainer.copy(alpha = 0.8f))
                Txt(
                    if (target == null) "—" else "${target.first}×${target.second}",
                    28, FontWeight.Medium, p.onTertiaryContainer
                )
            }
            BigButton(
                "Применить разрешение",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.CheckCircle,
                kind = Btn.PRIMARY
            ) { s.applyResolution() }
            BigButton(
                "Сбросить разрешение",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.RestartAlt
            ) { s.resetResolution() }
            Hint("Автооткат: после применения у тебя 15 секунд, чтобы нажать «Оставить», иначе всё вернётся само. Вручную: adb shell wm size reset")
            InfoCard(
                Icons.Rounded.Warning,
                "Если прошивка не растягивает картинку, а рисует чёрные полосы — используй пропорции «Оригинал» и только масштаб."
            )
        }

        SectionCard(Icons.Rounded.Tune, "Плотность (DPI)") {
            FieldBox(
                "DPI (120–800)", s.dpiText, { s.updateDpiText(it) },
                Modifier.fillMaxWidth(), hint = "420", keyboard = KeyboardType.Number
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Применить", Modifier.weight(1f), kind = Btn.PRIMARY) { s.applyDensity() }
                BigButton("Сбросить", Modifier.weight(1f)) { s.resetDensity() }
            }
        }
    }
}

// ───────────────────────── отклик ─────────────────────────

@Composable
fun TouchScreen(s: ToolkitState, scroll: ScrollState) {
    val p = LocalPal.current
    Page(scroll, "Отклик", "Сенса, анимации и игровой режим") {
        InfoCard(
            Icons.Rounded.Info,
            "В Android нет общей настройки чувствительности тача. Здесь то, что реально меняется через shell: скорость указателя, долгое нажатие, анимации и режим Performance."
        )

        SectionCard(Icons.Rounded.TouchApp, "Касания") {
            XSlider("Скорость указателя", "${s.pointerSpeed}", s.pointerSpeed, -7, 7) { s.setPointer(it) }
            XSlider("Долгое нажатие (обычно 400)", "${s.longPress} мс", s.longPress, 150, 800) { s.updateLongPress(it) }
            Txt("Скорость анимаций", 16, FontWeight.Medium, p.textSub)
            ChipGroup(Opts.animNames, s.animIdx) { s.setAnim(it) }
            ToggleRow(
                Icons.Rounded.SportsEsports,
                "Игровой режим Performance",
                "Для Standoff 2",
                s.gameMode
            ) { s.updateGameMode(it) }
            BigButton(
                "Применить отклик",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.CheckCircle,
                kind = Btn.PRIMARY
            ) { s.applyTouch() }
        }

        SectionCard(Icons.Rounded.Terminal, "Свой параметр") {
            Hint("Команда settings put для ключей конкретной прошивки.")
            Segmented(Opts.nsList, s.nsIdx) { s.nsIdx = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FieldBox(
                    "Ключ", s.customKey, { s.customKey = it },
                    Modifier.weight(1f), hint = "key", mono = true
                )
                FieldBox(
                    "Значение", s.customVal, { s.customVal = it },
                    Modifier.weight(1f), hint = "value", mono = true
                )
            }
            BigButton("Применить параметр", Modifier.fillMaxWidth()) { s.applyCustomSetting() }
        }

        BigButton(
            "Запустить Standoff 2 с этими настройками",
            Modifier.fillMaxWidth(),
            icon = Icons.Rounded.PlayArrow,
            kind = Btn.PRIMARY
        ) { s.launchGame() }
    }
}

// ───────────────────────── настройки ─────────────────────────

@Composable
fun SettingsScreen(s: ToolkitState, scroll: ScrollState) {
    val p = LocalPal.current
    Page(scroll, "Настройки", "Оформление и отклик") {
        Panel {
            ToggleRow(
                Icons.Rounded.Vibration,
                "Вибрация",
                "Отклик на нажатия и результат",
                s.vibration
            ) { s.updateVibration(it) }
            Spacer(Modifier.height(16.dp))
            Divider()
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.Brightness6, size = 52.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Txt("Тема", 19, FontWeight.Medium, p.text)
                    Txt("Светлая, тёмная или как в системе", 15, color = p.textSub)
                }
            }
            Spacer(Modifier.height(14.dp))
            Segmented(listOf("Авто", "Светлая", "Тёмная"), s.themeMode) { s.updateThemeMode(it) }
            Spacer(Modifier.height(16.dp))
            Divider()
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.Palette, size = 52.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Txt("Цвет", 19, FontWeight.Medium, p.text)
                    Txt("Палитра подстроится под выбор", 15, color = p.textSub)
                }
            }
            Spacer(Modifier.height(14.dp))
            SwatchRow(ACCENTS.map { swatchOf(it) }, s.accentIdx) { s.setAccent(it) }
        }

        SectionCard(Icons.Rounded.Terminal, "Лог и ADB") {
            BigButton(
                "Скопировать ADB-команды для ПК",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.ContentCopy,
                kind = Btn.PRIMARY
            ) { s.copyAdb() }
            BigButton(
                "Очистить лог",
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.DeleteSweep
            ) { s.clearLog() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(p.cardHigh)
                    .padding(16.dp)
            ) {
                SelectionContainer {
                    Txt(
                        if (s.logLines.isEmpty()) "Лог пуст" else s.logLines.joinToString("\n"),
                        12, color = p.textSub, mono = true, lineHeight = 17
                    )
                }
            }
        }

        SectionCard(Icons.Rounded.Info, "О приложении") {
            InfoRow("Версия", "2.0")
            Divider()
            InfoRow("Устройство", Build.MODEL)
            Divider()
            InfoRow("Android", Build.VERSION.RELEASE)
            Hint("Оверлей-прицел поверх игры может трактоваться как нечестное преимущество — риск на твоей стороне.")
        }
    }
}

// ───────────────────────── диалог автоотката ─────────────────────────

@Composable
fun RevertDialog(req: RevertRequest, onClose: () -> Unit) {
    val p = LocalPal.current
    var left by remember(req) { mutableIntStateOf(15) }
    LaunchedEffect(req) {
        while (left > 0) {
            delay(1000)
            left--
        }
        req.revert()
        onClose()
    }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(32.dp))
                .background(p.cardHigh)
                .padding(24.dp)
        ) {
            IconTile(Icons.Rounded.AspectRatio, size = 56.dp)
            Spacer(Modifier.height(16.dp))
            Txt(req.title, 24, FontWeight.Medium, p.text, lineHeight = 30)
            Spacer(Modifier.height(8.dp))
            Txt(
                "Если экран стал неудобным — просто подожди, всё вернётся само через $left с.",
                16, color = p.textSub, lineHeight = 22
            )
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(Pill)
                    .background(p.cardHighest)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(left / 15f)
                        .fillMaxHeight()
                        .clip(Pill)
                        .background(p.primary)
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Вернуть", Modifier.weight(1f)) {
                    req.revert()
                    onClose()
                }
                BigButton("Оставить", Modifier.weight(1f), kind = Btn.PRIMARY) { onClose() }
            }
        }
    }
}

// ───────────────────────── корень ─────────────────────────

@Composable
fun ToolkitApp(state: ToolkitState) {
    ToolkitTheme(state.themeMode, state.accentIdx) {
        val p = LocalPal.current
        val view = LocalView.current
        val haptics = remember(view) { Haptics(view) { state.vibration } }
        SideEffect { state.haptics = haptics }
        LaunchedEffect(Unit) {
            while (true) {
                state.syncOverlay()
                delay(600)
            }
        }
        val scrolls = remember { List(6) { ScrollState(0) } }
        val nav = remember {
            listOf(
                NavItem("Главная", Icons.Rounded.Home),
                NavItem("Прицел", Icons.Rounded.GpsFixed),
                NavItem("Монитор", Icons.Rounded.Speed),
                NavItem("Экран", Icons.Rounded.AspectRatio),
                NavItem("Отклик", Icons.Rounded.TouchApp),
                NavItem("Настройки", Icons.Rounded.Settings)
            )
        }
        CompositionLocalProvider(LocalHaptics provides haptics) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(p.bg)
            ) {
                Crossfade(targetState = state.tab, animationSpec = tween(220), label = "tabs") { tab ->
                    when (tab) {
                        TAB_HOME -> HomeScreen(state, scrolls[0])
                        TAB_CROSSHAIR -> CrosshairScreen(state, scrolls[1])
                        TAB_MONITOR -> MonitorScreen(state, scrolls[2])
                        TAB_SCREEN -> ScreenScreen(state, scrolls[3])
                        TAB_TOUCH -> TouchScreen(state, scrolls[4])
                        else -> SettingsScreen(state, scrolls[5])
                    }
                }

                val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                AnimatedVisibility(
                    visible = !imeVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it }
                ) {
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.tab != TAB_CROSSHAIR) {
                            MiniBar(
                                title = "Прицел",
                                subtitle = if (state.overlayOn) {
                                    "Включён · ${Opts.styleNames[state.cfg.style.coerceIn(0, 5)]}"
                                } else "Выключен",
                                on = state.overlayOn
                            ) { state.toggleOverlay() }
                        }
                        GlassNav(nav, state.tab, { state.tab = it })
                    }
                }

                state.revert?.let { req ->
                    RevertDialog(req) { state.revert = null }
                }
            }
        }
    }
}
