// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

/**
 * Accent color section of the settings page: palette and custom color tiles, the number of custom tiles,
 * the hex field and the contrast warning. Custom colors are only saved on "Done" ([saveCustom]).
 * [onAccentChanged] is called whenever the accent color changes, to redraw the preview.
 */
internal class AccentSection(
    private val activity: Activity,
    private val night: Boolean,
    initialAccent: Int,
    savedInstanceState: Bundle?,
    private val onAccentChanged: () -> Unit
) {
    var accent = initialAccent
        private set
    private var customCount = savedInstanceState?.getInt(STATE_CUSTOM_COUNT, 0)?.takeIf { it > 0 }
        ?: WidgetPrefs.customCount(activity)
    private var customColors: MutableList<Int> =
        (savedInstanceState?.getIntArray(STATE_CUSTOM_COLORS)?.toList() ?: WidgetPrefs.customColors(activity))
            .toMutableList()
    private val swatches = mutableListOf<Pair<View, Int>>()
    private val grid = GridLayout(activity).apply { columnCount = 6 }
    private lateinit var hexEdit: EditText
    private lateinit var warn: TextView

    /** Adds the section's views to the page. label creates a section heading. */
    fun addTo(root: LinearLayout, label: (String) -> TextView) {
        root.addView(label(activity.getString(R.string.label_accent)))
        rebuildSwatches()
        root.addView(grid)
        root.addView(TextView(activity).apply {
            text = activity.getString(R.string.accent_help)
            textSize = 12f
        })
        root.addView(label(activity.getString(R.string.label_custom_count)))
        val customSpinner = Spinner(activity).apply {
            adapter = activity.spinnerAdapter((1..WidgetPrefs.MAX_CUSTOM).map { it.toString() }, night)
            setSelection(customCount - 1)
        }
        root.addView(customSpinner)
        customSpinner.onSelected {
            val n = customSpinner.selectedItemPosition + 1
            if (n != customCount) {
                customCount = n
                customColors = customColors.takeLast(n).toMutableList()
                rebuildSwatches()
            }
        }
        hexEdit = EditText(activity).apply {
            hint = "#2EC46B"
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_DONE
            setText(ClockMath.hexString(accent))
        }
        root.addView(hexEdit)
        hexEdit.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) commitHex() }
        hexEdit.setOnEditorActionListener { _, _, _ -> commitHex(); false }
        warn = TextView(activity).apply {
            setTextColor(if (night) Color.rgb(0xFF, 0x8A, 0x80) else Color.rgb(0xB3, 0x26, 0x1E))
        }
        root.addView(warn)
        hexEdit.onTextChanged { s ->
            ClockMath.parseHexColor(s, allowShort = false)?.let { setAccent(it, false) }
        }
    }

    /** Keeps the unsaved custom colors when Android rebuilds the page. */
    fun saveState(outState: Bundle) {
        outState.putIntArray(STATE_CUSTOM_COLORS, customColors.toIntArray())
        outState.putInt(STATE_CUSTOM_COUNT, customCount)
    }

    /** The color in the hex field for "Done", or null (with an error shown on the field) if it cannot be read. */
    fun enteredColorOrShowError(): Int? {
        val color = ClockMath.parseHexColor(hexEdit.text.toString(), allowShort = true)
        if (color == null) {
            hexEdit.error = activity.getString(R.string.hex_error)
            hexEdit.requestFocus()
        }
        return color
    }

    /** On "Done": keeps the chosen color as a custom tile and saves the custom tiles. */
    fun saveCustom(color: Int) {
        rememberCustom(color)
        WidgetPrefs.saveCustom(activity, customColors, customCount)
    }

    /** Rebuilds the color grid: fixed palette, custom colors (long press = edit), and the "+" tile at the end. */
    private fun rebuildSwatches() {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun params() = GridLayout.LayoutParams().apply {
            width = dp(40)
            height = dp(40)
            setMargins(dp(4), dp(4), dp(4), dp(4))
        }
        grid.removeAllViews()
        swatches.clear()
        DialColors.PALETTE.forEach { color ->
            val swatch = View(activity)
            swatch.layoutParams = params()
            swatch.contentDescription = ClockMath.hexString(color)
            swatch.setOnClickListener { setAccent(color, true) }
            swatches.add(Pair(swatch, color))
            grid.addView(swatch)
        }
        customColors.forEachIndexed { index, color ->
            val swatch = View(activity)
            swatch.layoutParams = params()
            swatch.contentDescription = activity.getString(R.string.custom_color_desc, ClockMath.hexString(color))
            swatch.setOnClickListener { setAccent(color, true) }
            swatch.setOnLongClickListener { openPicker(index); true }
            swatches.add(Pair(swatch, color))
            grid.addView(swatch)
        }
        val plus = TextView(activity).apply {
            layoutParams = params()
            contentDescription = activity.getString(R.string.pick_color_desc)
            text = "+"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(if (night) Color.rgb(0xB0, 0xB0, 0xB0) else Color.rgb(0x60, 0x60, 0x60))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(
                    dp(1).coerceAtLeast(1), if (night) Color.rgb(0x80, 0x80, 0x80) else Color.GRAY,
                    dp(4).toFloat(), dp(3).toFloat()
                )
            }
            setOnClickListener { openPicker(-1) }
        }
        grid.addView(plus)
        restyleSwatches()
    }

    /** Highlights the tile that matches the accent color. */
    private fun restyleSwatches() {
        val density = activity.resources.displayMetrics.density
        val ringSelected = if (night) Color.WHITE else Color.rgb(0x20, 0x20, 0x20)
        val ringNormal = if (night) Color.rgb(0x80, 0x80, 0x80) else Color.LTGRAY
        swatches.forEach { (view, c) ->
            view.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                val selected = c == accent
                setStroke(((if (selected) 3 else 1) * density).toInt().coerceAtLeast(1),
                    if (selected) ringSelected else ringNormal)
            }
        }
    }

    /** Hex entry confirmed (focus left or Done key): select the color and keep it as a custom tile. */
    private fun commitHex() {
        val color = ClockMath.parseHexColor(hexEdit.text.toString(), allowShort = true) ?: return
        rememberCustom(color)
        setAccent(color, true)
    }

    /** Adds a color to the custom tiles (not if it is already in the palette or the list). Saved on "Done". */
    private fun rememberCustom(color: Int) {
        val updated = ClockMath.addCustomColor(customColors, color, DialColors.PALETTE, customCount)
        if (updated != customColors) {
            customColors = updated.toMutableList()
            rebuildSwatches()
        }
    }

    /** Color picker. index >= 0: edit an existing custom tile (with Delete); -1: new color, starting at the accent. */
    private fun openPicker(index: Int) {
        val start = if (index >= 0) customColors[index] else accent
        ColorPickerDialog.show(
            activity, start, index >= 0,
            onOk = { color ->
                if (index >= 0) {
                    customColors[index] = color
                    // no duplicate tiles: a color already in the palette or the list is not shown twice
                    customColors = customColors.distinct().filter { it !in DialColors.PALETTE }.toMutableList()
                    rebuildSwatches()
                } else {
                    rememberCustom(color)
                }
                setAccent(color, true)
            },
            onDelete = {
                customColors.removeAt(index)
                rebuildSwatches()
                setAccent(accent, false)
            }
        )
    }

    /** Sets the accent color, highlights its tile, warns on weak contrast and redraws the preview. */
    fun setAccent(color: Int, updateField: Boolean) {
        accent = color
        if (updateField) hexEdit.setText(ClockMath.hexString(color))
        restyleSwatches()
        warn.text = if (ClockMath.isLowContrast(color, DialColors.GRAY, DialColors.BLACK))
            activity.getString(R.string.low_contrast) else ""
        onAccentChanged()
    }

    private companion object {
        const val STATE_CUSTOM_COLORS = "custom_colors"
        const val STATE_CUSTOM_COUNT = "custom_count"
    }
}
