// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.graphics.Color

/** Fixed colors of the dial. The accent color can be set per widget (default: green). */
object DialColors {
    val GRAY = Color.rgb(0x3F, 0x42, 0x46)
    val BLACK = Color.rgb(0x0D, 0x0E, 0x10)
    val LIGHT = Color.rgb(0xE9, 0xE8, 0xE3)
    val HAND = Color.rgb(0xF4, 0xF3, 0xEE)
    val DEFAULT_ACCENT = Color.rgb(0x2E, 0xC4, 0x6B)

    /**
     * Palette for the accent color (plus custom colors via color picker or hex code).
     * Every palette color has a contrast above 3 on gray, so it needs neither a warning nor the auto outline.
     */
    val PALETTE = intArrayOf(
        Color.parseColor("#2EC46B"), Color.parseColor("#A5D63A"), Color.parseColor("#F2C94C"),
        Color.parseColor("#FF8A2B"), Color.parseColor("#F05E5E"), Color.parseColor("#F25FA8"),
        Color.parseColor("#A275FF"), Color.parseColor("#4490EC"), Color.parseColor("#2DC7F0"),
        Color.parseColor("#1FC8B8")
    )
}
