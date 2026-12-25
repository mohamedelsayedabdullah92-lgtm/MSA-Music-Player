package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngineState
import com.example.audio.PlaybackController
import com.example.data.AppDatabase
import com.example.data.AudioLibraryScanner
import com.example.data.DspSettingsEntity
import com.example.data.MusicRepository
import com.example.data.SavedEqPresetEntity
import com.example.data.ScanProgress
import com.example.data.TrackEntity
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.DspConfig
import com.example.model.EqPreset
import com.example.model.EqShareCodec
import com.example.model.LibraryTab
import com.example.model.ParametricBandConfig
import com.example.model.PlaybackScope
import com.example.model.ScopeType
import com.example.model.SurroundMode
import com.example.ui.theme.displayName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainDestination(val label: String) {
  PLAYER("المشغل"),
  LIBRARY("المكتبة"),
  EQUALIZER("المعادل"),
}

data class LibraryGroupItem(
  val key: String,
  val title: String,
  val subtitle: String,
  val trackCount: Int,
  val artworkPath: String?,
  val scopeType: ScopeType,
)

data class DeckUiState(
  val destination: MainDestination = MainDestination.PLAYER,
  val allTracks: List<TrackEntity> = emptyList(),
  val scopedTracks: List<TrackEntity> = emptyList(),
  val visibleTracks: List<TrackEntity> = emptyList(),
  val currentTrack: TrackEntity? = null,
  val activeScope: PlaybackScope = PlaybackScope(),
  val libraryTab: LibraryTab = LibraryTab.ALL,
  val browsingGroup: LibraryGroupItem? = null,
  val searchQuery: String = "",
  val dspConfig: DspConfig = DspConfig(),
  val audioState: AudioEngineState = AudioEngineState(),
  val isScanning: Boolean = false,
  val scanProgress: ScanProgress? = null,
  val statusToast: String? = null,
)

class DeckViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  private val repository = MusicRepository(db.musicDao())
  private val scanner = AudioLibraryScanner(application)

  private val playbackController = PlaybackController.get(application)

  private val _destination = MutableStateFlow(MainDestination.PLAYER)
  private val _libraryTab = MutableStateFlow(LibraryTab.ALL)
  private val _browsingGroup = MutableStateFlow<LibraryGroupItem?>(null)
  private val _activeScope = MutableStateFlow(PlaybackScope())
  private val _searchQuery = MutableStateFlow("")
  private val _dspConfig = MutableStateFlow(DspConfig())
  private val _isScanning = MutableStateFlow(false)
  private val _scanProgress = MutableStateFlow<ScanProgress?>(null)
  private val _statusToast = MutableStateFlow<String?>(null)
  private val _allTracks = MutableStateFlow<List<TrackEntity>>(emptyList())
  private val _themeMode = MutableStateFlow(AppThemeMode.DARK_GLASS)
  private val _appLanguage = MutableStateFlow(AppLanguage.AR)

  private var persistedEntity: DspSettingsEntity = DspSettingsEntity()
  private var settingsLoaded = false
  private var lastActiveSurroundMode: SurroundMode = SurroundMode.HALL

  val allTracks: StateFlow<List<TrackEntity>> = _allTracks.asStateFlow()
  val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()
  val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()
  val libraryTab: StateFlow<LibraryTab> = _libraryTab.asStateFlow()
  val browsingGroup: StateFlow<LibraryGroupItem?> = _browsingGroup.asStateFlow()
  val activeScope: StateFlow<PlaybackScope> = _activeScope.asStateFlow()
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
  val currentTrack: StateFlow<TrackEntity?> = playbackController.currentTrack
  val dspConfig: StateFlow<DspConfig> = _dspConfig.asStateFlow()
  val destination: StateFlow<MainDestination> = _destination.asStateFlow()
  val audioState: StateFlow<AudioEngineState> = playbackController.audioState
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
  val scanProgress: StateFlow<ScanProgress?> = _scanProgress.asStateFlow()
  val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

  val savedPresets: StateFlow<List<SavedEqPresetEntity>> =
    repository.savedPresets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val scopedTracks: StateFlow<List<TrackEntity>> =
    combine(_allTracks, _activeScope) { tracks, scope ->
      filterAndSortForScope(tracks, scope)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val currentArtistTracks: StateFlow<List<TrackEntity>> =
    combine(_allTracks, currentTrack) { tracks, current ->
      val artist = current?.artist?.trim().orEmpty()
      if (artist.isEmpty()) {
        emptyList()
      } else {
        tracks.filter { it.artist.trim().equals(artist, ignoreCase = true) }
          .sortedWith(
            compareBy(
              { it.album.lowercase() },
              { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber },
              { it.title.lowercase() },
            )
          )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val currentFolderTracks: StateFlow<List<TrackEntity>> =
    combine(_allTracks, currentTrack) { tracks, current ->
      val folderPath = current?.relativeFolderPath?.trim().orEmpty()
      if (folderPath.isEmpty()) {
        emptyList()
      } else {
        tracks.filter { it.relativeFolderPath.trim() == folderPath }
          .sortedWith(
            compareBy(
              { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber },
              { it.fileName.lowercase() },
            )
          )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val groupsForTab: StateFlow<List<LibraryGroupItem>> =
    combine(_allTracks, _libraryTab, _searchQuery, _appLanguage) { tracks, tab, query, lang ->
      val isAr = lang == AppLanguage.AR
      val q = query.trim().lowercase()
      val filtered = if (q.isEmpty()) tracks else tracks.filter { matchesQuery(it, q) }
      when (tab) {
        LibraryTab.ALL -> emptyList()
        LibraryTab.FOLDERS ->
          filtered.groupBy { it.relativeFolderPath }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (path, list) ->
              LibraryGroupItem(
                key = path,
                title = list.first().folderName,
                subtitle = path,
                trackCount = list.size,
                artworkPath = list.firstOrNull { it.artworkPath != null }?.artworkPath,
                scopeType = ScopeType.FOLDER,
              )
            }
        LibraryTab.ARTISTS ->
          filtered.groupBy { it.artist }
            .entries
            .sortedWith(compareBy({ it.key == "غير معروف" }, { it.key.lowercase() }))
            .map { (artist, list) ->
              val albumCount = list.map { it.album }.distinct().size
              val subtitleText = if (isAr) {
                "$albumCount ألبوم • ${list.size} أغنية"
              } else {
                val albumWord = if (albumCount == 1) "album" else "albums"
                val songWord = if (list.size == 1) "song" else "songs"
                "$albumCount $albumWord • ${list.size} $songWord"
              }
              LibraryGroupItem(
                key = artist,
                title = artist,
                subtitle = subtitleText,
                trackCount = list.size,
                artworkPath = list.firstOrNull { it.artworkPath != null }?.artworkPath,
                scopeType = ScopeType.ARTIST,
              )
            }
        LibraryTab.ALBUMS ->
          filtered.groupBy { it.album }
            .entries
            .sortedWith(compareBy({ it.key == "غير معروف" }, { it.key.lowercase() }))
            .map { (album, list) ->
              val artistName = list.first().artist
              LibraryGroupItem(
                key = album,
                title = album,
                subtitle = artistName,
                trackCount = list.size,
                artworkPath = list.firstOrNull { it.artworkPath != null }?.artworkPath,
                scopeType = ScopeType.ALBUM,
              )
            }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val visibleTracksInLibrary: StateFlow<List<TrackEntity>> =
    combine(_allTracks, _browsingGroup, _searchQuery) { tracks, group, query ->
      val base = if (group != null) {
        filterAndSortForScope(tracks, PlaybackScope(group.scopeType, group.key, group.title))
      } else {
        tracks.sortedBy { it.title.lowercase() }
      }
      val q = query.trim().lowercase()
      if (q.isEmpty()) base else base.filter { matchesQuery(it, q) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    playbackController.onTrackChangedListener = { track ->
      persistedEntity = persistedEntity.copy(lastTrackId = track.id)
      if (settingsLoaded) {
        persistSettings()
      }
    }
    playbackController.onQueueEmptyRequestedListener = {
      _destination.value = MainDestination.LIBRARY
      _statusToast.value = "أضف أغاني من المكتبة أولاً"
    }

    viewModelScope.launch {
      combine(_allTracks, _activeScope) { tracks, scope ->
        filterAndSortForScope(tracks, scope).ifEmpty { tracks }
      }.collect { queue ->
        playbackController.updateQueue(queue)
      }
    }

    viewModelScope.launch {
      persistedEntity = repository.getSettingsOnce()
      _themeMode.value = AppThemeMode.fromId(persistedEntity.themeModeId)
      _appLanguage.value = AppLanguage.fromCode(persistedEntity.languageId)
      val loaded = repository.toDspConfig(persistedEntity)
      if (loaded.surroundMode != SurroundMode.OFF) {
        lastActiveSurroundMode = loaded.surroundMode
      }
      _dspConfig.value = loaded
      playbackController.updateDspConfig(loaded)
      settingsLoaded = true

      repository.tracks.collect { list ->
        _allTracks.value = list
        if (currentTrack.value == null && list.isNotEmpty()) {
          val lastId = persistedEntity.lastTrackId
          val restored = list.firstOrNull { it.id == lastId }
          if (restored != null) {
            playbackController.setRestoredTrackIfEmpty(restored)
          }
        }
      }
    }
  }

  fun navigateTo(dest: MainDestination) {
    _destination.value = dest
  }

  fun setLibraryTab(tab: LibraryTab) {
    _libraryTab.value = tab
    _browsingGroup.value = null
  }

  fun openGroup(group: LibraryGroupItem) {
    _browsingGroup.value = group
  }

  fun closeGroup() {
    _browsingGroup.value = null
  }

  fun setSearchQuery(q: String) {
    _searchQuery.value = q
  }

  fun clearScope() {
    _activeScope.value = PlaybackScope()
    _statusToast.value = "نطاق التشغيل: كل الأغاني"
  }

  fun clearToast() {
    _statusToast.value = null
  }

  fun importFolder(treeUri: Uri) {
    if (_isScanning.value) return
    val isAr = _appLanguage.value == AppLanguage.AR
    viewModelScope.launch {
      _isScanning.value = true
      _scanProgress.value = ScanProgress(0, 0, if (isAr) "جاري فحص المجلدات…" else "Scanning folders…")
      try {
        val result = scanner.scanTree(treeUri) { progress ->
          _scanProgress.value = progress
        }
        val found = result.tracks
        val skippedNote = if (result.skippedSmallCount > 0) {
          if (isAr) " (تم تجاهل ${result.skippedSmallCount} ملف أصغر من 2 ميجا)"
          else " (skipped ${result.skippedSmallCount} < 2 MB)"
        } else ""
        if (found.isNotEmpty()) {
          repository.upsertTracks(found)
          _statusToast.value = if (isAr) {
            "تم إضافة ${found.size} أغنية للمكتبة$skippedNote"
          } else {
            "Added ${found.size} songs to library$skippedNote"
          }
        } else {
          _statusToast.value = if (result.skippedSmallCount > 0) {
            if (isAr) "جميع الملفات أصغر من 2 ميجا$skippedNote" else "All files are smaller than 2 MB$skippedNote"
          } else {
            if (isAr) "لم يتم العثور على ملفات MP3 أو WAV أو M4A" else "No MP3, WAV, or M4A files found"
          }
        }
      } catch (_: Exception) {
        _statusToast.value = if (isAr) "تعذر قراءة المجلد المختار" else "Could not read selected folder"
      } finally {
        _isScanning.value = false
        _scanProgress.value = null
      }
    }
  }

  fun importFiles(uris: List<Uri>) {
    if (uris.isEmpty() || _isScanning.value) return
    val isAr = _appLanguage.value == AppLanguage.AR
    viewModelScope.launch {
      _isScanning.value = true
      _scanProgress.value = ScanProgress(0, uris.size, if (isAr) "جاري قراءة الملفات…" else "Reading files…")
      try {
        val result = scanner.scanFiles(uris) { progress ->
          _scanProgress.value = progress
        }
        val found = result.tracks
        val skippedNote = if (result.skippedSmallCount > 0) {
          if (isAr) " (تم تجاهل ${result.skippedSmallCount} أصغر من 2 ميجا)"
          else " (skipped ${result.skippedSmallCount} < 2 MB)"
        } else ""
        if (found.isNotEmpty()) {
          repository.upsertTracks(found)
          _statusToast.value = if (isAr) {
            "تم إضافة ${found.size} ملف للمكتبة$skippedNote"
          } else {
            "Added ${found.size} files to library$skippedNote"
          }
        } else {
          _statusToast.value = if (result.skippedSmallCount > 0) {
            if (isAr) "تم تجاهل الملفات الأصغر من 2 ميجا" else "Files smaller than 2 MB were skipped"
          } else {
            if (isAr) "اختر ملفات MP3 أو WAV أو M4A صالحة" else "Pick valid MP3, WAV, or M4A files"
          }
        }
      } catch (_: Exception) {
        _statusToast.value = if (isAr) "تعذر قراءة الملفات المختارة" else "Could not read selected files"
      } finally {
        _isScanning.value = false
        _scanProgress.value = null
      }
    }
  }

  fun playTrackFromCurrentView(track: TrackEntity, groupOverride: LibraryGroupItem? = null) {
    val group = groupOverride ?: _browsingGroup.value
    val isAr = _appLanguage.value == AppLanguage.AR
    val nextScope =
      if (group != null) {
        PlaybackScope(group.scopeType, group.key, group.title)
      } else {
        PlaybackScope(ScopeType.ALL, "", if (isAr) "كل الأغاني" else "All Songs")
      }
    _activeScope.value = nextScope
    playTrack(track, pushToHistory = true)
  }

  fun playGroup(group: LibraryGroupItem, shuffle: Boolean = false) {
    val scope = PlaybackScope(group.scopeType, group.key, group.title)
    val list = filterAndSortForScope(_allTracks.value, scope)
    if (list.isEmpty()) return
    _activeScope.value = scope
    if (shuffle && !_dspConfig.value.shuffleEnabled) {
      updateDspConfig(_dspConfig.value.copy(shuffleEnabled = true))
    }
    val startTrack = if (shuffle) list.random() else list.first()
    playTrack(startTrack, pushToHistory = false)
    _destination.value = MainDestination.PLAYER
  }

  fun playTrackFromQueue(track: TrackEntity) {
    playTrack(track, pushToHistory = true)
  }

  private fun playTrack(track: TrackEntity, pushToHistory: Boolean) {
    val queue = scopedTracks.value.ifEmpty { _allTracks.value }
    playbackController.updateQueue(queue)
    playbackController.playTrack(track, pushToHistory = pushToHistory)
  }

  fun togglePlayPause() {
    val queue = scopedTracks.value.ifEmpty { _allTracks.value }
    playbackController.updateQueue(queue)
    playbackController.togglePlayPause()
  }

  fun seekTo(ms: Long) {
    playbackController.seekTo(ms)
  }

  fun playNext() {
    val queue = scopedTracks.value.ifEmpty { _allTracks.value }
    playbackController.updateQueue(queue)
    playbackController.playNext()
  }

  fun playPrevious() {
    val queue = scopedTracks.value.ifEmpty { _allTracks.value }
    playbackController.updateQueue(queue)
    playbackController.playPrevious()
  }

  fun toggleShuffle() {
    val cfg = _dspConfig.value
    updateDspConfig(cfg.copy(shuffleEnabled = !cfg.shuffleEnabled))
  }

  fun cycleRepeatMode() {
    val cfg = _dspConfig.value
    updateDspConfig(cfg.copy(repeatMode = cfg.repeatMode.next()))
  }

  fun setVolume(volume: Float) {
    updateDspConfig(_dspConfig.value.copy(volume = volume.coerceIn(0f, 1f)))
  }

  fun toggleLoudness() {
    updateDspConfig(_dspConfig.value.copy(loudnessEnabled = !_dspConfig.value.loudnessEnabled))
  }

  fun toggleDspEnabled() {
    val nextEnabled = !_dspConfig.value.dspEnabled
    updateDspConfig(_dspConfig.value.copy(dspEnabled = nextEnabled))
    val isAr = _appLanguage.value == AppLanguage.AR
    _statusToast.value = if (nextEnabled) {
      if (isAr) "تم تشغيل كل مؤثرات المعادل والصوت" else "All EQ & audio effects enabled"
    } else {
      if (isAr) "تم فصل كل المؤثرات (صوت مباشر)" else "All effects bypassed (Direct audio)"
    }
  }

  /**
   * Pioneer Carrozzeria 6600 EQ button cycler:
   * SUPER BASS -> POWERFUL -> NATURAL -> VOCAL -> FLAT -> CUSTOM -> SUPER BASS ...
   */
  fun cycleEqPreset() {
    val current = _dspConfig.value.preset
    val order = EqPreset.cycleOrder
    val idx = order.indexOf(current)
    val next = if (idx < 0) EqPreset.SUPER_BASS else order[(idx + 1) % order.size]
    selectEqPreset(next)
    _statusToast.value = "EQ: ${next.displayName}"
  }

  fun selectEqPreset(preset: EqPreset) {
    val cfg = _dspConfig.value
    val nextCfg =
      if (preset == EqPreset.CUSTOM) {
        cfg.copy(
          preset = EqPreset.CUSTOM,
          lowBand = ParametricBandConfig(
            persistedEntity.customLowFreq,
            persistedEntity.customLowGain,
            persistedEntity.customLowQ,
          ),
          midBand = ParametricBandConfig(
            persistedEntity.customMidFreq,
            persistedEntity.customMidGain,
            persistedEntity.customMidQ,
          ),
          highBand = ParametricBandConfig(
            persistedEntity.customHighFreq,
            persistedEntity.customHighGain,
            persistedEntity.customHighQ,
          ),
          graphicBands = MusicRepository.parseGraphicCsv(persistedEntity.customGraphicCsv),
        )
      } else {
        cfg.copy(
          preset = preset,
          lowBand = cfg.lowBand.copy(gainDb = preset.lowDb),
          midBand = cfg.midBand.copy(gainDb = preset.midDb),
          highBand = cfg.highBand.copy(gainDb = preset.highDb),
          graphicBands = preset.graphicBands,
        )
      }
    updateDspConfig(nextCfg)
  }

  fun updateLowBand(freqHz: Int? = null, gainDb: Float? = null, q: Float? = null) {
    val cfg = _dspConfig.value
    val nextBand = cfg.lowBand.copy(
      freqHz = freqHz ?: cfg.lowBand.freqHz,
      gainDb = (gainDb ?: cfg.lowBand.gainDb).coerceIn(-12f, 12f),
      q = q ?: cfg.lowBand.q,
    )
    val nextCfg = cfg.copy(preset = EqPreset.CUSTOM, lowBand = nextBand)
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
  }

  fun updateMidBand(freqHz: Int? = null, gainDb: Float? = null, q: Float? = null) {
    val cfg = _dspConfig.value
    val nextBand = cfg.midBand.copy(
      freqHz = freqHz ?: cfg.midBand.freqHz,
      gainDb = (gainDb ?: cfg.midBand.gainDb).coerceIn(-12f, 12f),
      q = q ?: cfg.midBand.q,
    )
    val nextCfg = cfg.copy(preset = EqPreset.CUSTOM, midBand = nextBand)
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
  }

  fun updateHighBand(freqHz: Int? = null, gainDb: Float? = null, q: Float? = null) {
    val cfg = _dspConfig.value
    val nextBand = cfg.highBand.copy(
      freqHz = freqHz ?: cfg.highBand.freqHz,
      gainDb = (gainDb ?: cfg.highBand.gainDb).coerceIn(-12f, 12f),
      q = q ?: cfg.highBand.q,
    )
    val nextCfg = cfg.copy(preset = EqPreset.CUSTOM, highBand = nextBand)
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
  }

  fun updateGraphicBand(index: Int, gainDb: Float) {
    if (index !in 0 until 10) return
    val cfg = _dspConfig.value
    val mutable = cfg.graphicBands.toMutableList()
    while (mutable.size < 10) mutable.add(0f)
    mutable[index] = gainDb.coerceIn(-12f, 12f)
    val nextCfg = cfg.copy(preset = EqPreset.CUSTOM, graphicBands = mutable)
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
  }

  fun resetGraphicBandsToFlat() {
    val cfg = _dspConfig.value
    val nextCfg = cfg.copy(
      preset = EqPreset.CUSTOM,
      lowBand = cfg.lowBand.copy(gainDb = 0f),
      midBand = cfg.midBand.copy(gainDb = 0f),
      highBand = cfg.highBand.copy(gainDb = 0f),
      graphicBands = List(10) { 0f },
    )
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
  }

  fun setBassBoostDb(db: Float) {
    updateDspConfig(_dspConfig.value.copy(bassBoostDb = db.coerceIn(-12f, 12f)))
  }

  fun setTrebleBoostDb(db: Float) {
    updateDspConfig(_dspConfig.value.copy(trebleBoostDb = db.coerceIn(-12f, 12f)))
  }

  fun resetBassTreble() {
    updateDspConfig(_dspConfig.value.copy(bassBoostDb = 0f, trebleBoostDb = 0f))
  }

  fun setSurroundMode(mode: SurroundMode) {
    if (mode != SurroundMode.OFF) {
      lastActiveSurroundMode = mode
    }
    updateDspConfig(_dspConfig.value.copy(surroundMode = mode))
  }

  fun toggleSurround() {
    val current = _dspConfig.value.surroundMode
    val next = if (current == SurroundMode.OFF) lastActiveSurroundMode else SurroundMode.OFF
    updateDspConfig(_dspConfig.value.copy(surroundMode = next))
    val isAr = _appLanguage.value == AppLanguage.AR
    _statusToast.value = if (next == SurroundMode.OFF) {
      if (isAr) "الصوت المحيطي: إيقاف" else "Surround: OFF"
    } else {
      if (isAr) "الصوت المحيطي: ${next.displayName(true)}" else "Surround: ${next.displayName(false)}"
    }
  }

  fun setSurroundIntensity(intensity: Float) {
    updateDspConfig(_dspConfig.value.copy(surroundIntensity = intensity.coerceIn(0f, 1f)))
  }

  fun setStereoWidth(width: Float) {
    updateDspConfig(_dspConfig.value.copy(stereoWidth = width.coerceIn(0f, 2f)))
  }

  fun toggleEcho() {
    updateDspConfig(_dspConfig.value.copy(echoEnabled = !_dspConfig.value.echoEnabled))
  }

  fun setEchoDelayMs(delayMs: Float) {
    updateDspConfig(_dspConfig.value.copy(echoDelayMs = delayMs.coerceIn(80f, 750f)))
  }

  fun setEchoFeedback(feedback: Float) {
    updateDspConfig(_dspConfig.value.copy(echoFeedback = feedback.coerceIn(0f, 0.75f)))
  }

  fun setEchoMix(mix: Float) {
    updateDspConfig(_dspConfig.value.copy(echoMix = mix.coerceIn(0f, 1f)))
  }

  fun setThemeMode(mode: AppThemeMode) {
    _themeMode.value = mode
    persistedEntity = persistedEntity.copy(themeModeId = mode.id)
    if (settingsLoaded) {
      persistSettings()
    }
    val isAr = _appLanguage.value == AppLanguage.AR
    _statusToast.value = if (isAr) "المظهر: ${mode.displayName(true)}" else "Theme: ${mode.displayName(false)}"
  }

  fun cycleThemeMode() {
    setThemeMode(_themeMode.value.next())
  }

  fun setAppLanguage(language: AppLanguage) {
    _appLanguage.value = language
    persistedEntity = persistedEntity.copy(languageId = language.code)
    if (settingsLoaded) {
      persistSettings()
    }
    _statusToast.value = if (language == AppLanguage.AR) "اللغة: العربية" else "Language: English"
  }

  fun toggleAppLanguage() {
    setAppLanguage(_appLanguage.value.toggle())
  }

  fun saveCurrentEqPreset(name: String) {
    val isAr = _appLanguage.value == AppLanguage.AR
    val cleanName = name.trim().ifEmpty { if (isAr) "إعدادي" else "My Preset" }.take(48)
    val snapshot = _dspConfig.value
    viewModelScope.launch {
      repository.savePreset(cleanName, snapshot)
      _statusToast.value = if (isAr) "تم حفظ الإعداد \"$cleanName\"" else "Saved preset \"$cleanName\""
    }
  }

  fun applySavedEqPreset(preset: SavedEqPresetEntity) {
    val isAr = _appLanguage.value == AppLanguage.AR
    val nextCfg = repository.applyPresetEntity(preset, _dspConfig.value)
    if (nextCfg.surroundMode != SurroundMode.OFF) {
      lastActiveSurroundMode = nextCfg.surroundMode
    }
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
    _statusToast.value = if (isAr) "تم تطبيق \"${preset.name}\"" else "Applied \"${preset.name}\""
  }

  fun deleteSavedEqPreset(preset: SavedEqPresetEntity) {
    val isAr = _appLanguage.value == AppLanguage.AR
    viewModelScope.launch {
      repository.deleteSavedPreset(preset.id)
      _statusToast.value = if (isAr) "تم حذف \"${preset.name}\"" else "Deleted \"${preset.name}\""
    }
  }

  fun importEqPresetFromText(rawText: String): Boolean {
    val isAr = _appLanguage.value == AppLanguage.AR
    val profile = EqShareCodec.decodeFromText(rawText) ?: run {
      _statusToast.value = if (isAr) "الكود غير صالح" else "Invalid preset code"
      return false
    }
    val nextCfg = profile.applyTo(_dspConfig.value)
    if (nextCfg.surroundMode != SurroundMode.OFF) {
      lastActiveSurroundMode = nextCfg.surroundMode
    }
    saveCustomSnapshot(nextCfg)
    updateDspConfig(nextCfg)
    viewModelScope.launch {
      repository.savePreset(profile.name, nextCfg)
    }
    _statusToast.value = if (isAr) "تم استيراد وحفظ \"${profile.name}\"" else "Imported & saved \"${profile.name}\""
    return true
  }

  fun deleteTrackFromLibrary(track: TrackEntity) {
    val isAr = _appLanguage.value == AppLanguage.AR
    viewModelScope.launch {
      if (currentTrack.value?.id == track.id) {
        playbackController.clearCurrentTrack()
      }
      repository.deleteTrack(track.id)
      _statusToast.value = if (isAr) "تم حذف \"${track.title}\" من المكتبة" else "Removed \"${track.title}\" from library"
    }
  }

  private fun saveCustomSnapshot(cfg: DspConfig) {
    persistedEntity = persistedEntity.copy(
      customLowFreq = cfg.lowBand.freqHz,
      customLowGain = cfg.lowBand.gainDb,
      customLowQ = cfg.lowBand.q,
      customMidFreq = cfg.midBand.freqHz,
      customMidGain = cfg.midBand.gainDb,
      customMidQ = cfg.midBand.q,
      customHighFreq = cfg.highBand.freqHz,
      customHighGain = cfg.highBand.gainDb,
      customHighQ = cfg.highBand.q,
      customGraphicCsv = MusicRepository.toGraphicCsv(cfg.graphicBands),
    )
  }

  private fun updateDspConfig(cfg: DspConfig) {
    _dspConfig.value = cfg
    playbackController.updateDspConfig(cfg)
    persistedEntity = persistedEntity.copy(
      dspEnabled = cfg.dspEnabled,
      presetId = cfg.preset.id,
      lowFreq = cfg.lowBand.freqHz,
      lowGain = cfg.lowBand.gainDb,
      lowQ = cfg.lowBand.q,
      midFreq = cfg.midBand.freqHz,
      midGain = cfg.midBand.gainDb,
      midQ = cfg.midBand.q,
      highFreq = cfg.highBand.freqHz,
      highGain = cfg.highBand.gainDb,
      highQ = cfg.highBand.q,
      graphicCsv = MusicRepository.toGraphicCsv(cfg.graphicBands),
      bassBoostDb = cfg.bassBoostDb,
      trebleBoostDb = cfg.trebleBoostDb,
      loudnessEnabled = cfg.loudnessEnabled,
      surroundModeId = cfg.surroundMode.id,
      surroundIntensity = cfg.surroundIntensity,
      stereoWidth = cfg.stereoWidth,
      echoEnabled = cfg.echoEnabled,
      echoDelayMs = cfg.echoDelayMs,
      echoFeedback = cfg.echoFeedback,
      echoMix = cfg.echoMix,
      volume = cfg.volume,
      shuffleEnabled = cfg.shuffleEnabled,
      repeatModeId = cfg.repeatMode.id,
    )
    if (settingsLoaded) {
      persistSettings()
    }
  }

  private fun persistSettings() {
    val snapshot = persistedEntity
    viewModelScope.launch {
      repository.saveSettings(snapshot)
    }
  }

  private fun filterAndSortForScope(tracks: List<TrackEntity>, scope: PlaybackScope): List<TrackEntity> =
    when (scope.type) {
      ScopeType.ALL -> tracks.sortedBy { it.title.lowercase() }
      ScopeType.FOLDER ->
        tracks.filter { it.relativeFolderPath == scope.key }
          .sortedWith(compareBy({ if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber }, { it.fileName.lowercase() }))
      ScopeType.ARTIST ->
        tracks.filter { it.artist == scope.key }
          .sortedWith(compareBy({ it.album.lowercase() }, { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber }, { it.title.lowercase() }))
      ScopeType.ALBUM ->
        tracks.filter { it.album == scope.key }
          .sortedWith(compareBy({ if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber }, { it.title.lowercase() }))
    }

  private fun matchesQuery(track: TrackEntity, q: String): Boolean =
    track.title.lowercase().contains(q) ||
      track.artist.lowercase().contains(q) ||
      track.album.lowercase().contains(q) ||
      track.fileName.lowercase().contains(q) ||
      track.folderName.lowercase().contains(q)

  override fun onCleared() {
    playbackController.onQueueEmptyRequestedListener = null
    super.onCleared()
  }
}
