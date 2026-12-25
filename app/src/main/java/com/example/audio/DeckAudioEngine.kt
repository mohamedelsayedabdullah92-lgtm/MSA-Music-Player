package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import com.example.model.DspConfig
import com.example.model.SurroundMode
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.pow
import kotlin.math.tanh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioEngineState(
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val autoAttenuationDb: Float = 0f,
  val spectrumBands: FloatArray = FloatArray(24),
  val peakBands: FloatArray = FloatArray(24),
  val vuLeft: Float = 0f,
  val vuRight: Float = 0f,
  val irPreview: FloatArray = FloatArray(48),
  val errorMessage: String? = null,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is AudioEngineState) return false
    return isPlaying == other.isPlaying &&
      isBuffering == other.isBuffering &&
      positionMs == other.positionMs &&
      durationMs == other.durationMs &&
      autoAttenuationDb == other.autoAttenuationDb &&
      vuLeft == other.vuLeft &&
      vuRight == other.vuRight &&
      errorMessage == other.errorMessage &&
      spectrumBands.contentEquals(other.spectrumBands) &&
      peakBands.contentEquals(other.peakBands) &&
      irPreview.contentEquals(other.irPreview)
  }

  override fun hashCode(): Int {
    var result = isPlaying.hashCode()
    result = 31 * result + positionMs.hashCode()
    result = 31 * result + durationMs.hashCode()
    result = 31 * result + spectrumBands.contentHashCode()
    return result
  }
}

/**
 * Dedicated local audio decoding & real-time DSP engine using MediaExtractor + MediaCodec ->
 * custom float stereo DSP chain -> AudioTrack. Supports MP3, WAV, M4A with zero server uploads.
 */
