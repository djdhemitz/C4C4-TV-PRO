package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class GroupSummary(
    val groupTitle: String,
    val count: Int
)

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)
}

@Dao
interface ChannelDao {
    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isEnabled = 1
        ORDER BY c.playlistId ASC, c.channelNumber ASC, c.id ASC
        """
    )
    fun observeAllEnabledChannels(): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND c.isFavorite = 1
        ORDER BY c.name ASC
        """
    )
    fun observeFavoriteChannels(): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND c.lastWatchedAt > 0
        ORDER BY c.lastWatchedAt DESC
        LIMIT 30
        """
    )
    fun observeRecentChannels(): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.groupTitle, COUNT(*) AS count FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isEnabled = 1
        GROUP BY c.groupTitle
        ORDER BY c.groupTitle ASC
        """
    )
    fun observeGroups(): Flow<List<GroupSummary>>

    @Query("SELECT * FROM channels WHERE id = :id")
    suspend fun getChannelById(id: Long): ChannelEntity?

    @Query("SELECT streamUrl FROM channels WHERE playlistId = :playlistId AND isFavorite = 1")
    suspend fun getFavoriteUrlsForPlaylist(playlistId: Long): List<String>

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsForPlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: Long, isFavorite: Boolean)

    @Query("UPDATE channels SET lastWatchedAt = :timestamp WHERE id = :channelId")
    suspend fun markWatched(channelId: Long, timestamp: Long)
}

@Dao
interface EpgDao {
    @Query("SELECT * FROM epg_sources ORDER BY id ASC")
    fun observeEpgSources(): Flow<List<EpgSourceEntity>>

    @Query("SELECT * FROM epg_sources WHERE isEnabled = 1")
    suspend fun getEnabledSourcesOnce(): List<EpgSourceEntity>

    @Query("SELECT * FROM epg_sources WHERE url = :url LIMIT 1")
    suspend fun getSourceByUrl(url: String): EpgSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: EpgSourceEntity): Long

    @Update
    suspend fun updateSource(source: EpgSourceEntity)

    @Query("DELETE FROM epg_sources WHERE id = :sourceId")
    suspend fun deleteSource(sourceId: Long)

    @Query("DELETE FROM epg_programs WHERE sourceId = :sourceId")
    suspend fun deleteProgramsBySource(sourceId: Long)

    @Query("DELETE FROM epg_programs")
    suspend fun clearAllPrograms()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE startTimeMs <= :windowEndMs AND endTimeMs >= :windowStartMs
        ORDER BY startTimeMs ASC
        """
    )
    fun observeProgramsInWindow(windowStartMs: Long, windowEndMs: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE LOWER(channelTvgId) = LOWER(:tvgId)
          AND endTimeMs >= :fromMs
          AND startTimeMs <= :toMs
        ORDER BY startTimeMs ASC
        """
    )
    suspend fun getProgramsForChannel(tvgId: String, fromMs: Long, toMs: Long): List<EpgProgramEntity>

    @Query("SELECT COUNT(*) FROM epg_programs")
    suspend fun countPrograms(): Int
}
