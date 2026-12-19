// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import java.text.Collator

/** An app with a launcher icon, offered as a tap zone target. */
internal class LauncherApp(val label: String, val pkg: String)

/**
 * Selection for one tap zone of the settings page (upper or lower half of the widget):
 * the action and, for "App from list", the app.
 */
internal class TapZoneSection(
    context: Context,
    root: LinearLayout,
    title: TextView,
    current: TapTarget,
    private val apps: List<LauncherApp>,
    night: Boolean
) {
    private val actionSpinner = Spinner(context).apply {
        adapter = context.spinnerAdapter(TapAction.values().map { context.getString(it.labelRes) }, night)
        setSelection(current.action.ordinal)
    }
    private val appSpinner = Spinner(context).apply {
        adapter = context.spinnerAdapter(apps.map { it.label }, night)
        val index = apps.indexOfFirst { it.pkg == current.pkg }
        if (index >= 0) setSelection(index)
    }

    init {
        root.addView(title)
        root.addView(actionSpinner)
        root.addView(appSpinner)
        actionSpinner.onSelected { updateAppVisibility() }
        updateAppVisibility()
    }

    private fun updateAppVisibility() {
        val isApp = TapAction.values()[actionSpinner.selectedItemPosition] == TapAction.APP
        appSpinner.visibility = if (isApp) View.VISIBLE else View.GONE
    }

    /** The target as currently selected on the page. */
    fun target(): TapTarget {
        val action = TapAction.values()[actionSpinner.selectedItemPosition]
        val pkg = if (action == TapAction.APP) apps.getOrNull(appSpinner.selectedItemPosition)?.pkg ?: "" else ""
        return TapTarget(action, pkg)
    }

    companion object {
        /** Apps with a launcher icon, alphabetical; this app itself is left out. */
        @Suppress("DEPRECATION")
        fun loadApps(context: Context): List<LauncherApp> {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val collator = Collator.getInstance(AppLanguage.locale(context))
            return pm.queryIntentActivities(intent, 0)
                .map { LauncherApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                .filter { it.pkg != context.packageName }
                .distinctBy { it.pkg }
                .sortedWith(compareBy(collator) { it.label })
        }
    }
}
