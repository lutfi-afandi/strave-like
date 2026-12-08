package com.mecut.track.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {
    private val id = Locale.forLanguageTag("id-ID")

    fun distanceKm(meters: Double): String = String.format(Locale.US, "%.2f", meters / 1000.0)

    fun duration(ms: Long): String {
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    /** "5:43" min per km, or "--:--" when not moving. */
    fun pace(speedMps: Double): String {
        if (speedMps < 0.3) return "--:--"
        return paceFromSeconds(1000.0 / speedMps)
    }

    fun paceFromSeconds(secPerKm: Double): String {
        if (secPerKm <= 0 || secPerKm.isInfinite() || secPerKm > 60 * 60) return "--:--"
        val total = Math.round(secPerKm)
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }

    fun speedKmh(speedMps: Double): String = String.format(Locale.US, "%.1f", speedMps * 3.6)

    /** Main speed figure for a sport plus its unit: pace for running/walking, km/h for cycling. */
    fun speedValue(type: ActivityType, speedMps: Double): Pair<String, String> =
        if (type.usesPace) pace(speedMps) to "/km" else speedKmh(speedMps) to "km/j"

    fun elevation(m: Double): String = "${m.toInt()} m"

    fun date(epochMs: Long): String =
        SimpleDateFormat("EEEE, d MMM yyyy · HH:mm", id).format(Date(epochMs))

    fun shortDate(epochMs: Long): String =
        SimpleDateFormat("d MMM yyyy", id).format(Date(epochMs))

    fun defaultTitle(type: ActivityType, epochMs: Long): String {
        val hour = SimpleDateFormat("H", Locale.US).format(Date(epochMs)).toInt()
        val part = when (hour) {
            in 4..10 -> "Pagi"
            in 11..14 -> "Siang"
            in 15..17 -> "Sore"
            else -> "Malam"
        }
        return "${type.label} $part"
    }
}
