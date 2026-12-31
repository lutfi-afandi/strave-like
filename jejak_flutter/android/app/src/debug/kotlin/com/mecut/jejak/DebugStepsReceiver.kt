package com.mecut.jejak

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Debug builds only: the emulator has no step counter, so treadmill recordings are tested by
 * feeding steps over adb.
 *
 *   adb shell am broadcast -a com.mecut.jejak.FAKE_STEP_SENSOR --ez on true -p com.mecut.track.flutter
 *   adb shell am broadcast -a com.mecut.jejak.STEPS --ei count 20 -p com.mecut.track.flutter
 *
 * Turn the fake sensor on before starting the recording.
 */
class DebugStepsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tracking = (context.applicationContext as JejakApp).tracking
        when (intent.action) {
            "com.mecut.jejak.FAKE_STEP_SENSOR" -> tracking.fakeStepSensor = intent.getBooleanExtra("on", true)
            "com.mecut.jejak.STEPS" -> tracking.debugSteps(intent.getIntExtra("count", 1))
        }
    }
}
