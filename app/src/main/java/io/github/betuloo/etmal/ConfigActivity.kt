// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.text.InputFilter
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import java.text.Collator
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * Settings page shown when the widget is placed. The design follows the system (light/dark).
 * A live preview at the top, fixed "Cancel" and "Done" buttons at the bottom, the settings in between (scrollable).
 * Nothing is saved before "Done", custom colors included; "Cancel" discards everything.
 * Larger parts of the page live in their own classes: [PreviewPanel], [AccentSection] and [TapZoneSection].
 */
class ConfigActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var night = false
    /** Saved places (name + coordinates); changes are saved on "Done" like the custom colors. */
    private var places: MutableList<City> = mutableListOf()
    private lateinit var accentSection: AccentSection
    private lateinit var exactHint: LinearLayout

    /** Returns the settings as they currently stand on the page (set in onCreate). */
    private var currentConfig: () -> WidgetConfig? = { null }
    private var previewPanel: PreviewPanel? = null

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
        val mgr = AppWidgetManager.getInstance(this)
        val previewSizeDp = ClockWidgetProvider.dialSizeDp(mgr, widgetId)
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
        fun spinnerAdapter(items: List<String>) = this@ConfigActivity.spinnerAdapter(items, night)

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

        // Time of the place (world clock): hand, time and date follow the place's time zone instead of the phone's.
        // Saved places and custom coordinates have a chosen zone; the suggestion is the zone of the nearest city.
        val placeTimeBox = CheckBox(this).apply {
            text = getString(R.string.place_time)
            isChecked = cfg.placeTime
            buttonTintList = checkTint()
        }
        root.addView(placeTimeBox)
        val zoneLabel = label(getString(R.string.label_zone))
        root.addView(zoneLabel)
        val now = Instant.now()
        val zoneIds = WorldTime.choosableZones(
            ZoneId.getAvailableZoneIds() + Cities.all.map { it.tz } + listOfNotNull(current?.tz), now
        )
        val zoneSpinner = Spinner(this).apply { adapter = spinnerAdapter(zoneIds.map { WorldTime.zoneLabel(it, now) }) }
        root.addView(zoneSpinner)
        fun selectedZone() = zoneIds.getOrNull(zoneSpinner.selectedItemPosition).orEmpty()
        fun selectZone(id: String) = zoneIds.indexOf(id).let { if (it >= 0) zoneSpinner.setSelection(it) }
        fun zoneOfPlace(place: City) = place.tz.takeIf { it in zoneIds } ?: Cities.nearest(place.lat, place.lon).tz
        // A new suggestion replaces the zone only while the user has not picked another one
        var suggestedZone = when {
            current?.key == Cities.CUSTOM_KEY -> zoneOfPlace(current)
            else -> ZoneId.systemDefault().id.takeIf { it in zoneIds } ?: Cities.all.first().tz
        }
        selectZone(suggestedZone)
        fun suggestZone(zone: String) {
            if (selectedZone() == suggestedZone) selectZone(zone)
            suggestedZone = zone
        }

        fun updatePlaceTimeFields() {
            val index = citySpinner.selectedItemPosition
            placeTimeBox.visibility = if (index == 0) View.GONE else View.VISIBLE
            val ownZone = index == customIndex() || placeAt(index) != null
            val zoneVisibility = if (ownZone && placeTimeBox.isChecked) View.VISIBLE else View.GONE
            zoneLabel.visibility = zoneVisibility
            zoneSpinner.visibility = zoneVisibility
        }
        fun updateCityFields() {
            val index = citySpinner.selectedItemPosition
            customFields.visibility = if (index == customIndex()) View.VISIBLE else View.GONE
            val place = placeAt(index)
            removePlace.visibility = if (place != null) View.VISIBLE else View.GONE
            if (place != null) {
                removePlace.text = getString(R.string.place_remove, place.label)
                zoneOfPlace(place).let { selectZone(it); suggestedZone = it }
            }
            updatePlaceTimeFields()
        }
        // Removing only takes the place off the list (saved on "Done"). This widget keeps it as custom coordinates,
        // other widgets keep their coordinates too.
        removePlace.setOnClickListener {
            val place = placeAt(citySpinner.selectedItemPosition) ?: return@setOnClickListener
            places.removeAll { Cities.samePlace(it, place) }
            placeList = sortedPlaces()
            fillCitySpinner()
            val zone = selectedZone()
            fillCustom(place.copy(label = ""))   // without the name, "Done" would put it back on the list
            selectZone(zone)                     // the coordinates stay, and so does their zone
            suggestedZone = Cities.nearest(place.lat, place.lon).tz
            citySpinner.setSelection(customIndex())
            updateCityFields()
        }
        citySpinner.onSelected { updateCityFields(); refreshPreview() }
        updateCityFields()
        coordEdit.onTextChanged {
            ClockMath.parseCoordinates(coordEdit.text.toString())?.let { suggestZone(Cities.nearest(it.first, it.second).tz) }
            refreshPreview()
        }
        nameEdit.onTextChanged { refreshPreview() }
        placeTimeBox.setOnCheckedChangeListener { _, _ -> updatePlaceTimeFields(); refreshPreview() }
        zoneSpinner.onSelected { refreshPreview() }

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

        // Accent color: palette, custom colors and hex code
        accentSection = AccentSection(this, night, cfg.accent, savedInstanceState) { refreshPreview() }
        accentSection.addTo(root, ::label)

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
        val apps = TapZoneSection.loadApps(this)
        val topTap = TapZoneSection(this, root, label(getString(R.string.tap_top)), cfg.tapTop, apps, night)
        val bottomTap = TapZoneSection(this, root, label(getString(R.string.tap_bottom)), cfg.tapBottom, apps, night)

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
                    ?.let { Result.success(Cities.custom(it.first, it.second, nameEdit.text.toString(), selectedZone())) }
                    ?: Result.failure(IllegalArgumentException())
                placeAt(index) != null -> Result.success(placeAt(index)!!.copy(tz = selectedZone()))
                else -> Result.success(cities[index - 1 - placeList.size])
            }
        }

        fun configWith(city: City?, color: Int) = WidgetConfig(
            city, textEdit.text.toString().trim(), color,
            MarkerStyle.values()[markerSpinner.selectedItemPosition],
            SlotContent.values()[topSpinner.selectedItemPosition],
            SlotContent.values()[bottomSpinner.selectedItemPosition],
            dodgeBox.isChecked, handBar.progress * 5, topTap.target(), bottomTap.target(),
            OutlineMode.values()[outlineSpinner.selectedItemPosition],
            outlineBar.progress + 1,
            markerBar.progress + 5,
            placeTimeBox.isChecked && city != null
        )
        // Preview: invalid coordinates are shown as "Off (classic)"
        currentConfig = { configWith(selectedCity().getOrNull(), accentSection.accent) }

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
                val color = accentSection.enteredColorOrShowError() ?: return@setOnClickListener
                accentSection.saveCustom(color)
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
        val panel = PreviewPanel(this, night, previewSizeDp)
        previewPanel = panel
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(panel.view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(PreviewPanel.HEIGHT_DP + 20)))
            addView(ScrollView(this@ConfigActivity).apply { addView(root) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(buttons)
        }
        setContentView(page)
        // Full-height dialog window, so the preview and the buttons have room
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        accentSection.setAccent(accentSection.accent, false)
        refreshPreview()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val cfg = currentConfig() ?: return
        WidgetPrefs.saveDraft(this, cfg)
        outState.putBoolean(STATE_DRAFT, true)
        accentSection.saveState(outState)
        outState.putString(STATE_PLACES, WidgetPrefs.encodePlaces(places))
    }

    override fun onResume() {
        super.onResume()
        if (::exactHint.isInitialized) {
            exactHint.visibility = if (ClockWidgetProvider.canExact(this)) View.GONE else View.VISIBLE
        }
        refreshPreview()   // keep the preview's time current
    }

    /** Redraws preview and magnifier with the settings as they stand on the page. */
    private fun refreshPreview() {
        val panel = previewPanel ?: return
        val cfg = currentConfig() ?: return
        panel.refresh(cfg)
    }

    private companion object {
        const val STATE_DRAFT = "draft"
        const val STATE_PLACES = "places"
    }
}
