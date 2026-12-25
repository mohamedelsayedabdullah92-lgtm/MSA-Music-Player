package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight 256-point Radix-2 Cooley-Tukey FFT spectrum analyzer for real-time car-deck
 * glowing frequency bars with peak hold indicators and L/R VU level metering.
 */
class SpectrumFftAnalyzer(private val bandCount: Int = 24) {
  private val fftSize = 256
  private val real = FloatArray(fftSize)
  private val imag = FloatArray(fftSize)
  private val window = FloatArray(fftSize) { i ->
    (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
  }

  private val smoothBands = FloatArray(bandCount)
  private val peakBands = FloatArray(bandCount)
  private val peakHoldTimers = IntArray(bandCount)

  private var sampleCursor = 0
  private var accumL = 0f
  private var accumR = 0f
  private var accumCount = 0

  @Volatile var vuLeft: Float = 0f
    private set
  @Volatile var vuRight: Float = 0f
    private set

  private var lastCallbackMs = 0L

  fun pushStereo(
    left: Float,
    right: Float,
    onFrame: (bands: FloatArray, peaks: FloatArray, vuL: Float, vuR: Float) -> Unit,
  ) {
    val mono = (left + right) * 0.5f
    real[sampleCursor] = mono * window[sampleCursor]
    imag[sampleCursor] = 0f
    sampleCursor++

    accumL += left * left
    accumR += right * right
    accumCount++

    if (sampleCursor >= fftSize) {
      sampleCursor = 0
      val now = android.os.SystemClock.elapsedRealtime()
      if (now - lastCallbackMs >= 32L) { // ~30 fps UI refresh cap
        lastCallbackMs = now
        val rmsL = sqrt(accumL / accumCount.coerceAtLeast(1)).coerceIn(0f, 1f)
        val rmsR = sqrt(accumR / accumCount.coerceAtLeast(1)).coerceIn(0f, 1f)
        vuLeft = (vuLeft * 0.55f + rmsL * 1.45f * 0.45f).coerceIn(0f, 1f)
        vuRight = (vuRight * 0.55f + rmsR * 1.45f * 0.45f).coerceIn(0f, 1f)
        accumL = 0f
        accumR = 0f
        accumCount = 0

        computeFft()
        updateBands()
        onFrame(smoothBands.copyOf(), peakBands.copyOf(), vuLeft, vuRight)
      } else {
        accumL = 0f
        accumR = 0f
        accumCount = 0
      }
    }
  }

  fun decayToZero(onFrame: (bands: FloatArray, peaks: FloatArray, vuL: Float, vuR: Float) -> Unit) {
    var anyActive = false
    for (i in 0 until bandCount) {
      smoothBands[i] *= 0.80f
      if (smoothBands[i] < 0.01f) smoothBands[i] = 0f else anyActive = true
      peakBands[i] = (peakBands[i] - 0.03f).coerceAtLeast(0f)
      if (peakBands[i] > 0.01f) anyActive = true
    }
    vuLeft = (vuLeft * 0.78f).let { if (it < 0.01f) 0f else it }
    vuRight = (vuRight * 0.78f).let { if (it < 0.01f) 0f else it }
    if (anyActive || vuLeft > 0f || vuRight > 0f) {
      onFrame(smoothBands.copyOf(), peakBands.copyOf(), vuLeft, vuRight)
    }
  }

  private fun computeFft() {
    var j = 0
    for (i in 1 until fftSize) {
      var bit = fftSize shr 1
      while (j and bit != 0) {
        j = j xor bit
        bit = bit shr 1
      }
      j = j xor bit
      if (i < j) {
        val tr = real[i]
        real[i] = real[j]
        real[j] = tr
        val ti = imag[i]
        imag[i] = imag[j]
        imag[j] = ti
      }
    }

    var len = 2
    while (len <= fftSize) {
      val ang = -2.0 * PI / len
      val wLenR = cos(ang).toFloat()
      val wLenI = sin(ang).toFloat()
      var i = 0
      while (i < fftSize) {
        var wr = 1f
        var wi = 0f
        val half = len shr 1
        for (k in 0 until half) {
          val ur = real[i + k]
          val ui = imag[i + k]
          val vr = real[i + k + half] * wr - imag[i + k + half] * wi
          val vi = real[i + k + half] * wi + imag[i + k + half] * wr
          real[i + k] = ur + vr
          imag[i + k] = ui + vi
          real[i + k + half] = ur - vr
          imag[i + k + half] = ui - vi
          val nextWr = wr * wLenR - wi * wLenI
          wi = wr * wLenI + wi * wLenR
          wr = nextWr
        }
        i += len
      }
      len = len shl 1
    }
  }

  private fun updateBands() {
    val half = fftSize / 2
    for (b in 0 until bandCount) {
      // Logarithmic bin grouping across 1..120 for pleasing musical spectrum distribution
      val startFrac = b.toFloat() / bandCount
      val endFrac = (b + 1).toFloat() / bandCount
      val startBin = (1 + (startFrac * startFrac) * (half - 6)).toInt().coerceIn(1, half - 2)
      val endBin = (1 + (endFrac * endFrac) * (half - 6)).toInt().coerceIn(startBin + 1, half - 1)

      var maxMag = 0f
      for (k in startBin..endBin) {
        val mag = sqrt(real[k] * real[k] + imag[k] * imag[k]) / (fftSize * 0.25f)
        if (mag > maxMag) maxMag = mag
      }

      // Slight high-frequency tilt compensation so treble bars look lively like a VFD analyzer
      val tilt = 1f + (b.toFloat() / bandCount) * 1.45f
      val dbLike = ((log10((maxMag * tilt + 0.004f).toDouble()) + 2.4) / 2.4).toFloat().coerceIn(0f, 1f)
      val target = dbLike * dbLike * 1.15f

      val current = smoothBands[b]
      val smoothed =
        if (target > current) current * 0.28f + target * 0.72f
        else current * 0.78f + target * 0.22f
      smoothBands[b] = smoothed.coerceIn(0f, 1f)

      if (smoothBands[b] >= peakBands[b]) {
        peakBands[b] = smoothBands[b]
        peakHoldTimers[b] = 10
      } else if (peakHoldTimers[b] > 0) {
        peakHoldTimers[b]--
      } else {
        peakBands[b] = (peakBands[b] - 0.028f).coerceAtLeast(smoothBands[b])
      }
    }
  }
}
