package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.migration.MIGRATION_10_11
import com.example.data.local.migration.MIGRATION_11_12
import com.example.data.local.migration.MIGRATION_12_13
import com.example.data.local.migration.MIGRATION_13_14
import com.example.data.local.migration.MIGRATION_14_15

@Database(
    entities = [
        UserProfileEntity::class,
        MatrimonyProfileEntity::class,
        MessageEntity::class
    ],
    version = 15,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun matrimonyProfileDao(): MatrimonyProfileDao
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "bandhan_matrimony.db"
                )
                    .addMigrations(MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
