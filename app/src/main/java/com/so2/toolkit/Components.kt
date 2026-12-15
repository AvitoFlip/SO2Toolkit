package com.so2.toolkit

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ───────────────────────── haptics ─────────────────────────

class Haptics(private val view: View?, private val enabled: () -> Boolean) {
    fun tick() {
        if (enabled()) view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm() {
        if (enabled()) {
            view?.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.LONG_PRESS
            )
        }
    }
}

val LocalHaptics = staticCompositionLocalOf { Haptics(null) { false } }

// ───────────────────────── basics ─────────────────────────

val Pill = RoundedCornerShape(50)

@Composable
fun Txt(
    text: String,
    size: Int = 15,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalPal.current.text,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    lineHeight: Int = 0,
    mono: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        fontFamily = if (mono) FontFamily.Monospace else null,
        textAlign = align,
        lineHeight = if (lineHeight > 0) lineHeight.sp else TextUnit.Unspecified,
        maxLines = maxLines,
        softWrap = softWrap
    )
}

/** Клик с «пружинкой», обрезкой по форме, фоном и вибро-откликом. */
@Composable
fun Modifier.pressable(
    shape: Shape,
    color: Color = Color.Transparent,
    brush: Brush? = null,
    border: BorderStroke? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "press"
    )
    val haptics = LocalHaptics.current
    var m = this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (border != null) m = m.border(border, shape)
    m = m.clip(shape)
    m = if (brush != null) m.background(brush) else m.background(color)
    return m.clickable(
        interactionSource = src,
        indication = LocalIndication.current,
        enabled = enabled
    ) {
        haptics.tick()
        onClick()
    }
}

@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    bg: Color = LocalPal.current.primaryContainer,
    tint: Color = LocalPal.current.onPrimaryContainer
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.33f))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Логотип-прицел, нарисованный кодом. */
@Composable
fun LogoGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val sw = size.minDimension * 0.09f
        drawCircle(color = color, radius = r * 0.52f, style = Stroke(width = sw))
        val outer = r * 0.96f
        val inner = r * 0.30f
        drawLine(color, Offset(c.x, c.y - outer), Offset(c.x, c.y - inner), sw, StrokeCap.Round)
        drawLine(color, Offset(c.x, c.y + inner), Offset(c.x, c.y + outer), sw, StrokeCap.Round)
        drawLine(color, Offset(c.x - outer, c.y), Offset(c.x - inner, c.y), sw, StrokeCap.Round)
        drawLine(color, Offset(c.x + inner, c.y), Offset(c.x + outer, c.y), sw, StrokeCap.Round)
        drawCircle(color = color, radius = sw * 0.8f)
    }
}

@Composable
fun AppHeader(modifier: Modifier = Modifier) {
    val p = LocalPal.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(p.primary),
            contentAlignment = Alignment.Center
        ) {
            LogoGlyph(Modifier.size(30.dp), p.onPrimary)
        }
        Spacer(Modifier.width(14.dp))
        Txt("SO2", 34, FontWeight.Medium, p.text)
        Txt("Toolkit", 34, FontWeight.Bold, p.primary)
    }
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    val p = LocalPal.current
    Column {
        Txt(title, 48, FontWeight.Medium, p.text, lineHeight = 54)
        Spacer(Modifier.height(6.dp))
        Txt(subtitle, 19, color = p.textSub, lineHeight = 26)
    }
}

// ───────────────────────── hero ─────────────────────────

@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(40.dp),
    brush: Brush,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brush),
        content = content
    )
}

private fun cookiePath(size: Size, lobes: Int): Path {
    val p = Path()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val base = size.minDimension / 2f * 0.9f
    val n = 180
    for (i in 0..n) {
        val a = i.toDouble() / n * 2.0 * PI
        val r = base * (1f + 0.1f * cos(lobes * a).toFloat())
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** Волнистая «печенька» (Material expressive shape) с иконкой, медленно вращается. */
@Composable
fun CookieBadge(
    modifier: Modifier,
    color: Color,
    icon: ImageVector,
    iconTint: Color,
    lobes: Int = 6
) {
    val t = rememberInfiniteTransition(label = "cookie")
    val rot by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
        label = "rot"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rot }
        ) {
            drawPath(cookiePath(size, lobes), color)
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.fillMaxSize(0.4f)
        )
    }
}

@Composable
fun Badge(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = if (p.dark) 0.28f else 0.07f))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = p.onPrimaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Txt(text, 14, FontWeight.Medium, p.onPrimaryContainer)
    }
}

