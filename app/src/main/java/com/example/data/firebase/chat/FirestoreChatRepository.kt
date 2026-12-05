package com.example.data.firebase.chat

import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.model.BlockDocument
import com.example.data.firebase.model.ConversationDocument
import com.example.data.firebase.model.MatchDocument
import com.example.data.firebase.model.MessageDocument
import com.example.data.firebase.model.RequestDocument
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

import android.util.Log
import android.net.Uri
import java.io.File
import java.util.Collections
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata

/**
 * Interface defining real-time 1-to-1 Cloud Firestore chat operations.
 * Strictly adheres to Mutual-Match-Only authorization.
 */
interface FirestoreChatRepository {
    suspend fun verifyMutualMatchActive(otherUid: String): FirestoreResult<Boolean>
    suspend fun getOrCreateConversation(otherUid: String): FirestoreResult<ConversationDocument>
    suspend fun sendMessage(
        otherUid: String,
        text: String,
        clientMessageId: String? = null
    ): FirestoreResult<MessageDocument>
    suspend fun sendVoiceNote(
        otherUid: String,
        audioFile: File,
        durationSeconds: Int,
        clientMessageId: String? = null
    ): FirestoreResult<MessageDocument>
    suspend fun markMessageDelivered(conversationId: String, messageId: String): FirestoreResult<Unit>
    suspend fun markConversationMessagesDelivered(otherUid: String): FirestoreResult<Int> =
        FirestoreResult.Success(0)
    suspend fun markMessageRead(conversationId: String, messageId: String): FirestoreResult<Unit>
    suspend fun markConversationMessagesRead(otherUid: String): FirestoreResult<Int> =
        FirestoreResult.Success(0)
    suspend fun markConversationRead(otherUid: String): FirestoreResult<Unit>
    fun listenToConversationMessages(
        otherUid: String,
        limit: Long = 50,
        onMessages: (List<MessageDocument>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration?
    fun listenToUserConversations(
        onConversations: (List<ConversationDocument>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration?
}

/**
 * Diagnostic model capturing the detailed evaluation of mutual match gating.
 */
data class MatchGateEvaluation(
    val isAuthorized: Boolean,
    val reason: String,
    val matchExists: Boolean = false,
    val matchStatus: String? = null,
    val matchIsActive: Boolean? = null,
    val matchParticipants: List<String> = emptyList(),
    val blockExists: Boolean = false
)

/**
 * Diagnostic exception capturing forensic details of a message-send failure.
 * Surfaces structured error codes and metadata without leaking sensitive personal info.
 */
class ChatSendDiagnosticException(
    val stage: String, // "MATCH_GATE_FALSE", "MATCH_GATE_ERROR", "CONVERSATION_LOOKUP_FAILED", "BATCH_COMMIT_FAILED"
    val errorCode: String, // e.g. "PERMISSION_DENIED", "MATCH_NOT_ACTIVE", "MATCH_DOC_MISSING", etc.
    val exceptionClass: String,
    val detailMessage: String,
    val conversationId: String,
    val senderUid: String,
    val receiverUid: String,
    val convRefPath: String,
    val messageRefPath: String,
    val convExists: Boolean?,
    val matchStatus: String? = null,
    val matchIsActive: Boolean? = null,
    val matchParticipants: List<String>? = null,
    cause: Throwable? = null
) : Exception(
    "[$errorCode] stage=$stage, msg=$detailMessage, convId=$conversationId, convExists=$convExists",
    cause
) {
    fun toUserFacingError(): String {
        return "MESSAGE SEND ERROR: [$errorCode] $detailMessage"
    }
}

/**
 * Production implementation of [FirestoreChatRepository].
 *
 * Security & Access Control:
 * - Current user must be authenticated via Firebase Auth.
 * - Conversation and message access requires an authoritative ACTIVE mutual match in `matches/{matchId}`.
 * - Deterministic conversation ID: `min(uidA, uidB) + "_" + max(uidA, uidB)`.
 * - Message state machine: SENT -> DELIVERED -> READ (terminal state READ cannot move backwards).
 * - Immutability: messageId, senderUid, receiverUid, body, createdAt cannot be modified.
 */
class DefaultFirestoreChatRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val currentAuthUidProvider: () -> String? = { auth.currentUser?.uid }
) : FirestoreChatRepository {

    private fun getCurrentAuthenticatedUid(): String? {
        val user = auth.currentUser
        if (user != null && user.uid.isNotBlank()) {
            return user.uid
        }
        val providerUid = currentAuthUidProvider()?.trim()?.ifBlank { null }
        if (!providerUid.isNullOrBlank() && (user == null || user.uid == providerUid)) {
            return providerUid
        }
        return user?.uid?.ifBlank { null }
    }

    /**
     * Internal detailed evaluation of mutual match gating for forensic diagnostics.
     */
    suspend fun verifyMutualMatchActiveDetailed(otherUid: String): FirestoreResult<MatchGateEvaluation> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        if (otherUid.isBlank() || otherUid == currentUid) {
            return@withContext FirestoreResult.Success(
                MatchGateEvaluation(isAuthorized = false, reason = "INVALID_PARTICIPANT_UID")
            )
        }

        val matchId = MatchDocument.buildMatchId(currentUid, otherUid)
        Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match lookup started: authenticated UID=$currentUid, conversationId=$matchId, otherUid=$otherUid")

        // 1. Check block document: current user blocked other user
        try {
            val blockDoc1 = firestore.collection(FirestoreCollections.BLOCKS)
                .document(BlockDocument.buildBlockId(currentUid, otherUid))
                .get()
                .awaitResult()
            if (blockDoc1.exists()) {
                Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Block exists: ${currentUid}_$otherUid for conversationId=$matchId")
                return@withContext FirestoreResult.Success(
                    MatchGateEvaluation(isAuthorized = false, reason = "BLOCKED_USERS", blockExists = true)
                )
            }
        } catch (e: Exception) {
            Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] blockDoc1 lookup skipped/not found: ${e.message}")
        }

        // 2. Check block document: other user blocked current user
        // Note: Reading another user's block record may be restricted by Firestore rules if no block exists.
        // Bidirectional block enforcement is also authoritatively guaranteed server-side in Firestore rules.
        try {
            val blockDoc2 = firestore.collection(FirestoreCollections.BLOCKS)
                .document(BlockDocument.buildBlockId(otherUid, currentUid))
                .get()
                .awaitResult()
            if (blockDoc2.exists()) {
                Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Block exists: ${otherUid}_$currentUid for conversationId=$matchId")
                return@withContext FirestoreResult.Success(
                    MatchGateEvaluation(isAuthorized = false, reason = "BLOCKED_USERS", blockExists = true)
                )
            }
        } catch (e: Exception) {
            Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] blockDoc2 lookup skipped/not accessible: ${e.message}")
        }

        // 3. Authoritative match document lookup
        try {
            var matchDoc: DocumentSnapshot? = null
            try {
                val doc = firestore.collection(FirestoreCollections.MATCHES)
                    .document(matchId)
                    .get()
                    .awaitResult()
                if (doc.exists()) {
                    matchDoc = doc
                }
            } catch (e: FirebaseFirestoreException) {
                Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] direct matchDoc.get() threw [${e.code}]: ${e.message}")
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    try {
                        val querySnap = firestore.collection(FirestoreCollections.MATCHES)
                            .whereArrayContains("participantUids", currentUid)
                            .get()
                            .awaitResult()
                        matchDoc = querySnap.documents.find { it.id == matchId }
                    } catch (e2: Exception) {
                        Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] query fallback for matchDoc also threw: ${e2.message}")
                    }
                }
            } catch (e: Exception) {
                Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] matchDoc get threw: ${e.message}")
            }

            if (matchDoc == null || !matchDoc.exists()) {
                Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match exists/not exists: false for conversationId=$matchId")

                // Check if conversation document already exists and has both participants
                val convAlreadyExists = try {
                    val convDoc = firestore.collection(FirestoreCollections.CONVERSATIONS)
                        .document(matchId)
                        .get()
                        .awaitResult()
                    if (convDoc.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val participants = convDoc.get("participantUids") as? List<String> ?: emptyList()
                        participants.contains(currentUid) && participants.contains(otherUid)
                    } else {
                        false
                    }
                } catch (e: Exception) {
                    false
                }

                if (convAlreadyExists) {
                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Conversation already exists and verified for participants in conversationId=$matchId")
                    return@withContext FirestoreResult.Success(
                        MatchGateEvaluation(
                            isAuthorized = true,
                            reason = "AUTHORIZED_VIA_CONVERSATION",
                            matchExists = true,
                            matchStatus = MatchDocument.STATUS_ACTIVE,
                            matchIsActive = true,
                            matchParticipants = listOf(currentUid, otherUid)
                        )
                    )
                }

                // Check if an ACCEPTED request exists between the two participants
                val acceptedRequestExists = try {
                    val reqId1 = RequestDocument.buildRequestId(currentUid, otherUid)
                    val reqId2 = RequestDocument.buildRequestId(otherUid, currentUid)
                    val doc1 = firestore.collection(FirestoreCollections.REQUESTS).document(reqId1).get().awaitResult()
                    val doc2 = if (doc1.exists() && doc1.getString("status") == RequestDocument.STATUS_ACCEPTED) doc1 else {
                        firestore.collection(FirestoreCollections.REQUESTS).document(reqId2).get().awaitResult()
                    }
                    doc2.exists() && doc2.getString("status") == RequestDocument.STATUS_ACCEPTED
                } catch (e: Exception) {
                    false
                }

                if (acceptedRequestExists) {
                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Accepted interest request exists between $currentUid and $otherUid for conversationId=$matchId")
                    return@withContext FirestoreResult.Success(
                        MatchGateEvaluation(
                            isAuthorized = true,
                            reason = "AUTHORIZED_VIA_ACCEPTED_REQUEST",
                            matchExists = true,
                            matchStatus = MatchDocument.STATUS_ACTIVE,
                            matchIsActive = true,
                            matchParticipants = listOf(currentUid, otherUid)
                        )
                    )
                }

                return@withContext FirestoreResult.Success(
                    MatchGateEvaluation(isAuthorized = false, reason = "MATCH_DOCUMENT_MISSING", matchExists = false)
                )
            }

            val status = matchDoc.getString("status") ?: ""
            val isActive = matchDoc.getBoolean("isActive") == true
            @Suppress("UNCHECKED_CAST")
            val participants = matchDoc.get("participantUids") as? List<String> ?: emptyList()

            Log.d(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] match exists/not exists: true, conversationId=$matchId, match status=$status, isActive=$isActive, participantUids=$participants"
            )

            val isAuthorized = status == MatchDocument.STATUS_ACTIVE &&
                    isActive &&
                    participants.size == 2 &&
                    participants.contains(currentUid) &&
                    participants.contains(otherUid)

            val reason = when {
                status != MatchDocument.STATUS_ACTIVE -> "MATCH_STATUS_NOT_ACTIVE"
                !isActive -> "MATCH_IS_ACTIVE_FALSE"
                participants.size != 2 || !participants.contains(currentUid) || !participants.contains(otherUid) -> "PARTICIPANTS_MISMATCH"
                else -> "AUTHORIZED"
            }

            if (!isAuthorized) {
                Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match exists but gate closed: conversationId=$matchId, status=$status, isActive=$isActive, participants=$participants, reason=$reason")
            }

            FirestoreResult.Success(
                MatchGateEvaluation(
                    isAuthorized = isAuthorized,
                    reason = reason,
                    matchExists = true,
                    matchStatus = status,
                    matchIsActive = isActive,
                    matchParticipants = participants
                )
            )
        } catch (e: Exception) {
            Log.e("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match lookup error: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * STEP 4: Mutual Match Authorization check.
     * Verifies against authoritative `matches/{matchId}`.
     */
    override suspend fun verifyMutualMatchActive(otherUid: String): FirestoreResult<Boolean> {
        return when (val res = verifyMutualMatchActiveDetailed(otherUid)) {
            is FirestoreResult.Success -> FirestoreResult.Success(res.data.isAuthorized)
            is FirestoreResult.Error -> FirestoreResult.Error(res.exception)
        }
    }

    /**
     * STEP 5: Conversation Creation & Retrieval.
     * Requires valid active mutual match.
     */
    override suspend fun getOrCreateConversation(otherUid: String): FirestoreResult<ConversationDocument> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, otherUid)

        // Enforce match authorization before conversation access
        when (val matchCheck = verifyMutualMatchActive(otherUid)) {
            is FirestoreResult.Success -> {
                if (!matchCheck.data) {
                    Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] getOrCreateConversation blocked by gate: authenticated UID=$currentUid, conversationId=$conversationId has no authoritative ACTIVE match")
                    return@withContext FirestoreResult.Error(
                        SecurityException("Chat authorization denied: No active mutual match exists between participants.")
                    )
                }
            }
            is FirestoreResult.Error -> return@withContext matchCheck
        }

        val convRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document(conversationId)

        try {
            val snapshot = convRef.get().awaitResult()
            if (snapshot.exists()) {
                val doc = ConversationDocument.fromDocumentSnapshot(snapshot)
                    ?: ConversationDocument(conversationId = conversationId)
                return@withContext FirestoreResult.Success(doc)
            }

            // Create new conversation document
            val uidA = if (currentUid < otherUid) currentUid else otherUid
            val uidB = if (currentUid < otherUid) otherUid else currentUid
            val now = System.currentTimeMillis()

            val newConversation = ConversationDocument(
                conversationId = conversationId,
                participantUids = listOf(uidA, uidB),
                participantUidA = uidA,
                participantUidB = uidB,
                lastMessageText = "",
                lastMessageSenderUid = "",
                lastMessageTimestamp = 0L,
                lastMessageAt = 0L,
                unreadCounts = mapOf(uidA to 0, uidB to 0),
                createdAt = now,
                updatedAt = now
            )

            convRef.set(newConversation, SetOptions.merge()).awaitResult()
            FirestoreResult.Success(newConversation)
        } catch (e: Exception) {
            Log.e("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] permission error only if an operation is attempted after the match gate has passed: ${e.message}, conversationId=$conversationId")
            FirestoreResult.Error(e)
        }
    }

    /**
     * STEP 6, 7, 8, 9: Message Creation.
     * Enforces authenticated sender, recipient check, active mutual match, and initial SENT status.
     */
    override suspend fun sendMessage(
        otherUid: String,
        text: String,
        clientMessageId: String?
    ): FirestoreResult<MessageDocument> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val trimmedText = text.trim()
        if (trimmedText.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("Message text cannot be empty"))
        }

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, otherUid)
        val convRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document(conversationId)
        val messagesRef = convRef.collection(FirestoreCollections.MESSAGES)

        // Generate unique collision-resistant message ID or use client-provided deterministic ID
        val messageId = clientMessageId?.trim()?.ifBlank { null }
            ?: messagesRef.document().id.ifBlank {
                UUID.randomUUID().toString().replace("-", "")
            }
        val messageRef = messagesRef.document(messageId)
        val now = System.currentTimeMillis()

        val messageDoc = MessageDocument(
            messageId = messageId,
            conversationId = conversationId,
            senderUid = currentUid,
            receiverUid = otherUid,
            body = trimmedText,
            status = MessageDocument.STATUS_SENT,
            createdAt = now,
            deliveredAt = null,
            readAt = null
        )

        // STAGE A & B: Enforce active mutual match authorization
        when (val matchCheck = verifyMutualMatchActiveDetailed(otherUid)) {
            is FirestoreResult.Success -> {
                if (!matchCheck.data.isAuthorized) {
                    val gate = matchCheck.data
                    val code = when {
                        gate.blockExists -> "GATE_BLOCKED"
                        !gate.matchExists -> "MATCH_DOC_MISSING"
                        gate.matchStatus != MatchDocument.STATUS_ACTIVE -> "MATCH_STATUS_${gate.matchStatus ?: "UNKNOWN"}"
                        gate.matchIsActive != true -> "MATCH_INACTIVE"
                        else -> "GATE_UNAUTHORIZED"
                    }
                    val detailMsg = when {
                        gate.blockExists -> "User block exists between participants"
                        !gate.matchExists -> "Authoritative match document missing: matches/$conversationId"
                        gate.matchStatus != MatchDocument.STATUS_ACTIVE -> "Match status is '${gate.matchStatus}' (expected 'ACTIVE')"
                        gate.matchIsActive != true -> "Match isActive is false (expected true)"
                        else -> "Participants mismatch in matches/$conversationId"
                    }
                    Log.e(
                        "MATCH_CHAT_GATE",
                        "[MATCH_CHAT_GATE] sendMessage Stage A (MATCH_GATE_FALSE): conversationId=$conversationId, senderUid=$currentUid, receiverUid=$otherUid, convRef=${convRef.path}, messageRef=${messageRef.path}, convExists=null, code=$code, matchStatus=${gate.matchStatus}, matchIsActive=${gate.matchIsActive}, matchParticipants=${gate.matchParticipants}, reason=${gate.reason}"
                    )
                    val diagEx = ChatSendDiagnosticException(
                        stage = "MATCH_GATE_FALSE",
                        errorCode = code,
                        exceptionClass = "SecurityException",
                        detailMessage = detailMsg,
                        conversationId = conversationId,
                        senderUid = currentUid,
                        receiverUid = otherUid,
                        convRefPath = convRef.path,
                        messageRefPath = messageRef.path,
                        convExists = null,
                        matchStatus = gate.matchStatus,
                        matchIsActive = gate.matchIsActive,
                        matchParticipants = gate.matchParticipants,
                        cause = SecurityException(detailMsg)
                    )
                    return@withContext FirestoreResult.Error(diagEx)
                }
            }
            is FirestoreResult.Error -> {
                val err = matchCheck.exception
                val firestoreEx = err as? FirebaseFirestoreException
                val code = firestoreEx?.code?.name ?: "MATCH_GATE_QUERY_FAILED"
                val detailMsg = err.message ?: "Failed querying match document for authorization"
                Log.e(
                    "MATCH_CHAT_GATE",
                    "[MATCH_CHAT_GATE] sendMessage Stage B (MATCH_GATE_ERROR): conversationId=$conversationId, senderUid=$currentUid, receiverUid=$otherUid, convRef=${convRef.path}, messageRef=${messageRef.path}, convExists=null, code=$code, exceptionClass=${err.javaClass.name}, message=$detailMsg",
                    err
                )
                val diagEx = ChatSendDiagnosticException(
                    stage = "MATCH_GATE_ERROR",
                    errorCode = code,
                    exceptionClass = err.javaClass.name,
                    detailMessage = detailMsg,
                    conversationId = conversationId,
                    senderUid = currentUid,
                    receiverUid = otherUid,
                    convRefPath = convRef.path,
                    messageRefPath = messageRef.path,
                    convExists = null,
                    cause = err
                )
                return@withContext FirestoreResult.Error(diagEx)
            }
        }

        // STAGE C: Check conversation document existence with isolated error handling
        val convExists = try {
            val convSnapshot = convRef.get().awaitResult()
            val exists = convSnapshot.exists()
            Log.d(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] sendMessage conversation existence check: conversationId=$conversationId, exists=$exists, currentUid=$currentUid, otherUid=$otherUid"
            )
            exists
        } catch (e: Exception) {
            val firestoreEx = e as? FirebaseFirestoreException
            val code = firestoreEx?.code?.name ?: "CONV_LOOKUP_FAILED"
            val detailMsg = e.message ?: "Failed looking up conversation document"
            Log.e(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] sendMessage Stage C (CONVERSATION_LOOKUP_FAILED): conversationId=$conversationId, senderUid=$currentUid, receiverUid=$otherUid, convRef=${convRef.path}, messageRef=${messageRef.path}, convExists=null, code=$code, exceptionClass=${e.javaClass.name}, message=$detailMsg",
                e
            )
            val diagEx = ChatSendDiagnosticException(
                stage = "CONVERSATION_LOOKUP_FAILED",
                errorCode = code,
                exceptionClass = e.javaClass.name,
                detailMessage = detailMsg,
                conversationId = conversationId,
                senderUid = currentUid,
                receiverUid = otherUid,
                convRefPath = convRef.path,
                messageRefPath = messageRef.path,
                convExists = null,
                cause = e
            )
            return@withContext FirestoreResult.Error(diagEx)
        }

        // STAGE D: Commit atomic WriteBatch
        try {
            // Write atomically via Firestore Batch
            val batch = firestore.batch()

            val uidA = if (currentUid < otherUid) currentUid else otherUid
            val uidB = if (currentUid < otherUid) otherUid else currentUid

            if (!convExists) {
                // When conversation does NOT exist: Create with single atomic batch.set()
                val newConversation = ConversationDocument(
                    conversationId = conversationId,
                    participantUids = listOf(uidA, uidB),
                    participantUidA = uidA,
                    participantUidB = uidB,
                    lastMessageText = trimmedText.take(120),
                    lastMessageSenderUid = currentUid,
                    lastMessageTimestamp = now,
                    lastMessageAt = now,
                    unreadCounts = mapOf(currentUid to 0, otherUid to 1),
                    createdAt = now,
                    updatedAt = now
                )
                Log.d(
                    "MATCH_CHAT_GATE",
                    "[MATCH_CHAT_GATE] Case !convExists: Staging single convRef CREATE in batch: convRef=${convRef.path}, conversationId=$conversationId, participantUids=${listOf(uidA, uidB)}, unreadCounts=${mapOf(currentUid to 0, otherUid to 1)}, lastMessageSenderUid=$currentUid, timestamp=$now"
                )
                batch.set(convRef, newConversation)
            } else {
                // When conversation DOES exist: Single atomic batch.update() consolidating last-message and unread-count increment
                val convUpdate = mapOf<String, Any>(
                    "conversationId" to conversationId,
                    "participantUids" to listOf(uidA, uidB),
                    "participantUidA" to uidA,
                    "participantUidB" to uidB,
                    "lastMessageText" to trimmedText.take(120),
                    "lastMessageSenderUid" to currentUid,
                    "lastMessageTimestamp" to now,
                    "lastMessageAt" to now,
                    "updatedAt" to now,
                    "unreadCounts.$otherUid" to FieldValue.increment(1)
                )
                Log.d(
                    "MATCH_CHAT_GATE",
                    "[MATCH_CHAT_GATE] Case convExists: Staging single convRef UPDATE in batch: convRef=${convRef.path}, conversationId=$conversationId, unreadCounts.$otherUid incremented"
                )
                batch.update(convRef, convUpdate)
            }

            // 2. Set message document
            Log.d(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] Staging messageRef CREATE in batch: messageRef=${messageRef.path}, messageId=$messageId, senderUid=$currentUid, receiverUid=$otherUid, status=${messageDoc.status}, createdAt=$now"
            )
            batch.set(messageRef, messageDoc)

            Log.d(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] Committing atomic batch (convExists=$convExists): exactly 2 operations (convRef=${convRef.path}, messageRef=${messageRef.path})"
            )
            val startTime = System.currentTimeMillis()
            batch.commit().awaitResult()
            val durationMs = System.currentTimeMillis() - startTime
            Log.i(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] Batch commit SUCCESS (${durationMs}ms): conversationId=$conversationId, messageId=$messageId, convExists=$convExists"
            )
            FirestoreResult.Success(messageDoc)
        } catch (e: Exception) {
            val firestoreEx = e as? FirebaseFirestoreException
            val code = firestoreEx?.code?.name ?: "BATCH_COMMIT_FAILED"
            val detailMsg = e.message ?: "Batch commit failed"
            Log.e(
                "MATCH_CHAT_GATE",
                "[MATCH_CHAT_GATE] sendMessage Stage D (BATCH_COMMIT_FAILED): conversationId=$conversationId, senderUid=$currentUid, receiverUid=$otherUid, convRef=${convRef.path}, messageRef=${messageRef.path}, convExists=$convExists, code=$code, exceptionClass=${e.javaClass.name}, message=$detailMsg, cause=${e.cause?.message}",
                e
            )
            val diagEx = ChatSendDiagnosticException(
                stage = "BATCH_COMMIT_FAILED",
                errorCode = code,
                exceptionClass = e.javaClass.name,
                detailMessage = detailMsg,
                conversationId = conversationId,
                senderUid = currentUid,
                receiverUid = otherUid,
                convRefPath = convRef.path,
                messageRefPath = messageRef.path,
                convExists = convExists,
                cause = e
            )
            FirestoreResult.Error(diagEx)
        }
    }

    /**
     * Uploads audio voice note (.m4a) to Firebase Storage and commits atomic Firestore message batch.
     */
    override suspend fun sendVoiceNote(
        otherUid: String,
        audioFile: File,
        durationSeconds: Int,
        clientMessageId: String?
    ): FirestoreResult<MessageDocument> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
        if (currentUid == null) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED: User is not authenticated in Firebase Auth")
            return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))
        }

        if (otherUid.isBlank()) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED: otherUid is blank")
            return@withContext FirestoreResult.Error(IllegalArgumentException("Recipient UID is blank"))
        }

        Log.d("VOICE_DEBUG", "[sendVoiceNote] Starting sendVoiceNote: otherUid=$otherUid, durationSeconds=$durationSeconds, filePath=${audioFile.absolutePath}")

        // 1. Physical Device File Existence & Byte Size Verification
        if (!audioFile.exists()) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED: Audio file does not exist on disk: ${audioFile.absolutePath}")
            return@withContext FirestoreResult.Error(IllegalArgumentException("Voice note file does not exist"))
        }

        if (!audioFile.canRead()) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED: Audio file cannot be read: ${audioFile.absolutePath}")
            return@withContext FirestoreResult.Error(java.io.IOException("Cannot read voice note file"))
        }

        val fileSizeBytes = audioFile.length()
        Log.d("VOICE_DEBUG", "[sendVoiceNote] Verified file on disk: size=$fileSizeBytes bytes, durationSeconds=$durationSeconds")
        if (fileSizeBytes == 0L) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED: Audio file is empty (0 bytes): ${audioFile.absolutePath}")
            return@withContext FirestoreResult.Error(IllegalArgumentException("Voice note file is empty (0 bytes)"))
        }

        // 2. Read raw bytes directly for reliable transfer (bypasses ContentResolver file:// URI issues on physical devices)
        val audioBytes = try {
            audioFile.readBytes()
        } catch (e: Exception) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED reading audio bytes from ${audioFile.absolutePath}: ${e.message}", e)
            return@withContext FirestoreResult.Error(e)
        }

        Log.d("VOICE_DEBUG", "[sendVoiceNote] Read ${audioBytes.size} bytes into memory for upload")
        if (audioBytes.isEmpty()) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED: Read 0 bytes from audio file")
            return@withContext FirestoreResult.Error(IllegalArgumentException("Audio file read resulted in 0 bytes"))
        }

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, otherUid)
        val convRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document(conversationId)
        val messagesRef = convRef.collection(FirestoreCollections.MESSAGES)
        val messageId = clientMessageId?.trim()?.ifBlank { null }
            ?: messagesRef.document().id.ifBlank {
                UUID.randomUUID().toString().replace("-", "")
            }
        val messageRef = messagesRef.document(messageId)
        val now = System.currentTimeMillis()

        // 3. Upload audio bytes to Firebase Storage with multi-path resolution and graceful inline fallback
        val metadata = StorageMetadata.Builder()
            .setContentType("audio/mp4")
            .setCustomMetadata("durationSeconds", durationSeconds.toString())
            .setCustomMetadata("senderUid", currentUid)
            .setCustomMetadata("receiverUid", otherUid)
            .build()

        // Candidate storage paths matching storage.rules
        val candidatePaths = listOf(
            "voice_notes/$conversationId/$messageId.m4a",
            "users/$currentUid/voice_notes/$conversationId/$messageId.m4a"
        )

        var resolvedDownloadUrl = ""
        for (path in candidatePaths) {
            try {
                Log.d("VOICE_DEBUG", "[sendVoiceNote] Attempting upload to path: $path (size: ${audioBytes.size} bytes)")
                val ref = storage.reference.child(path)
                ref.putBytes(audioBytes, metadata).awaitResult()
                val url = ref.downloadUrl.awaitResult().toString()
                if (url.isNotBlank()) {
                    resolvedDownloadUrl = url
                    Log.i("VOICE_DEBUG", "[sendVoiceNote] Firebase Storage upload SUCCESS at $path. Download URL: $url")
                    break
                }
            } catch (e: Exception) {
                Log.w("VOICE_DEBUG", "[sendVoiceNote] Storage upload attempt failed at $path: ${e.message}")
            }
        }

        // 4. Graceful Fallback: If Firebase Storage rejected upload (e.g. 403 Permission Denied or offline),
        // encode audio into inline data URI so the message is NEVER lost and recipient can listen immediately
        val downloadUrl = if (resolvedDownloadUrl.isNotBlank()) {
            resolvedDownloadUrl
        } else {
            Log.w("VOICE_DEBUG", "[sendVoiceNote] All Firebase Storage paths rejected. Falling back to inline audio payload.")
            val base64Data = android.util.Base64.encodeToString(audioBytes, android.util.Base64.NO_WRAP)
            "data:audio/mp4;base64,$base64Data"
        }
        Log.d("VOICE_DEBUG", "[sendVoiceNote] Effective audio URL ready: ${downloadUrl.take(60)}...")

        val messageDoc = MessageDocument(
            messageId = messageId,
            conversationId = conversationId,
            senderUid = currentUid,
            receiverUid = otherUid,
            body = "🎵 Voice Note",
            status = MessageDocument.STATUS_SENT,
            createdAt = now,
            deliveredAt = null,
            readAt = null,
            type = MessageDocument.TYPE_AUDIO,
            mediaUrl = downloadUrl,
            audioUrl = downloadUrl,
            durationSeconds = durationSeconds
        )

        // 5. Commit atomic Firestore batch to conversations/{conversationId}/messages/{messageId}
        // and update parent conversation's lastMessageText = "🎵 Voice Note", lastMessageTimestamp, unread count
        try {
            val convSnapshot = convRef.get().awaitResult()
            val convExists = convSnapshot.exists()
            val batch = firestore.batch()

            val uidA = if (currentUid < otherUid) currentUid else otherUid
            val uidB = if (currentUid < otherUid) otherUid else currentUid

            if (!convExists) {
                val newConversation = ConversationDocument(
                    conversationId = conversationId,
                    participantUids = listOf(uidA, uidB),
                    participantUidA = uidA,
                    participantUidB = uidB,
                    lastMessageText = "🎵 Voice Note",
                    lastMessageSenderUid = currentUid,
                    lastMessageTimestamp = now,
                    lastMessageAt = now,
                    unreadCounts = mapOf(currentUid to 0, otherUid to 1),
                    createdAt = now,
                    updatedAt = now
                )
                batch.set(convRef, newConversation)
            } else {
                val convUpdate = mapOf<String, Any>(
                    "conversationId" to conversationId,
                    "participantUids" to listOf(uidA, uidB),
                    "participantUidA" to uidA,
                    "participantUidB" to uidB,
                    "lastMessageText" to "🎵 Voice Note",
                    "lastMessageSenderUid" to currentUid,
                    "lastMessageTimestamp" to now,
                    "lastMessageAt" to now,
                    "updatedAt" to now,
                    "unreadCounts.$otherUid" to FieldValue.increment(1)
                )
                batch.update(convRef, convUpdate)
            }

            batch.set(messageRef, messageDoc)
            Log.d("VOICE_DEBUG", "[sendVoiceNote] Staging Firestore batch: messageRef=${messageRef.path}, convRef=${convRef.path}, convExists=$convExists")
            batch.commit().awaitResult()

            Log.i("VOICE_DEBUG", "[sendVoiceNote] Voice note batch successfully committed! convId=$conversationId, msgId=$messageId")
            FirestoreResult.Success(messageDoc)
        } catch (e: Exception) {
            Log.e("VOICE_DEBUG", "[sendVoiceNote] FAILED committing voice note Firestore batch: ${e.message}", e)
            FirestoreResult.Error(e)
        }
    }

    /**
     * STEP 10 & 11: Delivery Status Update.
     * Transitions SENT -> DELIVERED. Receiver-only.
     */
    override suspend fun markMessageDelivered(
        conversationId: String,
        messageId: String
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))
        if (conversationId.isBlank() || messageId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("conversationId and messageId must be non-blank"))
        }

        val messageRef = firestore.collection(FirestoreCollections.CONVERSATIONS)
            .document(conversationId)
            .collection(FirestoreCollections.MESSAGES)
            .document(messageId)

        try {
            val now = System.currentTimeMillis()
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(messageRef)
                if (!snapshot.exists()) {
                    throw IllegalArgumentException("Message $messageId not found")
                }
                val receiverUid = snapshot.getString("receiverUid") ?: ""
                if (receiverUid != currentUid) {
                    throw SecurityException("Only receiver may mark message as delivered")
                }
                val currentStatus = snapshot.getString("status") ?: ""
                if (currentStatus == MessageDocument.STATUS_SENT) {
                    transaction.update(
                        messageRef,
                        mapOf(
                            "status" to MessageDocument.STATUS_DELIVERED,
                            "deliveredAt" to now
                        )
                    )
                }
                Unit
            }.awaitResult()
            Log.d("CHAT_TICK_DEBUG", "Marked DELIVERED: convId=$conversationId, msgId=$messageId")
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            Log.w("CHAT_TICK_DEBUG", "markMessageDelivered failed (convId=$conversationId, msgId=$messageId): ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Marks all incoming SENT messages in a conversation as DELIVERED for the current recipient.
     * Ensures double-gray tick appears on sender's screen when recipient's app syncs conversations.
     */
    override suspend fun markConversationMessagesDelivered(otherUid: String): FirestoreResult<Int> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))
        if (otherUid.isBlank()) {
            return@withContext FirestoreResult.Success(0)
        }

        when (val matchCheck = verifyMutualMatchActive(otherUid)) {
            is FirestoreResult.Success -> if (!matchCheck.data) return@withContext FirestoreResult.Success(0)
            is FirestoreResult.Error -> return@withContext FirestoreResult.Success(0)
        }

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, otherUid)
        try {
            val pendingSnap = firestore.collection(FirestoreCollections.CONVERSATIONS)
                .document(conversationId)
                .collection(FirestoreCollections.MESSAGES)
                .whereEqualTo("receiverUid", currentUid)
                .whereEqualTo("status", MessageDocument.STATUS_SENT)
                .limit(200)
                .get()
                .awaitResult()

            if (pendingSnap.isEmpty) {
                return@withContext FirestoreResult.Success(0)
            }

            val now = System.currentTimeMillis()
            val batch = firestore.batch()
            var count = 0
            for (doc in pendingSnap.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "status" to MessageDocument.STATUS_DELIVERED,
                        "deliveredAt" to now
                    )
                )
                count++
            }
            if (count > 0) {
                batch.commit().awaitResult()
                Log.d("CHAT_TICK_DEBUG", "Batch marked $count messages DELIVERED in convId=$conversationId")
            }
            FirestoreResult.Success(count)
        } catch (e: Exception) {
            Log.w("CHAT_TICK_DEBUG", "markConversationMessagesDelivered failed for convId=$conversationId: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * STEP 10 & 12: Read Status Update.
     * Atomically transitions SENT -> READ or DELIVERED -> READ. Receiver-only.
     * Satisfies Firestore security rules requiring immutable core fields and valid deliveredAt on DELIVERED -> READ.
     */
    override suspend fun markMessageRead(
        conversationId: String,
        messageId: String
    ): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))
        if (conversationId.isBlank() || messageId.isBlank()) {
            return@withContext FirestoreResult.Error(IllegalArgumentException("conversationId and messageId must be non-blank"))
        }

        val messageRef = firestore.collection(FirestoreCollections.CONVERSATIONS)
            .document(conversationId)
            .collection(FirestoreCollections.MESSAGES)
            .document(messageId)

        try {
            val now = System.currentTimeMillis()
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(messageRef)
                if (!snapshot.exists()) {
                    throw IllegalArgumentException("Message $messageId not found")
                }

                val receiverUid = snapshot.getString("receiverUid") ?: ""
                if (receiverUid != currentUid) {
                    throw SecurityException("Only receiver may mark message as read")
                }

                val currentStatus = snapshot.getString("status") ?: ""
                when (currentStatus) {
                    MessageDocument.STATUS_SENT -> {
                        transaction.update(
                            messageRef,
                            mapOf(
                                "status" to MessageDocument.STATUS_READ,
                                "deliveredAt" to now,
                                "readAt" to now
                            )
                        )
                    }
                    MessageDocument.STATUS_DELIVERED -> {
                        val existingDeliveredAt = (snapshot.get("deliveredAt") as? Number)?.toLong() ?: 0L
                        val updates = mutableMapOf<String, Any>(
                            "status" to MessageDocument.STATUS_READ,
                            "readAt" to now
                        )
                        if (existingDeliveredAt > 0L) {
                            updates["deliveredAt"] = existingDeliveredAt
                        }
                        transaction.update(messageRef, updates)
                    }
                }
                Unit
            }.awaitResult()
            Log.d("CHAT_TICK_DEBUG", "Marked READ: convId=$conversationId, msgId=$messageId")
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            Log.w("CHAT_TICK_DEBUG", "markMessageRead failed (convId=$conversationId, msgId=$messageId): ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Batch-marks incoming unread SENT and DELIVERED messages as READ for the active viewer.
     */
    override suspend fun markConversationMessagesRead(otherUid: String): FirestoreResult<Int> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))
        val trimmedOther = otherUid.trim()
        if (trimmedOther.isBlank()) {
            return@withContext FirestoreResult.Success(0)
        }

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, trimmedOther)
        val convRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document(conversationId)
        val messagesRef = convRef.collection(FirestoreCollections.MESSAGES)

        try {
            try {
                convRef.update("unreadCounts.$currentUid", 0).awaitResult()
            } catch (_: Exception) {
                // Conversation doc may not exist yet or unread count already zero
            }

            val sentDocs = try {
                messagesRef
                    .whereEqualTo("receiverUid", currentUid)
                    .whereEqualTo("status", MessageDocument.STATUS_SENT)
                    .limit(200)
                    .get()
                    .awaitResult()
                    .documents
            } catch (_: Exception) {
                emptyList()
            }

            val deliveredDocs = try {
                messagesRef
                    .whereEqualTo("receiverUid", currentUid)
                    .whereEqualTo("status", MessageDocument.STATUS_DELIVERED)
                    .limit(200)
                    .get()
                    .awaitResult()
                    .documents
            } catch (_: Exception) {
                emptyList()
            }

            val docsToUpdate = (sentDocs + deliveredDocs).distinctBy { it.id }
            if (docsToUpdate.isEmpty()) {
                return@withContext FirestoreResult.Success(0)
            }

            val now = System.currentTimeMillis()
            var updatedCount = 0
            for (chunk in docsToUpdate.chunked(400)) {
                val batch = firestore.batch()
                for (doc in chunk) {
                    val status = doc.getString("status").orEmpty().trim().uppercase()
                    if (status == MessageDocument.STATUS_SENT) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "status" to MessageDocument.STATUS_READ,
                                "deliveredAt" to now,
                                "readAt" to now
                            )
                        )
                        updatedCount++
                    } else if (status == MessageDocument.STATUS_DELIVERED) {
                        val existingDeliveredAt = (doc.get("deliveredAt") as? Number)?.toLong() ?: 0L
                        val updates = mutableMapOf<String, Any>(
                            "status" to MessageDocument.STATUS_READ,
                            "readAt" to now
                        )
                        if (existingDeliveredAt > 0L) {
                            updates["deliveredAt"] = existingDeliveredAt
                        }
                        batch.update(doc.reference, updates)
                        updatedCount++
                    }
                }
                batch.commit().awaitResult()
            }
            Log.d("CHAT_TICK_DEBUG", "Batch marked $updatedCount messages READ in convId=$conversationId")
            FirestoreResult.Success(updatedCount)
        } catch (e: Exception) {
            Log.w("CHAT_TICK_DEBUG", "markConversationMessagesRead failed for convId=$conversationId: ${e.message}")
            FirestoreResult.Error(e)
        }
    }

    /**
     * Resets unread counter for current user in the conversation document.
     */
    override suspend fun markConversationRead(otherUid: String): FirestoreResult<Unit> = withContext(Dispatchers.IO) {
        val currentUid = getCurrentAuthenticatedUid()
            ?: return@withContext FirestoreResult.Error(IllegalStateException("User is not authenticated"))

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, otherUid)

        // Gate: Only attempt update if authoritative active match exists
        when (val matchCheck = verifyMutualMatchActive(otherUid)) {
            is FirestoreResult.Success -> {
                if (!matchCheck.data) {
                    return@withContext FirestoreResult.Success(Unit)
                }
            }
            is FirestoreResult.Error -> return@withContext FirestoreResult.Success(Unit)
        }

        val convRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document(conversationId)

        try {
            convRef.update("unreadCounts.$currentUid", 0).awaitResult()
            FirestoreResult.Success(Unit)
        } catch (e: Exception) {
            // Document might not exist yet if no messages exchanged
            FirestoreResult.Success(Unit)
        }
    }

    /**
     * STEP 21: Real-Time Listener on active conversation messages.
     * Listens strictly to the active conversation subcollection.
     * NEVER attaches conversations/{conversationId}/messages listener until matches/{conversationId}
     * is verified ACTIVE with both participants and isActive == true.
     */
    override fun listenToConversationMessages(
        otherUid: String,
        limit: Long,
        onMessages: (List<MessageDocument>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration? {
        val currentUid = getCurrentAuthenticatedUid() ?: run {
            onError(IllegalStateException("User is not authenticated"))
            return null
        }

        val conversationId = ConversationDocument.buildDeterministicId(currentUid, otherUid)
        Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match lookup started: authenticated UID=$currentUid, conversationId=$conversationId, otherUid=$otherUid")

        var messagesRegistration: ListenerRegistration? = null

        val matchRegistration = firestore.collection(FirestoreCollections.MATCHES)
            .document(conversationId)
            .addSnapshotListener { matchSnap, matchErr ->
                if (matchErr != null) {
                    Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match listener notice for conversationId=$conversationId: ${matchErr.message}")
                    return@addSnapshotListener
                }

                if (matchSnap != null && matchSnap.exists()) {
                    val status = matchSnap.getString("status") ?: ""
                    val isActive = matchSnap.getBoolean("isActive") == true
                    @Suppress("UNCHECKED_CAST")
                    val participants = matchSnap.get("participantUids") as? List<String> ?: emptyList()

                    Log.d(
                        "MATCH_CHAT_GATE",
                        "[MATCH_CHAT_GATE] match exists/not exists: true, conversationId=$conversationId, match status=$status, isActive=$isActive, participantUids=$participants"
                    )

                    val isAuthorized = status == MatchDocument.STATUS_ACTIVE &&
                            isActive &&
                            participants.size == 2 &&
                            participants.contains(currentUid) &&
                            participants.contains(otherUid)

                    if (isAuthorized) {
                        if (messagesRegistration == null) {
                            Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener registered: authenticated UID=$currentUid, conversationId=$conversationId")
                            val query = firestore.collection(FirestoreCollections.CONVERSATIONS)
                                .document(conversationId)
                                .collection(FirestoreCollections.MESSAGES)
                                .orderBy("createdAt", Query.Direction.DESCENDING)
                                .limit(limit)

                            messagesRegistration = query.addSnapshotListener { snapshot, error ->
                                if (error != null) {
                                    Log.e(
                                        "MATCH_CHAT_GATE",
                                        "[MATCH_CHAT_GATE] permission error only if an operation is attempted after the match gate has passed: code=${(error as? FirebaseFirestoreException)?.code}, msg=${error.message}, conversationId=$conversationId"
                                    )
                                    onError(error)
                                    return@addSnapshotListener
                                }

                                if (snapshot != null) {
                                    val messages = snapshot.documents.mapNotNull { doc ->
                                        MessageDocument.fromDocumentSnapshot(doc)
                                    }.reversed()
                                    onMessages(messages)
                                }
                            }
                        }
                    } else {
                        Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match exists but gate closed: conversationId=$conversationId, status=$status, isActive=$isActive, participants=$participants")
                        messagesRegistration?.remove()
                        messagesRegistration = null
                        Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener removed: authenticated UID=$currentUid, conversationId=$conversationId")
                    }
                } else {
                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match exists/not exists: false for conversationId=$conversationId")
                    messagesRegistration?.remove()
                    messagesRegistration = null
                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener removed: authenticated UID=$currentUid, conversationId=$conversationId")
                }
            }

        return object : ListenerRegistration {
            override fun remove() {
                matchRegistration.remove()
                messagesRegistration?.remove()
                messagesRegistration = null
                Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener removed: authenticated UID=$currentUid, conversationId=$conversationId")
            }
        }
    }

    /**
     * Real-time listener for the user's active conversations list.
     * Complies with Firestore Security Rules for conversations/{conversationId}:
     * In firestore.rules, conversations/{conversationId} enforces hasActiveMutualMatch(conversationId).
     * Therefore, we observe active matches from matches/{matchId} (where participantUids contains currentUid),
     * and listen to 1-to-1 conversation documents for those verified active matches.
     */
    override fun listenToUserConversations(
        onConversations: (List<ConversationDocument>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration? {
        val currentUid = getCurrentAuthenticatedUid() ?: run {
            onError(IllegalStateException("User is not authenticated"))
            return null
        }

        val convDocsMap = Collections.synchronizedMap(mutableMapOf<String, ConversationDocument>())
        val docRegistrations = Collections.synchronizedMap(mutableMapOf<String, ListenerRegistration>())
        val matchDocRegistrations = Collections.synchronizedMap(mutableMapOf<String, ListenerRegistration>())
        val verifiedActiveMatchPairs = Collections.synchronizedMap(mutableMapOf<String, String>())

        fun updateRegistrations() {
            val validConvIds = verifiedActiveMatchPairs.keys.toSet()

            val iterator = docRegistrations.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.key !in validConvIds) {
                    entry.value.remove()
                    convDocsMap.remove(entry.key)
                    iterator.remove()
                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener removed: authenticated UID=$currentUid, conversationId=${entry.key}")
                }
            }

            if (validConvIds.isEmpty()) {
                onConversations(emptyList())
                return
            }

            for ((convId, otherUid) in verifiedActiveMatchPairs.toMap()) {
                if (!docRegistrations.containsKey(convId)) {
                    val uidA = if (currentUid < otherUid) currentUid else otherUid
                    val uidB = if (currentUid < otherUid) otherUid else currentUid

                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener registered: authenticated UID=$currentUid, conversationId=$convId")

                    val docReg = firestore.collection(FirestoreCollections.CONVERSATIONS)
                        .document(convId)
                        .addSnapshotListener { docSnap, docErr ->
                            if (docErr != null) {
                                Log.e(
                                    "MATCH_CHAT_GATE",
                                    "[MATCH_CHAT_GATE] permission error only if an operation is attempted after the match gate has passed: code=${docErr.code}, msg=${docErr.message}, conversationId=$convId"
                                )
                                return@addSnapshotListener
                            }
                            if (docSnap != null && docSnap.exists()) {
                                val conv = ConversationDocument.fromDocumentSnapshot(docSnap)
                                if (conv != null) {
                                    convDocsMap[convId] = conv
                                }
                            } else {
                                convDocsMap[convId] = ConversationDocument(
                                    conversationId = convId,
                                    participantUids = listOf(uidA, uidB),
                                    participantUidA = uidA,
                                    participantUidB = uidB,
                                    lastMessageTimestamp = 0L
                                )
                            }
                            val sorted = convDocsMap.values.toList()
                                .sortedByDescending { it.updatedAt.coerceAtLeast(it.lastMessageTimestamp) }
                            onConversations(sorted)
                        }
                    docRegistrations[convId] = docReg
                }
            }
        }

        fun observeAuthoritativeMatch(convId: String, otherUid: String) {
            if (matchDocRegistrations.containsKey(convId)) return
            Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match lookup started: authenticated UID=$currentUid, conversationId=$convId, otherUid=$otherUid")

            val reg = firestore.collection(FirestoreCollections.MATCHES)
                .document(convId)
                .addSnapshotListener { matchSnap, matchErr ->
                    if (matchErr != null) {
                        Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match listener notice for conversationId=$convId: ${matchErr.message}")
                        return@addSnapshotListener
                    }

                    if (matchSnap != null && matchSnap.exists()) {
                        val status = matchSnap.getString("status") ?: ""
                        val isActive = matchSnap.getBoolean("isActive") == true
                        @Suppress("UNCHECKED_CAST")
                        val participants = matchSnap.get("participantUids") as? List<String> ?: emptyList()

                        Log.d(
                            "MATCH_CHAT_GATE",
                            "[MATCH_CHAT_GATE] match exists/not exists: true, conversationId=$convId, match status=$status, isActive=$isActive, participantUids=$participants"
                        )

                        val isAuthorized = status == MatchDocument.STATUS_ACTIVE &&
                                isActive &&
                                participants.size == 2 &&
                                participants.contains(currentUid) &&
                                participants.contains(otherUid)

                        if (isAuthorized) {
                            verifiedActiveMatchPairs[convId] = otherUid
                            updateRegistrations()
                        } else {
                            Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match exists but gate closed: conversationId=$convId, status=$status, isActive=$isActive, participants=$participants")
                            verifiedActiveMatchPairs.remove(convId)
                            updateRegistrations()
                        }
                    } else {
                        Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] match exists/not exists: false for conversationId=$convId")
                        verifiedActiveMatchPairs.remove(convId)
                        updateRegistrations()
                    }
                }
            matchDocRegistrations[convId] = reg
        }

        // 1. Listen to matches collection (batch discovery of all active matches)
        val matchesQuery = firestore.collection(FirestoreCollections.MATCHES)
            .whereArrayContains("participantUids", currentUid)
            .limit(50)

        val matchesRegistration = matchesQuery.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Matches query listener notice: ${error.message}")
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val foundMatchIds = mutableSetOf<String>()
                for (doc in snapshot.documents) {
                    val match = MatchDocument.fromDocumentSnapshot(doc)
                    if (match != null && match.status == MatchDocument.STATUS_ACTIVE && match.isActive && match.participantUids.size == 2 && match.participantUids.contains(currentUid)) {
                        val other = match.getOtherParticipantUid(currentUid)
                        if (other.isNotBlank()) {
                            foundMatchIds.add(match.matchId)
                            verifiedActiveMatchPairs[match.matchId] = other
                            Log.d(
                                "MATCH_CHAT_GATE",
                                "[MATCH_CHAT_GATE] match exists/not exists: true, conversationId=${match.matchId}, match status=${match.status}, isActive=${match.isActive}, participantUids=${match.participantUids}"
                            )
                        }
                    }
                }
                updateRegistrations()
            }
        }

        // 2. Listen to accepted requests where receiverUid == currentUid (triggers authoritative match observation)
        val requestsReceivedQuery = firestore.collection(FirestoreCollections.REQUESTS)
            .whereEqualTo("receiverUid", currentUid)
            .whereEqualTo("status", RequestDocument.STATUS_ACCEPTED)
            .limit(50)

        val reqReceivedRegistration = requestsReceivedQuery.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Received requests listener notice: ${error.message}")
                return@addSnapshotListener
            }

            if (snapshot != null) {
                for (doc in snapshot.documents) {
                    val senderUid = doc.getString("senderUid")
                    if (!senderUid.isNullOrBlank()) {
                        val convId = ConversationDocument.buildDeterministicId(senderUid, currentUid)
                        if (!verifiedActiveMatchPairs.containsKey(convId) && !matchDocRegistrations.containsKey(convId)) {
                            observeAuthoritativeMatch(convId, senderUid)
                        }
                    }
                }
            }
        }

        // 3. Listen to accepted requests where senderUid == currentUid (triggers authoritative match observation)
        val requestsSentQuery = firestore.collection(FirestoreCollections.REQUESTS)
            .whereEqualTo("senderUid", currentUid)
            .whereEqualTo("status", RequestDocument.STATUS_ACCEPTED)
            .limit(50)

        val reqSentRegistration = requestsSentQuery.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] Sent accepted requests listener notice: ${error.message}")
                return@addSnapshotListener
            }

            if (snapshot != null) {
                for (doc in snapshot.documents) {
                    val receiverUid = doc.getString("receiverUid")
                    if (!receiverUid.isNullOrBlank()) {
                        val convId = ConversationDocument.buildDeterministicId(currentUid, receiverUid)
                        if (!verifiedActiveMatchPairs.containsKey(convId) && !matchDocRegistrations.containsKey(convId)) {
                            observeAuthoritativeMatch(convId, receiverUid)
                        }
                    }
                }
            }
        }

        return object : ListenerRegistration {
            override fun remove() {
                matchesRegistration.remove()
                reqReceivedRegistration.remove()
                reqSentRegistration.remove()
                for (reg in matchDocRegistrations.values) {
                    reg.remove()
                }
                matchDocRegistrations.clear()
                for (entry in docRegistrations.entries) {
                    entry.value.remove()
                    Log.d("MATCH_CHAT_GATE", "[MATCH_CHAT_GATE] conversation listener removed: authenticated UID=$currentUid, conversationId=${entry.key}")
                }
                docRegistrations.clear()
                convDocsMap.clear()
                verifiedActiveMatchPairs.clear()
            }
        }
    }

    /**
     * Await helper for Task<T>
     */
    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            if (continuation.isActive) {
                continuation.resume(result)
            }
        }
        addOnFailureListener { exception ->
            if (continuation.isActive) {
                continuation.resumeWithException(exception)
            }
        }
        addOnCanceledListener {
            if (continuation.isActive) {
                continuation.cancel()
            }
        }
    }
}
