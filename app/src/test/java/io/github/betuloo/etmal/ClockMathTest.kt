// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockMathTest {
    @Test fun cardinalPositions() {
        assertEquals(180.0, ClockMath.handAngle(0), 1e-9)     // 0:00 at the bottom
        assertEquals(270.0, ClockMath.handAngle(360), 1e-9)   // 6:00 on the left
        assertEquals(0.0, ClockMath.handAngle(720), 1e-9)     // 12:00 at the top
        assertEquals(90.0, ClockMath.handAngle(1080), 1e-9)   // 18:00 on the right
    }

    @Test fun fifteenDegreesPerHour() {
        assertEquals(15.0, ClockMath.handAngle(60) - ClockMath.handAngle(0), 1e-9)
        assertEquals(179.75, ClockMath.handAngle(1439), 1e-9) // just before 0:00, no jump
    }

    @Test fun minuteOfDay() {
        assertEquals(0, ClockMath.minuteOfDay(LocalTime.of(0, 0)))
        assertEquals(1439, ClockMath.minuteOfDay(LocalTime.of(23, 59)))
    }

    @Test fun nextMinute() {
        assertEquals(120_000L, ClockMath.nextMinuteMillis(61_000L))
        assertEquals(120_000L, ClockMath.nextMinuteMillis(60_000L))
    }

    @Test fun labelStep() {
        assertEquals(6, ClockMath.labelStep(110f))
        assertEquals(3, ClockMath.labelStep(150f))
        assertEquals(2, ClockMath.labelStep(250f))
        assertEquals(1, ClockMath.labelStep(300f))
    }

    @Test fun tickSteps() {
        // at every size only :15, :30, :45
        assertEquals(15, ClockMath.tickStepMinutes(150f))
        assertEquals(15, ClockMath.tickStepMinutes(225f))
        assertEquals(15, ClockMath.tickStepMinutes(300f))
    }

    @Test fun dodge() {
        assertEquals(false, ClockMath.dodgeLow(359))
        assertEquals(true, ClockMath.dodgeLow(360))
        assertEquals(true, ClockMath.dodgeLow(1079))
        assertEquals(false, ClockMath.dodgeLow(1080))
    }

    @Test fun blend() {
        assertEquals(0xFFF4F3EE.toInt(), ClockMath.blendColors(0xFFF4F3EE.toInt(), 0xFF2EC46B.toInt(), 0.0))
        assertEquals(0xFF2EC46B.toInt(), ClockMath.blendColors(0xFFF4F3EE.toInt(), 0xFF2EC46B.toInt(), 1.0))
    }

    @Test fun coordinates() {
        val q = ClockMath.parseCoordinates("48.858370, 2.294481")
        assertNotNull(q)
        assertEquals(48.85837, q!!.first, 1e-9)
        assertEquals(2.294481, q.second, 1e-9)
        val s = ClockMath.parseCoordinates("-33.87, 151.21")
        assertEquals(-33.87, s!!.first, 1e-9)
        assertNull(ClockMath.parseCoordinates("91, 0"))
        assertNull(ClockMath.parseCoordinates("0, 181"))
        assertNull(ClockMath.parseCoordinates("12"))
        assertNull(ClockMath.parseCoordinates("48.8 2.2 1"))
    }

    @Test fun coordinateVariants() {
        assertEquals(Pair(48.858370, 2.294481), ClockMath.parseCoordinates("48.858370,2.294481"))
        assertEquals(Pair(0.5, -0.5), ClockMath.parseCoordinates(".5, -.5"))
        // compass letters: S and W negative, E/O and N positive
        assertEquals(Pair(40.71, -74.01), ClockMath.parseCoordinates("40.71N, 74.01W"))
        assertEquals(Pair(-33.87, 151.21), ClockMath.parseCoordinates("33.87° S, 151.21° E"))
        assertEquals(Pair(52.52, 13.4), ClockMath.parseCoordinates("52.52 N 13.4 O"))
        // a word after the number is not a compass letter
        assertEquals(Pair(51.5, -0.1), ClockMath.parseCoordinates("51.5, -0.1 Westminster"))
        assertEquals(Pair(48.9, 2.3), ClockMath.parseCoordinates("48.9, 2.3 (Eiffel Tower)"))
        // decimal comma and degrees/minutes/seconds are rejected (error message with example)
        assertNull(ClockMath.parseCoordinates("48,858370, 2,294481"))
        assertNull(ClockMath.parseCoordinates("48°51'30.1\"N 2°17'40.1\"E"))
    }

    @Test fun dialSize() {
        // maximum dimensions, the smaller side counts (a smaller widget only scales the image down)
        assertEquals(220f, ClockMath.dialSizeDp(250, 220), 0f)
        assertEquals(110f, ClockMath.dialSizeDp(110, 110), 0f)
    }

    @Test fun hexColors() {
        assertEquals(0xFF2EC46B.toInt(), ClockMath.parseHexColor("#2EC46B"))
        assertEquals(0xFF2EC46B.toInt(), ClockMath.parseHexColor("2ec46b"))
        assertEquals(0xFF2EC46B.toInt(), ClockMath.parseHexColor(" #2EC46B80 "))
        assertEquals(0xFFFF00FF.toInt(), ClockMath.parseHexColor("#F0F"))
        assertNull(ClockMath.parseHexColor("#F0F", allowShort = false))
        assertNull(ClockMath.parseHexColor("#12345"))
        assertNull(ClockMath.parseHexColor("#GG0000"))
        assertEquals("#2EC46B", ClockMath.hexString(0xFF2EC46B.toInt()))
    }

    @Test fun hsvRoundTrip() {
        listOf(0xFF2EC46B, 0xFFFF0000, 0xFF000000, 0xFFFFFFFF, 0xFF3B8BEB, 0xFFF25FA8, 0xFF123456).forEach {
            val argb = it.toInt()
            val (h, s, v) = ClockMath.colorToHsv(argb)
            assertEquals(argb, ClockMath.hsvToColor(h, s, v))
        }
        assertEquals(0xFFFF0000.toInt(), ClockMath.hsvToColor(360.0, 1.0, 1.0))
        assertEquals(0xFF00FF00.toInt(), ClockMath.hsvToColor(120.0, 1.0, 1.0))
        assertEquals(0xFF0000FF.toInt(), ClockMath.hsvToColor(240.0, 1.0, 1.0))
    }

    @Test fun customColors() {
        val palette = intArrayOf(0xFF2EC46B.toInt(), 0xFFA5D63A.toInt())
        val a = 0xFF112233.toInt()
        val b = 0xFF445566.toInt()
        val c = 0xFF778899.toInt()
        val d = 0xFFAABBCC.toInt()
        // palette colors and duplicates are not added
        assertEquals(emptyList<Int>(), ClockMath.addCustomColor(emptyList(), 0xFF2EC46B.toInt(), palette, 3))
        assertEquals(listOf(a), ClockMath.addCustomColor(listOf(a), a, palette, 3))
        // queue: the oldest drops out
        var list = emptyList<Int>()
        for (x in listOf(a, b, c, d)) list = ClockMath.addCustomColor(list, x, palette, 3)
        assertEquals(listOf(b, c, d), list)
        // shrink the limit
        assertEquals(listOf(d), ClockMath.addCustomColor(list, d, palette, 1))
        // store and read
        assertEquals(list, ClockMath.decodeColors(ClockMath.encodeColors(list)))
        assertEquals(emptyList<Int>(), ClockMath.decodeColors(""))
        assertTrue(ClockMath.encodeColors(listOf(a)).startsWith("#"))
    }

    @Test fun timeAndDateFormat() {
        assertEquals("00:00", ClockMath.formatTime(0))
        assertEquals("09:05", ClockMath.formatTime(9 * 60 + 5))
        assertEquals("23:59", ClockMath.formatTime(1439))
        assertEquals("21.06.", ClockMath.formatDate(LocalDate.of(2026, 6, 21), "dd.MM."))
        assertEquals("05.01.27", ClockMath.formatDate(LocalDate.of(2027, 1, 5), "dd.MM.yy"))
        assertEquals("06/21", ClockMath.formatDate(LocalDate.of(2026, 6, 21), "MM/dd"))
        assertEquals("27-01-05", ClockMath.formatDate(LocalDate.of(2027, 1, 5), "yy-MM-dd"))
    }

    @Test fun lowContrastDecidesOutline() {
        val gray = 0xFF3F4246.toInt()
        val black = 0xFF000000.toInt()
        assertEquals(true, ClockMath.isLowContrast(0xFF1A237E.toInt(), gray, black))   // dark blue
        assertEquals(false, ClockMath.isLowContrast(0xFF2EC46B.toInt(), gray, black))  // default green
    }

    @Test fun contrast() {
        assertEquals(21.0, ClockMath.contrastRatio(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
        assertEquals(1.0, ClockMath.contrastRatio(0xFF3F4246.toInt(), 0xFF3F4246.toInt()), 1e-9)
    }
}
