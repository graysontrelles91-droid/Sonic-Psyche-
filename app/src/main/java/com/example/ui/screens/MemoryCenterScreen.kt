package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MemorySourceType
import com.example.data.model.PsycheMemory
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
import com.example.ui.theme.SilverMuted
import com.example.viewmodel.PsycheViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryCenterScreen(
    viewModel: PsycheViewModel
) {
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedSource by remember { mutableStateOf<MemorySourceType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<PsycheMemory?>(null) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    val filtered = remember(memories, selectedSource, searchQuery) {
        val q = searchQuery.trim().lowercase()
        memories.filter { m ->
            (selectedSource == null || m.sourceType == selectedSource!!.name) && (
                q.isEmpty() ||
                    m.statement.lowercase().contains(q) ||
                    m.category.lowercase().contains(q) ||
                    m.correctionNote.lowercase().contains(q) ||
                    m.tags.any { it.lowercase().contains(q) }
                )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("memory_center_screen"),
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
                    SectionEyebrow(text = "Memory Center", accentColor = SageVerified)
                    Text("${memories.count { !it.superseded }} ACTIVE", style = MaterialTheme.typography.labelMedium, color = SageVerified)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Transparent, Owner-Controlled Memory",
                    style = MaterialTheme.typography.headlineLarge,
                    color = SilverMist
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Inspect everything Psyche AI remembers, verify its exact source, preserve corrections without silently erasing history, export your ledger, or manage data retention.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverAccent
                )
                Spacer(Modifier.height(12.dp))
                LuxuryTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Filter Memories",
                    placeholder = "Search statements, categories, tags...",
                    modifier = Modifier.testTag("memory_search_input")
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedSource == null,
                        onClick = { selectedSource = null },
                        label = { Text("All (${memories.size})") }
                    )
                    MemorySourceType.entries.forEach { src ->
                        FilterChip(
                            selected = selectedSource == src,
                            onClick = { selectedSource = if (selectedSource == src) null else src },
                            label = { Text(src.badge) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memory_add_button"),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ADD MEMORY", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            val json = viewModel.buildMemoryExportJson()
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "SONIC PSYCHE — Memory Export")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(share, "Export Memory Ledger"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("memory_export_button"),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, SageVerified.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = SageVerified, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("EXPORT JSON", color = SageVerified, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showClearHistoryConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("memory_clear_history_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.45f))
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CLEAR ALL CONVERSATION HISTORY", color = CrimsonError, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.Memory,
                    title = "No Stored Memories Found",
                    subtitle = "Memories are recorded transparently from your explicit statements, Spotify & Pinterest evidence, and owner-approved notes."
                )
            }
        } else {
            items(filtered, key = { it.id }) { mem ->
                val src = MemorySourceType.fromRaw(mem.sourceType)
                val dateLabel = remember(mem.createdAt) {
                    mem.createdAt?.toDate()?.let {
                        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).format(it)
                    }.orEmpty()
                }
                ObsidianCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ProvenanceBadge(label = src.badge, tone = sourceToneColor(mem.sourceType))
                            ProvenanceBadge(label = mem.category, tone = SilverAccent)
                            if (mem.superseded) {
                                ProvenanceBadge(label = "Superseded", tone = AmberProvisional)
                            }
                        }
                        Row {
                            IconButton(onClick = { editingMemory = mem }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit or correct memory", tint = Lavender, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete memory", tint = CrimsonError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text(
                        text = mem.statement,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (mem.superseded) SilverMuted else SilverMist
                    )
                    if (mem.correctionNote.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Owner Correction: ${mem.correctionNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SageVerified
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            append(src.label)
                            if (mem.sourceDetail.isNotBlank()) append(" • ${mem.sourceDetail}")
                            if (dateLabel.isNotBlank()) append(" • $dateLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        var statement by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Personal Identity") }
        var tagsCsv by remember { mutableStateOf("") }
        var sourceType by remember { mutableStateOf(MemorySourceType.EXPLICIT_USER) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = DeepPlum,
            title = { Text("Add Personal Memory", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuxuryTextField(
                        value = statement,
                        onValueChange = { statement = it },
                        label = "Memory Statement",
                        placeholder = "e.g., I listen to stripped acoustic tracks when writing late at night.",
                        singleLine = false,
                        minLines = 3
                    )
                    LuxuryTextField(value = category, onValueChange = { category = it }, label = "Category")
                    LuxuryTextField(value = tagsCsv, onValueChange = { tagsCsv = it }, label = "Tags (comma-separated)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            MemorySourceType.EXPLICIT_USER,
                            MemorySourceType.SPOTIFY_EVIDENCE,
                            MemorySourceType.PINTEREST_EVIDENCE,
                            MemorySourceType.QUOTE_EVIDENCE
                        ).forEach { st ->
                            FilterChip(
                                selected = sourceType == st,
                                onClick = { sourceType = st },
                                label = { Text(st.badge) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (statement.isNotBlank()) {
                            viewModel.addManualMemory(statement, sourceType, category, tagsCsv)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) { Text("SAVE") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("CANCEL", color = SilverAccent) }
            }
        )
    }

    val editing = editingMemory
    if (editing != null) {
        var stmt by remember(editing.id) { mutableStateOf(editing.statement) }
        var cat by remember(editing.id) { mutableStateOf(editing.category) }
        var corr by remember(editing.id) { mutableStateOf(editing.correctionNote) }
        var superseded by remember(editing.id) { mutableStateOf(editing.superseded) }

        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = DeepPlum,
            title = { Text("Inspect & Correct Memory", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuxuryTextField(value = stmt, onValueChange = { stmt = it }, label = "Statement", singleLine = false, minLines = 3)
                    LuxuryTextField(value = cat, onValueChange = { cat = it }, label = "Category")
                    LuxuryTextField(
                        value = corr,
                        onValueChange = { corr = it },
                        label = "Correction Note (preserves history)",
                        singleLine = false,
                        minLines = 2
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = superseded, onCheckedChange = { superseded = it })
                        Text("Mark as superseded (keep for historical evolution)", style = MaterialTheme.typography.bodySmall, color = SilverMist)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (stmt.isNotBlank()) {
                            viewModel.correctMemory(editing, stmt, cat, corr, superseded)
                            editingMemory = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) { Text("UPDATE") }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) { Text("CANCEL", color = SilverAccent) }
            }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = DeepPlum,
            title = { Text("Clear Conversation History?", style = MaterialTheme.typography.headlineMedium, color = CrimsonError) },
            text = {
                Text(
                    "This permanently deletes all Psyche AI conversation threads and messages from Firestore. Your stored memories remain intact unless deleted individually.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMist
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllConversations()
                        showClearHistoryConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError, contentColor = MidnightBlack)
                ) { Text("DELETE ALL") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("CANCEL", color = SilverAccent) }
            }
        )
    }
}
