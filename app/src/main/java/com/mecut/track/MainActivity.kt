package com.mecut.track

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.mecut.track.ui.JejakNavHost
import com.mecut.track.ui.theme.JejakTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            JejakTheme {
                Surface(color = MaterialTheme.colorScheme.background) { JejakNavHost() }
            }
        }
    }
}
