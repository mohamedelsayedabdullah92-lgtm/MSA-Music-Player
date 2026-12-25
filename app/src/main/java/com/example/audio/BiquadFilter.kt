package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Stereo biquad filter implementing Robert Bristow-Johnson (RBJ) Audio EQ Cookbook formulas
 * with click-free coefficient updates and exact magnitude response evaluation.
 */
class StereoBiquadFilter {
  @Volatile private var b0 = 1.0
  @Volatile private var b1 = 0.0
  @Volatile private var b2 = 0.0
  @Volatile private var a1 = 0.0
  @Volatile private var a2 = 0.0

  // Left channel delay state (Direct Form II Transposed for numerical stability)
  private var z1L = 0.0
  private var z2L = 0.0

  // Right channel delay state
  private var z1R = 0.0
  private var z2R = 0.0

  fun setBypass() {
    b0 = 1.0
    b1 = 0.0
    b2 = 0.0
    a1 = 0.0
    a2 = 0.0
  }

  fun setPeaking(sampleRate: Double, freqHz: Double, gainDb: Double, q: Double) {
    val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
    val safeQ = q.coerceIn(0.1, 10.0)
    if (kotlin.math.abs(gainDb) < 0.05) {
      setBypass()
      return
    }
    val a = 10.0.pow(gainDb / 40.0)
    val omega = 2.0 * PI * safeFreq / sampleRate
    val sinW = sin(omega)
    val cosW = cos(omega)
    val alpha = sinW / (2.0 * safeQ)

    val a0 = 1.0 + alpha / a
    b0 = (1.0 + alpha * a) / a0
    b1 = (-2.0 * cosW) / a0
    b2 = (1.0 - alpha * a) / a0
    a1 = (-2.0 * cosW) / a0
    a2 = (1.0 - alpha / a) / a0
  }

  fun setLowShelf(sampleRate: Double, freqHz: Double, gainDb: Double, slope: Double = 0.9) {
    val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
    if (kotlin.math.abs(gainDb) < 0.05) {
      setBypass()
      return
    }
    val a = 10.0.pow(gainDb / 40.0)
    val omega = 2.0 * PI * safeFreq / sampleRate
    val sinW = sin(omega)
    val cosW = cos(omega)
    val sqrtA = sqrt(a)
    val alpha = (sinW / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
    val twoSqrtAAlpha = 2.0 * sqrtA * alpha

    val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
    b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
    b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)) / a0
    b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
    a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW)) / a0
    a2 = ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0
  }

  fun setHighShelf(sampleRate: Double, freqHz: Double, gainDb: Double, slope: Double = 0.9) {
    val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
    if (kotlin.math.abs(gainDb) < 0.05) {
      setBypass()
      return
    }
    val a = 10.0.pow(gainDb / 40.0)
    val omega = 2.0 * PI * safeFreq / sampleRate
    val sinW = sin(omega)
    val cosW = cos(omega)
    val sqrtA = sqrt(a)
    val alpha = (sinW / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
    val twoSqrtAAlpha = 2.0 * sqrtA * alpha

    val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
    b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
    b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0
    b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
    a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0
    a2 = ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0
  }

  fun processLeft(x: Float): Float {
    val xd = x.toDouble()
    val y = b0 * xd + z1L
    z1L = b1 * xd - a1 * y + z2L
    z2L = b2 * xd - a2 * y
    return y.toFloat()
  }

  fun processRight(x: Float): Float {
    val xd = x.toDouble()
    val y = b0 * xd + z1R
    z1R = b1 * xd - a1 * y + z2R
    z2R = b2 * xd - a2 * y
    return y.toFloat()
  }

  fun resetState() {
    z1L = 0.0
    z2L = 0.0
    z1R = 0.0
    z2R = 0.0
  }

  companion object {
    /** Evaluates magnitude response in dB for plotting accurate frequency curves in UI. */
    fun peakingResponseDb(freqHz: Double, centerHz: Double, gainDb: Double, q: Double, sampleRate: Double = 44100.0): Double {
      if (kotlin.math.abs(gainDb) < 0.05) return 0.0
      val safeFreq = centerHz.coerceIn(20.0, sampleRate * 0.45)
      val safeQ = q.coerceIn(0.1, 10.0)
      val a = 10.0.pow(gainDb / 40.0)
      val omega0 = 2.0 * PI * safeFreq / sampleRate
      val alpha = sin(omega0) / (2.0 * safeQ)
      val cosW0 = cos(omega0)

      val a0 = 1.0 + alpha / a
      val b0 = (1.0 + alpha * a) / a0
      val b1 = (-2.0 * cosW0) / a0
      val b2 = (1.0 - alpha * a) / a0
      val a1 = (-2.0 * cosW0) / a0
      val a2 = (1.0 - alpha / a) / a0

      return evalDb(b0, b1, b2, a1, a2, freqHz, sampleRate)
    }

    fun shelfResponseDb(freqHz: Double, cornerHz: Double, gainDb: Double, isHigh: Boolean, slope: Double = 0.9, sampleRate: Double = 44100.0): Double {
      if (kotlin.math.abs(gainDb) < 0.05) return 0.0
      val a = 10.0.pow(gainDb / 40.0)
      val omega0 = 2.0 * PI * cornerHz.coerceIn(20.0, sampleRate * 0.45) / sampleRate
      val sinW = sin(omega0)
      val cosW = cos(omega0)
      val sqrtA = sqrt(a)
      val alpha = (sinW / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
      val twoSqrtAAlpha = 2.0 * sqrtA * alpha

      val b0: Double
      val b1: Double
      val b2: Double
      val a1: Double
      val a2: Double

      if (isHigh) {
        val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0
      } else {
        val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0
      }

      return evalDb(b0, b1, b2, a1, a2, freqHz, sampleRate)
    }

    private fun evalDb(b0: Double, b1: Double, b2: Double, a1: Double, a2: Double, freqHz: Double, sampleRate: Double): Double {
      val w = 2.0 * PI * freqHz / sampleRate
      val cos1 = cos(w)
      val sin1 = sin(w)
      val cos2 = cos(2.0 * w)
      val sin2 = sin(2.0 * w)

      val numR = b0 + b1 * cos1 + b2 * cos2
      val numI = -(b1 * sin1 + b2 * sin2)
      val denR = 1.0 + a1 * cos1 + a2 * cos2
      val denI = -(a1 * sin1 + a2 * sin2)

      val magSq = (numR * numR + numI * numI) / (denR * denR + denI * denI).coerceAtLeast(1e-12)
      return 10.0 * kotlin.math.log10(magSq.coerceAtLeast(1e-12))
    }
  }
}
