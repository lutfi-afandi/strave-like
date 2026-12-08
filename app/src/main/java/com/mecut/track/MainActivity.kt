package com.mecut.track

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.data.Settings
import com.mecut.track.ui.JejakRoot
import com.mecut.track.ui.theme.JejakTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash leaves as soon as the first frame is ready; the animated BrandIntro
        // then covers the (short) DataStore read, so nothing is held back here.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settingsFlow = container.settings.settings
        setContent {
            JejakTheme {
                val settings by settingsFlow.collectAsStateWithLifecycle<Settings?>(null)
                Surface(color = MaterialTheme.colorScheme.background) { JejakRoot(settings) }
            }
        }
    }
}