@Composable
fun OutlinePill(text: String) {
    val p = LocalPal.current
    Box(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, p.onPrimaryContainer.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Txt(text, 16, FontWeight.Medium, p.onPrimaryContainer)
    }
}

// ───────────────────────── cards / rows ─────────────────────────

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(p.card)
            .padding(20.dp),
        content = content
    )
}

@Composable
fun SectionCard(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPal.current
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, bg = p.cardHighest, tint = p.text)
            Spacer(Modifier.width(16.dp))
            Txt(title, 23, FontWeight.Medium, p.text)
        }
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalPal.current.outlineVar)
    )
}

@Composable
fun InfoRow(label: String, value: String) {
    val p = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Txt(label, 17, color = p.textSub)
        Txt(value, 17, FontWeight.Medium, p.text)
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    unit: String,
    caption: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val p = LocalPal.current
    val base = modifier
        .clip(RoundedCornerShape(30.dp))
    val m = if (onClick != null) {
        modifier.pressable(RoundedCornerShape(30.dp), color = p.card, onClick = onClick)
    } else {
        base.background(p.card)
    }
    Column(m.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Txt(label, 15, color = p.textSub)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Txt(value, 30, FontWeight.Medium, p.text, maxLines = 1, softWrap = false)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Txt(unit, 15, color = p.textSub, modifier = Modifier.padding(bottom = 5.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Txt(caption, 14, color = p.textSub, maxLines = 2)
    }
}

@Composable
fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val p = LocalPal.current
    val haptics = LocalHaptics.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                haptics.tick()
                onChange(!checked)
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, size = 52.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, 19, FontWeight.Medium, p.text)
            if (subtitle.isNotEmpty()) Txt(subtitle, 15, color = p.textSub, lineHeight = 20)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.onPrimary,
                checkedTrackColor = p.primary,
                checkedBorderColor = p.primary,
                uncheckedThumbColor = p.outline,
                uncheckedTrackColor = p.cardHighest,
                uncheckedBorderColor = p.outline
            )
        )
    }
}

@Composable
fun Hint(text: String) {
    Txt(text, 14, color = LocalPal.current.textSub, lineHeight = 20)
}

@Composable
fun InfoCard(icon: ImageVector, text: String) {
    val p = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(p.tertiaryContainer)
            .padding(18.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = p.onTertiaryContainer, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Txt(text, 15, color = p.onTertiaryContainer, lineHeight = 21)
    }
}

// ───────────────────────── inputs ─────────────────────────

enum class Btn { PRIMARY, TONAL, DANGER, OUTLINE }

@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    kind: Btn = Btn.TONAL,
    onClick: () -> Unit
) {
    val p = LocalPal.current
    val bg = when (kind) {
        Btn.PRIMARY -> p.primary
        Btn.TONAL -> p.secondaryContainer
        Btn.DANGER -> p.errorContainer
        Btn.OUTLINE -> Color.Transparent
    }
    val fg = when (kind) {
        Btn.PRIMARY -> p.onPrimary
        Btn.TONAL -> p.onSecondaryContainer
        Btn.DANGER -> p.onErrorContainer
        Btn.OUTLINE -> p.primary
    }
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier
            .height(56.dp)
            .pressable(
                shape = shape,
                color = bg,
                border = if (kind == Btn.OUTLINE) BorderStroke(1.dp, p.outline) else null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Txt(text, 16, FontWeight.SemiBold, fg, maxLines = 1, softWrap = false)
    }
}

