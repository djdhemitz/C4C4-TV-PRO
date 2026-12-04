package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.c4c4DataStore: DataStore<Preferences> by preferencesDataStore(name = "c4c4_settings")

enum class BufferProfile(val label: String, val minBufferMs: Int, val maxBufferMs: Int, val playbackStartMs: Int) {
    LOW_LATENCY("Cepat (Low Latency)", 2_000, 12_000, 800),
    BALANCED("Seimbang (Rekomendasi)", 5_000, 25_000, 1_500),
    HIGH_STABILITY("Stabil (STB / Jaringan Lemah)", 12_000, 50_000, 3_500)
}

enum class DecoderMode(val label: String) {
    AUTO("Otomatis (Hardware + Fallback)"),
    HARDWARE("Hardware (Hemat Baterai/STB)"),
    SOFTWARE("Software (Kompatibilitas Maksimal)")
}

enum class VideoAspectMode(val label: String) {
    FIT("Normal (Fit)"),
    FILL("Penuh (Stretch)"),
    ZOOM("Zoom (Crop)")
}

enum class DisplayMode(val label: String) {
    AUTO("Otomatis"),
    TV_STB("Android TV / STB"),
    MOBILE("HP Mobile")
}

data class PlayerSettings(
    val displayMode: DisplayMode = DisplayMode.TV_STB,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val epgOffsetHours: Int = 0,
    val autoPlayLastChannel: Boolean = true,
    val showClockOverlay: Boolean = true,
    val customUserAgent: String = DEFAULT_USER_AGENT,
    val lastChannelId: Long = -1L
) {
    companion object {
        const val DEFAULT_USER_AGENT = "C4C4-TV-Pro/2.0 (Linux; Android)"
    }
}

class PlayerSettingsRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_MODE = stringPreferencesKey("display_mode")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val EPG_OFFSET_HOURS = intPreferencesKey("epg_offset_hours")
        val AUTO_PLAY_LAST = booleanPreferencesKey("auto_play_last")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val USER_AGENT = stringPreferencesKey("user_agent")
        val LAST_CHANNEL_ID = longPreferencesKey("last_channel_id")
    }

    val settings: Flow<PlayerSettings> = context.c4c4DataStore.data.map { prefs ->
        PlayerSettings(
            displayMode = prefs[Keys.DISPLAY_MODE]
                ?.let { runCatching { DisplayMode.valueOf(it) }.getOrNull() }
                ?: DisplayMode.TV_STB,
            bufferProfile = prefs[Keys.BUFFER_PROFILE]
                ?.let { runCatching { BufferProfile.valueOf(it) }.getOrNull() }
                ?: BufferProfile.BALANCED,
            decoderMode = prefs[Keys.DECODER_MODE]
                ?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() }
                ?: DecoderMode.AUTO,
            aspectMode = prefs[Keys.ASPECT_MODE]
                ?.let { runCatching { VideoAspectMode.valueOf(it) }.getOrNull() }
                ?: VideoAspectMode.FIT,
            epgOffsetHours = prefs[Keys.EPG_OFFSET_HOURS] ?: 0,
            autoPlayLastChannel = prefs[Keys.AUTO_PLAY_LAST] ?: true,
            showClockOverlay = prefs[Keys.SHOW_CLOCK] ?: true,
            customUserAgent = prefs[Keys.USER_AGENT]?.ifBlank { PlayerSettings.DEFAULT_USER_AGENT }
                ?: PlayerSettings.DEFAULT_USER_AGENT,
            lastChannelId = prefs[Keys.LAST_CHANNEL_ID] ?: -1L
        )
    }

    suspend fun setDisplayMode(mode: DisplayMode) {
        context.c4c4DataStore.edit { it[Keys.DISPLAY_MODE] = mode.name }
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.c4c4DataStore.edit { it[Keys.BUFFER_PROFILE] = profile.name }
    }

    suspend fun setDecoderMode(mode: DecoderMode) {
        context.c4c4DataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setAspectMode(mode: VideoAspectMode) {
        context.c4c4DataStore.edit { it[Keys.ASPECT_MODE] = mode.name }
    }

    suspend fun setEpgOffsetHours(hours: Int) {
        context.c4c4DataStore.edit { it[Keys.EPG_OFFSET_HOURS] = hours.coerceIn(-12, 12) }
    }

    suspend fun setAutoPlayLastChannel(enabled: Boolean) {
        context.c4c4DataStore.edit { it[Keys.AUTO_PLAY_LAST] = enabled }
    }

    suspend fun setShowClockOverlay(enabled: Boolean) {
        context.c4c4DataStore.edit { it[Keys.SHOW_CLOCK] = enabled }
    }

    suspend fun setCustomUserAgent(ua: String) {
        context.c4c4DataStore.edit {
            it[Keys.USER_AGENT] = ua.trim().ifBlank { PlayerSettings.DEFAULT_USER_AGENT }
        }
    }

    suspend fun setLastChannelId(channelId: Long) {
        context.c4c4DataStore.edit { it[Keys.LAST_CHANNEL_ID] = channelId }
    }
}
