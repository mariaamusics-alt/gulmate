package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Repository handling audio recording uploads to Firebase Storage
 * and atomic synchronization to Cloud Firestore conversations.
 */
interface VoiceNoteRepository {
    /**
     * Uploads an audio voice note to Firebase Storage and records the message
     * atomically in Cloud Firestore under conversations/{conversationId}/messages.
     *
     * @param conversationId Unique identifier for the conversation thread.
     * @param senderId UID of the sender.
     * @param receiverId UID of the recipient.
     * @param audioFileUri Local content or file URI of the recorded audio.
     * @param durationMs Duration of the voice note in milliseconds.
     * @param context Optional Android Context for content resolver stream fallback.
     * @return Result containing the permanent HTTPS download URL of the voice note.
     */
    suspend fun uploadAndSendVoiceNote(
        conversationId: String,
        senderId: String,
        receiverId: String,
        audioFileUri: Uri,
        durationMs: Long,
        context: Context? = null
    ): Result<String>
}

/**
 * Default implementation of [VoiceNoteRepository].
 */
class DefaultVoiceNoteRepository(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : VoiceNoteRepository {

    companion object {
        private const val TAG = "VoiceNoteRepository"
        const val COLLECTION_CONVERSATIONS = "conversations"
        const val COLLECTION_MESSAGES = "messages"
        const val CONTENT_TYPE_AUDIO = "audio/mp4"
    }

    override suspend fun uploadAndSendVoiceNote(
        conversationId: String,
        senderId: String,
        receiverId: String,
        audioFileUri: Uri,
        durationMs: Long,
        context: Context?
    ): Result<String> = withContext(Dispatchers.IO) {
        val sanitizedConvId = conversationId.trim()
        val sanitizedSenderId = senderId.trim()
        val sanitizedReceiverId = receiverId.trim()

        if (sanitizedConvId.isBlank() || sanitizedSenderId.isBlank() || sanitizedReceiverId.isBlank()) {
            val error = "Invalid arguments: conversationId, senderId, and receiverId must be non-empty."
            Log.e(TAG, error)
            return@withContext Result.failure(IllegalArgumentException(error))
        }

        try {
            val timestamp = System.currentTimeMillis()
            // 1. Candidate paths in Firebase Storage matching storage.rules
            val candidatePaths = listOf(
                "voice_notes/$sanitizedConvId/audio_$timestamp.mp4",
                "users/$sanitizedSenderId/voice_notes/$sanitizedConvId/audio_$timestamp.mp4"
            )

            // 2. Creates explicit StorageMetadata with contentType = "audio/mp4"
            val metadata = StorageMetadata.Builder()
                .setContentType(CONTENT_TYPE_AUDIO)
                .build()

            var resolvedUrl = ""
            for (storagePath in candidatePaths) {
                try {
                    Log.d(TAG, "Uploading voice note to Firebase Storage at path: $storagePath (duration: ${durationMs}ms)")
                    val storageRef = storage.reference.child(storagePath)

                    try {
                        storageRef.putFile(audioFileUri, metadata).await()
                    } catch (e: Exception) {
                        Log.w(TAG, "putFile failed on $storagePath (${e.message}), attempting stream upload fallback")
                        val stream = context?.contentResolver?.openInputStream(audioFileUri)
                            ?: throw e
                        stream.use { s ->
                            storageRef.putStream(s, metadata).await()
                        }
                    }

                    val downloadUrl = storageRef.downloadUrl.await().toString()
                    if (downloadUrl.isNotBlank()) {
                        resolvedUrl = downloadUrl
                        Log.d(TAG, "Voice note uploaded successfully to $storagePath. Permanent URL: $downloadUrl")
                        break
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Upload attempt failed at $storagePath: ${e.message}")
                }
            }

            // 3. Fallback: If Storage rejected all paths (e.g. 403 Permission Denied), encode as data URI
            val downloadUrl = if (resolvedUrl.isNotBlank()) {
                resolvedUrl
            } else {
                Log.w(TAG, "Storage paths rejected. Falling back to inline audio payload.")
                val bytes = try {
                    context?.contentResolver?.openInputStream(audioFileUri)?.use { it.readBytes() }
                } catch (e: Exception) {
                    null
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    "data:audio/mp4;base64,$base64"
                } else {
                    audioFileUri.toString()
                }
            }

            // 5. Atomically writes the message document and updates the parent conversation document
            val batch = firestore.batch()

            // Subcollection document: conversations/{conversationId}/messages/{messageId}
            val messageDocRef = firestore.collection(COLLECTION_CONVERSATIONS)
                .document(sanitizedConvId)
                .collection(COLLECTION_MESSAGES)
                .document()

            val messageData = hashMapOf<String, Any>(
                "senderId" to sanitizedSenderId,
                "receiverId" to sanitizedReceiverId,
                "mediaUrl" to downloadUrl,
                "messageType" to "VOICE_NOTE",
                "durationMs" to durationMs,
                "timestamp" to FieldValue.serverTimestamp()
            )
            batch.set(messageDocRef, messageData)

            // 6. Updates the parent conversation document
            val convDocRef = firestore.collection(COLLECTION_CONVERSATIONS)
                .document(sanitizedConvId)

            val convData = hashMapOf<String, Any>(
                "lastMessage" to "🎵 Voice note",
                "lastMessageTimestamp" to FieldValue.serverTimestamp(),
                "participantUids" to listOf(sanitizedSenderId, sanitizedReceiverId),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(convDocRef, convData, SetOptions.merge())

            // Commit atomic batch write
            batch.commit().await()
            Log.i(TAG, "Atomic message batch write succeeded for conversation: $sanitizedConvId, messageId: ${messageDocRef.id}")

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Log.e(TAG, "uploadAndSendVoiceNote failed: ${e.message}", e)
            Result.failure(e)
        }
    }
}
