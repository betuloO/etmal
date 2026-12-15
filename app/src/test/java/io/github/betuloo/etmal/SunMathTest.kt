// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SunMathTest {
    private fun min(h: Int, m: Int) = h * 60.0 + m

    @Test fun berlinMidsummer() {
        val s = SunMath.sunTimes(52.520, 13.405, LocalDate.of(2026, 6, 21), 120)
        assertEquals(min(4, 43), s.sunrise, 3.0)
        assertEquals(min(21, 33), s.sunset, 3.0)
        assertTrue(s.nauticalReached)
    }

    @Test fun berlinMidwinter() {
        val s = SunMath.sunTimes(52.520, 13.405, LocalDate.of(2026, 12, 21), 60)
        assertEquals(min(8, 15), s.sunrise, 3.0)
        assertEquals(min(15, 54), s.sunset, 3.0)
    }

    @Test fun nauticalNotReachedFarNorth() {
        val s = SunMath.sunTimes(55.0, 9.4, LocalDate.of(2026, 6, 21), 120)
        assertFalse(s.nauticalReached)
    }

    @Test fun polarDayAndNight() {
        val day = SunMath.sunTimes(69.65, 18.96, LocalDate.of(2026, 6, 21), 120)
        assertEquals(SunState.POLAR_DAY, day.state)
        assertEquals(1.0, SunMath.brightness(0.0, day), 1e-9)
        val night = SunMath.sunTimes(69.65, 18.96, LocalDate.of(2026, 12, 21), 60)
        assertEquals(SunState.POLAR_NIGHT, night.state)
        assertEquals(0.0, SunMath.brightness(720.0, night), 1e-9)
    }

    @Test fun southernHemisphere() {
        // Sydney, Dec 21 (summer): long day, sunrise before 6:00 local time (UTC+11)
        val s = SunMath.sunTimes(-33.87, 151.21, LocalDate.of(2026, 12, 21), 660)
        assertEquals(SunState.NORMAL, s.state)
        assertTrue(s.sunset - s.sunrise > 14 * 60)
    }

    @Test fun brightnessDayAndNight() {
        val summer = SunMath.sunTimes(48.137, 11.575, LocalDate.of(2026, 6, 21), 120)
        assertEquals(1.0, SunMath.brightness(13 * 60.0, summer), 1e-9)
        val winter = SunMath.sunTimes(48.137, 11.575, LocalDate.of(2026, 12, 21), 60)
        assertEquals(0.0, SunMath.brightness(0.0, winter), 1e-9)
        assertEquals(1.0, SunMath.brightness(12 * 60.0, winter), 1e-9)
    }

    @Test fun westernLongitude() {
        // New York, Jun 21, DST UTC-4: sunrise between 5 and 6, sunset between 20 and 21
        val s = SunMath.sunTimes(40.713, -74.006, LocalDate.of(2026, 6, 21), -240)
        assertTrue(s.sunrise in min(5, 0)..min(6, 0))
        assertTrue(s.sunset in min(20, 0)..min(21, 0))
    }

    @Test fun sunsetAfterMidnight() {
        // Reykjavik, Jun 21, UTC: sunset shortly after midnight, nautical twilight is not reached
        val s = SunMath.sunTimes(64.147, -21.94, LocalDate.of(2026, 6, 21), 0)
        assertTrue(s.sunset < min(1, 0))
        assertFalse(s.nauticalReached)
        assertEquals(1.0, SunMath.brightness(13 * 60.0, s), 1e-9)
    }

    @Test fun brightnessValidEverywhere() {
        // all latitudes, every 4th day, six longitudes: never NaN, always between 0 and 1
        for (lat in -89..89) for (doy in 1..365 step 4) for (lon in listOf(-170.0, -60.0, 0.0, 11.6, 120.0, 179.0)) {
            val off = (Math.round(lon / 15.0) * 60).toInt()
            val s = SunMath.sunTimes(lat.toDouble(), lon, LocalDate.ofYearDay(2026, doy), off)
            for (m in 0 until 1440 step 5) {
                val b = SunMath.brightness(m.toDouble(), s)
                assertTrue("lat=$lat lon=$lon day=$doy minute=$m: $b", !b.isNaN() && b in 0.0..1.0)
            }
        }
    }

    @Test fun brightnessChangesSmoothly() {
        val s = SunMath.sunTimes(48.137, 11.575, LocalDate.of(2026, 6, 21), 120)
        var prev = SunMath.brightness(0.0, s)
        for (m in 1 until 1440) {
            val b = SunMath.brightness(m.toDouble(), s)
            assertTrue("jump at minute $m", Math.abs(b - prev) < 0.05)
            prev = b
        }
    }
}
