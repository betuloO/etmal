// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CitiesTest {
    @Test fun keysAreUnique() {
        val keys = Cities.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(Cities.CUSTOM_KEY !in keys)
    }

    @Test fun coordinatesAndZonesAreValid() {
        Cities.all.forEach { c ->
            assertTrue(c.key, abs(c.lat) <= 90.0 && abs(c.lon) <= 180.0)
            ZoneId.of(c.tz)   // throws for an unknown zone
        }
    }

    @Test fun longitudeRoughlyMatchesZone() {
        // A city's solar noon should lie within a few hours of its zone's noon; catches swapped lat/lon or signs.
        val winter = Instant.parse("2026-01-15T12:00:00Z")
        Cities.all.forEach { c ->
            val offsetHours = ZoneId.of(c.tz).rules.getOffset(winter).totalSeconds / 3600.0
            assertTrue("${c.key}: lon ${c.lon}, offset $offsetHours", abs(c.lon / 15.0 - offsetHours) < 3.0)
        }
    }

    @Test fun onePrimaryCityPerZone() {
        Cities.all.groupBy { it.tz }.forEach { (tz, list) ->
            assertEquals(tz, 1, list.count { it.primary })
        }
    }

    @Test fun defaultCityFromZone() {
        assertEquals("berlin", Cities.forZone("Europe/Berlin")?.key)
        assertEquals("new_york", Cities.forZone("America/New_York")?.key)
        assertNull(Cities.forZone("Pacific/Galapagos"))
        assertNull(Cities.forZone("UTC"))
    }

    @Test fun lookupByKey() {
        assertEquals("tokyo", Cities.byKey("tokyo")?.key)
        assertNull(Cities.byKey("nowhere"))
        assertNull(Cities.byKey(""))
    }
}
