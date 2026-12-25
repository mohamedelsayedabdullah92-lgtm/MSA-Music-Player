package com.example.model

enum class AppThemeMode(
  val id: String,
  val displayName: String,
) {
  DARK_GLASS("DARK_GLASS", "زجاجي داكن"),
  AMOLED("AMOLED", "AMOLED"),
  LIGHT("LIGHT", "فاتح");

  fun next(): AppThemeMode =
    when (this) {
      DARK_GLASS -> AMOLED
      AMOLED -> LIGHT
      LIGHT -> DARK_GLASS
    }

  companion object {
    fun fromId(id: String): AppThemeMode = entries.firstOrNull { it.id == id } ?: DARK_GLASS
  }
}

enum class AppLanguage(val code: String, val nativeName: String) {
  AR("ar", "العربية"),
  EN("en", "English");

  fun toggle(): AppLanguage = if (this == AR) EN else AR

  companion object {
    fun fromCode(code: String): AppLanguage =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AR
  }
}

enum class EqPreset(
  val id: String,
  val displayName: String,
  val isCycleMode: Boolean,
  val lowDb: Float,
  val midDb: Float,
  val highDb: Float,
  val graphicBands: List<Float>,
) {
  SUPER_BASS(
    id = "SUPER_BASS",
    displayName = "SUPER BASS",
    isCycleMode = true,
    lowDb = 9f,
    midDb = 0f,
    highDb = 2f,
    graphicBands = listOf(8f, 6.5f, 4f, 1.5f, 0f, -0.5f, 0f, 1f, 2f, 2.5f),
  ),
  POWERFUL(
    id = "POWERFUL",
    displayName = "POWERFUL",
    isCycleMode = true,
    lowDb = 6f,
    midDb = 2f,
    highDb = 5f,
    graphicBands = listOf(6f, 5f, 3f, 1f, 1.5f, 2f, 2.5f, 3.5f, 4.5f, 5f),
  ),
  NATURAL(
    id = "NATURAL",
    displayName = "NATURAL",
    isCycleMode = true,
    lowDb = 3f,
    midDb = 0f,
    highDb = 2f,
    graphicBands = listOf(2.5f, 2f, 1f, 0f, 0f, 0f, 0.5f, 1f, 1.5f, 2f),
  ),
  VOCAL(
    id = "VOCAL",
    displayName = "VOCAL",
    isCycleMode = true,
    lowDb = -2f,
    midDb = 5f,
    highDb = 1f,
    graphicBands = listOf(-2.5f, -2f, -1f, 1f, 3.5f, 5f, 4f, 2f, 1f, 0f),
  ),
  FLAT(
    id = "FLAT",
    displayName = "FLAT",
    isCycleMode = true,
    lowDb = 0f,
    midDb = 0f,
    highDb = 0f,
    graphicBands = List(10) { 0f },
  ),
  CUSTOM(
    id = "CUSTOM",
    displayName = "CUSTOM",
    isCycleMode = true,
    lowDb = 0f,
    midDb = 0f,
    highDb = 0f,
    graphicBands = List(10) { 0f },
  ),
  ROCK(
    id = "ROCK",
    displayName = "Rock",
    isCycleMode = false,
    lowDb = 5f,
    midDb = -2f,
    highDb = 6f,
    graphicBands = listOf(5f, 4f, 2.5f, -1f, -2f, -1f, 2f, 4f, 5.5f, 6f),
  ),
  POP(
    id = "POP",
    displayName = "Pop",
    isCycleMode = false,
    lowDb = 3f,
    midDb = 3f,
    highDb = 4f,
    graphicBands = listOf(2f, 3f, 2.5f, 1f, 2f, 3f, 2.5f, 3f, 4f, 3f),
  ),
  JAZZ(
    id = "JAZZ",
    displayName = "Jazz",
    isCycleMode = false,
    lowDb = 3f,
    midDb = 1f,
    highDb = 3f,
    graphicBands = listOf(3.5f, 2.5f, 1.5f, 2f, -1f, -1f, 1f, 2f, 3f, 3.5f),
  ),
  CLASSICAL(
    id = "CLASSICAL",
    displayName = "Classical",
    isCycleMode = false,
    lowDb = 2f,
    midDb = -1f,
    highDb = 4f,
    graphicBands = listOf(3f, 2f, 1f, 0f, -1f, -0.5f, 1f, 2.5f, 3.5f, 4.5f),
  ),
  TARAB(
    id = "TARAB",
    displayName = "طرب",
    isCycleMode = false,
    lowDb = 4f,
    midDb = 4.5f,
    highDb = 2.5f,
    graphicBands = listOf(4f, 3.5f, 2f, 2.5f, 4.5f, 5f, 3.5f, 2f, 2.5f, 1.5f),
  );

  companion object {
    val cycleOrder: List<EqPreset> = entries.filter { it.isCycleMode }
    val extraPresets: List<EqPreset> = entries.filter { !it.isCycleMode }

    fun fromId(id: String): EqPreset = entries.firstOrNull { it.id == id } ?: NATURAL
  }
}

