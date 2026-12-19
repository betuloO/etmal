// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Store texts in fastlane/metadata/android (read by app stores such as IzzyOnDroid): every language has a
 * changelog for the current versionCode, and the texts stay within the usual length limits.
 */
class FastlaneMetadataTest {
    // unit tests run in the app module folder
    private val root = File("../fastlane/metadata/android").takeIf { it.isDirectory } ?: File("fastlane/metadata/android")
    private val locales = listOf("en-US", "de-DE")

    private fun text(locale: String, name: String) = File(root, "$locale/$name").readText(Charsets.UTF_8).trim()

    @Test fun everyLanguageHasAChangelogForThisVersion() {
        for (locale in locales) {
            val file = File(root, "$locale/changelogs/${BuildConfig.VERSION_CODE}.txt")
            assertTrue("missing ${file.path}: add the changes of this version", file.isFile)
            assertTrue("${file.path} is longer than 500 characters", file.readText(Charsets.UTF_8).trim().length in 1..500)
        }
    }

    @Test fun textsFitTheStoreLimits() {
        for (locale in locales) {
            assertTrue(text(locale, "title.txt").length in 1..30)
            assertTrue(text(locale, "short_description.txt").length in 1..80)
            assertTrue(text(locale, "full_description.txt").length in 1..4000)
        }
        assertTrue(File(root, "en-US/images/icon.png").isFile)
        assertTrue(File(root, "en-US/images/phoneScreenshots/1.png").isFile)
    }
}
