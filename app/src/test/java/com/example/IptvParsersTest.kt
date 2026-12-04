package com.example

import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.remote.CatchUpUrlBuilder
import com.example.data.remote.M3uParser
import com.example.data.remote.StalkerPortalClient
import com.example.data.remote.XmltvEpgParser
import com.example.data.remote.XtreamCodesClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class IptvParsersTest {

    @Test
    fun m3uParser_extractsChannelsEpgDrmCatchUpAndHeaders() {
        val sampleM3u = """
            #EXTM3U url-tvg="https://epg.example.com/guide.xml.gz"
            #EXTINF:-1 tvg-id="tvri.id" tvg-name="TVRI Nasional" tvg-chno="1" tvg-logo="https://img.example.com/tvri.png" group-title="Indonesia" catchup="flussonic" catchup-days="7",TVRI HD
            #EXTVLCOPT:http-user-agent=CustomTV/2.0
            #EXTVLCOPT:http-referrer=https://ref.example.com
            https://stream.example.com/tvri/index.m3u8
            #EXTINF:-1 tvg-id="dash.id" group-title="Sports",Sports DASH
            #KODIPROP:inputstream.adaptive.license_type=org.w3.clearkey
            #KODIPROP:inputstream.adaptive.license_key=00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100
            https://cdn.example.com/live/manifest.mpd|User-Agent=DashAgent/1.0
        """.trimIndent()

        val result = M3uParser.parse(ByteArrayInputStream(sampleM3u.toByteArray()), playlistId = 42L)

        assertEquals(1, result.epgUrls.size)
        assertEquals("https://epg.example.com/guide.xml.gz", result.epgUrls.first())
        assertEquals(2, result.channels.size)

        val ch1 = result.channels[0]
        assertEquals("TVRI HD", ch1.name)
        assertEquals(1, ch1.channelNumber)
        assertEquals("tvri.id", ch1.tvgId)
        assertEquals("Indonesia", ch1.groupTitle)
        assertEquals("flussonic", ch1.catchupType)
        assertEquals(7, ch1.catchupDays)
        assertTrue(ch1.supportsCatchUp)
        assertEquals("CustomTV/2.0", ch1.httpUserAgent)
        assertEquals("https://ref.example.com", ch1.httpReferrer)

        val ch2 = result.channels[1]
        assertEquals("Sports DASH", ch2.name)
        assertEquals("clearkey", ch2.drmScheme)
        assertEquals("00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100", ch2.drmLicenseUrl)
        assertEquals("https://cdn.example.com/live/manifest.mpd", ch2.streamUrl)
        assertEquals("DashAgent/1.0", ch2.httpUserAgent)
    }

    @Test
    fun catchUpUrlBuilder_buildsXtreamAndFlussonicUrls() {
        val startMs = 1_764_600_000_000L // UTC timestamp
        val endMs = startMs + 3_600_000L // 60 minutes
        val program = EpgProgramEntity(
            sourceId = 1L,
            channelTvgId = "ch1",
            title = "Evening News",
            startTimeMs = startMs,
            endTimeMs = endMs
        )

        val xtreamPlaylist = PlaylistEntity(
            id = 1L,
            name = "MyXtream",
            type = PlaylistType.XTREAM_CODES.name,
            url = "http://demo.xtream.local:8080",
            username = "alice",
            password = "secret",
            outputFormat = "ts"
        )
        val xtreamChannel = ChannelEntity(
            playlistId = 1L,
            name = "News HD",
            streamUrl = "http://demo.xtream.local:8080/live/alice/secret/999.ts",
            catchupType = "xc",
            catchupDays = 3,
            xtreamStreamId = "999"
        )

        val xcUrl = CatchUpUrlBuilder.buildCatchUpUrl(xtreamChannel, program, xtreamPlaylist)
        assertTrue(xcUrl.startsWith("http://demo.xtream.local:8080/timeshift/alice/secret/60/"))
        assertTrue(xcUrl.endsWith("/999.ts"))

        val flussonicChannel = ChannelEntity(
            playlistId = 2L,
            name = "Movie HD",
            streamUrl = "https://cdn.local/movie/index.m3u8",
            catchupType = "flussonic",
            catchupDays = 5
        )
        val fsUrl = CatchUpUrlBuilder.buildCatchUpUrl(flussonicChannel, program, null)
        assertEquals("https://cdn.local/movie/archive-${startMs / 1000L}-3600.m3u8", fsUrl)
    }

    @Test
    fun xmltvTimestampAndPortalNormalizers_workCorrectly() {
        val ts = XmltvEpgParser.parseXmltvTimestamp("20261201200000 +0700")
        assertTrue(ts > 0L)
        assertEquals("00:1A:79:AB:CD:EF", StalkerPortalClient.normalizeMac("00-1a-79-ab-cd-ef"))
        assertEquals("http://portal.test:8080/portal.php", StalkerPortalClient.resolvePortalEndpoint("portal.test:8080/c/"))
        assertEquals("http://server.test:8080", XtreamCodesClient.normalizeBaseUrl("server.test:8080/player_api.php"))
    }
}
