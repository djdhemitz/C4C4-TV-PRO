package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.prefs.DisplayMode
import com.example.player.TrackOption
import com.example.ui.components.tvFocusable
import com.example.ui.screens.AddEpgSourceDialog
import com.example.ui.screens.AddPlaylistDialog
import com.example.ui.screens.CatchUpScreen
import com.example.ui.screens.EpgGuideScreen
import com.example.ui.screens.FullscreenPlayerOverlay
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CyanGlowSurface
import com.example.ui.theme.DimSlateText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard

private data class NavDestination(
    val section: AppSection,
    val shortLabel: String,
    val icon: ImageVector
)

private val primaryDestinations = listOf(
    NavDestination(AppSection.TV, "TV", Icons.Default.LiveTv),
    NavDestination(AppSection.EPG, "EPG", Icons.Default.CalendarViewWeek),
    NavDestination(AppSection.CATCHUP, "Catch-Up", Icons.Default.History),
    NavDestination(AppSection.PLAYLISTS, "Playlist", Icons.Default.PlaylistPlay),
    NavDestination(AppSection.SETTINGS, "Setelan", Icons.Default.Settings)
)

private val tvRailDestinations = listOf(
    NavDestination(AppSection.TV, "TV", Icons.Default.LiveTv),
    NavDestination(AppSection.EPG, "EPG", Icons.Default.CalendarViewWeek),
    NavDestination(AppSection.CATCHUP, "Arsip", Icons.Default.History),
    NavDestination(AppSection.FAVORITES, "Favorit", Icons.Default.Star),
    NavDestination(AppSection.PLAYLISTS, "Playlist", Icons.Default.PlaylistPlay),
    NavDestination(AppSection.SETTINGS, "Setelan", Icons.Default.Settings)
)

