// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import java.time.LocalDate
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

enum class SunState { NORMAL, POLAR_DAY, POLAR_NIGHT }

/**
 * Turning points of the light/dark transition in local time (minutes since midnight, 0 to below 1440).
 * In the morning the gradient runs from nauticalStart to sunrise, in the evening from sunset to nauticalEnd.
 * nauticalReached = false: the sun never sinks to -12°, so its lowest position serves as the edge.
 * state: on polar day/night the times are meaningless and the dial is fully light or dark.
 */
data class SunTimes(
    val nauticalStart: Double,
    val sunrise: Double,
    val sunset: Double,
    val nauticalEnd: Double,
    val nauticalReached: Boolean,
    val state: SunState = SunState.NORMAL
)

/** Sun position from the NOAA formulas, offline and without a library. Accurate to about one or two minutes up to about 72° latitude. */
object SunMath {
    private const val SUN_ALTITUDE = -0.833   // sunrise/sunset
    private const val NAUTICAL_ALTITUDE = -12.0

    private class Solar(val eq: Double, val dec: Double)
    private class Event(val rise: Double, val set: Double, val noon: Double)  // minutes UTC

    private fun mod(a: Double): Double = ((a % 1440.0) + 1440.0) % 1440.0

    private fun solar(doy: Int): Solar {
        val g = 2.0 * Math.PI / 365.0 * (doy - 1)
        val eq = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) -
            0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val dec = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        return Solar(eq, dec)
    }

    /** Cosine of the hour angle at the given sun altitude; outside -1..1 the event does not happen. */
    private fun cosHourAngle(lat: Double, dec: Double, altitude: Double): Double {
        val phi = Math.toRadians(lat)
        return (cos(Math.toRadians(90.0 - altitude)) - sin(phi) * sin(dec)) / (cos(phi) * cos(dec))
    }

    private fun event(lon: Double, s: Solar, c: Double): Event {
        val ha = Math.toDegrees(acos(c))
        return Event(720.0 - 4.0 * (lon + ha) - s.eq, 720.0 - 4.0 * (lon - ha) - s.eq, 720.0 - 4.0 * lon - s.eq)
    }

    /** utcOffsetMinutes: time zone offset of local time (including daylight saving time) on that day. */
    fun sunTimes(lat: Double, lon: Double, date: LocalDate, utcOffsetMinutes: Int): SunTimes {
        val s = solar(date.dayOfYear)
        val c = cosHourAngle(lat, s.dec, SUN_ALTITUDE)
        if (c > 1.0) return SunTimes(0.0, 0.0, 0.0, 0.0, false, SunState.POLAR_NIGHT)
        if (c < -1.0) return SunTimes(0.0, 0.0, 0.0, 0.0, false, SunState.POLAR_DAY)
        val sun = event(lon, s, c)
        val cn = cosHourAngle(lat, s.dec, NAUTICAL_ALTITUDE)
        val naut = if (cn in -1.0..1.0) event(lon, s, cn) else null
        val lowest = sun.noon + 720.0   // lowest sun position (solar midnight)
        val off = utcOffsetMinutes.toDouble()
        return SunTimes(
            mod((naut?.rise ?: lowest) + off),
            mod(sun.rise + off),
            mod(sun.set + off),
            mod((naut?.set ?: lowest) + off),
            naut != null
        )
    }

    /** Brightness from 0 (black) to 1 (gray) at local time minute (minutes since midnight). */
    fun brightness(minute: Double, t: SunTimes): Double {
        if (t.state == SunState.POLAR_DAY) return 1.0
        if (t.state == SunState.POLAR_NIGHT) return 0.0
        val rel = mod(minute - t.nauticalStart)
        val dawn = mod(t.sunrise - t.nauticalStart)
        val day = mod(t.sunset - t.sunrise)
        val dusk = mod(t.nauticalEnd - t.sunset)
        val v = when {
            rel < dawn -> rel / dawn
            rel < dawn + day -> 1.0
            rel < dawn + day + dusk -> 1.0 - (rel - dawn - day) / dusk
            else -> 0.0
        }
        return v * v * (3.0 - 2.0 * v)   // smoothstep
    }
}
