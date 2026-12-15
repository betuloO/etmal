// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/**
 * Start page behind the launcher icon. Shows name, version and the time of the last widget update
 * (from before opening, so you can see whether updating had stopped). Opening redraws all widgets
 * and reschedules the minute alarm, so opening the app revives a stalled widget.
 * Having a launcher entry also makes the app selectable in the battery exception lists.
 */
class StartActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var exactStatus: TextView
    private lateinit var exactButton: Button
    private var tickBeforeOpen = ""

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tickBeforeOpen = WidgetPrefs.lastTickText(this)
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
        }
        root.addView(TextView(this).apply {
            text = AppInfo.NAME
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.version, AppInfo.VERSION)
            textSize = 14f
            alpha = 0.7f
        })
        // Language first: whoever opens the app in a language they cannot read finds it right away
        root.addView(TextView(this).apply {
            text = getString(R.string.language)
            textSize = 16f
            setPadding(0, dp(20), 0, 0)
        })
        root.addView(languageChoice())
        root.addView(TextView(this).apply {
            text = getString(R.string.about_text)
            textSize = 16f
            setPadding(0, dp(20), 0, 0)
        })
        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(24), 0, 0)
        }
        root.addView(status)
        exactStatus = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(16), 0, 0)
        }
        root.addView(exactStatus)
        exactButton = Button(this).apply {
            text = getString(R.string.exact_button)
            setOnClickListener {
                ClockWidgetProvider.exactAlarmSettingsIntent(this@StartActivity)?.let { startActivity(it) }
            }
        }
        root.addView(exactButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = getString(R.string.start_battery_button)
            setOnClickListener {
                startActivity(
                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                )
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(16)
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.start_battery_help)
            textSize = 13f
            alpha = 0.7f
            setPadding(0, dp(8), 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    /** Language choice: system default, English, Deutsch. Choosing redraws the page and, via onResume, the widgets. */
    private fun languageChoice(): RadioGroup {
        val group = RadioGroup(this)
        val current = AppLanguage.current(this)
        AppLanguage.TAGS.forEachIndexed { i, tag ->
            group.addView(RadioButton(this).apply {
                id = View.generateViewId()
                text = AppLanguage.label(this@StartActivity, tag)
                textSize = 16f
                buttonTintList = checkTint()
                isChecked = tag == current || (i == 0 && current !in AppLanguage.TAGS)
                setOnClickListener {
                    if (tag != AppLanguage.current(this@StartActivity)) {
                        AppLanguage.set(this@StartActivity, tag)
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recreate()
                    }
                }
            })
        }
        return group
    }

    override fun onResume() {
        super.onResume()
        refreshExactStatus()
        refreshWidgets()
    }

    /** Shows whether the minute tick is exact; the button only appears when the permission is missing. */
    private fun refreshExactStatus() {
        val exact = ClockWidgetProvider.canExact(this)
        exactStatus.text = getString(if (exact) R.string.exact_ok else R.string.exact_missing)
        exactButton.visibility = if (exact) View.GONE else View.VISIBLE
    }

    private fun refreshWidgets() {
        val mgr = AppWidgetManager.getInstance(this)
        val ids = mgr.getAppWidgetIds(ComponentName(this, ClockWidgetProvider::class.java))
        if (ids.isEmpty()) {
            status.text = getString(R.string.start_no_widget)
            return
        }
        ClockWidgetProvider.scheduleNext(this)
        ids.forEach { ClockWidgetProvider.safeUpdate(this, mgr, it) }
        status.text = getString(R.string.start_status, ids.size, tickBeforeOpen)
    }
}
