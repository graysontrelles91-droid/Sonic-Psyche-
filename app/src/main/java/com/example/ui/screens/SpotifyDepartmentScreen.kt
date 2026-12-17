package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SpotifyDataSource
import com.example.data.model.SpotifyItem
import com.example.data.model.SpotifyItemType
import com.example.data.model.UserProfile
import com.example.ui.components.EditorialDivider
import com.example.ui.components.EmptyLabState
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.sourceToneColor
import com.example.ui.theme.AmberProvisional
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpotifyDepartmentScreen(
    viewModel: PsycheViewModel,
    profile: UserProfile?,
    onInvestigateInPsycheAi: (String) -> Unit
) {
    val items by viewModel.spotifyItems.collectAsStateWithLifecycle()
    val forensics by viewModel.forensicsReport.collectAsStateWithLifecycle()
    val isSyncing by viewModel.spotifySyncing.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<SpotifyItemType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    val jsonPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { raw ->
                viewModel.importSpotifyExtendedHistory(raw)
            }
        }
    }

    val filtered = remember(items, searchQuery, selectedType) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            val typeOk = selectedType == null || item.itemType == selectedType!!.name
            val qOk = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.albumName.lowercase().contains(q) ||
                item.genres.any { it.lowercase().contains(q) }
            typeOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("spotify_department_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ObsidianCard(accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow(text = "Spotify Department • Music Archive", accentColor = Lavender)
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Lavender, strokeWidth = 2.dp)
                    } else if (profile?.spotifyConnected == true) {
                        ProvenanceBadge(label = "API Connected", tone = SageVerified)
                    } else {
                        ProvenanceBadge(
                            label = if (items.isNotEmpty()) "Imported / Manual" else "Not Connected",
                            tone = if (items.isNotEmpty()) AmberProvisional else SilverAccent
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (profile?.spotifyConnected == true && profile.spotifyDisplayName.isNotBlank()) {
                        "Connected as ${profile.spotifyDisplayName}"
                    } else {
                        "Spotify Listening Archive"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = SilverMist
                )
                if (!profile?.spotifyLastSyncLabel.isNullOrBlank()) {
                    Text(
                        text = "Last sync: ${profile?.spotifyLastSyncLabel} • ${items.size} records",
                        style = MaterialTheme.typography.labelMedium,
                        color = Lavender
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Spotify Web API provides top artists, top tracks, playlists, and recent 50 plays — not complete lifetime history. Import Spotify Extended Streaming History JSON files for multi-year forensic accuracy. Sources are always labeled independently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverAccent
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.launchSpotifyOAuth() },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotify_oauth_button")
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (profile?.spotifyConnected == true) "RECONNECT API" else "CONNECT SPOTIFY",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    if (profile?.spotifyConnected == true) {
                        OutlinedButton(
                            onClick = { viewModel.refreshSpotifyApi() },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("spotify_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Lavender, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("REFRESH", color = Lavender, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    OutlinedButton(
                        onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, DustyPink.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotify_import_json_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = DustyPink, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("IMPORT HISTORY JSON", color = DustyPink, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, SilverAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotify_manual_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = SilverMist, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LOG ENTRY", color = SilverMist, style = MaterialTheme.typography.labelLarge)
                    }
                    if (profile?.spotifyConnected == true || items.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showDisconnectDialog = true },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("spotify_disconnect_button")
                        ) {
                            Icon(Icons.Filled.LinkOff, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("DISCONNECT", color = CrimsonError, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (forensics.genreDistribution.isNotEmpty()) {
            item {
                ObsidianCard {
                    SectionEyebrow(text = "Dominant Genres Across Archive", accentColor = DustyPink)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        forensics.genreDistribution.take(10).forEach { (genre, count) ->
                            ProvenanceBadge(label = "$genre ($count)", tone = Lavender)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LuxuryTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search artists, songs, albums, genres",
                    modifier = Modifier.testTag("spotify_search_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        label = { Text("All (${items.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Lavender.copy(alpha = 0.22f),
                            selectedLabelColor = Lavender
                        )
                    )
                    SpotifyItemType.entries.forEach { type ->
                        val count = items.count { it.itemType == type.name }
                        if (count > 0 || selectedType == type) {
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = if (selectedType == type) null else type },
                                label = { Text("${type.label} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Lavender.copy(alpha = 0.22f),
                                    selectedLabelColor = Lavender
                                )
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.GraphicEq,
                    title = if (items.isEmpty()) "No Spotify Records Archived" else "No Matching Records",
                    subtitle = if (items.isEmpty()) {
                        "Connect Spotify via PKCE OAuth, import your Extended Streaming History JSON, or manually log favorite artists and tracks."
                    } else {
                        "Try adjusting your search query or item type filter."
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                SpotifyRecordCard(
                    item = item,
                    onInvestigate = {
                        val prompt = "Investigate my Spotify ${SpotifyItemType.fromRaw(item.itemType).label.lowercase()} \"${item.name}\"" +
                            (if (item.subtitle.isNotBlank()) " (${item.subtitle})" else "") +
                            " and explain how it connects to my broader musical identity, visual aesthetics, and recurring themes."
                        onInvestigateInPsycheAi(prompt)
                    },
                    onDelete = { viewModel.deleteSpotifyItem(item.id) }
                )
            }
        }
    }

    if (showAddDialog) {
        AddManualSpotifyDialog(
            onDismiss = { showAddDialog = false },
            onSave = { type, name, subtitle, album, genres, plays, mins ->
                viewModel.addManualSpotifyItem(type, name, subtitle, album, genres, plays, mins)
                showAddDialog = false
            }
        )
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            containerColor = DeepPlum,
            title = { Text("Disconnect Spotify", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
            text = {
                Text(
                    "Choose whether to revoke the API token and clear only API-synced items (keeping your imported Extended Streaming History and manual entries), or clear all Spotify records.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverAccent
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.disconnectSpotify(clearImportedData = true)
                        showDisconnectDialog = false
                    },
                    modifier = Modifier.testTag("spotify_disconnect_clear_all")
                ) {
                    Text("DISCONNECT & CLEAR ALL", color = CrimsonError)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showDisconnectDialog = false }) {
                        Text("CANCEL", color = SilverAccent)
                    }
                    TextButton(
                        onClick = {
                            viewModel.disconnectSpotify(clearImportedData = false)
                            showDisconnectDialog = false
                        },
                        modifier = Modifier.testTag("spotify_disconnect_keep_imports")
                    ) {
                        Text("KEEP IMPORTS", color = Lavender)
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpotifyRecordCard(
    item: SpotifyItem,
    onInvestigate: () -> Unit,
    onDelete: () -> Unit
) {
    val sourceEnum = SpotifyDataSource.fromRaw(item.dataSource)
    val typeEnum = SpotifyItemType.fromRaw(item.itemType)
    val minutes = item.totalMsPlayed / 60_000.0

    ObsidianCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ProvenanceBadge(label = typeEnum.label, tone = Lavender)
                ProvenanceBadge(label = sourceEnum.label, tone = sourceToneColor(item.dataSource))
            }
            Row {
                IconButton(
                    onClick = onInvestigate,
                    modifier = Modifier.testTag("spotify_investigate_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Investigate ${item.name} in Psyche AI",
                        tint = Lavender
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("spotify_delete_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${item.name}",
                        tint = SilverAccent
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleLarge,
            color = SilverMist,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle + if (item.albumName.isNotBlank()) " • ${item.albumName}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverAccent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (item.playCount > 0 || minutes > 0.1 || item.periodLabel.isNotBlank()) {
            EditorialDivider(Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val statsText = buildList {
                    if (item.playCount > 0) add("${item.playCount} plays")
                    if (minutes >= 1.0) add("${minutes.toInt()} min")
                }.joinToString(" • ")
                Text(
                    text = statsText.ifBlank { "Archived metadata" },
                    style = MaterialTheme.typography.labelMedium,
                    color = DustyPink
                )
                if (item.periodLabel.isNotBlank()) {
                    Text(
                        text = item.periodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverAccent
                    )
                }
            }
        }
        if (item.genres.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item.genres.take(6).forEach { g ->
                    ProvenanceBadge(label = g, tone = SilverAccent)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddManualSpotifyDialog(
    onDismiss: () -> Unit,
    onSave: (SpotifyItemType, String, String, String, String, Long, Long) -> Unit
) {
    var itemType by remember { mutableStateOf(SpotifyItemType.ARTIST) }
    var name by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genres by remember { mutableStateOf("") }
    var playsText by remember { mutableStateOf("10") }
    var minsText by remember { mutableStateOf("35") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepPlum,
        title = { Text("Log Spotify Record", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(SpotifyItemType.ARTIST, SpotifyItemType.TRACK, SpotifyItemType.ALBUM, SpotifyItemType.PLAYLIST).forEach { t ->
                        FilterChip(
                            selected = itemType == t,
                            onClick = { itemType = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                LuxuryTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "${itemType.label} Name",
                    placeholder = "e.g., Ethel Cain / Preacher's Daughter"
                )
                LuxuryTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = if (itemType == SpotifyItemType.ARTIST) "Descriptor / Scene" else "Artist Name",
                    placeholder = if (itemType == SpotifyItemType.ARTIST) "Southern gothic dream pop" else "Artist"
                )
                if (itemType == SpotifyItemType.TRACK) {
                    LuxuryTextField(value = album, onValueChange = { album = it }, label = "Album (optional)")
                }
                LuxuryTextField(
                    value = genres,
                    onValueChange = { genres = it },
                    label = "Genres (comma-separated)",
                    placeholder = "dark pop, shoegaze, alt r&b"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LuxuryTextField(
                        value = playsText,
                        onValueChange = { playsText = it.filter { c -> c.isDigit() } },
                        label = "Est. Plays",
                        modifier = Modifier.weight(1f)
                    )
                    LuxuryTextField(
                        value = minsText,
                        onValueChange = { minsText = it.filter { c -> c.isDigit() } },
                        label = "Est. Minutes",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            itemType,
                            name,
                            subtitle,
                            album,
                            genres,
                            playsText.toLongOrNull() ?: 1L,
                            minsText.toLongOrNull() ?: 0L
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("spotify_manual_dialog_save")
            ) {
                Text("ARCHIVE", color = Lavender)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = SilverAccent)
            }
        }
    )
}
