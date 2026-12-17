package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.SpotifyItemType
import com.example.data.model.UserProfile
import com.example.ui.components.AcousticWaveformPulse
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.theme.AmberProvisional
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

@Composable
fun OnboardingFlow(
    viewModel: PsycheViewModel,
    profile: UserProfile?
) {
    var step by rememberSaveable { mutableIntStateOf(if (profile?.username?.isNotBlank() == true) 2 else 0) }
    val spotifyItems by viewModel.spotifyItems.collectAsStateWithLifecycle()
    val pinterestBoards by viewModel.pinterestBoards.collectAsStateWithLifecycle()
    val pinterestPins by viewModel.pinterestPins.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val spotifySyncing by viewModel.spotifySyncing.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    BackHandler(enabled = step > 0 && !analysisState.isRunning) {
        step -= 1
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MidnightBlack, DeepPlum.copy(alpha = 0.7f), MidnightBlack)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
        ) {
            if (step > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { if (!analysisState.isRunning) step -= 1 },
                        enabled = !analysisState.isRunning,
                        modifier = Modifier.testTag("onboarding_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous step",
                            tint = SilverMist
                        )
                    }
                    Text(
                        text = "STEP ${step + 1} OF 5",
                        style = MaterialTheme.typography.labelMedium,
                        color = Lavender
                    )
                    Spacer(Modifier.size(48.dp))
                }
                LinearProgressIndicator(
                    progress = { (step + 1) / 5f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = Lavender,
                    trackColor = PlumBorder.copy(alpha = 0.4f)
                )
            }

            if (statusBanner != null) {
                Surface(
                    color = SageVerified.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, SageVerified.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SageVerified,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearStatusBanner() }) {
                            Text("OK", color = SageVerified)
                        }
                    }
                }
            }

            if (errorBanner != null) {
                Surface(
                    color = CrimsonContainer,
                    border = BorderStroke(0.75.dp, CrimsonError.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearErrorBanner() }) {
                            Text("DISMISS", color = CrimsonError)
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                when (currentStep) {
                    0 -> WelcomeStep(onContinue = { step = 1 })
                    1 -> UsernameStep(
                        initialUsername = profile?.username.orEmpty(),
                        onContinue = { chosen ->
                            viewModel.saveUsername(chosen) { step = 2 }
                        }
                    )
                    2 -> ConnectSpotifyStep(
                        viewModel = viewModel,
                        spotifyConnected = profile?.spotifyConnected == true,
                        spotifyDisplayName = profile?.spotifyDisplayName.orEmpty(),
                        itemCount = spotifyItems.size,
                        isSyncing = spotifySyncing,
                        onContinue = { step = 3 }
                    )
                    3 -> ConnectPinterestStep(
                        viewModel = viewModel,
                        boardsCount = pinterestBoards.size,
                        pinsCount = pinterestPins.size,
                        onContinue = { step = 4 }
                    )
                    4 -> InitialAnalysisStep(
                        username = profile?.username?.ifBlank { "Owner" } ?: "Owner",
                        spotifyCount = spotifyItems.size,
                        pinterestBoardsCount = pinterestBoards.size,
                        pinterestPinsCount = pinterestPins.size,
                        analysisState = analysisState,
                        onStartAnalysis = { viewModel.runInitialAnalysis() }
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(onContinue: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_welcome_portal_1797519424800),
            contentDescription = "Sonic Psyche monolith welcome backdrop",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MidnightBlack.copy(alpha = 0.85f),
                            MidnightBlack.copy(alpha = 0.35f),
                            MidnightBlack.copy(alpha = 0.94f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 36.dp)
            ) {
                SectionEyebrow(text = "Personal Research Laboratory", accentColor = DustyPink)
                Text(
                    text = "SONIC PSYCHE",
                    style = MaterialTheme.typography.displayLarge,
                    color = SilverMist,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "The Science of Your Sound.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Lavender,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Your mind. Your music. Your universe.",
                    style = MaterialTheme.typography.titleMedium,
                    color = DustyPink,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ObsidianCard(accentBorder = true) {
                    Text(
                        text = "An intimate, private AI archive connecting your listening forensics, visual inspiration, saved quotes, and evolving conversations into a living portrait of your creative identity.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMist
                    )
                }
                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_welcome_continue"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Lavender,
                        contentColor = MidnightBlack
                    )
                ) {
                    Text("CONTINUE", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun UsernameStep(
    initialUsername: String,
    onContinue: (String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionEyebrow(text = "Screen 02 • Identity", accentColor = Lavender)
            Text(
                text = "Create Your Personal Identity",
                style = MaterialTheme.typography.displayMedium,
                color = SilverMist
            )
            Text(
                text = "Choose the handle that crowns The Observatory and personalizes how Psyche AI addresses your archive. Your Google account remains your cryptographic security layer.",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverAccent
            )
            Spacer(Modifier.height(8.dp))
            ObsidianCard(accentBorder = true) {
                LuxuryTextField(
                    value = username,
                    onValueChange = {
                        username = it.take(40)
                        localError = null
                    },
                    label = "Owner Username",
                    placeholder = "e.g., Nocturne, Aria, VelvetLab",
                    modifier = Modifier.testTag("onboarding_username_input")
                )
                if (localError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(localError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Stored persistently in your private Firestore profile and editable anytime.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverAccent
                )
            }
        }

        Button(
            onClick = {
                val trimmed = username.trim()
                if (trimmed.isEmpty()) {
                    localError = "Please choose a username to identify your workspace."
                } else {
                    onContinue(trimmed)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_username_continue"),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
        ) {
            Text("ESTABLISH IDENTITY", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ConnectSpotifyStep(
    viewModel: PsycheViewModel,
    spotifyConnected: Boolean,
    spotifyDisplayName: String,
    itemCount: Int,
    isSyncing: Boolean,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    var quickArtist by remember { mutableStateOf("") }
    var quickGenre by remember { mutableStateOf("") }
    var quickTrack by remember { mutableStateOf("") }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionEyebrow(text = "Screen 03 • Acoustic Archive", accentColor = Lavender)
        Text(
            text = "Connect Spotify",
            style = MaterialTheme.typography.displayMedium,
            color = SilverMist
        )
        Text(
            text = "Connect via Spotify OAuth (PKCE) for top artists, tracks, recent plays, and playlists — or import your Spotify Extended Streaming History JSON for lifetime forensics. API data and imported files are always labeled separately.",
            style = MaterialTheme.typography.bodyMedium,
            color = SilverAccent
        )

        ObsidianCard(accentBorder = spotifyConnected || itemCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (spotifyConnected || itemCount > 0) Icons.Filled.CheckCircle else Icons.Filled.GraphicEq,
                        contentDescription = "Spotify status",
                        tint = if (spotifyConnected || itemCount > 0) SageVerified else Lavender
                    )
                    Text(
                        text = when {
                            spotifyConnected -> "Connected: $spotifyDisplayName"
                            itemCount > 0 -> "$itemCount Spotify Records Loaded"
                            else -> "Spotify OAuth (PKCE)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = SilverMist
                    )
                }
                if (isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Lavender, strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Note: Spotify's Web API exposes recent plays (last 50) and top medium-term rankings, not full lifetime listening history. Import Extended Streaming History JSON for multi-year trends.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverAccent
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.launchSpotifyOAuth() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("onboarding_spotify_oauth_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
                ) {
                    Text("CONNECT SPOTIFY", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("onboarding_spotify_import_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = Lavender)
                    Spacer(Modifier.width(6.dp))
                    Text("IMPORT JSON", style = MaterialTheme.typography.labelLarge, color = Lavender)
                }
            }
        }

        ObsidianCard {
            SectionEyebrow(text = "Or Seed an Artist / Track Now", accentColor = DustyPink)
            Spacer(Modifier.height(10.dp))
            LuxuryTextField(
                value = quickArtist,
                onValueChange = { quickArtist = it },
                label = "Favorite Artist",
                placeholder = "e.g., Jessie Murph, FKA twigs, The Weeknd"
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LuxuryTextField(
                    value = quickTrack,
                    onValueChange = { quickTrack = it },
                    label = "Signature Song (optional)",
                    modifier = Modifier.weight(1f)
                )
                LuxuryTextField(
                    value = quickGenre,
                    onValueChange = { quickGenre = it },
                    label = "Genre(s)",
                    placeholder = "dark pop, alt r&b",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    if (quickArtist.isNotBlank()) {
                        viewModel.addManualSpotifyItem(
                            itemType = SpotifyItemType.ARTIST,
                            name = quickArtist,
                            subtitle = quickGenre.ifBlank { "Owner Favorite" },
                            albumName = "",
                            genresCsv = quickGenre,
                            playCount = 15L,
                            minutesPlayed = 45L
                        )
                        if (quickTrack.isNotBlank()) {
                            viewModel.addManualSpotifyItem(
                                itemType = SpotifyItemType.TRACK,
                                name = quickTrack,
                                subtitle = quickArtist,
                                albumName = "",
                                genresCsv = quickGenre,
                                playCount = 12L,
                                minutesPlayed = 40L
                            )
                        }
                        quickArtist = ""
                        quickTrack = ""
                        quickGenre = ""
                    }
                },
                enabled = quickArtist.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("onboarding_spotify_manual_add"),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, DustyPink.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = DustyPink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ADD TO MUSICAL ARCHIVE", color = DustyPink, style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_spotify_continue"),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
        ) {
            Text(
                text = if (itemCount > 0) "CONTINUE TO PINTEREST" else "CONTINUE (PROVISIONAL)",
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ConnectPinterestStep(
    viewModel: PsycheViewModel,
    boardsCount: Int,
    pinsCount: Int,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    var boardName by remember { mutableStateOf("") }
    var boardDesc by remember { mutableStateOf("") }
    var boardTags by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { raw ->
                viewModel.importPinterestArchive(raw)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionEyebrow(text = "Screen 04 • Visual Archive", accentColor = DustyPink)
        Text(
            text = "Connect Pinterest",
            style = MaterialTheme.typography.displayMedium,
            color = SilverMist
        )
        Text(
            text = "Connect your Pinterest visual boards via Pinterest OAuth v5, or import a JSON/CSV board export or curate an initial board below. Sonic Psyche never fabricates Pinterest data.",
            style = MaterialTheme.typography.bodyMedium,
            color = SilverAccent
        )

        ObsidianCard(accentBorder = boardsCount > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (boardsCount > 0) Icons.Filled.CheckCircle else Icons.Filled.Collections,
                    contentDescription = "Pinterest status",
                    tint = if (boardsCount > 0) SageVerified else DustyPink
                )
                Text(
                    text = if (boardsCount > 0) "$boardsCount Boards • $pinsCount Pins Archived" else "Pinterest OAuth v5 & Import",
                    style = MaterialTheme.typography.titleMedium,
                    color = SilverMist
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "API Transparency: Pinterest API v5 requires a confidential server-side client secret for OAuth token exchange. For full privacy on Android without exposing secrets, you can import a JSON/CSV archive or log boards directly.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverAccent
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.launchPinterestOAuth() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("onboarding_pinterest_oauth_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = DustyPink, contentColor = MidnightBlack)
                ) {
                    Text("CONNECT PINTEREST", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("onboarding_pinterest_import_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, DustyPink.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = DustyPink)
                    Spacer(Modifier.width(6.dp))
                    Text("IMPORT FILE", style = MaterialTheme.typography.labelLarge, color = DustyPink)
                }
            }
        }

        ObsidianCard {
            SectionEyebrow(text = "Or Create a Visual Board Now", accentColor = Lavender)
            Spacer(Modifier.height(10.dp))
            LuxuryTextField(
                value = boardName,
                onValueChange = { boardName = it },
                label = "Board Title",
                placeholder = "e.g., Nocturnal Velvet, Brutalist Interiors"
            )
            Spacer(Modifier.height(8.dp))
            LuxuryTextField(
                value = boardDesc,
                onValueChange = { boardDesc = it },
                label = "Visual Mood & Recurring Imagery",
                placeholder = "Candlelit architecture, silver jewelry, rainy neon",
                singleLine = false,
                minLines = 2
            )
            Spacer(Modifier.height(8.dp))
            LuxuryTextField(
                value = boardTags,
                onValueChange = { boardTags = it },
                label = "Aesthetic Tags (comma-separated)",
                placeholder = "gothic luxury, editorial, monochrome"
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    if (boardName.isNotBlank()) {
                        viewModel.createPinterestBoard(
                            name = boardName,
                            description = boardDesc,
                            tagsCsv = boardTags,
                            colorsCsv = "#100D16,#21192A,#D9B1F4,#D9A9C8"
                        )
                        boardName = ""
                        boardDesc = ""
                        boardTags = ""
                    }
                },
                enabled = boardName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("onboarding_pinterest_manual_add"),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Lavender, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("SAVE VISUAL BOARD", color = Lavender, style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_pinterest_continue"),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
        ) {
            Text("PROCEED TO INITIAL ANALYSIS", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun InitialAnalysisStep(
    username: String,
    spotifyCount: Int,
    pinterestBoardsCount: Int,
    pinterestPinsCount: Int,
    analysisState: com.example.viewmodel.AnalysisProgressState,
    onStartAnalysis: () -> Unit
) {
    val isProvisional = spotifyCount == 0 || (pinterestBoardsCount == 0 && pinterestPinsCount == 0)
    var launchedOnce by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!launchedOnce && !analysisState.isRunning && analysisState.error == null) {
            launchedOnce = true
            onStartAnalysis()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SectionEyebrow(text = "Screen 05 • Initial Cross-Platform Synthesis", accentColor = Lavender)
            Text(
                text = "Analyzing $username's Universe",
                style = MaterialTheme.typography.displayMedium,
                color = SilverMist,
                textAlign = TextAlign.Center
            )
            if (isProvisional) {
                ProvenanceBadge(label = "Provisional Synthesis Mode", tone = AmberProvisional)
            } else {
                ProvenanceBadge(label = "Full Cross-Platform Evidence", tone = SageVerified)
            }

            Spacer(Modifier.height(12.dp))
            AcousticWaveformPulse(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            )

            ObsidianCard(accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Acoustic Evidence", style = MaterialTheme.typography.labelMedium, color = Lavender)
                    Text("$spotifyCount records", style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visual Evidence", style = MaterialTheme.typography.labelMedium, color = DustyPink)
                    Text("$pinterestBoardsCount boards • $pinterestPinsCount pins", style = MaterialTheme.typography.bodyMedium, color = SilverMist)
                }
                Spacer(Modifier.height(14.dp))
                if (analysisState.isRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Lavender, strokeWidth = 2.dp)
                        Text(
                            text = analysisState.stepLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Lavender
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Lavender,
                        trackColor = PlumBorder.copy(alpha = 0.4f)
                    )
                } else if (analysisState.error != null) {
                    Text(
                        text = analysisState.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError
                    )
                } else {
                    Text(
                        text = "Psyche AI is generating your unique Psyche Archetype, distinguishing factual evidence from interpretive hypotheses, and saving your baseline Soul Profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverAccent
                    )
                }
            }
        }

        if (!analysisState.isRunning) {
            Button(
                onClick = onStartAnalysis,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_run_analysis_button"),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = MidnightBlack)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (analysisState.error != null) "RETRY SYNTHESIS" else "SYNTHESIZE ARCHETYPE",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
