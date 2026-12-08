package com.mecut.track.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.mecut.track.domain.TrackPoint
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val startTime: Long,
    val endTime: Long = 0,
    val distanceM: Double = 0.0,
    val movingTimeMs: Long = 0,
    val elapsedTimeMs: Long = 0,
    val avgSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val elevationGainM: Double = 0.0,
    val calories: Int = 0,
    /** Small encoded preview of the route for list thumbnails ("lat,lon;lat,lon"). */
    val preview: String = "",
)

@Entity(
    tableName = "track_points",
    foreignKeys = [ForeignKey(
        entity = ActivityEntity::class,
        parentColumns = ["id"],
        childColumns = ["activityId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("activityId")],
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityId: Long,
    val time: Long,
    val lat: Double,
    val lon: Double,
    val altitude: Double?,
    val speed: Float?,
    val accuracy: Float,
    val segment: Int,
) {
    fun toDomain() = TrackPoint(time, lat, lon, altitude, speed, accuracy, segment)

    companion object {
        fun from(activityId: Long, p: TrackPoint) =
            TrackPointEntity(0, activityId, p.time, p.lat, p.lon, p.altitude, p.speed, p.accuracy, p.segment)
    }
}

@Dao
interface ActivityDao {
    @Insert suspend fun insert(activity: ActivityEntity): Long
    @Update suspend fun update(activity: ActivityEntity)
    @Query("DELETE FROM activities WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM activities WHERE id = :id") suspend fun get(id: Long): ActivityEntity?
    @Query("SELECT * FROM activities WHERE id = :id") fun observe(id: Long): Flow<ActivityEntity?>
    @Query("SELECT * FROM activities WHERE endTime > 0 ORDER BY startTime DESC") fun observeFinished(): Flow<List<ActivityEntity>>
    @Query("SELECT id FROM activities WHERE endTime = 0") suspend fun unfinishedIds(): List<Long>

    @Insert suspend fun insertPoints(points: List<TrackPointEntity>)
    @Query("SELECT * FROM track_points WHERE activityId = :activityId ORDER BY time") suspend fun points(activityId: Long): List<TrackPointEntity>
}

@Database(entities = [ActivityEntity::class, TrackPointEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "jejak.db").build()
    }
}
