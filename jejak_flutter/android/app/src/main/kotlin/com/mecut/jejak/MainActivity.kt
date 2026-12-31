package com.mecut.jejak

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine

class MainActivity : FlutterActivity() {
    private var bridge: TrackingBridge? = null
    private var share: ShareBridge? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val app = application as JejakApp
        bridge = TrackingBridge(flutterEngine.dartExecutor.binaryMessenger, app.tracking, app.appScope)
        share = ShareBridge(flutterEngine.dartExecutor.binaryMessenger, this)
    }

    override fun cleanUpFlutterEngine(flutterEngine: FlutterEngine) {
        bridge?.dispose()
        bridge = null
        share?.dispose()
        share = null
        super.cleanUpFlutterEngine(flutterEngine)
    }
}
