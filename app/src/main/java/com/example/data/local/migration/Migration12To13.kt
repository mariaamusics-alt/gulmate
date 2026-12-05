package com.example.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Add photo privacy shield fields to user_profile
        db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `isPhotoLocked` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `allowedViewerUids` TEXT NOT NULL DEFAULT ''")

        // Add photo privacy shield fields to matrimony_profiles
        db.execSQL("ALTER TABLE `matrimony_profiles` ADD COLUMN `isPhotoLocked` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `matrimony_profiles` ADD COLUMN `allowedViewerUids` TEXT NOT NULL DEFAULT ''")
    }
}
