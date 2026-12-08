package com.mecut.track.tracking

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.mecut.track.data.ActivityRepository
import com.mecut.track.data.SettingsRepository
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.TrackPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Result of pressing "finish": the saved activity id, or null when it was too short to keep. */
data class FinishResult(val activityId: Long?)

/**
 * Single source of truth for the live recording. The UI sends commands here,
 * [TrackingService] feeds locations in, and everyone observes [state].
 * All mutating calls happen on the main thread.
 */
class TrackingManager(
    private val context: Context,
    private val repository: ActivityRepository,
    private val settings: SettingsRepository,
) {
    private val _state = MutableStateFlow(LiveStats())
    val state: StateFlow<LiveStats> = _state.asStateFlow()

    private val _finished = MutableSharedFlow<FinishResult>(extraBufferCapacity = 1)
    val finished: SharedFlow<FinishResult> = _finished

    private var session: TrackingSession? = null
    private val pending = mutableListOf<TrackPoint>()

    // ---- Commands from the UI ----
    fun start(type: ActivityType) = send(TrackingService.ACTION_START) { putExtra(TrackingService.EXTRA_TYPE, type.name) }
    fun pause() = send(TrackingService.ACTION_PAUSE)
    fun resume() = send(TrackingService.ACTION_RESUME)
    fun stop() = send(TrackingService.ACTION_STOP)

    private fun send(action: String, extras: Intent.() -> Unit = {}) {
        val intent = Intent(context, TrackingService::class.java).setAction(action).apply(extras)
        if (action == TrackingService.ACTION_START) ContextCompat.startForegroundService(context, intent)
        else context.startService(intent)
    }

    // ---- Called by TrackingService ----
    internal suspend fun begin(type: ActivityType) {
        if (session != null) return
        val startTime = System.currentTimeMillis()
        val id = repository.startActivity(type, startTime)
        session = TrackingSession(type, id, startTime, settings.current().autoPause).also { it.tick(now()) }
        publish()
    }

    /** Returns true when enough points are buffered to be worth writing. */
    internal fun onLocation(point: TrackPoint): Boolean {
        val s = session ?: return false
        s.onLocation(point, now())?.let { pending += it }
        publish()
        return pending.size >= 15
    }

    internal fun tick() {
        session?.tick(now())
        publish()
    }

    internal suspend fun pauseSession() { session?.pause(now()); flush(); publish() }
    internal fun resumeSession() { session?.resume(now()); publish() }

    internal suspend fun flush() {
        val s = session ?: return
        if (pending.isEmpty()) return
        val batch = pending.toList()
        pending.clear()
        repository.appendPoints(s.activityId, batch)
    }

    internal suspend fun finish() {
        val s = session ?: return
        s.pause(now())
        flush()
        val kept = repository.finishActivity(s.activityId, System.currentTimeMillis())
        session = null
        _state.value = LiveStats()
        _finished.tryEmit(FinishResult(if (kept) s.activityId else null))
    }

    private fun publish() {
        _state.value = session?.snapshot() ?: LiveStats()
    }

    private fun now() = SystemClock.elapsedRealtime()
}
