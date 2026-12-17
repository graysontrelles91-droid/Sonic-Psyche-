package com.example.data.ai

import com.example.data.model.Conversation
import com.example.data.model.MemorySourceType
import com.example.data.model.PinterestBoard
import com.example.data.model.PinterestPin
import com.example.data.model.PsycheMemory
import com.example.data.model.RetrievedContextBundle
import com.example.data.model.SavedQuote
import com.example.data.model.SpotifyItem
import com.example.data.model.SpotifyItemType
import com.example.data.model.UserProfile

/**
 * Structured, token-efficient context retriever.
 * Ranks and selects ONLY relevant memories, past conversation snippets, Spotify items,
 * Pinterest boards/pins, and quotes rather than dumping the entire database to Gemini.
 */
object ContextRetrievalEngine {

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "what", "about", "have", "from",
        "your", "into", "over", "does", "been", "they", "them", "when", "where", "which",
        "would", "could", "should", "there", "their", "just", "like", "more", "some", "tell"
    )

    fun retrieve(
        query: String,
        activeConversationId: String,
        profile: UserProfile?,
        memories: List<PsycheMemory>,
        conversations: List<Conversation>,
        spotifyItems: List<SpotifyItem>,
        pinterestBoards: List<PinterestBoard>,
        pinterestPins: List<PinterestPin>,
        quotes: List<SavedQuote>
    ): RetrievedContextBundle {
        val tokens = tokenize(query)
        val lowerQuery = query.lowercase()

        val wantsMusic = tokens.any { it in setOf("music", "song", "songs", "artist", "artists", "spotify", "album", "albums", "genre", "listen", "listening", "sound", "track", "tracks", "sonic") }
        val wantsVisual = tokens.any { it in setOf("pinterest", "board", "boards", "pin", "pins", "visual", "aesthetic", "aesthetics", "color", "colors", "style", "fashion", "interior", "art", "image") }
        val wantsQuotes = tokens.any { it in setOf("quote", "quotes", "words", "book", "lyrics", "lyric", "writing", "saved") }
        val wantsHistory = tokens.any { it in setOf("remember", "told", "before", "earlier", "past", "changed", "evolved", "learned", "discovered", "pattern", "patterns", "compare", "everything") }

        val evidenceSources = mutableSetOf<String>()
        val recalledMemoryIds = mutableListOf<String>()
        val recalledConvTitles = mutableListOf<String>()
        val summaryChips = mutableListOf<String>()
        val sb = StringBuilder()

        // 1. Owner Workspace Identity & Archetype (always compact)
        if (profile != null) {
            sb.appendLine("### OWNER WORKSPACE")
            sb.appendLine("Username: ${profile.username.ifBlank { "Owner" }}")
            if (profile.archetypeName.isNotBlank()) {
                val status = if (profile.archetypeProvisional) "Provisional" else "Verified Cross-Platform"
                sb.appendLine("Psyche Archetype ($status): ${profile.archetypeName} — ${profile.archetypeTagline}")
                if (profile.archetypeThemes.isNotEmpty()) {
                    sb.appendLine("Recurring Themes: ${profile.archetypeThemes.joinToString(", ")}")
                }
                if (profile.soulOverlaps.isNotBlank()) {
                    sb.appendLine("Cross-Platform Overlaps: ${profile.soulOverlaps.take(320)}")
                }
            }
            sb.appendLine("Connected Sources -> Spotify: ${profile.spotifyDataSource} (${spotifyItems.size} records), Pinterest: ${profile.pinterestDataSource} (${pinterestBoards.size} boards / ${pinterestPins.size} pins), Quotes: ${quotes.size}")
            sb.appendLine()
        }

        // 2. Relevant Persistent Memories (top 10 active, plus recent explicit corrections)
        val activeMemories = memories.filter { !it.superseded }
        val rankedMemories = activeMemories
            .map { mem ->
                val text = "${mem.statement} ${mem.category} ${mem.tags.joinToString(" ")} ${mem.correctionNote}".lowercase()
                var score = scoreText(text, tokens)
                if (mem.sourceType == MemorySourceType.EXPLICIT_USER.name) score += 2
                if (mem.correctionNote.isNotBlank()) score += 2
                if (wantsHistory) score += 1
                mem to score
            }
            .sortedWith(compareByDescending<Pair<PsycheMemory, Int>> { it.second }.thenByDescending { it.first.updatedAt?.seconds ?: 0L })
            .take(10)
            .map { it.first }

        if (rankedMemories.isNotEmpty()) {
            sb.appendLine("### RETRIEVED PERSONAL MEMORIES (Strictly cite provenance; never fabricate)")
            rankedMemories.forEach { m ->
                val srcLabel = MemorySourceType.fromRaw(m.sourceType).badge
                val corr = if (m.correctionNote.isNotBlank()) " [Owner Correction: ${m.correctionNote}]" else ""
                sb.appendLine("- [$srcLabel | ${m.category}] ${m.statement}$corr")
                recalledMemoryIds.add(m.id)
                evidenceSources.add(m.sourceType)
            }
            summaryChips.add("${rankedMemories.size} Memories")
            sb.appendLine()
        }

        // 3. Cross-Conversation Recall (top 4 relevant OTHER conversations)
        val otherConvs = conversations
            .filter { it.id != activeConversationId && it.preview.isNotBlank() }
            .map { conv ->
                val text = "${conv.title} ${conv.preview} ${conv.topicTags.joinToString(" ")}".lowercase()
                conv to (scoreText(text, tokens) + if (wantsHistory) 2 else 0)
            }
            .filter { it.second > 0 || wantsHistory }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.first }

        if (otherConvs.isNotEmpty()) {
            sb.appendLine("### RECALLED PRIOR CONVERSATIONS")
            otherConvs.forEach { c ->
                sb.appendLine("- \"${c.title}\": ${c.preview.take(220)}")
                recalledConvTitles.add(c.title)
            }
            summaryChips.add("${otherConvs.size} Past Threads")
            sb.appendLine()
        }

        // 4. Relevant Spotify Evidence (always include compact top summary if music/general/compare, or keyword match)
        val rankedSpotify = spotifyItems
            .map { item ->
                val text = "${item.name} ${item.subtitle} ${item.albumName} ${item.genres.joinToString(" ")}".lowercase()
                var score = scoreText(text, tokens)
                if (wantsMusic || wantsHistory || lowerQuery.contains("compare")) score += 2
                if (item.itemType == SpotifyItemType.ARTIST.name || item.itemType == SpotifyItemType.TRACK.name) score += 1
                item to score
            }
            .filter { it.second > 1 || spotifyItems.size <= 12 }
            .sortedWith(compareByDescending<Pair<SpotifyItem, Int>> { it.second }.thenByDescending { it.first.playCount })
            .take(12)
            .map { it.first }

        if (rankedSpotify.isNotEmpty()) {
            sb.appendLine("### RETRIEVED SPOTIFY EVIDENCE")
            rankedSpotify.forEach { s ->
                val mins = if (s.totalMsPlayed > 0L) " (${(s.totalMsPlayed / 60_000.0).toInt()} min)" else ""
                val genres = if (s.genres.isNotEmpty()) " [genres: ${s.genres.take(3).joinToString(", ")}]" else ""
                sb.appendLine("- [${s.dataSource} | ${s.itemType}] ${s.name} — ${s.subtitle}$mins, plays=${s.playCount}$genres")
            }
            evidenceSources.add(MemorySourceType.SPOTIFY_EVIDENCE.name)
            summaryChips.add("${rankedSpotify.size} Spotify")
            sb.appendLine()
        }

        // 5. Relevant Pinterest Visual Evidence
        val rankedBoards = pinterestBoards
            .map { b ->
                val text = "${b.name} ${b.description} ${b.aestheticTags.joinToString(" ")} ${b.aiAnalysis}".lowercase()
                b to (scoreText(text, tokens) + if (wantsVisual || wantsHistory || lowerQuery.contains("compare")) 2 else 0)
            }
            .sortedByDescending { it.second }
            .take(6)
            .map { it.first }

        val rankedPins = pinterestPins
            .map { p ->
                val text = "${p.title} ${p.description} ${p.boardName} ${p.aestheticCategory} ${p.subjects.joinToString(" ")}".lowercase()
                p to (scoreText(text, tokens) + if (wantsVisual || wantsHistory) 1 else 0)
            }
            .sortedByDescending { it.second }
            .take(8)
            .map { it.first }

        if (rankedBoards.isNotEmpty() || rankedPins.isNotEmpty()) {
            sb.appendLine("### RETRIEVED PINTEREST VISUAL EVIDENCE")
            rankedBoards.forEach { b ->
                val tags = if (b.aestheticTags.isNotEmpty()) " tags=[${b.aestheticTags.joinToString(", ")}]" else ""
                val colors = if (b.dominantColors.isNotEmpty()) " colors=[${b.dominantColors.joinToString(", ")}]" else ""
                sb.appendLine("- [Board | ${b.dataSource}] \"${b.name}\" (${b.pinCount} pins): ${b.description.take(160)}$tags$colors")
            }
            rankedPins.forEach { p ->
                sb.appendLine("- [Pin in ${p.boardName}] ${p.title}: ${p.description.take(120)} (color=${p.dominantColor}, subjects=${p.subjects.joinToString(", ")})")
            }
            evidenceSources.add(MemorySourceType.PINTEREST_EVIDENCE.name)
            summaryChips.add("${rankedBoards.size} Boards")
            sb.appendLine()
        }

        // 6. Relevant Saved Quotes (remember: never treat saved quote as literal owner belief!)
        val rankedQuotes = quotes
            .map { q ->
                val text = "${q.text} ${q.author} ${q.originTitle} ${q.category} ${q.personalNote} ${q.tags.joinToString(" ")}".lowercase()
                q to (scoreText(text, tokens) + if (wantsQuotes || wantsHistory) 2 else 0 + if (q.favorite) 1 else 0)
            }
            .filter { it.second > 0 || quotes.size <= 5 }
            .sortedByDescending { it.second }
            .take(6)
            .map { it.first }

        if (rankedQuotes.isNotEmpty()) {
            sb.appendLine("### RETRIEVED SAVED QUOTES (Treat as resonant literature/lyrics, NOT automatically literal beliefs)")
            rankedQuotes.forEach { q ->
                val note = if (q.personalNote.isNotBlank()) " | Owner note: ${q.personalNote.take(120)}" else ""
                sb.appendLine("- \"${q.text.take(220)}\" — ${q.author} (${q.originType}: ${q.originTitle})$note")
            }
            evidenceSources.add(MemorySourceType.QUOTE_EVIDENCE.name)
            summaryChips.add("${rankedQuotes.size} Quotes")
            sb.appendLine()
        }

        return RetrievedContextBundle(
            promptContextBlock = sb.toString().trim(),
            evidenceSources = evidenceSources.toList(),
            recalledMemoryIds = recalledMemoryIds,
            recalledConversationTitles = recalledConvTitles,
            summaryChips = summaryChips
        )
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9']+"))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()

    private fun scoreText(haystackLower: String, tokens: Set<String>): Int {
        var score = 0
        for (token in tokens) {
            if (haystackLower.contains(token)) score += 3
        }
        return score
    }
}
