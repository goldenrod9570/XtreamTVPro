package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.LayoutDirection
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.XtreamStream
import com.example.ui.theme.VolBoosterColor
import com.example.ui.viewmodel.IptvViewModel
import com.example.ui.viewmodel.Screen
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: IptvViewModel,
    isInPipMode: Boolean,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val activeStream by viewModel.activeStream.collectAsState()
    val boosterLevel by viewModel.boosterLevel.collectAsState()

    var showControls by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var exoPlayerInstance: ExoPlayer? by remember { mutableStateOf(null) }
    var loudnessEnhancer: LoudnessEnhancer? by remember { mutableStateOf(null) }

    // Fast Channel Switching load control mapping
    // Buffering less but streaming instantly
    val loadControl = remember {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                1200, // minBufferMs
                2500, // maxBufferMs
                600,  // bufferForPlaybackMs
                1000  // bufferForPlaybackAfterRebufferMs
            ).build()
    }

    // Effect to initialize ExoPlayer and synchronize stream URLs
    DisposableEffect(activeStream) {
        val stream = activeStream
        if (stream == null) {
            onNavigateBack()
            return@DisposableEffect onDispose {}
        }

        playbackError = null
        val url = viewModel.getStreamUrl(stream)

        // Instantiate ExoPlayer configured for lightning fast channel zapping
        val player = ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
                val mediaItem = MediaItem.fromUri(url)
                setMediaItem(mediaItem)
                prepare()
            }

        // Setup LoudnessEnhancer on Audio Session ID Allocation callback
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                super.onAudioSessionIdChanged(audioSessionId)
                try {
                    // Check if audioSessionId is valid
                    if (audioSessionId != 0) {
                        loudnessEnhancer?.release()
                        loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                            enabled = true
                        }
                        // Instantly deploy booster preset
                        applyBoosterPreset(boosterLevel, loudnessEnhancer)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                super.onPlayerError(error)
                playbackError = "Akış yüklenemedi. Lütfen baglantıyı veya formatı kontrol ediniz."
            }
        }
        player.addListener(listener)
        exoPlayerInstance = player

        onDispose {
            player.removeListener(listener)
            player.release()
            loudnessEnhancer?.release()
            loudnessEnhancer = null
            exoPlayerInstance = null
        }
    }

    // Synchronize booster level slide adjustments
    LaunchedEffect(boosterLevel, loudnessEnhancer) {
        exoPlayerInstance?.let { player ->
            if (boosterLevel <= 100) {
                player.volume = boosterLevel / 100f
                applyBoosterPreset(100, loudnessEnhancer)
            } else {
                player.volume = 1.0f
                applyBoosterPreset(boosterLevel, loudnessEnhancer)
            }
        }
    }

    // Auto-hide playback overlay controls after period of silence
    LaunchedEffect(showControls) {
        if (showControls) {
            delay(4000)
            showControls = false
        }
    }

    // Listen to physical system back requests
    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
            toggleOrientation(context, false)
        } else {
            onNavigateBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("player_surface_root")
    ) {
        // Embed the Media3 Native PlayerView
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false // Custom Jetpack Compose player HUD
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.player = exoPlayerInstance
            },
            modifier = Modifier
                .fillMaxSize()
                .clickable { showControls = !showControls }
                .testTag("renderer_view")
        )

        // Show player error or loader spinner
        if (playbackError != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Yayın Akışı Hatası",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playbackError ?: "",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        // Customized Gesture/Overlay Controls
        // If we are in PiP mode, hide all control elements!
        if (!isInPipMode) {
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.8f)
                                )
                            )
                        )
                ) {
                    // TOP BAR CONTROLS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (isFullscreen) {
                                    isFullscreen = false
                                    toggleOrientation(context, false)
                                } else {
                                    onNavigateBack()
                                }
                            },
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                                .testTag("player_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Geri Çık",
                                tint = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeStream?.name ?: "Bilinmeyen Başlık",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Yüksek Kalite Kod Çözücü Aktif",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Picture in Picture (PiP) Trigger Button
                        IconButton(
                            onClick = {
                                val activity = context as? Activity
                                if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    try {
                                        val builder = PictureInPictureParams.Builder()
                                        builder.setAspectRatio(Rational(16, 9))
                                        activity.enterPictureInPictureMode(builder.build())
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                            },
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                                .testTag("pip_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureInPictureAlt,
                                contentDescription = "Pencere İçinde Pencere",
                                tint = Color.White
                            )
                        }
                    }

                    // MIDDLE PLAY/PAUSE CONTROLS + FAST CHANNEL SWITCH
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        // Zap Previous Button
                        IconButton(
                            onClick = { viewModel.zapPrevious() },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                                .testTag("zap_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Önceki Kanal",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        // Play / Pause Toggle
                        IconButton(
                            onClick = {
                                exoPlayerInstance?.let { player ->
                                    if (player.isPlaying) player.pause() else player.play()
                                }
                            },
                            modifier = Modifier
                                .size(64.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .testTag("play_pause_button")
                        ) {
                            val playing = exoPlayerInstance?.isPlaying ?: false
                            Icon(
                                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Oynat/Duraklat",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        // Zap Next Button
                        IconButton(
                            onClick = { viewModel.zapNext() },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                                .testTag("zap_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Sonraki Kanal",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // BOTTOM VOLUME & SOUND BOOSTER PANEL
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        // Sound level info + active dB booster visualizer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (boosterLevel > 100) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
                                    contentDescription = null,
                                    tint = if (boosterLevel > 100) VolBoosterColor else Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (boosterLevel > 100) "SES GÜÇLENDİRİCİ AKTİF" else "Normal Ses Seviyesi",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (boosterLevel > 100) VolBoosterColor else Color.White.copy(alpha = 0.8f)
                                )
                            }

                            // Dynamic gain scale label
                            Text(
                                text = if (boosterLevel > 100) "+${((boosterLevel - 100) * 0.3).toInt()} dB Amplifikasyon" else "%$boosterLevel Ses",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (boosterLevel > 100) VolBoosterColor else MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // High Accuracy Slider mapping Normal & Amplified Sound Signal
                        Slider(
                            value = boosterLevel.toFloat(),
                            onValueChange = { viewModel.setBoosterLevel(it.toInt()) },
                            valueRange = 0f..200f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = if (boosterLevel > 100) VolBoosterColor else MaterialTheme.colorScheme.primary,
                                thumbColor = if (boosterLevel > 100) VolBoosterColor else MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vol_booster_slider")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Sesi Kıs", fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f))
                            Text(text = "Booster Başlangıcı (%100)", fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f))
                            Text(text = "Maksimum Boost (%200)", fontSize = 10.sp, color = VolBoosterColor.copy(alpha = 0.8f))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Full Screen Toggle Action Button
                        IconButton(
                            onClick = {
                                isFullscreen = !isFullscreen
                                toggleOrientation(context, isFullscreen)
                            },
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("fullscreen_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Tam Ekran",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

// Apply decibel software amplification in Android LoudnessEnhancer
private fun applyBoosterPreset(level: Int, enhancer: LoudnessEnhancer?) {
    if (enhancer == null) return
    try {
        if (level > 100) {
            val boostMillibels = (level - 100) * 30 // normal level 100 to 200 boosts up to 3000mB (30dB)
            enhancer.setTargetGain(boostMillibels)
        } else {
            enhancer.setTargetGain(0)
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

// High stability orientation toggle
private fun toggleOrientation(context: Context, full: Boolean) {
    val activity = context as? Activity ?: return
    activity.requestedOrientation = if (full) {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    } else {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
