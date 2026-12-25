package com.example.model

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ImportedEqProfile(
  val name: String,
  val lowBand: ParametricBandConfig,
  val midBand: ParametricBandConfig,
  val highBand: ParametricBandConfig,
  val graphicBands: List<Float>,
  val loudnessEnabled: Boolean,
  val surroundMode: SurroundMode,
  val surroundIntensity: Float,
  val stereoWidth: Float,
  val echoEnabled: Boolean,
  val echoDelayMs: Float,
  val echoFeedback: Float,
  val echoMix: Float,
  val bassBoostDb: Float = 0f,
  val trebleBoostDb: Float = 0f,
) {
  fun applyTo(base: DspConfig): DspConfig = base.copy(
    preset = EqPreset.CUSTOM,
    lowBand = lowBand,
    midBand = midBand,
    highBand = highBand,
    graphicBands = graphicBands,
    loudnessEnabled = loudnessEnabled,
    surroundMode = surroundMode,
    surroundIntensity = surroundIntensity,
    stereoWidth = stereoWidth,
    echoEnabled = echoEnabled,
    echoDelayMs = echoDelayMs,
    echoFeedback = echoFeedback,
    echoMix = echoMix,
    bassBoostDb = bassBoostDb,
    trebleBoostDb = trebleBoostDb,
  )
}

/**
 * Encodes and decodes full EQ/DSP profiles into human-readable share text containing a compact
 * Base64URL JSON token (`MSA-EQ1:...`) so users can share presets over WhatsApp, Telegram, or SMS.
 */
object EqShareCodec {
  private const val PREFIX = "MSA-EQ1:"

  fun encodeShareText(name: String, cfg: DspConfig, isArabic: Boolean = true): String {
    val presetName = if (cfg.preset == EqPreset.TARAB && !isArabic) "Tarab" else cfg.preset.displayName
    val cleanName = name.trim().ifEmpty {
      if (isArabic) "إعداد $presetName" else "$presetName Preset"
    }
    val token = encodeToken(cleanName, cfg)
    val loudText = if (cfg.loudnessEnabled) {
      if (isArabic) "تشغيل" else "ON"
    } else {
      if (isArabic) "إيقاف" else "OFF"
    }
    val surrText = if (cfg.surroundMode == SurroundMode.OFF) {
      if (isArabic) "إيقاف" else "OFF"
    } else {
      val sName = if (isArabic) cfg.surroundMode.displayName else when (cfg.surroundMode) {
        SurroundMode.OFF -> "OFF"
        SurroundMode.STUDIO -> "Studio"
        SurroundMode.STAGE -> "Stage"
        SurroundMode.HALL -> "Hall"
        SurroundMode.CONCERT -> "CONCERT"
        SurroundMode.STADIUM -> "Stadium"
        SurroundMode.CLUB -> "Club"
      }
      "$sName (${(cfg.surroundIntensity * 100).toInt()}%)"
    }
    val echoText = if (cfg.echoEnabled) {
      val on = if (isArabic) "تشغيل" else "ON"
      "$on (${cfg.echoDelayMs.toInt()}ms / ${(cfg.echoMix * 100).toInt()}%)"
    } else {
      if (isArabic) "إيقاف" else "OFF"
    }

    return buildString {
      if (isArabic) {
        appendLine("إعداد معادل الصوت - MSA PLAYER")
        appendLine("الاسم: $cleanName")
      } else {
        appendLine("EQ Preset - MSA PLAYER")
        appendLine("Name: $cleanName")
      }
      appendLine(
        String.format(
          Locale.US,
          "EQ: L %s %+.1fdB | M %s %+.1fdB | H %s %+.1fdB",
          FormatUtils.formatFreqShort(cfg.lowBand.freqHz),
          cfg.lowBand.gainDb,
          FormatUtils.formatFreqShort(cfg.midBand.freqHz),
          cfg.midBand.gainDb,
          FormatUtils.formatFreqShort(cfg.highBand.freqHz),
          cfg.highBand.gainDb,
        )
      )
      if (isArabic) {
        appendLine(
          String.format(
            Locale.US,
            "البيز: %+.1fdB | التريبل: %+.1fdB",
            cfg.bassBoostDb,
            cfg.trebleBoostDb,
          )
        )
        appendLine("LOUD: $loudText | محيطي: $surrText | صدى: $echoText")
        appendLine()
        appendLine("لاستيراد الإعداد انسخ الكود التالي:")
      } else {
        appendLine(
          String.format(
            Locale.US,
            "Bass: %+.1fdB | Treble: %+.1fdB",
            cfg.bassBoostDb,
            cfg.trebleBoostDb,
          )
        )
        appendLine("LOUD: $loudText | Surround: $surrText | Echo: $echoText")
        appendLine()
        appendLine("To import this preset, copy the code below:")
      }
      append(token)
    }
  }

