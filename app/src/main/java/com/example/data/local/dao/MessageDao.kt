package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM chat_messages WHERE profileId = :profileId ORDER BY timestamp ASC")
    fun getMessagesForProfile(profileId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRaw(message: MessageEntity): Long

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Query("SELECT * FROM chat_messages WHERE cloudMessageId = :cloudId LIMIT 1")
    suspend fun getMessageByCloudId(cloudId: String): MessageEntity?

    @Query("SELECT * FROM chat_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: Long): MessageEntity?

    @Query("SELECT * FROM chat_messages WHERE profileId = :profileId AND (cloudMessageId IS NULL OR cloudMessageId = '' OR cloudMessageId LIKE 'preview_%') AND text = :text ORDER BY timestamp DESC LIMIT 1")
    suspend fun findPendingLocalMessage(profileId: String, text: String): MessageEntity?

    @Query("SELECT * FROM chat_messages WHERE profileId = :profileId AND (cloudMessageId IS NULL OR cloudMessageId = '' OR cloudMessageId LIKE 'preview_%') AND text = :text AND timestamp >= :minTimestamp ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentPendingMessage(profileId: String, text: String, minTimestamp: Long): MessageEntity?

    @Query("DELETE FROM chat_messages WHERE profileId = :profileId AND (cloudMessageId IS NULL OR cloudMessageId = '' OR cloudMessageId LIKE 'preview_%') AND text = :text AND id != :keepId")
    suspend fun deleteDuplicatePendingMessages(profileId: String, text: String, keepId: Long)

    @Query("DELETE FROM chat_messages WHERE profileId = :profileId AND (cloudMessageId IS NULL OR cloudMessageId = '' OR cloudMessageId LIKE 'preview_%') AND text IN (SELECT text FROM chat_messages WHERE profileId = :profileId AND cloudMessageId IS NOT NULL AND cloudMessageId != '' AND NOT cloudMessageId LIKE 'preview_%')")
    suspend fun cleanupDuplicatePendingMessages(profileId: String)

    @Query("UPDATE chat_messages SET status = :status WHERE id = :id")
    suspend fun updateMessageStatusById(id: Long, status: String)

    @Transaction
    suspend fun insertMessage(message: MessageEntity): Long {
        val cleanCloudId = if (message.cloudMessageId.isNullOrBlank()) null else message.cloudMessageId
        val normalizedMsg = if (message.cloudMessageId != cleanCloudId) {
            message.copy(cloudMessageId = cleanCloudId)
        } else {
            message
        }

        // 1. If explicit positive primary key id is provided, check if it exists
        if (normalizedMsg.id > 0) {
            val existingById = getMessageById(normalizedMsg.id)
            if (existingById != null) {
                val updated = mergeEntityForReconcile(existingById, normalizedMsg, existingById.id)
                updateMessage(updated)
                return existingById.id
            }
        }

        // 2. If cloudMessageId is present, check if row exists by cloudMessageId
        if (cleanCloudId != null) {
            val existing = getMessageByCloudId(cleanCloudId)
            if (existing != null) {
                val updated = mergeEntityForReconcile(existing, normalizedMsg, existing.id)
                updateMessage(updated)
                return existing.id
            }

            // 3. Reconcile any unassigned or preview local message with matching text
            val pending = findPendingLocalMessage(normalizedMsg.profileId, normalizedMsg.text)
            if (pending != null) {
                val updated = mergeEntityForReconcile(pending, normalizedMsg, pending.id)
                updateMessage(updated)
                deleteDuplicatePendingMessages(normalizedMsg.profileId, normalizedMsg.text, pending.id)
                return pending.id
            }
        } else {
            // Deduplicate unassigned/optimistic local messages inserted within a close window (5s)
            val recentDuplicate = findRecentPendingMessage(
                normalizedMsg.profileId,
                normalizedMsg.text,
                normalizedMsg.timestamp - 5000L
            )
            if (recentDuplicate != null) {
                return recentDuplicate.id
            }
        }
        return insertRaw(normalizedMsg)
    }

    @Transaction
    suspend fun insertMessages(messages: List<MessageEntity>) {
        for (message in messages) {
            insertMessage(message)
        }
    }

    @Query("UPDATE chat_messages SET status = :status, deliveredAt = COALESCE(:deliveredAt, deliveredAt), readAt = COALESCE(:readAt, readAt) WHERE cloudMessageId = :cloudMessageId")
    suspend fun updateMessageStatus(cloudMessageId: String, status: String, deliveredAt: Long?, readAt: Long?)

    @Query("UPDATE chat_messages SET status = 'READ', readAt = :readTimestamp WHERE profileId = :profileId AND isFromUser = 0 AND status != 'READ'")
    suspend fun markMessagesAsRead(profileId: String, readTimestamp: Long)

    @Query("SELECT COUNT(*) FROM chat_messages WHERE profileId = :profileId AND isFromUser = 0 AND status != 'READ'")
    fun getUnreadCountForProfile(profileId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE isFromUser = 0 AND status != 'READ'")
    fun getAllUnreadCount(): Flow<Int>

    @Query("SELECT * FROM chat_messages GROUP BY profileId HAVING timestamp = MAX(timestamp) ORDER BY timestamp DESC")
    fun getRecentConversations(): Flow<List<MessageEntity>>

    private fun statusRank(status: String): Int = when (status.trim().uppercase()) {
        "READ" -> 3
        "DELIVERED" -> 2
        "SENT" -> 1
        "FAILED" -> 0
        else -> -1
    }

    private fun higherStatus(first: String, second: String): String {
        return if (statusRank(second) >= statusRank(first)) second else first
    }

    private fun isNetworkUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    private fun mergeEntityForReconcile(
        existing: MessageEntity,
        incoming: MessageEntity,
        targetId: Long
    ): MessageEntity {
        val ts = if (incoming.timestamp > 0) incoming.timestamp else existing.timestamp
        val mergedStatus = higherStatus(existing.status, incoming.status)
        val mergedMediaUrl = incoming.mediaUrl?.takeIf { isNetworkUrl(it) }
            ?: existing.mediaUrl?.takeIf { isNetworkUrl(it) }
            ?: incoming.mediaUrl?.takeIf { it.isNotBlank() }
            ?: existing.mediaUrl?.takeIf { it.isNotBlank() }
        val mergedCloudId = incoming.cloudMessageId?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("preview_") }
            ?: existing.cloudMessageId?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("preview_") }
            ?: incoming.cloudMessageId
            ?: existing.cloudMessageId

        return incoming.copy(
            id = targetId,
            timestamp = ts,
            status = mergedStatus,
            cloudMessageId = mergedCloudId,
            mediaUrl = mergedMediaUrl,
            deliveredAt = incoming.deliveredAt ?: existing.deliveredAt,
            readAt = incoming.readAt ?: existing.readAt
        )
    }

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()
}
