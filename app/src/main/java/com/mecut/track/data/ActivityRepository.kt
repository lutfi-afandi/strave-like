package com.mecut.track.data

import com.mecut.track.domain.ActivityStats
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.domain.StatsCalculator
import com.mecut.track.domain.TrackPoint
import kotlinx.coroutines.flow.Flow
import java.util.Locale

/** A stored activity together with its points and computed statistics. */
data class ActivityDetail(
    val activity: ActivityEntity,
    val type: ActivityType,
    val points: List<TrackPoint>,
    val stats: ActivityStats,
)

class ActivityRepository(private val dao: ActivityDao, private val settings: SettingsRepository) {

    fun observeHistory(): Flow<List<ActivityEntity>> = dao.observeFinished()

    suspend fun startActivity(type: ActivityType, startTime: Long): Long =
        dao.insert(ActivityEntity(type = type.name, title = Format.defaultTitle(type, startTime), startTime = startTime))

    suspend fun appendPoints(activityId: Long, points: List<TrackPoint>) {
        if (points.isNotEmpty()) dao.insertPoints(points.map { TrackPointEntity.from(activityId, it) })
    }

    /** Computes final stats. Returns false (and deletes it) when the activity is too short to keep. */
    suspend fun finishActivity(activityId: Long, endTime: Long): Boolean {
        val activity = dao.get(activityId) ?: return false
        val points = dao.points(activityId).map { it.toDomain() }
        val type = ActivityType.from(activity.type)
        val stats = StatsCalculator.compute(points, type, settings.current().weightKg, endTime - activity.startTime)
        if (points.size < 2 || stats.distanceM < 20.0) {
            dao.delete(activityId)
            return false
        }
        dao.update(
            activity.copy(
                endTime = endTime,
                distanceM = stats.distanceM,
                movingTimeMs = stats.movingTimeMs,
                elapsedTimeMs = stats.elapsedTimeMs,
                avgSpeedMps = stats.avgSpeedMps,
                maxSpeedMps = stats.maxSpeedMps,
                elevationGainM = stats.elevationGainM,
                calories = stats.calories,
                preview = encodePreview(points),
            )
        )
        return true
    }

    suspend fun detail(activityId: Long): ActivityDetail? {
        val activity = dao.get(activityId) ?: return null
        val points = dao.points(activityId).map { it.toDomain() }
        val type = ActivityType.from(activity.type)
        val stats = StatsCalculator.compute(points, type, settings.current().weightKg, activity.elapsedTimeMs)
        return ActivityDetail(activity, type, points, stats)
    }

    suspend fun rename(activityId: Long, title: String) {
        dao.get(activityId)?.let { dao.update(it.copy(title = title)) }
    }

    suspend fun delete(activityId: Long) = dao.delete(activityId)

    /** Salvages activities left unfinished when the process was killed mid-recording. */
    suspend fun recoverUnfinished() {
        for (id in dao.unfinishedIds()) {
            val end = dao.points(id).lastOrNull()?.time ?: (dao.get(id)?.startTime ?: 0L)
            finishActivity(id, end)
        }
    }

    companion object {
        fun encodePreview(points: List<TrackPoint>, max: Int = 80): String {
            if (points.isEmpty()) return ""
            val step = maxOf(1, points.size / max)
            return points.filterIndexed { i, _ -> i % step == 0 || i == points.lastIndex }
                .joinToString(";") { String.format(Locale.US, "%.5f,%.5f", it.lat, it.lon) }
        }

        fun decodePreview(preview: String): List<Pair<Double, Double>> =
            preview.split(';').mapNotNull { part ->
                val (a, b) = part.split(',').takeIf { it.size == 2 } ?: return@mapNotNull null
                val lat = a.toDoubleOrNull() ?: return@mapNotNull null
                val lon = b.toDoubleOrNull() ?: return@mapNotNull null
                lat to lon
            }
    }
}
