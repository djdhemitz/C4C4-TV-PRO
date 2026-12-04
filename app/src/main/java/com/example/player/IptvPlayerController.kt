package com.example.player

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import com.example.data.local.ChannelEntity
import com.example.data.prefs.BufferProfile
import com.example.data.prefs.DecoderMode
import com.example.data.prefs.PlayerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

data class PlaybackTelemetry(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasActiveStream: Boolean = false,
    val resolutionBadge: String = "",
    val fpsBadge: String = "",
    val formatBadge: String = "",
    val audioBadge: String = "",
    val isCatchUp: Boolean = false,
    val catchUpTitle: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList()
)

@OptIn(UnstableApi::class)
class IptvPlayerController(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private var currentBufferProfile: BufferProfile = BufferProfile.BALANCED
    private var currentDecoderMode: DecoderMode = DecoderMode.AUTO

    private val trackSelector = DefaultTrackSelector(context)
    private var _exoPlayer: ExoPlayer = buildExoPlayer(currentBufferProfile, currentDecoderMode)
    val exoPlayer: ExoPlayer
        get() = _exoPlayer

    private val _playerInstanceVersion = MutableStateFlow(0)
    val playerInstanceVersion: StateFlow<Int> = _playerInstanceVersion.asStateFlow()

    private val _telemetry = MutableStateFlow(PlaybackTelemetry())
    val telemetry: StateFlow<PlaybackTelemetry> = _telemetry.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _telemetry.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _telemetry.update { state ->
                state.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    errorMessage = if (playbackState == Player.STATE_READY) null else state.errorMessage
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val res = when {
                    videoSize.height >= 2160 -> "4K UHD"
                    videoSize.height >= 1440 -> "1440p"
                    videoSize.height >= 1080 -> "1080p FHD"
                    videoSize.height >= 720 -> "720p HD"
                    else -> "${videoSize.height}p SD"
                }
                _telemetry.update { it.copy(resolutionBadge = res) }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audioList = ArrayList<TrackOption>()
            val subList = ArrayList<TrackOption>()
            var fpsLabel = ""
            var audioInfo = ""

            tracks.groups.forEachIndexed { groupIndex, group ->
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        for (i in 0 until group.length) {
                            if (group.isTrackSelected(i)) {
                                val fmt = group.getTrackFormat(i)
                                if (fmt.frameRate > 0f) {
                                    fpsLabel = "${fmt.frameRate.toInt()}fps"
                                }
                            }
                        }
                    }

                    C.TRACK_TYPE_AUDIO -> {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val selected = group.isTrackSelected(i)
                            val lang = fmt.language?.uppercase() ?: "Track ${audioList.size + 1}"
                            val channels = when (fmt.channelCount) {
                                6 -> "5.1"
                                8 -> "7.1"
                                2 -> "Stereo"
                                1 -> "Mono"
                                else -> ""
                            }
                            val label = listOfNotNull(
                                fmt.label?.takeIf { it.isNotBlank() } ?: lang,
                                channels.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (selected) audioInfo = label
                            audioList.add(TrackOption(groupIndex, i, label, selected))
                        }
                    }

                    C.TRACK_TYPE_TEXT -> {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = fmt.label?.takeIf { it.isNotBlank() }
                                ?: fmt.language?.uppercase()
                                ?: "Subtitle ${subList.size + 1}"
                            subList.add(TrackOption(groupIndex, i, label, group.isTrackSelected(i)))
                        }
                    }
                }
            }

            _telemetry.update {
                it.copy(
                    fpsBadge = fpsLabel.ifBlank { it.fpsBadge },
                    audioBadge = audioInfo,
                    audioTracks = audioList,
                    subtitleTracks = subList
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val detail = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "Koneksi stream terputus atau timeout"
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    "Server stream menolak akses (HTTP Error)"
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                    "Format stream tidak dikenali atau manifest rusak"
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                    "Decoder gagal — coba ubah mode Decoder di Pengaturan"
                else -> error.localizedMessage ?: "Gagal memutar stream (${error.errorCodeName})"
            }
            _telemetry.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = detail
                )
            }
        }
    }

    init {
        _exoPlayer.addListener(playerListener)
    }

    fun applyEngineSettings(bufferProfile: BufferProfile, decoderMode: DecoderMode) {
        if (bufferProfile == currentBufferProfile && decoderMode == currentDecoderMode) return
        val wasPlaying = _exoPlayer.isPlaying
        val currentMedia = _exoPlayer.currentMediaItem
        val pos = _exoPlayer.currentPosition

        currentBufferProfile = bufferProfile
        currentDecoderMode = decoderMode

        _exoPlayer.removeListener(playerListener)
        _exoPlayer.release()

        _exoPlayer = buildExoPlayer(bufferProfile, decoderMode).also {
            it.addListener(playerListener)
            if (currentMedia != null) {
                it.setMediaItem(currentMedia)
                it.prepare()
                if (pos > 0L) it.seekTo(pos)
                it.playWhenReady = wasPlaying
            }
        }
        _playerInstanceVersion.update { it + 1 }
    }

    fun playStream(
        channel: ChannelEntity,
        resolvedUrl: String,
        defaultUserAgent: String,
        isCatchUp: Boolean = false,
        catchUpTitle: String = ""
    ) {
        val cleanUrl = resolvedUrl.trim()
        if (cleanUrl.isBlank()) {
            _telemetry.update { it.copy(errorMessage = "URL stream kosong") }
            return
        }

        val formatBadge = detectFormatBadge(cleanUrl)
        _telemetry.update {
            PlaybackTelemetry(
                isBuffering = true,
                hasActiveStream = true,
                formatBadge = formatBadge,
                isCatchUp = isCatchUp,
                catchUpTitle = catchUpTitle,
                errorMessage = null
            )
        }

        val ua = channel.httpUserAgent.ifBlank { defaultUserAgent }.ifBlank { PlayerSettings.DEFAULT_USER_AGENT }
        val headers = HashMap<String, String>()
        headers["User-Agent"] = ua
        if (channel.httpReferrer.isNotBlank()) {
            headers["Referer"] = channel.httpReferrer
        }

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(ua)
            .setDefaultRequestProperties(headers)

        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(cleanUrl))

        // Configure Widevine DRM if declared via #KODIPROP
        if (channel.drmScheme.equals("widevine", ignoreCase = true) && channel.drmLicenseUrl.isNotBlank()) {
            mediaItemBuilder.setDrmConfiguration(
                MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                    .setLicenseUri(channel.drmLicenseUrl)
                    .build()
            )
        }

        val mediaItem = mediaItemBuilder.build()
        val mediaSource = createMediaSource(cleanUrl, mediaItem, dataSourceFactory, channel)

        _exoPlayer.stop()
        _exoPlayer.setMediaSource(mediaSource)
        _exoPlayer.prepare()
        _exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (_exoPlayer.isPlaying) _exoPlayer.pause() else _exoPlayer.play()
    }

    fun seekBy(deltaMs: Long) {
        val target = (_exoPlayer.currentPosition + deltaMs).coerceAtLeast(0L)
        _exoPlayer.seekTo(target)
        refreshProgress()
    }

    fun seekTo(positionMs: Long) {
        _exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
        refreshProgress()
    }

    fun refreshProgress() {
        val duration = _exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val position = _exoPlayer.currentPosition.coerceAtLeast(0L)
        _telemetry.update {
            it.copy(
                positionMs = position,
                durationMs = duration,
                isPlaying = _exoPlayer.isPlaying
            )
        }
    }

    fun selectAudioTrack(option: TrackOption) {
        val group = _exoPlayer.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val params = _exoPlayer.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        _exoPlayer.trackSelectionParameters = params
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        val builder = _exoPlayer.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = _exoPlayer.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        _exoPlayer.trackSelectionParameters = builder.build()
    }

    fun stopPlayback() {
        _exoPlayer.stop()
        _telemetry.value = PlaybackTelemetry()
    }

    fun pauseForLifecycle() {
        _exoPlayer.pause()
    }

    fun release() {
        _exoPlayer.removeListener(playerListener)
        _exoPlayer.release()
    }

    private fun createMediaSource(
        url: String,
        mediaItem: MediaItem,
        dataSourceFactory: OkHttpDataSource.Factory,
        channel: ChannelEntity
    ): MediaSource {
        val lower = url.lowercase()

        val clearKeyManager = buildClearKeyDrmManagerIfNeeded(channel)

        return when {
            lower.startsWith("rtsp://") -> {
                RtspMediaSource.Factory().createMediaSource(mediaItem)
            }

            lower.contains(".mpd") || lower.contains("/dash/") -> {
                val factory = DashMediaSource.Factory(dataSourceFactory)
                if (clearKeyManager != null) {
                    factory.setDrmSessionManagerProvider { clearKeyManager }
                }
                factory.createMediaSource(mediaItem)
            }

            lower.contains(".m3u8") || lower.contains("/hls/") -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem)
            }

            lower.contains(".ism") || lower.contains(".isml") -> {
                SsMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
            }

            else -> {
                val extractorsFactory = DefaultExtractorsFactory()
                    .setConstantBitrateSeekingEnabled(true)
                val factory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                if (clearKeyManager != null) {
                    factory.setDrmSessionManagerProvider { clearKeyManager }
                }
                factory.createMediaSource(mediaItem)
            }
        }
    }

    private fun buildClearKeyDrmManagerIfNeeded(channel: ChannelEntity): DefaultDrmSessionManager? {
        if (!channel.drmScheme.equals("clearkey", ignoreCase = true) || channel.drmLicenseUrl.isBlank()) {
            return null
        }
        val rawKey = channel.drmLicenseUrl.trim()
        // Supports standard Kodi format `keyIdHex:keyHex` or raw JWK JSON
        val jwkJson = if (rawKey.startsWith("{")) {
            rawKey
        } else if (rawKey.contains(":")) {
            val parts = rawKey.split(":")
            if (parts.size != 2) return null
            val kidB64 = hexToBase64Url(parts[0].trim()) ?: return null
            val keyB64 = hexToBase64Url(parts[1].trim()) ?: return null
            JSONObject().apply {
                put("type", "temporary")
                put(
                    "keys",
                    JSONArray().put(
                        JSONObject().apply {
                            put("kty", "oct")
                            put("kid", kidB64)
                            put("k", keyB64)
                        }
                    )
                )
            }.toString()
        } else {
            return null
        }

        return runCatching {
            val callback = LocalMediaDrmCallback(jwkJson.toByteArray(Charsets.UTF_8))
            DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .build(callback)
        }.getOrNull()
    }

    private fun hexToBase64Url(hex: String): String? {
        val clean = hex.replace("-", "")
        if (clean.length % 2 != 0) return null
        return runCatching {
            val bytes = ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun buildExoPlayer(bufferProfile: BufferProfile, decoderMode: DecoderMode): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferProfile.minBufferMs,
                bufferProfile.maxBufferMs,
                bufferProfile.playbackStartMs,
                (bufferProfile.playbackStartMs * 2).coerceAtMost(bufferProfile.minBufferMs)
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
            setExtensionRendererMode(
                when (decoderMode) {
                    DecoderMode.AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                    DecoderMode.HARDWARE -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                    DecoderMode.SOFTWARE -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                }
            )
        }

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
    }

    private fun detectFormatBadge(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains(".mpd") || lower.contains("/dash/") -> "DASH MPD"
            lower.contains(".m3u8") || lower.contains("/hls/") -> "HLS"
            lower.contains(".ts") -> "MPEG-TS"
            lower.startsWith("rtsp://") -> "RTSP"
            lower.contains(".ism") -> "MSS"
            lower.contains(".mp4") -> "MP4"
            lower.contains(".mkv") -> "MKV"
            else -> "IPTV"
        }
    }
}
