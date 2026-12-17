package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.ChatMessage
import com.example.data.model.MemorySourceType
import com.example.data.model.UserProfile
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.sourceToneColor
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.HairlineSilver
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.ObsidianDepth
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumElevated
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.ui.theme.SilverMuted
import com.example.viewmodel.PsycheViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private val starterPrompts = listOf(
    "Compare my favorite music with my Pinterest aesthetic.",
    "What patterns have you noticed across everything you know about me?",
    "What emotional themes appear in both my music and saved quotes?",
    "What have you learned about me over time?"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PsycheAiScreen(
    viewModel: PsycheViewModel,
    profile: UserProfile?,
    onOpenArchive: () -> Unit,
    onOpenMemoryCenter: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val activeConv = conversations.firstOrNull { it.id == activeConvId }

    var inputText by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(messages.size, chatState.streamingReply.length) {
        val count = messages.size + if (chatState.isSending) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("psyche_ai_screen")
    ) {
        // THREAD HEADER BAR
        Surface(
            color = ObsidianDepth,
            border = BorderStroke(0.75.dp, HairlineSilver),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = activeConv?.title ?: "New Psyche Inquiry",
                        style = MaterialTheme.typography.titleMedium,
                        color = SilverMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (activeConv != null) "${messages.size} messages • Persistent" else "Structured cross-platform recall active",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lavender
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeConv != null) {
                        IconButton(
                            onClick = { showRenameDialog = true },
                            modifier = Modifier.testTag("chat_rename_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Rename thread", tint = SilverAccent, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val transcript = viewModel.buildConversationExportText(activeConv)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "SONIC PSYCHE — ${activeConv.title}")
                                        putExtra(Intent.EXTRA_TEXT, transcript)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Export Conversation"))
                                }
                            },
                            modifier = Modifier.testTag("chat_export_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Export conversation", tint = SilverAccent, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(
                        onClick = onOpenArchive,
                        modifier = Modifier.testTag("chat_open_archive_button")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = "Conversation Archive", tint = Lavender, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { viewModel.startNewConversation() },
                        modifier = Modifier.testTag("chat_new_thread_button")
                    ) {
                        Icon(Icons.Filled.AddComment, contentDescription = "Start new conversation", tint = DustyPink, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // RETRIEVED CONTEXT & MEMORY NOTICE STRIP
        if (chatState.lastRetrievedChips.isNotEmpty() || chatState.newlySavedMemoriesCount > 0) {
            Surface(
                color = DeepPlum.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        chatState.lastRetrievedChips.forEach { chip ->
                            ProvenanceBadge(label = "Context: $chip", tone = Lavender)
                        }
                        if (chatState.newlySavedMemoriesCount > 0) {
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = SageVerified.copy(alpha = 0.16f),
                                border = BorderStroke(0.75.dp, SageVerified.copy(alpha = 0.5f)),
                                modifier = Modifier.clickable(onClick = onOpenMemoryCenter)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Memory, contentDescription = null, tint = SageVerified, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "+${chatState.newlySavedMemoriesCount} MEMORY SAVED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SageVerified
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // CHAT STREAM
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && !chatState.isSending) {
                item {
                    ObsidianCard(accentBorder = true) {
                        SectionEyebrow(text = "Psyche AI • Central Intelligence", accentColor = Lavender)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Welcome back, ${profile?.username?.ifBlank { "Owner" } ?: "Owner"}.",
                            style = MaterialTheme.typography.headlineLarge,
                            color = SilverMist
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Every message retrieves targeted context from your persistent memories, prior conversations, Spotify listening forensics, Pinterest visual boards, and saved quotes — distinguishing evidence from interpretation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverAccent
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("CROSS-PLATFORM INQUIRIES", style = MaterialTheme.typography.labelSmall, color = DustyPink)
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            starterPrompts.forEach { prompt ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MidnightBlack.copy(alpha = 0.7f),
                                    border = BorderStroke(0.75.dp, PlumBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.sendChatMessage(prompt) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Lavender, modifier = Modifier.size(16.dp))
                                        Text(prompt, style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(messages, key = { it.id.ifBlank { "${it.sequence}_${it.role}" } }) { msg ->
                    ChatBubbleItem(
                        message = msg,
                        ownerName = profile?.username?.ifBlank { "Owner" } ?: "Owner",
                        onPinToMemory = {
                            viewModel.addManualMemory(
                                statement = msg.content.take(450),
                                sourceType = if (msg.role == "user") MemorySourceType.EXPLICIT_USER else MemorySourceType.AI_INTERPRETATION,
                                category = "Conversation Highlight",
                                tagsCsv = "chat,saved"
                            )
                        }
                    )
                }

                if (chatState.isSending) {
                    item(key = "streaming_bubble") {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = DeepPlum.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, Lavender.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Lavender, strokeWidth = 1.8.dp)
                                    Text("PSYCHE AI • SYNTHESIZING", style = MaterialTheme.typography.labelSmall, color = Lavender)
                                }
                                if (chatState.streamingReply.isNotBlank()) {
                                    Text(chatState.streamingReply, style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (chatState.error != null) {
            Surface(
                color = CrimsonContainer,
                border = BorderStroke(0.75.dp, CrimsonError.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = chatState.error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearChatError() }) {
                        Text("DISMISS", color = CrimsonError)
                    }
                }
            }
        }

        // COMPOSER BAR
        Surface(
            color = ObsidianDepth,
            border = BorderStroke(0.75.dp, PlumBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask Psyche AI across sound, visuals & memory...", color = SilverMuted, style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("psyche_chat_input"),
                    maxLines = 4,
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Lavender,
                        unfocusedBorderColor = PlumBorder,
                        focusedContainerColor = MidnightBlack,
                        unfocusedContainerColor = MidnightBlack,
                        focusedTextColor = SilverMist,
                        unfocusedTextColor = SilverMist,
                        cursorColor = Lavender
                    )
                )
                IconButton(
                    onClick = {
                        val msg = inputText.trim()
                        if (msg.isNotEmpty()) {
                            inputText = ""
                            viewModel.sendChatMessage(msg)
                        }
                    },
                    enabled = inputText.isNotBlank() && !chatState.isSending,
                    modifier = Modifier.testTag("psyche_chat_send_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = if (inputText.isNotBlank() && !chatState.isSending) Lavender else PlumElevated,
                                shape = MaterialTheme.shapes.small
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (inputText.isNotBlank() && !chatState.isSending) MidnightBlack else SilverMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showRenameDialog && activeConv != null) {
        var newTitle by remember { mutableStateOf(activeConv.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = DeepPlum,
            title = { Text("Rename Conversation", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
            text = { LuxuryTextField(value = newTitle, onValueChange = { newTitle = it }, label = "Thread Title") },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) viewModel.renameConversation(activeConv.id, newTitle)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) { Text("RENAME") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("CANCEL", color = SilverAccent) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    ownerName: String,
    onPinToMemory: () -> Unit
) {
    val isUser = message.role == "user"
    val timeLabel = remember(message.createdAt) {
        message.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(it)
        }.orEmpty()
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isUser) PlumElevated.copy(alpha = 0.85f) else DeepPlum.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 0.85.dp,
            color = if (isUser) DustyPink.copy(alpha = 0.45f) else Lavender.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUser) ownerName.uppercase() else "PSYCHE AI",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isUser) DustyPink else Lavender
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (timeLabel.isNotBlank()) {
                        Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    }
                    IconButton(onClick = onPinToMemory) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = "Save statement to Memory Center",
                            tint = SilverAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = SilverMist
            )

            if (!isUser && (message.evidenceSources.isNotEmpty() || message.recalledConversationTitles.isNotEmpty())) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    message.evidenceSources.distinct().forEach { src ->
                        val parsed = MemorySourceType.fromRaw(src)
                        ProvenanceBadge(label = parsed.badge, tone = sourceToneColor(src))
                    }
                    message.recalledConversationTitles.take(2).forEach { title ->
                        ProvenanceBadge(label = "Recalled: ${title.take(18)}", tone = SilverAccent)
                    }
                }
            }
        }
    }
}
