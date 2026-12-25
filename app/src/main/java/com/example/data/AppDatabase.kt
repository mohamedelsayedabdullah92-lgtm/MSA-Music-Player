package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [TrackEntity::class, DspSettingsEntity::class, SavedEqPresetEntity::class],
  version = 7,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun musicDao(): MusicDao

  companion object {
    @Volatile private var INSTANCE: AppDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN echoEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN echoDelayMs REAL NOT NULL DEFAULT 280.0")
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN echoFeedback REAL NOT NULL DEFAULT 0.35")
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN echoMix REAL NOT NULL DEFAULT 0.32")
      }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN themeModeId TEXT NOT NULL DEFAULT 'DARK_GLASS'")
      }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS saved_eq_presets (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            name TEXT NOT NULL,
            lowFreq INTEGER NOT NULL,
            lowGain REAL NOT NULL,
            lowQ REAL NOT NULL,
            midFreq INTEGER NOT NULL,
            midGain REAL NOT NULL,
            midQ REAL NOT NULL,
            highFreq INTEGER NOT NULL,
            highGain REAL NOT NULL,
            highQ REAL NOT NULL,
            graphicCsv TEXT NOT NULL,
            loudnessEnabled INTEGER NOT NULL,
            surroundModeId TEXT NOT NULL,
            surroundIntensity REAL NOT NULL,
            stereoWidth REAL NOT NULL,
            echoEnabled INTEGER NOT NULL,
            echoDelayMs REAL NOT NULL,
            echoFeedback REAL NOT NULL,
            echoMix REAL NOT NULL,
            createdAt INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN languageId TEXT NOT NULL DEFAULT 'ar'")
      }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN bassBoostDb REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN trebleBoostDb REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE saved_eq_presets ADD COLUMN bassBoostDb REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE saved_eq_presets ADD COLUMN trebleBoostDb REAL NOT NULL DEFAULT 0.0")
      }
    }

    private val MIGRATION_6_7 = object : Migration(6, 7) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE dsp_settings ADD COLUMN dspEnabled INTEGER NOT NULL DEFAULT 1")
      }
    }

    fun getInstance(context: Context): AppDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "cassette6600.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
