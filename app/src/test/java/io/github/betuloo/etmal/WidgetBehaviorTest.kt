// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.provider.AlarmClock
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.util.TimeZone

/** Widget behavior: minute tick, tap zones, cleanup. Robolectric simulates Android on the PC. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetBehaviorTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private val mgr get() = AppWidgetManager.getInstance(ctx)
    private val alarms get() = shadowOf(ctx.getSystemService(AlarmManager::class.java))

    private fun newWidget(): Int = shadowOf(mgr).createWidget(ClockWidgetProvider::class.java, R.layout.widget_clock)

    @After fun resetPermission() = ShadowAlarmManager.setCanScheduleExactAlarms(false)

    @Test fun withPermissionTickIsExactAtNextFullMinute() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        newWidget()
        val a = alarms.peekNextScheduledAlarm()!!
        assertEquals(AlarmManager.RTC, a.type)                       // does not wake the device
        assertEquals(0L, a.triggerAtMs % 60_000L)                    // full minute
        assertTrue(a.triggerAtMs > System.currentTimeMillis())
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, a.windowLengthMs)
    }

    @Test fun withoutPermissionTickFallsBackToWindow() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        newWidget()
        val a = alarms.peekNextScheduledAlarm()!!
        assertEquals(AlarmManager.RTC, a.type)
        assertEquals(20_000L, a.windowLengthMs)
    }

    @Test fun permissionGrantedReschedulesExact() {
        newWidget()
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        ClockWidgetProvider().onReceive(ctx, Intent("android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"))
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarms.peekNextScheduledAlarm()!!.windowLengthMs)
    }

    @Test fun tickRedrawsAndMarksTime() {
        val id = newWidget()
        ctx.getSharedPreferences("widget_prefs", 0).edit().remove("last_tick").commit()
        ClockWidgetProvider().onReceive(ctx, Intent(ctx, ClockWidgetProvider::class.java).setAction(ClockWidgetProvider.ACTION_TICK))
        assertTrue(ctx.getSharedPreferences("widget_prefs", 0).getLong("last_tick", 0) > 0)
        assertNotNull(shadowOf(mgr).getViewFor(id))
    }

    /** Installs a fake app [pkg] with a launcher entry and the given extra intent filters. */
    private fun installApp(pkg: String, vararg filters: IntentFilter) {
        val spm = shadowOf(ctx.packageManager)
        val component = ComponentName(pkg, "$pkg.Main")
        spm.addActivityIfNotPresent(component)
        spm.addIntentFilterForActivity(component, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        filters.forEach { spm.addIntentFilterForActivity(component, it) }
    }

    private fun action(name: String) = IntentFilter(name).apply { addCategory(Intent.CATEGORY_DEFAULT) }

    /** Taps a zone of the widget and returns the activity intent that was started (null if nothing happened). */
    private fun tap(id: Int, zone: Int): Intent? {
        val view = shadowOf(mgr).getViewFor(id).findViewById<View>(zone)
        if (!view.hasOnClickListeners()) return null
        view.performClick()
        return shadowOf(ctx as android.app.Application).nextStartedActivity
    }

    private fun widgetWithTop(action: TapAction): Int {
        val id = newWidget()
        WidgetPrefs.save(ctx, id, WidgetPrefs.load(ctx, id).copy(tapTop = TapTarget(action)))
        ClockWidgetProvider.update(ctx, mgr, id)
        return id
    }

    @Test fun clockStartsTheClockAppLikeTheLauncher() {
        installApp("com.example.clock", action(AlarmClock.ACTION_SHOW_ALARMS), action(AlarmClock.ACTION_SET_ALARM))
        val started = tap(widgetWithTop(TapAction.CLOCK), R.id.tap_top)!!
        assertEquals("com.example.clock", started.component?.packageName)
        assertEquals(Intent.ACTION_MAIN, started.action)   // not SHOW_ALARMS: Samsung's clock refuses that
    }

    @Test fun clockAppIsAlsoFoundThroughSetAlarm() {
        installApp("com.example.clock", action(AlarmClock.ACTION_SET_ALARM))
        assertEquals("com.example.clock", tap(widgetWithTop(TapAction.CLOCK), R.id.tap_top)?.component?.packageName)
    }

    @Test fun calendarStartsTheCalendarApp() {
        installApp("com.example.calendar", IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_APP_CALENDAR) })
        assertEquals("com.example.calendar", tap(widgetWithTop(TapAction.CALENDAR), R.id.tap_top)?.component?.packageName)
    }

    @Test fun withoutClockAppTheZoneStaysInactive() {
        assertNull(tap(widgetWithTop(TapAction.CLOCK), R.id.tap_top))
    }

    @Test fun oldAlarmAndTimerTargetsBecomeClockApp() {
        val id = newWidget()
        ctx.getSharedPreferences("widget_prefs", 0).edit()
            .putString("tapt_a_$id", "ALARMS").putString("tapb_a_$id", "TIMER").commit()
        val cfg = WidgetPrefs.load(ctx, id)
        assertEquals(TapAction.CLOCK, cfg.tapTop.action)
        assertEquals(TapAction.CLOCK, cfg.tapBottom.action)
    }

    @Test fun tapZoneSwitchedToNothingIsCleared() {
        installApp("com.example.clock", action(AlarmClock.ACTION_SET_ALARM))
        val id = newWidget()
        val base = WidgetPrefs.load(ctx, id)
        WidgetPrefs.save(ctx, id, base.copy(tapTop = TapTarget(TapAction.CLOCK)))
        ClockWidgetProvider.update(ctx, mgr, id)
        assertTrue(shadowOf(mgr).getViewFor(id).findViewById<View>(R.id.tap_top).hasOnClickListeners())
        WidgetPrefs.save(ctx, id, base.copy(tapTop = TapTarget(TapAction.NOTHING)))
        ClockWidgetProvider.update(ctx, mgr, id)
        // the layout is reused; the old click handler must still be gone
        assertFalse(shadowOf(mgr).getViewFor(id).findViewById<View>(R.id.tap_top).hasOnClickListeners())
    }

    @Test fun tapZoneWithUninstalledAppDoesNothing() {
        val id = newWidget()
        WidgetPrefs.save(ctx, id, WidgetPrefs.load(ctx, id).copy(tapBottom = TapTarget(TapAction.APP, "does.not.exist")))
        ClockWidgetProvider.update(ctx, mgr, id)
        assertFalse(shadowOf(mgr).getViewFor(id).findViewById<View>(R.id.tap_bottom).hasOnClickListeners())
    }

    @Test fun newWidgetDefaults() {
        val cfg = WidgetPrefs.load(ctx, newWidget())
        assertTrue("dodge mode is the default", cfg.dodge)
        assertEquals(WidgetPrefs.defaultCity(), cfg.city)
        assertEquals(SlotContent.TEXT, cfg.bottom)
    }

    @Test fun defaultCityFollowsDeviceZone() {
        val saved = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            assertEquals("new_york", WidgetPrefs.load(ctx, newWidget()).city?.key)
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
            assertEquals("berlin", WidgetPrefs.load(ctx, newWidget()).city?.key)
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertNull("no city for an unknown zone: classic dial", WidgetPrefs.load(ctx, newWidget()).city)
        } finally {
            TimeZone.setDefault(saved)
        }
    }

    @Test fun cityOffAndCustomAreStored() {
        val id = newWidget()
        val base = WidgetPrefs.load(ctx, id)
        WidgetPrefs.save(ctx, id, base.copy(city = null))
        assertNull("off stays off, even though a zone default exists", WidgetPrefs.load(ctx, id).city)
        WidgetPrefs.save(ctx, id, base.copy(city = Cities.custom(-33.9, 18.4)))
        val c = WidgetPrefs.load(ctx, id).city!!
        assertEquals(Cities.CUSTOM_KEY, c.key)
        assertEquals(-33.9, c.lat, 1e-9)
        assertEquals(18.4, c.lon, 1e-9)
    }

    @Test fun worldClockIsStored() {
        val id = newWidget()
        val base = WidgetPrefs.load(ctx, id)
        assertFalse("new widgets show the phone's time", base.placeTime)
        WidgetPrefs.save(ctx, id, base.copy(city = Cities.custom(-33.9, 18.4, "Cape", "Africa/Johannesburg"), placeTime = true))
        val cfg = WidgetPrefs.load(ctx, id)
        assertTrue(cfg.placeTime)
        assertEquals("Africa/Johannesburg", cfg.city!!.tz)
        WidgetPrefs.save(ctx, id, cfg.copy(city = null))
        assertFalse("without a place there is no place time", WidgetPrefs.load(ctx, id).placeTime)
    }

    @Test fun placesKeepTheirZone() {
        val places = listOf(
            Cities.custom(64.15, -21.94, "Reykjavík, Iceland", "Atlantic/Reykjavik"),
            Cities.custom(52.52, 13.405, "Home"),
            Cities.custom(1.0, 2.0, "Tab\there", "Europe/Paris")
        )
        val back = WidgetPrefs.decodePlaces(WidgetPrefs.encodePlaces(places))
        assertEquals(listOf("Reykjavík, Iceland", "Home", "Tab here"), back.map { it.label })
        assertEquals(listOf("Atlantic/Reykjavik", "", "Europe/Paris"), back.map { it.tz })
    }

    @Test fun deletingWidgetRemovesPrefs() {
        val id = newWidget()
        WidgetPrefs.save(ctx, id, WidgetPrefs.load(ctx, id).copy(city = Cities.custom(1.0, 2.0, "x", "Europe/Paris"), placeTime = true))
        ClockWidgetProvider().onDeleted(ctx, intArrayOf(id))
        val keys = ctx.getSharedPreferences("widget_prefs", 0).all.keys.filter { it.endsWith("_$id") }
        assertEquals(emptyList<String>(), keys)
    }

    @Test fun lastWidgetRemovedCancelsAlarm() {
        newWidget()
        ClockWidgetProvider().onDisabled(ctx)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test fun paletteHasNoLowContrastColors() {
        DialColors.PALETTE.forEach {
            assertFalse(ClockMath.hexString(it), ClockMath.isLowContrast(it, DialColors.GRAY, DialColors.BLACK))
        }
        assertFalse(ClockMath.isLowContrast(DialColors.DEFAULT_ACCENT, DialColors.GRAY, DialColors.BLACK))
    }
}
