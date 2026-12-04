package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TimeFormatters
import com.example.ui.components.tvFocusable
import com.example.ui.theme.CatchUpEmerald
import com.example.ui.theme.CyanGlowSurface
import com.example.ui.theme.DimSlateText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard

@Composable
fun CatchUpScreen(
    allChannels: List<ChannelEntity>,
    epgMap: Map<String, List<EpgProgramEntity>>,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    onSyncEpg: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catchUpChannels = remember(allChannels) { allChannels.filter { it.supportsCatchUp } }
    var selectedChannelId by remember(catchUpChannels) {
        mutableLongStateOf(catchUpChannels.firstOrNull()?.id ?: -1L)
    }
    val selectedChannel = catchUpChannels.find { it.id == selectedChannelId } ?: catchUpChannels.firstOrNull()
    val nowMs = System.currentTimeMillis()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Surface(
            color = MidnightSurface,
            border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = CatchUpEmerald)
                    Column {
                        Text("Catch-Up TV (Timeshift)", style = MaterialTheme.typography.headlineSmall, color = IceWhite)
                        Text(
                            text = "${catchUpChannels.size} saluran mendukung putar ulang arsip",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                }
                Button(
                    onClick = onSyncEpg,
                    colors = ButtonDefaults.buttonColors(containerColor = CatchUpEmerald, contentColor = ObsidianBg)
                ) {
                    Text("Perbarui EPG", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (catchUpChannels.isEmpty()) {
            EmptyStatePanel(
                title = "Belum Ada Saluran Catch-Up",
                subtitle = "Tambahkan playlist M3U dengan atribut catchup/catchup-days, Xtream Codes dengan tv_archive, atau Stalker Portal yang mendukung arsip."
            )
            return
        }

        val pastPrograms = remember(selectedChannel?.id, epgMap) {
            if (selectedChannel == null) emptyList()
            else epgMap[selectedChannel.tvgId.lowercase()]
                .orEmpty()
                .filter { it.endTimeMs <= nowMs }
                .sortedByDescending { it.startTimeMs }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isWide = maxWidth >= 680.dp
            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Catch-Up Channel Selector
                    LazyColumn(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight()
                            .background(MidnightSurface)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(catchUpChannels, key = { it.id }) { ch ->
                            val selected = ch.id == selectedChannel?.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusable(
                                        shape = RoundedCornerShape(10.dp),
                                        selected = selected,
                                        onClick = { selectedChannelId = ch.id }
                                    )
                                    .background(if (selected) CyanGlowSurface else SlateCard)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ChannelLogoBox(name = ch.name, logoUrl = ch.logoUrl, size = 36.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) ElectricCyan else IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Arsip ${ch.catchupDays.coerceAtLeast(1)} hari • ${ch.catchupType.ifBlank { "auto" }.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CatchUpEmerald
                                    )
                                }
                            }
                        }
                    }

                    // Right Archive Program List
                    CatchUpProgramList(
                        channel = selectedChannel,
                        programs = pastPrograms,
                        onPlayCatchUp = onPlayCatchUp,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(catchUpChannels, key = { it.id }) { ch ->
                            val selected = ch.id == selectedChannel?.id
                            Surface(
                                color = if (selected) CyanGlowSurface else SlateCard,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) ElectricCyan else SlateBorder),
                                modifier = Modifier.tvFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    selected = selected,
                                    onClick = { selectedChannelId = ch.id }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ChannelLogoBox(name = ch.name, logoUrl = ch.logoUrl, size = 28.dp)
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) ElectricCyan else IceWhite
                                    )
                                }
                            }
                        }
                    }

                    CatchUpProgramList(
                        channel = selectedChannel,
                        programs = pastPrograms,
                        onPlayCatchUp = onPlayCatchUp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CatchUpProgramList(
    channel: ChannelEntity?,
    programs: List<EpgProgramEntity>,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (channel == null || programs.isEmpty()) {
        EmptyStatePanel(
            title = "Belum Ada Jadwal Arsip",
            subtitle = "Sinkronkan sumber EPG XMLTV untuk menampilkan daftar acara lampau yang dapat diputar ulang pada ${channel?.name ?: "saluran ini"}.",
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("catchup_programs_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(programs, key = { it.id }) { prog ->
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusable(
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onPlayCatchUp(channel, prog) }
                    )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadgePill(
                                text = TimeFormatters.formatDateTime(prog.startTimeMs),
                                containerColor = ObsidianBg,
                                contentColor = CatchUpEmerald
                            )
                            Text(
                                text = "s/d ${TimeFormatters.formatClock(prog.endTimeMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = DimSlateText
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = prog.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (prog.description.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = prog.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = { onPlayCatchUp(channel, prog) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CatchUpEmerald,
                            contentColor = ObsidianBg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Putar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
