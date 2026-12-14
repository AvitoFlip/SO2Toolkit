package com.so2.toolkit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.max
import kotlin.math.min

/**
 * Рисует прицел строго по центру своей области.
 * Единица измерения = 1/1000 меньшей стороны view, поэтому прицел
 * автоматически подстраивается под размер экрана / разрешение / поворот.
 */
class CrosshairView(context: Context) : View(context) {

    var config: CrosshairConfig = CrosshairConfig()
        set(value) {
            field = value
            invalidate()
        }

    /** Для превью в приложении: единица в пикселях реального экрана (0 = считать по размеру view). */
    var fixedUnit: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val c = config
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val u = if (fixedUnit > 0f) fixedUnit else min(w, h) / 1000f
        val cx = w / 2f + c.offsetX * u
        val cy = h / 2f + c.offsetY * u
        val a = c.opacity.coerceIn(0, 100) * 255 / 100
        val main = (c.color and 0x00FFFFFF) or (a shl 24)

        if (c.outline) {
            val ow = max(1f, u * 1.2f)
            drawShapes(canvas, cx, cy, c, u, ow, a shl 24)
        }
        drawShapes(canvas, cx, cy, c, u, 0f, main)
    }

    private fun drawShapes(
        canvas: Canvas, cx: Float, cy: Float, c: CrosshairConfig,
        u: Float, extra: Float, color: Int
    ) {
        val th = max(1f, c.thickness * u) + 2f * extra
        val len = c.length * u
        val gap = c.gap * u
        val radius = c.radius * u
        val dotR = max(1f, c.dot * u) / 2f + extra

        paint.color = color
        paint.strokeCap = Paint.Cap.BUTT

        val hasLines = c.style == STYLE_CROSS || c.style == STYLE_CROSS_DOT || c.style == STYLE_T
        val hasDot = c.style == STYLE_DOT || c.style == STYLE_CROSS_DOT || c.style == STYLE_CIRCLE_DOT
        val hasCircle = c.style == STYLE_CIRCLE || c.style == STYLE_CIRCLE_DOT

        if (hasLines) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = th
            val s = max(0f, gap - extra)
            val e = gap + len + extra
            canvas.drawLine(cx + s, cy, cx + e, cy, paint)
            canvas.drawLine(cx - s, cy, cx - e, cy, paint)
            canvas.drawLine(cx, cy + s, cx, cy + e, paint)
            if (c.style != STYLE_T) canvas.drawLine(cx, cy - s, cx, cy - e, paint)
        }
        if (hasCircle) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = th
            canvas.drawCircle(cx, cy, radius, paint)
        }
        if (hasDot) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(cx, cy, dotR, paint)
        }
    }
}
