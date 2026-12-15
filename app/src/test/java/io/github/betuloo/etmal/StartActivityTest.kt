// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.widget.ScrollView
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Start page in light and dark mode, written to app/build/renders/start_*.png (for a look at the layout). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StartActivityTest {
    private fun screenshot(name: String) {
        val activity = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        val scroll = activity.window.decorView.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as ScrollView
        val page = scroll.getChildAt(0)
        val b = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(if (name.contains("night")) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
        page.draw(c)
        val out = File(System.getProperty("render.out") ?: "build/renders").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(page.height > 0)
    }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun darkMode() = screenshot("start_night")

    @Test @Config(qualifiers = "w411dp-h891dp-notnight-xxhdpi")
    fun lightMode() = screenshot("start_light")
}
