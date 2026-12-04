package com.example.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.prefs.PlayerSettings
import com.example.player.PlaybackTelemetry
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.FastJumpSliderBar
import com.example.ui.components.LiveVideoSurface
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TimeFormatters
import com.example.ui.theme.CatchUpEmerald
import com.example.ui.theme.DimSlateText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FullscreenPlayerOverlay(
    activeChannel: ChannelEntity,
    channels: List<ChannelEntity>,
    epgMap: Map<String, List<EpgProgramEntity>>,
    settings: PlayerSettings,
    exoPlayer: ExoPlayer,
    playerVersion: Int,
    telemetry: PlaybackTelemetry,
    onExitFullscreen: () -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onZapChannel: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleAspect: () -> Unit,
    onOpenTracks: () -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onReturnToLive: () -> Unit,
    onRetryStream: () -> Unit
) {
    var showControls by remember { mutableStateOf(true) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var playerVolume by remember { mutableFloatStateOf(exoPlayer.volume.coerceIn(0f, 1f)) }

    BackHandler {
        if (showChannelDrawer) {
            showChannelDrawer = false
        } else {
            onExitFullscreen()
        }
    }

    // Auto-hide OSD after 5s of inactivity
    LaunchedEffect(showControls, lastInteractionMs, showChannelDrawer) {
        if (showControls && !showChannelDrawer) {
            delay(5000L)
            showControls = false
        }
    }

    val nowMs = System.currentTimeMillis()
    val programs = epgMap[activeChannel.tvgId.lowercase()]
    val currentProg = TimeFormatters.findCurrentProgram(programs, nowMs)
    val nextProg = TimeFormatters.findNextProgram(programs, nowMs)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    lastInteractionMs = System.currentTimeMillis()
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                            showControls = !showControls
                            true
                        }
                        KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_UP -> {
                            if (!showChannelDrawer) {
                                onZapChannel(-1)
                                showControls = true
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!showChannelDrawer) {
                                onZapChannel(1)
                                showControls = true
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (telemetry.isCatchUp) {
                                onSeekBy(-15_000L)
                                showControls = true
                                true
                            } else if (!showChannelDrawer) {
                                showChannelDrawer = true
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (telemetry.isCatchUp) {
                                onSeekBy(15_000L)
                                showControls = true
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                lastInteractionMs = System.currentTimeMillis()
                if (showChannelDrawer) {
                    showChannelDrawer = false
                } else {
                    showControls = !showControls
                }
            }
    ) {
        LiveVideoSurface(
            exoPlayer = exoPlayer,
            playerVersion = playerVersion,
            aspectMode = settings.aspectMode,
            telemetry = telemetry,
            activeChannel = activeChannel,
            onRetry = onRetryStream,
            modifier = Modifier.fillMaxSize()
        )

        // TOP OSD BAR
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(ObsidianBg.copy(alpha = 0.92f), Color.Transparent))
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ChannelLogoBox(name = activeChannel.name, logoUrl = activeChannel.logoUrl, size = 44.dp)
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${activeChannel.channelNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan
                            )
                            Text(
                                text = activeChannel.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = IceWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadgePill(
                                text = if (telemetry.isCatchUp) "CATCH-UP" else "LIVE",
                                containerColor = if (telemetry.isCatchUp) CatchUpEmerald else LiveCrimson,
                                dotColor = IceWhite
                            )
                            if (telemetry.resolutionBadge.isNotBlank()) {
                                StatusBadgePill(
                                    text = listOfNotNull(
                                        telemetry.resolutionBadge.takeIf { it.isNotBlank() },
                                        telemetry.fpsBadge.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    containerColor = MidnightSurface.copy(alpha = 0.85f),
                                    contentColor = ElectricCyan
                                )
                            }
                            if (telemetry.formatBadge.isNotBlank()) {
                                StatusBadgePill(
                                    text = telemetry.formatBadge,
                                    containerColor = MidnightSurface.copy(alpha = 0.85f),
                                    contentColor = SilverText
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (settings.showClockOverlay) {
                        Text(
                            text = TimeFormatters.formatClock(nowMs),
                            style = MaterialTheme.typography.headlineSmall,
                            color = IceWhite
                        )
                    }
                    IconButton(
                        onClick = onExitFullscreen,
                        modifier = Modifier.testTag("exit_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FullscreenExit,
                            contentDescription = "Keluar Layar Penuh",
                            tint = IceWhite
                        )
                    }
                }
            }
        }

        // BOTTOM TIVIMATE INFO & CONTROL PANEL
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.95f)))
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Program title & Next Program
                if (telemetry.isCatchUp && telemetry.catchUpTitle.isNotBlank()) {
                    Text(
                        text = "Arsip Catch-Up: ${telemetry.catchUpTitle}",
                        style = MaterialTheme.typography.titleLarge,
                        color = CatchUpEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (currentProg != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentProg.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = IceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${TimeFormatters.formatClock(currentProg.startTimeMs)} – ${TimeFormatters.formatClock(currentProg.endTimeMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    if (nextProg != null) {
                        Text(
                            text = "Selanjutnya ${TimeFormatters.formatClock(nextProg.startTimeMs)}: ${nextProg.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Seekbar for Catch-Up/VOD OR Live EPG Progress Bar
                if (telemetry.isCatchUp && telemetry.durationMs > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = TimeFormatters.formatDuration(telemetry.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = IceWhite
                        )
                        Slider(
                            value = telemetry.positionMs.toFloat().coerceIn(0f, telemetry.durationMs.toFloat()),
                            onValueChange = {
                                lastInteractionMs = System.currentTimeMillis()
                                onSeekTo(it.toLong())
                            },
                            valueRange = 0f..telemetry.durationMs.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = CatchUpEmerald,
                                activeTrackColor = CatchUpEmerald,
                                inactiveTrackColor = SlateBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = TimeFormatters.formatDuration(telemetry.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverText
                        )
                    }
                } else if (currentProg != null) {
                    LinearProgressIndicator(
                        progress = { TimeFormatters.programProgress(currentProg, nowMs) },
                        color = ElectricCyan,
                        trackColor = SlateBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { showChannelDrawer = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Daftar Saluran",
                                tint = ElectricCyan
                            )
                        }
                        IconButton(onClick = { onZapChannel(-1) }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Saluran Sebelumnya", tint = IceWhite)
                        }
                        if (telemetry.isCatchUp) {
                            IconButton(onClick = { onSeekBy(-15_000L) }) {
                                Icon(Icons.Default.FastRewind, contentDescription = "Mundur 15 detik", tint = IceWhite)
                            }
                        }
                        IconButton(onClick = onTogglePlayPause) {
                            Icon(
                                imageVector = if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play atau Jeda",
                                tint = IceWhite,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        if (telemetry.isCatchUp) {
                            IconButton(onClick = { onSeekBy(15_000L) }) {
                                Icon(Icons.Default.FastForward, contentDescription = "Maju 15 detik", tint = IceWhite)
                            }
                        }
                        IconButton(onClick = { onZapChannel(1) }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Saluran Berikutnya", tint = IceWhite)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Interactive Volume Slider
                        IconButton(
                            onClick = {
                                lastInteractionMs = System.currentTimeMillis()
                                playerVolume = if (playerVolume > 0f) 0f else 1f
                                exoPlayer.volume = playerVolume
                            }
                        ) {
                            Icon(
                                imageVector = if (playerVolume == 0f) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = "Volume",
                                tint = ElectricCyan
                            )
                        }
                        Slider(
                            value = playerVolume,
                            onValueChange = { v ->
                                lastInteractionMs = System.currentTimeMillis()
                                playerVolume = v
                                exoPlayer.volume = v
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricCyan,
                                activeTrackColor = ElectricCyan,
                                inactiveTrackColor = SlateBorder
                            ),
                            modifier = Modifier
                                .width(108.dp)
                                .testTag("fullscreen_volume_slider")
                        )
                        if (telemetry.isCatchUp) {
                            Button(
                                onClick = onReturnToLive,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LiveCrimson,
                                    contentColor = IceWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("LIVE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = onRetryStream) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload Stream", tint = IceWhite)
                        }
                        IconButton(onClick = onOpenTracks) {
                            Icon(Icons.Default.Subtitles, contentDescription = "Audio & Subtitle", tint = IceWhite)
                        }
                        IconButton(onClick = onCycleAspect) {
                            Icon(Icons.Default.AspectRatio, contentDescription = "Rasio Layar", tint = IceWhite)
                        }
                        IconButton(onClick = { onToggleFavorite(activeChannel) }) {
                            Icon(
                                imageVector = if (activeChannel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorit",
                                tint = if (activeChannel.isFavorite) WarningAmber else IceWhite
                            )
                        }
                    }
                }
            }
        }

        // TIVIMATE SLIDE-OVER CHANNEL DRAWER + FAST-JUMP SLIDER
        AnimatedVisibility(
            visible = showChannelDrawer,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it },
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            val drawerListState = rememberLazyListState()
            val drawerScope = rememberCoroutineScope()

            LaunchedEffect(showChannelDrawer, activeChannel.id) {
                if (showChannelDrawer) {
                    val idx = channels.indexOfFirst { it.id == activeChannel.id }
                    if (idx >= 0) {
                        drawerListState.scrollToItem(idx)
                    }
                }
            }

            Surface(
                color = MidnightSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .width(332.dp)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Daftar Saluran (${channels.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                        IconButton(onClick = { showChannelDrawer = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup Daftar", tint = SilverText)
                        }
                    }
                    LazyColumn(
                        state = drawerListState,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fullscreen_channel_drawer_list")
                    ) {
                        items(channels, key = { it.id }) { ch ->
                            val prog = TimeFormatters.findCurrentProgram(epgMap[ch.tvgId.lowercase()], nowMs)
                            TiviMateChannelRow(
                                channel = ch,
                                currentProgram = prog,
                                isPlaying = ch.id == activeChannel.id,
                                isPreviewed = false,
                                onFocused = {},
                                onClick = {
                                    onPlayChannel(ch)
                                    showChannelDrawer = false
                                },
                                onToggleFavorite = { onToggleFavorite(ch) }
                            )
                        }
                    }

                    if (channels.size > 4) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            FastJumpSliderBar(
                                currentIndex = drawerListState.firstVisibleItemIndex,
                                totalCount = channels.size,
                                compact = false,
                                onJumpToIndex = { idx ->
                                    drawerScope.launch {
                                        drawerListState.scrollToItem(idx.coerceIn(0, (channels.size - 1).coerceAtLeast(0)))
                                    }
                                },
                                onJumpToBottom = {
                                    drawerScope.launch {
                                        drawerListState.scrollToItem((channels.size - 1).coerceAtLeast(0))
                                    }
                                },
                                testTagPrefix = "drawer_fast_jump"
                            )
                        }
                    }
                }
            }
        }
    }
}
