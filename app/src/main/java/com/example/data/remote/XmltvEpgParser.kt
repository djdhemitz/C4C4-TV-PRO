package com.example.data.remote

import android.util.Xml
import com.example.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

object XmltvEpgParser {

    private const val BATCH_SIZE = 500

    /**
     * Streams an XMLTV (.xml or .xml.gz) input stream and emits batches of programs
     * within a relevant time window (past 7 days to next 3 days) to keep STB RAM & DB fast.
     */
    suspend fun parseAndEmit(
        rawStream: InputStream,
        sourceId: Long,
        onBatch: suspend (List<EpgProgramEntity>) -> Unit
    ): Int {
        val buffered = BufferedInputStream(rawStream, 16 * 1024)
        buffered.mark(4)
        val b1 = buffered.read()
        val b2 = buffered.read()
        buffered.reset()

        val effectiveStream: InputStream = if (b1 == 0x1F && b2 == 0x8B) {
            GZIPInputStream(buffered)
        } else {
            buffered
        }

        val now = System.currentTimeMillis()
        val windowStart = now - 7L * 24 * 60 * 60 * 1000 // Keep 7 days for Catch-Up!
        val windowEnd = now + 3L * 24 * 60 * 60 * 1000   // Keep 3 days ahead

        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(effectiveStream, null)
        }

        val batch = ArrayList<EpgProgramEntity>(BATCH_SIZE)
        var totalInserted = 0

        var inProgramme = false
        var currentChannel = ""
        var currentStartMs = 0L
        var currentStopMs = 0L
        var currentTitle = ""
        var currentDesc = ""
        var currentCategory = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    currentTag = tag
                    if (tag == "programme") {
                        inProgramme = true
                        currentChannel = parser.getAttributeValue(null, "channel").orEmpty().trim()
                        currentStartMs = parseXmltvTimestamp(parser.getAttributeValue(null, "start"))
                        currentStopMs = parseXmltvTimestamp(parser.getAttributeValue(null, "stop"))
                        currentTitle = ""
                        currentDesc = ""
                        currentCategory = ""
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inProgramme) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> if (currentTitle.isEmpty()) currentTitle = text.trim()
                            "desc" -> if (currentDesc.isEmpty()) currentDesc = text.trim()
                            "category" -> if (currentCategory.isEmpty()) currentCategory = text.trim()
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    if (tag == "programme" && inProgramme) {
                        inProgramme = false
                        val stopMs = if (currentStopMs > currentStartMs) currentStopMs else currentStartMs + 3_600_000L
                        if (
                            currentChannel.isNotBlank() &&
                            currentStartMs > 0L &&
                            currentTitle.isNotBlank() &&
                            stopMs >= windowStart &&
                            currentStartMs <= windowEnd
                        ) {
                            batch.add(
                                EpgProgramEntity(
                                    sourceId = sourceId,
                                    channelTvgId = currentChannel,
                                    title = currentTitle,
                                    description = currentDesc,
                                    category = currentCategory,
                                    startTimeMs = currentStartMs,
                                    endTimeMs = stopMs
                                )
                            )
                            if (batch.size >= BATCH_SIZE) {
                                onBatch(batch.toList())
                                totalInserted += batch.size
                                batch.clear()
                            }
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            totalInserted += batch.size
            batch.clear()
        }

        effectiveStream.close()
        return totalInserted
    }

    /**
     * Parses XMLTV date strings like `20261201200000 +0700`, `20261201200000 UTC`, or `20261201200000`.
     */
    fun parseXmltvTimestamp(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
        val formats = arrayOf(
            "yyyyMMddHHmmss Z",
            "yyyyMMddHHmmssZ",
            "yyyyMMddHHmmss"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                if (!pattern.contains("Z")) {
                    sdf.timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return 0L
    }
}
