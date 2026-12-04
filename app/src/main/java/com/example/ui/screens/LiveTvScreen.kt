package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.GroupSummary
import com.example.data.prefs.DisplayMode
import com.example.data.prefs.PlayerSettings
import com.example.player.PlaybackTelemetry
import com.example.ui.MainUiState
import com.example.ui.SpecialGroups
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FastJumpSliderBar
import com.example.ui.components.LiveVideoSurface
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TimeFormatters
import com.example.ui.components.TvQuickActionChip
import com.example.ui.components.tvFocusable
import kotlinx.coroutines.launch
import com.example.ui.theme.CatchUpEmerald
import com.example.ui.theme.CyanGlowSurface
import com.example.ui.theme.DimSlateText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.WarningAmber

@Composable
fun LiveTvScreen(
    uiState: MainUiState,
    channels: List<ChannelEntity>,
    allChannelsCount: Int,
    favoritesCount: Int,
    recentsCount: Int,
    catchUpCount: Int,
    groups: List<GroupSummary>,
    epgMap: Map<String, List<EpgProgramEntity>>,
    settings: PlayerSettings,
    exoPlayer: ExoPlayer,
    playerVersion: Int,
    telemetry: PlaybackTelemetry,
    onSelectGroup: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onFocusChannel: (ChannelEntity) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onEnterFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenTracks: () -> Unit,
    onReturnToLive: () -> Unit,
    onRetryStream: () -> Unit,
    onOpenAddPlaylist: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSettings: () -> Unit,
    playlistsCount: Int,
    onReloadPlaylists: () -> Unit,
    onToggleTvMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTvOrWide = when (settings.displayMode) {
            DisplayMode.TV_STB -> true
            DisplayMode.MOBILE -> false
            DisplayMode.AUTO -> maxWidth >= 680.dp
        }
        if (isTvOrWide) {
            TiviMateThreePaneLayout(
                uiState = uiState,
                channels = channels,
                allChannelsCount = allChannelsCount,
                favoritesCount = favoritesCount,
                recentsCount = recentsCount,
                catchUpCount = catchUpCount,
                groups = groups,
                epgMap = epgMap,
                settings = settings,
                exoPlayer = exoPlayer,
                playerVersion = playerVersion,
                telemetry = telemetry,
                onSelectGroup = onSelectGroup,
                onSearchChange = onSearchChange,
                onFocusChannel = onFocusChannel,
                onPlayChannel = onPlayChannel,
                onPlayCatchUp = onPlayCatchUp,
                onToggleFavorite = onToggleFavorite,
                onEnterFullscreen = onEnterFullscreen,
                onTogglePlayPause = onTogglePlayPause,
                onCycleAspect = onCycleAspect,
                onOpenTracks = onOpenTracks,
                onReturnToLive = onReturnToLive,
                onRetryStream = onRetryStream,
                onOpenAddPlaylist = onOpenAddPlaylist,
                onOpenPlaylists = onOpenPlaylists,
                onOpenSettings = onOpenSettings,
                playlistsCount = playlistsCount,
                onReloadPlaylists = onReloadPlaylists,
                onToggleTvMode = onToggleTvMode
            )
        } else if (allChannelsCount == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightSurface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("C4C4-TV Pro", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    TextButton(
                        onClick = onToggleTvMode,
                        modifier = Modifier.testTag("toggle_tv_preview_button")
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mode TV / STB", color = ElectricCyan)
                    }
                }
                EmptyStatePanel(
                    title = "Selamat Datang di C4C4-TV Pro",
                    subtitle = "Tambahkan playlist M3U/M3U8, File Lokal, Xtream Codes, atau Stalker MAC tanpa batas untuk mulai menonton TV langsung, EPG & Catch-Up.",
                    actionLabel = "Tambah Playlist Pertama",
                    onAction = onOpenAddPlaylist,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("empty_tv_add_playlist")
                )
            }
        } else {
            MobilePortraitTvLayout(
                uiState = uiState,
                channels = channels,
                allChannelsCount = allChannelsCount,
                favoritesCount = favoritesCount,
                recentsCount = recentsCount,
                catchUpCount = catchUpCount,
                groups = groups,
                epgMap = epgMap,
                settings = settings,
                exoPlayer = exoPlayer,
                playerVersion = playerVersion,
                telemetry = telemetry,
                onSelectGroup = onSelectGroup,
                onSearchChange = onSearchChange,
                onPlayChannel = onPlayChannel,
                onToggleFavorite = onToggleFavorite,
                onEnterFullscreen = onEnterFullscreen,
                onTogglePlayPause = onTogglePlayPause,
                onCycleAspect = onCycleAspect,
                onOpenTracks = onOpenTracks,
                onReturnToLive = onReturnToLive,
                onRetryStream = onRetryStream,
                onToggleTvMode = onToggleTvMode
            )
        }
    }
}

