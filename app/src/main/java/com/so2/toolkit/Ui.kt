package com.so2.toolkit

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

object Theme {
    val BG = Color.parseColor("#0F1115")
    val CARD = Color.parseColor("#1A1D24")
    val BTN = Color.parseColor("#2A2F3A")
    val ACCENT = Color.parseColor("#4ADE80")
    val TEXT = Color.parseColor("#E6E8EB")
    val SUB = Color.parseColor("#8B93A1")
}

class SeekHandle(val view: View, private val bar: SeekBar, private val lo: Int) {
    fun set(v: Int) {
        bar.progress = (v - lo).coerceIn(0, bar.max)
    }
}

class Ui(private val ctx: Context) {

    private val density = ctx.resources.displayMetrics.density

    fun dp(v: Int): Int = (v * density + 0.5f).toInt()

    fun vbox(): LinearLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    fun card(title: String): LinearLayout {
        val c = vbox()
        c.setPadding(dp(14), dp(12), dp(14), dp(14))
        c.background = GradientDrawable().apply {
            setColor(Theme.CARD)
            cornerRadius = dp(14).toFloat()
        }
        c.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) }
        c.addView(text(title, 17f, Theme.ACCENT, true))
        return c
    }

    fun text(s: String, sp: Float = 14f, color: Int = Theme.TEXT, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = s
            textSize = sp
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) }
        }

    fun hint(s: String): TextView = text(s, 12f, Theme.SUB)

    fun button(label: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(ctx).apply {
            text = label
            isAllCaps = false
            setTextColor(if (primary) Color.BLACK else Theme.TEXT)
            background = GradientDrawable().apply {
                setColor(if (primary) Theme.ACCENT else Theme.BTN)
                cornerRadius = dp(10).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(46)).apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
        }

    fun toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch =
        Switch(ctx).apply {
            text = label
            setTextColor(Theme.TEXT)
            isChecked = checked
            setOnCheckedChangeListener { _, b -> onChange(b) }
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) }
        }

    fun seek(
        title: String, lo: Int, hi: Int, value: Int,
        suffix: String = "", onChange: (Int) -> Unit
    ): SeekHandle {
        val box = vbox()
        val tv = text("$title: $value$suffix", 13f)
        val bar = SeekBar(ctx)
        bar.max = hi - lo
        bar.progress = (value - lo).coerceIn(0, hi - lo)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                val v = p + lo
                tv.text = "$title: $v$suffix"
                if (fromUser) onChange(v)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(tv)
        box.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
        return SeekHandle(box, bar, lo)
    }

    fun spinner(items: List<String>, selected: Int, onSelect: (Int) -> Unit): Spinner {
        val sp = Spinner(ctx)
        val ad = ArrayAdapter(ctx, android.R.layout.simple_spinner_item, items)
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sp.adapter = ad
        sp.setSelection(selected)
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                onSelect(pos)
            }

            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        sp.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) }
        return sp
    }

    fun edit(hintText: String, initial: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText =
        EditText(ctx).apply {
            hint = hintText
            setText(initial)
            inputType = type
            setTextColor(Theme.TEXT)
            setHintTextColor(Theme.SUB)
            textSize = 14f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) }
        }

    fun row(vararg views: View): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                if (i > 0) marginStart = dp(8)
            })
        }
    }
}
