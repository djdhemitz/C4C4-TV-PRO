package com.example.data.remote

import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistEntity
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generates real IPTV Catch-Up / Timeshift playback URLs for:
 * - Xtream Codes (`xc` -> /timeshift/user/pass/duration/YYYY-MM-DD:HH-mm/streamId.ts)
 * - Flussonic (`flussonic` / `fs`)
 * - Append / Default with `catchup-source` template placeholders
 * - Shift (`?utc=...&lutc=...`)
 */
object CatchUpUrlBuilder {

    fun buildCatchUpUrl(
        channel: ChannelEntity,
        program: EpgProgramEntity,
        playlist: PlaylistEntity?
    ): String {
        val startSec = program.startTimeMs / 1000L
        val endSec = program.endTimeMs / 1000L
        val durationSec = ((program.endTimeMs - program.startTimeMs) / 1000L).coerceAtLeast(60L)
        val durationMin = (durationSec / 60L).coerceAtLeast(1L)
        val nowSec = System.currentTimeMillis() / 1000L
        val offsetSec = (nowSec - startSec).coerceAtLeast(0L)

        // 1. Xtream Codes native timeshift URL
        if (channel.catchupType.equals("xc", ignoreCase = true) &&
            playlist != null &&
            channel.xtreamStreamId.isNotBlank()
        ) {
            val base = XtreamCodesClient.normalizeBaseUrl(playlist.url)
            val user = URLEncoder.encode(playlist.username.trim(), "UTF-8")
            val pass = URLEncoder.encode(playlist.password.trim(), "UTF-8")
            val ext = playlist.outputFormat.ifBlank { "ts" }.trimStart('.')
            val fmt = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val formattedStart = fmt.format(Date(program.startTimeMs))
            return "$base/timeshift/$user/$pass/$durationMin/$formattedStart/${channel.xtreamStreamId}.$ext"
        }

        // 2. Explicit catchup-source template (default or append)
        if (channel.catchupSource.isNotBlank()) {
            val expanded = expandTemplate(
                template = channel.catchupSource,
                startMs = program.startTimeMs,
                startSec = startSec,
                endSec = endSec,
                durationSec = durationSec,
                nowSec = nowSec,
                offsetSec = offsetSec
            )
            return if (channel.catchupType.equals("append", ignoreCase = true)) {
                appendToUrl(channel.streamUrl, expanded)
            } else {
                expanded
            }
        }

        // 3. Flussonic archive schema
        if (channel.catchupType.equals("flussonic", ignoreCase = true) ||
            channel.catchupType.equals("fs", ignoreCase = true)
        ) {
            val stream = channel.streamUrl
            return when {
                stream.contains("index.m3u8") ->
                    stream.replace("index.m3u8", "archive-$startSec-$durationSec.m3u8")
                stream.contains("video.m3u8") ->
                    stream.replace("video.m3u8", "archive-$startSec-$durationSec.m3u8")
                else -> appendToUrl(stream, "?utc=$startSec&lutc=$nowSec")
            }
        }

        // 4. Default / Shift query parameter fallback
        return appendToUrl(channel.streamUrl, "?utc=$startSec&lutc=$nowSec")
    }

    private fun expandTemplate(
        template: String,
        startMs: Long,
        startSec: Long,
        endSec: Long,
        durationSec: Long,
        nowSec: Long,
        offsetSec: Long
    ): String {
        val utcDate = Date(startMs)
        fun fmt(pattern: String): String = SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(utcDate)

        return template
            .replace("\${start}", startSec.toString())
            .replace("\${end}", endSec.toString())
            .replace("\${timestamp}", nowSec.toString())
            .replace("\${duration}", durationSec.toString())
            .replace("\${offset}", offsetSec.toString())
            .replace("\${Y}", fmt("yyyy"))
            .replace("\${m}", fmt("MM"))
            .replace("\${d}", fmt("dd"))
            .replace("\${H}", fmt("HH"))
            .replace("\${M}", fmt("mm"))
            .replace("\${S}", fmt("ss"))
            .replace("{utc}", startSec.toString())
            .replace("{lutc}", nowSec.toString())
    }

    private fun appendToUrl(baseUrl: String, suffix: String): String {
        val cleanSuffix = suffix.trim()
        return when {
            cleanSuffix.startsWith("http://", true) || cleanSuffix.startsWith("https://", true) -> cleanSuffix
            cleanSuffix.startsWith("?") -> {
                if (baseUrl.contains("?")) "$baseUrl&${cleanSuffix.removePrefix("?")}" else "$baseUrl$cleanSuffix"
            }
            cleanSuffix.startsWith("&") -> {
                if (baseUrl.contains("?")) "$baseUrl$cleanSuffix" else "$baseUrl?${cleanSuffix.removePrefix("&")}"
            }
            else -> "$baseUrl$cleanSuffix"
        }
    }
}
