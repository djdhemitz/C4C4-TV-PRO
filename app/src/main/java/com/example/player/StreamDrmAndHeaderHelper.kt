package com.example.player

import android.util.Base64
import com.example.data.local.ChannelEntity
import com.example.data.prefs.PlayerSettings
import com.example.data.remote.M3uParser

enum class StreamFormat(val badge: String) {
    DASH("DASH MPD"),
    HLS("HLS"),
    SMOOTH_STREAMING("MSS"),
    RTSP("RTSP"),
    PROGRESSIVE("MPEG-TS")
}

data class ParsedLicenseConfig(
    val rawKeyOrUrl: String,
    val isRemoteUrl: Boolean,
    val licenseUrl: String,
    val licenseHeaders: Map<String, String>
)

object StreamDrmAndHeaderHelper {

    fun mergeChannelHeaders(
        channel: ChannelEntity,
        defaultUserAgent: String
    ): LinkedHashMap<String, String> {
        val headers = LinkedHashMap<String, String>()
        val resolvedUa = channel.httpUserAgent.ifBlank { defaultUserAgent }.ifBlank { PlayerSettings.DEFAULT_USER_AGENT }
        headers["User-Agent"] = resolvedUa

        if (channel.httpReferrer.isNotBlank()) {
            headers["Referer"] = channel.httpReferrer
        }

        if (channel.httpHeadersJson.isNotBlank()) {
            M3uParser.parseFlatJsonObject(channel.httpHeadersJson).forEach { (k, v) ->
                when (k.lowercase()) {
                    "user-agent", "useragent" -> headers["User-Agent"] = v
                    "referer", "referrer" -> headers["Referer"] = v
                    "origin" -> headers["Origin"] = v
                    "cookie" -> headers["Cookie"] = v
                    "authorization" -> headers["Authorization"] = v
                    else -> headers[k] = v
                }
            }
        }
        return headers
    }

    /**
     * Parses Kodi/IPTV license_key formats:
     * - `https://license.server/wv|User-Agent=abc&Authorization=Bearer+123|R{SSM}|`
     * - `https://license.server/clearkey?id=123`
     * - `kidHex:keyHex` or `kid1:key1,kid2:key2` or `kidB64:keyB64`
     * - `{"keys":[{"kty":"oct","kid":"...","k":"..."}]}`
     */
    fun parseLicenseConfig(rawLicense: String): ParsedLicenseConfig {
        val trimmed = rawLicense.trim()
        val isHttp = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)

        if (!isHttp) {
            return ParsedLicenseConfig(
                rawKeyOrUrl = trimmed,
                isRemoteUrl = false,
                licenseUrl = "",
                licenseHeaders = emptyMap()
            )
        }

        val pipeSegments = trimmed.split("|")
        val cleanUrl = pipeSegments.first().trim()
        val licenseHeaders = if (pipeSegments.size >= 2 && pipeSegments[1].isNotBlank()) {
            M3uParser.parseQueryHeaders(pipeSegments[1])
        } else {
            emptyMap()
        }

