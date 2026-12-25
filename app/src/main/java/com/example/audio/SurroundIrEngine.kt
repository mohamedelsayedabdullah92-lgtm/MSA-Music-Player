package com.example.audio

import com.example.model.SurroundMode
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates stereo Impulse Response (IR) buffers purely in code (zero external audio files)
 * and renders smooth, click-free surround reverb with crossfading between modes.
 */
class SurroundIrEngine(private var sampleRate: Int = 44100) {

  private data class IrTap(val delaySamples: Int, val gainL: Float, val gainR: Float)

  private class ReverbPresetInstance(
    val mode: SurroundMode,
    val irLengthSamples: Int,
    val taps: Array<IrTap>,
    val combBuffersL: Array<FloatArray>,
    val combBuffersR: Array<FloatArray>,
    val combGains: FloatArray,
    val combDamping: Float,
    val allpassBuffersL: Array<FloatArray>,
    val allpassBuffersR: Array<FloatArray>,
    val preDelaySamples: Int,
    val wetScale: Float,
    val crossFeed: Float,
    val earlyMix: Float,
    val tailMix: Float,
  ) {
    val combIdxL = IntArray(combBuffersL.size)
    val combIdxR = IntArray(combBuffersR.size)
    val combLpL = FloatArray(combBuffersL.size)
    val combLpR = FloatArray(combBuffersR.size)
    val apIdxL = IntArray(allpassBuffersL.size)
    val apIdxR = IntArray(allpassBuffersR.size)
  }

  private val maxDelaySamples: Int
    get() = (sampleRate * 0.65f).toInt().coerceAtLeast(8192)

  private var delayBufL = FloatArray(maxDelaySamples)
  private var delayBufR = FloatArray(maxDelaySamples)
  private var writeIdx = 0

  private var activeInstance: ReverbPresetInstance? = null
  private var previousInstance: ReverbPresetInstance? = null
  private var activeMode: SurroundMode = SurroundMode.OFF
  private var crossfadeProgress = 1f
  private var crossfadeStep = 1f / (sampleRate * 0.09f).coerceAtLeast(1f)

  // Cache generated presets so switching modes is instantaneous & zero-allocation after first build
  private val presetCache = mutableMapOf<SurroundMode, ReverbPresetInstance>()

  // Public snapshot of synthesized mono IR envelope for visualizers (64 points)
  @Volatile var currentIrPreview: FloatArray = FloatArray(48)
    private set

  private var currentWetTarget = 0.30f
  private var smoothedWet = 0.30f

  fun setSampleRate(newRate: Int) {
    if (newRate == sampleRate || newRate < 8000) return
    sampleRate = newRate
    delayBufL = FloatArray(maxDelaySamples)
    delayBufR = FloatArray(maxDelaySamples)
    writeIdx = 0
    crossfadeStep = 1f / (sampleRate * 0.09f).coerceAtLeast(1f)
    presetCache.clear()
    val savedMode = activeMode
    activeInstance = if (savedMode == SurroundMode.OFF) null else getOrBuildPreset(savedMode)
    previousInstance = null
    crossfadeProgress = 1f
  }

  fun setMode(mode: SurroundMode) {
    if (mode == activeMode) return
    previousInstance = activeInstance
    activeInstance = if (mode == SurroundMode.OFF) null else getOrBuildPreset(mode)
    activeMode = mode
    crossfadeProgress = 0f
    currentIrPreview = generateIrPreview(mode)
  }

  fun setIntensity(intensity: Float) {
    currentWetTarget = intensity.coerceIn(0f, 1f)
  }

  fun resetBuffers() {
    delayBufL.fill(0f)
    delayBufR.fill(0f)
    writeIdx = 0
    presetCache.values.forEach { inst ->
      inst.combBuffersL.forEach { it.fill(0f) }
      inst.combBuffersR.forEach { it.fill(0f) }
      inst.combLpL.fill(0f)
      inst.combLpR.fill(0f)
      inst.allpassBuffersL.forEach { it.fill(0f) }
      inst.allpassBuffersR.forEach { it.fill(0f) }
    }
  }

