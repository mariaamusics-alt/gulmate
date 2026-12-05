package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chat_messages",
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["cloudMessageId"], unique = true)
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val senderName: String,
    val text: String,
    val isFromUser: Boolean,
    val messageType: String = "TEXT", // "TEXT", "VOICE_NOTE", "CALL_LOG"
    val audioDurationSeconds: Int = 0,
    val mediaUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val cloudMessageId: String? = null,
    val conversationId: String = "",
    val senderUid: String = "",
    val receiverUid: String = "",
    val status: String = "SENT", // "SENT", "DELIVERED", "READ", "FAILED"
    val deliveredAt: Long? = null,
    val readAt: Long? = null
)
