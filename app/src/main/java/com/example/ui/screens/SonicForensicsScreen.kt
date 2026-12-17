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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EditorialDivider
import com.example.ui.components.EmptyLabState
import com.example.ui.components.ForensicGaugeRing
import com.example.ui.components.HorizontalBarVisualization
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.theme.AmberProvisional
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SonicForensicsScreen(
    viewModel: PsycheViewModel,
    onOpenSpotifyDept: () -> Unit
) {
    val report by viewModel.forensicsReport.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val jsonPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { viewModel.importSpotifyExtendedHistory(it) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sonic_forensics_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ObsidianCard(accentBorder = true) {
                SectionEyebrow(text = "Sonic Forensics Laboratory", accentColor = Lavender)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Deterministic Acoustic Analytics",
                    style = MaterialTheme.typography.headlineLarge,
                    color = SilverMist
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "All rankings, listening minutes, loyalty indices, and period trends are calculated locally in Kotlin — zero AI tokens spent on arithmetic.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverAccent
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProvenanceBadge(label = "App Calculation", tone = SageVerified)
                    if (report.hasApiData) ProvenanceBadge(label = "Spotify API", tone = Lavender)
                    if (report.hasExtendedHistory) ProvenanceBadge(label = "Extended History JSON", tone = DustyPink)
                    if (report.hasManualData) ProvenanceBadge(label = "Owner Archive", tone = AmberProvisional)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("forensics_import_json_button"),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = Lavender, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("IMPORT HISTORY", color = Lavender, style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onOpenSpotifyDept,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("forensics_open_spotify_button"),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                    ) {
                        Text("SPOTIFY DEPT", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (report.totalTrackedPlays == 0L && report.topArtists.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.Analytics,
                    title = "No Listening Telemetry Yet",
                    subtitle = "Import a Spotify Extended Streaming History JSON file or connect Spotify to compute listening minutes, repeat indices, artist loyalty, and historical comparisons."
                )
            }
        } else {
            // HEADLINE TELEMETRY + BEHAVIOR GAUGES
            item {
                ObsidianCard {
                    SectionEyebrow(text = "Listening Telemetry & Behavioral Indices", accentColor = DustyPink)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatColumn("MINUTES", "${report.totalListeningMinutes.toInt()}")
                        StatColumn("PLAYS", "${report.totalTrackedPlays}")
                        StatColumn("ARTISTS", "${report.uniqueArtistsCount}")
                        StatColumn("TRACKS", "${report.uniqueTracksCount}")
                    }
                    EditorialDivider(Modifier.padding(vertical = 14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ForensicGaugeRing("REPEAT INDEX", report.repeatBehaviorScore, Lavender)
                        ForensicGaugeRing("LOYALTY", report.artistLoyaltyScore, DustyPink)
                        ForensicGaugeRing("DISCOVERY", report.discoveryRateScore, SageVerified)
                    }
                }
            }

            // PERIOD COMPARISON TRENDS
            if (report.periodTrends.isNotEmpty()) {
                item {
                    ObsidianCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionEyebrow(text = "Historical Period Comparison", accentColor = Lavender)
                            ProvenanceBadge(label = "Extended History", tone = DustyPink)
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalBarVisualization(
                            items = report.periodTrends.takeLast(8).map {
                                "${it.periodLabel} (${it.uniqueArtists} artists)" to it.minutes.toFloat()
                            },
                            accent = Lavender
                        )
                    }
                }
            }

            // TOP ARTISTS RANKING
            if (report.topArtists.isNotEmpty()) {
                item {
                    ObsidianCard {
                        SectionEyebrow(text = "Artist Rankings", accentColor = Lavender)
                        Spacer(Modifier.height(12.dp))
                        HorizontalBarVisualization(
                            items = report.topArtists.take(8).map {
                                val metric = if (it.minutes > 0) it.minutes.toFloat() else it.playCount.toFloat()
                                val unit = if (it.minutes > 0) "min" else "rank"
                                "${it.name} ($unit)" to metric
                            },
                            accent = Lavender
                        )
                    }
                }
            }

            // GENRE DISTRIBUTION
            if (report.genreDistribution.isNotEmpty()) {
                item {
                    ObsidianCard {
                        SectionEyebrow(text = "Genre Distribution", accentColor = DustyPink)
                        Spacer(Modifier.height(12.dp))
                        HorizontalBarVisualization(
                            items = report.genreDistribution.map { it.first to it.second.toFloat() },
                            accent = DustyPink
                        )
                    }
                }
            }

            // TOP TRACKS & ALBUMS
            if (report.topTracks.isNotEmpty()) {
                item {
                    ObsidianCard {
                        SectionEyebrow(text = "Song Rankings", accentColor = Lavender)
                        Spacer(Modifier.height(10.dp))
                        report.topTracks.take(8).forEachIndexed { idx, track ->
                            if (idx > 0) EditorialDivider(Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${track.name}", style = MaterialTheme.typography.titleMedium, color = SilverMist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${track.subtitle} • ${track.sourceLabel}", style = MaterialTheme.typography.bodySmall, color = SilverAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    text = if (track.minutes > 0) "${track.minutes.toInt()}m" else "${track.playCount}×",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Lavender
                                )
                            }
                        }
                    }
                }
            }

            if (report.topAlbums.isNotEmpty()) {
                item {
                    ObsidianCard {
                        SectionEyebrow(text = "Album Rankings", accentColor = DustyPink)
                        Spacer(Modifier.height(10.dp))
                        report.topAlbums.take(6).forEachIndexed { idx, alb ->
                            if (idx > 0) EditorialDivider(Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${alb.name}", style = MaterialTheme.typography.titleMedium, color = SilverMist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(alb.subtitle, style = MaterialTheme.typography.bodySmall, color = SilverAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    text = if (alb.minutes > 0) "${alb.minutes.toInt()}m" else "${alb.playCount}×",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DustyPink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = SilverMist)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SilverAccent)
    }
}
