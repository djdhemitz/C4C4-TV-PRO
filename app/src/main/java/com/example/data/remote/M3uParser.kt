package com.example.data.remote

import com.example.data.local.ChannelEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class M3uParseResult(
    val channels: List<ChannelEntity>,
    val epgUrls: List<String>
)

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun parse(inputStream: InputStream, playlistId: Long, defaultUserAgent: String = ""): M3uParseResult {
        val channels = ArrayList<ChannelEntity>(256)
        val epgUrls = LinkedHashSet<String>()

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var pendingName = ""
            var pendingTvgId = ""
            var pendingTvgName = ""
            var pendingLogo = ""
            var pendingGroup = "Umum"
            var pendingChno = 0
            var pendingCatchup = ""
            var pendingCatchupDays = 0
            var pendingCatchupSource = ""
            var pendingDrmScheme = ""
            var pendingDrmLicense = ""
            var pendingUserAgent = defaultUserAgent
            var pendingReferrer = ""
            var hasExtInf = false
            var autoNumber = 1

            var line = reader.readLine()
            while (line != null) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) {
                    line = reader.readLine()
                    continue
                }

                when {
                    trimmed.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = parseAttributes(trimmed)
                        val rawEpg = attrs["url-tvg"]
                            ?: attrs["x-tvg-url"]
                            ?: attrs["tvg-url"]
                            ?: ""
                        rawEpg.split(",", ";", " ")
                            .map { it.trim() }
                            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
                            .forEach { epgUrls.add(it) }
                    }

                    trimmed.startsWith("#EXTINF:", ignoreCase = true) -> {
                        hasExtInf = true
                        val attrs = parseAttributes(trimmed)
                        val commaIdx = findTitleCommaIndex(trimmed)
                        pendingName = if (commaIdx >= 0 && commaIdx + 1 < trimmed.length) {
                            trimmed.substring(commaIdx + 1).trim()
                        } else {
                            attrs["tvg-name"].orEmpty().ifBlank { "Channel $autoNumber" }
                        }
                        pendingTvgId = attrs["tvg-id"].orEmpty().trim()
                        pendingTvgName = attrs["tvg-name"].orEmpty().trim()
                        pendingLogo = attrs["tvg-logo"].orEmpty().trim()
                        pendingGroup = attrs["group-title"].orEmpty().trim().ifBlank { "Umum" }
                        pendingChno = attrs["tvg-chno"]?.toIntOrNull() ?: 0
                        pendingCatchup = attrs["catchup"].orEmpty().trim().lowercase()
                        pendingCatchupDays = attrs["catchup-days"]?.toIntOrNull()
                            ?: attrs["tvg-rec"]?.toIntOrNull()
                            ?: attrs["timeshift"]?.toIntOrNull()
                            ?: 0
                        pendingCatchupSource = attrs["catchup-source"].orEmpty().trim()
                    }

                    trimmed.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = trimmed.substringAfter(":").trim()
                        if (grp.isNotBlank()) pendingGroup = grp
                    }

                    trimmed.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = trimmed.substringAfter(":").trim()
                        when {
                            opt.startsWith("http-user-agent=", ignoreCase = true) ->
                                pendingUserAgent = opt.substringAfter("=").trim()
                            opt.startsWith("http-referrer=", ignoreCase = true) ->
                                pendingReferrer = opt.substringAfter("=").trim()
                        }
                    }

                    trimmed.startsWith("#KODIPROP:", ignoreCase = true) -> {
                        val prop = trimmed.substringAfter(":").trim()
                        when {
                            prop.startsWith("inputstream.adaptive.license_type=", ignoreCase = true) -> {
                                val raw = prop.substringAfter("=").trim().lowercase()
                                pendingDrmScheme = when {
                                    raw.contains("clearkey") -> "clearkey"
                                    raw.contains("widevine") -> "widevine"
                                    else -> raw
                                }
                            }
                            prop.startsWith("inputstream.adaptive.license_key=", ignoreCase = true) -> {
                                pendingDrmLicense = prop.substringAfter("=").trim()
                            }
                        }
                    }

                    !trimmed.startsWith("#") -> {
                        val (cleanUrl, inlineUa, inlineRef) = parsePipeHeaders(trimmed)
                        if (cleanUrl.isNotBlank()) {
                            val chNumber = if (pendingChno > 0) pendingChno else autoNumber
                            channels.add(
                                ChannelEntity(
                                    playlistId = playlistId,
                                    channelNumber = chNumber,
                                    name = if (hasExtInf && pendingName.isNotBlank()) pendingName else "Channel $chNumber",
                                    streamUrl = cleanUrl,
                                    logoUrl = pendingLogo,
                                    groupTitle = pendingGroup.ifBlank { "Umum" },
                                    tvgId = pendingTvgId.ifBlank { pendingTvgName },
                                    tvgName = pendingTvgName.ifBlank { pendingName },
                                    catchupType = pendingCatchup,
                                    catchupDays = pendingCatchupDays,
                                    catchupSource = pendingCatchupSource,
                                    drmScheme = pendingDrmScheme,
                                    drmLicenseUrl = pendingDrmLicense,
                                    httpUserAgent = inlineUa.ifBlank { pendingUserAgent },
                                    httpReferrer = inlineRef.ifBlank { pendingReferrer }
                                )
                            )
                            autoNumber++
                        }
                        // Reset per-channel state
                        pendingName = ""
                        pendingTvgId = ""
                        pendingTvgName = ""
                        pendingLogo = ""
                        pendingGroup = "Umum"
                        pendingChno = 0
                        pendingCatchup = ""
                        pendingCatchupDays = 0
                        pendingCatchupSource = ""
                        pendingDrmScheme = ""
                        pendingDrmLicense = ""
                        pendingUserAgent = defaultUserAgent
                        pendingReferrer = ""
                        hasExtInf = false
                    }
                }
                line = reader.readLine()
            }
        }

        return M3uParseResult(channels = channels, epgUrls = epgUrls.toList())
    }

    private fun parseAttributes(line: String): Map<String, String> {
        val map = HashMap<String, String>(8)
        for (match in attrRegex.findAll(line)) {
            map[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return map
    }

    private fun findTitleCommaIndex(extInfLine: String): Int {
        var inQuotes = false
        for (i in extInfLine.indices) {
            val c = extInfLine[i]
            if (c == '"') inQuotes = !inQuotes
            else if (c == ',' && !inQuotes) return i
        }
        return extInfLine.lastIndexOf(',')
    }

    private fun parsePipeHeaders(rawUrl: String): Triple<String, String, String> {
        val pipeIdx = rawUrl.indexOf('|')
        if (pipeIdx < 0) return Triple(rawUrl.trim(), "", "")
        val url = rawUrl.substring(0, pipeIdx).trim()
        val params = rawUrl.substring(pipeIdx + 1)
        var ua = ""
        var ref = ""
        params.split("&").forEach { pair ->
            val key = pair.substringBefore("=").trim().lowercase()
            val value = pair.substringAfter("=", "").trim()
            when (key) {
                "user-agent", "useragent" -> ua = value
                "referer", "referrer" -> ref = value
            }
        }
        return Triple(url, ua, ref)
    }
}
