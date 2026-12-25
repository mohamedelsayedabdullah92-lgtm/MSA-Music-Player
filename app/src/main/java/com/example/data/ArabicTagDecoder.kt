package com.example.data

import java.nio.charset.Charset

/**
 * Cleans ID3 / media metadata strings and repairs common legacy Arabic encoding issues
 * (Windows-1256 / CP1256 bytes mistakenly decoded as ISO-8859-1).
 */
object ArabicTagDecoder {
  private val cp1256: Charset? =
    try {
      Charset.forName("windows-1256")
    } catch (_: Exception) {
      null
    }

  private val iso88591: Charset = Charsets.ISO_8859_1

  fun clean(raw: String?): String? {
    val trimmed = raw?.trim()?.replace('\u0000', ' ')?.trim().orEmpty()
    if (trimmed.isEmpty()) return null

    // If string already contains proper Arabic Unicode block characters, trust it
    val hasArabic = trimmed.any { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFEFF' }
    if (hasArabic) return trimmed

    // Check if characters look like CP1256 / UTF-8 mojibake inside ISO-8859-1 range
    val highLatinCount = trimmed.count { it.code in 0xC0..0xFF }
    if (highLatinCount >= 2 && trimmed.all { it.code <= 0xFF }) {
      val rawBytes = trimmed.toByteArray(iso88591)

      // First try UTF-8 interpretation
      val utf8Candidate = String(rawBytes, Charsets.UTF_8)
      if (utf8Candidate.any { it in '\u0600'..'\u06FF' } && !utf8Candidate.contains('\uFFFD')) {
        return utf8Candidate.trim()
      }

      // Then try Windows-1256 (common in older Arabic MP3 ID3v1 tags)
      if (cp1256 != null) {
        val cpCandidate = String(rawBytes, cp1256)
        if (cpCandidate.any { it in '\u0600'..'\u06FF' }) {
          return cpCandidate.trim()
        }
      }
    }

    return trimmed
  }

  fun parseTrackNumber(raw: String?): Int {
    if (raw.isNullOrBlank()) return 0
    val numericPart = raw.trim().substringBefore('/').substringBefore(' ').trim()
    return numericPart.toIntOrNull()?.coerceAtLeast(0) ?: 0
  }
}
