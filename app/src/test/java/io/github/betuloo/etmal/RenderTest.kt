// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the widget with real graphics and checks single pixels. The gallery is written as PNG to
 * app/build/renders/ (sheet_*.png = overview), for a look after changes to the appearance.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RenderTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private val out = File(System.getProperty("render.out") ?: "build/renders").apply { mkdirs() }
    private val winter = LocalDate.of(2026, 12, 14)
    private val base = WidgetConfig(
        Cities.byKey("munich"), "Etmal", DialColors.DEFAULT_ACCENT, MarkerStyle.LINE, SlotContent.OFF, SlotContent.TEXT,
        dodge = false, handMix = 0, tapTop = TapTarget(TapAction.NOTHING), tapBottom = TapTarget(TapAction.NOTHING)
    )

    private fun render(
        name: String?, cfg: WidgetConfig = base, minute: Int = 14 * 60 + 30, date: LocalDate = winter,
        offset: Int = 60, sizeDp: Float = 300f, px: Int = 600
    ): Bitmap {
        val sun = cfg.city?.let { SunMath.sunTimes(it.lat, it.lon, date, offset) }
        val b = ClockRenderer.render(ctx, px, sizeDp, minute, date, sun, cfg)
        if (name != null) File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return b
    }

    /** Pixel in drawing space -100..100 */
    private fun pixel(b: Bitmap, x: Float, y: Float): Int = b.getPixel(
        ((x + 100f) / 200f * b.width).toInt().coerceIn(0, b.width - 1),
        ((y + 100f) / 200f * b.height).toInt().coerceIn(0, b.height - 1)
    )

    @Test fun gallery() {
        val summer = LocalDate.of(2026, 6, 21)
        val tromso = Cities.custom(69.65, 18.96)
        render("01_standard_1430_winter")
        render("02_night_0300", minute = 3 * 60)
        render("03_classic_no_place", base.copy(city = null))
        render("04_summer_munich", date = summer, offset = 120)
        render("05_small_110dp", sizeDp = 110f, px = 300)
        render("06_150dp", sizeDp = 150f, px = 400)
        render("07_250dp", sizeDp = 250f)
        render("08_time_date", base.copy(top = SlotContent.TIME, bottom = SlotContent.DATE_YEAR))
        render("09_dodge_1430", base.copy(top = SlotContent.TIME, dodge = true))
        render("10_dodge_0300", base.copy(top = SlotContent.TIME, dodge = true), minute = 180)
        render("11_dark_blue_auto_outline", base.copy(accent = 0xFF1A237E.toInt()))
        render("12_dark_red_outline_on_hand_50", base.copy(accent = 0xFF7A0C14.toInt(), outline = OutlineMode.ON, outlineW = 4, handMix = 50))
        render("13_dot_2x", base.copy(marker = MarkerStyle.DOT, markerSize = 20))
        render("14_triangle_2x_outline", base.copy(marker = MarkerStyle.TRIANGLE, markerSize = 20, outline = OutlineMode.ON))
        render("15_hand_100", base.copy(handMix = 100))
        render("16_long_text", base.copy(text = "WWWWWWWW"))
        render("17_polar_night", base.copy(city = tromso))
        render("18_polar_day", base.copy(city = tromso), date = summer, offset = 120)
        render("19_nautical_not_reached", base.copy(city = Cities.custom(54.8, 9.4)), date = summer, offset = 120)
        render("20_red_palette", base.copy(accent = DialColors.PALETTE[4]))
        render("21_purple_palette", base.copy(accent = DialColors.PALETTE[6]))
        render("22_blue_palette", base.copy(accent = DialColors.PALETTE[7]))
        render("23_white", base.copy(accent = Color.WHITE))
        render("24_black", base.copy(accent = Color.BLACK))
        // the same moment (03:00 in Berlin) with the phone's time and with the time of the place (Chicago, 20:00 the day before)
        val chicago = base.copy(city = Cities.byKey("chicago"), top = SlotContent.TIME, bottom = SlotContent.DATE, dodge = true)
        render("25_chicago_phone_time", chicago, minute = 3 * 60, date = LocalDate.of(2026, 12, 19), offset = 60)
        render("26_chicago_place_time", chicago.copy(placeTime = true), minute = 20 * 60, date = LocalDate.of(2026, 12, 18), offset = -360)
        sheets()
    }

    /** Overview sheets with 9 images each (3 × 3) on a blue background. */
    private fun sheets() {
        val files = out.listFiles { f -> f.name.matches(Regex("\\d\\d_.*\\.png")) }!!.sortedBy { it.name }
        val cell = 360
        files.chunked(9).forEachIndexed { si, chunk ->
            val rows = (chunk.size + 2) / 3
            val sheet = Bitmap.createBitmap(3 * cell, rows * (cell + 24), Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet)
            c.drawColor(Color.rgb(0x5A, 0x6E, 0x8C))
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f }
            chunk.forEachIndexed { i, f ->
                val b = android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                val x = (i % 3) * cell
                val y = (i / 3) * (cell + 24)
                c.drawBitmap(b, null, Rect(x + 4, y + 24, x + cell - 4, y + cell + 16), null)
                c.drawText(f.nameWithoutExtension, x + 6f, y + 18f, p)
            }
            File(out, "sheet_${si + 1}.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun renderNowShowsThePlaceTime() {
        val now = java.time.Instant.parse("2026-12-19T02:00:00Z")   // 20:00 on 18 December in Chicago
        val city = Cities.byKey("chicago")!!
        val cfg = base.copy(city = city, top = SlotContent.TIME, bottom = SlotContent.DATE, placeTime = true)
        val evening = LocalDate.of(2026, 12, 18)
        val expected = ClockRenderer.render(ctx, 600, 300f, 20 * 60, evening, SunMath.sunTimes(city.lat, city.lon, evening, -360), cfg)
        assertTrue(ClockWidgetProvider.renderNow(ctx, 600, 300f, cfg, now = now).sameAs(expected))
        assertFalse(ClockWidgetProvider.renderNow(ctx, 600, 300f, cfg.copy(placeTime = false), now = now).sameAs(expected))
    }

    @Test fun handPointsToTheTime() {
        val plain = base.copy(city = null, bottom = SlotContent.OFF, marker = MarkerStyle.OFF)
        for (minute in listOf(0, 200, 360, 720, 1080, 1300)) {
            val b = render(null, plain, minute = minute, px = 400)
            val a = Math.toRadians(ClockMath.handAngle(minute))
            val x = (30 * sin(a)).toFloat()
            val y = (-30 * cos(a)).toFloat()
            val on = pixel(b, x, y)
            assertTrue("minute $minute: hand missing", Color.red(on) > 120 || Color.green(on) > 120)
            val off = pixel(b, -x, -y)
            assertTrue("minute $minute: opposite direction light", Color.red(off) < 100)
        }
    }

    @Test fun cornersTransparentAndDayNightRing() {
        val b = render(null, base.copy(bottom = SlotContent.OFF), minute = 0, px = 400)
        assertEquals(0, Color.alpha(b.getPixel(0, 0)))
        // winter in Munich: top (noon) gray, bottom (midnight) black
        assertTrue(Color.red(pixel(b, 6f, -85f)) > 0x30)
        assertTrue(Color.red(pixel(b, 6f, 85f)) < 0x18)
        // morning (6:00, left) still dark, evening (18:00, right) already dark: winter
        assertTrue(Color.red(pixel(b, -85f, 6f)) < 0x18)
        assertTrue(Color.red(pixel(b, 85f, 6f)) < 0x18)
    }

    /** Counts pixels close to color col in magnifier image b, in the area around (x, y) in drawing space. */
    private fun countNear(b: Bitmap, x: Float, y: Float, half: Float, col: Int): Int {
        val a = ClockRenderer.MAGNIFIER_AREA
        var n = 0
        val x0 = ((x - half - a.left) / a.width() * b.width).toInt().coerceIn(0, b.width - 1)
        val x1 = ((x + half - a.left) / a.width() * b.width).toInt().coerceIn(0, b.width - 1)
        val y0 = ((y - half - a.top) / a.height() * b.height).toInt().coerceIn(0, b.height - 1)
        val y1 = ((y + half - a.top) / a.height() * b.height).toInt().coerceIn(0, b.height - 1)
        for (px in x0..x1) for (py in y0..y1) {
            val c = b.getPixel(px, py)
            if (Math.abs(Color.red(c) - Color.red(col)) < 12 && Math.abs(Color.green(c) - Color.green(col)) < 12 &&
                Math.abs(Color.blue(c) - Color.blue(col)) < 12 && Color.alpha(c) > 240) n++
        }
        return n
    }

    private fun magnifier(cfg: WidgetConfig, sizeDp: Float, name: String): Bitmap {
        val sun = cfg.city?.let { SunMath.sunTimes(it.lat, it.lon, winter, 60) }
        val b = ClockRenderer.render(ctx, 400, sizeDp, ClockRenderer.MAGNIFIER_MINUTE, winter, sun, cfg, ClockRenderer.MAGNIFIER_AREA)
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return b
    }

    @Test fun magnifierShowsTwelveInAccentWithOutlineAndMarker() {
        val blue = 0xFF1A237E.toInt()
        // small widget (110 dp, only 0/6/12/18) and large widget: 12 is always in the magnifier
        for (size in listOf(110f, 300f)) {
            val on = magnifier(base.copy(accent = blue, outline = OutlineMode.ON, outlineW = 6), size, "magnifier_outline_on_${size.toInt()}")
            val off = magnifier(base.copy(accent = blue, outline = OutlineMode.OFF), size, "magnifier_outline_off_${size.toInt()}")
            // numeral 12 (radius 75) in accent color
            assertTrue("12 in accent color ($size dp)", countNear(on, 0f, -75f, 8f, blue) > 50)
            // outline: light pixels (hand color) around 12 only with outline
            assertTrue("outline visible ($size dp)", countNear(on, 0f, -75f, 10f, DialColors.HAND) > 50)
            assertEquals("no light border without outline ($size dp)", 0, countNear(off, 0f, -75f, 10f, DialColors.HAND))
            // main tick at 12 (radius 88 to 97) fully opaque in accent color, also with outline
            assertTrue("main tick opaque ($size dp)", countNear(on, 0f, -92.5f, 0.8f, blue) > 20)
        }
        // rim marker (line at radius 92, sample time 12:20 = 5° right) in accent color
        val b = magnifier(base, 300f, "magnifier_standard")
        val mx = (92 * sin(Math.toRadians(5.0))).toFloat()
        val my = (-92 * cos(Math.toRadians(5.0))).toFloat()
        assertTrue("marker visible", countNear(b, mx, my, 1.5f, DialColors.DEFAULT_ACCENT) > 20)
        assertEquals("transparent above the dial", 0, Color.alpha(b.getPixel(200, 5)))
    }

    @Test fun summerDaySideIsLighterThanWinter() {
        val summer = render(null, base.copy(bottom = SlotContent.OFF), date = LocalDate.of(2026, 6, 21), offset = 120, px = 400)
        val winter = render(null, base.copy(bottom = SlotContent.OFF), px = 400)
        // 19:00 (lower right): light in summer, dark in winter
        val a = Math.toRadians(ClockMath.handAngle(19 * 60))
        val x = (85 * sin(a)).toFloat() + 2f
        val y = (-85 * cos(a)).toFloat()
        assertTrue(Color.red(pixel(summer, x, y)) > Color.red(pixel(winter, x, y)) + 0x10)
    }
}
