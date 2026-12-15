// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.widget.RadioButton
import android.widget.RadioGroup
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** In-app language choice: handed to the system on Android 13+, stored and applied by the app before. */
@RunWith(RobolectricTestRunner::class)
class AppLanguageTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun android13UsesSystemPerAppLanguage() {
        assertEquals("", AppLanguage.current(ctx))
        AppLanguage.set(ctx, "de")
        assertEquals("de", AppLanguage.current(ctx))
        AppLanguage.set(ctx, "")
        assertEquals("", AppLanguage.current(ctx))
    }

    @Test @Config(sdk = [30])
    fun olderAndroidStoresChoiceAndWrapsContext() {
        assertEquals("Done", AppLanguage.wrap(ctx).getString(R.string.done))
        AppLanguage.set(ctx, "de")
        assertEquals("de", AppLanguage.current(ctx))
        val de = AppLanguage.wrap(ctx)
        assertEquals("Fertig", de.getString(R.string.done))
        assertEquals("de", AppLanguage.locale(de).language)
        AppLanguage.set(ctx, "")
        assertEquals("Done", AppLanguage.wrap(ctx).getString(R.string.done))
    }

    @Test @Config(sdk = [30])
    fun olderAndroidStartPageFollowsChoice() {
        AppLanguage.set(ctx, "de")
        val activity = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        val group = find(activity.window.decorView, RadioGroup::class.java)!!
        val labels = (0 until group.childCount).map { (group.getChildAt(it) as RadioButton).text.toString() }
        assertEquals(listOf("Systemsprache", "English", "Deutsch"), labels)
        assertTrue((group.getChildAt(2) as RadioButton).isChecked)
    }

    private fun dayMonth() = android.text.format.DateFormat.getBestDateTimePattern(AppLanguage.dateLocale(ctx), "ddMM")

    @Test @Config(qualifiers = "en-rGB")
    fun dateFollowsRegionUk() = assertEquals("dd/MM", dayMonth())

    @Test @Config(qualifiers = "en-rUS")
    fun dateFollowsRegionUs() = assertEquals("MM/dd", dayMonth())

    @Test @Config(qualifiers = "de-rDE")
    fun dateStaysGermanWhenAppIsEnglish() {
        AppLanguage.set(ctx, "en")
        assertEquals("dd.MM.", dayMonth())
    }

    private fun <T : View> find(v: View, cls: Class<T>): T? {
        if (cls.isInstance(v)) return cls.cast(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), cls)?.let { return it }
        return null
    }
}
