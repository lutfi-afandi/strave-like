package com.mecut.jejak.tracking

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.mecut.jejak.domain.ActivityType
import com.mecut.jejak.domain.TrackPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Result of pressing "finish": the saved activity id, or null when it was too short to keep. */
data class FinishResult(val activityId: Long?)

/**
 * Single source of truth for the live recording. Flutter sends commands here (through
 * [TrackingBridge]), [TrackingService] feeds locations in, and everyone observes [state].
 * All mutating calls happen on the main thread; database work hops to IO.
 *
 * Unlike the Kotlin app, settings live on the Dart side, so [start] carries auto-pause and weight.
 */
class TrackingManager(private val context: Context, private val store: RecordingStore) {
    private val _state = MutableStateFlow(LiveStats())
    val state: StateFlow<LiveStats> = _state.asStateFlow()

    private val _finished = MutableSharedFlow<FinishResult>(extraBufferCapacity = 4)
    val finished: SharedFlow<FinishResult> = _finished

    /** Emits after the database changed outside a recording (unfinished ones were salvaged). */
    private val _changed = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val changed: SharedFlow<Unit> = _changed

    private var session: TrackingSession? = null

    /** Debug builds only (DebugStepsReceiver): pretend there is a step counter, for the emulator. */
    @Volatile var fakeStepSensor = false
    var fakeStepTotal = 0L
        private set

    fun debugSteps(count: Int) {
        fakeStepTotal += count
        onSteps(fakeStepTotal)
    }
    private var weightKg = DEFAULT_WEIGHT
    private val pending = mutableListOf<TrackPoint>()
    private val prefs = context.getSharedPreferences("jejak_tracking", Context.MODE_PRIVATE)

    // ---- Commands from Flutter ----
    fun start(type: ActivityType, autoPause: Boolean, weightKg: Double, strideM: Double) = send(TrackingService.ACTION_START) {
        putExtra(TrackingService.EXTRA_TYPE, type.name)
        putExtra(TrackingService.EXTRA_AUTO_PAUSE, autoPause)
        putExtra(TrackingService.EXTRA_WEIGHT, weightKg)
        putExtra(TrackingService.EXTRA_STRIDE, strideM)
    }
    fun pause() = send(TrackingService.ACTION_PAUSE)
    fun resume() = send(TrackingService.ACTION_RESUME)
    fun stop() = send(TrackingService.ACTION_STOP)

    private fun send(action: String, extras: Intent.() -> Unit = {}) {
        val intent = Intent(context, TrackingService::class.java).setAction(action).apply(extras)
        if (action == TrackingService.ACTION_START) ContextCompat.startForegroundService(context, intent)
        else context.startService(intent)
    }

    // ---- Called by TrackingService ----
    internal suspend fun begin(
        type: ActivityType,
        autoPause: Boolean,
        weightKg: Double,
        strideM: Double = 0.0,
        stepSensor: Boolean = false,
    ) {
        if (session != null) return
        this.weightKg = weightKg
        // Remembered for salvaging an interrupted recording after a crash (no Dart side then).
        prefs.edit().putFloat(KEY_WEIGHT, weightKg.toFloat()).apply()
        val startTime = System.currentTimeMillis()
        val id = withContext(Dispatchers.IO) { store.start(type, startTime) }
        session = TrackingSession(type, id, startTime, autoPause, strideM = strideM, stepSensor = stepSensor)
            .also { it.tick(now()) }
        publish()
    }

    /** Returns true when enough points are buffered to be worth writing. */
    internal fun onLocation(point: TrackPoint): Boolean {
        val s = session ?: return false
        s.onLocation(point, now())?.let { pending += it }
        publish()
        return pending.size >= 15
    }

    /** Treadmill: a step-counter total. Returns true when enough points are buffered to be worth writing. */
    internal fun onSteps(total: Long): Boolean {
        val s = session ?: return false
        s.onSteps(total, now(), System.currentTimeMillis())?.let { pending += it }
        publish()
        return pending.size >= 15
    }

    /** Returns true when enough points are buffered to be worth writing. */
    internal fun tick(): Boolean {
        val s = session ?: return false
        // Treadmill: one point per recording second (before the tick, which may auto-pause).
        s.sample(System.currentTimeMillis())?.let { pending += it }
        s.tick(now())
        publish()
        return pending.size >= 15
    }

    internal suspend fun pauseSession() {
        session?.let { s ->
            s.sample(System.currentTimeMillis())?.let { pending += it } // keep the last steps before the pause
            s.pause(now())
        }
        flush()
        publish()
    }
    internal fun resumeSession() { session?.resume(now()); publish() }

    internal suspend fun flush() {
        val s = session ?: return
        if (pending.isEmpty()) return
        val batch = pending.toList()
        pending.clear()
        withContext(Dispatchers.IO) { store.append(s.activityId, batch) }
    }

    internal suspend fun finish() {
        val s = session ?: return
        s.sample(System.currentTimeMillis())?.let { pending += it }
        s.pause(now())
        flush()
        val kept = withContext(Dispatchers.IO) { store.finish(s.activityId, System.currentTimeMillis(), weightKg) }
        session = null
        _state.value = LiveStats()
        _finished.tryEmit(FinishResult(if (kept) s.activityId else null))
    }

    /** A fresh process never has a live recording, so anything unfinished was interrupted. */
    suspend fun recoverUnfinished() {
        val weight = prefs.getFloat(KEY_WEIGHT, DEFAULT_WEIGHT.toFloat()).toDouble()
        val touched = withContext(Dispatchers.IO) { store.recoverUnfinished(weight) }
        if (touched > 0) _changed.tryEmit(Unit)
    }

    private fun publish() {
        _state.value = session?.snapshot() ?: LiveStats()
    }

    private fun now() = SystemClock.elapsedRealtime()

    private companion object {
        const val KEY_WEIGHT = "weight_kg"
        const val DEFAULT_WEIGHT = 65.0
    }
}
