// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** World clock: which zone a widget uses, wall clock time and daylight saving time per zone, zone choice. */
class WorldTimeTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val chicago = Cities.byKey("chicago")!!

    private fun at(utc: String) = Instant.parse(utc)
    private fun clock(utc: String, zone: String) = WorldTime.wallClock(at(utc), ZoneId.of(zone))
    private fun hm(h: Int, m: Int) = h * 60 + m

    @Test fun phoneTimeUnlessPlaceTimeIsOn() {
        assertEquals(berlin, WorldTime.zoneFor(chicago, placeTime = false, phone = berlin))
        assertEquals(ZoneId.of("America/Chicago"), WorldTime.zoneFor(chicago, placeTime = true, phone = berlin))
        assertEquals(berlin, WorldTime.zoneFor(null, placeTime = true, phone = berlin))
    }

    @Test fun customPlaceUsesItsChosenZoneAndFallsBackToThePhone() {
        val reykjavik = Cities.custom(64.15, -21.94, "Reykjavík", "Atlantic/Reykjavik")
        assertEquals(ZoneId.of("Atlantic/Reykjavik"), WorldTime.zoneFor(reykjavik, true, berlin))
        assertEquals(berlin, WorldTime.zoneFor(Cities.custom(64.15, -21.94), true, berlin))   // no zone (1.0.0 data)
        assertEquals(berlin, WorldTime.zoneFor(Cities.custom(1.0, 2.0, "x", "Nowhere/Gone"), true, berlin))
    }

    @Test fun chicagoIsTheEveningBeforeAtThreeInBerlin() {
        // 2026-12-19 03:00 in Berlin (UTC+1) = 2026-12-18 20:00 in Chicago (UTC−6)
        val c = clock("2026-12-19T02:00:00Z", "America/Chicago")
        assertEquals(hm(20, 0), c.minuteOfDay)
        assertEquals(LocalDate.of(2026, 12, 18), c.date)
        assertEquals(-360, c.noonOffsetMinutes)
        assertEquals(hm(3, 0), clock("2026-12-19T02:00:00Z", "Europe/Berlin").minuteOfDay)
    }

    @Test fun usAndEuropeSwitchToSummerTimeOnDifferentDays() {
        // 2027: Chicago switches on 14 March, Berlin on 28 March. In between the gap is 6 hours instead of 7.
        assertEquals(hm(12, 0), clock("2027-03-10T11:00:00Z", "Europe/Berlin").minuteOfDay)   // both winter: 7 h
        assertEquals(hm(5, 0), clock("2027-03-10T11:00:00Z", "America/Chicago").minuteOfDay)
        assertEquals(hm(12, 0), clock("2027-03-20T11:00:00Z", "Europe/Berlin").minuteOfDay)   // only Chicago summer: 6 h
        assertEquals(hm(6, 0), clock("2027-03-20T11:00:00Z", "America/Chicago").minuteOfDay)
        assertEquals(hm(13, 0), clock("2027-04-01T11:00:00Z", "Europe/Berlin").minuteOfDay)   // both summer: 7 h
        assertEquals(hm(6, 0), clock("2027-04-01T11:00:00Z", "America/Chicago").minuteOfDay)
    }

    @Test fun chicagoJumpsFromTwoToThreeAtItsOwnSwitch() {
        assertEquals(hm(1, 59), clock("2027-03-14T07:59:00Z", "America/Chicago").minuteOfDay)
        assertEquals(hm(3, 0), clock("2027-03-14T08:00:00Z", "America/Chicago").minuteOfDay)
        // on the day of the switch the sun times use the offset at noon (summer time)
        assertEquals(-300, clock("2027-03-14T07:59:00Z", "America/Chicago").noonOffsetMinutes)
    }

    @Test fun sydneyLeavesSummerTimeWhenEuropeEntersIt() {
        assertEquals(660, clock("2027-04-03T00:00:00Z", "Australia/Sydney").noonOffsetMinutes)
        assertEquals(600, clock("2027-04-05T00:00:00Z", "Australia/Sydney").noonOffsetMinutes)
        assertEquals(120, clock("2027-04-05T00:00:00Z", "Europe/Berlin").noonOffsetMinutes)
    }

    @Test fun tokyoHasNoSummerTimeAndKolkataIsHalfAnHourOff() {
        assertEquals(540, clock("2027-01-15T00:00:00Z", "Asia/Tokyo").noonOffsetMinutes)
        assertEquals(540, clock("2027-07-15T00:00:00Z", "Asia/Tokyo").noonOffsetMinutes)
        assertEquals(hm(5, 30), clock("2026-12-19T00:00:00Z", "Asia/Kolkata").minuteOfDay)
    }

    @Test fun choosableZonesAreRealRegionZonesSortedByOffset() {
        val now = at("2026-12-19T12:00:00Z")
        val zones = WorldTime.choosableZones(ZoneId.getAvailableZoneIds(), now)
        assertTrue(zones.size > 300)
        assertTrue(zones.containsAll(listOf("America/Chicago", "Atlantic/Reykjavik", "America/Argentina/Buenos_Aires")))
        assertTrue(zones.containsAll(Cities.all.map { it.tz }))
        assertFalse(zones.any { it.startsWith("Etc/") || it.startsWith("SystemV/") || it.startsWith("US/") || it == "UTC" })
        val offsets = zones.map { WorldTime.offsetMinutes(it, now) }
        assertEquals(offsets.sorted(), offsets)
        assertEquals(zones.distinct(), zones)
        assertFalse(WorldTime.choosableZones(listOf("Europe/Nowhere"), now).any())
    }

    @Test fun zoneLabelShowsTheOffsetAndTheName() {
        val winter = at("2026-12-19T12:00:00Z")
        assertEquals("UTC\u221206:00 · America/Chicago", WorldTime.zoneLabel("America/Chicago", winter))
        assertEquals("UTC+05:30 · Asia/Kolkata", WorldTime.zoneLabel("Asia/Kolkata", winter))
        assertEquals("UTC\u221208:00 · America/Los Angeles", WorldTime.zoneLabel("America/Los_Angeles", winter))
        assertEquals("UTC+00:00 · Atlantic/Reykjavik", WorldTime.zoneLabel("Atlantic/Reykjavik", winter))
    }

    @Test fun nearestCitySuggestsTheZone() {
        assertEquals("chicago", Cities.nearest(41.9, -87.7).key)
        assertEquals("Asia/Tokyo", Cities.nearest(35.0, 139.0).tz)
        assertEquals("Europe/Berlin", Cities.nearest(48.14, 11.58).tz)   // Munich
    }
}
