// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color

/**
 * Tint for radio buttons and check boxes: checked in the app's accent green, unchecked in gray.
 * Set directly on the views because some vendor themes (Samsung, dark mode) ignore the theme's accent color
 * and draw the checked state nearly invisible.
 */
fun Context.checkTint(): ColorStateList {
    val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    return ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(getColor(R.color.accent), if (night) Color.rgb(0xB0, 0xB0, 0xB0) else Color.rgb(0x70, 0x70, 0x70))
    )
}
