package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SavedQuote
import com.example.ui.components.EditorialDivider
import com.example.ui.components.EmptyLabState
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

private val QUOTE_ORIGINS = listOf("SONG", "BOOK", "MOVIE", "SHOW", "SELF", "OTHER")

private enum class QuoteSortMode(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    FAVORITES("Favorites"),
    AUTHOR("Author")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuotesCollectionScreen(
    viewModel: PsycheViewModel,
    onInvestigateInPsycheAi: (String) -> Unit
) {
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedOrigin by remember { mutableStateOf<String?>(null) }
    var sortMode by remember { mutableStateOf(QuoteSortMode.NEWEST) }
    var editingQuote by remember { mutableStateOf<SavedQuote?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(quotes, searchQuery, selectedOrigin, sortMode) {
        val q = searchQuery.trim().lowercase()
        val base = quotes.filter { item ->
            val originOk = selectedOrigin == null || item.originType == selectedOrigin
            val favOk = sortMode != QuoteSortMode.FAVORITES || item.favorite
            val queryOk = q.isEmpty() ||
                item.text.lowercase().contains(q) ||
                item.author.lowercase().contains(q) ||
                item.originTitle.lowercase().contains(q) ||
                item.personalNote.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.tags.any { it.lowercase().contains(q) }
            originOk && favOk && queryOk
        }
        when (sortMode) {
            QuoteSortMode.NEWEST -> base
            QuoteSortMode.OLDEST -> base.reversed()
            QuoteSortMode.FAVORITES -> base.sortedByDescending { it.favorite }
            QuoteSortMode.AUTHOR -> base.sortedBy { it.author.lowercase() }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("quotes_collection_list"),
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
                    SectionEyebrow(text = "Quotes Collection • Curated Anthology", accentColor = DustyPink)
                    ProvenanceBadge(label = "${quotes.size} Saved", tone = DustyPink)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Saved Words & Resonance",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SilverMist
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Collect lyrics, literary lines, film dialogue, and personal writings. Psyche AI analyzes their emotional resonance and aesthetics without ever assuming a saved quote is a literal personal belief.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverAccent
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quotes_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ADD QUOTE", style = MaterialTheme.typography.labelLarge)
                    }
                    if (quotes.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onInvestigateInPsycheAi(
                                    "Reflect on the recurring lyrical, literary, and emotional themes across my Saved Quotes Collection and how they resonate with my musical and visual world (treating them as artistic resonance, not literal beliefs)."
                                )
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, DustyPink.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quotes_analyze_themes_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = DustyPink, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ANALYZE THEMES", color = DustyPink, style = MaterialTheme.typography.labelLarge)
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
                    label = "Search quotes, authors, notes, tags",
                    modifier = Modifier.testTag("quotes_search_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuoteSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sortMode == mode,
                            onClick = { sortMode = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Lavender.copy(alpha = 0.22f),
                                selectedLabelColor = Lavender
                            )
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedOrigin == null,
                        onClick = { selectedOrigin = null },
                        label = { Text("All Origins") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DustyPink.copy(alpha = 0.22f),
                            selectedLabelColor = DustyPink
                        )
                    )
                    QUOTE_ORIGINS.forEach { origin ->
                        FilterChip(
                            selected = selectedOrigin == origin,
                            onClick = { selectedOrigin = if (selectedOrigin == origin) null else origin },
                            label = { Text(origin) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DustyPink.copy(alpha = 0.22f),
                                selectedLabelColor = DustyPink
                            )
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.FormatQuote,
                    title = if (quotes.isEmpty()) "Your Anthology Is Empty" else "No Matching Quotes",
                    subtitle = if (quotes.isEmpty()) {
                        "Archive lyrics, book passages, cinema lines, or your own reflections to enrich Psyche AI's understanding of what moves you."
                    } else {
                        "Try clearing your search or origin filters."
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { quote ->
                QuoteCard(
                    quote = quote,
                    onToggleFavorite = { viewModel.toggleQuoteFavorite(quote) },
                    onEdit = { editingQuote = quote },
                    onDiscuss = {
                        onInvestigateInPsycheAi(
                            "Explore the aesthetic and emotional resonance of this quote I saved: \"${quote.text}\" — ${quote.author} (${quote.originType}). How does it connect to my sonic and visual world?"
                        )
                    },
                    onDelete = { viewModel.deleteQuote(quote.id) }
                )
            }
        }
    }

    if (showCreateDialog) {
        QuoteEditorDialog(
            existing = null,
            onDismiss = { showCreateDialog = false },
            onSave = { text, author, originType, originTitle, note, category, fav, tags ->
                viewModel.saveQuote(null, text, author, originType, originTitle, note, category, fav, tags)
                showCreateDialog = false
            }
        )
    }

    editingQuote?.let { q ->
        QuoteEditorDialog(
            existing = q,
            onDismiss = { editingQuote = null },
            onSave = { text, author, originType, originTitle, note, category, fav, tags ->
                viewModel.saveQuote(q.id, text, author, originType, originTitle, note, category, fav, tags)
                editingQuote = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuoteCard(
    quote: SavedQuote,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDiscuss: () -> Unit,
    onDelete: () -> Unit
) {
    ObsidianCard(accentBorder = quote.favorite) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProvenanceBadge(label = quote.originType, tone = DustyPink)
                if (quote.category.isNotBlank()) {
                    ProvenanceBadge(label = quote.category, tone = Lavender)
                }
            }
            Row {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("quote_fav_${quote.id}")
                ) {
                    Icon(
                        imageVector = if (quote.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (quote.favorite) "Unfavorite quote" else "Favorite quote",
                        tint = if (quote.favorite) DustyPink else SilverAccent
                    )
                }
                IconButton(
                    onClick = onDiscuss,
                    modifier = Modifier.testTag("quote_discuss_${quote.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Discuss quote in Psyche AI", tint = Lavender)
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("quote_edit_${quote.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit quote", tint = SilverAccent)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("quote_delete_${quote.id}")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete quote", tint = SilverAccent)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "“${quote.text}”",
            style = MaterialTheme.typography.headlineSmall,
            color = SilverMist
        )
        Spacer(Modifier.height(8.dp))
        val attribution = buildString {
            append("— ${quote.author.ifBlank { "Unknown" }}")
            if (quote.originTitle.isNotBlank()) append(", ${quote.originTitle}")
        }
        Text(attribution, style = MaterialTheme.typography.labelLarge, color = DustyPink)

        if (quote.personalNote.isNotBlank()) {
            EditorialDivider(Modifier.padding(vertical = 8.dp))
            Text(
                text = "Personal Note: ${quote.personalNote}",
                style = MaterialTheme.typography.bodySmall,
                color = SilverAccent
            )
        }
        if (quote.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quote.tags.forEach { t -> ProvenanceBadge(label = "#$t", tone = SilverAccent) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuoteEditorDialog(
    existing: SavedQuote?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Boolean, String) -> Unit
) {
    var text by remember { mutableStateOf(existing?.text.orEmpty()) }
    var author by remember { mutableStateOf(existing?.author.orEmpty()) }
    var originType by remember { mutableStateOf(existing?.originType ?: "SONG") }
    var originTitle by remember { mutableStateOf(existing?.originTitle.orEmpty()) }
    var personalNote by remember { mutableStateOf(existing?.personalNote.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: "Resonance") }
    var favorite by remember { mutableStateOf(existing?.favorite ?: false) }
    var tags by remember { mutableStateOf(existing?.tags?.joinToString(", ").orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepPlum,
        title = {
            Text(
                text = if (existing == null) "Archive Quote" else "Edit Quote",
                style = MaterialTheme.typography.headlineMedium,
                color = SilverMist
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LuxuryTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = "Quote / Lyric / Passage",
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier.testTag("quote_editor_text")
                )
                LuxuryTextField(value = author, onValueChange = { author = it }, label = "Author / Artist")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUOTE_ORIGINS.forEach { o ->
                        FilterChip(
                            selected = originType == o,
                            onClick = { originType = o },
                            label = { Text(o) }
                        )
                    }
                }
                LuxuryTextField(value = originTitle, onValueChange = { originTitle = it }, label = "Song / Book / Film Title (optional)")
                LuxuryTextField(value = category, onValueChange = { category = it }, label = "Category / Theme")
                LuxuryTextField(
                    value = personalNote,
                    onValueChange = { personalNote = it },
                    label = "Personal Reflection Note (optional)",
                    singleLine = false,
                    minLines = 2
                )
                LuxuryTextField(value = tags, onValueChange = { tags = it }, label = "Tags (comma-separated)")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = favorite, onCheckedChange = { favorite = it })
                    Text("Mark as Favorite", style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (text.isNotBlank()) {
                        onSave(text, author, originType, originTitle, personalNote, category, favorite, tags)
                    }
                },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("quote_editor_save")
            ) {
                Text("SAVE", color = Lavender)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = SilverAccent) }
        }
    )
}
