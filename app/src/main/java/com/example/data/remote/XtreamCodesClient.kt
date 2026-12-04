package com.example.data.remote

import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder

data class XtreamSyncResult(
    val channels: List<ChannelEntity>,
    val epgUrl: String
)

class XtreamCodesClient(private val okHttpClient: OkHttpClient) {

    fun fetchPlaylist(playlist: PlaylistEntity, defaultUserAgent: String): XtreamSyncResult {
        val baseUrl = normalizeBaseUrl(playlist.url)
        val encodedUser = URLEncoder.encode(playlist.username.trim(), "UTF-8")
        val encodedPass = URLEncoder.encode(playlist.password.trim(), "UTF-8")
        val ua = playlist.userAgent.ifBlank { defaultUserAgent }
        val ext = playlist.outputFormat.ifBlank { "ts" }.trimStart('.')

        // 1. Fetch Live Categories
        val catUrl = "$baseUrl/player_api.php?username=$encodedUser&password=$encodedPass&action=get_live_categories"
        val categoryMap = HashMap<String, String>()
        runCatching {
            val catBody = executeGet(catUrl, ua)
            val catArray = JSONArray(catBody)
            for (i in 0 until catArray.length()) {
                val obj = catArray.optJSONObject(i) ?: continue
                val catId = obj.optString("category_id")
                val catName = obj.optString("category_name")
                if (catId.isNotBlank() && catName.isNotBlank()) {
                    categoryMap[catId] = catName
                }
            }
        }

        // 2. Fetch Live Streams
        val streamsUrl = "$baseUrl/player_api.php?username=$encodedUser&password=$encodedPass&action=get_live_streams"
        val streamsBody = executeGet(streamsUrl, ua)
        val streamsArray = JSONArray(streamsBody)

        val channels = ArrayList<ChannelEntity>(streamsArray.length())
        for (i in 0 until streamsArray.length()) {
            val obj = streamsArray.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").ifBlank { continue }
            val name = obj.optString("name", "Channel ${i + 1}").trim()
            val num = obj.optInt("num", i + 1)
            val icon = obj.optString("stream_icon", "").trim()
            val epgId = obj.optString("epg_channel_id", "").trim()
            val catId = obj.optString("category_id", "")
            val group = categoryMap[catId] ?: "Live TV"
            val tvArchive = obj.optInt("tv_archive", 0)
            val archiveDuration = obj.optInt("tv_archive_duration", 0)

            val streamUrl = "$baseUrl/live/$encodedUser/$encodedPass/$streamId.$ext"

            channels.add(
                ChannelEntity(
                    playlistId = playlist.id,
                    channelNumber = if (num > 0) num else i + 1,
                    name = name,
                    streamUrl = streamUrl,
                    logoUrl = icon,
                    groupTitle = group,
                    tvgId = epgId,
                    tvgName = name,
                    catchupType = if (tvArchive == 1 || archiveDuration > 0) "xc" else "",
                    catchupDays = if (archiveDuration > 0) archiveDuration else if (tvArchive == 1) 3 else 0,
                    httpUserAgent = ua,
                    xtreamStreamId = streamId
                )
            )
        }

        val autoEpgUrl = playlist.epgUrl.ifBlank {
            "$baseUrl/xmltv.php?username=$encodedUser&password=$encodedPass"
        }

        return XtreamSyncResult(channels = channels, epgUrl = autoEpgUrl)
    }

    private fun executeGet(url: String, userAgent: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Server Xtream menolak koneksi (HTTP ${resp.code})")
            }
            return resp.body?.string() ?: throw IllegalStateException("Respons server kosong")
        }
    }

    companion object {
        fun normalizeBaseUrl(rawUrl: String): String {
            var trimmed = rawUrl.trim().trimEnd('/')
            if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
                trimmed = "http://$trimmed"
            }
            return trimmed
                .removeSuffix("/player_api.php")
                .removeSuffix("/get.php")
                .trimEnd('/')
        }
    }
}
