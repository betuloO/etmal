// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.format.DateFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Draws the dial. Drawing space: -100…100 in both directions, centre at 0/0, y pointing down. */
object ClockRenderer {
    private val GRAY = DialColors.GRAY
    private val BLACK = DialColors.BLACK
    private val LIGHT = DialColors.LIGHT
    private val HAND = DialColors.HAND

    private const val MAX_LABEL_WIDTH = 70f

    /**
     * Font: if etmal_font_regular.ttf (or .otf) and etmal_font_bold.ttf exist in app/src/main/res/font/,
     * they are used. Otherwise the system font applies.
     */
    private fun font(context: Context, name: String, fallback: Typeface): Typeface {
        @Suppress("DiscouragedApi")   // optional resource: looked up by name so the build works without it
        val id = context.resources.getIdentifier(name, "font", context.packageName)
        return if (id != 0) context.resources.getFont(id) else fallback
    }

    /** Point at radius r for hour h (0 at the bottom, 12 at the top, clockwise). */
    private fun pt(r: Float, h: Float): Pair<Float, Float> {
        val a = Math.toRadians(((h - 12f) * 15f).toDouble())
        return Pair((r * sin(a)).toFloat(), (-r * cos(a)).toFloat())
    }

    /**
     * Magnifier of the settings preview (about 4×): fixed area around 12 (drawing space). It shows the main numeral
     * and main tick in the accent color with outline, the ticks, the rim marker and the hand tip, drawn at the
     * sample time MAGNIFIER_MINUTE (marker just right of the main tick). It does not follow the real time.
     */
    val MAGNIFIER_AREA = RectF(-25f, -105f, 25f, -55f)
    const val MAGNIFIER_MINUTE = 12 * 60 + 20

    /** Blend between black (v = 0) and gray (v = 1). */
    private fun mix(v: Double): Int {
        fun ch(a: Int, b: Int) = (a + (b - a) * v).roundToInt()
        return Color.rgb(
            ch(Color.red(BLACK), Color.red(GRAY)),
            ch(Color.green(BLACK), Color.green(GRAY)),
            ch(Color.blue(BLACK), Color.blue(GRAY))
        )
    }

    /** Whether a display slot shows anything (lettering only if the text is not empty). */
    private fun slotOn(content: SlotContent, label: String): Boolean =
        content != SlotContent.OFF && (content != SlotContent.TEXT || label.trim().isNotEmpty())

    /** Date patterns of the phone's region, e.g. "dd.MM." (Germany), "dd/MM" (UK) or "MM/dd" (US). */
    private class DatePatterns(val short: String, val withYear: String)

    private fun datePatterns(context: Context): DatePatterns {
        val locale = AppLanguage.dateLocale(context)
        return DatePatterns(
            DateFormat.getBestDateTimePattern(locale, "ddMM"),
            DateFormat.getBestDateTimePattern(locale, "ddMMyy")
        )
    }

