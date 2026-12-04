package com.example.data.remote

import com.example.data.local.ChannelEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URLDecoder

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
            var pendingManifestType = ""
            var pendingUserAgent = defaultUserAgent
            var pendingReferrer = ""
            val pendingHeaders = LinkedHashMap<String, String>()
            var hasExtInf = false
            var autoNumber = 1

            var line = reader.readLine()
            while (line != null) {
                // Strip UTF-8 BOM if present on first line
                val trimmed = line.removePrefix("\uFEFF").trim()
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
                        attrs["http-user-agent"]?.trim()?.takeIf { it.isNotBlank() }?.let { pendingUserAgent = it }
                        attrs["http-referrer"]?.trim()?.takeIf { it.isNotBlank() }?.let { pendingReferrer = it }
                        attrs["http-referer"]?.trim()?.takeIf { it.isNotBlank() }?.let { pendingReferrer = it }
                        attrs["http-origin"]?.trim()?.takeIf { it.isNotBlank() }?.let { pendingHeaders["Origin"] = it }
                    }

                    trimmed.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = trimmed.substringAfter(":").trim()
                        if (grp.isNotBlank()) pendingGroup = grp
                    }

                    trimmed.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                        val rawJson = trimmed.substringAfter(":").trim()
                        parseExtHttpJson(rawJson).forEach { (k, v) ->
                            applyParsedHeader(
                                key = k,
                                value = v,
                                headers = pendingHeaders,
                                onUserAgent = { pendingUserAgent = it },
                                onReferrer = { pendingReferrer = it }
                            )
                        }
                    }

                    trimmed.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = trimmed.substringAfter(":").trim()
                        val eqIdx = opt.indexOf('=')
                        if (eqIdx > 0) {
                            val key = opt.substring(0, eqIdx).trim().lowercase()
                            val value = opt.substring(eqIdx + 1).trim()
                            when (key) {
                                "http-user-agent" -> if (value.isNotBlank()) pendingUserAgent = value
                                "http-referrer", "http-referer" -> if (value.isNotBlank()) pendingReferrer = value
                                "http-origin" -> if (value.isNotBlank()) pendingHeaders["Origin"] = value
                                "http-cookie" -> if (value.isNotBlank()) pendingHeaders["Cookie"] = value
                                "http-header" -> {
                                    val colonIdx = value.indexOf(':')
                                    if (colonIdx > 0) {
                                        applyParsedHeader(
                                            key = value.substring(0, colonIdx),
                                            value = value.substring(colonIdx + 1),
                                            headers = pendingHeaders,
                                            onUserAgent = { pendingUserAgent = it },
                                            onReferrer = { pendingReferrer = it }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    trimmed.startsWith("#KODIPROP:", ignoreCase = true) -> {
                        val prop = trimmed.substringAfter(":").trim()
                        val eqIdx = prop.indexOf('=')
                        if (eqIdx > 0) {
                            val key = prop.substring(0, eqIdx).trim().lowercase()
                            val value = prop.substring(eqIdx + 1).trim()
                            when (key) {
                                "inputstream.adaptive.manifest_type" -> {
                                    pendingManifestType = normalizeManifestType(value)
                                }

                                "inputstream.adaptive.license_type" -> {
                                    pendingDrmScheme = normalizeDrmScheme(value)
                                }

                                "inputstream.adaptive.license_key" -> {
                                    pendingDrmLicense = value
                                }

                                "inputstream.adaptive.stream_headers",
                                "inputstream.adaptive.manifest_headers",
                                "inputstream.adaptive.common_headers" -> {
                                    parseQueryHeaders(value).forEach { (hk, hv) ->
                                        applyParsedHeader(
                                            key = hk,
                                            value = hv,
                                            headers = pendingHeaders,
                                            onUserAgent = { pendingUserAgent = it },
                                            onReferrer = { pendingReferrer = it }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    !trimmed.startsWith("#") -> {
                        val parsedPipe = parsePipeHeaders(trimmed)
                        if (parsedPipe.url.isNotBlank()) {
                            val mergedHeaders = LinkedHashMap<String, String>(pendingHeaders)
                            var finalUa = pendingUserAgent
                            var finalRef = pendingReferrer

                            parsedPipe.headers.forEach { (hk, hv) ->
                                applyParsedHeader(
                                    key = hk,
                                    value = hv,
                                    headers = mergedHeaders,
                                    onUserAgent = { finalUa = it },
                                    onReferrer = { finalRef = it }
                                )
                            }

                            // Auto-infer ClearKey if license_key is present without license_type
                            val effectiveDrmScheme = if (pendingDrmScheme.isBlank() && pendingDrmLicense.isNotBlank()) {
                                inferDrmSchemeFromKey(pendingDrmLicense)
                            } else {
                                pendingDrmScheme
                            }

                            val headersJson = encodeHeadersToJson(mergedHeaders)
                            val chNumber = if (pendingChno > 0) pendingChno else autoNumber
                            channels.add(
                                ChannelEntity(
                                    playlistId = playlistId,
                                    channelNumber = chNumber,
                                    name = if (hasExtInf && pendingName.isNotBlank()) pendingName else "Channel $chNumber",
                                    streamUrl = parsedPipe.url,
                                    logoUrl = pendingLogo,
                                    groupTitle = pendingGroup.ifBlank { "Umum" },
                                    tvgId = pendingTvgId.ifBlank { pendingTvgName },
                                    tvgName = pendingTvgName.ifBlank { pendingName },
                                    catchupType = pendingCatchup,
                                    catchupDays = pendingCatchupDays,
                                    catchupSource = pendingCatchupSource,
                                    drmScheme = effectiveDrmScheme,
                                    drmLicenseUrl = pendingDrmLicense,
                                    manifestType = pendingManifestType,
                                    httpUserAgent = finalUa,
                                    httpReferrer = finalRef,
                                    httpHeadersJson = headersJson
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
                        pendingManifestType = ""
                        pendingUserAgent = defaultUserAgent
                        pendingReferrer = ""
                        pendingHeaders.clear()
                        hasExtInf = false
                    }
                }
                line = reader.readLine()
            }
        }

        return M3uParseResult(channels = channels, epgUrls = epgUrls.toList())
    }

    internal fun normalizeManifestType(raw: String): String {
        val v = raw.trim().lowercase()
        return when {
            v == "mpd" || v.contains("dash") -> "mpd"
            v == "hls" || v.contains("m3u8") -> "hls"
            v == "ism" || v == "isml" || v.contains("smooth") -> "ism"
            v == "rtsp" -> "rtsp"
            v == "ts" || v.contains("mpegts") -> "ts"
            else -> v
        }
    }

    internal fun normalizeDrmScheme(raw: String): String {
        val v = raw.trim().lowercase()
        return when {
            v.contains("clearkey") -> "clearkey"
            v.contains("widevine") -> "widevine"
            v.contains("playready") -> "playready"
            else -> v
        }
    }

    private fun inferDrmSchemeFromKey(licenseKey: String): String {
        val trimmed = licenseKey.trim()
        return when {
            trimmed.startsWith("{") -> "clearkey"
            !trimmed.startsWith("http://", true) &&
                !trimmed.startsWith("https://", true) &&
                trimmed.contains(":") -> "clearkey"
            else -> ""
        }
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

    data class PipeParsedUrl(
        val url: String,
        val headers: Map<String, String>
    )

    internal fun parsePipeHeaders(rawUrl: String): PipeParsedUrl {
        val pipeIdx = rawUrl.indexOf('|')
        if (pipeIdx < 0) return PipeParsedUrl(rawUrl.trim(), emptyMap())
        val url = rawUrl.substring(0, pipeIdx).trim()
        val params = rawUrl.substring(pipeIdx + 1)
        return PipeParsedUrl(url, parseQueryHeaders(params))
    }

    internal fun parseQueryHeaders(rawParams: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        if (rawParams.isBlank()) return result
        rawParams.split("&").forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val rawKey = pair.substring(0, eqIdx).trim()
                val rawVal = pair.substring(eqIdx + 1).trim()
                val decodedKey = safeUrlDecode(rawKey)
                val decodedVal = safeUrlDecode(rawVal)
                if (decodedKey.isNotBlank() && decodedVal.isNotBlank()) {
                    result[decodedKey] = decodedVal
                }
            }
        }
        return result
    }

    internal fun parseFlatJsonObject(rawJson: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return result
        val pairRegex = Regex(""""((?:\\.|[^"\\])*)"\s*:\s*"((?:\\.|[^"\\])*)"""")
        for (match in pairRegex.findAll(trimmed)) {
            val k = unescapeJsonString(match.groupValues[1]).trim()
            val v = unescapeJsonString(match.groupValues[2]).trim()
            if (k.isNotBlank() && v.isNotBlank()) {
                result[k] = v
            }
        }
        return result
    }

    private fun parseExtHttpJson(rawJson: String): Map<String, String> = parseFlatJsonObject(rawJson)

    private fun applyParsedHeader(
        key: String,
        value: String,
        headers: MutableMap<String, String>,
        onUserAgent: (String) -> Unit,
        onReferrer: (String) -> Unit
    ) {
        val cleanKey = key.trim()
        val cleanVal = value.trim().removeSurrounding("\"").removeSurrounding("'")
        if (cleanKey.isBlank() || cleanVal.isBlank()) return
        when (cleanKey.lowercase()) {
            "user-agent", "useragent" -> onUserAgent(cleanVal)
            "referer", "referrer" -> onReferrer(cleanVal)
            "origin" -> headers["Origin"] = cleanVal
            "cookie" -> headers["Cookie"] = cleanVal
            "authorization" -> headers["Authorization"] = cleanVal
            else -> headers[cleanKey] = cleanVal
        }
    }

    private fun safeUrlDecode(input: String): String {
        if (!input.contains('%')) return input
        return runCatching {
            URLDecoder.decode(input.replace("+", "%2B"), "UTF-8")
        }.getOrDefault(input)
    }

    internal fun encodeHeadersToJson(headers: Map<String, String>): String {
        if (headers.isEmpty()) return ""
        return headers.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            """"${escapeJsonString(k)}":"${escapeJsonString(v)}""""
        }
    }

    internal fun escapeJsonString(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    private fun unescapeJsonString(s: String): String = buildString(s.length) {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (val next = s[i + 1]) {
                    '"' -> append('"')
                    '\\' -> append('\\')
                    '/' -> append('/')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    else -> append(next)
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