@Composable
fun C4C4TvApp(
    viewModel: MainViewModel,
    onFullscreenChanged: (Boolean) -> Unit,
    onDisplayModeChanged: (DisplayMode) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
    val recentChannels by viewModel.recentChannels.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val epgSources by viewModel.epgSources.collectAsStateWithLifecycle()
    val epgMap by viewModel.epgProgramsByTvgId.collectAsStateWithLifecycle()
    val telemetry by viewModel.playbackTelemetry.collectAsStateWithLifecycle()
    val playerVersion by viewModel.playerController.playerInstanceVersion.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.isFullscreen) {
        onFullscreenChanged(uiState.isFullscreen)
    }

    LaunchedEffect(settings.displayMode) {
        onDisplayModeChanged(settings.displayMode)
    }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Back button from secondary sections returns to TV home
    BackHandler(enabled = !uiState.isFullscreen && uiState.activeSection != AppSection.TV) {
        viewModel.navigateTo(AppSection.TV)
    }

    val catchUpCount = remember(allChannels) { allChannels.count { it.supportsCatchUp } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        if (uiState.isFullscreen && uiState.activeChannel != null) {
            FullscreenPlayerOverlay(
                activeChannel = uiState.activeChannel!!,
                channels = filteredChannels.ifEmpty { allChannels },
                epgMap = epgMap,
                settings = settings,
                exoPlayer = viewModel.playerController.exoPlayer,
                playerVersion = playerVersion,
                telemetry = telemetry,
                onExitFullscreen = { viewModel.setFullscreen(false) },
                onPlayChannel = { viewModel.playChannel(it, enterFullscreen = true) },
                onZapChannel = { viewModel.zapChannel(it) },
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onSeekBy = { viewModel.playerController.seekBy(it) },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onCycleAspect = { viewModel.cycleAspectMode() },
                onOpenTracks = { viewModel.setShowTrackDialog(true) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onReturnToLive = { viewModel.returnToLive() },
                onRetryStream = { uiState.activeChannel?.let { viewModel.playChannel(it, enterFullscreen = true) } }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = when (settings.displayMode) {
                    DisplayMode.TV_STB -> true
                    DisplayMode.MOBILE -> false
                    DisplayMode.AUTO -> maxWidth >= 680.dp
                }

                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MidnightSurface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                primaryDestinations.forEach { dest ->
                                    val selected = uiState.activeSection == dest.section ||
                                        (dest.section == AppSection.TV && uiState.activeSection == AppSection.FAVORITES)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateTo(dest.section) },
                                        icon = { Icon(dest.icon, contentDescription = dest.shortLabel) },
                                        label = { Text(dest.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ElectricCyan,
                                            selectedTextColor = ElectricCyan,
                                            indicatorColor = CyanGlowSurface,
                                            unselectedIconColor = SilverText,
                                            unselectedTextColor = DimSlateText
                                        ),
                                        modifier = Modifier.testTag("nav_${dest.section.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            TvScrollableNavigationRail(
                                activeSection = uiState.activeSection,
                                playlistsCount = playlists.size,
                                onSelectSection = { viewModel.navigateTo(it) }
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(SlateBorder.copy(alpha = 0.6f))
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (uiState.activeSection) {
                                AppSection.TV, AppSection.FAVORITES -> {
                                    LiveTvScreen(
                                        uiState = uiState,
                                        channels = filteredChannels,
                                        allChannelsCount = allChannels.size,
                                        favoritesCount = favoriteChannels.size,
                                        recentsCount = recentChannels.size,
                                        catchUpCount = catchUpCount,
                                        groups = groups,
                                        epgMap = epgMap,
                                        settings = settings,
                                        exoPlayer = viewModel.playerController.exoPlayer,
                                        playerVersion = playerVersion,
                                        telemetry = telemetry,
                                        onSelectGroup = { viewModel.selectGroup(it) },
                                        onSearchChange = { viewModel.updateSearchQuery(it) },
                                        onFocusChannel = { viewModel.selectPreviewChannel(it) },
                                        onPlayChannel = { viewModel.playChannel(it) },
                                        onPlayCatchUp = { ch, prog -> viewModel.playCatchUpProgram(ch, prog) },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onEnterFullscreen = {
                                            if (uiState.activeChannel != null) viewModel.setFullscreen(true)
                                        },
                                        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                        onCycleAspect = { viewModel.cycleAspectMode() },
                                        onOpenTracks = { viewModel.setShowTrackDialog(true) },
                                        onReturnToLive = { viewModel.returnToLive() },
                                        onRetryStream = { uiState.activeChannel?.let { viewModel.playChannel(it) } },
                                        onOpenAddPlaylist = { viewModel.setShowAddPlaylistSheet(true) },
                                        onOpenPlaylists = { viewModel.navigateTo(AppSection.PLAYLISTS) },
                                        onOpenSettings = { viewModel.navigateTo(AppSection.SETTINGS) },
                                        playlistsCount = playlists.size,
                                        onReloadPlaylists = { viewModel.reloadAllPlaylists() },
                                        onToggleTvMode = { viewModel.toggleTvStbPreviewMode() }
                                    )
                                }

                                AppSection.EPG -> {
                                    EpgGuideScreen(
                                        channels = filteredChannels.ifEmpty { allChannels },
                                        epgMap = epgMap,
                                        epgOffsetHours = settings.epgOffsetHours,
                                        onSyncEpg = { viewModel.syncAllEpg() },
                                        onAddEpgSource = { viewModel.setShowAddEpgDialog(true) },
                                        onPlayLive = { ch ->
                                            viewModel.navigateTo(AppSection.TV)
                                            viewModel.playChannel(ch, enterFullscreen = true)
                                        },
                                        onPlayCatchUp = { ch, prog -> viewModel.playCatchUpProgram(ch, prog) }
                                    )
                                }

                                AppSection.CATCHUP -> {
                                    CatchUpScreen(
                                        allChannels = allChannels,
                                        epgMap = epgMap,
                                        onPlayCatchUp = { ch, prog -> viewModel.playCatchUpProgram(ch, prog) },
                                        onSyncEpg = { viewModel.syncAllEpg() }
                                    )
                                }

                                AppSection.PLAYLISTS -> {
                                    PlaylistsScreen(
                                        playlists = playlists,
                                        epgSources = epgSources,
                                        onOpenAddPlaylist = { viewModel.setShowAddPlaylistSheet(true) },
                                        onEditPlaylist = { viewModel.openEditPlaylist(it) },
                                        onOpenAddEpg = { viewModel.setShowAddEpgDialog(true) },
                                        onSyncPlaylist = { viewModel.syncPlaylist(it) },
                                        onReloadAllPlaylists = { viewModel.reloadAllPlaylists() },
                                        onTogglePlaylist = { viewModel.togglePlaylistEnabled(it) },
                                        onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                        onSyncAllEpg = { viewModel.syncAllEpg() },
                                        onDeleteEpgSource = { viewModel.deleteEpgSource(it) },
                                        onBuildBackupJson = { viewModel.buildBackupJson() },
                                        onImportBackupJson = { viewModel.importBackupJson(it) },
                                        onNotify = { viewModel.notifyMessage(it) }
                                    )
                                }

                                AppSection.SETTINGS -> {
                                    SettingsScreen(
                                        settings = settings,
                                        onSetDisplayMode = { viewModel.setDisplayMode(it) },
                                        onSetBufferProfile = { viewModel.setBufferProfile(it) },
                                        onSetDecoderMode = { viewModel.setDecoderMode(it) },
                                        onSetAspectMode = { viewModel.setAspectMode(it) },
                                        onSetEpgOffset = { viewModel.setEpgOffsetHours(it) },
                                        onSetAutoPlayLast = { viewModel.setAutoPlayLastChannel(it) },
                                        onSetShowClock = { viewModel.setShowClockOverlay(it) },
                                        onSaveUserAgent = { viewModel.setCustomUserAgent(it) },
                                        onClearEpgCache = { viewModel.clearEpgCache() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Global Non-Blocking Sync Status Pill
        AnimatedVisibility(
            visible = uiState.isSyncing,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            Surface(
                color = MidnightSurface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = ElectricCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = uiState.syncStatusText.ifBlank { "Menyinkronkan…" },
                        style = MaterialTheme.typography.bodySmall,
                        color = IceWhite
                    )
                }
            }
        }
    }

    // Add / Edit Playlist Modal
    if (uiState.showAddPlaylistSheet) {
        AddPlaylistDialog(
            editingPlaylist = uiState.editingPlaylist,
            onDismiss = { viewModel.setShowAddPlaylistSheet(false) },
            onSaveM3uUrl = { name, url, epg, ua, autoLoad ->
                viewModel.saveM3uUrlPlaylist(name, url, epg, ua, autoLoad)
            },
            onAddLocalM3u = { name, uri, content, epg ->
                viewModel.addLocalM3uPlaylist(name, uri, content, epg)
            },
            onSaveXtream = { name, srv, user, pass, fmt, epg, autoLoad ->
                viewModel.saveXtreamPlaylist(name, srv, user, pass, fmt, epg, autoLoad)
            },
            onSaveStalker = { name, portal, mac, epg, autoLoad ->
                viewModel.saveStalkerPlaylist(name, portal, mac, epg, autoLoad)
            },
            onUpdateExisting = { updated, autoLoad ->
                viewModel.updateExistingPlaylist(updated, autoLoad)
            }
        )
    }

    // Add EPG Source Modal
    if (uiState.showAddEpgDialog) {
        AddEpgSourceDialog(
            onDismiss = { viewModel.setShowAddEpgDialog(false) },
            onSave = { name, url -> viewModel.addEpgSource(name, url) }
        )
    }

    // Audio & Subtitle Track Selection Dialog
    if (uiState.showTrackDialog) {
        TrackSelectionDialog(
            audioTracks = telemetry.audioTracks,
            subtitleTracks = telemetry.subtitleTracks,
            onSelectAudio = { viewModel.selectAudioTrack(it) },
            onSelectSubtitle = { viewModel.selectSubtitleTrack(it) },
            onDismiss = { viewModel.setShowTrackDialog(false) }
        )
    }
}

@Composable
private fun TrackSelectionDialog(
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text("Audio & Subtitle", style = MaterialTheme.typography.titleLarge, color = IceWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Trek Audio", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                if (audioTracks.isEmpty()) {
                    Text("Default stream audio", style = MaterialTheme.typography.bodySmall, color = SilverText)
                } else {
                    audioTracks.forEach { track ->
                        TrackRow(
                            label = track.label,
                            selected = track.isSelected,
                            onClick = { onSelectAudio(track) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                Spacer(Modifier.height(6.dp))

                Text("Subtitle / CC", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                TrackRow(
                    label = "Nonaktif",
                    selected = subtitleTracks.none { it.isSelected },
                    onClick = { onSelectSubtitle(null) }
                )
                subtitleTracks.forEach { track ->
                    TrackRow(
                        label = track.label,
                        selected = track.isSelected,
                        onClick = { onSelectSubtitle(track) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Selesai", color = ElectricCyan)
            }
        }
    )
}

@Composable
private fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(8.dp), selected = selected, onClick = onClick)
            .background(if (selected) CyanGlowSurface else SlateCard)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) ElectricCyan else IceWhite
        )
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun TvScrollableNavigationRail(
    activeSection: AppSection,
    playlistsCount: Int,
    onSelectSection: (AppSection) -> Unit
) {
    val railScroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .width(70.dp)
            .fillMaxHeight()
            .background(MidnightSurface)
            .padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Compact Brand Header so all 6 destinations fit comfortably on 360dp+ heights
        Image(
            painter = painterResource(id = R.drawable.ic_c4c4_logo),
            contentDescription = "C4C4-TV Pro",
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Text(
            text = "C4C4",
            fontSize = 9.sp,
            lineHeight = 11.sp,
            color = ElectricCyan,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = SlateBorder.copy(alpha = 0.45f))
        Spacer(Modifier.height(4.dp))

        // Vertically scrollable destination list so Playlist & Setelan are NEVER clipped
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(railScroll),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            tvRailDestinations.forEach { dest ->
                val selected = activeSection == dest.section
                val labelText = if (dest.section == AppSection.PLAYLISTS && playlistsCount > 0) {
                    "List($playlistsCount)"
                } else {
                    dest.shortLabel
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .tvFocusable(
                            shape = RoundedCornerShape(10.dp),
                            selected = selected,
                            onClick = { onSelectSection(dest.section) }
                        )
                        .background(if (selected) CyanGlowSurface else Color.Transparent)
                        .padding(horizontal = 2.dp, vertical = 5.dp)
                        .testTag("rail_${dest.section.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.shortLabel,
                        tint = if (selected) ElectricCyan else SilverText,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = labelText,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        color = if (selected) ElectricCyan else DimSlateText,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Scroll cue button if viewport is ultra-short (e.g. split screen)
        if (railScroll.maxValue > 0) {
            val canScrollDown = railScroll.value < railScroll.maxValue
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp)
                    .tvFocusable(
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            scope.launch {
                                railScroll.animateScrollTo(if (canScrollDown) railScroll.maxValue else 0)
                            }
                        }
                    )
                    .background(SlateCard)
                    .padding(vertical = 3.dp)
                    .testTag("rail_scroll_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (canScrollDown) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = if (canScrollDown) "Gulir menu bawah" else "Gulir menu atas",
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

