package com.mecut.jejak

import com.mecut.jejak.domain.ActivityType
import com.mecut.jejak.tracking.LiveStats
import com.mecut.jejak.tracking.TrackingManager
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Connects Flutter to [TrackingManager].
 *
 * - `jejak/tracking` (methods): start {type, autoPause, weightKg, strideM}, pause, resume, stop.
 * - `jejak/tracking/events` (stream of maps):
 *   - `{kind: "state", reset, status, type, activityId, …, points: [[time, lat, lon, alt?, segment], …]}`.
 *     The first event after listening (and after every new recording) has `reset: true` and all points;
 *     later events carry only the points added since, so an hour-long recording is never resent every second.
 *   - `{kind: "finished", activityId}` (null when the recording was too short to keep).
 *   - `{kind: "changed"}` after unfinished recordings were salvaged.
 */
class TrackingBridge(
    messenger: BinaryMessenger,
    private val manager: TrackingManager,
    private val scope: CoroutineScope,
) : MethodChannel.MethodCallHandler, EventChannel.StreamHandler {

    private val methods = MethodChannel(messenger, "jejak/tracking").also { it.setMethodCallHandler(this) }
    private val events = EventChannel(messenger, "jejak/tracking/events").also { it.setStreamHandler(this) }
    private var jobs: List<Job> = emptyList()

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "start" -> manager.start(
                ActivityType.from(call.argument<String>("type") ?: ""),
                call.argument<Boolean>("autoPause") ?: true,
                call.argument<Double>("weightKg") ?: 65.0,
                call.argument<Double>("strideM") ?: 0.75,
            )
            "pause" -> manager.pause()
            "resume" -> manager.resume()
            "stop" -> manager.stop()
            else -> return result.notImplemented()
        }
        result.success(null)
    }

    override fun onListen(arguments: Any?, sink: EventChannel.EventSink) {
        onCancel(null)
        var sentId = -1L
        var sentCount = 0
        jobs = listOf(
            scope.launch {
                manager.state.collect { s ->
                    val reset = s.activityId != sentId || s.points.size < sentCount
                    val from = if (reset) 0 else sentCount
                    sink.success(stateEvent(s, reset, from))
                    sentId = s.activityId
                    sentCount = s.points.size
                }
            },
            scope.launch { manager.finished.collect { sink.success(mapOf("kind" to "finished", "activityId" to it.activityId)) } },
            scope.launch { manager.changed.collect { sink.success(mapOf("kind" to "changed")) } },
        )
    }

    override fun onCancel(arguments: Any?) {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
    }

    fun dispose() {
        onCancel(null)
        methods.setMethodCallHandler(null)
        events.setStreamHandler(null)
    }

    private fun stateEvent(s: LiveStats, reset: Boolean, from: Int) = mapOf(
        "kind" to "state",
        "reset" to reset,
        "status" to s.status.name,
        "type" to s.type.name,
        "activityId" to s.activityId,
        "startTime" to s.startTime,
        "distanceM" to s.distanceM,
        "movingTimeMs" to s.movingTimeMs,
        "currentSpeedMps" to s.currentSpeedMps,
        "elevationGainM" to s.elevationGainM,
        "gpsAccuracyM" to s.gpsAccuracyM?.toDouble(),
        "steps" to s.steps,
        "stepSensor" to s.stepSensor,
        "points" to s.points.subList(from, s.points.size).map { listOf(it.time, it.lat, it.lon, it.altitude, it.segment) },
    )
}