@Composable
private fun TiviMateThreePaneLayout(
    uiState: MainUiState,
    channels: List<ChannelEntity>,
    allChannelsCount: Int,
    favoritesCount: Int,
    recentsCount: Int,
    catchUpCount: Int,
    groups: List<GroupSummary>,
    epgMap: Map<String, List<EpgProgramEntity>>,
    settings: PlayerSettings,
    exoPlayer: ExoPlayer,
    playerVersion: Int,
    telemetry: PlaybackTelemetry,
    onSelectGroup: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onFocusChannel: (ChannelEntity) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onEnterFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenTracks: () -> Unit,
    onReturnToLive: () -> Unit,
    onRetryStream: () -> Unit,
    onOpenAddPlaylist: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSettings: () -> Unit,
    playlistsCount: Int,
    onReloadPlaylists: () -> Unit,
    onToggleTvMode: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val groupListState = rememberLazyListState()
    val channelListState = rememberLazyListState()

    LaunchedEffect(uiState.selectedGroup, uiState.searchQuery) {
        channelListState.scrollToItem(0)
    }

    val fixedGroupRowsCount = 4 + (if (catchUpCount > 0) 1 else 0)
    val totalGroupRows = fixedGroupRowsCount + groups.size

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // PANE 1: TiviMate Categories / Groups Column + Fast-Jump Slider
        Column(
            modifier = Modifier
                .width(196.dp)
                .fillMaxHeight()
                .background(MidnightSurface)
                .padding(vertical = 8.dp, horizontal = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "KATEGORI",
                    style = MaterialTheme.typography.labelMedium,
                    color = DimSlateText
                )
                if (groups.isNotEmpty()) {
                    Text(
                        text = "${groups.size} grup",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }
            LazyColumn(
                state = groupListState,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("group_list_wide")
            ) {
                item {
                    GroupSidebarRow(
                        label = "Semua Saluran",
                        count = allChannelsCount,
                        selected = uiState.selectedGroup == SpecialGroups.ALL,
                        onClick = { onSelectGroup(SpecialGroups.ALL) }
                    )
                }
                item {
                    GroupSidebarRow(
                        label = "Favorit",
                        count = favoritesCount,
                        selected = uiState.selectedGroup == SpecialGroups.FAVORITES,
                        accentColor = WarningAmber,
                        onClick = { onSelectGroup(SpecialGroups.FAVORITES) }
                    )
                }
                item {
                    GroupSidebarRow(
                        label = "Terakhir Ditonton",
                        count = recentsCount,
                        selected = uiState.selectedGroup == SpecialGroups.RECENT,
                        onClick = { onSelectGroup(SpecialGroups.RECENT) }
                    )
                }
                if (catchUpCount > 0) {
                    item {
                        GroupSidebarRow(
                            label = "Catch-Up TV",
                            count = catchUpCount,
                            selected = uiState.selectedGroup == SpecialGroups.CATCHUP,
                            accentColor = CatchUpEmerald,
                            onClick = { onSelectGroup(SpecialGroups.CATCHUP) }
                        )
                    }
                }
                item {
                    HorizontalDivider(
                        color = SlateBorder.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(groups, key = { it.groupTitle }) { grp ->
                    GroupSidebarRow(
                        label = grp.groupTitle,
                        count = grp.count,
                        selected = uiState.selectedGroup == grp.groupTitle,
                        onClick = { onSelectGroup(grp.groupTitle) }
                    )
                }
            }

            if (groups.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FastJumpSliderBar(
                    currentIndex = groupListState.firstVisibleItemIndex,
                    totalCount = totalGroupRows,
                    compact = true,
                    onJumpToIndex = { targetIdx ->
                        coroutineScope.launch {
                            groupListState.scrollToItem(targetIdx.coerceIn(0, (totalGroupRows - 1).coerceAtLeast(0)))
                        }
                    },
                    onJumpToBottom = {
                        coroutineScope.launch {
                            groupListState.scrollToItem((totalGroupRows - 1).coerceAtLeast(0))
                        }
                        groups.lastOrNull()?.let { onSelectGroup(it.groupTitle) }
                    },
                    testTagPrefix = "group_fast_jump"
                )
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(SlateBorder.copy(alpha = 0.6f))
        )

        // PANE 2: Channel List with EPG Progress Bars + Fast-Jump Slider
        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    ChannelSearchBox(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchChange
                    )
                }
                IconButton(
                    onClick = onReloadPlaylists,
                    modifier = Modifier.testTag("tv_quick_reload_playlists")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload Playlist", tint = SilverText)
                }
                IconButton(
                    onClick = onOpenAddPlaylist,
                    modifier = Modifier.testTag("tv_quick_add_playlist")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Playlist", tint = ElectricCyan)
                }
                IconButton(
                    onClick = onOpenPlaylists,
                    modifier = Modifier.testTag("tv_quick_manage_playlists")
                ) {
                    Icon(Icons.Default.PlaylistPlay, contentDescription = "Kelola atau Hapus Playlist", tint = WarningAmber)
                }
            }
            Spacer(Modifier.height(6.dp))
            if (allChannelsCount == 0) {
                EmptyStatePanel(
                    title = "Playlist Belum Ditambahkan",
                    subtitle = "Tambah playlist M3U, M3U8, Xtream Codes, atau Stalker MAC untuk mengisi daftar saluran TV & EPG.",
                    actionLabel = "+ Tambah Playlist",
                    onAction = onOpenAddPlaylist,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("empty_tv_add_playlist")
                )
            } else if (channels.isEmpty()) {
                EmptyStatePanel(
                    title = "Tidak Ada Saluran",
                    subtitle = "Coba pilih kategori lain atau hapus kata kunci pencarian.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = channelListState,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("channel_list_wide")
                ) {
                    items(channels, key = { it.id }) { ch ->
                        val programs = epgMap[ch.tvgId.lowercase()]
                        val nowMs = System.currentTimeMillis()
                        val currentProg = TimeFormatters.findCurrentProgram(programs, nowMs)
                        TiviMateChannelRow(
                            channel = ch,
                            currentProgram = currentProg,
                            isPlaying = uiState.activeChannel?.id == ch.id,
                            isPreviewed = uiState.previewChannel?.id == ch.id,
                            onFocused = { onFocusChannel(ch) },
                            onClick = { onPlayChannel(ch) },
                            onToggleFavorite = { onToggleFavorite(ch) }
                        )
                    }
                }

                if (channels.size > 4) {
                    Spacer(Modifier.height(6.dp))
                    FastJumpSliderBar(
                        currentIndex = channelListState.firstVisibleItemIndex,
                        totalCount = channels.size,
                        compact = false,
                        onJumpToIndex = { targetIdx ->
                            coroutineScope.launch {
                                channelListState.scrollToItem(targetIdx.coerceIn(0, (channels.size - 1).coerceAtLeast(0)))
                            }
                        },
                        onJumpToBottom = {
                            val bottomIdx = (channels.size - 1).coerceAtLeast(0)
                            coroutineScope.launch {
                                channelListState.scrollToItem(bottomIdx)
                            }
                            channels.lastOrNull()?.let { onFocusChannel(it) }
                        },
                        testTagPrefix = "channel_fast_jump"
                    )
                }
            }
        }

        // PANE 3: Top-Right Live PiP Video Preview + Always-Visible TV/STB Quick Menu + EPG Inspector
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight()
                .background(MidnightSurface.copy(alpha = 0.65f))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // TV / STB Quick Menu Bar (Always Visible: Playlist Add/Del, Settings, Mode HP)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadgePill(
                    text = "TV/STB",
                    containerColor = CyanGlowSurface,
                    contentColor = ElectricCyan,
                    dotColor = ElectricCyan
                )
                Text(
                    text = TimeFormatters.formatClock(System.currentTimeMillis()),
                    style = MaterialTheme.typography.labelMedium,
                    color = SilverText
                )
                TvQuickActionChip(
                    label = if (playlistsCount > 0) "Playlist ($playlistsCount)" else "+ Playlist",
                    icon = Icons.Default.PlaylistPlay,
                    contentDescription = "Tambah, Edit, atau Hapus Playlist",
                    accentColor = ElectricCyan,
                    highlighted = playlistsCount == 0,
                    onClick = onOpenPlaylists,
                    modifier = Modifier.testTag("tv_header_playlists_button")
                )
                TvQuickActionChip(
                    label = "Setelan",
                    icon = Icons.Default.Settings,
                    contentDescription = "Buka Menu Setelan",
                    accentColor = ElectricCyan,
                    highlighted = false,
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("tv_header_settings_button")
                )
                TvQuickActionChip(
                    label = "Mode HP",
                    icon = Icons.Default.Smartphone,
                    contentDescription = "Beralih ke Mode HP",
                    accentColor = SilverText,
                    highlighted = false,
                    onClick = onToggleTvMode,
                    modifier = Modifier.testTag("toggle_tv_preview_button")
                )
            }

            // PiP Live Video Window
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .tvFocusable(
                        shape = RoundedCornerShape(14.dp),
                        onClick = onEnterFullscreen
                    )
                    .testTag("pip_video_preview")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LiveVideoSurface(
                        exoPlayer = exoPlayer,
                        playerVersion = playerVersion,
                        aspectMode = settings.aspectMode,
                        telemetry = telemetry,
                        activeChannel = uiState.activeChannel,
                        onRetry = onRetryStream,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Floating Top Badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (telemetry.hasActiveStream) {
                            StatusBadgePill(
                                text = if (telemetry.isCatchUp) "CATCH-UP" else "LIVE",
                                containerColor = if (telemetry.isCatchUp) CatchUpEmerald.copy(alpha = 0.9f)
                                else LiveCrimson.copy(alpha = 0.9f),
                                dotColor = IceWhite
                            )
                        }
                        if (telemetry.resolutionBadge.isNotBlank()) {
                            StatusBadgePill(
                                text = telemetry.resolutionBadge,
                                containerColor = ObsidianBg.copy(alpha = 0.78f),
                                contentColor = ElectricCyan
                            )
                        }
                        if (telemetry.formatBadge.isNotBlank()) {
                            StatusBadgePill(
                                text = telemetry.formatBadge,
                                containerColor = ObsidianBg.copy(alpha = 0.78f),
                                contentColor = SilverText
                            )
                        }
                    }

                    // Bottom Mini Control Bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.88f))
                                )
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play atau Jeda",
                                    tint = IceWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onOpenTracks,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Subtitles,
                                    contentDescription = "Audio dan Subtitle",
                                    tint = IceWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onCycleAspect,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AspectRatio,
                                    contentDescription = "Rasio Layar",
                                    tint = IceWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (telemetry.isCatchUp) {
                                TextButton(onClick = onReturnToLive) {
                                    Text("LIVE", color = LiveCrimson, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        IconButton(
                            onClick = onEnterFullscreen,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Layar Penuh",
                                tint = ElectricCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Detailed EPG & Catch-Up Inspector for Focused/Active Channel
            val inspected = uiState.previewChannel ?: uiState.activeChannel
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (inspected == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Panel Info EPG & Catch-Up",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Gunakan remote D-Pad (Atas/Bawah/OK) atau sentuh saluran untuk memutar pratinjau langsung, melihat jadwal acara, dan memutar ulang Catch-Up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                } else {
                    val nowMs = System.currentTimeMillis()
                    val programs = remember(inspected.id, epgMap, uiState.previewChannelPrograms) {
                        uiState.previewChannelPrograms.ifEmpty {
                            epgMap[inspected.tvgId.lowercase()].orEmpty()
                        }
                    }
                    val current = TimeFormatters.findCurrentProgram(programs, nowMs)
                    val upcomingAndPast = programs.filter { it.id != current?.id }.take(12)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChannelLogoBox(name = inspected.name, logoUrl = inspected.logoUrl, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${inspected.channelNumber}. ${inspected.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IceWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = inspected.groupTitle + if (inspected.supportsCatchUp) " • Arsip ${inspected.catchupDays} Hari" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (inspected.supportsCatchUp) CatchUpEmerald else SilverText,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(inspected) }) {
                                Icon(
                                    imageVector = if (inspected.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "Favorit",
                                    tint = if (inspected.isFavorite) WarningAmber else SilverText
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (current != null) {
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${TimeFormatters.formatClock(current.startTimeMs)} – ${TimeFormatters.formatClock(current.endTimeMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverText
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { TimeFormatters.programProgress(current, nowMs) },
                                color = ElectricCyan,
                                trackColor = SlateBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                            if (current.description.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = current.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = "Informasi EPG tidak tersedia untuk saluran ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = DimSlateText
                            )
                        }

                        if (upcomingAndPast.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(upcomingAndPast, key = { it.id }) { prog ->
                                    val isPast = prog.endTimeMs < nowMs
                                    val canReplay = isPast && inspected.supportsCatchUp
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tvFocusable(
                                                shape = RoundedCornerShape(8.dp),
                                                onClick = {
                                                    if (canReplay) onPlayCatchUp(inspected, prog)
                                                    else onPlayChannel(inspected)
                                                }
                                            )
                                            .background(SlateCardElevated.copy(alpha = 0.5f))
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = TimeFormatters.formatClock(prog.startTimeMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (canReplay) CatchUpEmerald else DimSlateText
                                        )
                                        Text(
                                            text = prog.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IceWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (canReplay) {
                                            Icon(
                                                imageVector = Icons.Default.Replay,
                                                contentDescription = "Putar Catch-Up",
                                                tint = CatchUpEmerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobilePortraitTvLayout(
    uiState: MainUiState,
    channels: List<ChannelEntity>,
    allChannelsCount: Int,
    favoritesCount: Int,
    recentsCount: Int,
    catchUpCount: Int,
    groups: List<GroupSummary>,
    epgMap: Map<String, List<EpgProgramEntity>>,
    settings: PlayerSettings,
    exoPlayer: ExoPlayer,
    playerVersion: Int,
    telemetry: PlaybackTelemetry,
    onSelectGroup: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onEnterFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenTracks: () -> Unit,
    onReturnToLive: () -> Unit,
    onRetryStream: () -> Unit,
    onToggleTvMode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Top 16:9 Live Video Player
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
        ) {
            LiveVideoSurface(
                exoPlayer = exoPlayer,
                playerVersion = playerVersion,
                aspectMode = settings.aspectMode,
                telemetry = telemetry,
                activeChannel = uiState.activeChannel,
                onRetry = onRetryStream,
                modifier = Modifier.fillMaxSize()
            )

            // Top Badges
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (telemetry.hasActiveStream) {
                    StatusBadgePill(
                        text = if (telemetry.isCatchUp) "CATCH-UP" else "LIVE",
                        containerColor = if (telemetry.isCatchUp) CatchUpEmerald.copy(alpha = 0.9f)
                        else LiveCrimson.copy(alpha = 0.9f),
                        dotColor = IceWhite
                    )
                }
                if (telemetry.resolutionBadge.isNotBlank()) {
                    StatusBadgePill(
                        text = telemetry.resolutionBadge,
                        containerColor = ObsidianBg.copy(alpha = 0.78f),
                        contentColor = ElectricCyan
                    )
                }
                if (telemetry.formatBadge.isNotBlank()) {
                    StatusBadgePill(
                        text = telemetry.formatBadge,
                        containerColor = ObsidianBg.copy(alpha = 0.78f),
                        contentColor = SilverText
                    )
                }
            }

            // Bottom Mini Controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.9f)))
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = uiState.activeChannel?.name ?: "C4C4-TV Pro",
                    style = MaterialTheme.typography.titleSmall,
                    color = IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (telemetry.isCatchUp) {
                        TextButton(onClick = onReturnToLive) {
                            Text("LIVE", color = LiveCrimson, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(onClick = onTogglePlayPause) {
                        Icon(
                            imageVector = if (telemetry.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play atau Jeda",
                            tint = IceWhite
                        )
                    }
                    IconButton(onClick = onOpenTracks) {
                        Icon(
                            imageVector = Icons.Default.Subtitles,
                            contentDescription = "Audio dan Subtitle",
                            tint = IceWhite
                        )
                    }
                    IconButton(onClick = onCycleAspect) {
                        Icon(
                            imageVector = Icons.Default.AspectRatio,
                            contentDescription = "Rasio Layar",
                            tint = IceWhite
                        )
                    }
                    IconButton(onClick = onToggleTvMode) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = "Mode TV / STB",
                            tint = ElectricCyan
                        )
                    }
                    IconButton(
                        onClick = onEnterFullscreen,
                        modifier = Modifier.testTag("mobile_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Layar Penuh",
                            tint = ElectricCyan
                        )
                    }
                }
            }
        }

        // Search & Group Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            ChannelSearchBox(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GroupChip("Semua ($allChannelsCount)", uiState.selectedGroup == SpecialGroups.ALL) {
                    onSelectGroup(SpecialGroups.ALL)
                }
                GroupChip("Favorit ($favoritesCount)", uiState.selectedGroup == SpecialGroups.FAVORITES) {
                    onSelectGroup(SpecialGroups.FAVORITES)
                }
                if (recentsCount > 0) {
                    GroupChip("Terakhir ($recentsCount)", uiState.selectedGroup == SpecialGroups.RECENT) {
                        onSelectGroup(SpecialGroups.RECENT)
                    }
                }
                if (catchUpCount > 0) {
                    GroupChip("Catch-Up ($catchUpCount)", uiState.selectedGroup == SpecialGroups.CATCHUP) {
                        onSelectGroup(SpecialGroups.CATCHUP)
                    }
                }
                groups.forEach { g ->
                    GroupChip("${g.groupTitle} (${g.count})", uiState.selectedGroup == g.groupTitle) {
                        onSelectGroup(g.groupTitle)
                    }
                }
            }
        }

        // Channel List + Fast-Jump Slider
        val mobileListState = rememberLazyListState()
        val mobileScope = rememberCoroutineScope()
        LaunchedEffect(uiState.selectedGroup, uiState.searchQuery) {
            mobileListState.scrollToItem(0)
        }

        if (channels.isEmpty()) {
            EmptyStatePanel(
                title = "Saluran Tidak Ditemukan",
                subtitle = "Coba kategori lain atau bersihkan pencarian."
            )
        } else {
            LazyColumn(
                state = mobileListState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("channel_list_mobile")
            ) {
                items(channels, key = { it.id }) { ch ->
                    val currentProg = TimeFormatters.findCurrentProgram(
                        epgMap[ch.tvgId.lowercase()],
                        System.currentTimeMillis()
                    )
                    TiviMateChannelRow(
                        channel = ch,
                        currentProgram = currentProg,
                        isPlaying = uiState.activeChannel?.id == ch.id,
                        isPreviewed = false,
                        onFocused = {},
                        onClick = { onPlayChannel(ch) },
                        onToggleFavorite = { onToggleFavorite(ch) }
                    )
                }
            }

            if (channels.size > 10) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightSurface)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    FastJumpSliderBar(
                        currentIndex = mobileListState.firstVisibleItemIndex,
                        totalCount = channels.size,
                        compact = false,
                        onJumpToIndex = { idx ->
                            mobileScope.launch {
                                mobileListState.scrollToItem(idx.coerceIn(0, (channels.size - 1).coerceAtLeast(0)))
                            }
                        },
                        onJumpToBottom = {
                            mobileScope.launch {
                                mobileListState.scrollToItem((channels.size - 1).coerceAtLeast(0))
                            }
                        },
                        testTagPrefix = "mobile_channel_fast_jump"
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupSidebarRow(
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color = ElectricCyan,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(
                shape = RoundedCornerShape(9.dp),
                selected = selected,
                onClick = onClick
            )
            .background(if (selected) CyanGlowSurface else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) accentColor else IceWhite,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accentColor else DimSlateText
        )
    }
}

@Composable
private fun GroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = SlateCard,
            labelColor = SilverText,
            selectedContainerColor = CyanGlowSurface,
            selectedLabelColor = ElectricCyan
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = SlateBorder,
            selectedBorderColor = ElectricCyan
        )
    )
}

@Composable
private fun ChannelSearchBox(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Cari saluran atau nomor…", color = DimSlateText, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SilverText, modifier = Modifier.size(18.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", tint = SilverText, modifier = Modifier.size(18.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricCyan,
            unfocusedBorderColor = SlateBorder,
            focusedContainerColor = SlateCard,
            unfocusedContainerColor = SlateCard,
            focusedTextColor = IceWhite,
            unfocusedTextColor = IceWhite
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("channel_search_input")
    )
}

@Composable
fun TiviMateChannelRow(
    channel: ChannelEntity,
    currentProgram: EpgProgramEntity?,
    isPlaying: Boolean,
    isPreviewed: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val bgColor = when {
        isPlaying -> CyanGlowSurface
        isPreviewed -> SlateCardElevated
        else -> SlateCard
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(
                shape = RoundedCornerShape(10.dp),
                selected = isPlaying,
                onFocused = onFocused,
                onClick = onClick
            )
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Indicator Bar
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isPlaying) ElectricCyan else Color.Transparent)
        )

        // Channel Number (Monospace)
        Text(
            text = channel.channelNumber.toString().padStart(3, '0'),
            style = MaterialTheme.typography.labelMedium,
            color = if (isPlaying) ElectricCyan else DimSlateText,
            modifier = Modifier.width(32.dp)
        )

        ChannelLogoBox(name = channel.name, logoUrl = channel.logoUrl, size = 38.dp)

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isPlaying) ElectricCyan else IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (channel.supportsCatchUp) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Mendukung Catch-Up",
                        tint = CatchUpEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (currentProgram != null) {
                val now = System.currentTimeMillis()
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${TimeFormatters.formatClock(currentProgram.startTimeMs)} • ${currentProgram.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { TimeFormatters.programProgress(currentProgram, now) },
                    color = if (isPlaying) ElectricCyan else ElectricCyan.copy(alpha = 0.65f),
                    trackColor = SlateBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            } else {
                Text(
                    text = channel.groupTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = DimSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = "Favoritkan ${channel.name}",
                tint = if (channel.isFavorite) WarningAmber else DimSlateText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
