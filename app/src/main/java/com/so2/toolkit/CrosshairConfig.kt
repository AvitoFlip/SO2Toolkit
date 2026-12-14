package com.so2.toolkit

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

const val STYLE_CROSS = 0
const val STYLE_T = 1
const val STYLE_DOT = 2
const val STYLE_CROSS_DOT = 3
const val STYLE_CIRCLE = 4
const val STYLE_CIRCLE_DOT = 5

object Prefs {
    private const val NAME = "so2_prefs"
    fun get(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
}

/**
 * Все размеры хранятся в промилле (‰) от МЕНЬШЕЙ стороны экрана.
 * Поэтому прицел сам масштабируется под любое разрешение / растяжку / поворот.
 */
data class CrosshairConfig(
    val style: Int = STYLE_CROSS,
    val color: Int = Color.parseColor("#00FF00"),
    val length: Int = 18,
    val thickness: Int = 3,
    val gap: Int = 8,
    val dot: Int = 5,
    val radius: Int = 25,
    val opacity: Int = 100,
    val outline: Boolean = true,
    val offsetX: Int = 0,
    val offsetY: Int = 0
) {
    fun save(p: SharedPreferences) {
        p.edit()
            .putInt("ch_style", style)
            .putInt("ch_color", color)
            .putInt("ch_length", length)
            .putInt("ch_thickness", thickness)
            .putInt("ch_gap", gap)
            .putInt("ch_dot", dot)
            .putInt("ch_radius", radius)
            .putInt("ch_opacity", opacity)
            .putBoolean("ch_outline", outline)
            .putInt("ch_offx", offsetX)
            .putInt("ch_offy", offsetY)
            .apply()
    }

    companion object {
        fun load(p: SharedPreferences): CrosshairConfig {
            val d = CrosshairConfig()
            return CrosshairConfig(
                style = p.getInt("ch_style", d.style),
                color = p.getInt("ch_color", d.color),
                length = p.getInt("ch_length", d.length),
                thickness = p.getInt("ch_thickness", d.thickness),
                gap = p.getInt("ch_gap", d.gap),
                dot = p.getInt("ch_dot", d.dot),
                radius = p.getInt("ch_radius", d.radius),
                opacity = p.getInt("ch_opacity", d.opacity),
                outline = p.getBoolean("ch_outline", d.outline),
                offsetX = p.getInt("ch_offx", d.offsetX),
                offsetY = p.getInt("ch_offy", d.offsetY)
            )
        }
    }
}
