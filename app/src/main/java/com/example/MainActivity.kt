package com.example

import android.content.ComponentCallbacks2
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.PenFightApp
import com.example.ui.components.StationeryAssetLoader

/**
 * Application entry point for Pen Fight.
 * Handles edge-to-edge system bars and releases cached pen bitmaps gracefully under low-memory pressure.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            PenFightApp()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        val shouldEvict = level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        if (shouldEvict) {
            StationeryAssetLoader.clearPenCache()
        }
    }

    @Deprecated("Deprecated in Android API 34; retained for API 24-33 low-memory compatibility")
    override fun onLowMemory() {
        @Suppress("DEPRECATION")
        super.onLowMemory()
        StationeryAssetLoader.clearPenCache()
    }
}
