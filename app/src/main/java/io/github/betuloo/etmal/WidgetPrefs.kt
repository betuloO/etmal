// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.content.SharedPreferences
import java.text.DateFormat
import java.time.ZoneId
import java.util.Date

/** Shape of the rim marker that shows the exact hand position at the tick ring. */
enum class MarkerStyle(val labelRes: Int) {
    LINE(R.string.marker_line), DOT(R.string.marker_dot), TRIANGLE(R.string.marker_triangle), OFF(R.string.off)
}

/** Light outline around elements in full accent color. AUTO = only when the contrast is weak. */
enum class OutlineMode(val labelRes: Int) { AUTO(R.string.outline_auto), ON(R.string.on), OFF(R.string.off) }

/** Content of one text area on the dial (upper or lower). */
enum class SlotContent(val labelRes: Int) {
    OFF(R.string.off),
    TEXT(R.string.slot_text),
    TIME(R.string.slot_time),
    DATE(R.string.slot_date),
    DATE_YEAR(R.string.slot_date_year)
}

/** What happens when one half of the widget is tapped. */
enum class TapAction(val labelRes: Int) {
    NOTHING(R.string.tap_nothing),
    CLOCK(R.string.tap_clock),
    CALENDAR(R.string.tap_calendar),
    APP(R.string.tap_app)
}

/** Target of a tap zone; pkg is only set for TapAction.APP (package name of the chosen app). */
data class TapTarget(val action: TapAction, val pkg: String = "")

/**
 * Settings of one widget.
 * city = null: sun position off (classic dial). accent: accent color as ARGB.
 * top/bottom: content of the two text areas. dodge: the text moves out of the hand's way (block in the free half).
 * handMix: share of the accent color in the hand, in percent (0 = white). tapTop/tapBottom: tap zone targets.
 * outline: outline around accent elements (not the hand); outlineW: outline width per side in tenths (1 to 6).
 * markerSize: rim marker size in tenths (5 to 20, 10 = default).
 * placeTime: hand, time and date follow the time zone of the place instead of the phone (only with a place).
 */
data class WidgetConfig(
    val city: City?,
    val text: String,
    val accent: Int,
    val marker: MarkerStyle,
    val top: SlotContent,
    val bottom: SlotContent,
    val dodge: Boolean,
    val handMix: Int,
    val tapTop: TapTarget,
    val tapBottom: TapTarget,
    val outline: OutlineMode = OutlineMode.AUTO,
    val outlineW: Int = 3,
    val markerSize: Int = 10,
    val placeTime: Boolean = false
)

/** Stores the settings per widget, only locally on the device. */
object WidgetPrefs {
    const val MAX_TEXT = 8
    const val DEFAULT_TEXT = "Etmal"
    private const val FILE = "widget_prefs"

    /** Unsaved state of the settings page while Android rebuilds it (language change, process restart). */
    private const val DRAFT_FILE = "widget_draft"

    private fun prefs(context: Context, file: String = FILE): SharedPreferences =
        context.getSharedPreferences(file, Context.MODE_PRIVATE)

    fun saveDraft(context: Context, cfg: WidgetConfig) = save(context, 0, cfg, DRAFT_FILE)
    fun loadDraft(context: Context): WidgetConfig = load(context, 0, DRAFT_FILE)

    /** City for new widgets: the main city of the device's time zone, or none (classic dial). */
    fun defaultCity(): City? = Cities.forZone(ZoneId.systemDefault().id)

    /** Remembers when a widget was last drawn (for diagnosis in the About dialog). */
    fun markTick(context: Context) {
        prefs(context).edit().putLong("last_tick", System.currentTimeMillis()).apply()
    }

