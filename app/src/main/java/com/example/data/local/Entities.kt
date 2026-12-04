package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PlaylistType(val label: String) {
    M3U_URL("M3U / M3U8 URL"),
    M3U_LOCAL("File M3U Lokal"),
    XTREAM_CODES("Xtream Codes"),
    STALKER_MAC("Stalker Portal MAC")
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String, // PlaylistType.name
    val url: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = "",
    val epgUrl: String = "",
    val userAgent: String = "",
    val outputFormat: String = "ts", // ts or m3u8 for Xtream
    val channelCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val playlistType: PlaylistType
        get() = runCatching { PlaylistType.valueOf(type) }.getOrDefault(PlaylistType.M3U_URL)
}

@Entity(
    tableName = "channels",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("playlistId"),
        Index("groupTitle"),
        Index("tvgId"),
        Index("isFavorite")
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val channelNumber: Int = 0,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val groupTitle: String = "Umum",
    val tvgId: String = "",
    val tvgName: String = "",
    val catchupType: String = "", // default, append, shift, flussonic, xc, stalker
    val catchupDays: Int = 0,
    val catchupSource: String = "",
    val drmScheme: String = "", // clearkey, widevine, playready
    val drmLicenseUrl: String = "",
    val manifestType: String = "", // mpd, hls, ism, ts, rtsp, or blank for auto
    val httpUserAgent: String = "",
    val httpReferrer: String = "",
    val httpHeadersJson: String = "", // JSON map of Origin, Cookie, Authorization, custom headers
    val xtreamStreamId: String = "",
    val stalkerCmd: String = "",
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long = 0L
) {
    val supportsCatchUp: Boolean
        get() = catchupDays > 0 || catchupType.isNotBlank() || catchupSource.isNotBlank()
}

@Entity(tableName = "epg_sources")
data class EpgSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val url: String,
    val playlistId: Long? = null,
    val programCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val isEnabled: Boolean = true
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["channelTvgId", "startTimeMs", "endTimeMs"]),
        Index(value = ["endTimeMs"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceId: Long,
    val channelTvgId: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long
)
