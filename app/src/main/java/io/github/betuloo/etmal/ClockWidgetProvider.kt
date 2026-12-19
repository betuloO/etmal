// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) = scheduleNext(context)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(tickIntent(context))
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        scheduleNext(context)   // first: a drawing error must never break the alarm chain
        ids.forEach { safeUpdate(context, mgr, it) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { WidgetPrefs.delete(context, it) }
    }

    // the user resized the widget
    override fun onAppWidgetOptionsChanged(context: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle) {
        scheduleNext(context)
        safeUpdate(context, mgr, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, ACTION_EXACT_PERMISSION_CHANGED -> {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
                if (ids.isEmpty()) return
                scheduleNext(context)   // schedule first, then draw
                ids.forEach { safeUpdate(context, mgr, it) }
            }
        }
    }

    companion object {
        const val ACTION_TICK = "io.github.betuloo.etmal.TICK"
        /** Sent when the user grants "Alarms & reminders" (AlarmManager constant, only available from API 31). */
        private const val ACTION_EXACT_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        /** Window of the inexact fallback alarm. From Android 12 the system stretches it to at least 10 minutes. */
        private const val FALLBACK_WINDOW_MS = 20_000L

        /** One failing widget must not block the others or the next scheduling. */
        fun safeUpdate(context: Context, mgr: AppWidgetManager, id: Int) {
            try {
                update(context, mgr, id)
            } catch (e: Exception) {
                // the next tick tries again
            }
        }

        /** Side length of the dial in dp (see ClockMath.dialSizeDp). */
        fun dialSizeDp(mgr: AppWidgetManager, id: Int): Float {
            val o = mgr.getAppWidgetOptions(id)
            return ClockMath.dialSizeDp(
                o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 110),
                o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110)
            )
        }

        /**
         * Draws the widget with settings cfg at the current time (also used for the preview on the settings page).
         * magnifier = true: only the magnified area around 12 at the sample time (preview magnifier, see ClockRenderer.MAGNIFIER_AREA).
         */
        fun renderNow(
            context: Context, sizePx: Int, sizeDp: Float, cfg: WidgetConfig, magnifier: Boolean = false
        ): android.graphics.Bitmap {
            // local system time incl. time zone and DST; the magnifier always shows the sample time
            val minute = if (magnifier) ClockRenderer.MAGNIFIER_MINUTE else ClockMath.minuteOfDay(LocalTime.now())
            val today = LocalDate.now()
            // time zone offset at noon of the day (DST included): sun times in wall clock time
            val offset = ZoneId.systemDefault().rules.getOffset(today.atTime(12, 0)).totalSeconds / 60
            val sun = cfg.city?.let { SunMath.sunTimes(it.lat, it.lon, today, offset) }
            val detail = if (magnifier) ClockRenderer.MAGNIFIER_AREA else null
            return ClockRenderer.render(context, sizePx, sizeDp, minute, today, sun, cfg, detail)
        }

        fun update(appContext: Context, mgr: AppWidgetManager, id: Int) {
            val context = AppLanguage.wrap(appContext)   // resources in the app's language
            val dp = dialSizeDp(mgr, id)
            // limit the bitmap size: widget images travel through the binder (memory limit).
            val px = (dp * context.resources.displayMetrics.density).toInt().coerceIn(120, 720)
            val cfg = WidgetPrefs.load(context, id)

            val views = RemoteViews(context.packageName, R.layout.widget_clock)
            views.setImageViewBitmap(R.id.clock_image, renderNow(context, px, dp, cfg))
            setTap(context, views, R.id.tap_top, id * 2, cfg.tapTop)
            setTap(context, views, R.id.tap_bottom, id * 2 + 1, cfg.tapBottom)
            mgr.updateAppWidget(id, views)
            WidgetPrefs.markTick(context)
        }

        /**
         * Assigns a tap zone its target. For "Nothing" or an app that cannot be found, an earlier target is
         * removed explicitly: the launcher applies updates to the existing layout, so an old click handler
         * would otherwise stay.
         */
        private fun setTap(context: Context, views: RemoteViews, viewId: Int, requestCode: Int, target: TapTarget) {
            val intent = when (target.action) {
                TapAction.NOTHING -> null
                TapAction.CLOCK -> appHandling(context, Intent(AlarmClock.ACTION_SHOW_ALARMS), Intent(AlarmClock.ACTION_SET_ALARM))
                TapAction.CALENDAR -> appHandling(
                    context,
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://com.android.calendar/time"))
                )
                TapAction.APP ->
                    if (target.pkg.isEmpty()) null else context.packageManager.getLaunchIntentForPackage(target.pkg)
            }
            val pending = intent?.let {
                PendingIntent.getActivity(
                    context, requestCode, it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            views.setOnClickPendingIntent(viewId, pending)
        }

        /**
         * Start intent of the app that handles one of [probes] (the default app if one is set), e.g. the clock app.
         * The app is started like from the launcher. Asking it for a specific page (SHOW_ALARMS etc.) is not reliable:
         * some clock apps (Samsung) refuse that without an extra permission. Null if no such app exists.
         */
        @Suppress("DEPRECATION")
        private fun appHandling(context: Context, vararg probes: Intent): Intent? {
            val pm = context.packageManager
            for (probe in probes) {
                val default = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
                val pkg = default?.takeIf { it != "android" }   // "android" = the chooser, no default set
                    ?: pm.queryIntentActivities(probe, 0).firstOrNull()?.activityInfo?.packageName
                    ?: continue
                pm.getLaunchIntentForPackage(pkg)?.let { return it }
            }
            return null
        }

        /** May the app set exact alarms? Always up to Android 11, afterwards only with permission. */
        fun canExact(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

        /** The "Alarms & reminders" settings page of this app; null if no permission is needed (up to Android 11). */
        fun exactAlarmSettingsIntent(context: Context): Intent? =
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null
            else Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:" + context.packageName))

        /**
         * Alarm at the next full minute. Exact with the "Alarms & reminders" permission, otherwise inexact
         * (from Android 12 up to 10 minutes late). Type RTC: does not wake the device, no extra battery use;
         * while the screen is off the alarm fires at the next wake-up.
         */
        fun scheduleNext(context: Context) {
            val am = context.getSystemService(AlarmManager::class.java)
            val start = ClockMath.nextMinuteMillis(System.currentTimeMillis())
            val pi = tickIntent(context)
            if (canExact(context)) {
                try {
                    am.setExact(AlarmManager.RTC, start, pi)
                    return
                } catch (e: SecurityException) {
                    // permission just revoked: continue inexactly
                }
            }
            am.setWindow(AlarmManager.RTC, start, FALLBACK_WINDOW_MS, pi)
        }

        private fun tickIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
