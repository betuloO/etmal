// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

/** Name and version of the app. The version comes from versionName in app/build.gradle.kts. */
object AppInfo {
    const val NAME = "Etmal"
    val VERSION: String = BuildConfig.VERSION_NAME
    const val SOURCE_URL = "https://github.com/betuloO/etmal"
}
