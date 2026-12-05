package com.example.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Create temporary table matching MessageEntity v11 with nullable cloudMessageId
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `chat_messages_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` TEXT NOT NULL,
                `senderName` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `isFromUser` INTEGER NOT NULL,
                `messageType` TEXT NOT NULL,
                `audioDurationSeconds` INTEGER NOT NULL,
                `timestamp` INTEGER NOT NULL,
                `cloudMessageId` TEXT,
                `conversationId` TEXT NOT NULL,
                `senderUid` TEXT NOT NULL,
                `receiverUid` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `deliveredAt` INTEGER,
                `readAt` INTEGER
            )
            """.trimIndent()
        )

        // 2. Transfer data and deduplicate:
        // For non-empty cloudMessageId, keep the latest row (MAX(id)).
        // For empty or null cloudMessageId (local/pending messages), preserve all rows.
        // Empty strings are normalized to NULL so the upcoming unique index treats them distinctly.
        db.execSQL(
            """
            INSERT INTO `chat_messages_new` (
                `id`, `profileId`, `senderName`, `text`, `isFromUser`, `messageType`,
                `audioDurationSeconds`, `timestamp`, `cloudMessageId`, `conversationId`,
                `senderUid`, `receiverUid`, `status`, `deliveredAt`, `readAt`
            )
            SELECT
                `id`, `profileId`, `senderName`, `text`, `isFromUser`, `messageType`,
                `audioDurationSeconds`, `timestamp`,
                CASE WHEN `cloudMessageId` IS NULL OR `cloudMessageId` = '' THEN NULL ELSE `cloudMessageId` END,
                `conversationId`, `senderUid`, `receiverUid`, `status`, `deliveredAt`, `readAt`
            FROM `chat_messages`
            WHERE `cloudMessageId` IS NULL OR `cloudMessageId` = '' OR `id` IN (
                SELECT MAX(`id`) FROM `chat_messages`
                WHERE `cloudMessageId` IS NOT NULL AND `cloudMessageId` != ''
                GROUP BY `cloudMessageId`
            )
            """.trimIndent()
        )

        // 3. Drop old table and rename new table to chat_messages
        db.execSQL("DROP TABLE `chat_messages`")
        db.execSQL("ALTER TABLE `chat_messages_new` RENAME TO `chat_messages`")

        // 4. Recreate indices: profileId index and unique cloudMessageId index
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_profileId` ON `chat_messages` (`profileId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_chat_messages_cloudMessageId` ON `chat_messages` (`cloudMessageId`)")
    }
}
