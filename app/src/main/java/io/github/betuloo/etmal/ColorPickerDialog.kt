// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.max
import kotlin.math.min

private fun clamp01(x: Float): Double = max(0f, min(1f, x)).toDouble()

/** Color plane: saturation to the right, brightness upwards, for the current hue. */
private class SatValView(context: Context, private val onPick: (Double, Double) -> Unit) : View(context) {
    var hue = 0.0
        set(value) {
            field = value
            rebuild()
            invalidate()
        }
    var sat = 1.0
    var bri = 1.0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val density = context.resources.displayMetrics.density

    private fun rebuild() {
        if (width == 0 || height == 0) return
        val brightness = LinearGradient(0f, 0f, 0f, height.toFloat(), Color.WHITE, Color.BLACK, Shader.TileMode.CLAMP)
        val saturation = LinearGradient(
            0f, 0f, width.toFloat(), 0f, Color.WHITE, ClockMath.hsvToColor(hue, 1.0, 1.0), Shader.TileMode.CLAMP
        )
        paint.shader = ComposeShader(brightness, saturation, PorterDuff.Mode.MULTIPLY)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val x = (sat * width).toFloat()
        val y = ((1.0 - bri) * height).toFloat()
        ring.strokeWidth = 3f * density
        ring.color = Color.BLACK
        canvas.drawCircle(x, y, 8f * density, ring)
        ring.strokeWidth = 1.5f * density
        ring.color = Color.WHITE
        canvas.drawCircle(x, y, 8f * density, ring)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                sat = clamp01(event.x / width)
                bri = 1.0 - clamp01(event.y / height)
                onPick(sat, bri)
                invalidate()
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

/** Hue bar (0 to 360 degrees). */
private class HueBarView(context: Context, private val onPick: (Double) -> Unit) : View(context) {
    var hue = 0.0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val density = context.resources.displayMetrics.density

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val colors = IntArray(7) { ClockMath.hsvToColor(it * 60.0, 1.0, 1.0) }
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, colors, null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val x = (hue / 360.0 * width).toFloat()
        ring.strokeWidth = 4f * density
        ring.color = Color.BLACK
        canvas.drawLine(x, 0f, x, height.toFloat(), ring)
        ring.strokeWidth = 2f * density
        ring.color = Color.WHITE
        canvas.drawLine(x, 0f, x, height.toFloat(), ring)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                hue = clamp01(event.x / width) * 360.0
                onPick(hue)
                invalidate()
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

/** Dialog for picking a custom color: plane, hue bar, preview (old/new) and hex field. */
object ColorPickerDialog {
    fun show(context: Context, start: Int, canDelete: Boolean, onOk: (Int) -> Unit, onDelete: () -> Unit) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val (h0, s0, v0) = ClockMath.colorToHsv(start)
        var hue = h0
        var sat = s0
        var bri = v0
        var updatingHex = false

        val newBox = View(context)
        val hexEdit = EditText(context).apply {
            hint = "#2EC46B"
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(9))
        }
        lateinit var plane: SatValView
        lateinit var bar: HueBarView

        fun current() = ClockMath.hsvToColor(hue, sat, bri)
        fun refresh(writeHex: Boolean) {
            if (plane.hue != hue) plane.hue = hue
            plane.sat = sat
            plane.bri = bri
            plane.invalidate()
            bar.hue = hue
            bar.invalidate()
            newBox.setBackgroundColor(current())
            if (writeHex) {
                updatingHex = true
                hexEdit.setText(ClockMath.hexString(current()))
                updatingHex = false
            }
        }
        plane = SatValView(context) { s, b ->
            sat = s
            bri = b
            refresh(true)
        }
        bar = HueBarView(context) { h ->
            hue = h
            refresh(true)
        }
        hexEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (updatingHex) return
                ClockMath.parseHexColor(s?.toString() ?: "", allowShort = false)?.let { c ->
                    val t = ClockMath.colorToHsv(c)
                    hue = t.first
                    sat = t.second
                    bri = t.third
                    refresh(false)
                }
            }
        })
        refresh(true)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), 0)
        }
        root.addView(plane, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(200)))
        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)).apply {
            topMargin = dp(12)
        })
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val oldBox = View(context).apply { setBackgroundColor(start) }
        row.addView(oldBox, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) })
        row.addView(newBox, LinearLayout.LayoutParams(0, dp(36), 1f))
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(12)
        })
        root.addView(hexEdit)

        val builder = AlertDialog.Builder(context)
            .setTitle(R.string.picker_title)
            .setView(ScrollView(context).apply { addView(root) })
            .setPositiveButton(R.string.picker_apply) { _, _ ->
                val typed = ClockMath.parseHexColor(hexEdit.text.toString(), allowShort = true)
                onOk(typed ?: current())
            }
            .setNegativeButton(R.string.cancel, null)
        if (canDelete) builder.setNeutralButton(R.string.picker_delete) { _, _ -> onDelete() }
        builder.show()
    }
}
