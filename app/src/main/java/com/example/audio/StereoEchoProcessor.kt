package com.example.audio

/**
 * Real-time stereo damped feedback Echo delay line with subtle ping-pong spread
 * and click-free parameter smoothing (delay time, feedback, wet mix, enable toggle).
 */
class StereoEchoProcessor(private var sampleRate: Int = 44100) {
  private val maxDelayMs = 820f
  private var bufLen = ((maxDelayMs / 1000f) * sampleRate).toInt().coerceAtLeast(16384)
  private var bufL = FloatArray(bufLen)
  private var bufR = FloatArray(bufLen)
  private var writeIdx = 0

  // One-pole low-pass damping state inside feedback loop for warm analog-style echo tails
  private var lpL = 0f
  private var lpR = 0f

  @Volatile private var targetEnabled = false
  @Volatile private var targetDelaySamples = (0.28f * sampleRate).coerceIn(256f, (bufLen - 64).toFloat())
  @Volatile private var targetFeedback = 0.35f
  @Volatile private var targetMix = 0.32f

  private var smoothedDelaySamples = targetDelaySamples
  private var smoothedFeedback = targetFeedback
  private var smoothedMix = 0f

  fun setSampleRate(newRate: Int) {
    if (newRate == sampleRate || newRate < 8000) return
    sampleRate = newRate
    bufLen = ((maxDelayMs / 1000f) * sampleRate).toInt().coerceAtLeast(16384)
    bufL = FloatArray(bufLen)
    bufR = FloatArray(bufLen)
    writeIdx = 0
    lpL = 0f
    lpR = 0f
    smoothedDelaySamples = smoothedDelaySamples.coerceIn(256f, (bufLen - 64).toFloat())
  }

  fun updateParams(enabled: Boolean, delayMs: Float, feedback: Float, mix: Float) {
    targetEnabled = enabled
    targetDelaySamples = ((delayMs.coerceIn(80f, 750f) / 1000f) * sampleRate)
      .coerceIn(256f, (bufLen - 64).toFloat())
    targetFeedback = feedback.coerceIn(0f, 0.75f)
    targetMix = if (enabled) mix.coerceIn(0f, 1f) else 0f
  }

  fun resetBuffers() {
    bufL.fill(0f)
    bufR.fill(0f)
    writeIdx = 0
    lpL = 0f
    lpR = 0f
  }

  fun processStereo(inL: Float, inR: Float, outPair: FloatArray) {
    // Smoothly ramp parameters so dragging Echo sliders never pops or clicks
    smoothedDelaySamples += (targetDelaySamples - smoothedDelaySamples) * 0.002f
    smoothedFeedback += (targetFeedback - smoothedFeedback) * 0.003f
    smoothedMix += (targetMix - smoothedMix) * 0.003f

    if (!targetEnabled && smoothedMix < 0.001f) {
      bufL[writeIdx] = 0f
      bufR[writeIdx] = 0f
      writeIdx = (writeIdx + 1) % bufLen
      outPair[0] = inL
      outPair[1] = inR
      return
    }

    // Read linearly interpolated delay tap with slight stereo offset for lush width
    val delayedL = readInterpolated(bufL, smoothedDelaySamples)
    val delayedR = readInterpolated(bufR, (smoothedDelaySamples * 1.06f).coerceAtMost((bufLen - 32).toFloat()))

    // Warm low-pass damping inside feedback path so repeats fade naturally like a tape/car echo
    lpL = lpL * 0.42f + delayedL * 0.58f
    lpR = lpR * 0.42f + delayedR * 0.58f

    // Cross-feed slightly (ping-pong touch) for rich spacious car cabin depth
    val fb = smoothedFeedback
    bufL[writeIdx] = (inL + (lpL * 0.78f + lpR * 0.22f) * fb).coerceIn(-2.5f, 2.5f)
    bufR[writeIdx] = (inR + (lpR * 0.78f + lpL * 0.22f) * fb).coerceIn(-2.5f, 2.5f)

    writeIdx = (writeIdx + 1) % bufLen

    val wet = smoothedMix
    outPair[0] = inL + delayedL * wet * 0.72f
    outPair[1] = inR + delayedR * wet * 0.72f
  }

  private fun readInterpolated(buffer: FloatArray, delaySamples: Float): Float {
    var readPos = writeIdx - delaySamples
    while (readPos < 0f) readPos += bufLen
    val idx0 = readPos.toInt() % bufLen
    val idx1 = (idx0 + 1) % bufLen
    val frac = readPos - readPos.toInt()
    return buffer[idx0] * (1f - frac) + buffer[idx1] * frac
  }
}
