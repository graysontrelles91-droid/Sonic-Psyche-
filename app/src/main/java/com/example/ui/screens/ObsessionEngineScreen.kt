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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.data.model.RecommendationFeedback
import com.example.ui.components.EmptyLabState
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

private enum class ObsessionMode(val label: String, val defaultPrompt: String) {
    FIVE_ARTISTS("5 Obsession Artists", "Recommend 5 artists I might become deeply obsessed with based on my Spotify listening, Pinterest aesthetics, and memories."),
    ATMOSPHERE("Emotional Atmosphere", "Recommend 5 songs matching this emotional atmosphere:"),
    PINTEREST_BOARD("Match Pinterest Board", "Recommend 5 songs or albums that sound like the visual world of my Pinterest board:"),
    ALBUM_TWIN("Album Resemblance", "Recommend 5 cohesive albums resembling my favorite albums and sonic texture."),
    OUTSIDE_HABITS("Outside Usual Habits", "Recommend 5 surprising artists outside my usual genres that still share my underlying emotional and aesthetic DNA."),
    SAVED_QUOTE("Match Saved Quote", "Recommend 5 tracks whose lyrical world and mood resonate with this saved quote:")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObsessionEngineScreen(
    viewModel: PsycheViewModel
) {
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()
    val boards by viewModel.pinterestBoards.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val isLoading by viewModel.obsessionLoading.collectAsStateWithLifecycle()

    var selectedMode by remember { mutableStateOf(ObsessionMode.FIVE_ARTISTS) }
    var customInput by remember { mutableStateOf("") }
    var selectedBoardName by remember { mutableStateOf("") }
    var selectedQuoteText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("obsession_engine_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ObsidianCard(accentBorder = true) {
                SectionEyebrow(text = "Obsession Engine", accentColor = DustyPink)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Cross-Platform Music Discovery",
                    style = MaterialTheme.typography.headlineLarge,
                    color = SilverMist
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Synthesizes Spotify evidence, Pinterest aesthetics, saved quotes, and your past Liked/Disliked ratings — automatically excluding already-recommended tracks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverAccent
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ObsessionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Lavender.copy(alpha = 0.22f),
                                selectedLabelColor = Lavender,
                                containerColor = MidnightBlack.copy(alpha = 0.6f),
                                labelColor = SilverAccent
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                when (selectedMode) {
                    ObsessionMode.ATMOSPHERE -> {
                        LuxuryTextField(
                            value = customInput,
                            onValueChange = { customInput = it },
                            label = "Describe the Emotional Atmosphere",
                            placeholder = "e.g., 2am rain on dark glass, defiant heartbreak, cathedral synth",
                            modifier = Modifier.testTag("obsession_custom_input")
                        )
                    }
                    ObsessionMode.PINTEREST_BOARD -> {
                        if (boards.isEmpty()) {
                            Text("Add a board in the Pinterest department, or describe a visual aesthetic below.", style = MaterialTheme.typography.bodySmall, color = SilverAccent)
                            Spacer(Modifier.height(6.dp))
                            LuxuryTextField(value = customInput, onValueChange = { customInput = it }, label = "Visual Aesthetic Description")
                        } else {
                            Text("Select Pinterest Board:", style = MaterialTheme.typography.labelMedium, color = DustyPink)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                boards.forEach { b ->
                                    FilterChip(
                                        selected = selectedBoardName == b.name,
                                        onClick = { selectedBoardName = b.name },
                                        label = { Text(b.name) }
                                    )
                                }
                            }
                        }
                    }
                    ObsessionMode.SAVED_QUOTE -> {
                        if (quotes.isEmpty()) {
                            Text("Save a quote in Quotes Collection, or enter a line below.", style = MaterialTheme.typography.bodySmall, color = SilverAccent)
                            Spacer(Modifier.height(6.dp))
                            LuxuryTextField(value = customInput, onValueChange = { customInput = it }, label = "Quote or Lyric")
                        } else {
                            Text("Select Saved Quote:", style = MaterialTheme.typography.labelMedium, color = DustyPink)
                            Spacer(Modifier.height(6.dp))
                            quotes.take(5).forEach { q ->
                                val preview = q.text.take(46) + if (q.text.length > 46) "…" else ""
                                FilterChip(
                                    selected = selectedQuoteText == q.text,
                                    onClick = { selectedQuoteText = q.text },
                                    label = { Text("“$preview”") },
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }
                    }
                    else -> {
                        LuxuryTextField(
                            value = customInput,
                            onValueChange = { customInput = it },
                            label = "Optional Nuance or Anchor (Album / Artist / Mood)",
                            placeholder = "Leave blank to draw directly from your full ecosystem"
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val extra = when (selectedMode) {
                            ObsessionMode.PINTEREST_BOARD -> selectedBoardName.ifBlank { customInput }
                            ObsessionMode.SAVED_QUOTE -> selectedQuoteText.ifBlank { customInput }
                            else -> customInput
                        }
                        val fullDirective = if (extra.isNotBlank()) "${selectedMode.defaultPrompt} $extra" else selectedMode.defaultPrompt
                        viewModel.generateObsessionDiscoveries(
                            modeTitle = selectedMode.label,
                            directive = fullDirective,
                            matchedContextLabel = extra.take(120)
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_obsessions_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MidnightBlack, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("CURATING DISCOVERIES...", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.Filled.Whatshot, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("RUN OBSESSION ENGINE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (recommendations.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.Whatshot,
                    title = "Discovery Ledger Empty",
                    subtitle = "Choose any mode above to generate 5 evidence-backed music discoveries tailored to your sonic & visual archive."
                )
            }
        } else {
            items(recommendations, key = { it.id }) { rec ->
                val currentFb = RecommendationFeedback.fromRaw(rec.feedback)
                ObsidianCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ProvenanceBadge(label = rec.recType, tone = Lavender)
                            ProvenanceBadge(label = rec.promptMode, tone = DustyPink)
                        }
                        IconButton(onClick = { viewModel.deleteRecommendation(rec.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete recommendation", tint = SilverAccent, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(rec.title, style = MaterialTheme.typography.headlineMedium, color = SilverMist)
                    Text(rec.artist, style = MaterialTheme.typography.titleMedium, color = Lavender)
                    if (rec.atmosphere.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Atmosphere: ${rec.atmosphere}", style = MaterialTheme.typography.labelMedium, color = DustyPink)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(rec.rationale, style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                    if (rec.evidenceBasis.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            rec.evidenceBasis.forEach { ev -> ProvenanceBadge(label = ev, tone = SageVerified) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Status: ${currentFb.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverAccent
                        )
                        Row {
                            IconButton(onClick = { viewModel.rateRecommendation(rec.id, RecommendationFeedback.LIKED) }) {
                                Icon(
                                    Icons.Filled.ThumbUp,
                                    contentDescription = "Like recommendation",
                                    tint = if (currentFb == RecommendationFeedback.LIKED) SageVerified else SilverAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.rateRecommendation(rec.id, RecommendationFeedback.SAVED) }) {
                                Icon(
                                    Icons.Filled.Bookmark,
                                    contentDescription = "Save recommendation",
                                    tint = if (currentFb == RecommendationFeedback.SAVED) Lavender else SilverAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.rateRecommendation(rec.id, RecommendationFeedback.PLAYED) }) {
                                Icon(
                                    Icons.Filled.Headphones,
                                    contentDescription = "Mark played",
                                    tint = if (currentFb == RecommendationFeedback.PLAYED) DustyPink else SilverAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.rateRecommendation(rec.id, RecommendationFeedback.DISLIKED) }) {
                                Icon(
                                    Icons.Filled.ThumbDown,
                                    contentDescription = "Dislike recommendation",
                                    tint = if (currentFb == RecommendationFeedback.DISLIKED) CrimsonError else SilverAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
