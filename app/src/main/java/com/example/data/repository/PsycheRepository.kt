package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.InitialAnalysisResult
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
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PsycheRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Owner must be signed in with Google before accessing Firestore.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Authenticated user mismatch; refusing cross-user access.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        uid: String,
        subcollection: String,
        queryBuilder: (Query) -> Query = { it },
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = flow {
        val activeUid = requireUserId(uid)
        val path = "users/$activeUid/$subcollection"
        val query = queryBuilder(userDoc(activeUid).collection(subcollection))
        emitAll(
            query.snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull(mapper) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId(uid)
        val path = "users/$activeUid"
        emitAll(
            userDoc(activeUid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        observeSubcollection(uid, "conversations") { doc ->
            doc.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedWith(
                compareByDescending<Conversation> { it.pinned }
                    .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            )
        }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val activeUid = requireUserId(uid)
        require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
        val path = "users/$activeUid/conversations/$conversationId/messages"
        emitAll(
            userDoc(activeUid).collection("conversations").document(conversationId)
                .collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sequence }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(uid: String): Flow<List<PsycheMemory>> =
        observeSubcollection(uid, "memories") { doc ->
            doc.toObject(PsycheMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeQuotes(uid: String): Flow<List<SavedQuote>> =
        observeSubcollection(uid, "quotes") { doc ->
            doc.toObject(SavedQuote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeSpotifyItems(uid: String): Flow<List<SpotifyItem>> =
        observeSubcollection(uid, "spotify_items") { doc ->
            doc.toObject(SpotifyItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedByDescending { it.playCount * 1_000_000L + it.totalMsPlayed }
        }

    fun observePinterestBoards(uid: String): Flow<List<PinterestBoard>> =
        observeSubcollection(uid, "pinterest_boards") { doc ->
            doc.toObject(PinterestBoard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observePinterestPins(uid: String): Flow<List<PinterestPin>> =
        observeSubcollection(uid, "pinterest_pins") { doc ->
            doc.toObject(PinterestPin::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeRecommendations(uid: String): Flow<List<ObsessionRecommendation>> =
        observeSubcollection(uid, "recommendations") { doc ->
            doc.toObject(ObsessionRecommendation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.map { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    // --- USER PROFILE & ONBOARDING ---

    suspend fun createOrUpdateUsername(uid: String, rawUsername: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId(uid)
            val clean = rawUsername.trim().take(40)
            require(clean.isNotEmpty()) { "Username cannot be blank." }
            val ref = userDoc(activeUid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "username" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to activeUid,
                        "username" to clean,
                        "onboardingCompleted" to false,
                        "spotifyConnected" to false,
                        "spotifyDataSource" to "NONE",
                        "pinterestConnected" to false,
                        "pinterestDataSource" to "NONE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateIntegrationStatus(
        uid: String,
        spotifyConnected: Boolean? = null,
        spotifyDisplayName: String? = null,
        spotifyDataSource: String? = null,
        spotifyLastSyncLabel: String? = null,
        pinterestConnected: Boolean? = null,
        pinterestDisplayName: String? = null,
        pinterestDataSource: String? = null,
        pinterestLastSyncLabel: String? = null
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId(uid)
            val ref = userDoc(activeUid)
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            spotifyConnected?.let { updates["spotifyConnected"] = it }
            spotifyDisplayName?.let { updates["spotifyDisplayName"] = it.take(100) }
            spotifyDataSource?.let { updates["spotifyDataSource"] = it }
            spotifyLastSyncLabel?.let { updates["spotifyLastSyncLabel"] = it.take(60) }
            pinterestConnected?.let { updates["pinterestConnected"] = it }
            pinterestDisplayName?.let { updates["pinterestDisplayName"] = it.take(100) }
            pinterestDataSource?.let { updates["pinterestDataSource"] = it }
            pinterestLastSyncLabel?.let { updates["pinterestLastSyncLabel"] = it.take(60) }

            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(updates).await()
            } else {
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to activeUid,
                    "username" to "Owner",
                    "onboardingCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                createPayload.putAll(updates)
                ref.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInitialAnalysisAndCompleteOnboarding(
        uid: String,
        analysis: InitialAnalysisResult
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId(uid)
            val ref = userDoc(activeUid)
            val updates = mapOf(
                "onboardingCompleted" to true,
                "archetypeName" to analysis.archetypeName.take(120),
                "archetypeTagline" to analysis.archetypeTagline.take(280),
                "archetypeProvisional" to analysis.provisional,
                "archetypeSummary" to analysis.summary.take(3000),
                "archetypeMusicalIdentity" to analysis.musicalIdentity.take(2000),
                "archetypeVisualIdentity" to analysis.visualIdentity.take(2000),
                "archetypeThemes" to analysis.recurringThemes.take(20).map { it.take(120) },
                "archetypeContradictions" to analysis.contradictions.take(12).map { it.take(200) },
                "archetypeEvidence" to analysis.evidencePoints.take(20).map { it.take(250) },
                "archetypeMissingDataNote" to analysis.missingDataNote.take(1000),
                "soulMusicalGenres" to analysis.musicalGenres.take(20).map { it.take(80) },
                "soulEmotionalAtmosphere" to analysis.emotionalAtmosphere.take(1500),
                "soulLyricalThemes" to analysis.lyricalThemes.take(15).map { it.take(120) },
                "soulVisualAesthetics" to analysis.visualAesthetics.take(20).map { it.take(100) },
                "soulColorPalette" to analysis.colorPalette.take(12).map { it.take(30) },
                "soulVisualSubjects" to analysis.visualSubjects.take(20).map { it.take(100) },
                "soulOverlaps" to analysis.crossPlatformOverlaps.take(2000),
                "soulEvolutionNote" to analysis.evolutionNote.take(1500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(updates).await()
            } else {
                val full = mutableMapOf<String, Any>(
                    "userId" to activeUid,
                    "username" to "Owner",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                full.putAll(updates)
                ref.set(full).await()
            }

            // Persist initial memories extracted from analysis evidence
            val batch = db.batch()
            analysis.initialMemories.take(10).forEach { mem ->
                val memRef = userDoc(activeUid).collection("memories").document()
                val payload = mapOf(
                    "statement" to mem.statement.trim().take(1500),
                    "sourceType" to mem.sourceType.name,
                    "category" to mem.category.trim().ifBlank { "Initial Synthesis" }.take(60),
                    "confidence" to mem.confidence.trim().ifBlank { "Initial Analysis" }.take(30),
                    "superseded" to false,
                    "sourceDetail" to "Initial Cross-Platform Synthesis",
                    "tags" to mem.tags.take(12).map { it.take(40) },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(memRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateArchetypeManual(
        uid: String,
        name: String,
        tagline: String,
        summary: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).update(
                mapOf(
                    "archetypeName" to name.trim().take(120),
                    "archetypeTagline" to tagline.trim().take(280),
                    "archetypeSummary" to summary.trim().take(3000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---

    suspend fun createConversation(uid: String, title: String): Result<String> {
        val path = "users/$uid/conversations"
        return try {
            val activeUid = requireUserId(uid)
            val cleanTitle = title.trim().ifBlank { "New Inquiry" }.take(160)
            val docRef = userDoc(activeUid).collection("conversations").document()
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "preview" to "",
                    "messageCount" to 0L,
                    "pinned" to false,
                    "topicTags" to emptyList<String>(),
                    "referencedSources" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        uid: String,
        conversationId: String,
        role: String,
        content: String,
        sequence: Long,
        evidenceSources: List<String> = emptyList(),
        recalledMemoryIds: List<String> = emptyList(),
        recalledConversationTitles: List<String> = emptyList(),
        newTitleIfFirst: String? = null
    ): Result<String> {
        val path = "users/$uid/conversations/$conversationId/messages"
        return try {
            val activeUid = requireUserId(uid)
            val cleanContent = content.trim().take(20000)
            require(cleanContent.isNotEmpty()) { "Message content cannot be blank." }
            val convRef = userDoc(activeUid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "role" to role,
                    "content" to cleanContent,
                    "sequence" to sequence,
                    "evidenceSources" to evidenceSources.take(15),
                    "recalledMemoryIds" to recalledMemoryIds.take(20),
                    "recalledConversationTitles" to recalledConversationTitles.take(10),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val convUpdates = mutableMapOf<String, Any>(
                "preview" to cleanContent.replace("\n", " ").take(240),
                "messageCount" to (sequence + 1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!newTitleIfFirst.isNullOrBlank()) {
                convUpdates["title"] = newTitleIfFirst.trim().take(160)
            }
            if (evidenceSources.isNotEmpty()) {
                convUpdates["referencedSources"] = evidenceSources.distinct().take(10)
            }
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(uid: String, conversationId: String, title: String): Result<Unit> {
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val activeUid = requireUserId(uid)
            val clean = title.trim().take(160)
            require(clean.isNotEmpty()) { "Title cannot be blank." }
            userDoc(activeUid).collection("conversations").document(conversationId).update(
                mapOf("title" to clean, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinConversation(uid: String, conversationId: String, pinned: Boolean): Result<Unit> {
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("conversations").document(conversationId).update(
                mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(uid: String, conversationId: String): Result<Unit> {
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val activeUid = requireUserId(uid)
            val convRef = userDoc(activeUid).collection("conversations").document(conversationId)
            val msgs = convRef.collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMessagesForConversation(uid: String, conversationId: String): List<ChatMessage> {
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("conversations").document(conversationId)
                .collection("messages").get().await()
                .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.sequence }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/conversations/$conversationId/messages")
            emptyList()
        }
    }

    suspend fun deleteAllConversations(uid: String): Result<Unit> {
        val path = "users/$uid/conversations"
        return try {
            val activeUid = requireUserId(uid)
            val convs = userDoc(activeUid).collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                val batch = db.batch()
                msgs.documents.forEach { batch.delete(it.reference) }
                batch.delete(conv.reference)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MEMORIES ---

    suspend fun addMemory(
        uid: String,
        statement: String,
        sourceType: MemorySourceType,
        category: String,
        confidence: String = "Explicit",
        sourceDetail: String = "",
        tags: List<String> = emptyList()
    ): Result<String> {
        val path = "users/$uid/memories"
        return try {
            val activeUid = requireUserId(uid)
            val clean = statement.trim().take(1500)
            require(clean.isNotEmpty()) { "Memory statement cannot be blank." }
            val ref = userDoc(activeUid).collection("memories").document()
            val payload = mapOf(
                "statement" to clean,
                "sourceType" to sourceType.name,
                "category" to category.trim().ifBlank { "Personal Identity" }.take(60),
                "confidence" to confidence.trim().ifBlank { "Explicit" }.take(30),
                "superseded" to false,
                "sourceDetail" to sourceDetail.trim().take(300),
                "tags" to tags.take(12).map { it.trim().take(40) }.filter { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        uid: String,
        memoryId: String,
        statement: String,
        category: String,
        correctionNote: String,
        superseded: Boolean
    ): Result<Unit> {
        val path = "users/$uid/memories/$memoryId"
        return try {
            val activeUid = requireUserId(uid)
            val clean = statement.trim().take(1500)
            require(clean.isNotEmpty()) { "Memory statement cannot be blank." }
            userDoc(activeUid).collection("memories").document(memoryId).update(
                mapOf(
                    "statement" to clean,
                    "category" to category.trim().ifBlank { "Personal Identity" }.take(60),
                    "correctionNote" to correctionNote.trim().take(1000),
                    "superseded" to superseded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(uid: String, memoryId: String): Result<Unit> {
        val path = "users/$uid/memories/$memoryId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- QUOTES ---

    suspend fun saveQuote(
        uid: String,
        existingId: String?,
        text: String,
        author: String,
        originType: String,
        originTitle: String,
        personalNote: String,
        category: String,
        favorite: Boolean,
        tags: List<String>
    ): Result<Unit> {
        val path = "users/$uid/quotes"
        return try {
            val activeUid = requireUserId(uid)
            val cleanText = text.trim().take(2500)
            val cleanAuthor = author.trim().ifBlank { "Unknown" }.take(160)
            require(cleanText.isNotEmpty()) { "Quote text cannot be empty." }
            val cleanTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12)
            val col = userDoc(activeUid).collection("quotes")
            if (existingId.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "text" to cleanText,
                        "author" to cleanAuthor,
                        "originType" to originType.ifBlank { "OTHER" }.take(40),
                        "originTitle" to originTitle.trim().take(200),
                        "personalNote" to personalNote.trim().take(1500),
                        "category" to category.trim().ifBlank { "Reflection" }.take(60),
                        "favorite" to favorite,
                        "tags" to cleanTags,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(existingId).update(
                    mapOf(
                        "text" to cleanText,
                        "author" to cleanAuthor,
                        "originType" to originType.ifBlank { "OTHER" }.take(40),
                        "originTitle" to originTitle.trim().take(200),
                        "personalNote" to personalNote.trim().take(1500),
                        "category" to category.trim().ifBlank { "Reflection" }.take(60),
                        "favorite" to favorite,
                        "tags" to cleanTags,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleQuoteFavorite(uid: String, quoteId: String, favorite: Boolean): Result<Unit> {
        val path = "users/$uid/quotes/$quoteId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("quotes").document(quoteId).update(
                mapOf("favorite" to favorite, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuote(uid: String, quoteId: String): Result<Unit> {
        val path = "users/$uid/quotes/$quoteId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("quotes").document(quoteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SPOTIFY ITEMS ---

    suspend fun saveSpotifyItemsBatch(uid: String, items: List<SpotifyItem>): Result<Int> {
        val path = "users/$uid/spotify_items"
        return try {
            val activeUid = requireUserId(uid)
            val col = userDoc(activeUid).collection("spotify_items")
            var written = 0
            items.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val ref = col.document()
                    val payload = mapOf(
                        "itemType" to SpotifyItemType.fromRaw(item.itemType).name,
                        "name" to item.name.trim().ifBlank { "Untitled" }.take(250),
                        "subtitle" to item.subtitle.trim().take(250),
                        "dataSource" to SpotifyDataSource.fromRaw(item.dataSource).name,
                        "playCount" to item.playCount.coerceAtLeast(0L),
                        "totalMsPlayed" to item.totalMsPlayed.coerceAtLeast(0L),
                        "spotifyId" to item.spotifyId.take(120),
                        "albumName" to item.albumName.take(250),
                        "genres" to item.genres.take(15).map { it.take(50) },
                        "imageUrl" to item.imageUrl.take(600),
                        "periodLabel" to item.periodLabel.take(60),
                        "popularity" to item.popularity.coerceIn(0L, 100L),
                        "lastPlayedAtLabel" to item.lastPlayedAtLabel.take(60),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(ref, payload)
                    written++
                }
                batch.commit().await()
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSpotifyItem(uid: String, itemId: String): Result<Unit> {
        val path = "users/$uid/spotify_items/$itemId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("spotify_items").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSpotifyDataBySource(uid: String, source: SpotifyDataSource? = null): Result<Unit> {
        val path = "users/$uid/spotify_items"
        return try {
            val activeUid = requireUserId(uid)
            val snap = userDoc(activeUid).collection("spotify_items").get().await()
            val toDelete = if (source == null) {
                snap.documents
            } else {
                snap.documents.filter { it.getString("dataSource") == source.name }
            }
            toDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PINTEREST BOARDS & PINS ---

    suspend fun createPinterestBoard(
        uid: String,
        name: String,
        description: String,
        dataSource: PinterestDataSource,
        aestheticTags: List<String> = emptyList(),
        dominantColors: List<String> = emptyList(),
        coverImageUrl: String = "",
        pinterestId: String = "",
        pinCount: Long = 0L
    ): Result<String> {
        val path = "users/$uid/pinterest_boards"
        return try {
            val activeUid = requireUserId(uid)
            val cleanName = name.trim().take(200)
            require(cleanName.isNotEmpty()) { "Board name cannot be blank." }
            val ref = userDoc(activeUid).collection("pinterest_boards").document()
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(1000),
                    "dataSource" to dataSource.name,
                    "pinCount" to pinCount.coerceAtLeast(0L),
                    "pinterestId" to pinterestId.take(120),
                    "coverImageUrl" to coverImageUrl.take(600),
                    "aestheticTags" to aestheticTags.take(15).map { it.trim().take(50) }.filter { it.isNotEmpty() },
                    "dominantColors" to dominantColors.take(10).map { it.trim().take(20) }.filter { it.isNotEmpty() },
                    "aiAnalysis" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBoardAnalysis(
        uid: String,
        boardId: String,
        aiAnalysis: String,
        aestheticTags: List<String>,
        dominantColors: List<String>
    ): Result<Unit> {
        val path = "users/$uid/pinterest_boards/$boardId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("pinterest_boards").document(boardId).update(
                mapOf(
                    "aiAnalysis" to aiAnalysis.trim().take(2000),
                    "aestheticTags" to aestheticTags.take(15).map { it.take(50) },
                    "dominantColors" to dominantColors.take(10).map { it.take(20) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPinterestPin(
        uid: String,
        boardId: String,
        boardName: String,
        title: String,
        description: String,
        dataSource: PinterestDataSource,
        imageUrl: String = "",
        dominantColor: String = "#21192A",
        subjects: List<String> = emptyList(),
        aestheticCategory: String = "",
        pinterestId: String = ""
    ): Result<String> {
        val path = "users/$uid/pinterest_pins"
        return try {
            val activeUid = requireUserId(uid)
            val cleanTitle = title.trim().ifBlank { "Untitled Pin" }.take(250)
            val ref = userDoc(activeUid).collection("pinterest_pins").document()
            val boardRef = userDoc(activeUid).collection("pinterest_boards").document(boardId)
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "boardId" to boardId.take(128),
                    "boardName" to boardName.trim().take(200),
                    "title" to cleanTitle,
                    "description" to description.trim().take(1500),
                    "dataSource" to dataSource.name,
                    "pinterestId" to pinterestId.take(120),
                    "imageUrl" to imageUrl.take(600),
                    "dominantColor" to dominantColor.take(20),
                    "subjects" to subjects.take(12).map { it.trim().take(50) }.filter { it.isNotEmpty() },
                    "aestheticCategory" to aestheticCategory.trim().take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                boardRef,
                mapOf(
                    "pinCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePinterestBoard(uid: String, boardId: String): Result<Unit> {
        val path = "users/$uid/pinterest_boards/$boardId"
        return try {
            val activeUid = requireUserId(uid)
            val pinsSnap = userDoc(activeUid).collection("pinterest_pins").get().await()
            val batch = db.batch()
            pinsSnap.documents.filter { it.getString("boardId") == boardId }.forEach {
                batch.delete(it.reference)
            }
            batch.delete(userDoc(activeUid).collection("pinterest_boards").document(boardId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePinterestPin(uid: String, pinId: String): Result<Unit> {
        val path = "users/$uid/pinterest_pins/$pinId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("pinterest_pins").document(pinId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- OBSESSION ENGINE RECOMMENDATIONS ---

    suspend fun saveRecommendations(
        uid: String,
        promptMode: String,
        matchedBoardOrQuote: String,
        recs: List<ObsessionRecommendation>
    ): Result<Unit> {
        val path = "users/$uid/recommendations"
        return try {
            val activeUid = requireUserId(uid)
            val col = userDoc(activeUid).collection("recommendations")
            val batch = db.batch()
            recs.take(10).forEach { rec ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "title" to rec.title.trim().ifBlank { "Untitled" }.take(200),
                        "artist" to rec.artist.trim().ifBlank { "Unknown" }.take(200),
                        "recType" to (if (rec.recType in listOf("ARTIST", "SONG", "ALBUM")) rec.recType else "SONG"),
                        "promptMode" to promptMode.trim().take(80),
                        "rationale" to rec.rationale.trim().ifBlank { "Matched to your sonic profile." }.take(2000),
                        "evidenceBasis" to rec.evidenceBasis.take(10).map { it.take(80) },
                        "feedback" to RecommendationFeedback.NONE.name,
                        "atmosphere" to rec.atmosphere.trim().take(120),
                        "matchedBoardOrQuote" to matchedBoardOrQuote.trim().take(250),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRecommendationFeedback(
        uid: String,
        recId: String,
        feedback: RecommendationFeedback
    ): Result<Unit> {
        val path = "users/$uid/recommendations/$recId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("recommendations").document(recId).update(
                mapOf(
                    "feedback" to feedback.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecommendation(uid: String, recId: String): Result<Unit> {
        val path = "users/$uid/recommendations/$recId"
        return try {
            val activeUid = requireUserId(uid)
            userDoc(activeUid).collection("recommendations").document(recId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