enum class SurroundMode(
  val id: String,
  val displayName: String,
  val description: String,
) {
  OFF("OFF", "OFF", "صوت أصلي مباشر بدون تأثيرات"),
  STUDIO("STUDIO", "استوديو", "صدى قصير وصوت مركز وواضح"),
  STAGE("STAGE", "مسرح", "انعكاسات متوسطة وعمق صوتي متوازن"),
  HALL("HALL", "صالة حفلات", "صدى أطول وصوت واسع غامر"),
  CONCERT("CONCERT", "CONCERT", "حفل موسيقي حي بصوت مسرحي واسع وحضور واضح"),
  STADIUM("STADIUM", "ملعب", "تأخير واضح وصدى طويل ممتد"),
  CLUB("CLUB", "نادي", "باص قوي وصدى قصير إيقاعي");

  companion object {
    fun fromId(id: String): SurroundMode = entries.firstOrNull { it.id == id } ?: OFF
  }
}

enum class RepeatMode(val id: String, val label: String) {
  OFF("OFF", "إيقاف التكرار"),
  ALL("ALL", "تكرار الكل"),
  ONE("ONE", "تكرار الأغنية");

  fun next(): RepeatMode =
    when (this) {
      OFF -> ALL
      ALL -> ONE
      ONE -> OFF
    }

  companion object {
    fun fromId(id: String): RepeatMode = entries.firstOrNull { it.id == id } ?: OFF
  }
}

enum class LibraryTab(val label: String) {
  ALL("كل الأغاني"),
  FOLDERS("الفولدرات"),
  ARTISTS("المغنيين"),
  ALBUMS("الألبومات"),
}

enum class ScopeType {
  ALL,
  FOLDER,
  ARTIST,
  ALBUM,
}

data class PlaybackScope(
  val type: ScopeType = ScopeType.ALL,
  val key: String = "",
  val label: String = "كل الأغاني",
)

data class ParametricBandConfig(
  val freqHz: Int,
  val gainDb: Float,
  val q: Float,
)

