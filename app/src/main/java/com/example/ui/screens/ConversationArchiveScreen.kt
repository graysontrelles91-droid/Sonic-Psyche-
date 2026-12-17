package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Conversation
import com.example.data.model.MemorySourceType
import com.example.ui.components.EmptyLabState
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.sourceToneColor
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.ui.theme.SilverMuted
import com.example.viewmodel.PsycheViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversationArchiveScreen(
    viewModel: PsycheViewModel,
    onOpenConversation: (String) -> Unit
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var pinnedOnly by remember { mutableStateOf(false) }
    var renamingConv by remember { mutableStateOf<Conversation?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val filtered = remember(conversations, searchQuery, pinnedOnly) {
        val q = searchQuery.trim().lowercase()
        conversations.filter { c ->
            (!pinnedOnly || c.pinned) && (
                q.isEmpty() ||
                    c.title.lowercase().contains(q) ||
                    c.preview.lowercase().contains(q) ||
                    c.referencedSources.any { it.lowercase().contains(q) }
                )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("conversation_archive_screen"),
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
                    SectionEyebrow(text = "Conversation Archive", accentColor = Lavender)
                    Text("${conversations.size} THREADS", style = MaterialTheme.typography.labelMedium, color = SilverAccent)
                }
                Spacer(Modifier.height(10.dp))
                LuxuryTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search Conversations",
                    placeholder = "Search titles, themes, artists, or sources...",
                    modifier = Modifier.testTag("archive_search_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = pinnedOnly,
                        onClick = { pinnedOnly = !pinnedOnly },
                        label = { Text("Pinned Only") }
                    )
                    Button(
                        onClick = {
                            viewModel.startNewConversation()
                            onOpenConversation("")
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack),
                        modifier = Modifier.height(48.dp).testTag("archive_new_chat_button")
                    ) {
                        Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("NEW THREAD", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.History,
                    title = if (conversations.isEmpty()) "No Archived Threads Yet" else "No Matching Conversations",
                    subtitle = "Every Psyche AI dialogue is persisted automatically with timestamps and retrieved source citations."
                )
            }
        } else {
            items(filtered, key = { it.id }) { conv ->
                val dateStr = remember(conv.updatedAt) {
                    (conv.updatedAt ?: conv.createdAt)?.toDate()?.let {
                        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).format(it)
                    }.orEmpty()
                }
                ObsidianCard(
                    accentBorder = conv.pinned,
                    modifier = Modifier.clickable { onOpenConversation(conv.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = SilverMist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${conv.messageCount} messages • $dateStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }
                        IconButton(onClick = { viewModel.togglePinConversation(conv) }) {
                            Icon(
                                Icons.Filled.PushPin,
                                contentDescription = if (conv.pinned) "Unpin conversation" else "Pin conversation",
                                tint = if (conv.pinned) DustyPink else SilverAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (conv.preview.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = conv.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverAccent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (conv.referencedSources.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            conv.referencedSources.distinct().forEach { s ->
                                ProvenanceBadge(label = MemorySourceType.fromRaw(s).badge, tone = sourceToneColor(s))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = { renamingConv = conv }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = SilverAccent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val text = viewModel.buildConversationExportText(conv)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "SONIC PSYCHE — ${conv.title}")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Export Conversation"))
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Export", tint = Lavender, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = CrimsonError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    val editing = renamingConv
    if (editing != null) {
        var titleDraft by remember(editing.id) { mutableStateOf(editing.title) }
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            containerColor = DeepPlum,
            title = { Text("Rename Thread", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
            text = { LuxuryTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = "Title") },
            confirmButton = {
                Button(
                    onClick = {
                        if (titleDraft.isNotBlank()) viewModel.renameConversation(editing.id, titleDraft)
                        renamingConv = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) { Text("SAVE") }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text("CANCEL", color = SilverAccent) }
            }
        )
    }
}