    fun lastTickText(context: Context): String {
        val t = prefs(context).getLong("last_tick", 0L)
        return if (t == 0L) context.getString(R.string.never)
        else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM, AppLanguage.dateLocale(context)).format(Date(t))
    }

    const val MAX_CUSTOM = 4
    const val DEFAULT_CUSTOM = 3

    /** Number of custom color tiles (shared by all widgets), 1 to MAX_CUSTOM. */
    fun customCount(context: Context): Int =
        prefs(context).getInt("custom_n", DEFAULT_CUSTOM).coerceIn(1, MAX_CUSTOM)

    /** Most recently chosen custom colors, oldest first. */
    fun customColors(context: Context): List<Int> =
        ClockMath.decodeColors(prefs(context).getString("custom_colors", "") ?: "").takeLast(customCount(context))

    fun saveCustom(context: Context, colors: List<Int>, count: Int) {
        val n = count.coerceIn(1, MAX_CUSTOM)
        prefs(context).edit()
            .putInt("custom_n", n)
            .putString("custom_colors", ClockMath.encodeColors(colors.takeLast(n)))
            .apply()
    }

    const val MAX_PLACE_NAME = 30

    /** Places saved by the user (name + coordinates), shared by all widgets. */
    fun places(context: Context): List<City> = decodePlaces(prefs(context).getString("places", "") ?: "")

    fun savePlaces(context: Context, places: List<City>) {
        prefs(context).edit().putString("places", encodePlaces(places)).apply()
    }

    /**
     * One place per line: "lat,lon,name", followed by a tab and the time zone if the place has one (since 1.1.0).
     * The name comes after the coordinates, so it may contain commas.
     */
    fun encodePlaces(places: List<City>): String = places.joinToString("\n") {
        "${it.lat},${it.lon},${it.label.replace('\n', ' ').replace('\t', ' ')}" + if (it.tz.isEmpty()) "" else "\t${it.tz}"
    }

    fun decodePlaces(text: String): List<City> = text.lines().mapNotNull { line ->
        val parts = line.split(",", limit = 3)
        val lat = parts.getOrNull(0)?.toDoubleOrNull()
        val lon = parts.getOrNull(1)?.toDoubleOrNull()
        val rest = parts.getOrNull(2).orEmpty().split("\t", limit = 2)
        val name = rest[0].trim()
        val tz = rest.getOrNull(1)?.trim().orEmpty()
        if (lat == null || lon == null || name.isEmpty()) null else Cities.custom(lat, lon, name, tz)
    }

    private inline fun <reified T : Enum<T>> enumPref(p: SharedPreferences, key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == p.getString(key, null) } ?: default

    private fun tap(p: SharedPreferences, key: String, id: Int): TapTarget {
        val action = when (p.getString("${key}_a_$id", null)) {
            "ALARMS", "TIMER" -> TapAction.CLOCK   // earlier test builds had separate alarm and timer targets
            else -> enumPref(p, "${key}_a_$id", TapAction.NOTHING)
        }
        return TapTarget(action, p.getString("${key}_p_$id", "") ?: "")
    }

    private fun loadCity(p: SharedPreferences, id: Int): City? {
        if (!p.contains("city_$id")) return defaultCity()
        val key = p.getString("city_$id", "") ?: ""
        if (key == Cities.CUSTOM_KEY) {
            val lat = p.getString("lat_$id", null)?.toDoubleOrNull()
            val lon = p.getString("lon_$id", null)?.toDoubleOrNull()
            return if (lat != null && lon != null) {
                Cities.custom(lat, lon, p.getString("cityname_$id", "") ?: "", p.getString("tz_$id", "") ?: "")
            } else null
        }
        return Cities.byKey(key)
    }

    fun load(context: Context, id: Int, file: String = FILE): WidgetConfig {
        val p = prefs(context, file)
        return WidgetConfig(
            city = loadCity(p, id),
            text = (p.getString("text_$id", DEFAULT_TEXT) ?: "").take(MAX_TEXT),
            accent = p.getInt("accent_$id", DialColors.DEFAULT_ACCENT),
            marker = enumPref(p, "marker_$id", MarkerStyle.LINE),
            top = enumPref(p, "top_$id", SlotContent.OFF),
            bottom = enumPref(p, "bottom_$id", SlotContent.TEXT),
            dodge = p.getBoolean("dodge_$id", true),
            handMix = p.getInt("hand_$id", 0).coerceIn(0, 100),
            tapTop = tap(p, "tapt", id),
            tapBottom = tap(p, "tapb", id),
            outline = enumPref(p, "outline_$id", OutlineMode.AUTO),
            outlineW = p.getInt("outlinew_$id", 3).coerceIn(1, 6),
            markerSize = p.getInt("msize_$id", 10).coerceIn(5, 20),
            placeTime = p.getBoolean("ptime_$id", false)   // missing before 1.1.0: the phone's time
        )
    }

    fun save(context: Context, id: Int, cfg: WidgetConfig, file: String = FILE) {
        val e = prefs(context, file).edit()
        val city = cfg.city
        e.putString("city_$id", city?.key ?: "")
        if (city != null && city.key == Cities.CUSTOM_KEY) {
            e.putString("lat_$id", city.lat.toString())
            e.putString("lon_$id", city.lon.toString())
            e.putString("cityname_$id", city.label)
            e.putString("tz_$id", city.tz)
        }
        e.putString("text_$id", cfg.text.take(MAX_TEXT))
        e.putInt("accent_$id", cfg.accent)
        e.putString("marker_$id", cfg.marker.name)
        e.putString("top_$id", cfg.top.name)
        e.putString("bottom_$id", cfg.bottom.name)
        e.putBoolean("dodge_$id", cfg.dodge)
        e.putInt("hand_$id", cfg.handMix)
        e.putString("outline_$id", cfg.outline.name)
        e.putInt("outlinew_$id", cfg.outlineW)
        e.putInt("msize_$id", cfg.markerSize)
        e.putBoolean("ptime_$id", cfg.placeTime && city != null)
        e.putString("tapt_a_$id", cfg.tapTop.action.name)
        e.putString("tapt_p_$id", cfg.tapTop.pkg)
        e.putString("tapb_a_$id", cfg.tapBottom.action.name)
        e.putString("tapb_p_$id", cfg.tapBottom.pkg)
        e.apply()
    }

    fun delete(context: Context, id: Int) {
        val e = prefs(context).edit()
        listOf("city", "lat", "lon", "cityname", "tz", "text", "accent", "marker", "top", "bottom", "dodge", "hand", "outline",
            "outlinew", "msize", "ptime", "tapt_a", "tapt_p", "tapb_a", "tapb_p").forEach { e.remove("${it}_$id") }
        e.apply()
    }
}