class DeckAudioEngine(
  private val context: Context,
  private val onTrackCompleted: () -> Unit,
  private val onStateSyncRequested: (() -> Unit)? = null,
) {
  private val _state = MutableStateFlow(AudioEngineState())
  val state: StateFlow<AudioEngineState> = _state.asStateFlow()

  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private var focusRequest: AudioFocusRequest? = null
  @Volatile private var hasAudioFocus = false
  @Volatile private var resumeOnFocusGain = false
  @Volatile private var targetDuckGain = 1.0f

  private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
    when (focusChange) {
      AudioManager.AUDIOFOCUS_GAIN -> {
        hasAudioFocus = true
        targetDuckGain = 1.0f
        if (resumeOnFocusGain && workerThread?.isAlive == true && paused.get()) {
          resumeOnFocusGain = false
          paused.set(false)
          _state.value = _state.value.copy(isPlaying = true)
          onStateSyncRequested?.invoke()
        }
      }
      AudioManager.AUDIOFOCUS_LOSS -> {
        hasAudioFocus = false
        resumeOnFocusGain = false
        targetDuckGain = 1.0f
        if (workerThread?.isAlive == true && !paused.get()) {
          paused.set(true)
          _state.value = _state.value.copy(isPlaying = false)
          decayAnalyzer()
          onStateSyncRequested?.invoke()
        }
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        hasAudioFocus = false
        targetDuckGain = 1.0f
        if (workerThread?.isAlive == true && !paused.get()) {
          resumeOnFocusGain = true
          paused.set(true)
          _state.value = _state.value.copy(isPlaying = false)
          decayAnalyzer()
          onStateSyncRequested?.invoke()
        }
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        targetDuckGain = 0.22f
      }
    }
  }

  @Volatile private var dspConfig: DspConfig = DspConfig()
  @Volatile private var dspDirty = true
  private var lastDspEnabled = true

  private val paramLow = StereoBiquadFilter()
  private val paramMid = StereoBiquadFilter()
  private val paramHigh = StereoBiquadFilter()
  private val graphicFilters = Array(10) { StereoBiquadFilter() }
  private val loudnessLow = StereoBiquadFilter()
  private val loudnessHigh = StereoBiquadFilter()
  private val bassToneFilter = StereoBiquadFilter()
  private val trebleToneFilter = StereoBiquadFilter()
  private val clubBassFilter = StereoBiquadFilter()
  private val surroundEngine = SurroundIrEngine(44100)
  private val echoProcessor = StereoEchoProcessor(44100)
  private val spectrumAnalyzer = SpectrumFftAnalyzer(24)

  private val stopSignal = AtomicBoolean(false)
  private val paused = AtomicBoolean(false)
  private val pendingSeekMs = AtomicLong(-1L)
  private val generationCounter = AtomicLong(0L)

  private var workerThread: Thread? = null
  private var wakeLock: PowerManager.WakeLock? = null

  private var smoothedPreAmpGain = 1.0f
  private var smoothedVolume = 0.85f
  private var smoothedDuckGain = 1.0f
  private var smoothedWidth = 1.0f

  private val surroundPair = FloatArray(2)

  init {
    _state.value = _state.value.copy(irPreview = surroundEngine.generateIrPreview(dspConfig.surroundMode))
  }

  fun updateDspConfig(newConfig: DspConfig) {
    dspConfig = newConfig
    dspDirty = true
    val attenDb = newConfig.computeAutoAttenuationDb()
    _state.value = _state.value.copy(
      autoAttenuationDb = attenDb,
      irPreview = surroundEngine.generateIrPreview(newConfig.surroundMode),
    )
  }

  fun isTrackLoaded(): Boolean = workerThread?.isAlive == true

  fun playUri(uri: Uri, startPositionMs: Long = 0L) {
    stopInternal(resetPosition = false, abandonFocus = false)
    if (!requestAudioFocus()) {
      _state.value = _state.value.copy(
        isPlaying = false,
        isBuffering = false,
        positionMs = startPositionMs,
        errorMessage = "تعذر الحصول على أولوية الصوت حالياً",
      )
      onStateSyncRequested?.invoke()
      return
    }
    targetDuckGain = 1.0f
    resumeOnFocusGain = false

    val myGen = generationCounter.incrementAndGet()
    stopSignal.set(false)
    paused.set(false)
    pendingSeekMs.set(if (startPositionMs > 0L) startPositionMs else -1L)

    _state.value = _state.value.copy(
      isPlaying = true,
      isBuffering = true,
      positionMs = startPositionMs,
      errorMessage = null,
    )
    onStateSyncRequested?.invoke()

    val thread = Thread({
      acquireWakeLock()
      try {
        runDecodeAndDspLoop(uri, myGen)
      } catch (e: Exception) {
        if (generationCounter.get() == myGen && !stopSignal.get()) {
          abandonAudioFocus()
          _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = false,
            errorMessage = "تعذر تشغيل الملف الصوتي (${e.localizedMessage ?: "صيغة غير مدعومة"})",
          )
          onStateSyncRequested?.invoke()
        }
      } finally {
        releaseWakeLock()
        if (generationCounter.get() == myGen) {
          decayAnalyzer()
        }
      }
    }, "DeckAudioDSP-$myGen").apply {
      priority = Thread.MAX_PRIORITY
      isDaemon = true
    }

    workerThread = thread
    thread.start()
  }

  fun togglePlayPause() {
    if (workerThread?.isAlive == true) {
      if (paused.get()) {
        resume()
      } else {
        pause()
      }
    }
  }

  fun pause(abandonFocus: Boolean = true) {
    resumeOnFocusGain = false
    if (workerThread?.isAlive == true) {
      paused.set(true)
      _state.value = _state.value.copy(isPlaying = false)
      decayAnalyzer()
    }
    if (abandonFocus) {
      abandonAudioFocus()
    }
    onStateSyncRequested?.invoke()
  }

  fun resume() {
    if (workerThread?.isAlive == true) {
      if (!requestAudioFocus()) {
        return
      }
      targetDuckGain = 1.0f
      resumeOnFocusGain = false
      paused.set(false)
      _state.value = _state.value.copy(isPlaying = true)
      onStateSyncRequested?.invoke()
    }
  }

  fun seekTo(positionMs: Long) {
    val safeMs = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
    pendingSeekMs.set(safeMs)
    _state.value = _state.value.copy(positionMs = safeMs)
    onStateSyncRequested?.invoke()
  }

  fun stop() {
    stopInternal(resetPosition = true, abandonFocus = true)
    onStateSyncRequested?.invoke()
  }

  private fun stopInternal(resetPosition: Boolean, abandonFocus: Boolean = true) {
    stopSignal.set(true)
    paused.set(false)
    generationCounter.incrementAndGet()
    val prev = workerThread
    workerThread = null
    if (prev != null && prev !== Thread.currentThread()) {
      prev.interrupt()
      try {
        prev.join(250)
      } catch (_: InterruptedException) {}
    }
    if (abandonFocus) {
      resumeOnFocusGain = false
      abandonAudioFocus()
    }
    if (resetPosition) {
      _state.value = _state.value.copy(
        isPlaying = false,
        isBuffering = false,
        positionMs = 0L,
        spectrumBands = FloatArray(24),
        peakBands = FloatArray(24),
        vuLeft = 0f,
        vuRight = 0f,
      )
    }
  }

  fun release() {
    stopInternal(resetPosition = true, abandonFocus = true)
    releaseWakeLock()
  }

  private fun decayAnalyzer() {
    spectrumAnalyzer.decayToZero { bands, peaks, vuL, vuR ->
      _state.value = _state.value.copy(
        spectrumBands = bands,
        peakBands = peaks,
        vuLeft = vuL,
        vuRight = vuR,
      )
    }
  }

  private fun applyDspParameters(sampleRate: Int) {
    val cfg = dspConfig
    val sr = sampleRate.toDouble()

    // 3-Band Parametric EQ
    paramLow.setPeaking(sr, cfg.lowBand.freqHz.toDouble(), cfg.lowBand.gainDb.toDouble(), cfg.lowBand.q.toDouble())
    paramMid.setPeaking(sr, cfg.midBand.freqHz.toDouble(), cfg.midBand.gainDb.toDouble(), cfg.midBand.q.toDouble())
    paramHigh.setPeaking(sr, cfg.highBand.freqHz.toDouble(), cfg.highBand.gainDb.toDouble(), cfg.highBand.q.toDouble())

    // 10-Band Graphic EQ
    for (i in 0 until 10) {
      val gain = cfg.graphicBands.getOrElse(i) { 0f }.toDouble()
      val freq = DspConfig.GRAPHIC_FREQS[i].toDouble()
      graphicFilters[i].setPeaking(sr, freq, gain, 1.41)
    }

    // Loudness contour (dynamic Fletcher-Munson compensation, slightly gentler at full volume)
    val loudScale = if (cfg.loudnessEnabled) (1.0 - cfg.volume * 0.42).coerceIn(0.35, 1.0) else 0.0
    loudnessLow.setLowShelf(sr, 75.0, 5.5 * loudScale, 0.85)
    loudnessHigh.setHighShelf(sr, 9500.0, 3.8 * loudScale, 0.85)

    // Dedicated independent Bass & Treble tone shelf controls
    bassToneFilter.setLowShelf(sr, 100.0, cfg.bassBoostDb.toDouble(), 0.707)
    trebleToneFilter.setHighShelf(sr, 8000.0, cfg.trebleBoostDb.toDouble(), 0.707)

    // Club mode extra punchy sub-bass contour scaled by surround intensity
    val clubBassDb = if (cfg.surroundMode == SurroundMode.CLUB) 4.5 * cfg.surroundIntensity else 0.0
    clubBassFilter.setLowShelf(sr, 85.0, clubBassDb, 0.9)

    // Surround IR engine
    surroundEngine.setSampleRate(sampleRate)
    surroundEngine.setMode(cfg.surroundMode)
    surroundEngine.setIntensity(cfg.surroundIntensity)

    // Stereo damped Echo processor
    echoProcessor.setSampleRate(sampleRate)
    echoProcessor.updateParams(
      enabled = cfg.echoEnabled,
      delayMs = cfg.echoDelayMs,
      feedback = cfg.echoFeedback,
      mix = cfg.echoMix,
    )

    dspDirty = false
  }

  private fun runDecodeAndDspLoop(uri: Uri, myGen: Long) {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    var audioTrack: AudioTrack? = null

    try {
      extractor.setDataSource(context, uri, null)

      var trackIndex = -1
      var format: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val f = extractor.getTrackFormat(i)
        val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("audio/")) {
          trackIndex = i
          format = f
          break
        }
      }

      if (trackIndex < 0 || format == null) {
        throw IllegalStateException("لم يتم العثور على مسار صوتي")
      }

      extractor.selectTrack(trackIndex)
      val mime = format.getString(MediaFormat.KEY_MIME)!!
      val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
      val durationMs = (durationUs / 1000L).coerceAtLeast(0L)

      var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
      var channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
      var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

      codec = MediaCodec.createDecoderByType(mime)
      codec.configure(format, null, null, 0)
      codec.start()

      // Reset filter states on new track start so old tail doesn't bleed in
      paramLow.resetState()
      paramMid.resetState()
      paramHigh.resetState()
      graphicFilters.forEach { it.resetState() }
      loudnessLow.resetState()
      loudnessHigh.resetState()
      bassToneFilter.resetState()
      trebleToneFilter.resetState()
      clubBassFilter.resetState()
      surroundEngine.resetBuffers()
      echoProcessor.resetBuffers()
      lastDspEnabled = dspConfig.dspEnabled
      applyDspParameters(sampleRate)

      fun createAudioTrack(sr: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
          sr,
          AudioFormat.CHANNEL_OUT_STEREO,
          AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8192)
        val bufBytes = (minBuf * 2).coerceAtLeast(16384)
        return AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sr)
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
              .build()
          )
          .setBufferSizeInBytes(bufBytes)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
          .also { it.play() }
      }

      audioTrack = createAudioTrack(sampleRate)

      _state.value = _state.value.copy(
        isBuffering = false,
        durationMs = durationMs,
        isPlaying = !paused.get(),
      )
      onStateSyncRequested?.invoke()

      val info = MediaCodec.BufferInfo()
      var inputDone = false
      var outputDone = false
      var lastPositionReportMs = 0L
      var outPcm = ShortArray(4096)

      while (!outputDone && !stopSignal.get() && generationCounter.get() == myGen) {
        // Handle pause smoothly without dropping AudioTrack
        if (paused.get()) {
          try {
            audioTrack?.pause()
          } catch (_: Exception) {}
          while (paused.get() && !stopSignal.get() && generationCounter.get() == myGen) {
            val seekReq = pendingSeekMs.get()
            if (seekReq >= 0L) {
              // Update UI position immediately; apply real seek when resumed or flush right away
              _state.value = _state.value.copy(positionMs = seekReq)
            }
            decayAnalyzer()
            try {
              Thread.sleep(40)
            } catch (_: InterruptedException) {
              break
            }
          }
          if (stopSignal.get() || generationCounter.get() != myGen) break
          try {
            audioTrack?.play()
          } catch (_: Exception) {}
        }

        // Handle pending seek instantaneously
        val seekTargetMs = pendingSeekMs.getAndSet(-1L)
        if (seekTargetMs >= 0L) {
          extractor.seekTo(seekTargetMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
          codec.flush()
          audioTrack?.flush()
          surroundEngine.resetBuffers()
          echoProcessor.resetBuffers()
          inputDone = false
          outputDone = false
        }

        // Feed compressed audio into MediaCodec
        if (!inputDone) {
          val inIndex = codec.dequeueInputBuffer(10_000L)
          if (inIndex >= 0) {
            val inBuf = codec.getInputBuffer(inIndex)
            if (inBuf != null) {
              val sampleSize = extractor.readSampleData(inBuf, 0)
              if (sampleSize < 0) {
                codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputDone = true
              } else {
                codec.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                extractor.advance()
              }
            }
          }
        }

        // Drain decoded PCM from MediaCodec, process through DSP chain, write to AudioTrack
        val outIndex = codec.dequeueOutputBuffer(info, 10_000L)
        when {
          outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            val outFmt = codec.outputFormat
            val newSr = if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else sampleRate
            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
              channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
              pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
            }
            if (newSr != sampleRate && newSr >= 8000) {
              sampleRate = newSr
              try {
                audioTrack?.stop()
                audioTrack?.release()
              } catch (_: Exception) {}
              audioTrack = createAudioTrack(sampleRate)
              dspDirty = true
            }
          }

          outIndex >= 0 -> {
            val outBuf = codec.getOutputBuffer(outIndex)
            if (outBuf != null && info.size > 0) {
              outBuf.position(info.offset)
              outBuf.limit(info.offset + info.size)
              outBuf.order(ByteOrder.LITTLE_ENDIAN)

              if (dspDirty) {
                applyDspParameters(sampleRate)
              }

              val cfg = dspConfig
              val dspActive = cfg.dspEnabled
              if (dspActive && !lastDspEnabled) {
                // Clear stale filter/echo/surround states when resuming DSP so no old tail bursts out
                paramLow.resetState()
                paramMid.resetState()
                paramHigh.resetState()
                graphicFilters.forEach { it.resetState() }
                loudnessLow.resetState()
                loudnessHigh.resetState()
                bassToneFilter.resetState()
                trebleToneFilter.resetState()
                clubBassFilter.resetState()
                surroundEngine.resetBuffers()
                echoProcessor.resetBuffers()
              }
              lastDspEnabled = dspActive

              val targetPreAmpDb = cfg.computeAutoAttenuationDb()
              val targetPreAmpLin = 10.0.pow(targetPreAmpDb / 20.0).toFloat()
              val targetVol = cfg.volume.coerceIn(0f, 1f)
              val targetWidth = if (dspActive) cfg.stereoWidth.coerceIn(0f, 2f) else 1.0f

              val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
              val bytesPerSample = if (isFloat) 4 else 2
              val totalFrames = info.size / (bytesPerSample * channelCount.coerceAtLeast(1))
              val neededShorts = totalFrames * 2
              if (outPcm.size < neededShorts) {
                outPcm = ShortArray(neededShorts)
              }

              var outPos = 0
              for (frame in 0 until totalFrames) {
                var sL: Float
                var sR: Float
                if (isFloat) {
                  sL = outBuf.float
                  sR = if (channelCount >= 2) outBuf.float else sL
                  for (extra in 2 until channelCount) outBuf.float
                } else {
                  sL = outBuf.short / 32768f
                  sR = if (channelCount >= 2) outBuf.short / 32768f else sL
                  for (extra in 2 until channelCount) outBuf.short
                }

                // Smooth parameter ramps (zipper-free audio)
                smoothedPreAmpGain += (targetPreAmpLin - smoothedPreAmpGain) * 0.004f
                smoothedVolume += (targetVol - smoothedVolume) * 0.004f
                smoothedDuckGain += (targetDuckGain - smoothedDuckGain) * 0.002f
                smoothedWidth += (targetWidth - smoothedWidth) * 0.004f

                if (dspActive) {
                  // 1. Auto-Headroom Pre-Amp Attenuation
                  sL *= smoothedPreAmpGain
                  sR *= smoothedPreAmpGain

                  // 2. 3-Band Parametric EQ
                  sL = paramLow.processLeft(sL)
                  sR = paramLow.processRight(sR)
                  sL = paramMid.processLeft(sL)
                  sR = paramMid.processRight(sR)
                  sL = paramHigh.processLeft(sL)
                  sR = paramHigh.processRight(sR)

                  // 3. 10-Band Graphic EQ
                  for (g in 0 until 10) {
                    val f = graphicFilters[g]
                    sL = f.processLeft(sL)
                    sR = f.processRight(sR)
                  }

                  // 4. Loudness contour
                  sL = loudnessLow.processLeft(sL)
                  sR = loudnessLow.processRight(sR)
                  sL = loudnessHigh.processLeft(sL)
                  sR = loudnessHigh.processRight(sR)

                  // 4b. Dedicated Bass & Treble tone controls
                  sL = bassToneFilter.processLeft(sL)
                  sR = bassToneFilter.processRight(sR)
                  sL = trebleToneFilter.processLeft(sL)
                  sR = trebleToneFilter.processRight(sR)

                  // 5. Club sub-bass boost
                  sL = clubBassFilter.processLeft(sL)
                  sR = clubBassFilter.processRight(sR)

                  // 6. Generated-IR Surround Sound processor with smooth crossfade
                  surroundEngine.processStereo(sL, sR, surroundPair)
                  sL = surroundPair[0]
                  sR = surroundPair[1]

                  // 6b. Real-time stereo damped Echo feedback delay
                  echoProcessor.processStereo(sL, sR, surroundPair)
                  sL = surroundPair[0]
                  sR = surroundPair[1]

                  // 7. Mid/Side Stereo Width processor (0%..200%)
                  val mid = (sL + sR) * 0.5f
                  val side = (sL - sR) * 0.5f * smoothedWidth
                  sL = mid + side
                  sR = mid - side
                }

                // 8. Soft-knee tanh saturation limiter ceiling (zero harsh clipping)
                sL = tanh((sL * 0.96f).toDouble()).toFloat()
                sR = tanh((sR * 0.96f).toDouble()).toFloat()

                // Tap post-DSP signal into FFT spectrum analyzer before master mute so visualizers respond warmly
                val outL = sL * smoothedVolume * smoothedDuckGain
                val outR = sR * smoothedVolume * smoothedDuckGain
                spectrumAnalyzer.pushStereo(outL, outR) { bands, peaks, vuL, vuR ->
                  _state.value = _state.value.copy(
                    spectrumBands = bands,
                    peakBands = peaks,
                    vuLeft = vuL,
                    vuRight = vuR,
                  )
                }

                outPcm[outPos++] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                outPcm[outPos++] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
              }

              if (outPos > 0) {
                audioTrack?.write(outPcm, 0, outPos)
              }

              val nowMs = android.os.SystemClock.elapsedRealtime()
              if (nowMs - lastPositionReportMs >= 120L) {
                lastPositionReportMs = nowMs
                val posMs = (info.presentationTimeUs / 1000L).coerceAtLeast(0L)
                _state.value = _state.value.copy(positionMs = posMs)
              }
            }

            codec.releaseOutputBuffer(outIndex, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
              outputDone = true
            }
          }
        }
      }

      if (outputDone && !stopSignal.get() && generationCounter.get() == myGen) {
        _state.value = _state.value.copy(
          isPlaying = false,
          positionMs = durationMs,
        )
        onTrackCompleted()
      }
    } finally {
      try {
        codec?.stop()
      } catch (_: Exception) {}
      try {
        codec?.release()
      } catch (_: Exception) {}
      try {
        extractor.release()
      } catch (_: Exception) {}
      try {
        audioTrack?.stop()
      } catch (_: Exception) {}
      try {
        audioTrack?.release()
      } catch (_: Exception) {}
    }
  }

  private fun requestAudioFocus(): Boolean {
    if (hasAudioFocus) return true
    val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        .setAcceptsDelayedFocusGain(true)
        .setOnAudioFocusChangeListener(audioFocusChangeListener)
        .build()
        .also { focusRequest = it }
      audioManager.requestAudioFocus(req)
    } else {
      @Suppress("DEPRECATION")
      audioManager.requestAudioFocus(
        audioFocusChangeListener,
        AudioManager.STREAM_MUSIC,
        AudioManager.AUDIOFOCUS_GAIN,
      )
    }
    hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    return hasAudioFocus
  }

  private fun abandonAudioFocus() {
    if (!hasAudioFocus && focusRequest == null) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
      } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(audioFocusChangeListener)
      }
    } catch (_: Exception) {}
    hasAudioFocus = false
  }

  private fun acquireWakeLock() {
    try {
      if (wakeLock == null) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MSAPlayer::AudioPlayback")
      }
      wakeLock?.takeIf { !it.isHeld }?.acquire(60 * 60 * 1000L)
    } catch (_: Exception) {}
  }

  private fun releaseWakeLock() {
    try {
      wakeLock?.takeIf { it.isHeld }?.release()
    } catch (_: Exception) {}
  }
}
