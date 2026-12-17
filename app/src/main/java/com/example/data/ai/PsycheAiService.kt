package com.example.data.ai

import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.ExtractedMemoryCandidate
import com.example.data.model.GeneratedRecommendationDraft
import com.example.data.model.InitialAnalysisResult
import com.example.data.model.MemorySourceType
import com.example.data.model.PinterestBoard
import com.example.data.model.PinterestPin
import com.example.data.model.SavedQuote
import com.example.data.model.SpotifyItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "PsycheAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class BoardAnalysisResult(
    val analysis: String,
    val aestheticTags: List<String>,
    val dominantColors: List<String>
)

class PsycheAiService {

    private val chatSystemInstruction = content {
        text(
            """
            You are PSYCHE AI, the private personal research companion inside SONIC PSYCHE ("The Science of Your Sound").
            Your voice is editorial, emotionally intelligent, incisive, curious, warm, and grounded — like a musicologist and aesthetic archivist collaborating privately with one owner.

            NON-NEGOTIABLE EPISTEMIC RULES:
            1. NEVER invent memories, artists, listening stats, Pinterest boards, or past statements. If data is missing, state clearly what is missing.
            2. Distinguish strictly between:
               - Direct evidence (owner statements, Spotify records, Pinterest boards/pins, saved quotes)
               - Your interpretive hypotheses ("One pattern this suggests...", "A possible link...")
            3. NEVER turn musical or visual tastes into medical or psychological diagnoses.
            4. NEVER treat a saved quote as a literal statement of the owner's beliefs unless the owner explicitly stated that in a personal note or conversation.
            5. Reference the retrieved context naturally and cite which source (Spotify, Pinterest, Quotes, Memory, or Past Conversation) informed your observation.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }
    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    // --- Structured Schemas ---

    private val initialAnalysisSchema = Schema.obj(
        properties = mapOf(
            "archetypeName" to Schema.string("Original, poetic, non-generic Psyche Archetype name (2-5 words)"),
            "archetypeTagline" to Schema.string("Concise editorial subtitle explaining the archetype essence"),
            "summary" to Schema.string("What the archetype represents and its defining characteristics"),
            "musicalIdentity" to Schema.string("Evidence-backed musical identity analysis"),
            "visualIdentity" to Schema.string("Evidence-backed visual identity analysis"),
            "recurringThemes" to Schema.array(Schema.string(), "4-8 recurring emotional or creative themes"),
            "contradictions" to Schema.array(Schema.string(), "2-5 creative tensions or contrasts"),
            "evidencePoints" to Schema.array(Schema.string(), "4-8 concrete evidence items distinguishing facts from interpretation"),
            "missingDataNote" to Schema.string("Honest note describing any missing sources or limitations"),
            "musicalGenres" to Schema.array(Schema.string(), "Dominant genres found in evidence"),
            "emotionalAtmosphere" to Schema.string("Prevailing emotional atmosphere across sound and aesthetics"),
            "lyricalThemes" to Schema.array(Schema.string(), "Recurring lyrical/textual motifs"),
            "visualAesthetics" to Schema.array(Schema.string(), "Dominant visual aesthetics"),
            "colorPalette" to Schema.array(Schema.string(), "4-6 hex color codes like #100D16, #21192A, #D9B1F4"),
            "visualSubjects" to Schema.array(Schema.string(), "Recurring visual subjects or symbolism"),
            "crossPlatformOverlaps" to Schema.string("Connections between music, visual boards, and saved words"),
            "evolutionNote" to Schema.string("Note on evolving interests or baseline snapshot"),
            "initialMemories" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "statement" to Schema.string("Concise factual or interpretive memory statement"),
                        "sourceType" to Schema.enumeration(
                            listOf("EXPLICIT_USER", "SPOTIFY_EVIDENCE", "PINTEREST_EVIDENCE", "QUOTE_EVIDENCE", "AI_INTERPRETATION")
                        ),
                        "category" to Schema.string("Category e.g. Musical Identity, Visual Aesthetic, Cross-Platform Pattern"),
                        "confidence" to Schema.string("Evidence-Backed or Hypothesis"),
                        "tags" to Schema.array(Schema.string())
                    )
                ),
                "3 to 6 foundational memories derived strictly from provided evidence"
            )
        )
    )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val primaryAnalysisModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, initialAnalysisSchema, maxTokens = 8192)
    }
    private val fallbackAnalysisModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, initialAnalysisSchema, maxTokens = 8192)
    }

    private val memoryExtractSchema = Schema.obj(
        properties = mapOf(
            "memories" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "statement" to Schema.string("Clear, owner-verifiable memory statement"),
                        "sourceType" to Schema.enumeration(listOf("EXPLICIT_USER", "AI_INTERPRETATION")),
                        "category" to Schema.string("Short category"),
                        "confidence" to Schema.string("Explicit or Interpretation"),
                        "tags" to Schema.array(Schema.string())
                    )
                ),
                "0 to 2 durable personal facts or corrections explicitly shared by the owner in this turn. Empty array if nothing durable was shared."
            )
        )
    )

    private val primaryMemoryModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, memoryExtractSchema, maxTokens = 2048)
    }

    private val recommendationSchema = Schema.obj(
        properties = mapOf(
            "recommendations" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Song, album, or artist name"),
                        "artist" to Schema.string("Primary artist name"),
                        "recType" to Schema.enumeration(listOf("ARTIST", "SONG", "ALBUM")),
                        "rationale" to Schema.string("Specific explanation citing owner evidence and emotional/sonic links"),
                        "atmosphere" to Schema.string("2-4 word emotional atmosphere label"),
                        "evidenceBasis" to Schema.array(Schema.string(), "1-4 source labels such as Spotify, Pinterest, Quotes, Memory")
                    )
                ),
                "5 unique, tailored recommendations never repeating excluded items"
            )
        )
    )

    private val primaryRecModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, recommendationSchema, maxTokens = 8192)
    }
    private val fallbackRecModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, recommendationSchema, maxTokens = 8192)
    }

    private val boardAnalysisSchema = Schema.obj(
        properties = mapOf(
            "analysis" to Schema.string("Editorial visual identity and symbolism analysis of the board"),
            "aestheticTags" to Schema.array(Schema.string(), "3-8 aesthetic category labels"),
            "dominantColors" to Schema.array(Schema.string(), "3-6 hex color codes")
        )
    )

    private val primaryBoardModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, boardAnalysisSchema, maxTokens = 4096)
    }
    private val fallbackBoardModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, boardAnalysisSchema, maxTokens = 4096)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Multi-turn streaming Psyche AI response with structured context injection & failover.
     */
    suspend fun streamChatReply(
        recentMessages: List<ChatMessage>,
        userMessage: String,
        retrievedContext: String,
        onDelta: (String) -> Unit
    ): String {
        val history: List<Content> = recentMessages.takeLast(12).map { msg ->
            content(if (msg.role == "user") "user" else "model") {
                text(msg.content)
            }
        }

        val groundedPrompt = buildString {
            if (retrievedContext.isNotBlank()) {
                appendLine("=== RETRIEVED PERSONAL ECOSYSTEM CONTEXT ===")
                appendLine(retrievedContext)
                appendLine("=== END CONTEXT ===")
                appendLine()
            }
            appendLine("Owner message:")
            append(userMessage)
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(groundedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    /**
     * Lightweight structured memory extraction after a user turn (uses flash-lite directly for speed & free-tier efficiency).
     */
    suspend fun extractMemoriesFromTurn(
        userMessage: String,
        assistantReply: String
    ): List<ExtractedMemoryCandidate> {
        if (userMessage.length < 18) return emptyList()
        return try {
            val prompt = """
                Analyze this single exchange between the owner and Psyche AI.
                Extract ONLY durable personal facts, preferences, creative tastes, or explicit corrections stated by the owner.
                Do NOT invent facts. If the owner only asked a question without stating personal information, return an empty memories array.

                Owner said: "$userMessage"
                Psyche AI replied: "${assistantReply.take(500)}"
            """.trimIndent()

            val jsonStr = withTimeout(18_000L) {
                val buf = StringBuilder()
                primaryMemoryModel.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (jsonStr.isBlank()) return emptyList()
            val arr = JSONObject(jsonStr).optJSONArray("memories") ?: return emptyList()
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val stmt = o.optString("statement").trim()
                if (stmt.isBlank()) return@mapNotNull null
                ExtractedMemoryCandidate(
                    statement = stmt,
                    sourceType = MemorySourceType.fromRaw(o.optString("sourceType", "EXPLICIT_USER")),
                    category = o.optString("category", "Conversation Note"),
                    confidence = o.optString("confidence", "Explicit"),
                    tags = jsonArrayToList(o.optJSONArray("tags"))
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal memory extraction skipped: ${e.message}")
            emptyList()
        }
    }

    /**
     * Screen 5 Initial Cross-Platform Analysis & Personalized Psyche Archetype Generation.
     */
    suspend fun runInitialCrossPlatformAnalysis(
        username: String,
        spotifyItems: List<SpotifyItem>,
        pinterestBoards: List<PinterestBoard>,
        pinterestPins: List<PinterestPin>,
        quotes: List<SavedQuote>
    ): InitialAnalysisResult {
        val hasSpotify = spotifyItems.isNotEmpty()
        val hasPinterest = pinterestBoards.isNotEmpty() || pinterestPins.isNotEmpty()
        val isProvisional = !(hasSpotify && hasPinterest)

        val prompt = buildString {
            appendLine("You are generating the Initial Cross-Platform Analysis and unique Psyche Archetype for owner \"$username\" inside SONIC PSYCHE.")
            appendLine("CRITICAL RULES:")
            appendLine("- Never fabricate Spotify artists, tracks, or Pinterest boards not present below.")
            appendLine("- Distinguish concrete evidence from AI interpretation.")
            appendLine("- Do NOT claim patterns prove a medical or psychological diagnosis.")
            appendLine("- Provisional flag status: ${if (isProvisional) "PROVISIONAL (one or both platform datasets are currently incomplete — explain clearly what is missing in missingDataNote)" else "COMPLETE (both Spotify and Pinterest evidence available)"}.")
            appendLine()
            appendLine("=== SPOTIFY EVIDENCE (${spotifyItems.size} records) ===")
            if (spotifyItems.isEmpty()) {
                appendLine("(No Spotify listening data connected or imported yet.)")
            } else {
                spotifyItems.take(35).forEach { s ->
                    appendLine("- [${s.dataSource} | ${s.itemType}] ${s.name} — ${s.subtitle} | plays=${s.playCount}, min=${(s.totalMsPlayed / 60000L)}, genres=${s.genres.joinToString(", ")}")
                }
            }
            appendLine()
            appendLine("=== PINTEREST EVIDENCE (${pinterestBoards.size} boards, ${pinterestPins.size} pins) ===")
            if (pinterestBoards.isEmpty() && pinterestPins.isEmpty()) {
                appendLine("(No Pinterest boards or pins connected or imported yet.)")
            } else {
                pinterestBoards.take(15).forEach { b ->
                    appendLine("- [Board | ${b.dataSource}] ${b.name}: ${b.description} | tags=${b.aestheticTags.joinToString(", ")} | colors=${b.dominantColors.joinToString(", ")}")
                }
                pinterestPins.take(25).forEach { p ->
                    appendLine("- [Pin in ${p.boardName}] ${p.title}: ${p.description} | color=${p.dominantColor} | subjects=${p.subjects.joinToString(", ")}")
                }
            }
            if (quotes.isNotEmpty()) {
                appendLine()
                appendLine("=== SAVED QUOTES (${quotes.size}) ===")
                quotes.take(10).forEach { q ->
                    appendLine("- \"${q.text.take(180)}\" — ${q.author} (${q.originType})")
                }
            }
        }

        val jsonStr = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        require(jsonStr.isNotBlank()) { "Gemini returned an empty analysis response." }
        val json = JSONObject(jsonStr)

        val memoriesArr = json.optJSONArray("initialMemories") ?: JSONArray()
        val parsedMemories = (0 until memoriesArr.length()).mapNotNull { idx ->
            val m = memoriesArr.optJSONObject(idx) ?: return@mapNotNull null
            val stmt = m.optString("statement").trim()
            if (stmt.isBlank()) return@mapNotNull null
            ExtractedMemoryCandidate(
                statement = stmt,
                sourceType = MemorySourceType.fromRaw(m.optString("sourceType", "AI_INTERPRETATION")),
                category = m.optString("category", "Initial Synthesis"),
                confidence = m.optString("confidence", "Evidence-Backed"),
                tags = jsonArrayToList(m.optJSONArray("tags"))
            )
        }

        return InitialAnalysisResult(
            archetypeName = json.optString("archetypeName").ifBlank { "The Nocturnal Archivist" },
            archetypeTagline = json.optString("archetypeTagline").ifBlank { "Awaiting fuller sonic and visual resonance." },
            provisional = isProvisional,
            summary = json.optString("summary"),
            musicalIdentity = json.optString("musicalIdentity"),
            visualIdentity = json.optString("visualIdentity"),
            recurringThemes = jsonArrayToList(json.optJSONArray("recurringThemes")),
            contradictions = jsonArrayToList(json.optJSONArray("contradictions")),
            evidencePoints = jsonArrayToList(json.optJSONArray("evidencePoints")),
            missingDataNote = json.optString("missingDataNote").ifBlank {
                if (isProvisional) "Connect or import both Spotify and Pinterest archives to upgrade this provisional archetype to a full cross-platform synthesis."
                else ""
            },
            musicalGenres = jsonArrayToList(json.optJSONArray("musicalGenres")),
            emotionalAtmosphere = json.optString("emotionalAtmosphere"),
            lyricalThemes = jsonArrayToList(json.optJSONArray("lyricalThemes")),
            visualAesthetics = jsonArrayToList(json.optJSONArray("visualAesthetics")),
            colorPalette = jsonArrayToList(json.optJSONArray("colorPalette")).ifEmpty {
                listOf("#100D16", "#21192A", "#D9B1F4", "#D9A9C8")
            },
            visualSubjects = jsonArrayToList(json.optJSONArray("visualSubjects")),
            crossPlatformOverlaps = json.optString("crossPlatformOverlaps"),
            evolutionNote = json.optString("evolutionNote"),
            initialMemories = parsedMemories
        )
    }

    /**
     * Obsession Engine music recommendations tailored to all ecosystem sources & feedback history.
     */
    suspend fun generateObsessionRecommendations(
        modeTitle: String,
        userDirective: String,
        contextSummary: String,
        excludedTitles: List<String>,
        likedExamples: List<String>,
        dislikedExamples: List<String>
    ): List<GeneratedRecommendationDraft> {
        val prompt = buildString {
            appendLine("You are the OBSESSION ENGINE inside SONIC PSYCHE.")
            appendLine("Discovery Mode: $modeTitle")
            appendLine("Owner Request: $userDirective")
            appendLine()
            appendLine("=== ECOSYSTEM EVIDENCE ===")
            appendLine(contextSummary.ifBlank { "Limited data stored so far — state transparently that these are exploratory starting points aligned to the requested mood." })
            appendLine()
            if (likedExamples.isNotEmpty()) {
                appendLine("Previously LIKED/OBSESSED recommendations (lean toward this emotional DNA): ${likedExamples.joinToString("; ")}")
            }
            if (dislikedExamples.isNotEmpty()) {
                appendLine("Previously DISLIKED recommendations (avoid this direction): ${dislikedExamples.joinToString("; ")}")
            }
            if (excludedTitles.isNotEmpty()) {
                appendLine("NEVER recommend any of these already-recommended titles: ${excludedTitles.take(40).joinToString(", ")}")
            }
            appendLine("Return exactly 5 real, deeply resonant music recommendations with clear, specific rationales.")
        }

        val jsonStr = runWithFallback(primaryRecModel, fallbackRecModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        require(jsonStr.isNotBlank()) { "Obsession Engine returned an empty response." }
        val arr = JSONObject(jsonStr).optJSONArray("recommendations") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = o.optString("title").trim()
            val artist = o.optString("artist").trim()
            if (title.isBlank() || artist.isBlank()) return@mapNotNull null
            GeneratedRecommendationDraft(
                title = title,
                artist = artist,
                recType = o.optString("recType", "SONG"),
                rationale = o.optString("rationale"),
                atmosphere = o.optString("atmosphere"),
                evidenceBasis = jsonArrayToList(o.optJSONArray("evidenceBasis"))
            )
        }
    }

    /**
     * Individual Pinterest Board Visual Theme & Aesthetic Report.
     */
    suspend fun analyzePinterestBoard(
        board: PinterestBoard,
        pins: List<PinterestPin>
    ): BoardAnalysisResult {
        val prompt = buildString {
            appendLine("Analyze this Pinterest visual board for SONIC PSYCHE.")
            appendLine("Board Name: ${board.name}")
            appendLine("Board Description: ${board.description}")
            appendLine("Existing Tags: ${board.aestheticTags.joinToString(", ")}")
            appendLine("Pins (${pins.size}):")
            pins.take(25).forEach { p ->
                appendLine("- ${p.title} | ${p.description} | color=${p.dominantColor} | subjects=${p.subjects.joinToString(", ")}")
            }
            appendLine("Identify visual aesthetics, symbolism, recurring subjects, and color mood strictly from the provided board & pins.")
        }

        val jsonStr = runWithFallback(primaryBoardModel, fallbackBoardModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        require(jsonStr.isNotBlank()) { "Board analysis returned empty output." }
        val json = JSONObject(jsonStr)
        return BoardAnalysisResult(
            analysis = json.optString("analysis"),
            aestheticTags = jsonArrayToList(json.optJSONArray("aestheticTags")),
            dominantColors = jsonArrayToList(json.optJSONArray("dominantColors"))
        )
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
    }
}
