// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

/**
 * A place for the sun position: key (stored in the settings), display name (string resource),
 * latitude/longitude in degrees (east positive) and IANA time zone (for custom places the zone chosen by the user,
 * or empty). primary: the city chosen by default when the device is in this time zone.
 */
data class City(
    val key: String,
    val nameRes: Int,
    val lat: Double,
    val lon: Double,
    val tz: String,
    val primary: Boolean = true,
    /** Name of a place entered by the user (custom coordinates); empty for built-in cities. */
    val label: String = ""
)

/** Built-in places. The list is shown alphabetically in the user's language. */
object Cities {
    /** Key under which freely entered coordinates are stored. */
    const val CUSTOM_KEY = "custom"

    val all = listOf(
        City("berlin", R.string.city_berlin, 52.52, 13.405, "Europe/Berlin"),
        City("bremen", R.string.city_bremen, 53.079, 8.802, "Europe/Berlin", primary = false),
        City("cologne", R.string.city_cologne, 50.938, 6.96, "Europe/Berlin", primary = false),
        City("dresden", R.string.city_dresden, 51.05, 13.738, "Europe/Berlin", primary = false),
        City("duesseldorf", R.string.city_duesseldorf, 51.228, 6.774, "Europe/Berlin", primary = false),
        City("frankfurt", R.string.city_frankfurt, 50.11, 8.682, "Europe/Berlin", primary = false),
        City("freiburg", R.string.city_freiburg, 47.999, 7.842, "Europe/Berlin", primary = false),
        City("hamburg", R.string.city_hamburg, 53.551, 9.994, "Europe/Berlin", primary = false),
        City("hanover", R.string.city_hanover, 52.375, 9.732, "Europe/Berlin", primary = false),
        City("karlsruhe", R.string.city_karlsruhe, 49.007, 8.404, "Europe/Berlin", primary = false),
        City("leipzig", R.string.city_leipzig, 51.34, 12.375, "Europe/Berlin", primary = false),
        City("munich", R.string.city_munich, 48.137, 11.575, "Europe/Berlin", primary = false),
        City("nuremberg", R.string.city_nuremberg, 49.452, 11.077, "Europe/Berlin", primary = false),
        City("stuttgart", R.string.city_stuttgart, 48.776, 9.183, "Europe/Berlin", primary = false),
        City("amsterdam", R.string.city_amsterdam, 52.37, 4.895, "Europe/Amsterdam"),
        City("athens", R.string.city_athens, 37.984, 23.728, "Europe/Athens"),
        City("brussels", R.string.city_brussels, 50.847, 4.357, "Europe/Brussels"),
        City("copenhagen", R.string.city_copenhagen, 55.676, 12.568, "Europe/Copenhagen"),
        City("dublin", R.string.city_dublin, 53.35, -6.26, "Europe/Dublin"),
        City("helsinki", R.string.city_helsinki, 60.17, 24.938, "Europe/Helsinki"),
        City("istanbul", R.string.city_istanbul, 41.008, 28.978, "Europe/Istanbul"),
        City("lisbon", R.string.city_lisbon, 38.722, -9.139, "Europe/Lisbon"),
        City("london", R.string.city_london, 51.507, -0.128, "Europe/London"),
        City("madrid", R.string.city_madrid, 40.417, -3.704, "Europe/Madrid"),
        City("moscow", R.string.city_moscow, 55.756, 37.617, "Europe/Moscow"),
        City("oslo", R.string.city_oslo, 59.914, 10.752, "Europe/Oslo"),
        City("paris", R.string.city_paris, 48.857, 2.352, "Europe/Paris"),
        City("prague", R.string.city_prague, 50.076, 14.438, "Europe/Prague"),
        City("reykjavik", R.string.city_reykjavik, 64.147, -21.942, "Atlantic/Reykjavik"),
        City("rome", R.string.city_rome, 41.903, 12.496, "Europe/Rome"),
        City("stockholm", R.string.city_stockholm, 59.329, 18.069, "Europe/Stockholm"),
        City("vienna", R.string.city_vienna, 48.208, 16.373, "Europe/Vienna"),
        City("warsaw", R.string.city_warsaw, 52.23, 21.012, "Europe/Warsaw"),
        City("zurich", R.string.city_zurich, 47.377, 8.541, "Europe/Zurich"),
        City("anchorage", R.string.city_anchorage, 61.218, -149.9, "America/Anchorage"),
        City("buenos_aires", R.string.city_buenos_aires, -34.604, -58.382, "America/Argentina/Buenos_Aires"),
        City("chicago", R.string.city_chicago, 41.878, -87.63, "America/Chicago"),
        City("denver", R.string.city_denver, 39.739, -104.99, "America/Denver"),
        City("honolulu", R.string.city_honolulu, 21.307, -157.858, "Pacific/Honolulu"),
        City("los_angeles", R.string.city_los_angeles, 34.052, -118.244, "America/Los_Angeles"),
        City("mexico_city", R.string.city_mexico_city, 19.433, -99.133, "America/Mexico_City"),
        City("new_york", R.string.city_new_york, 40.713, -74.006, "America/New_York"),
        City("sao_paulo", R.string.city_sao_paulo, -23.551, -46.633, "America/Sao_Paulo"),
        City("toronto", R.string.city_toronto, 43.653, -79.383, "America/Toronto"),
        City("vancouver", R.string.city_vancouver, 49.283, -123.121, "America/Vancouver"),
        City("auckland", R.string.city_auckland, -36.848, 174.763, "Pacific/Auckland"),
        City("bangkok", R.string.city_bangkok, 13.756, 100.502, "Asia/Bangkok"),
        City("beijing", R.string.city_beijing, 39.904, 116.407, "Asia/Shanghai"),
        City("cairo", R.string.city_cairo, 30.044, 31.236, "Africa/Cairo"),
        City("cape_town", R.string.city_cape_town, -33.925, 18.424, "Africa/Johannesburg"),
        City("dubai", R.string.city_dubai, 25.205, 55.271, "Asia/Dubai"),
        City("hong_kong", R.string.city_hong_kong, 22.32, 114.169, "Asia/Hong_Kong"),
        City("jakarta", R.string.city_jakarta, -6.208, 106.846, "Asia/Jakarta"),
        City("lagos", R.string.city_lagos, 6.524, 3.379, "Africa/Lagos"),
        City("melbourne", R.string.city_melbourne, -37.814, 144.963, "Australia/Melbourne"),
        City("mumbai", R.string.city_mumbai, 19.076, 72.878, "Asia/Kolkata"),
        City("nairobi", R.string.city_nairobi, -1.292, 36.822, "Africa/Nairobi"),
        City("perth", R.string.city_perth, -31.951, 115.861, "Australia/Perth"),
        City("seoul", R.string.city_seoul, 37.567, 126.978, "Asia/Seoul"),
        City("singapore", R.string.city_singapore, 1.352, 103.82, "Asia/Singapore"),
        City("sydney", R.string.city_sydney, -33.869, 151.209, "Australia/Sydney"),
        City("tokyo", R.string.city_tokyo, 35.676, 139.65, "Asia/Tokyo")
    )

