package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PilotProfileEntity::class,
        MechInstanceEntity::class,
        OwnedModuleEntity::class,
        MissionProgressEntity::class,
        GameSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TitanDatabase : RoomDatabase() {
    abstract fun titanDao(): TitanDao

    companion object {
        @Volatile
        private var INSTANCE: TitanDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pilot_profile ADD COLUMN lastSavedEpochMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pilot_profile ADD COLUMN lastProcessedRunId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mission_progress ADD COLUMN completedCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): TitanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TitanDatabase::class.java,
                    "titan_last_pilot.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
