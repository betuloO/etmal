// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import java.text.Collator
import java.util.Locale

/**
 * Settings page shown when the widget is placed. The design follows the system (light/dark).
 * A live preview at the top, fixed "Cancel" and "Done" buttons at the bottom, the settings in between (scrollable).
 * Nothing is saved before "Done", custom colors included; "Cancel" discards everything.
 */
class ConfigActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    private class LauncherApp(val label: String, val pkg: String)
    private class TapUi(val action: Spinner, val app: Spinner)

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var accent = DialColors.DEFAULT_ACCENT
    private var night = false
    private val swatches = mutableListOf<Pair<View, Int>>()
    private var customColors: MutableList<Int> = mutableListOf()
    private var customCount = WidgetPrefs.DEFAULT_CUSTOM
    /** Saved places (name + coordinates); changes are saved on "Done" like the custom colors. */
    private var places: MutableList<City> = mutableListOf()
    private lateinit var grid: GridLayout
    private lateinit var hexEdit: EditText
    private lateinit var warn: TextView
    private lateinit var exactHint: LinearLayout

    /** Returns the settings as they currently stand on the page (set in onCreate). */
    private var currentConfig: () -> WidgetConfig? = { null }
    private var preview: ImageView? = null
    private var lupe: ImageView? = null
    private var previewSizeDp = 110f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)   // cancel: the widget is not placed
        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        // After Android rebuilt the page (e.g. language change) continue with the unsaved state
        val restored = savedInstanceState?.getBoolean(STATE_DRAFT) == true
        val cfg = if (restored) WidgetPrefs.loadDraft(this) else WidgetPrefs.load(this, widgetId)
        places = (savedInstanceState?.getString(STATE_PLACES)?.let { WidgetPrefs.decodePlaces(it) }
            ?: WidgetPrefs.places(this)).toMutableList()
        accent = cfg.accent
        val mgr = AppWidgetManager.getInstance(this)
        previewSizeDp = ClockWidgetProvider.dialSizeDp(mgr, widgetId)
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(16))
        }
        fun label(s: String) = TextView(this).apply {
            text = s
            textSize = 16f
            setPadding(0, dp(14), 0, 0)
        }
        fun decimal(x: Double) = String.format(AppLanguage.locale(this), "%.1f", x)

        // Hint when the minute tick is inexact (permission "Alarms & reminders" missing)
        exactHint = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@ConfigActivity).apply {
                text = getString(R.string.exact_hint)
                textSize = 14f
                setPadding(0, dp(12), 0, 0)
            })
            addView(Button(this@ConfigActivity).apply {
                text = getString(R.string.allow)
                setOnClickListener {
                    ClockWidgetProvider.exactAlarmSettingsIntent(this@ConfigActivity)?.let { startActivity(it) }
                }
            })
        }
        root.addView(exactHint)

        // Place for the sun position: "Off", the user's saved places, the cities (both alphabetical in the user's
        // language), "Custom coordinates" last. A custom place with a name is kept in the list on "Done".
        root.addView(label(getString(R.string.label_city)))
        val collator = Collator.getInstance(AppLanguage.locale(this))
        val cities = Cities.all.sortedWith(compareBy(collator) { getString(it.nameRes) })
        fun sortedPlaces() = places.sortedWith(compareBy(collator) { it.label })
        var placeList = sortedPlaces()
        fun customIndex() = placeList.size + cities.size + 1
        fun placeAt(index: Int) = placeList.getOrNull(index - 1)
        val citySpinner = Spinner(this)
        fun fillCitySpinner() {
            citySpinner.adapter = spinnerAdapter(
                listOf(getString(R.string.city_off)) + placeList.map { it.label } +
                    cities.map { getString(it.nameRes) } + getString(R.string.city_custom)
            )
        }
        fillCitySpinner()
        val current = cfg.city
        citySpinner.setSelection(
            when {
                current == null -> 0
                current.key == Cities.CUSTOM_KEY -> placeList.indexOfFirst { Cities.samePlace(it, current) }
                    .let { if (it >= 0) it + 1 else customIndex() }
                else -> placeList.size + cities.indexOfFirst { it.key == current.key } + 1
            }
        )
        root.addView(citySpinner)
        val customFields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val coordEdit = EditText(this).apply {
            hint = getString(R.string.coord_hint)
            setSingleLine()
        }
        val nameEdit = EditText(this).apply {
            hint = getString(R.string.place_name_hint)
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(WidgetPrefs.MAX_PLACE_NAME))
        }
        fun fillCustom(city: City) {
            coordEdit.setText(String.format(Locale.US, "%.6f, %.6f", city.lat, city.lon))
            nameEdit.setText(city.label)
        }
        if (current != null && current.key == Cities.CUSTOM_KEY && citySpinner.selectedItemPosition == customIndex()) {
            fillCustom(current)
        }
        customFields.addView(coordEdit)
        customFields.addView(nameEdit)
        root.addView(customFields)
        val removePlace = Button(this)
        root.addView(removePlace)
        fun updateCityFields() {
            val index = citySpinner.selectedItemPosition
            customFields.visibility = if (index == customIndex()) View.VISIBLE else View.GONE
            val place = placeAt(index)
            removePlace.visibility = if (place != null) View.VISIBLE else View.GONE
            if (place != null) removePlace.text = getString(R.string.place_remove, place.label)
        }
        // Removing only takes the place off the list (saved on "Done"). This widget keeps it as custom coordinates,
        // other widgets keep their coordinates too.
        removePlace.setOnClickListener {
            val place = placeAt(citySpinner.selectedItemPosition) ?: return@setOnClickListener
            places.removeAll { Cities.samePlace(it, place) }
            placeList = sortedPlaces()
            fillCitySpinner()
            fillCustom(place.copy(label = ""))   // without the name, "Done" would put it back on the list
            citySpinner.setSelection(customIndex())
            updateCityFields()
        }
        citySpinner.onSelected { updateCityFields(); refreshPreview() }
        updateCityFields()
        coordEdit.onTextChanged { refreshPreview() }
        nameEdit.onTextChanged { refreshPreview() }

        // Text areas
        root.addView(label(getString(R.string.label_display)))
        val dodgeBox = CheckBox(this).apply {
            text = getString(R.string.dodge)
            isChecked = cfg.dodge
            buttonTintList = checkTint()
            setOnCheckedChangeListener { _, _ -> refreshPreview() }
        }
        root.addView(dodgeBox)
        val slotLabels = SlotContent.values().map { getString(it.labelRes) }
        fun slotSpinner(selected: SlotContent) = Spinner(this).apply {
            adapter = spinnerAdapter(slotLabels)
            setSelection(selected.ordinal)
        }
        root.addView(label(getString(R.string.label_top)))
        val topSpinner = slotSpinner(cfg.top)
        root.addView(topSpinner)
        root.addView(label(getString(R.string.label_bottom)))
        val bottomSpinner = slotSpinner(cfg.bottom)
        root.addView(bottomSpinner)

        // Lettering (only visible when "Lettering" is chosen for the top or bottom area)
        val textLabel = label(getString(R.string.label_text, WidgetPrefs.MAX_TEXT))
        root.addView(textLabel)
        val textEdit = EditText(this).apply {
            setText(cfg.text)
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(WidgetPrefs.MAX_TEXT))
        }
        root.addView(textEdit)
        textEdit.onTextChanged { refreshPreview() }
        fun updateTextVisibility() {
            val slots = SlotContent.values()
            val show = slots[topSpinner.selectedItemPosition] == SlotContent.TEXT ||
                slots[bottomSpinner.selectedItemPosition] == SlotContent.TEXT
            val visibility = if (show) View.VISIBLE else View.GONE
            textLabel.visibility = visibility
            textEdit.visibility = visibility
        }
        topSpinner.onSelected { updateTextVisibility(); refreshPreview() }
        bottomSpinner.onSelected { updateTextVisibility(); refreshPreview() }
        updateTextVisibility()

        // Rim marker
        root.addView(label(getString(R.string.label_marker)))
        val markerSpinner = Spinner(this).apply {
            adapter = spinnerAdapter(MarkerStyle.values().map { getString(it.labelRes) })
            setSelection(cfg.marker.ordinal)
        }
        markerSpinner.onSelected { refreshPreview() }
        root.addView(markerSpinner)
        val markerSizeLabel = label("")
        root.addView(markerSizeLabel)
        val markerBar = SeekBar(this).apply {
            max = 15
            progress = (cfg.markerSize - 5).coerceIn(0, 15)
        }
        fun updateMarkerLabel() {
            markerSizeLabel.text = getString(R.string.marker_size, decimal((markerBar.progress + 5) / 10.0))
        }
        markerBar.onProgress { updateMarkerLabel(); refreshPreview() }
        updateMarkerLabel()
        root.addView(markerBar)

        // Outline around elements in full accent color (not the hand)
        root.addView(label(getString(R.string.label_outline)))
        val outlineSpinner = Spinner(this).apply {
            adapter = spinnerAdapter(OutlineMode.values().map { getString(it.labelRes) })
            setSelection(cfg.outline.ordinal)
        }
        outlineSpinner.onSelected { refreshPreview() }
        root.addView(outlineSpinner)
        val outlineLabel = label("")
        root.addView(outlineLabel)
        val outlineBar = SeekBar(this).apply {
            max = 5
            progress = (cfg.outlineW - 1).coerceIn(0, 5)
        }
        fun updateOutlineLabel() {
            outlineLabel.text = getString(R.string.outline_width, decimal((outlineBar.progress + 1) / 10.0))
        }
        outlineBar.onProgress { updateOutlineLabel(); refreshPreview() }
        updateOutlineLabel()
        root.addView(outlineBar)

        // Accent color: palette and hex code
        root.addView(label(getString(R.string.label_accent)))
        customCount = savedInstanceState?.getInt(STATE_CUSTOM_COUNT, 0)?.takeIf { it > 0 } ?: WidgetPrefs.customCount(this)
        customColors = (savedInstanceState?.getIntArray(STATE_CUSTOM_COLORS)?.toList() ?: WidgetPrefs.customColors(this))
            .toMutableList()
        grid = GridLayout(this).apply { columnCount = 6 }
        rebuildSwatches()
        root.addView(grid)
        root.addView(TextView(this).apply {
            text = getString(R.string.accent_help)
            textSize = 12f
        })
        root.addView(label(getString(R.string.label_custom_count)))
        val customSpinner = Spinner(this).apply {
            adapter = spinnerAdapter((1..WidgetPrefs.MAX_CUSTOM).map { it.toString() })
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
        hexEdit = EditText(this).apply {
            hint = "#2EC46B"
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_DONE
            setText(ClockMath.hexString(accent))
        }
        root.addView(hexEdit)
        hexEdit.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) commitHex() }
        hexEdit.setOnEditorActionListener { _, _, _ -> commitHex(); false }
        warn = TextView(this).apply {
            setTextColor(if (night) Color.rgb(0xFF, 0x8A, 0x80) else Color.rgb(0xB3, 0x26, 0x1E))
        }
        root.addView(warn)
        hexEdit.onTextChanged { s ->
            ClockMath.parseHexColor(s, allowShort = false)?.let { setAccent(it, false) }
        }

        // Hand color: share of the accent color in the hand
        val handLabel = label("")
        root.addView(handLabel)
        val handBar = SeekBar(this).apply {
            max = 20
            progress = (cfg.handMix / 5).coerceIn(0, 20)
        }
        fun updateHandLabel() {
            handLabel.text = getString(R.string.hand_color, handBar.progress * 5)
        }
        handBar.onProgress { updateHandLabel(); refreshPreview() }
        updateHandLabel()
        root.addView(handBar)

        // Tap zones: upper and lower half of the widget
        val apps = loadApps()
        val topTap = addTapSection(root, label(getString(R.string.tap_top)), cfg.tapTop, apps)
        val bottomTap = addTapSection(root, label(getString(R.string.tap_bottom)), cfg.tapBottom, apps)
        fun tapOf(ui: TapUi): TapTarget {
            val action = TapAction.values()[ui.action.selectedItemPosition]
            val pkg = if (action == TapAction.APP) apps.getOrNull(ui.app.selectedItemPosition)?.pkg ?: "" else ""
            return TapTarget(action, pkg)
        }

        // App language (applies to the whole app; the page is rebuilt and keeps its unsaved state)
        root.addView(label(getString(R.string.language)))
        val languageSpinner = Spinner(this).apply {
            adapter = spinnerAdapter(AppLanguage.TAGS.map { AppLanguage.label(this@ConfigActivity, it) })
            setSelection(AppLanguage.TAGS.indexOf(AppLanguage.current(this@ConfigActivity)).coerceAtLeast(0))
        }
        languageSpinner.onSelected {
            val tag = AppLanguage.TAGS[languageSpinner.selectedItemPosition]
            if (tag != AppLanguage.current(this)) {
                AppLanguage.set(this, tag)
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) recreate()
            }
        }
        root.addView(languageSpinner)

        root.addView(Button(this).apply {
            text = getString(R.string.about)
            setOnClickListener {
                AlertDialog.Builder(this@ConfigActivity)
                    .setTitle(AppInfo.NAME + " · " + AppInfo.VERSION)
                    .setMessage(getString(R.string.about_text) + "\n\n" +
                        getString(R.string.last_update, WidgetPrefs.lastTickText(this@ConfigActivity)))
                    .setPositiveButton(R.string.close, null)
                    .show()
            }
        })

        /** Place from the selection; failure for custom coordinates that cannot be parsed. */
        fun selectedCity(): Result<City?> {
            val index = citySpinner.selectedItemPosition
            return when {
                index == 0 -> Result.success(null)
                index == customIndex() -> ClockMath.parseCoordinates(coordEdit.text.toString())
                    ?.let { Result.success(Cities.custom(it.first, it.second, nameEdit.text.toString())) }
                    ?: Result.failure(IllegalArgumentException())
                placeAt(index) != null -> Result.success(placeAt(index))
                else -> Result.success(cities[index - 1 - placeList.size])
            }
        }

        fun configWith(city: City?, color: Int) = WidgetConfig(
            city, textEdit.text.toString().trim(), color,
            MarkerStyle.values()[markerSpinner.selectedItemPosition],
            SlotContent.values()[topSpinner.selectedItemPosition],
            SlotContent.values()[bottomSpinner.selectedItemPosition],
            dodgeBox.isChecked, handBar.progress * 5, tapOf(topTap), tapOf(bottomTap),
            OutlineMode.values()[outlineSpinner.selectedItemPosition],
            outlineBar.progress + 1,
            markerBar.progress + 5
        )
        // Preview: invalid coordinates are shown as "Off (classic)"
        currentConfig = { configWith(selectedCity().getOrNull(), accent) }

        // Fixed buttons at the bottom: Cancel and Done
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(4), dp(16), dp(8))
        }
        buttons.addView(Button(this).apply {
            text = getString(R.string.cancel)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) })
        buttons.addView(Button(this).apply {
            text = getString(R.string.done)
            setOnClickListener {
                val city = selectedCity().getOrElse {
                    coordEdit.error = getString(R.string.coord_error)
                    coordEdit.requestFocus()
                    return@setOnClickListener
                }
                val color = ClockMath.parseHexColor(hexEdit.text.toString(), allowShort = true)
                if (color == null) {
                    hexEdit.error = getString(R.string.hex_error)
                    hexEdit.requestFocus()
                    return@setOnClickListener
                }
                rememberCustom(color)
                WidgetPrefs.saveCustom(this@ConfigActivity, customColors, customCount)
                // A named custom place joins the list (replacing one with the same name)
                if (city != null && city.label.isNotEmpty() && city.key == Cities.CUSTOM_KEY) {
                    places.removeAll { it.label == city.label }
                    places.add(city)
                }
                WidgetPrefs.savePlaces(this@ConfigActivity, places)
                WidgetPrefs.save(this@ConfigActivity, widgetId, configWith(city, color))
                ClockWidgetProvider.scheduleNext(this@ConfigActivity)
                ClockWidgetProvider.safeUpdate(this@ConfigActivity, mgr, widgetId)
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                finish()
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // Layout: preview (fixed) · settings (scrollable) · buttons (fixed)
        // Preview: the whole dial on the left, the magnifier on the right (area around 12, about 4×: accent, outline, marker)
        val previewView = ImageView(this).apply {
            contentDescription = getString(R.string.preview_desc)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val lupeView = ImageView(this).apply {
            contentDescription = getString(R.string.lupe_desc)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        preview = previewView
        lupe = lupeView
        val previewRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
            addView(previewView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            addView(lupeView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                leftMargin = dp(12)
            })
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(previewRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(PREVIEW_DP + 20)))
            addView(ScrollView(this@ConfigActivity).apply { addView(root) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(buttons)
        }
        setContentView(page)
        // Full-height dialog window, so the preview and the buttons have room
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setAccent(accent, false)
        refreshPreview()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val cfg = currentConfig() ?: return
        WidgetPrefs.saveDraft(this, cfg)
        outState.putBoolean(STATE_DRAFT, true)
        outState.putIntArray(STATE_CUSTOM_COLORS, customColors.toIntArray())
        outState.putInt(STATE_CUSTOM_COUNT, customCount)
        outState.putString(STATE_PLACES, WidgetPrefs.encodePlaces(places))
    }

    override fun onResume() {
        super.onResume()
        if (::exactHint.isInitialized) {
            exactHint.visibility = if (ClockWidgetProvider.canExact(this)) View.GONE else View.VISIBLE
        }
        refreshPreview()   // keep the preview's time current
    }

    /** Redraws preview and magnifier (at the widget's size, so numerals and texts appear as in the widget). */
    private fun refreshPreview() {
        val view = preview ?: return
        val cfg = currentConfig() ?: return
        val px = (PREVIEW_DP * resources.displayMetrics.density).toInt()
        try {
            view.setImageBitmap(ClockWidgetProvider.renderNow(this, px, previewSizeDp, cfg))
            lupe?.setImageBitmap(roundLupe(ClockWidgetProvider.renderNow(this, px, previewSizeDp, cfg, lupe = true)))
        } catch (e: Exception) {
            // the preview is only an aid; errors here must not disturb the page
        }
    }

    /** Cuts the magnifier image into a circle: dark background (in case it is outside the dial) and a thin ring. */
    private fun roundLupe(src: Bitmap): Bitmap {
        val size = src.width.toFloat()
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        p.color = Color.rgb(0x2A, 0x2C, 0x30)
        c.drawCircle(r, r, r - 2f, p)
        p.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        c.drawCircle(r, r, r - 2f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = if (night) Color.rgb(0x90, 0x90, 0x90) else Color.rgb(0x70, 0x70, 0x70)
        c.drawCircle(r, r, r - 2f, p)
        return out
    }

    /** Apps with a launcher icon, alphabetical; this app itself is left out. */
    @Suppress("DEPRECATION")
    private fun loadApps(): List<LauncherApp> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val collator = Collator.getInstance(AppLanguage.locale(this))
        return pm.queryIntentActivities(intent, 0)
            .map { LauncherApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != packageName }
            .distinctBy { it.pkg }
            .sortedWith(compareBy(collator) { it.label })
    }

    /** Selection for one tap zone: the action and, for "App from list", the app. */
    private fun addTapSection(root: LinearLayout, title: TextView, current: TapTarget, apps: List<LauncherApp>): TapUi {
        root.addView(title)
        val actionSpinner = Spinner(this).apply {
            adapter = spinnerAdapter(TapAction.values().map { getString(it.labelRes) })
            setSelection(current.action.ordinal)
        }
        val appSpinner = Spinner(this).apply {
            adapter = spinnerAdapter(apps.map { it.label })
            val index = apps.indexOfFirst { it.pkg == current.pkg }
            if (index >= 0) setSelection(index)
        }
        root.addView(actionSpinner)
        root.addView(appSpinner)
        fun updateAppVisibility() {
            val isApp = TapAction.values()[actionSpinner.selectedItemPosition] == TapAction.APP
            appSpinner.visibility = if (isApp) View.VISIBLE else View.GONE
        }
        actionSpinner.onSelected { updateAppVisibility() }
        updateAppVisibility()
        return TapUi(actionSpinner, appSpinner)
    }

    /** Calls block when an entry is selected. */
    private fun Spinner.onSelected(block: () -> Unit) {
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = block()
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    /** Calls block when the slider moves. */
    private fun SeekBar.onProgress(block: () -> Unit) {
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = block()
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    /** Calls block with the new text when the field's content changes. */
    private fun EditText.onTextChanged(block: (String) -> Unit) {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = block(s?.toString() ?: "")
        })
    }

    /**
     * Adapter for all dropdowns: the closed row gets a fixed text color (in the dialog theme it was
     * invisible otherwise, only the arrow remained); the open list stays as it is.
     */
    private fun spinnerAdapter(items: List<String>): ArrayAdapter<String> {
        val textColor = if (night) Color.WHITE else Color.rgb(0x20, 0x20, 0x20)
        val adapter = object : ArrayAdapter<String>(this@ConfigActivity, android.R.layout.simple_spinner_item, items) {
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

    /** Rebuilds the color grid: fixed palette, custom colors (long press = edit), and the "+" tile at the end. */
    private fun rebuildSwatches() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun params() = GridLayout.LayoutParams().apply {
            width = dp(40)
            height = dp(40)
            setMargins(dp(4), dp(4), dp(4), dp(4))
        }
        grid.removeAllViews()
        swatches.clear()
        DialColors.PALETTE.forEach { color ->
            val swatch = View(this)
            swatch.layoutParams = params()
            swatch.contentDescription = ClockMath.hexString(color)
            swatch.setOnClickListener { setAccent(color, true) }
            swatches.add(Pair(swatch, color))
            grid.addView(swatch)
        }
        customColors.forEachIndexed { index, color ->
            val swatch = View(this)
            swatch.layoutParams = params()
            swatch.contentDescription = getString(R.string.custom_color_desc, ClockMath.hexString(color))
            swatch.setOnClickListener { setAccent(color, true) }
            swatch.setOnLongClickListener { openPicker(index); true }
            swatches.add(Pair(swatch, color))
            grid.addView(swatch)
        }
        val plus = TextView(this).apply {
            layoutParams = params()
            contentDescription = getString(R.string.pick_color_desc)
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
        val density = resources.displayMetrics.density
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
            this, start, index >= 0,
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
    private fun setAccent(color: Int, updateField: Boolean) {
        accent = color
        if (updateField) hexEdit.setText(ClockMath.hexString(color))
        restyleSwatches()
        warn.text = if (ClockMath.isLowContrast(color, DialColors.GRAY, DialColors.BLACK))
            getString(R.string.low_contrast) else ""
        refreshPreview()
    }

    companion object {
        /** Height of the preview in dp. */
        private const val PREVIEW_DP = 150
        private const val STATE_DRAFT = "draft"
        private const val STATE_CUSTOM_COLORS = "custom_colors"
        private const val STATE_CUSTOM_COUNT = "custom_count"
        private const val STATE_PLACES = "places"
    }
}
