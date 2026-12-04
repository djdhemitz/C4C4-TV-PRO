package com.example.ui.screens

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.prefs.BufferProfile
import com.example.data.prefs.DecoderMode
import com.example.data.prefs.DisplayMode
import com.example.data.prefs.PlayerSettings
import com.example.data.prefs.VideoAspectMode
import com.example.ui.theme.CatchUpEmerald
import com.example.ui.theme.CyanGlowSurface
import com.example.ui.theme.DimSlateText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: PlayerSettings,
    onSetDisplayMode: (DisplayMode) -> Unit,
    onSetBufferProfile: (BufferProfile) -> Unit,
    onSetDecoderMode: (DecoderMode) -> Unit,
    onSetAspectMode: (VideoAspectMode) -> Unit,
    onSetEpgOffset: (Int) -> Unit,
    onSetAutoPlayLast: (Boolean) -> Unit,
    onSetShowClock: (Boolean) -> Unit,
    onSaveUserAgent: (String) -> Unit,
    onClearEpgCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTvDevice = remember {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }
    var uaInput by remember(settings.customUserAgent) { mutableStateOf(settings.customUserAgent) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MidnightSurface,
            border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Pengaturan Sistem & Pemutar", style = MaterialTheme.typography.headlineSmall, color = IceWhite)
                Text(
                    text = "Optimasi performa untuk HP, STB, Android TV & Google TV",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverText
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .testTag("settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. Device Display Mode (HP vs Android TV / STB Preview)
            item {
                SettingsCard(title = "Mode Tampilan Perangkat (TV / STB / HP)") {
                    Text(
                        text = "Aktifkan Android TV / STB untuk membuka antarmuka 3-panel lanskap TiviMate secara instan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.displayMode == mode,
                                onClick = { onSetDisplayMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianBg,
                                    labelColor = SilverText,
                                    selectedContainerColor = CyanGlowSurface,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                }
            }

            // 1. Player Engine Settings
            item {
                SettingsCard(title = "Mesin Pemutar Media3 (ExoPlayer)") {
                    Text("Profil Buffer Jaringan", style = MaterialTheme.typography.titleSmall, color = SilverText)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BufferProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = settings.bufferProfile == profile,
                                onClick = { onSetBufferProfile(profile) },
                                label = { Text(profile.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianBg,
                                    labelColor = SilverText,
                                    selectedContainerColor = CyanGlowSurface,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Mode Video Decoder", style = MaterialTheme.typography.titleSmall, color = SilverText)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DecoderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.decoderMode == mode,
                                onClick = { onSetDecoderMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianBg,
                                    labelColor = SilverText,
                                    selectedContainerColor = CyanGlowSurface,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Rasio Layar Default", style = MaterialTheme.typography.titleSmall, color = SilverText)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoAspectMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.aspectMode == mode,
                                onClick = { onSetAspectMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianBg,
                                    labelColor = SilverText,
                                    selectedContainerColor = CyanGlowSurface,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                    Spacer(Modifier.height(8.dp))

                    ToggleRow(
                        title = "Putar otomatis saluran terakhir saat aplikasi dibuka",
                        checked = settings.autoPlayLastChannel,
                        onCheckedChange = onSetAutoPlayLast
                    )
                    ToggleRow(
                        title = "Tampilkan jam digital di OSD layar penuh",
                        checked = settings.showClockOverlay,
                        onCheckedChange = onSetShowClock
                    )
                }
            }

            // 2. EPG & Network Settings
            item {
                SettingsCard(title = "EPG & Jaringan") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offset Waktu EPG", style = MaterialTheme.typography.titleSmall, color = IceWhite)
                            Text("Sesuaikan jika jadwal EPG selisih zona waktu", style = MaterialTheme.typography.bodySmall, color = SilverText)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSetEpgOffset(settings.epgOffsetHours - 1) }) {
                                Icon(Icons.Default.Remove, contentDescription = "Kurangi offset", tint = ElectricCyan)
                            }
                            Text(
                                text = "${if (settings.epgOffsetHours >= 0) "+${settings.epgOffsetHours}" else "${settings.epgOffsetHours}"}j",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            IconButton(onClick = { onSetEpgOffset(settings.epgOffsetHours + 1) }) {
                                Icon(Icons.Default.Add, contentDescription = "Tambah offset", tint = ElectricCyan)
                            }
                        }
                    }
                    Slider(
                        value = settings.epgOffsetHours.toFloat(),
                        onValueChange = { onSetEpgOffset(it.toInt()) },
                        valueRange = -12f..12f,
                        steps = 23,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = SlateBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("epg_offset_slider")
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("User-Agent Default", style = MaterialTheme.typography.titleSmall, color = SilverText)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uaInput,
                            onValueChange = { uaInput = it },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = SlateBorder,
                                focusedContainerColor = ObsidianBg,
                                unfocusedContainerColor = ObsidianBg,
                                focusedTextColor = IceWhite,
                                unfocusedTextColor = IceWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSaveUserAgent(uaInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg)
                        ) {
                            Text("Simpan", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onClearEpgCache,
                        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.6f))
                    ) {
                        Text("Bersihkan Cache Database EPG", color = LiveCrimson)
                    }
                }
            }

            // 3. Remote Control Shortcuts & Device Diagnostics
            item {
                SettingsCard(title = "Pintasan Remote STB / Android TV & Diagnostik") {
                    val shortcuts = listOf(
                        "OK / Enter" to "Tampilkan/sembunyikan OSD atau masuk Layar Penuh",
                        "Atas / Bawah (CH+/CH-)" to "Ganti saluran cepat (Zapping) saat layar penuh",
                        "Kiri" to "Buka daftar saluran slide-over atau mundur 15 detik (Catch-Up)",
                        "Kanan" to "Maju 15 detik saat memutar arsip Catch-Up",
                        "Back" to "Tutup overlay / keluar dari mode layar penuh"
                    )
                    shortcuts.forEach { (key, desc) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                modifier = Modifier.width(142.dp)
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "C4C4-TV Pro v${BuildConfig.VERSION_NAME} • Profil: ${if (isTvDevice) "Android TV / STB" else "Mobile / Tablet"} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        style = MaterialTheme.typography.labelSmall,
                        color = CatchUpEmerald
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Format Aktif: HLS (.m3u8/.m3u), MPEG-DASH (.mpd + ClearKey/Widevine), MPEG-TS (.ts), RTSP, SmoothStreaming, MP4/MKV • Protokol: M3U, Xtream Codes, Stalker MAC, XMLTV (.xml/.xml.gz)",
                        style = MaterialTheme.typography.bodySmall,
                        color = DimSlateText
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = IceWhite,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = ElectricCyan
            )
        )
    }
}
