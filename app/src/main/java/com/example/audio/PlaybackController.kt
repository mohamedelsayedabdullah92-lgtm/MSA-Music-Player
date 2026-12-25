package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.data.TrackEntity
import com.example.model.DspConfig
import com.example.model.RepeatMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-scoped playback coordinator shared between DeckViewModel and MusicPlaybackService.
 * Keeps the single DeckAudioEngine, active queue, and transport controls alive across Activity
 * backgrounding and recreation.
 */
class PlaybackController private constructor(private val appContext: Context) {

  private val _currentTrack = MutableStateFlow<TrackEntity?>(null)
  val currentTrack: StateFlow<TrackEntity?> = _currentTrack.asStateFlow()

  @Volatile private var queueSnapshot: List<TrackEntity> = emptyList()
  @Volatile private var dspConfig: DspConfig = DspConfig()
  private val shuffleHistory = ArrayDeque<String>()

  @Volatile var onTrackChangedListener: ((TrackEntity) -> Unit)? = null
  @Volatile var onServiceSyncListener: (() -> Unit)? = null
  @Volatile var onQueueEmptyRequestedListener: (() -> Unit)? = null

  val audioEngine: DeckAudioEngine = DeckAudioEngine(
    context = appContext,
    onTrackCompleted = { handleTrackCompleted() },
    onStateSyncRequested = { onServiceSyncListener?.invoke() },
  )

  val audioState: StateFlow<AudioEngineState> = audioEngine.state

  fun updateQueue(tracks: List<TrackEntity>) {
    queueSnapshot = tracks
  }

  fun updateDspConfig(cfg: DspConfig) {
    dspConfig = cfg
    audioEngine.updateDspConfig(cfg)
  }

  fun setRestoredTrackIfEmpty(track: TrackEntity) {
    if (_currentTrack.value == null) {
      _currentTrack.value = track
    }
  }

  fun clearCurrentTrack() {
    audioEngine.stop()
    _currentTrack.value = null
    onServiceSyncListener?.invoke()
  }

  fun playTrack(track: TrackEntity, pushToHistory: Boolean) {
    val prev = _currentTrack.value
    synchronized(shuffleHistory) {
      if (pushToHistory && prev != null && prev.id != track.id) {
        shuffleHistory.addLast(prev.id)
        if (shuffleHistory.size > 50) shuffleHistory.removeFirst()
      }
    }
    _currentTrack.value = track
    onTrackChangedListener?.invoke(track)
    MusicPlaybackService.startForPlayback(appContext)
    audioEngine.playUri(Uri.parse(track.uriString), 0L)
    onServiceSyncListener?.invoke()
  }

  fun togglePlayPause() {
    val state = audioEngine.state.value
    val current = _currentTrack.value
    if (current == null) {
      val first = queueSnapshot.firstOrNull()
      if (first == null) {
        onQueueEmptyRequestedListener?.invoke()
        return
      }
      playTrack(first, pushToHistory = false)
      return
    }
    val atStartNotLoaded = !audioEngine.isTrackLoaded()
    val atEnd = state.durationMs > 0L && state.positionMs >= state.durationMs - 200L
    if (!state.isPlaying && (atStartNotLoaded || atEnd)) {
      MusicPlaybackService.startForPlayback(appContext)
      audioEngine.playUri(Uri.parse(current.uriString), if (atEnd) 0L else state.positionMs)
      onServiceSyncListener?.invoke()
    } else if (state.isPlaying) {
      audioEngine.pause(abandonFocus = true)
    } else {
      MusicPlaybackService.startForPlayback(appContext)
      audioEngine.resume()
    }
  }

  fun play() {
    val state = audioEngine.state.value
    val current = _currentTrack.value
    if (current == null) {
      val first = queueSnapshot.firstOrNull() ?: return
      playTrack(first, pushToHistory = false)
      return
    }
    if (state.isPlaying) return
    val atEnd = state.durationMs > 0L && state.positionMs >= state.durationMs - 200L
    if (!audioEngine.isTrackLoaded() || atEnd) {
      MusicPlaybackService.startForPlayback(appContext)
      audioEngine.playUri(Uri.parse(current.uriString), if (atEnd) 0L else state.positionMs)
    } else {
      MusicPlaybackService.startForPlayback(appContext)
      audioEngine.resume()
    }
    onServiceSyncListener?.invoke()
  }

  fun pause() {
    audioEngine.pause(abandonFocus = true)
  }

  fun seekTo(ms: Long) {
    audioEngine.seekTo(ms)
  }

  fun stopPlayback() {
    audioEngine.stop()
  }

  fun playNext() {
    val list = queueSnapshot
    if (list.isEmpty()) return
    val current = _currentTrack.value
    val cfg = dspConfig

    if (cfg.shuffleEnabled && list.size > 1) {
      val candidates = list.filter { it.id != current?.id }
      playTrack(candidates.random(), pushToHistory = true)
      return
    }

    val idx = list.indexOfFirst { it.id == current?.id }
    val nextIdx = if (idx < 0) 0 else (idx + 1) % list.size
    playTrack(list[nextIdx], pushToHistory = true)
  }

  fun playPrevious() {
    val state = audioEngine.state.value
    if (state.positionMs > 3500L) {
      audioEngine.seekTo(0L)
      return
    }
    val list = queueSnapshot
    if (list.isEmpty()) return
    val current = _currentTrack.value
    val cfg = dspConfig

    if (cfg.shuffleEnabled) {
      val prevId = synchronized(shuffleHistory) {
        if (shuffleHistory.isNotEmpty()) shuffleHistory.removeLast() else null
      }
      if (prevId != null) {
        val match = list.firstOrNull { it.id == prevId }
        if (match != null) {
          playTrack(match, pushToHistory = false)
          return
        }
      }
    }

    val idx = list.indexOfFirst { it.id == current?.id }
    val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
    playTrack(list[prevIdx], pushToHistory = false)
  }

  private fun handleTrackCompleted() {
    val cfg = dspConfig
    val list = queueSnapshot
    val current = _currentTrack.value ?: return
    if (list.isEmpty()) return

    when (cfg.repeatMode) {
      RepeatMode.ONE -> {
        MusicPlaybackService.startForPlayback(appContext)
        audioEngine.playUri(Uri.parse(current.uriString), 0L)
        onServiceSyncRequested()
      }
      RepeatMode.ALL -> playNext()
      RepeatMode.OFF -> {
        if (cfg.shuffleEnabled) {
          playNext()
        } else {
          val idx = list.indexOfFirst { it.id == current.id }
          if (idx in 0 until list.lastIndex) {
            playTrack(list[idx + 1], pushToHistory = true)
          } else {
            audioEngine.pause(abandonFocus = true)
          }
        }
      }
    }
  }

  private fun onServiceSyncRequested() {
    onServiceSyncListener?.invoke()
  }

  companion object {
    @Volatile private var instance: PlaybackController? = null

    fun get(context: Context): PlaybackController =
      instance ?: synchronized(this) {
        instance ?: PlaybackController(context.applicationContext).also { instance = it }
      }
  }
}