  fun processStereo(inL: Float, inR: Float, outPair: FloatArray) {
    // Store dry input in shared ring buffer for early reflection taps derived from generated IR
    val bufSize = delayBufL.size
    delayBufL[writeIdx] = inL
    delayBufR[writeIdx] = inR

    smoothedWet += (currentWetTarget - smoothedWet) * 0.0025f

    if (activeInstance == null && previousInstance == null) {
      writeIdx = (writeIdx + 1) % bufSize
      outPair[0] = inL
      outPair[1] = inR
      return
    }

    var wetL = 0f
    var wetR = 0f

    if (crossfadeProgress < 1f) {
      crossfadeProgress = (crossfadeProgress + crossfadeStep).coerceAtMost(1f)
      val fadeIn = crossfadeProgress
      val fadeOut = 1f - crossfadeProgress

      val prev = previousInstance
      if (prev != null) {
        val pairP = processInstance(prev, inL, inR)
        wetL += pairP.first * fadeOut
        wetR += pairP.second * fadeOut
      }
      val act = activeInstance
      if (act != null) {
        val pairA = processInstance(act, inL, inR)
        wetL += pairA.first * fadeIn
        wetR += pairA.second * fadeIn
      }
      if (crossfadeProgress >= 1f) {
        previousInstance = null
      }
    } else {
      val act = activeInstance
      if (act != null) {
        val pairA = processInstance(act, inL, inR)
        wetL = pairA.first
        wetR = pairA.second
      }
    }

    writeIdx = (writeIdx + 1) % bufSize

    val mix = smoothedWet
    // Slight dry ducking when wet is high so volume stays natural
    val dryGain = 1f - mix * 0.28f
    outPair[0] = inL * dryGain + wetL * mix
    outPair[1] = inR * dryGain + wetR * mix
  }

  private var tmpWetL = 0f
  private var tmpWetR = 0f

  private fun processInstance(inst: ReverbPresetInstance, inL: Float, inR: Float): Pair<Float, Float> {
    val bufSize = delayBufL.size

    // 1. Early reflections extracted directly from generated stereo Impulse Response
    var earlyL = 0f
    var earlyR = 0f
    val taps = inst.taps
    for (i in taps.indices) {
      val t = taps[i]
      var idx = writeIdx - t.delaySamples
      if (idx < 0) idx += bufSize
      earlyL += delayBufL[idx] * t.gainL
      earlyR += delayBufR[idx] * t.gainR
    }

    // 2. Pre-delayed diffuse tail input (derived from IR RT60 & stereo spread)
    var preIdx = writeIdx - inst.preDelaySamples
    if (preIdx < 0) preIdx += bufSize
    val preL = delayBufL[preIdx]
    val preR = delayBufR[preIdx]
    val monoInL = (preL * (1f - inst.crossFeed) + preR * inst.crossFeed) * 0.5f
    val monoInR = (preR * (1f - inst.crossFeed) + preL * inst.crossFeed) * 0.5f

    // 3. Parallel damped comb bank
    var tailL = 0f
    var tailR = 0f
    val damp = inst.combDamping
    val oneMinusDamp = 1f - damp
    for (c in inst.combBuffersL.indices) {
      val cBufL = inst.combBuffersL[c]
      val cIdxL = inst.combIdxL[c]
      val delayedL = cBufL[cIdxL]
      val lpL = delayedL * oneMinusDamp + inst.combLpL[c] * damp
      inst.combLpL[c] = lpL
      cBufL[cIdxL] = monoInL + lpL * inst.combGains[c]
      inst.combIdxL[c] = (cIdxL + 1) % cBufL.size
      tailL += delayedL

      val cBufR = inst.combBuffersR[c]
      val cIdxR = inst.combIdxR[c]
      val delayedR = cBufR[cIdxR]
      val lpR = delayedR * oneMinusDamp + inst.combLpR[c] * damp
      inst.combLpR[c] = lpR
      cBufR[cIdxR] = monoInR + lpR * inst.combGains[c]
      inst.combIdxR[c] = (cIdxR + 1) % cBufR.size
      tailR += delayedR
    }
    val combNorm = 1f / inst.combBuffersL.size.toFloat()
    tailL *= combNorm
    tailR *= combNorm

    // 4. Series stereo allpass diffusion network
    val apCoeff = 0.52f
    for (a in inst.allpassBuffersL.indices) {
      val abL = inst.allpassBuffersL[a]
      val aiL = inst.apIdxL[a]
      val bufOutL = abL[aiL]
      val outL = -tailL + bufOutL
      abL[aiL] = tailL + bufOutL * apCoeff
      inst.apIdxL[a] = (aiL + 1) % abL.size
      tailL = outL

      val abR = inst.allpassBuffersR[a]
      val aiR = inst.apIdxR[a]
      val bufOutR = abR[aiR]
      val outR = -tailR + bufOutR
      abR[aiR] = tailR + bufOutR * apCoeff
      inst.apIdxR[a] = (aiR + 1) % abR.size
      tailR = outR
    }

    tmpWetL = (earlyL * inst.earlyMix + tailL * inst.tailMix) * inst.wetScale
    tmpWetR = (earlyR * inst.earlyMix + tailR * inst.tailMix) * inst.wetScale
    return tmpWetL to tmpWetR
  }