    /** Lettering (accent color), time or date (light color) centred at height y; text that is too wide is shrunk. */
    private fun drawSlot(
        c: Canvas, p: Paint, font: Typeface, content: SlotContent, y: Float,
        label: String, accent: Int, minuteOfDay: Int, date: LocalDate, dates: DatePatterns, oc: Float
    ) {
        val text: String
        val color: Int
        val size: Float
        val spacing: Float
        when (content) {
            SlotContent.OFF -> return
            SlotContent.TEXT -> { text = label.trim(); color = accent; size = 11f; spacing = 1.5f }
            SlotContent.TIME -> { text = ClockMath.formatTime(minuteOfDay); color = LIGHT; size = 15f; spacing = 1f }
            SlotContent.DATE -> { text = ClockMath.formatDate(date, dates.short); color = LIGHT; size = 11f; spacing = 1f }
            SlotContent.DATE_YEAR -> { text = ClockMath.formatDate(date, dates.withYear); color = LIGHT; size = 11f; spacing = 1f }
        }
        if (text.isEmpty()) return
        p.textAlign = Paint.Align.CENTER
        p.typeface = font
        p.textSize = size
        p.letterSpacing = spacing / size
        val w = p.measureText(text)
        if (w > MAX_LABEL_WIDTH) p.textSize = size * MAX_LABEL_WIDTH / w
        if (oc > 0f && content == SlotContent.TEXT) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2f * oc
            p.strokeJoin = Paint.Join.ROUND
            p.color = HAND
            c.drawText(text, 0f, y + p.textSize * .35f, p)
        }
        p.style = Paint.Style.FILL
        p.color = color
        c.drawText(text, 0f, y + p.textSize * .35f, p)
        p.letterSpacing = 0f
    }

    /**
     * Rim marker in the direction of the hand. The accent shape is scaled by ms (0.5 to 2.0) around radius 92;
     * its border has the same width everywhere (m): light outline (width oc) or dark border (0.675).
     * At ms = 1, line, dot and triangle do not cover the ticks at :15/:30/:45 (radius 94 to 97).
     */
    private fun drawMarker(c: Canvas, p: Paint, style: MarkerStyle, accent: Int, oc: Float, ms: Float) {
        val m = if (oc > 0f) oc else 0.675f
        val ob = if (oc > 0f) HAND else BLACK
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        when (style) {
            MarkerStyle.LINE -> {
                val y1 = -(92f - 2.05f * ms)
                val y2 = -(92f + 2.05f * ms)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.35f * ms + 2f * m
                p.color = ob
                c.drawLine(0f, y1, 0f, y2, p)
                p.strokeWidth = 1.35f * ms
                p.color = accent
                c.drawLine(0f, y1, 0f, y2, p)
            }
            MarkerStyle.DOT -> {
                p.style = Paint.Style.FILL
                p.color = ob
                c.drawCircle(0f, -92f, 1.1f * ms + m, p)
                p.color = accent
                c.drawCircle(0f, -92f, 1.1f * ms, p)
            }
            MarkerStyle.TRIANGLE -> {
                val tri = Path().apply {
                    // tip points outwards (radius 92 + 2.6 ms), base inwards
                    moveTo(0f, -(92f + 2.6f * ms)); lineTo(-1.8f * ms, -(92f - 2.6f * ms))
                    lineTo(1.8f * ms, -(92f - 2.6f * ms)); close()
                }
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2f * m
                p.color = ob
                c.drawPath(tri, p)
                p.style = Paint.Style.FILL
                p.color = accent
                c.drawPath(tri, p)
            }
            MarkerStyle.OFF -> Unit
        }
    }

    /**
     * Draws the widget with the settings cfg. Light/dark follows the sun if sun is set, otherwise the classic dial
     * (gray at the top, black at the bottom). sizeDp controls the number of numerals and the text slots, sizePx the
     * bitmap size. detail: draw only this area of the drawing space onto the whole bitmap (magnifier).
     */
    fun render(
        context: Context, sizePx: Int, sizeDp: Float, minuteOfDay: Int, date: LocalDate, sun: SunTimes?, cfg: WidgetConfig,
        detail: RectF? = null
    ): Bitmap {
        val label = cfg.text
        val accent = cfg.accent
        val top = cfg.top
        val bottom = cfg.bottom
        val fontNormal = font(context, "etmal_font_regular", Typeface.create("sans-serif-medium", Typeface.NORMAL))
        val fontBold = font(context, "etmal_font_bold", Typeface.create(fontNormal, Typeface.BOLD))
        val dates = datePatterns(context)

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (detail == null) {
            c.translate(sizePx / 2f, sizePx / 2f)
            c.scale(sizePx / 200f, sizePx / 200f)
        } else {
            c.scale(sizePx / detail.width(), sizePx / detail.height())
            c.translate(-detail.left, -detail.top)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outline around everything in 100 % accent color (not the hand, whose color is freely adjustable)
        val outlined = when (cfg.outline) {
            OutlineMode.ON -> true
            OutlineMode.OFF -> false
            OutlineMode.AUTO -> ClockMath.isLowContrast(accent, GRAY, BLACK)
        }
        val oc = if (outlined) cfg.outlineW.coerceIn(1, 6) / 10f else 0f   // outline width per side, 0 = off

        // Dial
        p.style = Paint.Style.FILL
        if (sun == null) {
            p.shader = LinearGradient(0f, -98f, 0f, 98f, intArrayOf(GRAY, GRAY, BLACK, BLACK),
                floatArrayOf(0f, .4f, .6f, 1f), Shader.TileMode.CLAMP)
        } else {
            // One sweep gradient with 360 color stops (one per degree). Android starts at 3 o'clock, so it is rotated
            // by -90° to put stop i at i degrees clockwise from the top. Top = noon.
            val colors = IntArray(361) { i ->
                val minute = ((i + 180.0) % 360.0) / 360.0 * 1440.0
                mix(SunMath.brightness(minute, sun))
            }
            p.shader = SweepGradient(0f, 0f, colors, null).apply {
                setLocalMatrix(Matrix().apply { setRotate(-90f) })
            }
        }
        c.drawCircle(0f, 0f, 98f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1f
        p.color = Color.argb(36, 255, 255, 255)
        c.drawCircle(0f, 0f, 98f, p)

        // Ticks every 15 minutes, hour ticks, 4 main ticks in the accent color
        val tickStep = ClockMath.tickStepMinutes(sizeDp)
        for (i in 0 until 1440 / tickStep) {
            val mn = i * tickStep
            val h = mn / 60f
            val main = mn % 360 == 0
            val hour = mn % 60 == 0
            val r1 = if (main) 88f else if (hour) 91f else 94f
            val w = if (main) 2.2f else if (hour) 1.1f else .6f
            // Main ticks fully opaque (same color as the main numerals; the outline does not show through)
            val alpha = if (main) 255 else (255 * (if (hour) .85f else .45f)).toInt()
            val (x1, y1) = pt(r1, h)
            val (x2, y2) = pt(97f, h)
            if (main && oc > 0f) {
                // square ends, extended by oc: the border is as wide at the ends as at the sides
                val (ux1, uy1) = pt(r1 - oc, h)
                val (ux2, uy2) = pt(97f + oc, h)
                p.strokeCap = Paint.Cap.BUTT
                p.strokeWidth = w + 2f * oc
                p.color = HAND
                p.alpha = alpha
                c.drawLine(ux1, uy1, ux2, uy2, p)
            }
            p.strokeWidth = w
            p.color = if (main) accent else LIGHT
            p.alpha = alpha
            c.drawLine(x1, y1, x2, y2, p)
        }

        // Numerals
        val step = ClockMath.labelStep(sizeDp)
        val fs = when (step) { 1 -> 10f; 2 -> 12.5f; 3 -> 15f; else -> 19f }
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        for (k in 0 until 24 step step) {
            val main = k % 6 == 0
            val size = if (main) fs * 1.15f else fs
            p.textSize = size
            p.typeface = if (main) fontBold else fontNormal
            p.color = if (main) accent else LIGHT
            val (x, y) = pt(75f, k.toFloat())
            if (main && oc > 0f) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2f * oc
                p.strokeJoin = Paint.Join.ROUND
                p.color = HAND
                c.drawText(k.toString(), x, y + size * .35f, p)
                p.style = Paint.Style.FILL
                p.color = accent
            }
            c.drawText(k.toString(), x, y + size * .35f, p)
        }

        // Display slots (lettering, time, date), from 120 dp
        if (sizeDp >= 120f) {
            fun slot(content: SlotContent, y: Float) =
                drawSlot(c, p, fontBold, content, y, label, accent, minuteOfDay, date, dates, oc)
            if (cfg.dodge) {
                // Dodge mode: block in the half the hand does not point into (line 1 above line 2)
                val low = ClockMath.dodgeLow(minuteOfDay)
                if (slotOn(top, label) && slotOn(bottom, label)) {
                    slot(top, if (low) 26f else -46f)
                    slot(bottom, if (low) 46f else -26f)
                } else {
                    val y = if (low) 32f else -32f
                    slot(top, y)
                    slot(bottom, y)
                }
            } else {
                slot(top, -32f)
                slot(bottom, 32f)
            }
        }

        val angle = ClockMath.handAngle(minuteOfDay).toFloat()

        // Rim marker in the direction of the hand
        c.save()
        c.rotate(angle)
        drawMarker(c, p, cfg.marker, accent, oc, cfg.markerSize.coerceIn(5, 20) / 10f)
        c.restore()

        // Hour hand (points up at rest, rotated by the angle)
        c.save()
        c.rotate(angle)
        val blade = Path().apply {
            moveTo(0f, -62f); lineTo(3.8f, -6f); lineTo(0f, 11f); lineTo(-3.8f, -6f); close()
        }
        p.style = Paint.Style.FILL
        p.color = ClockMath.blendColors(HAND, accent, cfg.handMix / 100.0)   // hand color: white to accent
        c.drawPath(blade, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = .6f
        p.color = Color.argb(89, 0, 0, 0)
        c.drawPath(blade, p)
        p.strokeWidth = 1.1f
        p.strokeCap = Paint.Cap.ROUND
        p.color = accent
        c.drawLine(0f, -8f, 0f, -52f, p)
        c.restore()

        // Hub
        p.style = Paint.Style.FILL
        p.color = BLACK
        c.drawCircle(0f, 0f, 5.5f, p)
        p.style = Paint.Style.STROKE
        if (oc > 0f) {
            p.strokeWidth = 1.6f + 2f * oc
            p.color = HAND
            c.drawCircle(0f, 0f, 5.5f, p)
        }
        p.strokeWidth = 1.6f
        p.color = accent
        c.drawCircle(0f, 0f, 5.5f, p)
        p.style = Paint.Style.FILL
        p.color = LIGHT
        c.drawCircle(0f, 0f, 1.6f, p)
        return bmp
    }
}
