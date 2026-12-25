package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
  @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
  fun observeAllTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
  suspend fun getAllTracksOnce(): List<TrackEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTracks(tracks: List<TrackEntity>)

  @Query("DELETE FROM tracks WHERE id = :trackId")
  suspend fun deleteTrackById(trackId: String)

  @Query("SELECT * FROM dsp_settings WHERE id = 1")
  fun observeSettings(): Flow<DspSettingsEntity?>

  @Query("SELECT * FROM dsp_settings WHERE id = 1")
  suspend fun getSettingsOnce(): DspSettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveSettings(settings: DspSettingsEntity)

  @Query("SELECT * FROM saved_eq_presets ORDER BY createdAt DESC")
  fun observeSavedPresets(): Flow<List<SavedEqPresetEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSavedPreset(preset: SavedEqPresetEntity): Long

  @Query("DELETE FROM saved_eq_presets WHERE id = :presetId")
  suspend fun deleteSavedPresetById(presetId: Long)
}
