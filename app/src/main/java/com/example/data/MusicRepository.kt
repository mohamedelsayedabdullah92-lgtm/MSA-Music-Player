package com.example.data

import com.example.model.DspConfig
import com.example.model.EqPreset
import com.example.model.ParametricBandConfig
import com.example.model.RepeatMode
import com.example.model.SurroundMode
import kotlinx.coroutines.flow.Flow

class MusicRepository(private val dao: MusicDao) {
  val tracks: Flow<List<TrackEntity>> = dao.observeAllTracks()
  val settings: Flow<DspSettingsEntity?> = dao.observeSettings()
  val savedPresets: Flow<List<SavedEqPresetEntity>> = dao.observeSavedPresets()

  suspend fun upsertTracks(items: List<TrackEntity>) {
    if (items.isNotEmpty()) {
      dao.upsertTracks(items)
    }
  }

  suspend fun deleteTrack(trackId: String) {
    dao.deleteTrackById(trackId)
  }

  suspend fun getSettingsOnce(): DspSettingsEntity = dao.getSettingsOnce() ?: DspSettingsEntity()

  suspend fun saveSettings(entity: DspSettingsEntity) {
    dao.saveSettings(entity)
  }

  suspend fun savePreset(name: String, cfg: DspConfig): Long =
    dao.insertSavedPreset(
      SavedEqPresetEntity(
        name = name.trim().take(48),
        lowFreq = cfg.lowBand.freqHz,
        lowGain = cfg.lowBand.gainDb.coerceIn(-12f, 12f),
        lowQ = cfg.lowBand.q,
        midFreq = cfg.midBand.freqHz,
        midGain = cfg.midBand.gainDb.coerceIn(-12f, 12f),
        midQ = cfg.midBand.q,
        highFreq = cfg.highBand.freqHz,
        highGain = cfg.highBand.gainDb.coerceIn(-12f, 12f),
        highQ = cfg.highBand.q,
        graphicCsv = toGraphicCsv(cfg.graphicBands),
        loudnessEnabled = cfg.loudnessEnabled,
        surroundModeId = cfg.surroundMode.id,
        surroundIntensity = cfg.surroundIntensity.coerceIn(0f, 1f),
        stereoWidth = cfg.stereoWidth.coerceIn(0f, 2f),
        echoEnabled = cfg.echoEnabled,
        echoDelayMs = cfg.echoDelayMs.coerceIn(80f, 750f),
        echoFeedback = cfg.echoFeedback.coerceIn(0f, 0.75f),
        echoMix = cfg.echoMix.coerceIn(0f, 1f),
        bassBoostDb = cfg.bassBoostDb.coerceIn(-12f, 12f),
        trebleBoostDb = cfg.trebleBoostDb.coerceIn(-12f, 12f),
      )
    )

  suspend fun deleteSavedPreset(presetId: Long) {
    dao.deleteSavedPresetById(presetId)
  }

  fun applyPresetEntity(entity: SavedEqPresetEntity, base: DspConfig): DspConfig =
    base.copy(
      preset = EqPreset.CUSTOM,
      lowBand = ParametricBandConfig(entity.lowFreq, entity.lowGain.coerceIn(-12f, 12f), entity.lowQ),
      midBand = ParametricBandConfig(entity.midFreq, entity.midGain.coerceIn(-12f, 12f), entity.midQ),
      highBand = ParametricBandConfig(entity.highFreq, entity.highGain.coerceIn(-12f, 12f), entity.highQ),
      graphicBands = parseGraphicCsv(entity.graphicCsv),
      loudnessEnabled = entity.loudnessEnabled,
      surroundMode = SurroundMode.fromId(entity.surroundModeId),
      surroundIntensity = entity.surroundIntensity.coerceIn(0f, 1f),
      stereoWidth = entity.stereoWidth.coerceIn(0f, 2f),
      echoEnabled = entity.echoEnabled,
      echoDelayMs = entity.echoDelayMs.coerceIn(80f, 750f),
      echoFeedback = entity.echoFeedback.coerceIn(0f, 0.75f),
      echoMix = entity.echoMix.coerceIn(0f, 1f),
      bassBoostDb = entity.bassBoostDb.coerceIn(-12f, 12f),
      trebleBoostDb = entity.trebleBoostDb.coerceIn(-12f, 12f),
    )

  fun toDspConfig(entity: DspSettingsEntity): DspConfig {
    val preset = EqPreset.fromId(entity.presetId)
    val graphicList = parseGraphicCsv(entity.graphicCsv)
    return DspConfig(
      dspEnabled = entity.dspEnabled,
      preset = preset,
      lowBand = ParametricBandConfig(entity.lowFreq, entity.lowGain.coerceIn(-12f, 12f), entity.lowQ),
      midBand = ParametricBandConfig(entity.midFreq, entity.midGain.coerceIn(-12f, 12f), entity.midQ),
      highBand = ParametricBandConfig(entity.highFreq, entity.highGain.coerceIn(-12f, 12f), entity.highQ),
      graphicBands = graphicList,
      loudnessEnabled = entity.loudnessEnabled,
      surroundMode = SurroundMode.fromId(entity.surroundModeId),
      surroundIntensity = entity.surroundIntensity.coerceIn(0f, 1f),
      stereoWidth = entity.stereoWidth.coerceIn(0f, 2f),
      echoEnabled = entity.echoEnabled,
      echoDelayMs = entity.echoDelayMs.coerceIn(80f, 750f),
      echoFeedback = entity.echoFeedback.coerceIn(0f, 0.75f),
      echoMix = entity.echoMix.coerceIn(0f, 1f),
      bassBoostDb = entity.bassBoostDb.coerceIn(-12f, 12f),
      trebleBoostDb = entity.trebleBoostDb.coerceIn(-12f, 12f),
      volume = entity.volume.coerceIn(0f, 1f),
      shuffleEnabled = entity.shuffleEnabled,
      repeatMode = RepeatMode.fromId(entity.repeatModeId),
    )
  }

  companion object {
    fun parseGraphicCsv(csv: String): List<Float> {
      val parts = csv.split(",").mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-12f, 12f) }
      return if (parts.size == 10) parts else List(10) { 0f }
    }

    fun toGraphicCsv(bands: List<Float>): String =
      bands.take(10).joinToString(",") { String.format(java.util.Locale.US, "%.1f", it.coerceIn(-12f, 12f)) }
  }
}
