package com.so2.toolkit

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import kotlin.math.abs

/** Палитра приложения (Material You-стиль), строится из одного оттенка акцента. */
@Immutable
class Pal(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val cardHigh: Color,
    val cardHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val text: Color,
    val textSub: Color,
    val outline: Color,
    val outlineVar: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val ok: Color,
    val okContainer: Color,
    val onOkContainer: Color
)

class Accent(val name: String, val hue: Float)

val ACCENTS = listOf(
    Accent("Фиолетовый", 262f),
    Accent("Синий", 214f),
    Accent("Зелёный", 152f),
    Accent("Оранжевый", 28f),
    Accent("Розовый", 338f),
    Accent("Жёлтый", 48f)
)

val LocalPal = compositionLocalOf<Pal> { error("Pal not provided") }

fun hsl(h: Float, s: Float, l: Float): Color {
    val hh = ((h % 360f) + 360f) % 360f
    val ss = s.coerceIn(0f, 1f)
    val ll = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * ll - 1f)) * ss
    val x = c * (1f - abs((hh / 60f) % 2f - 1f))
    val m = ll - c / 2f
    val r: Float
    val g: Float
    val b: Float
    when {
        hh < 60f -> { r = c; g = x; b = 0f }
        hh < 120f -> { r = x; g = c; b = 0f }
        hh < 180f -> { r = 0f; g = c; b = x }
        hh < 240f -> { r = 0f; g = x; b = c }
        hh < 300f -> { r = x; g = 0f; b = c }
        else -> { r = c; g = 0f; b = x }
    }
    return Color(r + m, g + m, b + m)
}

fun swatchOf(a: Accent): Color = hsl(a.hue, 0.55f, 0.52f)

fun makePal(h: Float, dark: Boolean): Pal {
    val t = h + 55f
    return if (dark) {
        Pal(
            dark = true,
            bg = hsl(h, 0.10f, 0.075f),
            card = hsl(h, 0.07f, 0.125f),
            cardHigh = hsl(h, 0.07f, 0.17f),
            cardHighest = hsl(h, 0.08f, 0.215f),
            primary = hsl(h, 0.95f, 0.84f),
            onPrimary = hsl(h, 0.60f, 0.20f),
            primaryContainer = hsl(h, 0.38f, 0.29f),
            onPrimaryContainer = hsl(h, 0.90f, 0.91f),
            secondaryContainer = hsl(h, 0.16f, 0.27f),
            onSecondaryContainer = hsl(h, 0.40f, 0.90f),
            tertiary = hsl(t, 0.60f, 0.82f),
            tertiaryContainer = hsl(t, 0.28f, 0.28f),
            onTertiaryContainer = hsl(t, 0.70f, 0.90f),
            text = hsl(h, 0.15f, 0.91f),
            textSub = hsl(h, 0.08f, 0.70f),
            outline = hsl(h, 0.06f, 0.55f),
            outlineVar = hsl(h, 0.06f, 0.30f),
            error = Color(0xFFFFB4AB),
            errorContainer = Color(0xFF7A0A0A),
            onErrorContainer = Color(0xFFFFDAD6),
            ok = Color(0xFF6DD58C),
            okContainer = Color(0xFF0F5223),
            onOkContainer = Color(0xFFB8F1C5)
        )
    } else {
        Pal(
            dark = false,
            bg = hsl(h, 0.70f, 0.985f),
            card = hsl(h, 0.35f, 0.955f),
            cardHigh = hsl(h, 0.30f, 0.925f),
            cardHighest = hsl(h, 0.22f, 0.895f),
            primary = hsl(h, 0.36f, 0.43f),
            onPrimary = Color.White,
            primaryContainer = hsl(h, 1.00f, 0.92f),
            onPrimaryContainer = hsl(h, 0.70f, 0.15f),
            secondaryContainer = hsl(h, 0.30f, 0.89f),
            onSecondaryContainer = hsl(h, 0.40f, 0.15f),
            tertiary = hsl(t, 0.35f, 0.40f),
            tertiaryContainer = hsl(t, 0.90f, 0.91f),
            onTertiaryContainer = hsl(t, 0.60f, 0.15f),
            text = hsl(h, 0.12f, 0.10f),
            textSub = hsl(h, 0.07f, 0.35f),
            outline = hsl(h, 0.05f, 0.50f),
            outlineVar = hsl(h, 0.15f, 0.80f),
            error = Color(0xFFBA1A1A),
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            ok = Color(0xFF146C2E),
            okContainer = Color(0xFFB8F1C5),
            onOkContainer = Color(0xFF00210B)
        )
    }
}

@Composable
fun ToolkitTheme(mode: Int, accent: Int, content: @Composable () -> Unit) {
    val dark = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val pal = remember(dark, accent) {
        makePal(ACCENTS[accent.coerceIn(0, ACCENTS.lastIndex)].hue, dark)
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = pal.primary, onPrimary = pal.onPrimary,
            primaryContainer = pal.primaryContainer, onPrimaryContainer = pal.onPrimaryContainer,
            background = pal.bg, onBackground = pal.text,
            surface = pal.card, onSurface = pal.text
        )
    } else {
        lightColorScheme(
            primary = pal.primary, onPrimary = pal.onPrimary,
            primaryContainer = pal.primaryContainer, onPrimaryContainer = pal.onPrimaryContainer,
            background = pal.bg, onBackground = pal.text,
            surface = pal.card, onSurface = pal.text
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val w = (view.context as? Activity)?.window
            if (w != null) {
                val c = WindowCompat.getInsetsController(w, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalPal provides pal) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
