package com.mecut.track

import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.ElevationGainCounter
import com.mecut.track.domain.Format
import com.mecut.track.domain.Geo
import com.mecut.track.domain.StatsCalculator
import com.mecut.track.domain.TrackPoint
import com.mecut.track.tracking.LocationFilter
import com.mecut.track.tracking.TrackingSession
import com.mecut.track.tracking.TrackingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    // ~11.1 m per 0.0001 degree of latitude.
    private fun line(n: Int, stepDeg: Double = 0.0001, secs: Long = 4, alt: (Int) -> Double? = { null }) =
        List(n) { TrackPoint(it * secs * 1000, -6.2 + it * stepDeg, 106.8, alt(it), null, 5f, 0) }

    @Test fun haversineOneDegreeLatitude() {
        assertEquals(111_195.0, Geo.distance(0.0, 0.0, 1.0, 0.0), 50.0)
    }

    @Test fun statsDistanceSplitsAndPace() {
        val pts = line(301) // 300 steps * ~11.12 m = ~3.34 km in 1200 s
        val s = StatsCalculator.compute(pts, ActivityType.RUN, 70.0, 0)
        assertEquals(3335.0, s.distanceM, 10.0)
        assertEquals(1_200_000L, s.movingTimeMs)
        assertEquals(4, s.splits.size) // 3 full km + remainder
        assertEquals(360.0, s.splits[0].paceSecPerKm, 3.0) // 1 km in ~6 min
        assertEquals("6:00", Format.pace(s.avgSpeedMps))
        assertEquals(s.avgSpeedMps, s.maxSpeedMps, 0.05)
    }

    @Test fun bestPaceIgnoresTimestampJitter() {
        // Steady pace, but fix times wobble by +-400 ms as on real devices and the emulator.
        val pts = line(200).mapIndexed { i, p -> p.copy(time = p.time + if (i % 2 == 0) 400 else -400) }
        val s = StatsCalculator.compute(pts, ActivityType.RUN, 70.0, 0)
        assertEquals(s.avgSpeedMps, s.maxSpeedMps, s.avgSpeedMps * 0.1)
    }

    @Test fun pauseGapAddsNoDistance() {
        val a = line(10)
        val b = line(10).map { it.copy(time = it.time + 100_000, lat = it.lat + 0.01, segment = 1) }
        val s = StatsCalculator.compute(a + b, ActivityType.RUN, 70.0, 0)
        assertEquals(2 * 9 * 11.12, s.distanceM, 2.0)
    }

    @Test fun elevationIgnoresNoise() {
        val c = ElevationGainCounter(3.0)
        listOf(10.0, 11.0, 10.0, 12.0, 10.5, 11.5, 20.0, 19.0, 25.0).forEach(c::add)
        assertEquals(16.0, c.gain, 0.01) // 10->20 and 19->25
    }

    @Test fun filterRejectsBadFixes() {
        val f = LocationFilter(ActivityType.RUN)
        val p = TrackPoint(0, -6.2, 106.8, null, null, 5f, 0)
        assertEquals(LocationFilter.Result.POOR_ACCURACY, f.check(p, p.copy(time = 1000, accuracy = 80f)))
        assertEquals(LocationFilter.Result.STALE, f.check(p, p.copy(time = 0)))
        assertEquals(LocationFilter.Result.JUMP, f.check(p, p.copy(time = 1000, lat = -6.19))) // 1.1 km in 1 s
        assertEquals(LocationFilter.Result.ACCEPT, f.check(p, p.copy(time = 1000, lat = -6.20003)))
    }

    @Test fun sessionAutoPausesAndResumes() {
        val s = TrackingSession(ActivityType.RUN, 1, 0, autoPause = true, autoPauseDelayMs = 6000)
        var t = 0L
        var lat = -6.2
        fun fix(moveDeg: Double) { lat += moveDeg; t += 1000; s.onLocation(TrackPoint(t, lat, 106.8, null, null, 5f, 0), t); s.tick(t) }
        repeat(5) { fix(0.00003) }            // ~3.3 m/s running
        assertEquals(TrackingStatus.RECORDING, s.status)
        repeat(12) { fix(0.0) }               // standing still
        assertEquals(TrackingStatus.AUTO_PAUSED, s.status)
        val frozen = s.snapshot().distanceM
        fix(0.00003); fix(0.00003)            // needs ~2 s of movement to resume
        assertEquals(TrackingStatus.RECORDING, s.status)
        assertEquals(frozen, s.snapshot().distanceM, 0.001) // first point of new segment adds nothing
        fix(0.00003)
        assertTrue(s.snapshot().distanceM > frozen)
        assertTrue(s.snapshot().points.last().segment == 1)
    }

    @Test fun nearZeroReportedSpeedDoesNotAutoPause() {
        // The emulator (and some phones) report speed ~0 while the position moves.
        val s = TrackingSession(ActivityType.RUN, 1, 0, autoPause = true, autoPauseDelayMs = 6000)
        var t = 0L
        var lat = -6.2
        repeat(20) { lat += 0.00003; t += 1000; s.onLocation(TrackPoint(t, lat, 106.8, null, 0.000005f, 5f, 0), t); s.tick(t) }
        assertEquals(TrackingStatus.RECORDING, s.status)
        assertEquals(3.3, s.snapshot().currentSpeedMps, 0.2)
    }

    @Test fun manualPauseIgnoresFixes() {
        val s = TrackingSession(ActivityType.WALK, 1, 0, autoPause = false)
        s.pause(1000)
        assertNull(s.onLocation(TrackPoint(2000, -6.2, 106.8, null, null, 5f, 0), 2000))
    }
}

class WeekCalcTest {
    private val zone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
    private fun at(y: Int, m: Int, d: Int, h: Int = 7) = java.util.Calendar.getInstance(zone).apply {
        clear(); set(y, m - 1, d, h, 0)
    }.timeInMillis

    @Test fun weekStartsMondayAndCountsStreak() {
        val now = at(2026, 12, 10, 20) // Thursday evening
        val items = listOf(
            com.mecut.track.domain.ActivityBrief(at(2026, 12, 7), 5000.0, 1_800_000, 300),  // Mon
            com.mecut.track.domain.ActivityBrief(at(2026, 12, 9), 3000.0, 1_000_000, 200),  // Wed
            com.mecut.track.domain.ActivityBrief(at(2026, 12, 10), 2000.0, 700_000, 100),   // Thu
            com.mecut.track.domain.ActivityBrief(at(2026, 12, 6), 9000.0, 3_000_000, 500),  // previous Sunday
        )
        val w = com.mecut.track.domain.WeekCalc.summarize(items, now, zone)
        assertEquals(listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"), w.days.map { it.label })
        assertEquals(7, w.days[0].dayOfMonth)
        assertTrue(w.days[3].isToday)
        assertTrue(w.days[4].isFuture)
        assertEquals(10_000.0, w.distanceM, 0.1)
        assertEquals(3, w.count)
        assertEquals(2, w.streakDays) // Wed + Thu
    }

    @Test fun streakSurvivesUntilEndOfToday() {
        val now = at(2026, 12, 10, 9)
        val items = listOf(com.mecut.track.domain.ActivityBrief(at(2026, 12, 9), 1000.0, 1, 1),
            com.mecut.track.domain.ActivityBrief(at(2026, 12, 8), 1000.0, 1, 1))
        assertEquals(2, com.mecut.track.domain.WeekCalc.summarize(items, now, zone).streakDays)
    }
}
