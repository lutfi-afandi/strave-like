package com.mecut.track.domain

import java.util.Calendar
import java.util.TimeZone

/** The minimum an activity needs for weekly and streak summaries. */
data class ActivityBrief(val startTime: Long, val distanceM: Double, val movingTimeMs: Long, val calories: Int)

data class DayStat(
    val label: String,        // "Sen"
    val dayOfMonth: Int,
    val distanceM: Double,
    val isToday: Boolean,
    val isFuture: Boolean,
)

data class WeekSummary(
    val days: List<DayStat>,  // Monday..Sunday
    val distanceM: Double,
    val movingTimeMs: Long,
    val calories: Int,
    val count: Int,
    val streakDays: Int,      // consecutive days with activity, ending today or yesterday
)

object WeekCalc {
    private val labels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

    fun summarize(items: List<ActivityBrief>, now: Long, zone: TimeZone = TimeZone.getDefault()): WeekSummary {
        val cal = Calendar.getInstance(zone).apply { firstDayOfWeek = Calendar.MONDAY; timeInMillis = now }
        val todayKey = dayKey(cal)
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        if (cal.timeInMillis > now) cal.add(Calendar.DAY_OF_MONTH, -7)
        startOfDay(cal)
        val weekStart = cal.timeInMillis

        val perDay = items.groupBy { dayKey(Calendar.getInstance(zone).apply { timeInMillis = it.startTime }) }
        val days = (0 until 7).map { i ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
            val key = dayKey(c)
            DayStat(
                label = labels[i],
                dayOfMonth = c.get(Calendar.DAY_OF_MONTH),
                distanceM = perDay[key].orEmpty().sumOf { it.distanceM },
                isToday = key == todayKey,
                isFuture = key > todayKey,
            )
        }
        val week = items.filter { it.startTime >= weekStart && it.startTime <= now }
        return WeekSummary(
            days = days,
            distanceM = week.sumOf { it.distanceM },
            movingTimeMs = week.sumOf { it.movingTimeMs },
            calories = week.sumOf { it.calories },
            count = week.size,
            streakDays = streak(perDay.keys, now, zone),
        )
    }

    private fun streak(activeDays: Set<Int>, now: Long, zone: TimeZone): Int {
        val c = Calendar.getInstance(zone).apply { timeInMillis = now }
        // A streak survives until the end of today even if today has no activity yet.
        if (dayKey(c) !in activeDays) c.add(Calendar.DAY_OF_MONTH, -1)
        var n = 0
        while (dayKey(c) in activeDays) { n++; c.add(Calendar.DAY_OF_MONTH, -1) }
        return n
    }

    private fun dayKey(c: Calendar) = c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)

    private fun startOfDay(c: Calendar) {
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    }

    /** "Selamat pagi" etc. for the dashboard greeting. */
    fun greeting(now: Long, zone: TimeZone = TimeZone.getDefault()): String =
        when (Calendar.getInstance(zone).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }
}
