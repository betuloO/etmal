// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Pure calculations without Android dependencies, so they can be checked by plain unit tests. */
object ClockMath {
    /** Hand angle in degrees, clockwise from the top. 0:00 = 180° (bottom), 12:00 = 0° (top). 15° per hour. */
    fun handAngle(minuteOfDay: Int): Double = (minuteOfDay / 1440.0 * 360.0 + 180.0) % 360.0

    fun minuteOfDay(t: LocalTime): Int = t.hour * 60 + t.minute

    /** Hours between two labelled numerals; small dials show fewer numerals. */
    fun labelStep(sizeDp: Float): Int = when {
        sizeDp < 130f -> 6
        sizeDp < 200f -> 3
        sizeDp < 280f -> 2
        else -> 1
    }

    /** Tick spacing in minutes: 15 at every size (ticks at :15, :30 and :45). */
    @Suppress("UNUSED_PARAMETER")
    fun tickStepMinutes(sizeDp: Float): Int = 15

    /**
     * Side length of the square dial in dp, taken from the widget's maximum dimensions. The maximum on purpose:
     * if the real widget is smaller, the image is only scaled down (fitCenter). Some launchers report minimum
     * dimensions far below the real size, which would hide numerals.
     */
    fun dialSizeDp(maxW: Int, maxH: Int): Float = min(maxW, maxH).toFloat()

    /** Dodge mode: when the hand points into the upper half (6:00 to 18:00), the text belongs in the lower half. */
    fun dodgeLow(minuteOfDay: Int): Boolean = minuteOfDay in 360 until 1080

    /** Mix of a (fraction = 0) and b (fraction = 1), ARGB at full opacity. */
    fun blendColors(a: Int, b: Int, fraction: Double): Int {
        fun ch(shift: Int): Int {
            val x = (a shr shift) and 0xFF
            val y = (b shr shift) and 0xFF
            return (x + (y - x) * fraction).roundToInt()
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Threshold for the "low contrast" warning and for the auto outline. */
    const val LOW_CONTRAST = 3.0

    /** Accent contrast on gray or black below LOW_CONTRAST: shows the warning and (in auto mode) the outline. */
    fun isLowContrast(accent: Int, gray: Int, black: Int): Boolean =
        min(contrastRatio(accent, gray), contrastRatio(accent, black)) < LOW_CONTRAST

    /** HSV (hue 0–360, saturation and value 0–1) as ARGB at full opacity. */
    fun hsvToColor(h: Double, s: Double, v: Double): Int {
        val hh = ((h % 360.0) + 360.0) % 360.0
        fun ch(n: Int): Int {
            val k = (n + hh / 60.0) % 6.0
            val x = v - v * s * max(0.0, min(min(k, 4.0 - k), 1.0))
            return (x * 255.0).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(5) shl 16) or (ch(3) shl 8) or ch(1)
    }

    /** ARGB as Triple(hue 0–360, saturation 0–1, value 0–1). */
    fun colorToHsv(argb: Int): Triple<Double, Double, Double> {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        var h = 0.0
        if (d > 0.0) {
            h = when (mx) {
                r -> ((g - b) / d) % 6.0
                g -> (b - r) / d + 2.0
                else -> (r - g) / d + 4.0
            } * 60.0
            if (h < 0.0) h += 360.0
        }
        return Triple(h, if (mx > 0.0) d / mx else 0.0, mx)
    }

    /**
     * Custom colors as a queue: a new color is appended, the oldest drop out (at most limit).
     * Colors already in the palette or in the list are not added twice.
     */
    fun addCustomColor(current: List<Int>, color: Int, palette: IntArray, limit: Int): List<Int> {
        val c = (0xFF shl 24) or (color and 0xFFFFFF)
        if (palette.contains(c) || current.contains(c)) return current.takeLast(limit)
        return (current + c).takeLast(limit)
    }

    /** Color list as text for storage, e.g. "#2EC46B,#FF8A2B". */
    fun encodeColors(colors: List<Int>): String = colors.joinToString(",") { hexString(it) }

    fun decodeColors(text: String): List<Int> =
        text.split(",").mapNotNull { parseHexColor(it, allowShort = false) }

    /** Start of the next full minute (milliseconds since 1970). */
    fun nextMinuteMillis(nowMillis: Long): Long = (nowMillis / 60_000L + 1L) * 60_000L

    /**
     * Coordinates as copied from a map app, e.g. "48.8584, 2.2945" (decimal point). Null for invalid input.
     * Compass letters work too: "48.86N, 2.29E" (S and W are negative; O is accepted as the German "Ost" = east).
     * A letter only counts when it stands alone, so a word such as "Wangen" after a number is not read as west.
     */
    fun parseCoordinates(text: String): Pair<Double, Double>? {
        val num = Regex("(-?)(\\d+(?:\\.\\d*)?|\\.\\d+)\\s*°?\\s*([NSEWOnsewo](?!\\p{L}))?")
        val parts = num.findAll(text).map { m ->
            val v = m.groupValues[2].toDouble()
            val negative = m.groupValues[1] == "-" || m.groupValues[3].uppercase() in setOf("S", "W")
            if (negative) -v else v
        }.toList()
        if (parts.size != 2) return null
        val lat = parts[0]
        val lon = parts[1]
        return if (abs(lat) <= 90.0 && abs(lon) <= 180.0) Pair(lat, lon) else null
    }

    /** Hex color (#RGB, #RRGGBB, #RRGGBBAA, with or without #) as ARGB at full opacity. Null for invalid input. */
    fun parseHexColor(text: String, allowShort: Boolean = true): Int? {
        val m = Regex("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$").find(text.trim()) ?: return null
        var hex = m.groupValues[1]
        if (hex.length == 3) {
            if (!allowShort) return null
            hex = hex.map { "$it$it" }.joinToString("")
        }
        return (0xFF000000L or hex.substring(0, 6).toLong(16)).toInt()
    }

    fun hexString(argb: Int): String = String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)

    /** Digital time HH:MM (24 hours, no seconds). */
    fun formatTime(minuteOfDay: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)

    /** Date in the given pattern, e.g. "dd.MM." (German) or "MM/dd" (US); the renderer picks it per locale. */
    fun formatDate(date: LocalDate, pattern: String): String =
        date.format(DateTimeFormatter.ofPattern(pattern, Locale.ROOT))

    private fun channel(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Int): Double =
        0.2126 * channel((argb shr 16) and 0xFF) + 0.7152 * channel((argb shr 8) and 0xFF) + 0.0722 * channel(argb and 0xFF)

    /** WCAG contrast ratio (1 to 21); below about 3, text is hard to read. */
    fun contrastRatio(a: Int, b: Int): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}
