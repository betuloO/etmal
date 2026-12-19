// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView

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

/**
 * Adapter for all dropdowns: the closed row gets a fixed text color (in the dialog theme it was
 * invisible otherwise, only the arrow remained); the open list stays as it is.
 */
internal fun Context.spinnerAdapter(items: List<String>, night: Boolean): ArrayAdapter<String> {
    val textColor = if (night) Color.WHITE else Color.rgb(0x20, 0x20, 0x20)
    val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = super.getView(position, convertView, parent) as TextView
            v.setTextColor(textColor)
            v.textSize = 16f
            return v
        }
    }
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    return adapter
}

/** Calls block when an entry is selected. */
internal fun Spinner.onSelected(block: () -> Unit) {
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = block()
        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}

/** Calls block when the slider moves. */
internal fun SeekBar.onProgress(block: () -> Unit) {
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = block()
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    })
}

/** Calls block with the new text when the field's content changes. */
internal fun EditText.onTextChanged(block: (String) -> Unit) {
    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) = block(s?.toString() ?: "")
    })
}
