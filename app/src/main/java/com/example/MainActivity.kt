package com.example

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.prefs.DisplayMode
import com.example.ui.C4C4TvApp
import com.example.ui.MainViewModel
import com.example.ui.theme.C4C4TvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            C4C4TvTheme {
                C4C4TvApp(
                    viewModel = viewModel,
                    onFullscreenChanged = { isFullscreen ->
                        applyImmersiveSystemBars(isFullscreen)
                    },
                    onDisplayModeChanged = { mode ->
                        requestedOrientation = when (mode) {
                            DisplayMode.TV_STB -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            DisplayMode.MOBILE -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            DisplayMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            viewModel.playerController.pauseForLifecycle()
        }
    }

    private fun applyImmersiveSystemBars(fullscreen: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
