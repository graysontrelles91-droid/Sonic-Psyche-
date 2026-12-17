package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ContextRetrievalEngine
import com.example.data.ai.PsycheAiService
import com.example.data.integration.OAuthCallbackBus
import com.example.data.integration.PinterestIntegration
import com.example.data.integration.SonicForensicsEngine
import com.example.data.integration.SpotifyIntegration
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ForensicsReport
import com.example.data.model.MemorySourceType
import com.example.data.model.ObsessionRecommendation
import com.example.data.model.PinterestBoard
import com.example.data.model.PinterestDataSource
import com.example.data.model.PinterestPin
import com.example.data.model.PsycheMemory
import com.example.data.model.RecommendationFeedback
import com.example.data.model.SavedQuote
import com.example.data.model.SpotifyDataSource
import com.example.data.model.SpotifyItem
import com.example.data.model.SpotifyItemType
import com.example.data.model.UserProfile
import com.example.data.repository.PsycheRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "PsycheViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data class Ready(val profile: UserProfile?) : ProfileLoadState
    data class Error(val message: String) : ProfileLoadState
}

data class ChatInteractionState(
    val isSending: Boolean = false,
    val streamingReply: String = "",
    val lastRetrievedChips: List<String> = emptyList(),
    val lastEvidenceSources: List<String> = emptyList(),
    val lastRecalledThreads: List<String> = emptyList(),
    val newlySavedMemoriesCount: Int = 0,
    val error: String? = null
)

