package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MemorySourceType(val label: String, val badge: String) {
    EXPLICIT_USER("Explicit Owner Statement", "OWNER"),
    SPOTIFY_EVIDENCE("Spotify Evidence", "SPOTIFY"),
    PINTEREST_EVIDENCE("Pinterest Evidence", "PINTEREST"),
    QUOTE_EVIDENCE("Saved Quote Evidence", "QUOTE"),
    AI_INTERPRETATION("AI Hypothesis / Interpretation", "AI HYPOTHESIS");

    companion object {
        fun fromRaw(raw: String): MemorySourceType =
            entries.firstOrNull { it.name == raw } ?: AI_INTERPRETATION
    }
}

enum class SpotifyItemType(val label: String) {
    ARTIST("Artist"),
    TRACK("Track"),
    ALBUM("Album"),
    PLAYLIST("Playlist"),
    STREAM_STAT("Streaming Record");

    companion object {
        fun fromRaw(raw: String): SpotifyItemType =
            entries.firstOrNull { it.name == raw } ?: TRACK
    }
}

enum class SpotifyDataSource(val label: String) {
    SPOTIFY_API("Spotify API"),
    EXTENDED_HISTORY("Extended Streaming History"),
    MANUAL("Owner Entry");

    companion object {
        fun fromRaw(raw: String): SpotifyDataSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class PinterestDataSource(val label: String) {
    PINTEREST_API("Pinterest API"),
    IMPORTED("Imported Archive"),
    MANUAL("Owner Entry");

    companion object {
        fun fromRaw(raw: String): PinterestDataSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class RecommendationFeedback(val label: String) {
    NONE("Unrated"),
    LIKED("Obsessed"),
    DISLIKED("Skip"),
    SAVED("Saved"),
    PLAYED("Played");

    companion object {
        fun fromRaw(raw: String): RecommendationFeedback =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val onboardingCompleted: Boolean = false,
    val spotifyConnected: Boolean = false,
    val spotifyDisplayName: String = "",
    val spotifyDataSource: String = "NONE",
    val spotifyLastSyncLabel: String = "",
    val pinterestConnected: Boolean = false,
    val pinterestDisplayName: String = "",
    val pinterestDataSource: String = "NONE",
    val pinterestLastSyncLabel: String = "",
    val archetypeName: String = "",
    val archetypeTagline: String = "",
    val archetypeProvisional: Boolean = true,
    val archetypeSummary: String = "",
    val archetypeMusicalIdentity: String = "",
    val archetypeVisualIdentity: String = "",
    val archetypeThemes: List<String> = emptyList(),
    val archetypeContradictions: List<String> = emptyList(),
    val archetypeEvidence: List<String> = emptyList(),
    val archetypeMissingDataNote: String = "",
    val soulMusicalGenres: List<String> = emptyList(),
    val soulEmotionalAtmosphere: String = "",
    val soulLyricalThemes: List<String> = emptyList(),
    val soulVisualAesthetics: List<String> = emptyList(),
    val soulColorPalette: List<String> = emptyList(),
    val soulVisualSubjects: List<String> = emptyList(),
    val soulOverlaps: String = "",
    val soulEvolutionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val title: String = "",
    val preview: String = "",
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    val topicTags: List<String> = emptyList(),
    val referencedSources: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val content: String = "",
    val sequence: Long = 0L,
    val evidenceSources: List<String> = emptyList(),
    val recalledMemoryIds: List<String> = emptyList(),
    val recalledConversationTitles: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PsycheMemory(
    @DocumentId val id: String = "",
    val statement: String = "",
    val sourceType: String = MemorySourceType.EXPLICIT_USER.name,
    val category: String = "Personal Identity",
    val confidence: String = "Explicit",
    val superseded: Boolean = false,
    val sourceDetail: String = "",
    val correctionNote: String = "",
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedQuote(
    @DocumentId val id: String = "",
    val text: String = "",
    val author: String = "",
    val originType: String = "OTHER",
    val originTitle: String = "",
    val personalNote: String = "",
    val category: String = "Reflection",
    val favorite: Boolean = false,
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpotifyItem(
    @DocumentId val id: String = "",
    val itemType: String = SpotifyItemType.TRACK.name,
    val name: String = "",
    val subtitle: String = "",
    val dataSource: String = SpotifyDataSource.MANUAL.name,
    val playCount: Long = 0L,
    val totalMsPlayed: Long = 0L,
    val spotifyId: String = "",
    val albumName: String = "",
    val genres: List<String> = emptyList(),
    val imageUrl: String = "",
    val periodLabel: String = "",
    val popularity: Long = 0L,
    val lastPlayedAtLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PinterestBoard(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val dataSource: String = PinterestDataSource.MANUAL.name,
    val pinCount: Long = 0L,
    val pinterestId: String = "",
    val coverImageUrl: String = "",
    val aestheticTags: List<String> = emptyList(),
    val dominantColors: List<String> = emptyList(),
    val aiAnalysis: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PinterestPin(
    @DocumentId val id: String = "",
    val boardId: String = "",
    val boardName: String = "",
    val title: String = "",
    val description: String = "",
    val dataSource: String = PinterestDataSource.MANUAL.name,
    val pinterestId: String = "",
    val imageUrl: String = "",
    val dominantColor: String = "",
    val subjects: List<String> = emptyList(),
    val aestheticCategory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ObsessionRecommendation(
    @DocumentId val id: String = "",
    val title: String = "",
    val artist: String = "",
    val recType: String = "SONG",
    val promptMode: String = "Emotional Atmosphere",
    val rationale: String = "",
    val evidenceBasis: List<String> = emptyList(),
    val feedback: String = RecommendationFeedback.NONE.name,
    val atmosphere: String = "",
    val matchedBoardOrQuote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RankedMetric(
    val name: String,
    val subtitle: String,
    val minutes: Double,
    val playCount: Long,
    val sourceLabel: String
)

data class PeriodStat(
    val periodLabel: String,
    val minutes: Double,
    val playCount: Long,
    val uniqueArtists: Int
)

data class ForensicsReport(
    val totalListeningMinutes: Double = 0.0,
    val totalTrackedPlays: Long = 0L,
    val uniqueArtistsCount: Int = 0,
    val uniqueTracksCount: Int = 0,
    val repeatBehaviorScore: Float = 0f,
    val artistLoyaltyScore: Float = 0f,
    val discoveryRateScore: Float = 0f,
    val topArtists: List<RankedMetric> = emptyList(),
    val topTracks: List<RankedMetric> = emptyList(),
    val topAlbums: List<RankedMetric> = emptyList(),
    val genreDistribution: List<Pair<String, Int>> = emptyList(),
    val periodTrends: List<PeriodStat> = emptyList(),
    val hasApiData: Boolean = false,
    val hasExtendedHistory: Boolean = false,
    val hasManualData: Boolean = false
)

data class RetrievedContextBundle(
    val promptContextBlock: String,
    val evidenceSources: List<String>,
    val recalledMemoryIds: List<String>,
    val recalledConversationTitles: List<String>,
    val summaryChips: List<String>
)

data class InitialAnalysisResult(
    val archetypeName: String,
    val archetypeTagline: String,
    val provisional: Boolean,
    val summary: String,
    val musicalIdentity: String,
    val visualIdentity: String,
    val recurringThemes: List<String>,
    val contradictions: List<String>,
    val evidencePoints: List<String>,
    val missingDataNote: String,
    val musicalGenres: List<String>,
    val emotionalAtmosphere: String,
    val lyricalThemes: List<String>,
    val visualAesthetics: List<String>,
    val colorPalette: List<String>,
    val visualSubjects: List<String>,
    val crossPlatformOverlaps: String,
    val evolutionNote: String,
    val initialMemories: List<ExtractedMemoryCandidate>
)

data class ExtractedMemoryCandidate(
    val statement: String,
    val sourceType: MemorySourceType,
    val category: String,
    val confidence: String,
    val tags: List<String>
)

data class GeneratedRecommendationDraft(
    val title: String,
    val artist: String,
    val recType: String,
    val rationale: String,
    val atmosphere: String,
    val evidenceBasis: List<String>
)