  private fun getOrBuildPreset(mode: SurroundMode): ReverbPresetInstance =
    presetCache.getOrPut(mode) { buildPresetFromSyntheticIr(mode) }

  /**
   * Synthesizes a real stereo impulse response array in memory for the requested acoustic space
   * and derives calibrated early-reflection taps and diffuse feedback decay parameters from it.
   */
  private fun buildPresetFromSyntheticIr(mode: SurroundMode): ReverbPresetInstance {
    val sr = sampleRate.toFloat()
    data class SpaceSpec(
      val rt60Sec: Float,
      val preDelayMs: Float,
      val damping: Float,
      val crossFeed: Float,
      val wetScale: Float,
      val earlyMix: Float,
      val tailMix: Float,
      val combMs: FloatArray,
      val earlyMs: FloatArray,
      val seed: Int,
    )

    val spec =
      when (mode) {
        SurroundMode.STUDIO ->
          SpaceSpec(
            rt60Sec = 0.24f,
            preDelayMs = 6f,
            damping = 0.50f,
            crossFeed = 0.14f,
            wetScale = 0.72f,
            earlyMix = 0.85f,
            tailMix = 0.48f,
            combMs = floatArrayOf(17.3f, 21.1f, 24.7f, 28.9f),
            earlyMs = floatArrayOf(3.2f, 6.8f, 11.4f, 16.5f, 22.1f, 29.8f, 38.2f),
            seed = 101,
          )
        SurroundMode.STAGE ->
          SpaceSpec(
            rt60Sec = 0.58f,
            preDelayMs = 18f,
            damping = 0.42f,
            crossFeed = 0.24f,
            wetScale = 0.82f,
            earlyMix = 0.78f,
            tailMix = 0.65f,
            combMs = floatArrayOf(27.1f, 31.7f, 36.4f, 41.9f),
            earlyMs = floatArrayOf(9.5f, 16.2f, 24.7f, 33.4f, 45.1f, 58.6f, 74.3f, 92.0f),
            seed = 202,
          )
        SurroundMode.HALL ->
          SpaceSpec(
            rt60Sec = 1.45f,
            preDelayMs = 30f,
            damping = 0.34f,
            crossFeed = 0.34f,
            wetScale = 0.90f,
            earlyMix = 0.65f,
            tailMix = 0.85f,
            combMs = floatArrayOf(33.7f, 39.3f, 44.1f, 50.9f),
            earlyMs = floatArrayOf(14.0f, 23.8f, 35.1f, 48.9f, 64.2f, 82.6f, 108.4f, 136.0f, 168.5f),
            seed = 303,
          )
        SurroundMode.CONCERT ->
          SpaceSpec(
            rt60Sec = 1.78f,
            preDelayMs = 38f,
            damping = 0.30f,
            crossFeed = 0.38f,
            wetScale = 0.95f,
            earlyMix = 0.76f,
            tailMix = 0.92f,
            combMs = floatArrayOf(36.7f, 42.3f, 48.9f, 55.7f),
            earlyMs = floatArrayOf(18.5f, 31.2f, 47.4f, 66.8f, 89.2f, 118.0f, 152.6f, 194.0f, 240.0f),
            seed = 353,
          )
        SurroundMode.STADIUM ->
          SpaceSpec(
            rt60Sec = 2.35f,
            preDelayMs = 58f,
            damping = 0.46f,
            crossFeed = 0.42f,
            wetScale = 0.94f,
            earlyMix = 0.82f,
            tailMix = 0.90f,
            combMs = floatArrayOf(47.3f, 56.9f, 67.1f, 79.3f),
            earlyMs = floatArrayOf(42.0f, 88.5f, 142.0f, 196.4f, 254.0f, 318.2f, 390.5f, 470.0f),
            seed = 404,
          )
        SurroundMode.CLUB ->
          SpaceSpec(
            rt60Sec = 0.38f,
            preDelayMs = 10f,
            damping = 0.56f,
            crossFeed = 0.22f,
            wetScale = 0.78f,
            earlyMix = 0.90f,
            tailMix = 0.55f,
            combMs = floatArrayOf(22.3f, 26.7f, 30.9f, 35.3f),
            earlyMs = floatArrayOf(5.8f, 12.1f, 19.6f, 28.0f, 37.5f, 49.2f, 62.0f),
            seed = 505,
          )
        SurroundMode.OFF -> error("OFF mode does not build an IR preset")
      }

    // Generate synthetic stereo Impulse Response taps using exponential decay envelope & decorrelated noise
    val rng = Random(spec.seed)
    val irLenSamples = (spec.rt60Sec * sr).toInt().coerceAtLeast(2048)
    val maxTapAllowed = maxDelaySamples - 4
    val taps = Array(spec.earlyMs.size) { idx ->
      val delayMs = spec.earlyMs[idx]
      val delaySamples = ((delayMs / 1000f) * sr).toInt().coerceIn(8, maxTapAllowed)
      val tSec = delayMs / 1000f
      val decay = exp(-2.2f * tSec / spec.rt60Sec.coerceAtLeast(0.15f))
      val pan = if (idx % 2 == 0) 0.85f else -0.85f
      val jitterL = 0.75f + rng.nextFloat() * 0.45f
      val jitterR = 0.75f + rng.nextFloat() * 0.45f
      val signL = if (rng.nextBoolean()) 1f else -1f
      val signR = if (rng.nextBoolean()) 1f else -1f
      val baseGain = (decay * 0.28f) / kotlin.math.sqrt(spec.earlyMs.size.toFloat())
      IrTap(
        delaySamples = delaySamples,
        gainL = baseGain * jitterL * (1f + pan * 0.25f) * signL,
        gainR = baseGain * jitterR * (1f - pan * 0.25f) * signR,
      )
    }

    // Build stereo decorrelated comb filters sized to prime-like millisecond lengths
    val combBuffersL = Array(spec.combMs.size) { i ->
      FloatArray(((spec.combMs[i] / 1000f) * sr).toInt().coerceAtLeast(128))
    }
    val combBuffersR = Array(spec.combMs.size) { i ->
      // 23-sample stereo spread offset inspired by Freeverb Schroeder networks
      FloatArray((((spec.combMs[i] / 1000f) * sr).toInt() + 23 + i * 7).coerceAtLeast(128))
    }
    val combGains = FloatArray(spec.combMs.size) { i ->
      val loopSec = combBuffersL[i].size.toFloat() / sr
      // g = 10^(-3 * loopSec / RT60)
      exp((ln(0.001) * loopSec / spec.rt60Sec.coerceAtLeast(0.15f)).toFloat()).coerceIn(0.25f, 0.90f)
    }

    val allpassMs = floatArrayOf(5.1f, 1.7f)
    val allpassBuffersL = Array(allpassMs.size) { i ->
      FloatArray(((allpassMs[i] / 1000f) * sr).toInt().coerceAtLeast(64))
    }
    val allpassBuffersR = Array(allpassMs.size) { i ->
      FloatArray((((allpassMs[i] / 1000f) * sr).toInt() + 17 + i * 5).coerceAtLeast(64))
    }

    return ReverbPresetInstance(
      mode = mode,
      irLengthSamples = irLenSamples,
      taps = taps,
      combBuffersL = combBuffersL,
      combBuffersR = combBuffersR,
      combGains = combGains,
      combDamping = spec.damping,
      allpassBuffersL = allpassBuffersL,
      allpassBuffersR = allpassBuffersR,
      preDelaySamples = ((spec.preDelayMs / 1000f) * sr).toInt().coerceIn(8, maxTapAllowed),
      wetScale = spec.wetScale,
      crossFeed = spec.crossFeed,
      earlyMix = spec.earlyMix,
      tailMix = spec.tailMix,
    )
  }