data class DspConfig(
  val dspEnabled: Boolean = true,
  val preset: EqPreset = EqPreset.NATURAL,
  val lowBand: ParametricBandConfig = ParametricBandConfig(80, EqPreset.NATURAL.lowDb, 0.59f),
  val midBand: ParametricBandConfig = ParametricBandConfig(1000, EqPreset.NATURAL.midDb, 0.59f),
  val highBand: ParametricBandConfig = ParametricBandConfig(10000, EqPreset.NATURAL.highDb, 0.59f),
  val graphicBands: List<Float> = EqPreset.NATURAL.graphicBands,
  val bassBoostDb: Float = 0f, // Dedicated low-shelf tone control (-12..+12 dB)
  val trebleBoostDb: Float = 0f, // Dedicated high-shelf tone control (-12..+12 dB)
  val loudnessEnabled: Boolean = true,
  val surroundMode: SurroundMode = SurroundMode.OFF,
  val surroundIntensity: Float = 0.30f, // Starts at 30% as requested
  val stereoWidth: Float = 1.0f, // 0f..2f (100% default)
  val echoEnabled: Boolean = false,
  val echoDelayMs: Float = 280f, // 80..750 ms
  val echoFeedback: Float = 0.35f, // 0..0.75
  val echoMix: Float = 0.32f, // 0..1
  val volume: Float = 0.85f,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.OFF,
) {
  /**
   * Computes automatic pre-amp attenuation (in dB, <= 0) to prevent clipping when EQ bands,
   * bass/treble tone controls, loudness compensation, or club bass boost raise overall gain.
   */
  fun computeAutoAttenuationDb(): Float {
    if (!dspEnabled) return 0f
    val peakParam = maxOf(0f, lowBand.gainDb, midBand.gainDb, highBand.gainDb)
    val peakGraphic = graphicBands.maxOrNull()?.coerceAtLeast(0f) ?: 0f
    // Estimate overlap boost rather than naive full sum so sound stays energetic & clean
    val combinedEqBoost = maxOf(peakParam, peakGraphic) + 0.32f * minOf(peakParam, peakGraphic)
    val toneBoost = maxOf(0f, bassBoostDb, trebleBoostDb) * 0.55f
    val loudnessBoost = if (loudnessEnabled) 3.5f * (1f - (volume * 0.45f)).coerceIn(0.3f, 1f) else 0f
    val clubBoost = if (surroundMode == SurroundMode.CLUB) 4.0f * surroundIntensity else 0f
    val echoHeadroom = if (echoEnabled) 1.5f * echoMix else 0f
    val totalEstimatedBoost = combinedEqBoost + toneBoost + loudnessBoost + clubBoost + echoHeadroom
    return if (totalEstimatedBoost > 1.5f) {
      -(totalEstimatedBoost - 1.0f).coerceAtMost(16.0f)
    } else {
      0f
    }
  }

  companion object {
    val LOW_FREQS = listOf(40, 80, 100, 160)
    val MID_FREQS = listOf(200, 500, 1000, 2000)
    val HIGH_FREQS = listOf(3150, 8000, 10000, 12500)
    val Q_VALUES = listOf(0.35f, 0.59f, 0.95f, 1.15f)
    val GRAPHIC_FREQS = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    val GRAPHIC_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
  }
}

object FormatUtils {
  fun formatFreqHz(hz: Int): String =
    if (hz >= 1000) {
      val k = hz / 1000.0
      if (k == k.toInt().toDouble()) "${k.toInt()} kHz"
      else String.format(java.util.Locale.US, "%.2f kHz", k).trimEnd('0').trimEnd('.')
        .let { if (it.endsWith("kHz")) it else "$it kHz" }
    } else {
      "$hz Hz"
    }

  fun formatFreqShort(hz: Int): String =
    if (hz >= 1000) {
      val k = hz / 1000.0
      if (k == k.toInt().toDouble()) "${k.toInt()}K"
      else if (hz == 3150) "3.15K"
      else if (hz == 12500) "12.5K"
      else String.format(java.util.Locale.US, "%.1fK", k)
    } else {
      "$hz"
    }

  fun formatDb(db: Float): String {
    val rounded = kotlin.math.round(db * 2f) / 2f
    val sign = if (rounded > 0f) "+" else ""
    return if (rounded == rounded.toInt().toFloat()) {
      "$sign${rounded.toInt()} dB"
    } else {
      String.format(java.util.Locale.US, "%s%.1f dB", sign, rounded)
    }
  }

  fun formatDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
  }

  fun formatQ(q: Float): String = String.format(java.util.Locale.US, "%.2f", q)
}