        return ParsedLicenseConfig(
            rawKeyOrUrl = trimmed,
            isRemoteUrl = true,
            licenseUrl = cleanUrl,
            licenseHeaders = licenseHeaders
        )
    }

    /**
     * Converts inline ClearKey specifications into valid W3C ClearKey JWK JSON.
     * Supports:
     * 1. Raw JWK JSON (`{"keys":[...]}`)
     * 2. Key-value JSON map (`{"kidHex":"keyHex", ...}`)
     * 3. Single or multiple `kid:key` pairs separated by `,`, `;`, or newline (Hex OR Base64/Base64URL)
     * Returns null for remote HTTP/HTTPS URLs or invalid strings.
     */
    fun buildClearKeyJwkJson(rawKey: String): String? {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            return null
        }

        if (trimmed.startsWith("{")) {
            if (trimmed.contains("\"keys\"") && trimmed.contains("[")) {
                return if (trimmed.contains("\"type\"")) {
                    trimmed
                } else {
                    val lastBrace = trimmed.lastIndexOf('}')
                    if (lastBrace > 0) {
                        trimmed.substring(0, lastBrace) + ""","type":"temporary"}"""
                    } else {
                        trimmed
                    }
                }
            }

            // Format: {"kidHex1":"keyHex1", "kidHex2":"keyHex2"}
            val mapEntries = M3uParser.parseFlatJsonObject(trimmed)
            val keyObjects = ArrayList<String>()
            mapEntries.forEach { (kidRaw, keyRaw) ->
                val kidB64 = normalizeClearKeyPartToBase64Url(kidRaw) ?: return@forEach
                val keyB64 = normalizeClearKeyPartToBase64Url(keyRaw) ?: return@forEach
                keyObjects.add("""{"kty":"oct","kid":"$kidB64","k":"$keyB64"}""")
            }
            return if (keyObjects.isEmpty()) null else buildJwkEnvelope(keyObjects)
        }

        val pairs = trimmed.split(",", ";", "\n", "\r")
            .map { it.trim() }
            .filter { it.contains(":") }
        if (pairs.isEmpty()) return null

        val keyObjects = ArrayList<String>()
        for (pair in pairs) {
            val colonIdx = pair.indexOf(':')
            if (colonIdx <= 0 || colonIdx >= pair.lastIndex) continue
            val kidRaw = pair.substring(0, colonIdx).trim()
            val keyRaw = pair.substring(colonIdx + 1).trim()
            val kidB64 = normalizeClearKeyPartToBase64Url(kidRaw) ?: continue
            val keyB64 = normalizeClearKeyPartToBase64Url(keyRaw) ?: continue
            keyObjects.add("""{"kty":"oct","kid":"$kidB64","k":"$keyB64"}""")
        }
        return if (keyObjects.isEmpty()) null else buildJwkEnvelope(keyObjects)
    }

    private fun buildJwkEnvelope(keyObjects: List<String>): String {
        return """{"keys":[${keyObjects.joinToString(",")}],"type":"temporary"}"""
    }

    internal fun normalizeClearKeyPartToBase64Url(raw: String): String? {
        val clean = raw.trim().removeSurrounding("\"").removeSurrounding("'")
        if (clean.isBlank()) return null

        val hexCandidate = clean.replace("-", "")
        if (hexCandidate.length == 32 && hexCandidate.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return hexToBase64Url(hexCandidate)
        }

        // Support Base64 or Base64URL encoded 16-byte key/kid (22-24 chars)
        val b64Url = clean.replace('+', '-').replace('/', '_').trimEnd('=')
        if (b64Url.length in 20..26 && b64Url.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
            return b64Url
        }

        // General even-length hex fallback
        if (hexCandidate.length >= 16 && hexCandidate.length % 2 == 0 &&
            hexCandidate.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        ) {
            return hexToBase64Url(hexCandidate)
        }

        return null
    }

    internal fun hexToBase64Url(hex: String): String? {
        val clean = hex.replace("-", "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return runCatching {
            val bytes = ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            encodeBase64Url(bytes)
        }.getOrNull()
    }

    private fun encodeBase64Url(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        } catch (_: Throwable) {
            java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }

    fun detectStreamFormat(
        url: String,
        manifestType: String = "",
        contentType: String = "",
        bodySnippet: String = ""
    ): StreamFormat? {
        // 1. Explicit #KODIPROP manifest_type
        when (manifestType.trim().lowercase()) {
            "mpd", "dash" -> return StreamFormat.DASH
            "hls", "m3u8" -> return StreamFormat.HLS
            "ism", "isml", "smooth" -> return StreamFormat.SMOOTH_STREAMING
            "rtsp" -> return StreamFormat.RTSP
            "ts", "mpegts" -> return StreamFormat.PROGRESSIVE
        }

        // 2. Probed body snippet (highest confidence when extensionless)
        val snippetTrim = bodySnippet.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        if (snippetTrim.isNotEmpty()) {
            if (snippetTrim.contains("<MPD", ignoreCase = true) ||
                snippetTrim.contains("urn:mpeg:dash:schema:mpd", ignoreCase = true)
            ) {
                return StreamFormat.DASH
            }
            if (snippetTrim.startsWith("#EXTM3U", ignoreCase = true)) {
                return StreamFormat.HLS
            }
            if (snippetTrim.contains("<SmoothStreamingMedia", ignoreCase = true)) {
                return StreamFormat.SMOOTH_STREAMING
            }
        }

        // 3. HTTP Content-Type header
        val ct = contentType.lowercase()
        when {
            ct.contains("dash+xml") || ct.contains("application/mpd") -> return StreamFormat.DASH
            ct.contains("mpegurl") -> return StreamFormat.HLS
            ct.contains("ms-sstr+xml") -> return StreamFormat.SMOOTH_STREAMING
            ct.contains("mp2t") || ct.contains("video/mp4") || ct.contains("video/x-matroska") -> return StreamFormat.PROGRESSIVE
        }

        // 4. URL heuristics
        val lower = url.lowercase()
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        return when {
            lower.startsWith("rtsp://") || lower.startsWith("rtsps://") -> StreamFormat.RTSP
            pathOnly.endsWith(".mpd") ||
                lower.contains(".mpd?") ||
                lower.contains("/dash/") ||
                lower.contains("format=mpd") ||
                lower.contains("type=mpd") ||
                lower.contains("manifest(format=mpd") -> StreamFormat.DASH
            pathOnly.endsWith(".m3u8") ||
                pathOnly.endsWith(".m3u") ||
                lower.contains(".m3u8?") ||
                lower.contains("/hls/") ||
                lower.contains("format=m3u8") ||
                lower.contains("format=hls") -> StreamFormat.HLS
            pathOnly.endsWith(".ism") ||
                pathOnly.endsWith(".isml") ||
                lower.contains(".ism/manifest") ||
                lower.contains(".isml/manifest") -> StreamFormat.SMOOTH_STREAMING
            pathOnly.endsWith(".ts") ||
                pathOnly.endsWith(".mp4") ||
                pathOnly.endsWith(".mkv") ||
                pathOnly.endsWith(".flv") -> StreamFormat.PROGRESSIVE
            else -> null
        }
    }

    fun hasUnambiguousFormat(url: String, manifestType: String): Boolean {
        return detectStreamFormat(url = url, manifestType = manifestType) != null
    }
}
