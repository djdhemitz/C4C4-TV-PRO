package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.EpgSourceEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TimeFormatters
import com.example.ui.theme.CatchUpEmerald
import com.example.ui.theme.CobaltAccent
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
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    epgSources: List<EpgSourceEntity>,
    onOpenAddPlaylist: () -> Unit,
    onEditPlaylist: (PlaylistEntity) -> Unit,
    onOpenAddEpg: () -> Unit,
    onSyncPlaylist: (PlaylistEntity) -> Unit,
    onReloadAllPlaylists: () -> Unit,
    onTogglePlaylist: (PlaylistEntity) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onSyncAllEpg: () -> Unit,
    onDeleteEpgSource: (EpgSourceEntity) -> Unit,
    onBuildBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onBuildBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Gagal membuka lokasi penyimpanan")
                }.onSuccess {
                    onNotify("Backup playlist berhasil disimpan")
                }.onFailure { err ->
                    onNotify(err.message ?: "Gagal menyimpan backup playlist")
                }
            }
        }
    }

    val loadBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            if (content.isNotBlank()) {
                onImportBackupJson(content)
            } else {
                onNotify("File backup kosong atau tidak dapat dibaca")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Surface(
            color = MidnightSurface,
            border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Playlist Unlimited & EPG",
                            style = MaterialTheme.typography.headlineSmall,
                            color = IceWhite
                        )
                        Text(
                            text = "${playlists.size} playlist tersimpan • ${epgSources.size} sumber EPG",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )
                    }
                    Button(
                        onClick = onOpenAddPlaylist,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier.testTag("add_playlist_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah", fontWeight = FontWeight.SemiBold)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (playlists.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onReloadAllPlaylists,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reload_all_playlists_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Reload Semua", color = ElectricCyan, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { saveBackupLauncher.launch("c4c4-tv-pro-backup.json") },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("save_backup_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = CatchUpEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Save Backup", color = IceWhite, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    OutlinedButton(
                        onClick = { loadBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("load_backup_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Load Backup", color = IceWhite, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onOpenAddEpg,
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_epg_button")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("+ EPG XMLTV", color = IceWhite, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (playlists.isEmpty() && epgSources.isEmpty()) {
            EmptyStatePanel(
                title = "Belum Ada Playlist IPTV",
                subtitle = "Tambahkan playlist M3U, M3U8, File Lokal, Xtream Codes, atau Stalker Portal (MAC) tanpa batas jumlah, atau muat file Backup JSON.",
                actionLabel = "Tambah Playlist",
                onAction = onOpenAddPlaylist
            )
            return
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .testTag("playlists_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "DAFTAR PLAYLIST (${playlists.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = DimSlateText
                )
            }

            items(playlists, key = { it.id }) { pl ->
                val typeColor = when (pl.playlistType) {
                    PlaylistType.M3U_URL -> ElectricCyan
                    PlaylistType.M3U_LOCAL -> CobaltAccent
                    PlaylistType.XTREAM_CODES -> CatchUpEmerald
                    PlaylistType.STALKER_MAC -> WarningAmber
                }

                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (pl.isEnabled) SlateBorder else SlateBorder.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = typeColor)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusBadgePill(
                                        text = pl.playlistType.label,
                                        containerColor = ObsidianBg,
                                        contentColor = typeColor
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = pl.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (pl.playlistType == PlaylistType.XTREAM_CODES && pl.username.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    StatusBadgePill(
                                        text = "USER: ${pl.username} • ${pl.outputFormat.uppercase()}",
                                        containerColor = ObsidianBg,
                                        contentColor = CatchUpEmerald
                                    )
                                }
                                if (pl.playlistType == PlaylistType.STALKER_MAC && pl.macAddress.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    StatusBadgePill(
                                        text = "MAC: ${pl.macAddress}",
                                        containerColor = ObsidianBg,
                                        contentColor = WarningAmber
                                    )
                                }
                            }
                            Switch(
                                checked = pl.isEnabled,
                                onCheckedChange = { onTogglePlaylist(pl) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBg,
                                    checkedTrackColor = ElectricCyan
                                )
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (pl.lastSyncedAt > 0L) {
                                    "${pl.channelCount} saluran • ${TimeFormatters.formatDateTime(pl.lastSyncedAt)}"
                                } else {
                                    "Tersimpan • Belum dimuat"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pl.lastSyncedAt > 0L) DimSlateText else WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onSyncPlaylist(pl) },
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("reload_playlist_${pl.id}")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (pl.lastSyncedAt > 0L) "Reload" else "Muat",
                                        color = ElectricCyan,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                if (pl.playlistType != PlaylistType.M3U_LOCAL) {
                                    OutlinedButton(
                                        onClick = { onEditPlaylist(pl) },
                                        border = BorderStroke(1.dp, SlateBorder),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("edit_playlist_${pl.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = SilverText, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", color = IceWhite, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                IconButton(onClick = { onDeletePlaylist(pl) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus Playlist", tint = LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }

            if (epgSources.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SUMBER EPG XMLTV (${epgSources.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = DimSlateText
                        )
                        TextButton(onClick = onSyncAllEpg) {
                            Text("Reload Semua EPG", color = ElectricCyan)
                        }
                    }
                }

                items(epgSources, key = { it.id }) { src ->
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = CatchUpEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.name, style = MaterialTheme.typography.titleSmall, color = IceWhite)
                                Text(
                                    text = src.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${src.programCount} jadwal • ${
                                        if (src.lastSyncedAt > 0L) TimeFormatters.formatDateTime(src.lastSyncedAt) else "Belum disinkronkan"
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DimSlateText
                                )
                            }
                            IconButton(onClick = { onDeleteEpgSource(src) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus EPG", tint = LiveCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddPlaylistDialog(
    editingPlaylist: PlaylistEntity? = null,
    onDismiss: () -> Unit,
    onSaveM3uUrl: (name: String, url: String, epgUrl: String, userAgent: String, autoLoad: Boolean) -> Unit,
    onAddLocalM3u: (name: String, uri: Uri, content: String, epgUrl: String) -> Unit,
    onSaveXtream: (name: String, server: String, user: String, pass: String, format: String, epgUrl: String, autoLoad: Boolean) -> Unit,
    onSaveStalker: (name: String, portal: String, mac: String, epgUrl: String, autoLoad: Boolean) -> Unit,
    onUpdateExisting: (updated: PlaylistEntity, autoLoad: Boolean) -> Unit
) {
    val context = LocalContext.current
    val isEditing = editingPlaylist != null
    val initialTab = when (editingPlaylist?.playlistType) {
        PlaylistType.M3U_URL -> 0
        PlaylistType.M3U_LOCAL -> 1
        PlaylistType.XTREAM_CODES -> 2
        PlaylistType.STALKER_MAC -> 3
        null -> 0
    }
    var selectedTab by remember(editingPlaylist?.id) { mutableIntStateOf(initialTab) }
    val tabs = listOf("M3U / M3U8", "File Lokal", "Xtream Codes", "Stalker MAC")

    var name by remember(editingPlaylist?.id) { mutableStateOf(editingPlaylist?.name.orEmpty()) }
    var m3uUrl by remember(editingPlaylist?.id) {
        mutableStateOf(if (editingPlaylist?.playlistType == PlaylistType.M3U_URL) editingPlaylist.url else "")
    }
    var epgUrl by remember(editingPlaylist?.id) { mutableStateOf(editingPlaylist?.epgUrl.orEmpty()) }
    var userAgent by remember(editingPlaylist?.id) { mutableStateOf(editingPlaylist?.userAgent.orEmpty()) }

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedContent by remember { mutableStateOf("") }
    var pickedFileLabel by remember { mutableStateOf("") }

    var xtreamServer by remember(editingPlaylist?.id) {
        mutableStateOf(if (editingPlaylist?.playlistType == PlaylistType.XTREAM_CODES) editingPlaylist.url else "")
    }
    var xtreamUser by remember(editingPlaylist?.id) { mutableStateOf(editingPlaylist?.username.orEmpty()) }
    var xtreamPass by remember(editingPlaylist?.id) { mutableStateOf(editingPlaylist?.password.orEmpty()) }
    var showXtreamPassword by remember { mutableStateOf(false) }
    var xtreamFormat by remember(editingPlaylist?.id) {
        mutableStateOf(editingPlaylist?.outputFormat?.ifBlank { "ts" } ?: "ts")
    }

    var stalkerUrl by remember(editingPlaylist?.id) {
        mutableStateOf(if (editingPlaylist?.playlistType == PlaylistType.STALKER_MAC) editingPlaylist.url else "")
    }
    var stalkerMac by remember(editingPlaylist?.id) {
        mutableStateOf(
            if (editingPlaylist?.playlistType == PlaylistType.STALKER_MAC) editingPlaylist.macAddress
            else "00:1A:79:"
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            pickedFileLabel = uri.lastPathSegment ?: "playlist.m3u"
            pickedContent = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            if (name.isBlank()) {
                name = pickedFileLabel.substringAfterLast('/').substringBeforeLast('.')
            }
        }
    }

    fun submit(autoLoad: Boolean) {
        if (editingPlaylist != null) {
            val updated = when (editingPlaylist.playlistType) {
                PlaylistType.M3U_URL -> editingPlaylist.copy(
                    name = name,
                    url = m3uUrl,
                    epgUrl = epgUrl,
                    userAgent = userAgent
                )
                PlaylistType.XTREAM_CODES -> editingPlaylist.copy(
                    name = name,
                    url = xtreamServer,
                    username = xtreamUser,
                    password = xtreamPass,
                    outputFormat = xtreamFormat,
                    epgUrl = epgUrl
                )
                PlaylistType.STALKER_MAC -> editingPlaylist.copy(
                    name = name,
                    url = stalkerUrl,
                    macAddress = formatMacInput(stalkerMac),
                    epgUrl = epgUrl
                )
                PlaylistType.M3U_LOCAL -> editingPlaylist.copy(name = name, epgUrl = epgUrl)
            }
            onUpdateExisting(updated, autoLoad)
            return
        }

        when (selectedTab) {
            0 -> onSaveM3uUrl(name, m3uUrl, epgUrl, userAgent, autoLoad)
            1 -> {
                val uri = pickedUri
                if (uri != null) onAddLocalM3u(name, uri, pickedContent, epgUrl)
            }
            2 -> onSaveXtream(name, xtreamServer, xtreamUser, xtreamPass, xtreamFormat, epgUrl, autoLoad)
            3 -> onSaveStalker(name, stalkerUrl, formatMacInput(stalkerMac), epgUrl, autoLoad)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MidnightSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 700.dp)
                .heightIn(max = 560.dp)
        ) {
            BoxWithConstraints {
                val isWideDialog = maxWidth >= 520.dp

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dialog Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEditing) "Edit Playlist IPTV" else "Tambah Playlist IPTV",
                            style = MaterialTheme.typography.titleLarge,
                            color = IceWhite
                        )
                        if (isEditing && editingPlaylist != null) {
                            StatusBadgePill(
                                text = editingPlaylist.playlistType.label,
                                containerColor = ObsidianBg,
                                contentColor = ElectricCyan
                            )
                        }
                    }

                    if (!isEditing) {
                        ScrollableTabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = ObsidianBg,
                            contentColor = ElectricCyan,
                            edgePadding = 4.dp
                        ) {
                            tabs.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    text = {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selectedTab == index) ElectricCyan else SilverText
                                        )
                                    },
                                    modifier = Modifier.testTag("playlist_tab_$index")
                                )
                            }
                        }
                    }

                    val formScrollState = rememberScrollState()
                    val formScope = rememberCoroutineScope()

                    // Scrollable Form Fields (2-column adaptive on TV / STB Landscape!)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(formScrollState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (selectedTab) {
                            0 -> {
                                StyledInput(
                                    value = m3uUrl,
                                    onValueChange = { m3uUrl = it },
                                    label = "URL M3U / M3U8 *",
                                    placeholder = "https://domain.com/playlist.m3u8",
                                    modifier = Modifier.testTag("input_m3u_url")
                                )
                                AdaptiveTwoCol(
                                    isWide = isWideDialog,
                                    first = { mod ->
                                        StyledInput(
                                            value = name,
                                            onValueChange = { name = it },
                                            label = "Nama Playlist (opsional)",
                                            placeholder = "Contoh: TV Indonesia HD",
                                            modifier = mod
                                        )
                                    },
                                    second = { mod ->
                                        StyledInput(
                                            value = epgUrl,
                                            onValueChange = { epgUrl = it },
                                            label = "URL EPG XMLTV (opsional)",
                                            placeholder = "https://domain.com/epg.xml.gz",
                                            modifier = mod
                                        )
                                    }
                                )
                                StyledInput(
                                    value = userAgent,
                                    onValueChange = { userAgent = it },
                                    label = "Custom User-Agent (opsional)",
                                    placeholder = "Kosongkan untuk default"
                                )
                            }

                            1 -> {
                                OutlinedButton(
                                    onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                    border = BorderStroke(1.dp, ElectricCyan),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pick_m3u_file_button")
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElectricCyan)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (pickedFileLabel.isBlank()) "Pilih File .m3u / .m3u8 dari Penyimpanan" else pickedFileLabel,
                                        color = IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (pickedContent.isNotBlank()) {
                                    Text(
                                        text = "File terbaca (${pickedContent.length} karakter) — siap disimpan & dimuat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CatchUpEmerald
                                    )
                                }
                                AdaptiveTwoCol(
                                    isWide = isWideDialog,
                                    first = { mod ->
                                        StyledInput(
                                            value = name,
                                            onValueChange = { name = it },
                                            label = "Nama Playlist (opsional)",
                                            placeholder = "Playlist Lokal",
                                            modifier = mod
                                        )
                                    },
                                    second = { mod ->
                                        StyledInput(
                                            value = epgUrl,
                                            onValueChange = { epgUrl = it },
                                            label = "URL EPG XMLTV (opsional)",
                                            placeholder = "https://domain.com/epg.xml.gz",
                                            modifier = mod
                                        )
                                    }
                                )
                            }

                            2 -> {
                                // XTREAM CODES — Server URL, User (Username), and Password prominently placed at the top!
                                AdaptiveTwoCol(
                                    isWide = isWideDialog,
                                    first = { mod ->
                                        StyledInput(
                                            value = xtreamServer,
                                            onValueChange = { xtreamServer = it },
                                            label = "Server URL *",
                                            placeholder = "http://server-iptv.com:8080",
                                            modifier = mod.testTag("input_xtream_server")
                                        )
                                    },
                                    second = { mod ->
                                        StyledInput(
                                            value = name,
                                            onValueChange = { name = it },
                                            label = "Nama Playlist (opsional)",
                                            placeholder = "Contoh: Xtream VIP",
                                            modifier = mod
                                        )
                                    }
                                )
                                AdaptiveTwoCol(
                                    isWide = isWideDialog,
                                    first = { mod ->
                                        OutlinedTextField(
                                            value = xtreamUser,
                                            onValueChange = { xtreamUser = it },
                                            label = { Text("User (Username) *", style = MaterialTheme.typography.bodySmall) },
                                            placeholder = {
                                                Text("Masukkan username", color = DimSlateText, style = MaterialTheme.typography.bodySmall)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null,
                                                    tint = CatchUpEmerald,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = CatchUpEmerald,
                                                unfocusedBorderColor = CatchUpEmerald.copy(alpha = 0.55f),
                                                focusedContainerColor = ObsidianBg,
                                                unfocusedContainerColor = ObsidianBg,
                                                focusedTextColor = IceWhite,
                                                unfocusedTextColor = IceWhite,
                                                focusedLabelColor = CatchUpEmerald,
                                                unfocusedLabelColor = SilverText
                                            ),
                                            modifier = mod.testTag("input_xtream_user")
                                        )
                                    },
                                    second = { mod ->
                                        OutlinedTextField(
                                            value = xtreamPass,
                                            onValueChange = { xtreamPass = it },
                                            label = { Text("Password *", style = MaterialTheme.typography.bodySmall) },
                                            placeholder = {
                                                Text("Masukkan password", color = DimSlateText, style = MaterialTheme.typography.bodySmall)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = null,
                                                    tint = CatchUpEmerald,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = { showXtreamPassword = !showXtreamPassword },
                                                    modifier = Modifier.testTag("toggle_xtream_password_visibility")
                                                ) {
                                                    Icon(
                                                        imageVector = if (showXtreamPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                        contentDescription = if (showXtreamPassword) "Sembunyikan password" else "Tampilkan password",
                                                        tint = SilverText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            },
                                            singleLine = true,
                                            visualTransformation = if (showXtreamPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = CatchUpEmerald,
                                                unfocusedBorderColor = CatchUpEmerald.copy(alpha = 0.55f),
                                                focusedContainerColor = ObsidianBg,
                                                unfocusedContainerColor = ObsidianBg,
                                                focusedTextColor = IceWhite,
                                                unfocusedTextColor = IceWhite,
                                                focusedLabelColor = CatchUpEmerald,
                                                unfocusedLabelColor = SilverText
                                            ),
                                            modifier = mod.testTag("input_xtream_pass")
                                        )
                                    }
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Format:", style = MaterialTheme.typography.bodySmall, color = SilverText)
                                    listOf("ts" to "MPEG-TS (.ts)", "m3u8" to "HLS (.m3u8)").forEach { (fmt, lbl) ->
                                        FilterChip(
                                            selected = xtreamFormat == fmt,
                                            onClick = { xtreamFormat = fmt },
                                            label = { Text(lbl) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = CyanGlowSurface,
                                                selectedLabelColor = ElectricCyan
                                            )
                                        )
                                    }
                                }
                                StyledInput(
                                    value = epgUrl,
                                    onValueChange = { epgUrl = it },
                                    label = "EPG XMLTV Khusus (kosong = otomatis xmltv.php)",
                                    placeholder = "Otomatis xmltv.php"
                                )
                            }

                            3 -> {
                                // STALKER PORTAL (MAC) — Portal URL & MAC Address prominently displayed first!
                                AdaptiveTwoCol(
                                    isWide = isWideDialog,
                                    first = { mod ->
                                        StyledInput(
                                            value = stalkerUrl,
                                            onValueChange = { stalkerUrl = it },
                                            label = "Stalker Portal URL *",
                                            placeholder = "http://portal.example.com:8080/c/",
                                            modifier = mod.testTag("input_stalker_url")
                                        )
                                    },
                                    second = { mod ->
                                        OutlinedTextField(
                                            value = stalkerMac,
                                            onValueChange = { stalkerMac = formatMacInput(it) },
                                            label = { Text("MAC Address *", style = MaterialTheme.typography.bodySmall) },
                                            placeholder = {
                                                Text(
                                                    "00:1A:79:XX:XX:XX",
                                                    color = DimSlateText,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = { stalkerMac = generateSampleMagMac() },
                                                    modifier = Modifier.testTag("generate_mac_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Casino,
                                                        contentDescription = "Buat format MAC 00:1A:79",
                                                        tint = WarningAmber
                                                    )
                                                }
                                            },
                                            textStyle = MaterialTheme.typography.labelLarge.copy(color = WarningAmber),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = WarningAmber,
                                                unfocusedBorderColor = WarningAmber.copy(alpha = 0.55f),
                                                focusedContainerColor = ObsidianBg,
                                                unfocusedContainerColor = ObsidianBg,
                                                focusedTextColor = WarningAmber,
                                                unfocusedTextColor = WarningAmber,
                                                focusedLabelColor = WarningAmber,
                                                unfocusedLabelColor = SilverText
                                            ),
                                            modifier = mod.testTag("input_stalker_mac")
                                        )
                                    }
                                )
                                Text(
                                    text = "Format MAC standar STB/MAG: 00:1A:79:XX:XX:XX (tanda hubung otomatis diubah ke titik dua).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DimSlateText
                                )
                                AdaptiveTwoCol(
                                    isWide = isWideDialog,
                                    first = { mod ->
                                        StyledInput(
                                            value = name,
                                            onValueChange = { name = it },
                                            label = "Nama Playlist (opsional)",
                                            placeholder = "Contoh: Stalker Server 1",
                                            modifier = mod
                                        )
                                    },
                                    second = { mod ->
                                        StyledInput(
                                            value = epgUrl,
                                            onValueChange = { epgUrl = it },
                                            label = "URL EPG XMLTV (opsional)",
                                            placeholder = "https://domain.com/epg.xml.gz",
                                            modifier = mod
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Interactive Scroll Slider when form overflows on compact TV/STB screens
                    if (formScrollState.maxValue > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Gulir Form", style = MaterialTheme.typography.labelSmall, color = DimSlateText)
                            Slider(
                                value = formScrollState.value.toFloat(),
                                onValueChange = { target ->
                                    formScope.launch { formScrollState.scrollTo(target.toInt()) }
                                },
                                valueRange = 0f..formScrollState.maxValue.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricCyan,
                                    activeTrackColor = ElectricCyan,
                                    inactiveTrackColor = SlateBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .testTag("playlist_form_scroll_slider")
                            )
                        }
                    }

                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

                    // Bottom Action Buttons: Batal | Save | Save & Load / Reload
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Batal", color = SilverText)
                        }
                        Spacer(Modifier.width(8.dp))
                        if (selectedTab != 1) {
                            OutlinedButton(
                                onClick = { submit(autoLoad = false) },
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("save_only_playlist_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save", color = ElectricCyan, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Button(
                            onClick = { submit(autoLoad = true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier.testTag("confirm_add_playlist_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isEditing) "Save & Reload" else "Save & Load",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveTwoCol(
    isWide: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    }
}

private fun formatMacInput(raw: String): String {
    val clean = raw.uppercase().replace("-", ":")
    return clean.take(17)
}

private fun generateSampleMagMac(): String {
    val bytes = List(3) { Random.nextInt(0, 256).toString(16).uppercase().padStart(2, '0') }
    return "00:1A:79:${bytes[0]}:${bytes[1]}:${bytes[2]}"
}

@Composable
fun AddEpgSourceDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text("Tambah Sumber EPG XMLTV", style = MaterialTheme.typography.titleLarge, color = IceWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StyledInput(
                    value = name,
                    onValueChange = { name = it },
                    label = "Nama Sumber EPG",
                    placeholder = "Contoh: EPG Indonesia"
                )
                StyledInput(
                    value = url,
                    onValueChange = { url = it },
                    label = "URL XMLTV (.xml / .xml.gz) *",
                    placeholder = "https://domain.com/epg.xml.gz",
                    modifier = Modifier.testTag("input_epg_url")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, url) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
                modifier = Modifier.testTag("confirm_add_epg_button")
            ) {
                Text("Simpan & Sync", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = SilverText)
            }
        }
    )
}

@Composable
private fun StyledInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isPassword: Boolean = false,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        placeholder = { Text(placeholder, color = DimSlateText, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricCyan,
            unfocusedBorderColor = SlateBorder,
            focusedContainerColor = ObsidianBg,
            unfocusedContainerColor = ObsidianBg,
            focusedTextColor = IceWhite,
            unfocusedTextColor = IceWhite,
            focusedLabelColor = ElectricCyan,
            unfocusedLabelColor = SilverText
        ),
        modifier = modifier.fillMaxWidth()
    )
}
