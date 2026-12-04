package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.IptvRepository
import com.example.data.local.C4C4Database
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpgSourceEntity
import com.example.data.local.GroupSummary
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.prefs.BufferProfile
import com.example.data.prefs.DecoderMode
import com.example.data.prefs.DisplayMode
import com.example.data.prefs.PlayerSettings
import com.example.data.prefs.PlayerSettingsRepository
import com.example.data.prefs.VideoAspectMode
import com.example.player.IptvPlayerController
import com.example.player.PlaybackTelemetry
import com.example.player.TrackOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppSection(val label: String) {
    TV("TV Langsung"),
    EPG("Panduan EPG"),
    CATCHUP("Catch-Up"),
    FAVORITES("Favorit"),
    PLAYLISTS("Playlist"),
    SETTINGS("Pengaturan")
}

object SpecialGroups {
    const val ALL = "__ALL__"
    const val FAVORITES = "__FAVORITES__"
    const val RECENT = "__RECENT__"
    const val CATCHUP = "__CATCHUP__"
}

data class MainUiState(
    val activeSection: AppSection = AppSection.TV,
    val selectedGroup: String = SpecialGroups.ALL,
    val searchQuery: String = "",
    val isFullscreen: Boolean = false,
    val showAddPlaylistSheet: Boolean = false,
    val editingPlaylist: PlaylistEntity? = null,
    val showAddEpgDialog: Boolean = false,
    val showTrackDialog: Boolean = false,
    val activeChannel: ChannelEntity? = null,
    val previewChannel: ChannelEntity? = null,
    val previewChannelPrograms: List<EpgProgramEntity> = emptyList(),
    val isSyncing: Boolean = false,
    val syncStatusText: String = "",
    val toastMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = C4C4Database.getInstance(application)
    private val repository = IptvRepository(application, database)
    private val settingsRepo = PlayerSettingsRepository(application)
    val playerController = IptvPlayerController(application, repository.okHttpClient)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val settings: StateFlow<PlayerSettings> = settingsRepo.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        PlayerSettings()
    )

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allChannels: StateFlow<List<ChannelEntity>> = repository.channels.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val favoriteChannels: StateFlow<List<ChannelEntity>> = repository.favoriteChannels.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val recentChannels: StateFlow<List<ChannelEntity>> = repository.recentChannels.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val groups: StateFlow<List<GroupSummary>> = repository.groups.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val epgSources: StateFlow<List<EpgSourceEntity>> = repository.epgSources.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val playbackTelemetry: StateFlow<PlaybackTelemetry> = playerController.telemetry

    // Window covering past 48h (for catch-up) to next 24h (for EPG timeline)
    private val epgWindowStart = System.currentTimeMillis() - 48L * 3600_000L
    private val epgWindowEnd = System.currentTimeMillis() + 24L * 3600_000L

    val epgProgramsByTvgId: StateFlow<Map<String, List<EpgProgramEntity>>> = combine(
        repository.observeEpgWindow(epgWindowStart, epgWindowEnd),
        settings
    ) { programs, cfg ->
        val offsetMs = cfg.epgOffsetHours * 3600_000L
        val adjusted = if (offsetMs == 0L) programs else programs.map {
            it.copy(startTimeMs = it.startTimeMs + offsetMs, endTimeMs = it.endTimeMs + offsetMs)
        }
        adjusted.groupBy { it.channelTvgId.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val filteredChannels: StateFlow<List<ChannelEntity>> = combine(
        allChannels,
        favoriteChannels,
        recentChannels,
        uiState
    ) { all, favs, recents, state ->
        val base = when (state.selectedGroup) {
            SpecialGroups.ALL -> all
            SpecialGroups.FAVORITES -> favs
            SpecialGroups.RECENT -> recents
            SpecialGroups.CATCHUP -> all.filter { it.supportsCatchUp }
            else -> all.filter { it.groupTitle == state.selectedGroup }
        }
        val query = state.searchQuery.trim()
        if (query.isBlank()) base
        else base.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.groupTitle.contains(query, ignoreCase = true) ||
                it.channelNumber.toString() == query
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Apply player engine settings reactively
        viewModelScope.launch {
            settings.collect { cfg ->
                playerController.applyEngineSettings(cfg.bufferProfile, cfg.decoderMode)
            }
        }

        // Periodic playback progress & clock refresh
        viewModelScope.launch {
            while (isActive) {
                if (playbackTelemetry.value.hasActiveStream) {
                    playerController.refreshProgress()
                }
                delay(1000L)
            }
        }

        // Auto-resume last watched channel if enabled
        viewModelScope.launch {
            val cfg = settingsRepo.settings.first()
            val channels = repository.channels.first()
            if (cfg.autoPlayLastChannel && cfg.lastChannelId > 0L) {
                val lastCh = channels.find { it.id == cfg.lastChannelId }
                if (lastCh != null) {
                    playChannel(lastCh, enterFullscreen = false)
                }
            } else if (channels.isNotEmpty()) {
                selectPreviewChannel(channels.first())
            }
        }
    }

    fun navigateTo(section: AppSection) {
        _uiState.update {
            it.copy(
                activeSection = section,
                isFullscreen = false,
                selectedGroup = if (section == AppSection.FAVORITES) SpecialGroups.FAVORITES else it.selectedGroup
            )
        }
    }

    fun selectGroup(groupKey: String) {
        _uiState.update { it.copy(selectedGroup = groupKey) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isFullscreen = fullscreen) }
    }

    fun setShowAddPlaylistSheet(show: Boolean) {
        _uiState.update {
            it.copy(
                showAddPlaylistSheet = show,
                editingPlaylist = if (!show) null else it.editingPlaylist
            )
        }
    }

    fun openEditPlaylist(playlist: PlaylistEntity) {
        _uiState.update {
            it.copy(
                editingPlaylist = playlist,
                showAddPlaylistSheet = true
            )
        }
    }

    fun setShowAddEpgDialog(show: Boolean) {
        _uiState.update { it.copy(showAddEpgDialog = show) }
    }

    fun setShowTrackDialog(show: Boolean) {
        _uiState.update { it.copy(showTrackDialog = show) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun selectPreviewChannel(channel: ChannelEntity) {
        _uiState.update { it.copy(previewChannel = channel) }
        loadProgramsForPreview(channel)
    }

    fun playChannel(channel: ChannelEntity, enterFullscreen: Boolean = false) {
        val currentActive = _uiState.value.activeChannel
        val currentTelemetry = playbackTelemetry.value
        if (currentActive?.id == channel.id &&
            !currentTelemetry.isCatchUp &&
            currentTelemetry.hasActiveStream &&
            currentTelemetry.errorMessage == null
        ) {
            // TiviMate signature behavior: tapping/pressing OK on already-playing channel enters fullscreen!
            if (enterFullscreen || !_uiState.value.isFullscreen) {
                _uiState.update { it.copy(isFullscreen = true) }
            }
            return
        }

        _uiState.update {
            it.copy(
                activeChannel = channel,
                previewChannel = channel,
                isFullscreen = enterFullscreen
            )
        }
        loadProgramsForPreview(channel)

        viewModelScope.launch {
            repository.markChannelWatched(channel.id)
            settingsRepo.setLastChannelId(channel.id)
            val ua = settings.value.customUserAgent
            val target = repository.resolveStreamTarget(channel, ua)
            playerController.playStream(
                channel = channel,
                resolvedUrl = target.url,
                defaultUserAgent = ua,
                detectedFormat = target.detectedFormat,
                isCatchUp = false
            )
        }
    }

    fun playCatchUpProgram(channel: ChannelEntity, program: EpgProgramEntity) {
        if (!channel.supportsCatchUp) {
            postToast("Saluran ${channel.name} tidak menyediakan arsip Catch-Up")
            return
        }
        _uiState.update {
            it.copy(
                activeChannel = channel,
                previewChannel = channel,
                activeSection = AppSection.TV,
                isFullscreen = true
            )
        }
        viewModelScope.launch {
            val catchUpUrl = repository.buildCatchUpPlaybackUrl(channel, program)
            playerController.playStream(
                channel = channel,
                resolvedUrl = catchUpUrl,
                defaultUserAgent = settings.value.customUserAgent,
                isCatchUp = true,
                catchUpTitle = program.title
            )
            postToast("Memutar Catch-Up: ${program.title}")
        }
    }

    fun returnToLive() {
        val ch = _uiState.value.activeChannel ?: return
        viewModelScope.launch {
            val ua = settings.value.customUserAgent
            val target = repository.resolveStreamTarget(ch, ua)
            playerController.playStream(
                channel = ch,
                resolvedUrl = target.url,
                defaultUserAgent = ua,
                detectedFormat = target.detectedFormat,
                isCatchUp = false
            )
            postToast("Kembali ke siaran LIVE • ${ch.name}")
        }
    }

    fun zapChannel(step: Int) {
        val list = filteredChannels.value.ifEmpty { allChannels.value }
        if (list.isEmpty()) return
        val currentId = _uiState.value.activeChannel?.id
        val idx = list.indexOfFirst { it.id == currentId }
        val nextIdx = if (idx < 0) 0 else (idx + step + list.size) % list.size
        playChannel(list[nextIdx], enterFullscreen = _uiState.value.isFullscreen)
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(channel)
            val nowFav = !channel.isFavorite
            _uiState.update { state ->
                state.copy(
                    activeChannel = if (state.activeChannel?.id == channel.id) {
                        state.activeChannel.copy(isFavorite = nowFav)
                    } else state.activeChannel,
                    previewChannel = if (state.previewChannel?.id == channel.id) {
                        state.previewChannel.copy(isFavorite = nowFav)
                    } else state.previewChannel
                )
            }
            postToast(if (nowFav) "${channel.name} ditambahkan ke Favorit" else "${channel.name} dihapus dari Favorit")
        }
    }

    fun saveM3uUrlPlaylist(
        name: String,
        url: String,
        epgUrl: String,
        userAgent: String,
        autoLoad: Boolean
    ) {
        runSyncTask(if (autoLoad) "Menyimpan & memuat M3U/M3U8…" else "Menyimpan playlist M3U…") {
            val saved = repository.savePlaylistOnly(
                type = PlaylistType.M3U_URL,
                name = name,
                url = url,
                epgUrl = epgUrl,
                userAgent = userAgent
            ).getOrThrow()
            _uiState.update { it.copy(showAddPlaylistSheet = false, editingPlaylist = null) }
            if (autoLoad) {
                val synced = repository.syncPlaylist(saved, settings.value.customUserAgent).getOrThrow()
                _uiState.update { it.copy(activeSection = AppSection.TV) }
                postToast("Tersimpan & dimuat: ${synced.channelCount} saluran dari ${synced.name}")
                if (synced.epgUrl.isNotBlank()) syncAllEpg(silent = true)
            } else {
                postToast("Playlist ${saved.name} disimpan. Ketuk Reload untuk memuat saluran.")
            }
        }
    }

    fun addLocalM3uPlaylist(name: String, uri: Uri, rawContent: String, epgUrl: String) {
        runSyncTask("Memproses file M3U lokal…") {
            val saved = repository.addAndSyncLocalM3uPlaylist(
                name = name,
                fileUri = uri,
                rawContent = rawContent,
                epgUrl = epgUrl,
                defaultUserAgent = settings.value.customUserAgent
            ).getOrThrow()
            _uiState.update { it.copy(showAddPlaylistSheet = false, editingPlaylist = null, activeSection = AppSection.TV) }
            postToast("Berhasil mengimpor ${saved.channelCount} saluran dari file lokal")
        }
    }

    fun saveXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        outputFormat: String,
        epgUrl: String,
        autoLoad: Boolean
    ) {
        runSyncTask(if (autoLoad) "Menyimpan & menghubungkan Xtream Codes…" else "Menyimpan akun Xtream Codes…") {
            val saved = repository.savePlaylistOnly(
                type = PlaylistType.XTREAM_CODES,
                name = name,
                url = serverUrl,
                username = username,
                password = password,
                outputFormat = outputFormat,
                epgUrl = epgUrl
            ).getOrThrow()
            _uiState.update { it.copy(showAddPlaylistSheet = false, editingPlaylist = null) }
            if (autoLoad) {
                val synced = repository.syncPlaylist(saved, settings.value.customUserAgent).getOrThrow()
                _uiState.update { it.copy(activeSection = AppSection.TV) }
                postToast("Xtream tersimpan & dimuat: ${synced.channelCount} saluran")
                syncAllEpg(silent = true)
            } else {
                postToast("Xtream ${saved.name} disimpan. Ketuk Reload kapan saja untuk memuat.")
            }
        }
    }

    fun saveStalkerPlaylist(
        name: String,
        portalUrl: String,
        macAddress: String,
        epgUrl: String,
        autoLoad: Boolean
    ) {
        runSyncTask(if (autoLoad) "Menyimpan & handshake Stalker MAC…" else "Menyimpan portal Stalker MAC…") {
            val saved = repository.savePlaylistOnly(
                type = PlaylistType.STALKER_MAC,
                name = name,
                url = portalUrl,
                macAddress = macAddress,
                epgUrl = epgUrl
            ).getOrThrow()
            _uiState.update { it.copy(showAddPlaylistSheet = false, editingPlaylist = null) }
            if (autoLoad) {
                val synced = repository.syncPlaylist(saved, settings.value.customUserAgent).getOrThrow()
                _uiState.update { it.copy(activeSection = AppSection.TV) }
                postToast("Stalker MAC terhubung: ${synced.channelCount} saluran dimuat")
            } else {
                postToast("Stalker MAC ${saved.macAddress} disimpan. Ketuk Reload untuk memuat saluran.")
            }
        }
    }

    fun updateExistingPlaylist(updated: PlaylistEntity, autoLoad: Boolean) {
        runSyncTask(if (autoLoad) "Menyimpan & memuat ulang ${updated.name}…" else "Menyimpan perubahan…") {
            val saved = repository.updatePlaylistDetails(updated).getOrThrow()
            _uiState.update { it.copy(showAddPlaylistSheet = false, editingPlaylist = null) }
            if (autoLoad) {
                val synced = repository.syncPlaylist(saved, settings.value.customUserAgent).getOrThrow()
                postToast("${synced.name} diperbarui (${synced.channelCount} saluran)")
            } else {
                postToast("Perubahan ${saved.name} disimpan")
            }
        }
    }

    fun syncPlaylist(playlist: PlaylistEntity) {
        runSyncTask("Memuat ulang ${playlist.name}…") {
            val updated = repository.syncPlaylist(playlist, settings.value.customUserAgent).getOrThrow()
            postToast("${updated.name} berhasil dimuat (${updated.channelCount} saluran)")
        }
    }

    fun reloadAllPlaylists() {
        runSyncTask("Memuat ulang semua playlist & EPG…") {
            val (count, channelsTotal) = repository.syncAllEnabledPlaylists(settings.value.customUserAgent).getOrThrow()
            repository.syncAllEpgSources(settings.value.customUserAgent)
            postToast("Reload selesai: $count playlist aktif ($channelsTotal saluran)")
        }
    }

    suspend fun buildBackupJson(): String = repository.exportPlaylistsConfigJson()

    fun importBackupJson(rawJson: String, autoReload: Boolean = true) {
        runSyncTask("Memuat konfigurasi backup playlist…") {
            val imported = repository.importPlaylistsConfigJson(rawJson).getOrThrow()
            if (imported == 0) {
                postToast("File backup tidak berisi playlist valid")
                return@runSyncTask
            }
            if (autoReload) {
                val (_, totalChannels) = repository.syncAllEnabledPlaylists(settings.value.customUserAgent).getOrThrow()
                postToast("Backup dimuat: $imported playlist ($totalChannels saluran)")
            } else {
                postToast("Backup dimuat: $imported playlist tersimpan")
            }
        }
    }

    fun notifyMessage(message: String) {
        postToast(message)
    }

    fun togglePlaylistEnabled(playlist: PlaylistEntity) {
        viewModelScope.launch { repository.togglePlaylistEnabled(playlist) }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            if (_uiState.value.activeChannel?.playlistId == playlist.id) {
                playerController.stopPlayback()
                _uiState.update { it.copy(activeChannel = null, previewChannel = null, isFullscreen = false) }
            }
            repository.deletePlaylist(playlist.id)
            postToast("Playlist ${playlist.name} dihapus")
        }
    }

    fun addEpgSource(name: String, url: String) {
        runSyncTask("Mengunduh jadwal EPG XMLTV…") {
            val count = repository.addEpgSource(name, url, settings.value.customUserAgent).getOrThrow()
            _uiState.update { it.copy(showAddEpgDialog = false) }
            postToast("EPG dimuat: $count jadwal acara")
        }
    }

    fun syncAllEpg(silent: Boolean = false) {
        runSyncTask("Menyinkronkan panduan EPG…", silentError = silent) {
            val count = repository.syncAllEpgSources(settings.value.customUserAgent).getOrThrow()
            if (!silent || count > 0) {
                postToast("EPG diperbarui: $count jadwal acara tersimpan")
            }
        }
    }

    fun deleteEpgSource(source: EpgSourceEntity) {
        viewModelScope.launch {
            repository.deleteEpgSource(source.id)
            postToast("Sumber EPG ${source.name} dihapus")
        }
    }

    fun clearEpgCache() {
        viewModelScope.launch {
            repository.clearEpgCache()
            postToast("Cache EPG dibersihkan")
        }
    }

    // Player & Settings Controls
    fun selectAudioTrack(option: TrackOption) = playerController.selectAudioTrack(option)
    fun selectSubtitleTrack(option: TrackOption?) = playerController.selectSubtitleTrack(option)

    fun cycleAspectMode() {
        viewModelScope.launch {
            val modes = VideoAspectMode.entries
            val next = modes[(modes.indexOf(settings.value.aspectMode) + 1) % modes.size]
            settingsRepo.setAspectMode(next)
            postToast("Rasio Layar: ${next.label}")
        }
    }

    fun setDisplayMode(mode: DisplayMode) {
        viewModelScope.launch {
            settingsRepo.setDisplayMode(mode)
            postToast("Mode tampilan: ${mode.label}")
        }
    }

    fun toggleTvStbPreviewMode() {
        val next = if (settings.value.displayMode == DisplayMode.TV_STB) {
            DisplayMode.AUTO
        } else {
            DisplayMode.TV_STB
        }
        setDisplayMode(next)
    }

    fun setBufferProfile(profile: BufferProfile) {
        viewModelScope.launch { settingsRepo.setBufferProfile(profile) }
    }

    fun setDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { settingsRepo.setDecoderMode(mode) }
    }

    fun setAspectMode(mode: VideoAspectMode) {
        viewModelScope.launch { settingsRepo.setAspectMode(mode) }
    }

    fun setEpgOffsetHours(offset: Int) {
        viewModelScope.launch { settingsRepo.setEpgOffsetHours(offset) }
    }

    fun setAutoPlayLastChannel(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoPlayLastChannel(enabled) }
    }

    fun setShowClockOverlay(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowClockOverlay(enabled) }
    }

    fun setCustomUserAgent(ua: String) {
        viewModelScope.launch {
            settingsRepo.setCustomUserAgent(ua)
            postToast("User-Agent disimpan")
        }
    }

    private fun loadProgramsForPreview(channel: ChannelEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val offsetMs = settings.value.epgOffsetHours * 3600_000L
            val list = repository.getProgramsForChannel(
                tvgId = channel.tvgId,
                fromMs = now - 24L * 3600_000L,
                toMs = now + 24L * 3600_000L
            ).map {
                if (offsetMs == 0L) it
                else it.copy(startTimeMs = it.startTimeMs + offsetMs, endTimeMs = it.endTimeMs + offsetMs)
            }
            _uiState.update { it.copy(previewChannelPrograms = list) }
        }
    }

    private fun runSyncTask(
        statusText: String,
        silentError: Boolean = false,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusText = statusText) }
            try {
                block()
            } catch (e: Exception) {
                if (!silentError) {
                    postToast(e.message ?: "Terjadi kesalahan saat menyinkronkan data")
                }
            } finally {
                _uiState.update { it.copy(isSyncing = false, syncStatusText = "") }
            }
        }
    }

    private fun postToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
