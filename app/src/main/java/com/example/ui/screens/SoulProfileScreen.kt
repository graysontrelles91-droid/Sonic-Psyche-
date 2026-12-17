package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.ui.components.EditorialDivider
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.parseHexColorSafe
import com.example.ui.theme.AmberProvisional
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoulProfileScreen(
    viewModel: PsycheViewModel,
    profile: UserProfile?
) {
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val forensics by viewModel.forensicsReport.collectAsStateWithLifecycle()
    val boards by viewModel.pinterestBoards.collectAsStateWithLifecycle()
    var showEditDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("soul_profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ObsidianCard(accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow(text = "Psyche Archetype", accentColor = Lavender)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProvenanceBadge(
                            label = if (profile?.archetypeProvisional != false) "Provisional" else "Verified",
                            tone = if (profile?.archetypeProvisional != false) AmberProvisional else SageVerified
                        )
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("edit_archetype_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Archetype", tint = Lavender, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Text(
                    text = profile?.archetypeName?.ifBlank { "Unclassified Soul Profile" } ?: "Unclassified Soul Profile",
                    style = MaterialTheme.typography.displayMedium,
                    color = SilverMist
                )
                if (!profile?.archetypeTagline.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(profile!!.archetypeTagline, style = MaterialTheme.typography.titleMedium, color = Lavender)
                }
                if (!profile?.archetypeSummary.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(profile!!.archetypeSummary, style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                }
                if (!profile?.archetypeMissingDataNote.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Epistemic Note: ${profile!!.archetypeMissingDataNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberProvisional
                    )
                }
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { viewModel.runInitialAnalysis() },
                    enabled = !analysisState.isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("resynthesize_soul_profile_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, Lavender.copy(alpha = 0.65f))
                ) {
                    if (analysisState.isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Lavender, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("SYNTHESIZING LATEST DATA...", color = Lavender, style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Lavender, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("EVOLVE & RE-SYNTHESIZE PROFILE", color = Lavender, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // MUSICAL IDENTITY
        item {
            ObsidianCard {
                SectionEyebrow(text = "Musical Identity", accentColor = Lavender)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = profile?.archetypeMusicalIdentity?.ifBlank {
                        "Connect Spotify or import Extended Streaming History to deepen your sonic portrait."
                    } ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMist
                )
                if (!profile?.soulEmotionalAtmosphere.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Emotional Atmosphere", style = MaterialTheme.typography.labelMedium, color = Lavender)
                    Text(profile!!.soulEmotionalAtmosphere, style = MaterialTheme.typography.bodySmall, color = SilverAccent)
                }
                val genres = (forensics.genreDistribution.map { it.first } + profile?.soulMusicalGenres.orEmpty()).distinct()
                if (genres.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        genres.take(10).forEach { ProvenanceBadge(label = it, tone = Lavender) }
                    }
                }
                if (!profile?.soulLyricalThemes.isNullOrEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Recurring Lyrical & Emotional Motifs", style = MaterialTheme.typography.labelMedium, color = DustyPink)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        profile!!.soulLyricalThemes.forEach { ProvenanceBadge(label = it, tone = DustyPink) }
                    }
                }
            }
        }

        // VISUAL IDENTITY
        item {
            ObsidianCard {
                SectionEyebrow(text = "Visual Identity", accentColor = DustyPink)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = profile?.archetypeVisualIdentity?.ifBlank {
                        "Archive Pinterest boards and pins to map your visual language, color affinities, and symbolism."
                    } ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMist
                )
                val palette = (boards.flatMap { it.dominantColors } + profile?.soulColorPalette.orEmpty()).distinct().take(8)
                if (palette.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Dominant Palette", style = MaterialTheme.typography.labelMedium, color = SilverAccent)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        palette.forEach { hex ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColorSafe(hex, DeepPlum))
                                        .border(1.dp, PlumBorder, CircleShape)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(hex.take(7), style = MaterialTheme.typography.labelSmall, color = SilverAccent)
                            }
                        }
                    }
                }
                val aesthetics = (boards.flatMap { it.aestheticTags } + profile?.soulVisualAesthetics.orEmpty()).distinct()
                if (aesthetics.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        aesthetics.take(10).forEach { ProvenanceBadge(label = it, tone = DustyPink) }
                    }
                }
            }
        }

        // COMBINED IDENTITY, CONTRADICTIONS & EVIDENCE
        item {
            ObsidianCard {
                SectionEyebrow(text = "Combined Cross-Platform Identity", accentColor = SageVerified)
                Spacer(Modifier.height(10.dp))
                if (!profile?.soulOverlaps.isNullOrBlank()) {
                    Text("Musical & Visual Overlaps", style = MaterialTheme.typography.labelMedium, color = Lavender)
                    Spacer(Modifier.height(4.dp))
                    Text(profile!!.soulOverlaps, style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                }
                if (!profile?.archetypeContradictions.isNullOrEmpty()) {
                    EditorialDivider(Modifier.padding(vertical = 12.dp))
                    Text("Creative Contradictions & Tensions", style = MaterialTheme.typography.labelMedium, color = DustyPink)
                    Spacer(Modifier.height(6.dp))
                    profile!!.archetypeContradictions.forEach { c ->
                        Text("• $c", style = MaterialTheme.typography.bodySmall, color = SilverMist, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                if (!profile?.archetypeEvidence.isNullOrEmpty()) {
                    EditorialDivider(Modifier.padding(vertical = 12.dp))
                    Text("Underlying Evidence Behind Classification", style = MaterialTheme.typography.labelMedium, color = SageVerified)
                    Spacer(Modifier.height(6.dp))
                    profile!!.archetypeEvidence.forEach { e ->
                        Text("— $e", style = MaterialTheme.typography.bodySmall, color = SilverAccent, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                if (!profile?.soulEvolutionNote.isNullOrBlank()) {
                    EditorialDivider(Modifier.padding(vertical = 12.dp))
                    Text("Evolution Over Time", style = MaterialTheme.typography.labelMedium, color = SilverAccent)
                    Spacer(Modifier.height(4.dp))
                    Text(profile!!.soulEvolutionNote, style = MaterialTheme.typography.bodySmall, color = SilverAccent)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Creative reflection only — musical and visual tastes are never clinical or psychological diagnoses.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverAccent.copy(alpha = 0.7f)
                )
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile?.archetypeName.orEmpty()) }
        var tagline by remember { mutableStateOf(profile?.archetypeTagline.orEmpty()) }
        var summary by remember { mutableStateOf(profile?.archetypeSummary.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = DeepPlum,
            title = { Text("Edit Psyche Archetype", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuxuryTextField(value = name, onValueChange = { name = it }, label = "Archetype Name")
                    LuxuryTextField(value = tagline, onValueChange = { tagline = it }, label = "Tagline")
                    LuxuryTextField(value = summary, onValueChange = { summary = it }, label = "Description", singleLine = false, minLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateArchetypeManual(name, tagline, summary)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("CANCEL", color = SilverAccent)
                }
            }
        )
    }
}
