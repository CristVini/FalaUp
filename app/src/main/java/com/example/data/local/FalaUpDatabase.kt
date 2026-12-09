package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SessionRecordEntity::class,
        SavedPhraseEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FalaUpDatabase : RoomDatabase() {
    abstract fun dao(): FalaUpDao

    companion object {
        @Volatile
        private var instance: FalaUpDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN universe TEXT NOT NULL DEFAULT 'HEROES'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN hasChosenUniverse INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): FalaUpDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FalaUpDatabase::class.java,
                    "falaup_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
