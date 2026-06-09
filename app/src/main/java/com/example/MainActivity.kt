package com.example

import android.app.PictureInPictureParams
import android.util.Rational
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.example.ui.screens.AddPlaylistScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PlaylistSelectorScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.IptvViewModel
import com.example.ui.viewmodel.Screen

class MainActivity : ComponentActivity() {
    private val viewModel: IptvViewModel by viewModels()
    private val isInPipState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val forceDark by viewModel.isDarkTheme.collectAsState()
            val useDarkTheme = forceDark ?: isSystemInDarkTheme()

            MyApplicationTheme(darkTheme = useDarkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navState by viewModel.navState.collectAsState()
                    val isInPip by isInPipState

                    when (navState) {
                        is Screen.PlaylistSelector -> {
                            PlaylistSelectorScreen(
                                viewModel = viewModel,
                                onNavigateToAdd = { viewModel.navigateTo(Screen.AddPlaylist) }
                            )
                        }
                        is Screen.AddPlaylist -> {
                            AddPlaylistScreen(
                                viewModel = viewModel,
                                onNavigateBack = { viewModel.navigateTo(Screen.PlaylistSelector) }
                            )
                        }
                        is Screen.Home -> {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateBack = { viewModel.navigateTo(Screen.PlaylistSelector) }
                            )
                        }
                        is Screen.Player -> {
                            PlayerScreen(
                                viewModel = viewModel,
                                isInPipMode = isInPip,
                                onNavigateBack = { viewModel.navigateTo(Screen.Home) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState.value = isInPictureInPictureMode
    }

    // Automatically trigger PiP mode when the user navigates away (leaves main window)
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val navState = viewModel.navState.value
        if (navState is Screen.Player && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