data class AnalysisProgressState(
    val isRunning: Boolean = false,
    val stepIndex: Int = 0,
    val stepLabel: String = "Preparing acoustic & visual dossier...",
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PsycheViewModel(
    private val repository: PsycheRepository,
    private val aiService: PsycheAiService,
    val spotifyIntegration: SpotifyIntegration,
    val pinterestIntegration: PinterestIntegration,
    val currentUserId: String
) : ViewModel() {

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private fun <T> Flow<T>.safeFirestoreFlow(fallback: T, label: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing $label", root)
            _errorBanner.value = root.localizedMessage ?: "Failed to sync $label."
            emit(fallback)
        }

    val profileState: StateFlow<ProfileLoadState> = repository.observeProfile(currentUserId)
        .map<UserProfile?, ProfileLoadState> { ProfileLoadState.Ready(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(ProfileLoadState.Error(root.localizedMessage ?: "Failed to load Sonic Psyche workspace."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProfileLoadState.Loading)

    val conversations: StateFlow<List<Conversation>> = repository.observeConversations(currentUserId)
        .safeFirestoreFlow(emptyList(), "conversations")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(currentUserId, convId)
                .safeFirestoreFlow(emptyList(), "messages")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val memories: StateFlow<List<PsycheMemory>> = repository.observeMemories(currentUserId)
        .safeFirestoreFlow(emptyList(), "memories")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val quotes: StateFlow<List<SavedQuote>> = repository.observeQuotes(currentUserId)
        .safeFirestoreFlow(emptyList(), "quotes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val spotifyItems: StateFlow<List<SpotifyItem>> = repository.observeSpotifyItems(currentUserId)
        .safeFirestoreFlow(emptyList(), "spotify_items")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pinterestBoards: StateFlow<List<PinterestBoard>> = repository.observePinterestBoards(currentUserId)
        .safeFirestoreFlow(emptyList(), "pinterest_boards")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pinterestPins: StateFlow<List<PinterestPin>> = repository.observePinterestPins(currentUserId)
        .safeFirestoreFlow(emptyList(), "pinterest_pins")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val recommendations: StateFlow<List<ObsessionRecommendation>> = repository.observeRecommendations(currentUserId)
        .safeFirestoreFlow(emptyList(), "recommendations")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val forensicsReport: StateFlow<ForensicsReport> = spotifyItems
        .map { SonicForensicsEngine.compute(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ForensicsReport())

    private val _chatState = MutableStateFlow(ChatInteractionState())
    val chatState: StateFlow<ChatInteractionState> = _chatState.asStateFlow()

    private val _analysisState = MutableStateFlow(AnalysisProgressState())
    val analysisState: StateFlow<AnalysisProgressState> = _analysisState.asStateFlow()

    private val _obsessionLoading = MutableStateFlow(false)
    val obsessionLoading: StateFlow<Boolean> = _obsessionLoading.asStateFlow()

    private val _boardAnalysisLoadingId = MutableStateFlow<String?>(null)
    val boardAnalysisLoadingId: StateFlow<String?> = _boardAnalysisLoadingId.asStateFlow()

    private val _spotifySyncing = MutableStateFlow(false)
    val spotifySyncing: StateFlow<Boolean> = _spotifySyncing.asStateFlow()

    init {
        viewModelScope.launch {
            OAuthCallbackBus.events.collect { event ->
                when (event.provider) {
                    "spotify" -> handleSpotifyOAuthCallback(event.code, event.state, event.error)
                    "pinterest" -> handlePinterestOAuthCallback(event.code, event.error)
                }
            }
        }
    }

    fun clearStatusBanner() { _statusBanner.value = null }
    fun clearErrorBanner() { _errorBanner.value = null }
    fun clearChatError() { _chatState.update { it.copy(error = null) } }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? ProfileLoadState.Ready)?.profile

    // --- ONBOARDING & IDENTITY ---

    fun saveUsername(username: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.createOrUpdateUsername(currentUserId, username)
            if (res.isSuccess) {
                onSaved()
            } else {
                _errorBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Could not save username."
            }
        }
    }

    fun runInitialAnalysis(onComplete: () -> Unit = {}) {
        if (_analysisState.value.isRunning) return
        viewModelScope.launch {
            val username = currentProfile()?.username?.ifBlank { "Owner" } ?: "Owner"
            _analysisState.value = AnalysisProgressState(
                isRunning = true,
                stepIndex = 0,
                stepLabel = "Indexing Spotify acoustic signatures & listening cadence..."
            )
            try {
                // Progress narrative ticker while Gemini synthesizes
                val progressJob = launch {
                    val steps = listOf(
                        "Indexing Spotify acoustic signatures & listening cadence...",
                        "Mapping Pinterest visual themes, palettes & symbolism...",
                        "Cross-referencing sonic atmospheres with visual motifs...",
                        "Distinguishing empirical evidence from interpretive hypotheses...",
                        "Crystallizing your original Psyche Archetype..."
                    )
                    for (i in 1 until steps.size) {
                        delay(2600L)
                        _analysisState.update {
                            if (it.isRunning) it.copy(stepIndex = i, stepLabel = steps[i]) else it
                        }
                    }
                }

                val result = aiService.runInitialCrossPlatformAnalysis(
                    username = username,
                    spotifyItems = spotifyItems.value,
                    pinterestBoards = pinterestBoards.value,
                    pinterestPins = pinterestPins.value,
                    quotes = quotes.value
                )
                progressJob.cancel()

                val saveRes = repository.saveInitialAnalysisAndCompleteOnboarding(currentUserId, result)
                if (saveRes.isFailure) {
                    throw saveRes.exceptionOrNull() ?: IllegalStateException("Failed to persist archetype.")
                }
                _analysisState.value = AnalysisProgressState(isRunning = false, stepIndex = 5, stepLabel = "Synthesis complete.")
                _statusBanner.value = "Archetype crystallized: ${result.archetypeName}"
                onComplete()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Initial analysis timed out", e)
                _analysisState.value = AnalysisProgressState(
                    isRunning = false,
                    error = "Analysis timed out. Check your connection and retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Initial analysis failed", e)
                _analysisState.value = AnalysisProgressState(
                    isRunning = false,
                    error = e.localizedMessage ?: "Initial synthesis failed."
                )
            }
        }
    }

    fun updateArchetypeManual(name: String, tagline: String, summary: String) {
        viewModelScope.launch {
            val res = repository.updateArchetypeManual(currentUserId, name, tagline, summary)
            if (res.isSuccess) _statusBanner.value = "Psyche Archetype updated."
            else _errorBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Update failed."
        }
    }

    // --- SPOTIFY INTEGRATION & IMPORTS ---

    fun launchSpotifyOAuth() {
        viewModelScope.launch {
            val res = spotifyIntegration.launchOAuthFlow()
            if (res.isFailure) {
                _errorBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    private fun handleSpotifyOAuthCallback(code: String?, state: String?, error: String?) {
        if (!error.isNullOrBlank()) {
            _errorBanner.value = "Spotify authorization cancelled: $error"
            return
        }
        if (code.isNullOrBlank()) return
        viewModelScope.launch {
            _spotifySyncing.value = true
            val syncRes = spotifyIntegration.completeOAuthAndSync(code, state)
            syncRes.fold(
                onSuccess = { synced ->
                    repository.clearSpotifyDataBySource(currentUserId, SpotifyDataSource.SPOTIFY_API)
                    repository.saveSpotifyItemsBatch(currentUserId, synced.items)
                    val hasExtended = spotifyItems.value.any { it.dataSource == SpotifyDataSource.EXTENDED_HISTORY.name }
                    repository.updateIntegrationStatus(
                        uid = currentUserId,
                        spotifyConnected = true,
                        spotifyDisplayName = synced.displayName,
                        spotifyDataSource = if (hasExtended) "BOTH" else "API",
                        spotifyLastSyncLabel = synced.syncedAtLabel
                    )
                    _statusBanner.value = "Spotify connected (${synced.displayName}): ${synced.items.size} records synced."
                },
                onFailure = { err ->
                    _errorBanner.value = err.localizedMessage ?: "Spotify sync failed."
                }
            )
            _spotifySyncing.value = false
        }
    }

    fun refreshSpotifyApi() {
        viewModelScope.launch {
            _spotifySyncing.value = true
            val res = spotifyIntegration.syncWithStoredToken()
            res.fold(
                onSuccess = { synced ->
                    repository.clearSpotifyDataBySource(currentUserId, SpotifyDataSource.SPOTIFY_API)
                    repository.saveSpotifyItemsBatch(currentUserId, synced.items)
                    val hasExtended = spotifyItems.value.any { it.dataSource == SpotifyDataSource.EXTENDED_HISTORY.name }
                    repository.updateIntegrationStatus(
                        uid = currentUserId,
                        spotifyConnected = true,
                        spotifyDisplayName = synced.displayName,
                        spotifyDataSource = if (hasExtended) "BOTH" else "API",
                        spotifyLastSyncLabel = synced.syncedAtLabel
                    )
                    _statusBanner.value = "Spotify refreshed: ${synced.items.size} records."
                },
                onFailure = { err ->
                    _errorBanner.value = err.localizedMessage ?: "Unable to refresh Spotify."
                }
            )
            _spotifySyncing.value = false
        }
    }

    fun importSpotifyExtendedHistory(rawJson: String) {
        viewModelScope.launch {
            _spotifySyncing.value = true
            val parsed = spotifyIntegration.parseExtendedStreamingHistoryJson(rawJson)
            parsed.fold(
                onSuccess = { result ->
                    repository.saveSpotifyItemsBatch(currentUserId, result.items)
                    val hasApi = currentProfile()?.spotifyConnected == true
                    val nowLabel = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())
                    repository.updateIntegrationStatus(
                        uid = currentUserId,
                        spotifyDataSource = if (hasApi) "BOTH" else "EXTENDED_HISTORY",
                        spotifyLastSyncLabel = "Imported $nowLabel"
                    )
                    _statusBanner.value = "Imported ${result.rawStreamsParsed} streams (${result.totalMinutes.toInt()} min) from Extended Streaming History."
                },
                onFailure = { err ->
                    _errorBanner.value = err.localizedMessage ?: "Invalid Spotify JSON file."
                }
            )
            _spotifySyncing.value = false
        }
    }

    fun addManualSpotifyItem(
        itemType: SpotifyItemType,
        name: String,
        subtitle: String,
        albumName: String,
        genresCsv: String,
        playCount: Long,
        minutesPlayed: Long
    ) {
        viewModelScope.launch {
            val genres = genresCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val item = SpotifyItem(
                itemType = itemType.name,
                name = name.trim(),
                subtitle = subtitle.trim(),
                dataSource = SpotifyDataSource.MANUAL.name,
                playCount = playCount.coerceAtLeast(1L),
                totalMsPlayed = minutesPlayed.coerceAtLeast(0L) * 60_000L,
                albumName = albumName.trim(),
                genres = genres,
                periodLabel = "Owner Entry"
            )
            val res = repository.saveSpotifyItemsBatch(currentUserId, listOf(item))
            if (res.isSuccess) {
                val curr = currentProfile()?.spotifyDataSource ?: "NONE"
                if (curr == "NONE") {
                    repository.updateIntegrationStatus(
                        uid = currentUserId,
                        spotifyDataSource = "EXTENDED_HISTORY",
                        spotifyLastSyncLabel = "Manual Archive"
                    )
                }
                _statusBanner.value = "Saved ${item.name} to Spotify archive."
            } else {
                _errorBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun disconnectSpotify(clearImportedData: Boolean) {
        viewModelScope.launch {
            spotifyIntegration.disconnect()
            if (clearImportedData) {
                repository.clearSpotifyDataBySource(currentUserId, null)
            } else {
                repository.clearSpotifyDataBySource(currentUserId, SpotifyDataSource.SPOTIFY_API)
            }
            val remainingExtended = !clearImportedData &&
                spotifyItems.value.any { it.dataSource == SpotifyDataSource.EXTENDED_HISTORY.name }
            repository.updateIntegrationStatus(
                uid = currentUserId,
                spotifyConnected = false,
                spotifyDisplayName = "",
                spotifyDataSource = if (remainingExtended) "EXTENDED_HISTORY" else "NONE",
                spotifyLastSyncLabel = ""
            )
            _statusBanner.value = "Spotify account disconnected."
        }
    }

    fun deleteSpotifyItem(itemId: String) {
        viewModelScope.launch {
            val res = repository.deleteSpotifyItem(currentUserId, itemId)
            if (res.isSuccess) _statusBanner.value = "Removed entry from Spotify archive."
            else _errorBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun investigateInPsycheAi(prompt: String) {
        _activeConversationId.value = null
        sendChatMessage(prompt)
    }

    // --- PINTEREST INTEGRATION & BOARDS ---

    fun launchPinterestOAuth() {
        val res = pinterestIntegration.launchOAuthFlow()
        if (res.isFailure) {
            _errorBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    private fun handlePinterestOAuthCallback(code: String?, error: String?) {
        if (!error.isNullOrBlank()) {
            _errorBanner.value = "Pinterest authorization cancelled: $error"
            return
        }
        if (code.isNullOrBlank()) return
        // Pinterest API v5 requires a confidential backend server with client_secret to exchange authorization codes.
        // Honestly report this API constraint instead of fabricating data!
        _statusBanner.value = "Pinterest authorization code received. Because Pinterest API v5 requires a server-side client secret for token exchange, use Pinterest JSON/CSV Archive Import or Manual Board Entry to sync pins securely without exposing secrets on-device."
    }

    fun importPinterestArchive(rawText: String) {
        viewModelScope.launch {
            val parsed = pinterestIntegration.parseImportedArchive(rawText)
            parsed.fold(
                onSuccess = { res ->
                    val boardNameToId = mutableMapOf<String, String>()
                    res.boards.forEach { b ->
                        val created = repository.createPinterestBoard(
                            uid = currentUserId,
                            name = b.name,
                            description = b.description,
                            dataSource = PinterestDataSource.IMPORTED,
                            aestheticTags = b.aestheticTags,
                            dominantColors = b.dominantColors,
                            coverImageUrl = b.coverImageUrl,
                            pinCount = 0L
                        )
                        created.getOrNull()?.let { boardNameToId[b.name] = it }
                    }
                    res.pins.forEach { p ->
                        val bId = boardNameToId[p.boardName] ?: return@forEach
                        repository.addPinterestPin(
                            uid = currentUserId,
                            boardId = bId,
                            boardName = p.boardName,
                            title = p.title,
                            description = p.description,
                            dataSource = PinterestDataSource.IMPORTED,
                            imageUrl = p.imageUrl,
                            dominantColor = p.dominantColor,
                            subjects = p.subjects,
                            aestheticCategory = p.aestheticCategory
                        )
                    }
                    val nowLabel = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())
                    repository.updateIntegrationStatus(
                        uid = currentUserId,
                        pinterestDataSource = "MANUAL_IMPORT",
                        pinterestLastSyncLabel = "Imported $nowLabel"
                    )
                    _statusBanner.value = "Imported ${res.boards.size} Pinterest boards & ${res.pins.size} pins."
                },
                onFailure = { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not import Pinterest archive."
                }
            )
        }
    }

    fun createPinterestBoard(name: String, description: String, tagsCsv: String, colorsCsv: String) {
        viewModelScope.launch {
            val tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val colors = colorsCsv.split(",").map { it.trim() }.filter { it.startsWith("#") }
            val res = repository.createPinterestBoard(
                uid = currentUserId,
                name = name,
                description = description,
                dataSource = PinterestDataSource.MANUAL,
                aestheticTags = tags,
                dominantColors = colors
            )
            if (res.isSuccess) {
                repository.updateIntegrationStatus(
                    uid = currentUserId,
                    pinterestDataSource = "MANUAL_IMPORT",
                    pinterestLastSyncLabel = "Curated Board"
                )
                _statusBanner.value = "Board \"$name\" added to Visual Archive."
            } else {
                _errorBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun addPinterestPin(
        boardId: String,
        boardName: String,
        title: String,
        description: String,
        imageUrl: String,
        dominantColor: String,
        subjectsCsv: String,
        aestheticCategory: String
    ) {
        viewModelScope.launch {
            val subjects = subjectsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val res = repository.addPinterestPin(
                uid = currentUserId,
                boardId = boardId,
                boardName = boardName,
                title = title,
                description = description,
                dataSource = PinterestDataSource.MANUAL,
                imageUrl = imageUrl.trim(),
                dominantColor = dominantColor.trim().ifBlank { "#21192A" },
                subjects = subjects,
                aestheticCategory = aestheticCategory
            )
            if (res.isSuccess) _statusBanner.value = "Pin saved to $boardName."
            else _errorBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deletePinterestBoard(boardId: String) {
        viewModelScope.launch {
            repository.deletePinterestBoard(currentUserId, boardId)
        }
    }

    fun deletePinterestPin(pinId: String) {
        viewModelScope.launch {
            repository.deletePinterestPin(currentUserId, pinId)
        }
    }

    fun analyzePinterestBoard(board: PinterestBoard) {
        viewModelScope.launch {
            _boardAnalysisLoadingId.value = board.id
            try {
                val pinsForBoard = pinterestPins.value.filter { it.boardId == board.id }
                val report = aiService.analyzePinterestBoard(board, pinsForBoard)
                repository.updateBoardAnalysis(
                    uid = currentUserId,
                    boardId = board.id,
                    aiAnalysis = report.analysis,
                    aestheticTags = report.aestheticTags.ifEmpty { board.aestheticTags },
                    dominantColors = report.dominantColors.ifEmpty { board.dominantColors }
                )
                _statusBanner.value = "Visual report generated for \"${board.name}\"."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorBanner.value = e.localizedMessage ?: "Board analysis failed."
            } finally {
                _boardAnalysisLoadingId.value = null
            }
        }
    }

    // --- PSYCHE AI CHAT & CONVERSATION ARCHIVE ---

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
        _chatState.update { it.copy(error = null, streamingReply = "", newlySavedMemoriesCount = 0) }
    }

    fun startNewConversation(initialTitle: String = "New Inquiry") {
        viewModelScope.launch {
            val res = repository.createConversation(currentUserId, initialTitle)
            res.fold(
                onSuccess = { id ->
                    _activeConversationId.value = id
                    _chatState.value = ChatInteractionState()
                },
                onFailure = { err -> _errorBanner.value = err.localizedMessage }
            )
        }
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _chatState.value.isSending) return

        viewModelScope.launch {
            var convId = _activeConversationId.value
            val isFirstMessage: Boolean
            if (convId.isNullOrBlank()) {
                val autoTitle = text.replace("\n", " ").take(48)
                val created = repository.createConversation(currentUserId, autoTitle)
                convId = created.getOrElse {
                    _chatState.update { s -> s.copy(error = it.localizedMessage ?: "Unable to create thread.") }
                    return@launch
                }
                _activeConversationId.value = convId
                isFirstMessage = true
            } else {
                isFirstMessage = activeMessages.value.isEmpty()
            }

            val currentMessages = activeMessages.value
            val nextSeq = (currentMessages.maxOfOrNull { it.sequence } ?: -1L) + 1L

            // 1. Structured Context Retrieval (Memories + Past Conversations + Spotify + Pinterest + Quotes)
            val contextBundle = ContextRetrievalEngine.retrieve(
                query = text,
                activeConversationId = convId,
                profile = currentProfile(),
                memories = memories.value,
                conversations = conversations.value,
                spotifyItems = spotifyItems.value,
                pinterestBoards = pinterestBoards.value,
                pinterestPins = pinterestPins.value,
                quotes = quotes.value
            )

            // Persist user message immediately
            val userSave = repository.appendMessage(
                uid = currentUserId,
                conversationId = convId,
                role = "user",
                content = text,
                sequence = nextSeq,
                newTitleIfFirst = if (isFirstMessage) text.replace("\n", " ").take(48) else null
            )
            if (userSave.isFailure) {
                _chatState.update {
                    it.copy(error = userSave.exceptionOrNull()?.localizedMessage ?: "Failed to save message.")
                }
                return@launch
            }

            _chatState.value = ChatInteractionState(
                isSending = true,
                streamingReply = "",
                lastRetrievedChips = contextBundle.summaryChips,
                lastEvidenceSources = contextBundle.evidenceSources,
                lastRecalledThreads = contextBundle.recalledConversationTitles
            )

            try {
                val reply = aiService.streamChatReply(
                    recentMessages = currentMessages,
                    userMessage = text,
                    retrievedContext = contextBundle.promptContextBlock,
                    onDelta = { partial ->
                        _chatState.update { it.copy(streamingReply = partial) }
                    }
                )
                if (reply.isBlank()) {
                    _chatState.update {
                        it.copy(isSending = false, streamingReply = "", error = "Psyche AI returned an empty response.")
                    }
                    return@launch
                }

                repository.appendMessage(
                    uid = currentUserId,
                    conversationId = convId,
                    role = "assistant",
                    content = reply,
                    sequence = nextSeq + 1L,
                    evidenceSources = contextBundle.evidenceSources,
                    recalledMemoryIds = contextBundle.recalledMemoryIds,
                    recalledConversationTitles = contextBundle.recalledConversationTitles
                )

                // Extract durable owner-stated memories in background without blocking UX
                val candidates = aiService.extractMemoriesFromTurn(text, reply)
                var savedCount = 0
                val convTitle = conversations.value.firstOrNull { it.id == convId }?.title ?: "Psyche AI Thread"
                candidates.forEach { cand ->
                    val alreadySimilar = memories.value.any {
                        !it.superseded && it.statement.equals(cand.statement, ignoreCase = true)
                    }
                    if (!alreadySimilar) {
                        val added = repository.addMemory(
                            uid = currentUserId,
                            statement = cand.statement,
                            sourceType = cand.sourceType,
                            category = cand.category,
                            confidence = cand.confidence,
                            sourceDetail = "Conversation: $convTitle",
                            tags = cand.tags
                        )
                        if (added.isSuccess) savedCount++
                    }
                }

                _chatState.update {
                    it.copy(
                        isSending = false,
                        streamingReply = "",
                        newlySavedMemoriesCount = savedCount
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatState.update {
                    it.copy(isSending = false, streamingReply = "", error = "Psyche AI timed out. Please retry.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatState.update {
                    it.copy(isSending = false, streamingReply = "", error = e.localizedMessage ?: "Psyche AI call failed.")
                }
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameConversation(currentUserId, conversationId, newTitle)
        }
    }

    fun togglePinConversation(conversation: Conversation) {
        viewModelScope.launch {
            repository.togglePinConversation(currentUserId, conversation.id, !conversation.pinned)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            repository.deleteConversation(currentUserId, conversationId)
            _statusBanner.value = "Conversation deleted."
        }
    }

    fun deleteAllConversations() {
        viewModelScope.launch {
            _activeConversationId.value = null
            repository.deleteAllConversations(currentUserId)
            _statusBanner.value = "All conversation history cleared."
        }
    }

    suspend fun buildConversationExportText(conversation: Conversation): String {
        val msgs = repository.fetchMessagesForConversation(currentUserId, conversation.id)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return buildString {
            appendLine("# SONIC PSYCHE — Conversation Archive")
            appendLine("Title: ${conversation.title}")
            appendLine("Messages: ${msgs.size}")
            appendLine()
            msgs.forEach { m ->
                val ts = m.createdAt?.toDate()?.let { df.format(it) } ?: ""
                val speaker = if (m.role == "user") (currentProfile()?.username ?: "Owner") else "PSYCHE AI"
                appendLine("[$ts] $speaker:")
                appendLine(m.content)
                if (m.evidenceSources.isNotEmpty()) {
                    appendLine("Sources: ${m.evidenceSources.joinToString(", ")}")
                }
                appendLine()
            }
        }
    }

    // --- MEMORY CENTER ---

    fun addManualMemory(statement: String, sourceType: MemorySourceType, category: String, tagsCsv: String) {
        viewModelScope.launch {
            val tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val res = repository.addMemory(
                uid = currentUserId,
                statement = statement,
                sourceType = sourceType,
                category = category,
                confidence = if (sourceType == MemorySourceType.EXPLICIT_USER) "Explicit" else "Owner Logged",
                sourceDetail = "Memory Center Direct Entry",
                tags = tags
            )
            if (res.isSuccess) _statusBanner.value = "Memory stored."
            else _errorBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun correctMemory(
        memory: PsycheMemory,
        updatedStatement: String,
        updatedCategory: String,
        correctionNote: String,
        superseded: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateMemory(
                uid = currentUserId,
                memoryId = memory.id,
                statement = updatedStatement,
                category = updatedCategory,
                correctionNote = correctionNote,
                superseded = superseded
            )
            if (res.isSuccess) _statusBanner.value = "Memory updated with correction record."
            else _errorBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(currentUserId, memoryId)
        }
    }

    fun buildMemoryExportJson(): String {
        val root = JSONObject()
        val prof = currentProfile()
        root.put("application", "SONIC PSYCHE")
        root.put("username", prof?.username ?: "")
        root.put("archetype", prof?.archetypeName ?: "")
        val arr = JSONArray()
        memories.value.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("statement", m.statement)
                    put("sourceType", m.sourceType)
                    put("category", m.category)
                    put("confidence", m.confidence)
                    put("superseded", m.superseded)
                    put("sourceDetail", m.sourceDetail)
                    put("correctionNote", m.correctionNote)
                    put("tags", JSONArray(m.tags))
                    put("createdAt", m.createdAt?.toDate()?.toString() ?: "")
                }
            )
        }
        root.put("memories", arr)
        return root.toString(2)
    }

    // --- QUOTES COLLECTION ---

    fun saveQuote(
        existingId: String?,
        text: String,
        author: String,
        originType: String,
        originTitle: String,
        personalNote: String,
        category: String,
        favorite: Boolean,
        tagsCsv: String
    ) {
        viewModelScope.launch {
            val tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val res = repository.saveQuote(
                uid = currentUserId,
                existingId = existingId,
                text = text,
                author = author,
                originType = originType,
                originTitle = originTitle,
                personalNote = personalNote,
                category = category,
                favorite = favorite,
                tags = tags
            )
            if (res.isSuccess) _statusBanner.value = if (existingId == null) "Quote archived." else "Quote updated."
            else _errorBanner.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleQuoteFavorite(quote: SavedQuote) {
        viewModelScope.launch {
            repository.toggleQuoteFavorite(currentUserId, quote.id, !quote.favorite)
        }
    }

    fun deleteQuote(quoteId: String) {
        viewModelScope.launch {
            repository.deleteQuote(currentUserId, quoteId)
        }
    }

    // --- OBSESSION ENGINE ---

    fun generateObsessionDiscoveries(
        modeTitle: String,
        directive: String,
        matchedContextLabel: String = ""
    ) {
        if (_obsessionLoading.value) return
        viewModelScope.launch {
            _obsessionLoading.value = true
            try {
                val bundle = ContextRetrievalEngine.retrieve(
                    query = "$modeTitle $directive $matchedContextLabel music spotify pinterest quotes",
                    activeConversationId = "",
                    profile = currentProfile(),
                    memories = memories.value,
                    conversations = conversations.value,
                    spotifyItems = spotifyItems.value,
                    pinterestBoards = pinterestBoards.value,
                    pinterestPins = pinterestPins.value,
                    quotes = quotes.value
                )
                val existing = recommendations.value
                val excluded = existing.map { "${it.title} - ${it.artist}" }
                val liked = existing.filter {
                    it.feedback == RecommendationFeedback.LIKED.name || it.feedback == RecommendationFeedback.SAVED.name
                }.map { "${it.title} by ${it.artist} (${it.atmosphere})" }
                val disliked = existing.filter {
                    it.feedback == RecommendationFeedback.DISLIKED.name
                }.map { "${it.title} by ${it.artist}" }

                val drafts = aiService.generateObsessionRecommendations(
                    modeTitle = modeTitle,
                    userDirective = directive,
                    contextSummary = bundle.promptContextBlock,
                    excludedTitles = excluded,
                    likedExamples = liked,
                    dislikedExamples = disliked
                )
                val toSave = drafts.map { d ->
                    ObsessionRecommendation(
                        title = d.title,
                        artist = d.artist,
                        recType = d.recType,
                        promptMode = modeTitle,
                        rationale = d.rationale,
                        evidenceBasis = d.evidenceBasis,
                        feedback = RecommendationFeedback.NONE.name,
                        atmosphere = d.atmosphere,
                        matchedBoardOrQuote = matchedContextLabel
                    )
                }
                repository.saveRecommendations(currentUserId, modeTitle, matchedContextLabel, toSave)
                _statusBanner.value = "Obsession Engine generated ${toSave.size} discoveries."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Obsession Engine failed", e)
                _errorBanner.value = e.localizedMessage ?: "Obsession Engine request failed."
            } finally {
                _obsessionLoading.value = false
            }
        }
    }

    fun rateRecommendation(recId: String, feedback: RecommendationFeedback) {
        viewModelScope.launch {
            repository.updateRecommendationFeedback(currentUserId, recId, feedback)
        }
    }

    fun deleteRecommendation(recId: String) {
        viewModelScope.launch {
            repository.deleteRecommendation(currentUserId, recId)
        }
    }
}
