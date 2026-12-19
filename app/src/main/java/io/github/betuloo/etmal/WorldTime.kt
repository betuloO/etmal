// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs

/** Wall clock shown on a dial: minute of the day, date, and the UTC offset at noon of that date (for the sun times). */
data class WallClock(val minuteOfDay: Int, val date: LocalDate, val noonOffsetMinutes: Int)

/**
 * Which clock a widget shows (pure logic, no Android): the phone's time, or with "Show the time of this place"
 * the time zone of the place. Daylight saving time always follows the rules of the zone in use.
 */
object WorldTime {
    /** Region/city IDs such as "America/Chicago"; leaves out Etc/…, SystemV/… and old aliases such as "US/Central". */
    private val REGION_ZONE =
        Regex("(Africa|America|Antarctica|Asia|Atlantic|Australia|Europe|Indian|Pacific)/[A-Za-z0-9_+\\-]+(/[A-Za-z0-9_+\\-]+)?")

    /** The zone with this ID, or null if it is empty or unknown on this device. */
    fun zoneOf(id: String): ZoneId? =
        if (id.isEmpty()) null else try { ZoneId.of(id) } catch (e: DateTimeException) { null }

    /** Zone of the place if the widget shows the place's time and the zone is known, otherwise the phone's zone. */
    fun zoneFor(city: City?, placeTime: Boolean, phone: ZoneId): ZoneId =
        (if (placeTime && city != null) zoneOf(city.tz) else null) ?: phone

    fun wallClock(now: Instant, zone: ZoneId): WallClock {
        val t = ZonedDateTime.ofInstant(now, zone)
        val date = t.toLocalDate()
        // offset at noon of the day (daylight saving time included): sun times in this zone's wall clock time
        val noonOffset = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 60
        return WallClock(t.hour * 60 + t.minute, date, noonOffset)
    }

    /** Zones offered for custom coordinates: known region/city IDs, sorted by their offset at [now], then by name. */
    fun choosableZones(ids: Collection<String>, now: Instant): List<String> =
        ids.distinct().filter { REGION_ZONE.matches(it) && zoneOf(it) != null }
            .sortedWith(compareBy<String>({ offsetMinutes(it, now) }, { it }))

    fun offsetMinutes(id: String, now: Instant): Int = ZoneId.of(id).rules.getOffset(now).totalSeconds / 60

    /** For example "UTC−06:00 · America/Chicago" (offset at [now], underscores shown as spaces). */
    fun zoneLabel(id: String, now: Instant): String {
        val m = offsetMinutes(id, now)
        val sign = if (m < 0) "\u2212" else "+"
        return String.format(Locale.ROOT, "UTC%s%02d:%02d · %s", sign, abs(m) / 60, abs(m) % 60, id.replace('_', ' '))
    }
}
