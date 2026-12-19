// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.os.Looper
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.GraphicsMode

/** Settings page: save, cancel, input checks, rotation, preview. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ConfigActivityTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private val mgr get() = AppWidgetManager.getInstance(ctx)

    private fun newWidget(): Int = shadowOf(mgr).createWidget(ClockWidgetProvider::class.java, R.layout.widget_clock)

    private fun start(id: Int): ActivityController<ConfigActivity> =
        Robolectric.buildActivity(ConfigActivity::class.java,
            Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)).setup()

    private fun <T : View> all(v: View, cls: Class<T>): List<T> {
        val r = mutableListOf<T>()
        if (cls.isInstance(v)) r += cls.cast(v)!!
        if (v is ViewGroup) for (i in 0 until v.childCount) r += all(v.getChildAt(i), cls)
        return r
    }

    private fun ActivityController<ConfigActivity>.root() = get().window.decorView
    private fun ActivityController<ConfigActivity>.citySpinner() = all(root(), Spinner::class.java)[0]
    /** Index of a city in the spinner by its displayed name (the list is sorted per language). */
    private fun ActivityController<ConfigActivity>.cityIndex(name: String): Int {
        val a = citySpinner().adapter
        return (0 until a.count).first { a.getItem(it) == name }
    }
    private fun ActivityController<ConfigActivity>.button(text: String) =
        all(root(), Button::class.java).first { it.text == text }
    private fun ActivityController<ConfigActivity>.hexEdit() =
        all(root(), EditText::class.java).first { it.hint == "#2EC46B" }

    @Test fun withoutWidgetIdClosesImmediately() {
        val c = Robolectric.buildActivity(ConfigActivity::class.java, Intent()).setup()
        assertTrue(c.get().isFinishing)
    }

    @Test fun doneSavesAndReturnsOk() {
        val id = newWidget()
        val c = start(id)
        c.citySpinner().setSelection(c.cityIndex("Hamburg"))
        c.button("Done").performClick()
        assertEquals(Activity.RESULT_OK, shadowOf(c.get()).resultCode)
        assertEquals("hamburg", WidgetPrefs.load(ctx, id).city?.key)
    }

    @Test fun cancelSavesNothing() {
        val id = newWidget()
        val c = start(id)
        c.citySpinner().setSelection(c.cityIndex("Hamburg"))
        c.hexEdit().setText("#123456")
        c.hexEdit().onFocusChangeListener.onFocusChange(c.hexEdit(), false)   // would remember a custom color
        c.button("Cancel").performClick()
        assertTrue(c.get().isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(c.get()).resultCode)
        assertEquals(WidgetPrefs.defaultCity(), WidgetPrefs.load(ctx, id).city)
        assertEquals(emptyList<Int>(), WidgetPrefs.customColors(ctx))
    }

    @Test fun customColorIsSavedOnDone() {
        val id = newWidget()
        val c = start(id)
        c.hexEdit().setText("#123456")
        c.button("Done").performClick()
        assertEquals(listOf(0xFF123456.toInt()), WidgetPrefs.customColors(ctx))
        assertEquals(0xFF123456.toInt(), WidgetPrefs.load(ctx, id).accent)
    }

    @Test fun invalidCoordinatesBlockDone() {
        val c = start(newWidget())
        c.citySpinner().setSelection(c.cityIndex("Custom coordinates"))
        val coord = all(c.root(), EditText::class.java)[0]
        coord.setText("48,858370, 2,294481")                // a decimal comma is ambiguous
        c.button("Done").performClick()
        assertFalse(c.get().isFinishing)
        assertNotNull(coord.error)
    }

    @Test fun rotationKeepsUnsavedChanges() {
        val c = start(newWidget())
        val hamburg = c.cityIndex("Hamburg")
        c.citySpinner().setSelection(hamburg)
        val landscape = Configuration(c.get().resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
        }
        c.configurationChange(landscape)
        assertEquals(hamburg, c.citySpinner().selectedItemPosition)
    }

    /** Screenshot of the settings page to app/build/renders/settings.png (for a look at the layout). */
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun screenshot() {
        val c = start(newWidget())
        val v = c.root()
        val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        val out = java.io.File(System.getProperty("render.out") ?: "build/renders").apply { mkdirs() }
        java.io.File(out, "settings.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(v.width > 0 && v.height > 0)
    }

    @Test @org.robolectric.annotation.Config(qualifiers = "de")
    fun germanUi() {
        val id = newWidget()
        val c = start(id)
        c.citySpinner().setSelection(c.cityIndex("München"))
        c.button("Fertig").performClick()
        assertEquals("munich", WidgetPrefs.load(ctx, id).city?.key)
    }

    /** Android rebuilds the page on a language change (and after a process restart): unsaved input must survive. */
    @Test fun recreationKeepsUnsavedInput() {
        val id = newWidget()
        val c = start(id)
        val hamburg = c.cityIndex("Hamburg")
        c.citySpinner().setSelection(hamburg)
        c.hexEdit().setText("#123456")
        c.recreate()
        assertEquals(hamburg, c.citySpinner().selectedItemPosition)
        assertEquals("#123456", c.hexEdit().text.toString())
        assertEquals("nothing saved before Done", WidgetPrefs.defaultCity(), WidgetPrefs.load(ctx, id).city)
        c.button("Done").performClick()
        assertEquals("hamburg", WidgetPrefs.load(ctx, id).city?.key)
    }

    private fun ActivityController<ConfigActivity>.enterCustomPlace(name: String, coords: String) {
        citySpinner().setSelection(cityIndex("Custom coordinates"))
        val edits = all(root(), EditText::class.java)
        edits[0].setText(coords)   // coordinates
        edits[1].setText(name)     // name
    }

    @Test fun namedCustomPlaceIsKeptInTheList() {
        val first = newWidget()
        start(first).apply { enterCustomPlace("Home", "48.1, 11.5"); button("Done").performClick() }
        assertEquals("Home", WidgetPrefs.load(ctx, first).city?.label)
        assertEquals(listOf("Home"), WidgetPrefs.places(ctx).map { it.label })
        // the next widget offers it right after "Off", and the first widget shows it selected
        assertEquals(1, start(newWidget()).cityIndex("Home"))
        assertEquals(1, start(first).citySpinner().selectedItemPosition)
    }

    @Test fun customPlaceWithoutNameIsNotListed() {
        val id = newWidget()
        start(id).apply { enterCustomPlace("", "48.1, 11.5"); button("Done").performClick() }
        assertEquals(48.1, WidgetPrefs.load(ctx, id).city!!.lat, 1e-9)
        assertEquals(emptyList<City>(), WidgetPrefs.places(ctx))
    }

    @Test fun removingAPlaceKeepsTheWidgetsCoordinates() {
        val id = newWidget()
        start(id).apply { enterCustomPlace("Home", "48.1, 11.5"); button("Done").performClick() }
        val c = start(id)
        c.button("Remove “Home” from the list").performClick()
        assertEquals(c.cityIndex("Custom coordinates"), c.citySpinner().selectedItemPosition)
        c.button("Done").performClick()
        assertEquals(emptyList<City>(), WidgetPrefs.places(ctx))
        val city = WidgetPrefs.load(ctx, id).city!!
        assertEquals(48.1, city.lat, 1e-9)
        assertEquals(11.5, city.lon, 1e-9)
    }

    @Test fun removingIsUndoneByCancel() {
        val id = newWidget()
        start(id).apply { enterCustomPlace("Home", "48.1, 11.5"); button("Done").performClick() }
        start(id).apply { button("Remove “Home” from the list").performClick(); button("Cancel").performClick() }
        assertEquals(listOf("Home"), WidgetPrefs.places(ctx).map { it.label })
    }

    private fun ActivityController<ConfigActivity>.placeTimeBox() =
        all(root(), CheckBox::class.java).first { it.text == "Show the time of this place" }
    private fun ActivityController<ConfigActivity>.zoneSpinner() =
        all(root(), Spinner::class.java).first { it.adapter.count > 200 }
    private fun ActivityController<ConfigActivity>.selectedZoneLabel() = zoneSpinner().selectedItem as String
    private fun ActivityController<ConfigActivity>.selectZone(id: String) {
        val a = zoneSpinner().adapter
        zoneSpinner().setSelection((0 until a.count).first { (a.getItem(it) as String).endsWith("· " + id.replace('_', ' ')) })
    }
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun placeTimeIsOfferedOnlyWithAPlace() {
        val c = start(newWidget())
        c.citySpinner().setSelection(0)   // Off
        idle()
        assertEquals(View.GONE, c.placeTimeBox().visibility)
        c.citySpinner().setSelection(c.cityIndex("Chicago"))
        idle()
        assertEquals(View.VISIBLE, c.placeTimeBox().visibility)
        assertFalse("off by default", c.placeTimeBox().isChecked)
        c.placeTimeBox().isChecked = true
        assertEquals("a city brings its own zone", View.GONE, c.zoneSpinner().visibility)
    }

    @Test fun worldClockForACityIsSaved() {
        val id = newWidget()
        val c = start(id)
        c.citySpinner().setSelection(c.cityIndex("Chicago"))
        idle()
        c.placeTimeBox().isChecked = true
        c.button("Done").performClick()
        val cfg = WidgetPrefs.load(ctx, id)
        assertEquals("chicago", cfg.city?.key)
        assertTrue(cfg.placeTime)
        assertTrue("opening again shows it checked", start(id).placeTimeBox().isChecked)
    }

    @Test fun customCoordinatesSuggestTheZoneOfTheNearestCity() {
        val id = newWidget()
        val c = start(id)
        c.enterCustomPlace("Lake", "41.9, -87.7")
        idle()
        c.placeTimeBox().isChecked = true
        assertEquals(View.VISIBLE, c.zoneSpinner().visibility)
        assertTrue(c.selectedZoneLabel(), c.selectedZoneLabel().endsWith("· America/Chicago"))
        c.button("Done").performClick()
        assertEquals("America/Chicago", WidgetPrefs.load(ctx, id).city?.tz)
        assertEquals(listOf("America/Chicago"), WidgetPrefs.places(ctx).map { it.tz })
    }

    @Test fun aChosenZoneIsKeptWhenTheCoordinatesChange() {
        val id = newWidget()
        val c = start(id)
        c.enterCustomPlace("Somewhere", "41.9, -87.7")
        idle()
        c.placeTimeBox().isChecked = true
        c.selectZone("Atlantic/Reykjavik")
        all(c.root(), EditText::class.java)[0].setText("35.0, 139.0")   // near Tokyo
        idle()
        assertTrue(c.selectedZoneLabel(), c.selectedZoneLabel().endsWith("· Atlantic/Reykjavik"))
        c.button("Done").performClick()
        assertEquals("Atlantic/Reykjavik", WidgetPrefs.load(ctx, id).city?.tz)
        // a saved place brings its zone along
        val other = start(newWidget())
        other.citySpinner().setSelection(other.cityIndex("Somewhere"))
        idle()
        other.placeTimeBox().isChecked = true
        assertTrue(other.selectedZoneLabel(), other.selectedZoneLabel().endsWith("· Atlantic/Reykjavik"))
    }

    @Test fun suggestionFollowsTheCoordinatesUntilAZoneIsChosen() {
        val c = start(newWidget())
        c.enterCustomPlace("", "41.9, -87.7")
        idle()
        all(c.root(), EditText::class.java)[0].setText("35.0, 139.0")
        idle()
        assertTrue(c.selectedZoneLabel(), c.selectedZoneLabel().endsWith("· Asia/Tokyo"))
    }

    @Test fun languageChoiceIsOnThePage() {
        val c = start(newWidget())
        val spinners = all(c.root(), Spinner::class.java)
        assertTrue(spinners.any { s -> (0 until s.adapter.count).map { s.adapter.getItem(it) } == listOf("System default", "English", "Deutsch") })
    }

    @Test fun previewIsDrawn() {
        val c = start(newWidget())
        val preview = all(c.root(), ImageView::class.java).first { it.contentDescription == "Widget preview" }
        assertNotNull(preview.drawable)
        val magnifier = all(c.root(), ImageView::class.java).first { it.contentDescription == "Magnifier: area around 12" }
        assertNotNull(magnifier.drawable)
    }
}
