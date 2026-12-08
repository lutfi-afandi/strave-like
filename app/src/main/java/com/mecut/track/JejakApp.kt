package com.mecut.track

import android.app.Application
import android.content.Context
import com.mecut.track.data.ActivityRepository
import com.mecut.track.data.AppDatabase
import com.mecut.track.data.SettingsRepository
import com.mecut.track.tracking.TrackingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre

/** Hand-written dependency container: no DI framework, nothing to generate, fast startup. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob())
    val settings = SettingsRepository(context)
    val database = AppDatabase.create(context)
    val activities = ActivityRepository(database.activityDao(), settings)
    val trackingManager = TrackingManager(context, activities, settings)
}

class JejakApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MapLibre.getInstance(this)
        // A fresh process never has a live recording, so anything unfinished was interrupted.
        container.appScope.launch { container.activities.recoverUnfinished() }
    }
}

val Context.container: AppContainer get() = (applicationContext as JejakApp).container