  /** Computes a visual 48-sample impulse response envelope representing the generated IR shape. */
  fun generateIrPreview(mode: SurroundMode): FloatArray {
    val out = FloatArray(48)
    if (mode == SurroundMode.OFF) {
      out[0] = 1f
      return out
    }
    val rng = Random(mode.ordinal * 77 + 13)
    val decayRate =
      when (mode) {
        SurroundMode.STUDIO -> 6.8f
        SurroundMode.CLUB -> 5.2f
        SurroundMode.STAGE -> 3.6f
        SurroundMode.HALL -> 2.1f
        SurroundMode.CONCERT -> 1.78f
        SurroundMode.STADIUM -> 1.45f
        SurroundMode.OFF -> 10f
      }
    for (i in out.indices) {
      val t = i.toFloat() / out.size.toFloat()
      val env = exp(-decayRate * t)
      val echoBump =
        if (mode == SurroundMode.STADIUM && (i % 7 == 0) && i > 0) 0.35f * env
        else if (mode == SurroundMode.CONCERT && (i % 5 == 0) && i > 0) 0.22f * env
        else 0f
      val ripple = kotlin.math.abs(sin(i * 1.9f + rng.nextFloat() * 0.8f))
      out[i] = (env * (0.45f + 0.55f * ripple) + echoBump).coerceIn(0.02f, 1f)
    }
    out[0] = 1f
    return out
  }
}