    fun byKey(key: String): City? = all.firstOrNull { it.key == key }

    /** Default for new widgets: the main city of the device's time zone, or null (classic dial) if none matches. */
    fun forZone(zoneId: String): City? = all.firstOrNull { it.tz == zoneId && it.primary }

    fun custom(lat: Double, lon: Double, label: String = "", tz: String = "") =
        City(CUSTOM_KEY, 0, lat, lon, tz, primary = false, label = label.trim())

    /** Built-in city closest to the coordinates (great-circle distance); its zone is the suggestion for custom places. */
    fun nearest(lat: Double, lon: Double): City = all.minBy { centralAngle(lat, lon, it.lat, it.lon) }

    /** Angle between two points on a sphere in radians (haversine formula). */
    private fun centralAngle(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val a = Math.pow(Math.sin((p2 - p1) / 2), 2.0) +
            Math.cos(p1) * Math.cos(p2) * Math.pow(Math.sin(Math.toRadians(lon2 - lon1) / 2), 2.0)
        return 2 * Math.asin(Math.sqrt(a.coerceIn(0.0, 1.0)))
    }

    /** Same place: same name and (within rounding) the same coordinates. */
    fun samePlace(a: City, b: City): Boolean =
        a.label == b.label && Math.abs(a.lat - b.lat) < 1e-6 && Math.abs(a.lon - b.lon) < 1e-6
}
