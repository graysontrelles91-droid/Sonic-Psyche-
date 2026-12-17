package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.UserProfile
import com.example.ui.components.EditorialDivider
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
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

enum class PsycheDepartment(
    val route: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    OBSERVATORY("observatory", "The Observatory", "Home", Icons.Filled.AutoAwesome),
    PSYCHE_AI("psyche_ai", "Psyche AI", "Psyche AI", Icons.AutoMirrored.Filled.Chat),
    SOUL_PROFILE("soul_profile", "Soul Profile", "Soul", Icons.Filled.PersonPin),
    SONIC_FORENSICS("sonic_forensics", "Sonic Forensics", "Forensics", Icons.Filled.Analytics),
    OBSESSION_ENGINE("obsession_engine", "Obsession Engine", "Obsession", Icons.Filled.Whatshot),
    PINTEREST("pinterest", "Pinterest", "Pinterest", Icons.Filled.Collections),
    SPOTIFY("spotify", "Spotify", "Spotify", Icons.Filled.GraphicEq),
    QUOTES("quotes", "Quotes Collection", "Quotes", Icons.Filled.FormatQuote),
    ARCHIVE("archive", "Conversation Archive", "Archive", Icons.Filled.History),
    MEMORY("memory", "Memory Center", "Memory", Icons.Filled.Memory)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObservatoryScreen(
    viewModel: PsycheViewModel,
    profile: UserProfile?,
    onNavigate: (PsycheDepartment) -> Unit,
    onOpenConversation: (String) -> Unit
) {
    val forensics by viewModel.forensicsReport.collectAsStateWithLifecycle()
    val boards by viewModel.pinterestBoards.collectAsStateWithLifecycle()
    val pins by viewModel.pinterestPins.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()

    val username = profile?.username?.ifBlank { "OWNER" } ?: "OWNER"
    val archetypeName = profile?.archetypeName?.ifBlank { "Awaiting Initial Synthesis" } ?: "Awaiting Initial Synthesis"
    val archetypeDesc = profile?.archetypeTagline?.ifBlank {
        profile.archetypeSummary.take(160)
    }?.ifBlank {
        "Connect Spotify or Pinterest archives and synthesize your creative universe."
    } ?: ""

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("observatory_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // HERO ARCHETYPE HEADER: [USERNAME] -> [PERSONALIZED ARCHETYPE] -> Description
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, Brush.linearGradient(listOf(Lavender.copy(alpha = 0.6f), DustyPink.copy(alpha = 0.35f)))),
                color = DeepPlum,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(PsycheDepartment.SOUL_PROFILE) }
                    .testTag("observatory_archetype_card")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_observatory_1797519425150),
                        contentDescription = "Observatory dark luxury prism banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MidnightBlack.copy(alpha = 0.72f),
                                        MidnightBlack.copy(alpha = 0.88f),
                                        MidnightBlack.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionEyebrow(text = "The Observatory", accentColor = DustyPink)
                            ProvenanceBadge(
                                label = if (profile?.archetypeProvisional != false) "Provisional" else "Cross-Platform",
                                tone = if (profile?.archetypeProvisional != false) AmberProvisional else SageVerified
                            )
                        }
                        Text(
                            text = username.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = SilverAccent
                        )
                        Text(
                            text = archetypeName,
                            style = MaterialTheme.typography.displayMedium,
                            color = Lavender
                        )
                        Text(
                            text = archetypeDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMist
                        )
                        if (!profile?.archetypeThemes.isNullOrEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                profile!!.archetypeThemes.take(5).forEach { theme ->
                                    ProvenanceBadge(label = theme, tone = DustyPink)
                                }
                            }
                        }
                    }
                }
            }
        }

        // LIVE ECOSYSTEM TELEMETRY (Strictly derived from stored Firestore data)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "MINUTES",
                    value = if (forensics.totalListeningMinutes > 0) "${forensics.totalListeningMinutes.toInt()}" else "0",
                    accent = Lavender,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(PsycheDepartment.SONIC_FORENSICS) }
                )
                MetricTile(
                    label = "BOARDS / PINS",
                    value = "${boards.size} / ${pins.size}",
                    accent = DustyPink,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(PsycheDepartment.PINTEREST) }
                )
                MetricTile(
                    label = "MEMORIES",
                    value = "${memories.count { !it.superseded }}",
                    accent = SageVerified,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(PsycheDepartment.MEMORY) }
                )
            }
        }

        // DEPARTMENT SHORTCUT GRID
        item {
            ObsidianCard {
                SectionEyebrow(text = "Ecosystem Departments", accentColor = Lavender)
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PsycheDepartment.entries.filter { it != PsycheDepartment.OBSERVATORY }.forEach { dept ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MidnightBlack.copy(alpha = 0.65f),
                            border = BorderStroke(0.75.dp, PlumBorder),
                            modifier = Modifier
                                .clickable { onNavigate(dept) }
                                .testTag("shortcut_${dept.route}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(dept.icon, contentDescription = dept.label, tint = Lavender, modifier = Modifier.size(16.dp))
                                Text(dept.label, style = MaterialTheme.typography.labelLarge, color = SilverMist)
                            }
                        }
                    }
                }
            }
        }

        // MUSICAL & VISUAL IDENTITY OVERVIEW
        item {
            ObsidianCard {
                SectionEyebrow(text = "Musical Identity Overview", accentColor = Lavender)
                Spacer(Modifier.height(8.dp))
                if (forensics.topArtists.isEmpty() && profile?.soulMusicalGenres.isNullOrEmpty()) {
                    Text(
                        text = "No Spotify listening records stored yet. Connect Spotify or import your Extended Streaming History in the Spotify department.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverAccent
                    )
                } else {
                    if (forensics.topArtists.isNotEmpty()) {
                        Text(
                            text = "Top Artists: " + forensics.topArtists.take(5).joinToString(" • ") { it.name },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMist
                        )
                    }
                    val genres = forensics.genreDistribution.map { it.first }.ifEmpty { profile?.soulMusicalGenres.orEmpty() }
                    if (genres.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            genres.take(6).forEach { g -> ProvenanceBadge(label = g, tone = Lavender) }
                        }
                    }
                }

                EditorialDivider(Modifier.padding(vertical = 14.dp))

                SectionEyebrow(text = "Visual Identity Overview", accentColor = DustyPink)
                Spacer(Modifier.height(8.dp))
                val visualThemes = boards.flatMap { it.aestheticTags }.distinct()
                    .ifEmpty { profile?.soulVisualAesthetics.orEmpty() }
                if (boards.isEmpty() && visualThemes.isEmpty()) {
                    Text(
                        text = "No Pinterest boards archived yet. Open the Pinterest department to connect, import, or curate boards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverAccent
                    )
                } else {
                    if (boards.isNotEmpty()) {
                        Text(
                            text = "Boards: " + boards.take(4).joinToString(" • ") { it.name },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMist
                        )
                    }
                    if (visualThemes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            visualThemes.take(6).forEach { t -> ProvenanceBadge(label = t, tone = DustyPink) }
                        }
                    }
                }
            }
        }

        // RECENT CONVERSATIONS
        item {
            ObsidianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow(text = "Recent Psyche AI Threads", accentColor = Lavender)
                    Text(
                        text = "ARCHIVE",
                        style = MaterialTheme.typography.labelMedium,
                        color = Lavender,
                        modifier = Modifier
                            .clickable { onNavigate(PsycheDepartment.ARCHIVE) }
                            .padding(horizontal = 6.dp, vertical = 12.dp)
                    )
                }
                if (conversations.isEmpty()) {
                    Text(
                        text = "No conversations recorded yet. Open Psyche AI to begin exploring connections across your sound and aesthetics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverAccent
                    )
                } else {
                    conversations.take(3).forEachIndexed { idx, conv ->
                        if (idx > 0) EditorialDivider(Modifier.padding(vertical = 8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenConversation(conv.id) }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(conv.title, style = MaterialTheme.typography.titleMedium, color = SilverMist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (conv.preview.isNotBlank()) {
                                Text(conv.preview, style = MaterialTheme.typography.bodySmall, color = SilverAccent, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // RECENT SAVED QUOTES & DISCOVERIES
        item {
            ObsidianCard {
                SectionEyebrow(text = "Saved Words & Recent Discoveries", accentColor = DustyPink)
                Spacer(Modifier.height(10.dp))
                val latestQuote = quotes.firstOrNull()
                if (latestQuote != null) {
                    Text(
                        text = "“${latestQuote.text}”",
                        style = MaterialTheme.typography.titleLarge,
                        color = SilverMist,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "— ${latestQuote.author} (${latestQuote.originType})",
                        style = MaterialTheme.typography.labelMedium,
                        color = DustyPink
                    )
                } else {
                    Text(
                        text = "No saved quotes yet. Capture lyrics, passages, or your own reflections in Quotes Collection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverAccent
                    )
                }

                if (recommendations.isNotEmpty()) {
                    EditorialDivider(Modifier.padding(vertical = 12.dp))
                    Text("Latest Obsession Discovery", style = MaterialTheme.typography.labelMedium, color = Lavender)
                    Spacer(Modifier.height(4.dp))
                    val rec = recommendations.first()
                    Text("${rec.title} — ${rec.artist}", style = MaterialTheme.typography.titleMedium, color = SilverMist)
                    Text(rec.rationale, style = MaterialTheme.typography.bodySmall, color = SilverAccent, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = DeepPlum.copy(alpha = 0.85f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = SilverMist)
        }
    }
}