  fun encodeToken(name: String, cfg: DspConfig): String {
    val json = JSONObject().apply {
      put("v", 1)
      put("n", name.trim().take(48))
      put("lf", cfg.lowBand.freqHz)
      put("lg", round1(cfg.lowBand.gainDb))
      put("lq", round2(cfg.lowBand.q))
      put("mf", cfg.midBand.freqHz)
      put("mg", round1(cfg.midBand.gainDb))
      put("mq", round2(cfg.midBand.q))
      put("hf", cfg.highBand.freqHz)
      put("hg", round1(cfg.highBand.gainDb))
      put("hq", round2(cfg.highBand.q))
      put("g", JSONArray().apply {
        for (i in 0 until 10) put(round1(cfg.graphicBands.getOrElse(i) { 0f }))
      })
      put("ld", cfg.loudnessEnabled)
      put("sm", cfg.surroundMode.id)
      put("si", round2(cfg.surroundIntensity))
      put("sw", round2(cfg.stereoWidth))
      put("ee", cfg.echoEnabled)
      put("ed", cfg.echoDelayMs.toInt())
      put("ef", round2(cfg.echoFeedback))
      put("em", round2(cfg.echoMix))
      put("bb", round1(cfg.bassBoostDb))
      put("tb", round1(cfg.trebleBoostDb))
    }
    val encoded = Base64.encodeToString(
      json.toString().toByteArray(StandardCharsets.UTF_8),
      Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
    return "$PREFIX$encoded"
  }

  fun decodeFromText(rawText: String): ImportedEqProfile? {
    val idx = rawText.indexOf(PREFIX)
    if (idx < 0) return null
    val afterPrefix = rawText.substring(idx + PREFIX.length).trim()
    val token = afterPrefix.takeWhile { it.isLetterOrDigit() || it == '-' || it == '_' || it == '=' }
    if (token.isEmpty()) return null

    return try {
      val bytes = Base64.decode(token, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
      val json = JSONObject(String(bytes, StandardCharsets.UTF_8))

      val gArr = json.optJSONArray("g")
      val graphic = if (gArr != null && gArr.length() == 10) {
        List(10) { i -> gArr.optDouble(i, 0.0).toFloat().coerceIn(-12f, 12f) }
      } else {
        List(10) { 0f }
      }

      val name = json.optString("n", "إعداد مستورد").trim().ifEmpty { "إعداد مستورد" }.take(48)

      ImportedEqProfile(
        name = name,
        lowBand = ParametricBandConfig(
          freqHz = nearest(json.optInt("lf", 80), DspConfig.LOW_FREQS),
          gainDb = json.optDouble("lg", 0.0).toFloat().coerceIn(-12f, 12f),
          q = nearestFloat(json.optDouble("lq", 0.59).toFloat(), DspConfig.Q_VALUES),
        ),
        midBand = ParametricBandConfig(
          freqHz = nearest(json.optInt("mf", 1000), DspConfig.MID_FREQS),
          gainDb = json.optDouble("mg", 0.0).toFloat().coerceIn(-12f, 12f),
          q = nearestFloat(json.optDouble("mq", 0.59).toFloat(), DspConfig.Q_VALUES),
        ),
        highBand = ParametricBandConfig(
          freqHz = nearest(json.optInt("hf", 10000), DspConfig.HIGH_FREQS),
          gainDb = json.optDouble("hg", 0.0).toFloat().coerceIn(-12f, 12f),
          q = nearestFloat(json.optDouble("hq", 0.59).toFloat(), DspConfig.Q_VALUES),
        ),
        graphicBands = graphic,
        loudnessEnabled = json.optBoolean("ld", false),
        surroundMode = SurroundMode.fromId(json.optString("sm", SurroundMode.OFF.id)),
        surroundIntensity = json.optDouble("si", 0.30).toFloat().coerceIn(0f, 1f),
        stereoWidth = json.optDouble("sw", 1.0).toFloat().coerceIn(0f, 2f),
        echoEnabled = json.optBoolean("ee", false),
        echoDelayMs = json.optDouble("ed", 280.0).toFloat().coerceIn(80f, 750f),
        echoFeedback = json.optDouble("ef", 0.35).toFloat().coerceIn(0f, 0.75f),
        echoMix = json.optDouble("em", 0.32).toFloat().coerceIn(0f, 1f),
        bassBoostDb = json.optDouble("bb", 0.0).toFloat().coerceIn(-12f, 12f),
        trebleBoostDb = json.optDouble("tb", 0.0).toFloat().coerceIn(-12f, 12f),
      )
    } catch (_: Exception) {
      null
    }
  }

  private fun nearest(value: Int, options: List<Int>): Int =
    options.minByOrNull { kotlin.math.abs(it - value) } ?: options.first()

  private fun nearestFloat(value: Float, options: List<Float>): Float =
    options.minByOrNull { kotlin.math.abs(it - value) } ?: options.first()

  private fun round1(v: Float): Double = kotlin.math.round(v * 10.0) / 10.0
  private fun round2(v: Float): Double = kotlin.math.round(v * 100.0) / 100.0
}
