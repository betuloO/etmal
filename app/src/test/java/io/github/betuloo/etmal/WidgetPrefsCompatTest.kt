// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Stored format: settings written by Etmal 1.0.0 must still be read after updates. The keys and file names
 * below are written out on purpose instead of going through WidgetPrefs.save. If this test fails, a key or
 * file name was changed: add code that takes over the old values instead of changing the test.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetPrefsCompatTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private fun file(name: String) = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Test fun widgetSettingsFrom100AreRead() {
        file("widget_prefs").edit()
            .putString("city_7", "hamburg")
            .putString("text_7", "Ahoi")
            .putInt("accent_7", 0xFF3366CC.toInt())
            .putString("marker_7", "TRIANGLE")
            .putString("top_7", "TIME")
            .putString("bottom_7", "DATE_YEAR")
            .putBoolean("dodge_7", false)
            .putInt("hand_7", 40)
            .putString("outline_7", "ON")
            .putInt("outlinew_7", 5)
            .putInt("msize_7", 15)
            .putString("tapt_a_7", "APP")
            .putString("tapt_p_7", "com.example.notes")
            .putString("tapb_a_7", "CALENDAR")
            .putString("tapb_p_7", "")
            .commit()

        val cfg = WidgetPrefs.load(ctx, 7)
        assertEquals("hamburg", cfg.city?.key)
        assertEquals("Ahoi", cfg.text)
        assertEquals(0xFF3366CC.toInt(), cfg.accent)
        assertEquals(MarkerStyle.TRIANGLE, cfg.marker)
        assertEquals(SlotContent.TIME, cfg.top)
        assertEquals(SlotContent.DATE_YEAR, cfg.bottom)
        assertEquals(false, cfg.dodge)
        assertEquals(40, cfg.handMix)
        assertEquals(OutlineMode.ON, cfg.outline)
        assertEquals(5, cfg.outlineW)
        assertEquals(15, cfg.markerSize)
        assertEquals(TapTarget(TapAction.APP, "com.example.notes"), cfg.tapTop)
        assertEquals(TapTarget(TapAction.CALENDAR, ""), cfg.tapBottom)
    }

    @Test fun customCoordinatesFrom100AreRead() {
        file("widget_prefs").edit()
            .putString("city_8", "custom")
            .putString("lat_8", "48.8584")
            .putString("lon_8", "2.2945")
            .putString("cityname_8", "Tower")
            .commit()

        val city = WidgetPrefs.load(ctx, 8).city!!
        assertEquals(Cities.CUSTOM_KEY, city.key)
        assertEquals(48.8584, city.lat, 1e-9)
        assertEquals(2.2945, city.lon, 1e-9)
        assertEquals("Tower", city.label)
    }

    @Test fun sharedSettingsFrom100AreRead() {
        file("widget_prefs").edit()
            .putInt("custom_n", 2)
            .putString("custom_colors", "#112233,#445566,#778899")
            .putString("places", "48.8584,2.2945,Tower, Paris\n52.52,13.405,Home")
            .commit()

        assertEquals(2, WidgetPrefs.customCount(ctx))
        assertEquals(listOf(0xFF445566.toInt(), 0xFF778899.toInt()), WidgetPrefs.customColors(ctx))
        assertEquals(listOf("Tower, Paris", "Home"), WidgetPrefs.places(ctx).map { it.label })
    }

    @Config(sdk = [30])   // before Android 13 the app stores the language itself
    @Test fun languageFrom100IsRead() {
        file("app_language").edit().putString("tag", "de").commit()
        assertEquals("de", AppLanguage.current(ctx))
    }
}
