package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.local.ChannelEntity
import com.example.data.prefs.BufferProfile
import com.example.data.prefs.DecoderMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient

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

private data class ActivePlayRequest(
    val channel: ChannelEntity,
    val resolvedUrl: String,
    val defaultUserAgent: String,
    val isCatchUp: Boolean,
    val catchUpTitle: String,
    val attemptedFormats: MutableSet<StreamFormat> = LinkedHashSet(),
    var behindLiveRetries: Int = 0
)

@OptIn(UnstableApi::class)
class IptvPlayerController(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private var currentBufferProfile: BufferProfile = BufferProfile.BALANCED
    private var currentDecoderMode: DecoderMode = DecoderMode.AUTO
    private var activeRequest: ActivePlayRequest? = null

    private val trackSelector = createStbTrackSelector(context)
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
            if (playbackState == Player.STATE_READY) {
                activeRequest?.behindLiveRetries = 0
            }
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
            val req = activeRequest

            // 1. Automatic live-edge recovery for DASH MPD & live HLS streams
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && req != null && req.behindLiveRetries < 4) {
                req.behindLiveRetries++
                _telemetry.update { it.copy(isBuffering = true, errorMessage = null) }
                _exoPlayer.seekToDefaultPosition()
                _exoPlayer.prepare()
                _exoPlayer.playWhenReady = true
                return
            }

            // 2. Automatic format fallback when URL extension/header didn't match actual stream format
            val isParsingOrContainerFailure = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED

            if (isParsingOrContainerFailure && req != null) {
                val fallbackOrder = listOf(
                    StreamFormat.DASH,
                    StreamFormat.HLS,
                    StreamFormat.PROGRESSIVE,
                    StreamFormat.SMOOTH_STREAMING
                )
                val nextFormat = fallbackOrder.firstOrNull { it !in req.attemptedFormats }
                if (nextFormat != null) {
                    startWithFormat(req, nextFormat)
                    return
                }
            }

            val detail = formatFriendlyError(error)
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
        val req = activeRequest
        val pos = _exoPlayer.currentPosition

        currentBufferProfile = bufferProfile
        currentDecoderMode = decoderMode

        _exoPlayer.removeListener(playerListener)
        _exoPlayer.release()

        _exoPlayer = buildExoPlayer(bufferProfile, decoderMode).also {
            it.addListener(playerListener)
            if (req != null && wasPlaying) {
                val format = req.attemptedFormats.lastOrNull()
                    ?: StreamDrmAndHeaderHelper.detectStreamFormat(req.resolvedUrl, req.channel.manifestType)
                    ?: StreamFormat.PROGRESSIVE
                req.attemptedFormats.clear()
                startWithFormat(req, format)
                if (pos > 0L && req.isCatchUp) it.seekTo(pos)
            }
        }
        _playerInstanceVersion.update { it + 1 }
    }

    fun playStream(
        channel: ChannelEntity,
        resolvedUrl: String,
        defaultUserAgent: String,
        detectedFormat: StreamFormat? = null,
        isCatchUp: Boolean = false,
        catchUpTitle: String = ""
    ) {
        val cleanUrl = resolvedUrl.trim()
        if (cleanUrl.isBlank()) {
            _telemetry.update { it.copy(errorMessage = "URL stream kosong") }
            return
        }

        val initialFormat = detectedFormat
            ?: StreamDrmAndHeaderHelper.detectStreamFormat(cleanUrl, channel.manifestType)
            ?: if (channel.drmScheme.isNotBlank() || channel.drmLicenseUrl.isNotBlank()) {
                StreamFormat.DASH
            } else {
                StreamFormat.PROGRESSIVE
            }

        val req = ActivePlayRequest(
            channel = channel,
            resolvedUrl = cleanUrl,
            defaultUserAgent = defaultUserAgent,
            isCatchUp = isCatchUp,
            catchUpTitle = catchUpTitle
        )
        activeRequest = req
        startWithFormat(req, initialFormat)
    }

    private fun startWithFormat(req: ActivePlayRequest, format: StreamFormat) {
        req.attemptedFormats.add(format)

        val drmTag = when (req.channel.drmScheme.lowercase()) {
            "clearkey" -> " • ClearKey"
            "widevine" -> " • Widevine"
            "playready" -> " • PlayReady"
            else -> ""
        }

        _telemetry.update {
            PlaybackTelemetry(
                isBuffering = true,
                hasActiveStream = true,
                formatBadge = "${format.badge}$drmTag",
                isCatchUp = req.isCatchUp,
                catchUpTitle = req.catchUpTitle,
                errorMessage = null
            )
        }

        val headers = StreamDrmAndHeaderHelper.mergeChannelHeaders(req.channel, req.defaultUserAgent)
        val ua = headers["User-Agent"] ?: req.defaultUserAgent

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(ua)
            .setDefaultRequestProperties(headers)

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(req.resolvedUrl))

        when (format) {
            StreamFormat.DASH -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            StreamFormat.HLS -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            StreamFormat.SMOOTH_STREAMING -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
            StreamFormat.RTSP -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_RTSP)
            StreamFormat.PROGRESSIVE -> Unit
        }

        val mediaItem = mediaItemBuilder.build()
        val drmSessionManager = buildDrmSessionManager(req.channel, headers, ua)
        val mediaSource = createMediaSource(format, mediaItem, dataSourceFactory, drmSessionManager)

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
        activeRequest = null
        _exoPlayer.stop()
        _telemetry.value = PlaybackTelemetry()
    }

    fun pauseForLifecycle() {
        _exoPlayer.pause()
    }

    fun release() {
        activeRequest = null
        _exoPlayer.removeListener(playerListener)
        _exoPlayer.release()
    }

    private fun createMediaSource(
        format: StreamFormat,
        mediaItem: MediaItem,
        dataSourceFactory: OkHttpDataSource.Factory,
        drmSessionManager: DrmSessionManager?
    ): MediaSource {
        val retryPolicy = DefaultLoadErrorHandlingPolicy(5)

        return when (format) {
            StreamFormat.RTSP -> {
                RtspMediaSource.Factory()
                    .setForceUseRtpTcp(true)
                    .createMediaSource(mediaItem)
            }

            StreamFormat.DASH -> {
                val chunkSourceFactory = DefaultDashChunkSource.Factory(dataSourceFactory)
                val factory = DashMediaSource.Factory(chunkSourceFactory, dataSourceFactory)
                    .setLoadErrorHandlingPolicy(retryPolicy)
                    .setFallbackTargetLiveOffsetMs(3500L)
                if (drmSessionManager != null) {
                    factory.setDrmSessionManagerProvider { drmSessionManager }
                }
                factory.createMediaSource(mediaItem)
            }

            StreamFormat.HLS -> {
                val hlsExtractorFactory = DefaultHlsExtractorFactory(
                    DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                        DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
                    true
                )
                val factory = HlsMediaSource.Factory(dataSourceFactory)
                    .setExtractorFactory(hlsExtractorFactory)
                    .setAllowChunklessPreparation(true)
                    .setLoadErrorHandlingPolicy(retryPolicy)
                if (drmSessionManager != null) {
                    factory.setDrmSessionManagerProvider { drmSessionManager }
                }
                factory.createMediaSource(mediaItem)
            }

            StreamFormat.SMOOTH_STREAMING -> {
                val factory = SsMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(retryPolicy)
                if (drmSessionManager != null) {
                    factory.setDrmSessionManagerProvider { drmSessionManager }
                }
                factory.createMediaSource(mediaItem)
            }

            StreamFormat.PROGRESSIVE -> {
                val extractorsFactory = DefaultExtractorsFactory()
                    .setConstantBitrateSeekingEnabled(true)
                    .setTsExtractorFlags(
                        DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                            DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
                    )
                    .setTsExtractorTimestampSearchBytes(TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES * 4)
                val factory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                    .setLoadErrorHandlingPolicy(retryPolicy)
                if (drmSessionManager != null) {
                    factory.setDrmSessionManagerProvider { drmSessionManager }
                }
                factory.createMediaSource(mediaItem)
            }
        }
    }

    private fun buildDrmSessionManager(
        channel: ChannelEntity,
        streamHeaders: Map<String, String>,
        userAgent: String
    ): DrmSessionManager? {
        val rawLicense = channel.drmLicenseUrl.trim()
        val scheme = channel.drmScheme.trim().lowercase()
        if (scheme.isBlank() && rawLicense.isBlank()) return null

        val parsed = StreamDrmAndHeaderHelper.parseLicenseConfig(rawLicense)

        val effectiveScheme = when {
            scheme.contains("clearkey") -> "clearkey"
            scheme.contains("widevine") -> "widevine"
            scheme.contains("playready") -> "playready"
            !parsed.isRemoteUrl && rawLicense.isNotBlank() -> "clearkey"
            else -> ""
        }

        return when (effectiveScheme) {
            "clearkey" -> {
                if (parsed.isRemoteUrl) {
                    buildHttpDrmSessionManager(
                        uuid = C.CLEARKEY_UUID,
                        licenseUrl = parsed.licenseUrl,
                        streamHeaders = streamHeaders,
                        licenseHeaders = parsed.licenseHeaders,
                        userAgent = userAgent
                    )
                } else {
                    val jwkJson = StreamDrmAndHeaderHelper.buildClearKeyJwkJson(rawLicense) ?: return null
                    runCatching {
                        val callback = LocalMediaDrmCallback(jwkJson.toByteArray(Charsets.UTF_8))
                        DefaultDrmSessionManager.Builder()
                            .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                            .setMultiSession(true)
                            .setPlayClearSamplesWithoutKeys(true)
                            .build(callback)
                    }.getOrNull()
                }
            }

            "widevine" -> {
                if (!parsed.isRemoteUrl) return null
                buildHttpDrmSessionManager(
                    uuid = C.WIDEVINE_UUID,
                    licenseUrl = parsed.licenseUrl,
                    streamHeaders = streamHeaders,
                    licenseHeaders = parsed.licenseHeaders,
                    userAgent = userAgent
                )
            }

            "playready" -> {
                if (!parsed.isRemoteUrl) return null
                buildHttpDrmSessionManager(
                    uuid = C.PLAYREADY_UUID,
                    licenseUrl = parsed.licenseUrl,
                    streamHeaders = streamHeaders,
                    licenseHeaders = parsed.licenseHeaders,
                    userAgent = userAgent
                )
            }

            else -> null
        }
    }

    private fun buildHttpDrmSessionManager(
        uuid: java.util.UUID,
        licenseUrl: String,
        streamHeaders: Map<String, String>,
        licenseHeaders: Map<String, String>,
        userAgent: String
    ): DrmSessionManager? {
        return runCatching {
            val combinedHeaders = LinkedHashMap<String, String>(streamHeaders)
            licenseHeaders.forEach { (k, v) -> combinedHeaders[k] = v }

            val licenseDataSource = OkHttpDataSource.Factory(okHttpClient)
                .setUserAgent(combinedHeaders["User-Agent"] ?: userAgent)
                .setDefaultRequestProperties(combinedHeaders)

            val callback = HttpMediaDrmCallback(licenseUrl, true, licenseDataSource)
            combinedHeaders.forEach { (k, v) ->
                callback.setKeyRequestProperty(k, v)
            }

            DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(uuid, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .setMultiSession(true)
                .setPlayClearSamplesWithoutKeys(true)
                .build(callback)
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

    private fun createStbTrackSelector(context: Context): DefaultTrackSelector {
        return DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setTunnelingEnabled(false)
                .build()
        }
    }

    private fun formatFriendlyError(error: PlaybackException): String {
        val cause = error.cause
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return "Server menolak akses (HTTP ${cause.responseCode}) — periksa token/cookie atau header"
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Koneksi stream terputus atau timeout"
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "Server stream menolak akses (HTTP Error)"
            PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
            PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
            PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION ->
                "DRM (${activeRequest?.channel?.drmScheme?.ifBlank { "ClearKey/Widevine" }}) gagal atau kunci kedaluwarsa"
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "Format stream tidak dikenali atau link sudah mati"
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED ->
                "Decoder STB gagal — coba ganti mode Decoder di Setelan"
            else -> error.localizedMessage ?: "Gagal memutar stream (${error.errorCodeName})"
        }
    }
}
