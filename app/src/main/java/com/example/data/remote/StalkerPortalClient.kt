package com.example.data.remote

import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class StalkerPortalClient(private val okHttpClient: OkHttpClient) {

    fun fetchPlaylist(playlist: PlaylistEntity): List<ChannelEntity> {
        val portalApi = resolvePortalEndpoint(playlist.url)
        val mac = normalizeMac(playlist.macAddress)
        val token = handshake(portalApi, mac)

        // Fetch profile (required by some Ministra portals before returning channels)
        runCatching {
            executePortalGet("$portalApi?type=stb&action=get_profile&JsHttpRequest=1-xml", mac, token)
        }

        // Fetch Genres
        val genreMap = HashMap<String, String>()
        runCatching {
            val genresJson = executePortalGet("$portalApi?type=itv&action=get_genres&JsHttpRequest=1-xml", mac, token)
            val js = JSONObject(genresJson).optJSONArray("js")
            if (js != null) {
                for (i in 0 until js.length()) {
                    val g = js.optJSONObject(i) ?: continue
                    val id = g.optString("id")
                    val title = g.optString("title")
                    if (id.isNotBlank() && title.isNotBlank()) genreMap[id] = title
                }
            }
        }

        // Fetch All Channels
        val channelsJson = executePortalGet(
            "$portalApi?type=itv&action=get_all_channels&force_ch_link_check=&JsHttpRequest=1-xml",
            mac,
            token
        )
        val root = JSONObject(channelsJson)
        val jsNode = root.opt("js")
        val dataArray: JSONArray = when (jsNode) {
            is JSONObject -> jsNode.optJSONArray("data") ?: JSONArray()
            is JSONArray -> jsNode
            else -> JSONArray()
        }

        val baseHost = portalApi.substringBefore("/portal.php").substringBefore("/server/load.php")
        val channels = ArrayList<ChannelEntity>(dataArray.length())

        for (i in 0 until dataArray.length()) {
            val ch = dataArray.optJSONObject(i) ?: continue
            val name = ch.optString("name", "Channel ${i + 1}").trim()
            val number = ch.optString("number").toIntOrNull() ?: (i + 1)
            val cmd = ch.optString("cmd", "").trim()
            val genreId = ch.optString("tv_genre_id", "")
            val group = genreMap[genreId] ?: "Stalker Live"
            val rawLogo = ch.optString("logo", "").trim()
            val logoUrl = when {
                rawLogo.startsWith("http://", true) || rawLogo.startsWith("https://", true) -> rawLogo
                rawLogo.isNotBlank() -> "$baseHost/stalker_portal/misc/logos/320/$rawLogo"
                else -> ""
            }
            val xmltvId = ch.optString("xmltv_id", "").ifBlank { ch.optString("id", "") }
            val enableArchive = ch.optInt("enable_tv_archive", 0)
            val archiveDays = ch.optInt("tv_archive_duration", 0) / 24

            // Extract direct stream URL if already embedded in cmd ("ffmpeg http://...")
            val extractedUrl = extractUrlFromCmd(cmd)

            channels.add(
                ChannelEntity(
                    playlistId = playlist.id,
                    channelNumber = number,
                    name = name,
                    streamUrl = extractedUrl.ifBlank { cmd },
                    logoUrl = logoUrl,
                    groupTitle = group,
                    tvgId = xmltvId,
                    tvgName = name,
                    catchupType = if (enableArchive == 1 || archiveDays > 0) "stalker" else "",
                    catchupDays = if (archiveDays > 0) archiveDays else if (enableArchive == 1) 3 else 0,
                    httpUserAgent = STALKER_USER_AGENT,
                    stalkerCmd = cmd
                )
            )
        }

        return channels
    }

    /**
     * Resolves a fresh playable stream URL from a Stalker Portal via `create_link`.
     */
    fun resolveStreamLink(playlist: PlaylistEntity, cmd: String): String {
        val portalApi = resolvePortalEndpoint(playlist.url)
        val mac = normalizeMac(playlist.macAddress)
        val token = handshake(portalApi, mac)
        val encodedCmd = URLEncoder.encode(cmd, "UTF-8")
        val response = executePortalGet(
            "$portalApi?type=itv&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&download=0&force_ch_link_check=0&JsHttpRequest=1-xml",
            mac,
            token
        )
        val js = JSONObject(response).optJSONObject("js")
        val resolvedCmd = js?.optString("cmd").orEmpty()
        return extractUrlFromCmd(resolvedCmd).ifBlank { extractUrlFromCmd(cmd) }
    }

    private fun handshake(portalApi: String, mac: String): String {
        val body = executePortalGet(
            "$portalApi?type=stb&action=handshake&token=&prehash=0&JsHttpRequest=1-xml",
            mac,
            token = ""
        )
        val js = JSONObject(body).optJSONObject("js")
            ?: throw IllegalStateException("Handshake Stalker gagal — periksa URL portal dan MAC")
        return js.optString("token").ifBlank {
            throw IllegalStateException("Token Stalker tidak diterima dari portal")
        }
    }

    private fun executePortalGet(url: String, mac: String, token: String): String {
        val encodedMac = URLEncoder.encode(mac, "UTF-8")
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", STALKER_USER_AGENT)
            .header("X-User-Agent", "Model: MAG250; Link: WiFi")
            .header("Cookie", "mac=$encodedMac; stb_lang=en; timezone=UTC")
            .header("Accept", "*/*")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        okHttpClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Portal Stalker menolak permintaan (HTTP ${resp.code})")
            }
            return resp.body?.string() ?: throw IllegalStateException("Respons portal Stalker kosong")
        }
    }

    companion object {
        const val STALKER_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"

        fun normalizeMac(rawMac: String): String {
            return rawMac.trim().uppercase().replace("-", ":")
        }

        fun resolvePortalEndpoint(rawUrl: String): String {
            var url = rawUrl.trim().trimEnd('/')
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                url = "http://$url"
            }
            return when {
                url.endsWith("portal.php", true) || url.endsWith("load.php", true) -> url
                url.endsWith("/c", true) -> "${url.removeSuffix("/c")}/portal.php"
                else -> "$url/portal.php"
            }
        }

        fun extractUrlFromCmd(cmd: String): String {
            val trimmed = cmd.trim()
            val httpIdx = trimmed.indexOf("http://", ignoreCase = true)
                .takeIf { it >= 0 }
                ?: trimmed.indexOf("https://", ignoreCase = true)
            return if (httpIdx >= 0) {
                trimmed.substring(httpIdx).substringBefore(" ").trim()
            } else {
                ""
            }
        }
    }
}
