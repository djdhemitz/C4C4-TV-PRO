package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.C4C4Database
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpgSourceEntity
import com.example.data.local.GroupSummary
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.remote.CatchUpUrlBuilder
import com.example.data.remote.M3uParser
import com.example.data.remote.StalkerPortalClient
import com.example.data.remote.XmltvEpgParser
import com.example.data.remote.XtreamCodesClient
import com.example.player.StreamDrmAndHeaderHelper
import com.example.player.StreamFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class ResolvedStreamTarget(
    val url: String,
    val detectedFormat: StreamFormat?
)

class IptvRepository(
    private val context: Context,
    private val db: C4C4Database,
    val okHttpClient: OkHttpClient = createDefaultOkHttpClient()
) {
    private val playlistDao = db.playlistDao()
    private val channelDao = db.channelDao()
    private val epgDao = db.epgDao()

    private val xtreamClient = XtreamCodesClient(okHttpClient)
    private val stalkerClient = StalkerPortalClient(okHttpClient)

    val playlists: Flow<List<PlaylistEntity>> = playlistDao.observePlaylists()
    val channels: Flow<List<ChannelEntity>> = channelDao.observeAllEnabledChannels()
    val favoriteChannels: Flow<List<ChannelEntity>> = channelDao.observeFavoriteChannels()
    val recentChannels: Flow<List<ChannelEntity>> = channelDao.observeRecentChannels()
    val groups: Flow<List<GroupSummary>> = channelDao.observeGroups()
    val epgSources: Flow<List<EpgSourceEntity>> = epgDao.observeEpgSources()

    fun observeEpgWindow(windowStartMs: Long, windowEndMs: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeProgramsInWindow(windowStartMs, windowEndMs)

    suspend fun getProgramsForChannel(tvgId: String, fromMs: Long, toMs: Long): List<EpgProgramEntity> =
        withContext(Dispatchers.IO) {
            if (tvgId.isBlank()) emptyList()
            else epgDao.getProgramsForChannel(tvgId, fromMs, toMs)
        }

    suspend fun addAndSyncM3uUrlPlaylist(
        name: String,
        url: String,
        epgUrl: String,
        userAgent: String,
        defaultUserAgent: String
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)) {
                "URL playlist harus diawali http:// atau https://"
            }
            val entity = PlaylistEntity(
                name = name.trim().ifBlank { "Playlist M3U" },
                type = PlaylistType.M3U_URL.name,
                url = cleanUrl,
                epgUrl = epgUrl.trim(),
                userAgent = userAgent.trim()
            )
            val id = playlistDao.insertPlaylist(entity)
            val saved = entity.copy(id = id)
            syncPlaylist(saved, defaultUserAgent).getOrThrow()
        }
    }

    suspend fun addAndSyncLocalM3uPlaylist(
        name: String,
        fileUri: Uri,
        rawContent: String,
        epgUrl: String,
        defaultUserAgent: String
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(rawContent.isNotBlank()) { "File M3U kosong atau tidak dapat dibaca" }
            val entity = PlaylistEntity(
                name = name.trim().ifBlank { "Playlist Lokal" },
                type = PlaylistType.M3U_LOCAL.name,
                url = fileUri.toString(),
                epgUrl = epgUrl.trim()
            )
            val id = playlistDao.insertPlaylist(entity)
            val parsed = M3uParser.parse(
                ByteArrayInputStream(rawContent.toByteArray(Charsets.UTF_8)),
                playlistId = id,
                defaultUserAgent = defaultUserAgent
            )
            if (parsed.channels.isEmpty()) {
                playlistDao.deletePlaylist(id)
                throw IllegalStateException("Tidak ditemukan saluran valid di file M3U ini")
            }
            channelDao.insertChannels(parsed.channels)
            val discoveredEpg = epgUrl.trim().ifBlank { parsed.epgUrls.firstOrNull().orEmpty() }
            val updated = entity.copy(
                id = id,
                epgUrl = discoveredEpg,
                channelCount = parsed.channels.size,
                lastSyncedAt = System.currentTimeMillis()
            )
            playlistDao.updatePlaylist(updated)
            registerDiscoveredEpgSources(id, updated.name, parsed.epgUrls, epgUrl.trim())
            updated
        }
    }

    suspend fun addAndSyncXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        outputFormat: String,
        epgUrl: String,
        defaultUserAgent: String
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                "Server URL, Username, dan Password wajib diisi"
            }
            val entity = PlaylistEntity(
                name = name.trim().ifBlank { "Xtream • $username" },
                type = PlaylistType.XTREAM_CODES.name,
                url = XtreamCodesClient.normalizeBaseUrl(serverUrl),
                username = username.trim(),
                password = password.trim(),
                outputFormat = outputFormat.ifBlank { "ts" },
                epgUrl = epgUrl.trim()
            )
            val id = playlistDao.insertPlaylist(entity)
            val saved = entity.copy(id = id)
            syncPlaylist(saved, defaultUserAgent).getOrThrow()
        }
    }

    suspend fun addAndSyncStalkerPlaylist(
        name: String,
        portalUrl: String,
        macAddress: String,
        epgUrl: String,
        defaultUserAgent: String
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanMac = StalkerPortalClient.normalizeMac(macAddress)
            require(portalUrl.isNotBlank() && cleanMac.length >= 11) {
                "Portal URL dan MAC Address (format 00:1A:79:XX:XX:XX) wajib diisi"
            }
            val entity = PlaylistEntity(
                name = name.trim().ifBlank { "Stalker • ${cleanMac.takeLast(5)}" },
                type = PlaylistType.STALKER_MAC.name,
                url = portalUrl.trim(),
                macAddress = cleanMac,
                epgUrl = epgUrl.trim()
            )
            val id = playlistDao.insertPlaylist(entity)
            val saved = entity.copy(id = id)
            syncPlaylist(saved, defaultUserAgent).getOrThrow()
        }
    }

    suspend fun savePlaylistOnly(
        type: PlaylistType,
        name: String,
        url: String,
        username: String = "",
        password: String = "",
        macAddress: String = "",
        epgUrl: String = "",
        userAgent: String = "",
        outputFormat: String = "ts"
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = when (type) {
                PlaylistType.M3U_URL -> {
                    val u = url.trim()
                    require(u.startsWith("http://", true) || u.startsWith("https://", true)) {
                        "URL playlist harus diawali http:// atau https://"
                    }
                    u
                }
                PlaylistType.XTREAM_CODES -> {
                    require(url.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                        "Server URL, Username, dan Password wajib diisi"
                    }
                    XtreamCodesClient.normalizeBaseUrl(url)
                }
                PlaylistType.STALKER_MAC -> {
                    val cleanMac = StalkerPortalClient.normalizeMac(macAddress)
                    require(url.isNotBlank() && cleanMac.length >= 11) {
                        "Portal URL dan MAC Address (00:1A:79:XX:XX:XX) wajib diisi"
                    }
                    url.trim()
                }
                PlaylistType.M3U_LOCAL -> {
                    require(url.isNotBlank()) { "Pilih file M3U lokal terlebih dahulu" }
                    url.trim()
                }
            }

            val cleanMac = if (type == PlaylistType.STALKER_MAC) {
                StalkerPortalClient.normalizeMac(macAddress)
            } else {
                ""
            }

            val defaultName = when (type) {
                PlaylistType.M3U_URL -> "Playlist M3U"
                PlaylistType.M3U_LOCAL -> "Playlist Lokal"
                PlaylistType.XTREAM_CODES -> "Xtream • ${username.trim()}"
                PlaylistType.STALKER_MAC -> "Stalker • ${cleanMac.takeLast(5)}"
            }

            val entity = PlaylistEntity(
                name = name.trim().ifBlank { defaultName },
                type = type.name,
                url = normalizedUrl,
                username = username.trim(),
                password = password.trim(),
                macAddress = cleanMac,
                epgUrl = epgUrl.trim(),
                userAgent = userAgent.trim(),
                outputFormat = outputFormat.ifBlank { "ts" }
            )
            val id = playlistDao.insertPlaylist(entity)
            val saved = entity.copy(id = id)
            if (saved.epgUrl.isNotBlank()) {
                registerDiscoveredEpgSources(id, saved.name, emptyList(), saved.epgUrl)
            }
            saved
        }
    }

    suspend fun updatePlaylistDetails(updated: PlaylistEntity): Result<PlaylistEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleaned = updated.copy(
                    name = updated.name.trim().ifBlank { updated.name },
                    url = if (updated.playlistType == PlaylistType.XTREAM_CODES) {
                        XtreamCodesClient.normalizeBaseUrl(updated.url)
                    } else {
                        updated.url.trim()
                    },
                    username = updated.username.trim(),
                    password = updated.password.trim(),
                    macAddress = if (updated.playlistType == PlaylistType.STALKER_MAC) {
                        StalkerPortalClient.normalizeMac(updated.macAddress)
                    } else {
                        ""
                    },
                    epgUrl = updated.epgUrl.trim(),
                    userAgent = updated.userAgent.trim()
                )
                playlistDao.updatePlaylist(cleaned)
                if (cleaned.epgUrl.isNotBlank()) {
                    registerDiscoveredEpgSources(cleaned.id, cleaned.name, emptyList(), cleaned.epgUrl)
                }
                cleaned
            }
        }

    suspend fun syncAllEnabledPlaylists(defaultUserAgent: String): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val enabled = playlistDao.getAllPlaylistsOnce().filter { it.isEnabled }
                var syncedCount = 0
                var totalChannels = 0
                for (pl in enabled) {
                    val result = syncPlaylist(pl, defaultUserAgent)
                    if (result.isSuccess) {
                        syncedCount++
                        totalChannels += result.getOrNull()?.channelCount ?: 0
                    }
                }
                syncedCount to totalChannels
            }
        }

    suspend fun exportPlaylistsConfigJson(): String = withContext(Dispatchers.IO) {
        val allPlaylists = playlistDao.getAllPlaylistsOnce()
        val allEpgs = epgDao.getEnabledSourcesOnce()
        val root = JSONObject()
        root.put("app", "C4C4-TV Pro")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val plArray = JSONArray()
        allPlaylists.forEach { pl ->
            plArray.put(
                JSONObject().apply {
                    put("name", pl.name)
                    put("type", pl.type)
                    put("url", pl.url)
                    put("username", pl.username)
                    put("password", pl.password)
                    put("macAddress", pl.macAddress)
                    put("epgUrl", pl.epgUrl)
                    put("userAgent", pl.userAgent)
                    put("outputFormat", pl.outputFormat)
                    put("isEnabled", pl.isEnabled)
                }
            )
        }
        root.put("playlists", plArray)

        val epgArray = JSONArray()
        allEpgs.forEach { src ->
            epgArray.put(
                JSONObject().apply {
                    put("name", src.name)
                    put("url", src.url)
                }
            )
        }
        root.put("epgSources", epgArray)
        root.toString(2)
    }

    suspend fun importPlaylistsConfigJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            val plArray = root.optJSONArray("playlists") ?: JSONArray()
            var imported = 0
            for (i in 0 until plArray.length()) {
                val obj = plArray.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (url.isBlank()) continue
                val typeStr = obj.optString("type", PlaylistType.M3U_URL.name)
                val entity = PlaylistEntity(
                    name = obj.optString("name", "Playlist ${i + 1}"),
                    type = typeStr,
                    url = url,
                    username = obj.optString("username", ""),
                    password = obj.optString("password", ""),
                    macAddress = obj.optString("macAddress", ""),
                    epgUrl = obj.optString("epgUrl", ""),
                    userAgent = obj.optString("userAgent", ""),
                    outputFormat = obj.optString("outputFormat", "ts"),
                    isEnabled = obj.optBoolean("isEnabled", true)
                )
                playlistDao.insertPlaylist(entity)
                imported++
            }
            val epgArray = root.optJSONArray("epgSources") ?: JSONArray()
            for (i in 0 until epgArray.length()) {
                val obj = epgArray.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (url.isNotBlank() && epgDao.getSourceByUrl(url) == null) {
                    epgDao.insertSource(
                        EpgSourceEntity(
                            name = obj.optString("name", "EPG Backup"),
                            url = url
                        )
                    )
                }
            }
            imported
        }
    }

    suspend fun syncPlaylist(playlist: PlaylistEntity, defaultUserAgent: String): Result<PlaylistEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favoriteUrls = channelDao.getFavoriteUrlsForPlaylist(playlist.id).toHashSet()
                val ua = playlist.userAgent.ifBlank { defaultUserAgent }
                val fetchedChannels: List<ChannelEntity>
                val discoveredEpgs = ArrayList<String>()

                when (playlist.playlistType) {
                    PlaylistType.M3U_URL -> {
                        val req = Request.Builder()
                            .url(playlist.url)
                            .header("User-Agent", ua)
                            .build()
                        okHttpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                throw IllegalStateException("Gagal mengunduh M3U (HTTP ${resp.code})")
                            }
                            val bodyStream = resp.body?.byteStream()
                                ?: throw IllegalStateException("Respons playlist kosong")
                            val parsed = M3uParser.parse(bodyStream, playlist.id, ua)
                            fetchedChannels = parsed.channels
                            discoveredEpgs.addAll(parsed.epgUrls)
                        }
                    }

                    PlaylistType.M3U_LOCAL -> {
                        val uri = Uri.parse(playlist.url)
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("File M3U lokal tidak lagi dapat diakses")
                        val parsed = stream.use { M3uParser.parse(it, playlist.id, ua) }
                        fetchedChannels = parsed.channels
                        discoveredEpgs.addAll(parsed.epgUrls)
                    }

                    PlaylistType.XTREAM_CODES -> {
                        val result = xtreamClient.fetchPlaylist(playlist, ua)
                        fetchedChannels = result.channels
                        if (result.epgUrl.isNotBlank()) discoveredEpgs.add(result.epgUrl)
                    }

                    PlaylistType.STALKER_MAC -> {
                        fetchedChannels = stalkerClient.fetchPlaylist(playlist)
                    }
                }

                if (fetchedChannels.isEmpty()) {
                    throw IllegalStateException("Playlist tidak berisi saluran yang dapat diputar")
                }

                val mergedChannels = fetchedChannels.map { ch ->
                    if (ch.streamUrl in favoriteUrls) ch.copy(isFavorite = true) else ch
                }

                channelDao.deleteChannelsForPlaylist(playlist.id)
                mergedChannels.chunked(500).forEach { chunk ->
                    channelDao.insertChannels(chunk)
                }

                val effectiveEpg = playlist.epgUrl.ifBlank { discoveredEpgs.firstOrNull().orEmpty() }
                val updated = playlist.copy(
                    epgUrl = effectiveEpg,
                    channelCount = mergedChannels.size,
                    lastSyncedAt = System.currentTimeMillis()
                )
                playlistDao.updatePlaylist(updated)
                registerDiscoveredEpgSources(playlist.id, updated.name, discoveredEpgs, playlist.epgUrl)
                updated
            }
        }

    suspend fun togglePlaylistEnabled(playlist: PlaylistEntity) = withContext(Dispatchers.IO) {
        playlistDao.updatePlaylist(playlist.copy(isEnabled = !playlist.isEnabled))
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun toggleFavorite(channel: ChannelEntity) = withContext(Dispatchers.IO) {
        channelDao.setFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun markChannelWatched(channelId: Long) = withContext(Dispatchers.IO) {
        channelDao.markWatched(channelId, System.currentTimeMillis())
    }

    suspend fun resolvePlayableUrl(channel: ChannelEntity): String = withContext(Dispatchers.IO) {
        if (channel.stalkerCmd.isNotBlank()) {
            val playlist = playlistDao.getPlaylistById(channel.playlistId)
            if (playlist != null && playlist.playlistType == PlaylistType.STALKER_MAC) {
                return@withContext runCatching {
                    stalkerClient.resolveStreamLink(playlist, channel.stalkerCmd)
                }.getOrDefault(channel.streamUrl)
            }
        }
        channel.streamUrl
    }

    /**
     * Resolves Stalker link if needed, and for extensionless / redirected HTTP URLs
     * performs a fast lightweight probe (Range: bytes=0-2047) to accurately identify
     * DASH MPD, HLS M3U8, SmoothStreaming, or MPEG-TS before starting ExoPlayer.
     */
    suspend fun resolveStreamTarget(
        channel: ChannelEntity,
        defaultUserAgent: String
    ): ResolvedStreamTarget = withContext(Dispatchers.IO) {
        val rawUrl = resolvePlayableUrl(channel).trim()
        val staticFormat = StreamDrmAndHeaderHelper.detectStreamFormat(rawUrl, channel.manifestType)
        if (staticFormat != null || !(rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true))) {
            return@withContext ResolvedStreamTarget(url = rawUrl, detectedFormat = staticFormat)
        }

        // Extensionless HTTP(S) URL: perform quick lightweight probe to follow redirects & sniff format
        return@withContext runCatching {
            val probeClient = okHttpClient.newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .build()

            val headers = StreamDrmAndHeaderHelper.mergeChannelHeaders(channel, defaultUserAgent)
            val reqBuilder = Request.Builder()
                .url(rawUrl)
                .header("Range", "bytes=0-2047")
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }

            probeClient.newCall(reqBuilder.build()).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val contentType = resp.header("Content-Type").orEmpty()
                val bodySnippet = if (resp.isSuccessful || resp.code == 206) {
                    val buf = ByteArray(1024)
                    val stream = resp.body?.byteStream()
                    val read = stream?.read(buf) ?: 0
                    if (read > 0) String(buf, 0, read, Charsets.UTF_8) else ""
                } else {
                    ""
                }
                val sniffed = StreamDrmAndHeaderHelper.detectStreamFormat(
                    url = finalUrl,
                    manifestType = channel.manifestType,
                    contentType = contentType,
                    bodySnippet = bodySnippet
                )
                ResolvedStreamTarget(url = finalUrl, detectedFormat = sniffed)
            }
        }.getOrDefault(ResolvedStreamTarget(url = rawUrl, detectedFormat = null))
    }

    suspend fun buildCatchUpPlaybackUrl(channel: ChannelEntity, program: EpgProgramEntity): String =
        withContext(Dispatchers.IO) {
            val playlist = playlistDao.getPlaylistById(channel.playlistId)
            CatchUpUrlBuilder.buildCatchUpUrl(channel, program, playlist)
        }

    suspend fun addEpgSource(name: String, url: String, defaultUserAgent: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUrl = url.trim()
                require(cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)) {
                    "URL EPG XMLTV harus diawali http:// atau https://"
                }
                val existing = epgDao.getSourceByUrl(cleanUrl)
                val source = existing ?: EpgSourceEntity(
                    name = name.trim().ifBlank { "Sumber EPG" },
                    url = cleanUrl
                ).let { it.copy(id = epgDao.insertSource(it)) }
                syncEpgSource(source, defaultUserAgent).getOrThrow()
            }
        }

    suspend fun deleteEpgSource(sourceId: Long) = withContext(Dispatchers.IO) {
        epgDao.deleteProgramsBySource(sourceId)
        epgDao.deleteSource(sourceId)
    }

    suspend fun syncAllEpgSources(defaultUserAgent: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val sources = epgDao.getEnabledSourcesOnce()
            var total = 0
            for (source in sources) {
                total += syncEpgSource(source, defaultUserAgent).getOrDefault(0)
            }
            total
        }
    }

    suspend fun syncEpgSource(source: EpgSourceEntity, defaultUserAgent: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(source.url)
                    .header("User-Agent", defaultUserAgent)
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Gagal mengunduh EPG (HTTP ${resp.code})")
                    }
                    val stream = resp.body?.byteStream()
                        ?: throw IllegalStateException("Data EPG kosong")
                    epgDao.deleteProgramsBySource(source.id)
                    val count = XmltvEpgParser.parseAndEmit(stream, source.id) { batch ->
                        epgDao.insertPrograms(batch)
                    }
                    epgDao.updateSource(
                        source.copy(
                            programCount = count,
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                    count
                }
            }
        }

    suspend fun clearEpgCache() = withContext(Dispatchers.IO) {
        epgDao.clearAllPrograms()
    }

    private suspend fun registerDiscoveredEpgSources(
        playlistId: Long,
        playlistName: String,
        discoveredUrls: List<String>,
        explicitUrl: String
    ) {
        val urls = LinkedHashSet<String>()
        if (explicitUrl.isNotBlank()) urls.add(explicitUrl)
        urls.addAll(discoveredUrls)
        for (url in urls) {
            if (epgDao.getSourceByUrl(url) == null) {
                epgDao.insertSource(
                    EpgSourceEntity(
                        name = "EPG • $playlistName",
                        url = url,
                        playlistId = playlistId
                    )
                )
            }
        }
    }

    companion object {
        /**
         * In-memory session CookieJar so DASH MPD Set-Cookie tokens (Akamai hdnts,
         * CloudFront, CDN session cookies) automatically flow into .m4s media segments.
         */
        private class InMemoryCookieJar : CookieJar {
            private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                if (cookies.isEmpty()) return
                val hostCookies = store.getOrPut(url.host) { mutableListOf() }
                synchronized(hostCookies) {
                    val now = System.currentTimeMillis()
                    hostCookies.removeAll { it.expiresAt < now }
                    cookies.forEach { incoming ->
                        hostCookies.removeAll { it.name == incoming.name && it.path == incoming.path }
                        hostCookies.add(incoming)
                    }
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                val now = System.currentTimeMillis()
                val matches = ArrayList<Cookie>()
                store.values.forEach { list ->
                    synchronized(list) {
                        list.removeAll { it.expiresAt < now }
                        list.forEach { cookie ->
                            if (cookie.matches(url)) matches.add(cookie)
                        }
                    }
                }
                return matches
            }
        }

        fun createDefaultOkHttpClient(): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .cookieJar(InMemoryCookieJar())
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)

            // Permissive TLS fallback for older Android TV / STB boxes & self-signed IPTV CDN servers
            runCatching {
                val trustAllManager = object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                }
                val sslContext = SSLContext.getInstance("TLS")
                sslContext.init(null, arrayOf<TrustManager>(trustAllManager), SecureRandom())
                builder.sslSocketFactory(sslContext.socketFactory, trustAllManager)
                builder.hostnameVerifier { _, _ -> true }
            }

            return builder.build()
        }
    }
}
