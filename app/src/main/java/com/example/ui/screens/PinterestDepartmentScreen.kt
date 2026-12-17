package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.PinterestBoard
import com.example.data.model.PinterestDataSource
import com.example.data.model.PinterestPin
import com.example.data.model.UserProfile
import com.example.ui.components.EditorialDivider
import com.example.ui.components.EmptyLabState
import com.example.ui.components.LuxuryTextField
import com.example.ui.components.ObsidianCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.parseHexColorSafe
import com.example.ui.components.sourceToneColor
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.viewmodel.PsycheViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinterestDepartmentScreen(
    viewModel: PsycheViewModel,
    profile: UserProfile?,
    onInvestigateInPsycheAi: (String) -> Unit
) {
    val boards by viewModel.pinterestBoards.collectAsStateWithLifecycle()
    val pins by viewModel.pinterestPins.collectAsStateWithLifecycle()
    val analyzingBoardId by viewModel.boardAnalysisLoadingId.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedBoardId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateBoardDialog by remember { mutableStateOf(false) }
    var showAddPinDialog by remember { mutableStateOf(false) }

    val selectedBoard = boards.firstOrNull { it.id == selectedBoardId }

    BackHandler(enabled = selectedBoard != null) {
        selectedBoardId = null
    }

    val archivePicker = rememberLauncherForActivityResult(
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

    if (selectedBoard != null) {
        val boardPins = remember(pins, selectedBoard.id) {
            pins.filter { it.boardId == selectedBoard.id }
        }
        BoardDetailView(
            board = selectedBoard,
            pins = boardPins,
            isAnalyzing = analyzingBoardId == selectedBoard.id,
            onBack = { selectedBoardId = null },
            onAnalyze = { viewModel.analyzePinterestBoard(selectedBoard) },
            onAddPin = { showAddPinDialog = true },
            onDeleteBoard = {
                viewModel.deletePinterestBoard(selectedBoard.id)
                selectedBoardId = null
            },
            onDeletePin = { viewModel.deletePinterestPin(it) },
            onDiscussInPsycheAi = {
                onInvestigateInPsycheAi(
                    "Analyze my Pinterest board \"${selectedBoard.name}\" (${boardPins.size} pins, tags: ${selectedBoard.aestheticTags.joinToString(", ")}) and explore how its visual world overlaps with my musical identity."
                )
            }
        )

        if (showAddPinDialog) {
            AddPinDialog(
                boardName = selectedBoard.name,
                onDismiss = { showAddPinDialog = false },
                onSave = { title, desc, imgUrl, colorHex, subjects, category ->
                    viewModel.addPinterestPin(
                        boardId = selectedBoard.id,
                        boardName = selectedBoard.name,
                        title = title,
                        description = desc,
                        imageUrl = imgUrl,
                        dominantColor = colorHex,
                        subjectsCsv = subjects,
                        aestheticCategory = category
                    )
                    showAddPinDialog = false
                }
            )
        }
        return
    }

    val filteredBoards = remember(boards, pins, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) boards
        else boards.filter { b ->
            b.name.lowercase().contains(q) ||
                b.description.lowercase().contains(q) ||
                b.aestheticTags.any { it.lowercase().contains(q) } ||
                pins.any { p ->
                    p.boardId == b.id && (p.title.lowercase().contains(q) || p.subjects.any { it.lowercase().contains(q) })
                }
        }
    }

    val allColors = remember(boards, pins) {
        (boards.flatMap { it.dominantColors } + pins.map { it.dominantColor })
            .map { it.trim() }
            .filter { it.startsWith("#") && (it.length == 7 || it.length == 9) }
            .distinct()
            .take(10)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pinterest_department_list"),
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
                    SectionEyebrow(text = "Pinterest Department • Visual Archive", accentColor = DustyPink)
                    ProvenanceBadge(
                        label = "${boards.size} Boards • ${pins.size} Pins",
                        tone = DustyPink
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Visual Inspiration & Aesthetics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SilverMist
                )
                if (!profile?.pinterestLastSyncLabel.isNullOrBlank()) {
                    Text(
                        text = "Archive status: ${profile?.pinterestLastSyncLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = DustyPink
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Pinterest API v5 requires a confidential server-side client secret for OAuth token exchange. You can launch Pinterest OAuth if configured, import a JSON/CSV archive export, or curate boards & pins directly — Sonic Psyche never fabricates Pinterest data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverAccent
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showCreateBoardDialog = true },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = DustyPink, contentColor = MidnightBlack),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pinterest_create_board_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("NEW BOARD", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { archivePicker.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*")) },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pinterest_import_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = Lavender, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("IMPORT JSON/CSV", color = Lavender, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { viewModel.launchPinterestOAuth() },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, DustyPink.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pinterest_oauth_button")
                    ) {
                        Icon(Icons.Filled.Collections, contentDescription = null, tint = DustyPink, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("OAUTH v5", color = DustyPink, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (allColors.isNotEmpty()) {
            item {
                ObsidianCard {
                    SectionEyebrow(text = "Recurring Color Signature", accentColor = Lavender)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allColors.forEach { hex ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColorSafe(hex))
                                        .border(1.dp, SilverMist.copy(alpha = 0.4f), CircleShape)
                                )
                                Text(hex.uppercase(), style = MaterialTheme.typography.labelSmall, color = SilverAccent)
                            }
                        }
                    }
                }
            }
        }

        item {
            LuxuryTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search boards, pin titles, subjects, aesthetics",
                modifier = Modifier.testTag("pinterest_search_input")
            )
        }

        if (filteredBoards.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.Collections,
                    title = if (boards.isEmpty()) "No Visual Boards Archived" else "No Matching Boards",
                    subtitle = if (boards.isEmpty()) {
                        "Import a Pinterest JSON/CSV export or create your first aesthetic board to feed cross-platform visual analysis."
                    } else {
                        "No boards or pins matched \"$searchQuery\"."
                    }
                )
            }
        } else {
            items(filteredBoards, key = { it.id }) { board ->
                val pinCountActual = pins.count { it.boardId == board.id }.coerceAtLeast(board.pinCount.toInt())
                PinterestBoardCard(
                    board = board,
                    pinCount = pinCountActual,
                    isAnalyzing = analyzingBoardId == board.id,
                    onOpen = { selectedBoardId = board.id },
                    onAnalyze = { viewModel.analyzePinterestBoard(board) }
                )
            }
        }
    }

    if (showCreateBoardDialog) {
        CreateBoardDialog(
            onDismiss = { showCreateBoardDialog = false },
            onSave = { name, desc, tags, colors ->
                viewModel.createPinterestBoard(name, desc, tags, colors)
                showCreateBoardDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinterestBoardCard(
    board: PinterestBoard,
    pinCount: Int,
    isAnalyzing: Boolean,
    onOpen: () -> Unit,
    onAnalyze: () -> Unit
) {
    ObsidianCard(
        modifier = Modifier
            .clickable(onClick = onOpen)
            .testTag("pinterest_board_${board.id}")
    ) {
        if (board.coverImageUrl.isNotBlank()) {
            AsyncImage(
                model = board.coverImageUrl,
                contentDescription = "Cover image for ${board.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(MaterialTheme.shapes.small)
            )
            Spacer(Modifier.height(10.dp))
        } else if (board.dominantColors.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
            ) {
                board.dominantColors.take(5).forEach { hex ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(parseHexColorSafe(hex))
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProvenanceBadge(
                label = PinterestDataSource.fromRaw(board.dataSource).label,
                tone = sourceToneColor(board.dataSource)
            )
            Text(
                text = "$pinCount pins",
                style = MaterialTheme.typography.labelMedium,
                color = DustyPink
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(board.name, style = MaterialTheme.typography.headlineSmall, color = SilverMist)
        if (board.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = board.description,
                style = MaterialTheme.typography.bodySmall,
                color = SilverAccent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (board.aestheticTags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                board.aestheticTags.take(5).forEach { tag ->
                    ProvenanceBadge(label = tag, tone = DustyPink)
                }
            }
        }
        if (board.aiAnalysis.isNotBlank()) {
            EditorialDivider(Modifier.padding(vertical = 10.dp))
            Text(
                text = board.aiAnalysis,
                style = MaterialTheme.typography.bodySmall,
                color = SilverMist,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onOpen,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, Lavender.copy(alpha = 0.55f)),
                modifier = Modifier.height(48.dp)
            ) {
                Text("OPEN BOARD", color = Lavender, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onAnalyze,
                enabled = !isAnalyzing,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, DustyPink.copy(alpha = 0.55f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("pinterest_analyze_${board.id}")
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = DustyPink, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = DustyPink, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ANALYZE", color = DustyPink, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoardDetailView(
    board: PinterestBoard,
    pins: List<PinterestPin>,
    isAnalyzing: Boolean,
    onBack: () -> Unit,
    onAnalyze: () -> Unit,
    onAddPin: () -> Unit,
    onDeleteBoard: () -> Unit,
    onDeletePin: (String) -> Unit,
    onDiscussInPsycheAi: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pinterest_board_detail"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pinterest_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Pinterest boards",
                            tint = SilverMist
                        )
                    }
                    Text("All Boards", style = MaterialTheme.typography.titleMedium, color = SilverAccent)
                }
                Row {
                    IconButton(
                        onClick = onDiscussInPsycheAi,
                        modifier = Modifier.testTag("pinterest_detail_discuss")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Discuss board in Psyche AI", tint = Lavender)
                    }
                    IconButton(
                        onClick = onDeleteBoard,
                        modifier = Modifier.testTag("pinterest_detail_delete")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete board", tint = CrimsonError)
                    }
                }
            }
        }

        item {
            ObsidianCard(accentBorder = true) {
                SectionEyebrow(text = "Visual Board Dossier", accentColor = DustyPink)
                Spacer(Modifier.height(6.dp))
                Text(board.name, style = MaterialTheme.typography.displaySmall, color = SilverMist)
                if (board.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(board.description, style = MaterialTheme.typography.bodyMedium, color = SilverAccent)
                }
                if (board.aestheticTags.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        board.aestheticTags.forEach { tag -> ProvenanceBadge(label = tag, tone = DustyPink) }
                    }
                }
                if (board.dominantColors.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        board.dominantColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColorSafe(hex))
                                    .border(1.dp, SilverMist.copy(alpha = 0.4f), CircleShape)
                            )
                        }
                    }
                }
                EditorialDivider(Modifier.padding(vertical = 12.dp))
                Text(
                    text = if (board.aiAnalysis.isNotBlank()) board.aiAnalysis
                    else "Run Visual Aesthetic Analysis to decode recurring symbolism, lighting, palette, and sonic crossovers for this board.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (board.aiAnalysis.isNotBlank()) SilverMist else SilverAccent
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onAddPin,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = DustyPink, contentColor = MidnightBlack),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pinterest_add_pin_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ADD PIN", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onAnalyze,
                        enabled = !isAnalyzing,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pinterest_detail_analyze_button")
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Lavender, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Lavender, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ANALYZE BOARD", color = Lavender, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (pins.isEmpty()) {
            item {
                EmptyLabState(
                    icon = Icons.Filled.Collections,
                    title = "No Pins Saved to ${board.name}",
                    subtitle = "Add visual pins with optional image URLs, dominant colors, subjects, and mood descriptions."
                )
            }
        } else {
            items(pins, key = { it.id }) { pin ->
                ObsidianCard {
                    if (pin.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = pin.imageUrl,
                            contentDescription = pin.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Spacer(Modifier.height(10.dp))
                    } else {
                        val tone = parseHexColorSafe(pin.dominantColor, DeepPlum)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(0.75.dp, PlumBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.horizontalGradient(listOf(tone, MidnightBlack)))
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = pin.aestheticCategory.ifBlank { pin.dominantColor.ifBlank { "Visual Specimen" } }.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SilverMist
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pin.title.ifBlank { "Untitled Pin" },
                            style = MaterialTheme.typography.titleLarge,
                            color = SilverMist,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onDeletePin(pin.id) },
                            modifier = Modifier.testTag("pinterest_delete_pin_${pin.id}")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete pin", tint = SilverAccent)
                        }
                    }
                    if (pin.description.isNotBlank()) {
                        Text(pin.description, style = MaterialTheme.typography.bodySmall, color = SilverAccent)
                    }
                    if (pin.subjects.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pin.subjects.forEach { subj -> ProvenanceBadge(label = subj, tone = Lavender) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateBoardDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var colors by remember { mutableStateOf("#100D16, #21192A, #D9B1F4, #D9A9C8") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepPlum,
        title = { Text("Create Visual Board", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryTextField(value = name, onValueChange = { name = it }, label = "Board Name", placeholder = "Nocturnal Velvet, Silver Ruins")
                LuxuryTextField(value = desc, onValueChange = { desc = it }, label = "Description & Symbolism", singleLine = false, minLines = 2)
                LuxuryTextField(value = tags, onValueChange = { tags = it }, label = "Aesthetic Tags (comma-separated)", placeholder = "gothic luxury, brutalism, cinema")
                LuxuryTextField(value = colors, onValueChange = { colors = it }, label = "Dominant Hex Colors", placeholder = "#100D16, #D9B1F4")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name, desc, tags, colors) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("pinterest_create_board_confirm")
            ) {
                Text("CREATE", color = DustyPink)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = SilverAccent) }
        }
    )
}

@Composable
private fun AddPinDialog(
    boardName: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf("#21192A") }
    var subjects by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepPlum,
        title = { Text("Add Pin to $boardName", style = MaterialTheme.typography.headlineMedium, color = SilverMist) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryTextField(value = title, onValueChange = { title = it }, label = "Pin Title")
                LuxuryTextField(value = desc, onValueChange = { desc = it }, label = "Visual Notes / Mood", singleLine = false, minLines = 2)
                LuxuryTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = "Image URL (optional)", placeholder = "https://...")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LuxuryTextField(value = colorHex, onValueChange = { colorHex = it }, label = "Dominant Hex", modifier = Modifier.weight(1f))
                    LuxuryTextField(value = category, onValueChange = { category = it }, label = "Aesthetic", placeholder = "Editorial", modifier = Modifier.weight(1f))
                }
                LuxuryTextField(value = subjects, onValueChange = { subjects = it }, label = "Recurring Subjects (comma-separated)", placeholder = "cathedral, chrome, velvet")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onSave(title, desc, imageUrl, colorHex, subjects, category) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("pinterest_add_pin_confirm")
            ) {
                Text("SAVE PIN", color = DustyPink)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = SilverAccent) }
        }
    )
}
