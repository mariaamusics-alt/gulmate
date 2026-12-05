package com.example.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Add shieldedPhotoUrls column to user_profile
        db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `shieldedPhotoUrls` TEXT NOT NULL DEFAULT ''")

        // Add additionalPhotoUrls and shieldedPhotoUrls to matrimony_profiles
        db.execSQL("ALTER TABLE `matrimony_profiles` ADD COLUMN `additionalPhotoUrls` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `matrimony_profiles` ADD COLUMN `shieldedPhotoUrls` TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `additionalPhotoUrls` TEXT NOT NULL DEFAULT ''")
    }
}
