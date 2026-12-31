package com.mecut.jejak.tracking

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.mecut.jejak.domain.ActivityType
import com.mecut.jejak.domain.Format
import com.mecut.jejak.domain.StatsCalculator
import com.mecut.jejak.domain.TrackPoint
import java.util.Locale

/**
 * Writes recordings into `jejak.db`, the same file (and the same Room v1 schema) the Dart side reads
 * with sqflite. Both open their own connection; WAL lets a recording write while the UI reads.
 * All methods block: call them off the main thread.
 */
class RecordingStore(context: Context) : SQLiteOpenHelper(context, "jejak.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    // Same statements as lib/data/database.dart (and Room's exported schema). Whoever opens first creates.
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `activities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `startTime` INTEGER NOT NULL, `endTime` INTEGER NOT NULL, `distanceM` REAL NOT NULL, `movingTimeMs` INTEGER NOT NULL, `elapsedTimeMs` INTEGER NOT NULL, `avgSpeedMps` REAL NOT NULL, `maxSpeedMps` REAL NOT NULL, `elevationGainM` REAL NOT NULL, `calories` INTEGER NOT NULL, `preview` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `track_points` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activityId` INTEGER NOT NULL, `time` INTEGER NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL, `altitude` REAL, `speed` REAL, `accuracy` REAL NOT NULL, `segment` INTEGER NOT NULL, FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_points_activityId` ON `track_points` (`activityId`)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun start(type: ActivityType, startTime: Long): Long = writableDatabase.insertOrThrow("activities", null, ContentValues().apply {
        put("type", type.name)
        put("title", Format.defaultTitle(type, startTime))
        put("startTime", startTime)
        put("endTime", 0L)
        put("distanceM", 0.0)
        put("movingTimeMs", 0L)
        put("elapsedTimeMs", 0L)
        put("avgSpeedMps", 0.0)
        put("maxSpeedMps", 0.0)
        put("elevationGainM", 0.0)
        put("calories", 0)
        put("preview", "")
    })

    fun append(activityId: Long, points: List<TrackPoint>) {
        if (points.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (p in points) db.insertOrThrow("track_points", null, ContentValues().apply {
                put("activityId", activityId)
                put("time", p.time)
                put("lat", p.lat)
                put("lon", p.lon)
                put("altitude", p.altitude)
                put("speed", p.speed)
                put("accuracy", p.accuracy)
                put("segment", p.segment)
            })
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Computes final stats. Returns false (and deletes it) when the activity is too short to keep. */
    fun finish(activityId: Long, endTime: Long, weightKg: Double): Boolean {
        val db = writableDatabase
        val (type, startTime) = db.rawQuery("SELECT type, startTime FROM activities WHERE id = ?", arrayOf("$activityId")).use {
            if (!it.moveToFirst()) return false
            ActivityType.from(it.getString(0)) to it.getLong(1)
        }
        val points = points(activityId)
        val stats = StatsCalculator.compute(points, type, weightKg, endTime - startTime)
        // A treadmill without a step counter records time only; its distance is entered afterwards.
        val tooShort = if (type.hasRoute) stats.distanceM < 20.0 else stats.movingTimeMs < 30_000
        if (points.size < 2 || tooShort) {
            db.delete("activities", "id = ?", arrayOf("$activityId"))
            return false
        }
        db.update("activities", ContentValues().apply {
            put("endTime", endTime)
            put("distanceM", stats.distanceM)
            put("movingTimeMs", stats.movingTimeMs)
            put("elapsedTimeMs", stats.elapsedTimeMs)
            put("avgSpeedMps", stats.avgSpeedMps)
            put("maxSpeedMps", stats.maxSpeedMps)
            put("elevationGainM", stats.elevationGainM)
            put("calories", stats.calories)
            put("preview", if (type.hasRoute) encodePreview(points) else "") // treadmill: no route to draw
        }, "id = ?", arrayOf("$activityId"))
        return true
    }

    /** Salvages activities left unfinished when the process was killed mid-recording. Returns how many it touched. */
    fun recoverUnfinished(weightKg: Double): Int {
        val ids = readableDatabase.rawQuery("SELECT id, startTime FROM activities WHERE endTime = 0", null).use {
            buildList { while (it.moveToNext()) add(it.getLong(0) to it.getLong(1)) }
        }
        for ((id, startTime) in ids) {
            val end = readableDatabase.rawQuery("SELECT MAX(time) FROM track_points WHERE activityId = ?", arrayOf("$id")).use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else startTime
            }
            finish(id, end, weightKg)
        }
        return ids.size
    }

    private fun points(activityId: Long): List<TrackPoint> =
        readableDatabase.rawQuery(
            "SELECT time, lat, lon, altitude, speed, accuracy, segment FROM track_points WHERE activityId = ? ORDER BY time",
            arrayOf("$activityId"),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    TrackPoint(
                        time = c.getLong(0),
                        lat = c.getDouble(1),
                        lon = c.getDouble(2),
                        altitude = if (c.isNull(3)) null else c.getDouble(3),
                        speed = if (c.isNull(4)) null else c.getFloat(4),
                        accuracy = c.getFloat(5),
                        segment = c.getInt(6),
                    )
                )
            }
        }

    companion object {
        /** Same format as the Kotlin app and lib/data/activity_repository.dart ("lat,lon;lat,lon"). */
        fun encodePreview(points: List<TrackPoint>, max: Int = 80): String {
            if (points.isEmpty()) return ""
            val step = maxOf(1, points.size / max)
            return points.filterIndexed { i, _ -> i % step == 0 || i == points.lastIndex }
                .joinToString(";") { String.format(Locale.US, "%.5f,%.5f", it.lat, it.lon) }
        }
    }
}
