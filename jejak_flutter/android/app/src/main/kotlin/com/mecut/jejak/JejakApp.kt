package com.mecut.jejak

import android.app.Application
import com.mecut.jejak.tracking.RecordingStore
import com.mecut.jejak.tracking.TrackingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Holds the one [TrackingManager] that both the foreground service and the Flutter bridge talk to.
 * It lives as long as the process, so a recording survives the Flutter UI being closed.
 */
class JejakApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var tracking: TrackingManager
        private set

    override fun onCreate() {
        super.onCreate()
        tracking = TrackingManager(this, RecordingStore(this))
        appScope.launch { tracking.recoverUnfinished() }
    }
}