@Composable
fun Segmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(Pill)
            .border(1.dp, p.outline, Pill)
    ) {
        items.forEachIndexed { i, label ->
            val sel = i == selected
            val bg by animateColorAsState(
                targetValue = if (sel) p.primaryContainer else Color.Transparent,
                label = "seg"
            )
            val haptics = LocalHaptics.current
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(bg)
                    .clickable {
                        haptics.tick()
                        onSelect(i)
                    },
                contentAlignment = Alignment.Center
            ) {
                Txt(
                    label, 16,
                    if (sel) FontWeight.SemiBold else FontWeight.Medium,
                    if (sel) p.onPrimaryContainer else p.text,
                    maxLines = 1, softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipGroup(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPal.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { i, label ->
            val sel = i == selected
            Row(
                Modifier
                    .height(44.dp)
                    .pressable(
                        shape = RoundedCornerShape(15.dp),
                        color = if (sel) p.primaryContainer else Color.Transparent,
                        border = if (sel) null else BorderStroke(1.dp, p.outlineVar)
                    ) { onSelect(i) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (sel) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = p.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Txt(label, 15, FontWeight.Medium, if (sel) p.onPrimaryContainer else p.text)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SwatchRow(colors: List<Color>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        colors.forEachIndexed { i, c ->
            val sel = i == selected
            val r by animateDpAsState(
                targetValue = if (sel) 15.dp else 22.dp,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
                label = "swatch"
            )
            Box(
                Modifier
                    .size(44.dp)
                    .pressable(RoundedCornerShape(r), color = c) { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                if (sel) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FieldBox(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    caps: Boolean = false,
    mono: Boolean = false
) {
    val p = LocalPal.current
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(p.cardHigh)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Txt(label, 13, FontWeight.Medium, p.textSub)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (prefix != null) {
                Txt(prefix, 19, FontWeight.Medium, p.textSub)
                Spacer(Modifier.width(2.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(
                    color = p.text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default
                ),
                cursorBrush = SolidColor(p.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboard,
                    capitalization = if (caps) KeyboardCapitalization.Characters else KeyboardCapitalization.None
                ),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && hint != null) {
                            Txt(hint, 19, FontWeight.Medium, p.textSub.copy(alpha = 0.5f))
                        }
                        inner()
                    }
                }
            )
        }
    }
}

private fun roundedPath(l: Float, t: Float, r: Float, b: Float, rl: Float, rr: Float): Path {
    val rect = RoundRect(
        left = l, top = t, right = r, bottom = b,
        topLeftCornerRadius = CornerRadius(rl),
        topRightCornerRadius = CornerRadius(rr),
        bottomRightCornerRadius = CornerRadius(rr),
        bottomLeftCornerRadius = CornerRadius(rl)
    )
    return Path().apply { addRoundRect(rect) }
}

/** Слайдер как в SoundPerpl: толстый трек с зазором и вертикальной ручкой. */
@Composable
fun XSlider(
    title: String,
    valueText: String,
    value: Int,
    lo: Int,
    hi: Int,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    val p = LocalPal.current
    val haptics = LocalHaptics.current
    val cb by rememberUpdatedState(onChange)
    val cur by rememberUpdatedState(value)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt(title, 16, FontWeight.Medium, p.text, modifier = Modifier.weight(1f))
            Txt(valueText, 16, FontWeight.SemiBold, p.primary)
        }
        val frac = ((value - lo).toFloat() / (hi - lo).toFloat()).coerceIn(0f, 1f)
        val inactive = if (p.dark) p.cardHighest else p.primaryContainer
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(lo, hi) {
                    detectTapGestures { o ->
                        val v = (lo + (o.x / size.width * (hi - lo)).roundToInt()).coerceIn(lo, hi)
                        if (v != cur) {
                            haptics.tick()
                            cb(v)
                        }
                    }
                }
                .pointerInput(lo, hi) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val v = (lo + (change.position.x / size.width * (hi - lo)).roundToInt()).coerceIn(lo, hi)
                        if (v != cur) {
                            haptics.tick()
                            cb(v)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val trackH = 18.dp.toPx()
            val top = (h - trackH) / 2f
            val handleW = 6.dp.toPx()
            val handleH = 38.dp.toPx()
            val gap = 6.dp.toPx()
            val hx = handleW / 2f + frac * (w - handleW)
            val big = trackH / 2f
            val small = 3.dp.toPx()
            val leftEnd = hx - handleW / 2f - gap
            if (leftEnd > 1f) {
                drawPath(roundedPath(0f, top, leftEnd, top + trackH, big, small), p.primary)
            }
            val rightStart = hx + handleW / 2f + gap
            if (rightStart < w - 1f) {
                drawPath(roundedPath(rightStart, top, w, top + trackH, small, big), inactive)
            }
            drawRoundRect(
                color = p.primary,
                topLeft = Offset(hx - handleW / 2f, (h - handleH) / 2f),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleW / 2f)
            )
        }
    }
}

// ───────────────────────── crosshair style glyphs ─────────────────────────

@Composable
fun StyleTile(
    style: Int,
    name: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalPal.current
    val fg = if (selected) p.onPrimaryContainer else p.text
    Column(
        modifier
            .height(104.dp)
            .pressable(
                shape = RoundedCornerShape(26.dp),
                color = if (selected) p.primaryContainer else p.cardHigh,
                onClick = onClick
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(Modifier.size(44.dp)) {
            val s = size.minDimension
            val c = center
            val sw = s * 0.075f
            val gap = s * 0.13f
            val len = s * 0.30f
            val hasLines = style == STYLE_CROSS || style == STYLE_CROSS_DOT || style == STYLE_T
            val hasDot = style == STYLE_DOT || style == STYLE_CROSS_DOT || style == STYLE_CIRCLE_DOT
            val hasCircle = style == STYLE_CIRCLE || style == STYLE_CIRCLE_DOT
            if (hasLines) {
                drawLine(fg, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), sw)
                drawLine(fg, Offset(c.x - gap, c.y), Offset(c.x - gap - len, c.y), sw)
                drawLine(fg, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), sw)
                if (style != STYLE_T) drawLine(fg, Offset(c.x, c.y - gap), Offset(c.x, c.y - gap - len), sw)
            }
            if (hasCircle) drawCircle(fg, radius = s * 0.36f, style = Stroke(width = sw))
            if (hasDot) drawCircle(fg, radius = s * 0.07f)
        }
        Spacer(Modifier.height(8.dp))
        Txt(name, 12, FontWeight.Medium, fg, maxLines = 1, softWrap = false)
    }
}

// ───────────────────────── navigation ─────────────────────────

class NavItem(val label: String, val icon: ImageVector)

/**
 * Нижняя «стеклянная» панель без подписей. Анимация как в Telegram:
 * индикатор тянется «резинкой» (передний край быстрый, задний — ленивый),
 * иконка выбранной вкладки подпрыгивает и увеличивается с пружинкой.
 */
@Composable
fun GlassNav(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPal.current
    val haptics = LocalHaptics.current
    val shape = RoundedCornerShape(40.dp)
    val glass = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (p.dark) 0.14f else 0.65f),
            Color.White.copy(alpha = if (p.dark) 0.03f else 0.20f)
        )
    )
    val rim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (p.dark) 0.40f else 0.90f),
            Color.White.copy(alpha = if (p.dark) 0.06f else 0.30f)
        )
    )
    Box(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(p.cardHigh.copy(alpha = 0.90f))
            .background(glass)
            .border(1.2.dp, rim, shape)
            .padding(6.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(60.dp)) {
            val itemW = maxWidth / items.size
            val fast by animateFloatAsState(
                targetValue = selected.toFloat(),
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 700f),
                label = "navFast"
            )
            val slow by animateFloatAsState(
                targetValue = selected.toFloat(),
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
                label = "navSlow"
            )
            val left = minOf(fast, slow)
            val right = maxOf(fast, slow)
            val indicatorShape = RoundedCornerShape(30.dp)
            Box(
                Modifier
                    .offset(x = itemW * left + 3.dp)
                    .width(itemW * (right - left + 1f) - 6.dp)
                    .fillMaxHeight()
                    .clip(indicatorShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                p.primary.copy(alpha = if (p.dark) 0.30f else 0.22f),
                                p.primary.copy(alpha = if (p.dark) 0.14f else 0.10f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (p.dark) 0.35f else 0.8f), Color.White.copy(alpha = 0.05f))
                        ),
                        indicatorShape
                    )
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val sel = i == selected
                    val tint by animateColorAsState(
                        targetValue = if (sel) p.primary else p.textSub,
                        label = "navTint"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (sel) 1.15f else 1f,
                        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                        label = "navScale"
                    )
                    val lift = remember { Animatable(0f) }
                    LaunchedEffect(sel) {
                        if (sel) {
                            lift.snapTo(-9f)
                            lift.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = 420f))
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(30.dp))
                            .clickable {
                                if (!sel) haptics.tick()
                                onSelect(i)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer {
                                    translationY = lift.value * density
                                    scaleX = scale
                                    scaleY = scale
                                }
                        )
                    }
                }
            }
        }
    }
}

/** Мини-плеер-подобная плашка: быстрое включение прицела с любой вкладки. */
@Composable
fun MiniBar(
    title: String,
    subtitle: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(36.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(72.dp)
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(p.cardHigh.copy(alpha = 0.94f))
            .border(1.dp, p.outlineVar.copy(alpha = 0.6f), shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(p.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            LogoGlyph(Modifier.size(28.dp), p.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, 18, FontWeight.SemiBold, p.text, maxLines = 1)
            Txt(subtitle, 14, color = p.textSub, maxLines = 1)
        }
        Box(
            Modifier
                .size(52.dp)
                .pressable(
                    shape = RoundedCornerShape(if (on) 26.dp else 18.dp),
                    color = if (on) p.primary else p.primaryContainer,
                    onClick = onToggle
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (on) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                contentDescription = null,
                tint = if (on) p.onPrimary else p.onPrimaryContainer,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
