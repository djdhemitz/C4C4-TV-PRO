package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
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
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated

private const val HOURS_BEFORE_NOW = 6
private const val HOURS_AFTER_NOW = 18
private const val DP_PER_MINUTE = 3.6f // 216dp per hour

@Composable
fun EpgGuideScreen(
    channels: List<ChannelEntity>,
    epgMap: Map<String, List<EpgProgramEntity>>,
    epgOffsetHours: Int,
    onSyncEpg: () -> Unit,
    onAddEpgSource: () -> Unit,
    onPlayLive: (ChannelEntity) -> Unit,
    onPlayCatchUp: (ChannelEntity, EpgProgramEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDetail by remember { mutableStateOf<Pair<ChannelEntity, EpgProgramEntity>?>(null) }

    val nowMs = remember { System.currentTimeMillis() }
    val timelineStartMs = remember(nowMs) {
        val halfHourMs = 30L * 60_000L
        ((nowMs - HOURS_BEFORE_NOW * 3600_000L) / halfHourMs) * halfHourMs
    }
    val totalMinutes = (HOURS_BEFORE_NOW + HOURS_AFTER_NOW) * 60
    val timelineWidthDp = (totalMinutes * DP_PER_MINUTE).dp
    val nowOffsetMinutes = ((nowMs - timelineStartMs) / 60_000f).coerceIn(0f, totalMinutes.toFloat())
    val nowOffsetDp = (nowOffsetMinutes * DP_PER_MINUTE).dp

    val horizontalScrollState = rememberScrollState()
    val density = LocalDensity.current

    // Auto-scroll timeline to 30 minutes before current time on open
    LaunchedEffect(timelineStartMs) {
        val initialScrollPx = with(density) { ((nowOffsetMinutes - 30f).coerceAtLeast(0f) * DP_PER_MINUTE).dp.roundToPx() }
        horizontalScrollState.scrollTo(initialScrollPx)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Header Bar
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Panduan TV (EPG)",
                        style = MaterialTheme.typography.headlineSmall,
                        color = IceWhite
                    )
                    Text(
                        text = "Offset Waktu: ${if (epgOffsetHours >= 0) "+$epgOffsetHours" else "$epgOffsetHours"}j • Ketuk acara lampau untuk Catch-Up",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onAddEpgSource,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.testTag("epg_add_source_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("XMLTV", color = IceWhite)
                    }
                    Button(
                        onClick = onSyncEpg,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier.testTag("epg_sync_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (channels.isEmpty()) {
            EmptyStatePanel(
                title = "Belum Ada Saluran untuk EPG",
                subtitle = "Tambahkan playlist IPTV terlebih dahulu untuk menampilkan panduan jadwal acara."
            )
            return
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val channelColWidth = if (maxWidth >= 680.dp) 186.dp else 134.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Time Ruler Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(SlateCard)
                ) {
                    Box(
                        modifier = Modifier
                            .width(channelColWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = TimeFormatters.formatClock(nowMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        Row(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
                            val halfHourSlots = totalMinutes / 30
                            for (slot in 0 until halfHourSlots) {
                                val slotTimeMs = timelineStartMs + slot * 30L * 60_000L
                                Box(
                                    modifier = Modifier
                                        .width((30 * DP_PER_MINUTE).dp)
                                        .fillMaxHeight()
                                        .padding(start = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = TimeFormatters.formatClock(slotTimeMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverText
                                    )
                                }
                            }
                        }
                        // Current time vertical marker in ruler
                        Box(
                            modifier = Modifier
                                .offset(x = nowOffsetDp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(ElectricCyan)
                        )
                    }
                }

                HorizontalDivider(color = SlateBorder)

                // Channel + Programs Grid
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("epg_grid_list"),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(channels.take(150), key = { it.id }) { ch ->
                        val programs = epgMap[ch.tvgId.lowercase()].orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .border(0.5.dp, SlateBorder.copy(alpha = 0.4f))
                        ) {
                            // Sticky Left Channel Cell
                            Row(
                                modifier = Modifier
                                    .width(channelColWidth)
                                    .fillMaxHeight()
                                    .tvFocusable(
                                        shape = RoundedCornerShape(0.dp),
                                        onClick = { onPlayLive(ch) }
                                    )
                                    .background(MidnightSurface)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChannelLogoBox(name = ch.name, logoUrl = ch.logoUrl, size = 34.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ch.supportsCatchUp) {
                                        Text(
                                            text = "↺ ${ch.catchupDays}h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CatchUpEmerald
                                        )
                                    }
                                }
                            }

                            // Horizontally Synchronized Program Track
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(timelineWidthDp)
                                        .fillMaxHeight()
                                        .background(ObsidianBg)
                                ) {
                                    if (programs.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(start = nowOffsetDp.coerceAtLeast(12.dp)),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = "Tidak ada data jadwal EPG",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DimSlateText
                                            )
                                        }
                                    } else {
                                        programs.forEach { prog ->
                                            val startMin = ((prog.startTimeMs - timelineStartMs) / 60_000f)
                                                .coerceIn(0f, totalMinutes.toFloat())
                                            val endMin = ((prog.endTimeMs - timelineStartMs) / 60_000f)
                                                .coerceIn(startMin + 5f, totalMinutes.toFloat())
                                            val widthDp = ((endMin - startMin) * DP_PER_MINUTE).dp.coerceAtLeast(36.dp)
                                            val isLive = nowMs in prog.startTimeMs..prog.endTimeMs
                                            val isPast = prog.endTimeMs < nowMs
                                            val canCatchUp = isPast && ch.supportsCatchUp

                                            Box(
                                                modifier = Modifier
                                                    .offset(x = (startMin * DP_PER_MINUTE).dp)
                                                    .width(widthDp - 3.dp)
                                                    .fillMaxHeight()
                                                    .padding(vertical = 4.dp)
                                                    .tvFocusable(
                                                        shape = RoundedCornerShape(7.dp),
                                                        selected = isLive,
                                                        onClick = { selectedDetail = ch to prog }
                                                    )
                                                    .background(
                                                        when {
                                                            isLive -> CyanGlowSurface
                                                            canCatchUp -> SlateCardElevated
                                                            else -> SlateCard
                                                        }
                                                    )
                                                    .border(
                                                        width = 1.dp,
                                                        color = when {
                                                            isLive -> ElectricCyan.copy(alpha = 0.7f)
                                                            canCatchUp -> CatchUpEmerald.copy(alpha = 0.35f)
                                                            else -> SlateBorder.copy(alpha = 0.6f)
                                                        },
                                                        shape = RoundedCornerShape(7.dp)
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        if (canCatchUp) {
                                                            Icon(
                                                                imageVector = Icons.Default.Replay,
                                                                contentDescription = "Catch-Up",
                                                                tint = CatchUpEmerald,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = prog.title,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (isLive) ElectricCyan else IceWhite,
                                                            fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Normal,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "${TimeFormatters.formatClock(prog.startTimeMs)}–${TimeFormatters.formatClock(prog.endTimeMs)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isLive) IceWhite.copy(alpha = 0.85f) else DimSlateText,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Current Time Glowing Needle
                                    Box(
                                        modifier = Modifier
                                            .offset(x = nowOffsetDp)
                                            .width(2.dp)
                                            .fillMaxHeight()
                                            .background(ElectricCyan.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Program Detail Modal with Live / Catch-Up Playback Action
    val detail = selectedDetail
    if (detail != null) {
        val (ch, prog) = detail
        val currentNow = System.currentTimeMillis()
        val isLive = currentNow in prog.startTimeMs..prog.endTimeMs
        val isPast = prog.endTimeMs < currentNow
        val canCatchUp = isPast && ch.supportsCatchUp

        AlertDialog(
            onDismissRequest = { selectedDetail = null },
            containerColor = MidnightSurface,
            titleContentColor = IceWhite,
            textContentColor = SilverText,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChannelLogoBox(name = ch.name, logoUrl = ch.logoUrl, size = 32.dp)
                        Text(ch.name, style = MaterialTheme.typography.titleMedium, color = SilverText)
                        if (isLive) {
                            StatusBadgePill("LIVE", LiveCrimson, dotColor = IceWhite)
                        } else if (canCatchUp) {
                            StatusBadgePill("CATCH-UP", CatchUpEmerald)
                        }
                    }
                    Text(prog.title, style = MaterialTheme.typography.titleLarge, color = IceWhite)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${TimeFormatters.formatDateTime(prog.startTimeMs)} – ${TimeFormatters.formatClock(prog.endTimeMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    if (prog.category.isNotBlank()) {
                        Text(
                            text = "Kategori: ${prog.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    Text(
                        text = prog.description.ifBlank { "Tidak ada sinopsis tambahan untuk acara ini." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceWhite.copy(alpha = 0.9f)
                    )
                }
            },
            confirmButton = {
                when {
                    canCatchUp -> {
                        Button(
                            onClick = {
                                selectedDetail = null
                                onPlayCatchUp(ch, prog)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CatchUpEmerald,
                                contentColor = ObsidianBg
                            )
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Putar Catch-Up", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = {
                                selectedDetail = null
                                onPlayLive(ch)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tonton Saluran", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDetail = null }) {
                    Text("Tutup", color = SilverText)
                }
            }
        )
    }
}
