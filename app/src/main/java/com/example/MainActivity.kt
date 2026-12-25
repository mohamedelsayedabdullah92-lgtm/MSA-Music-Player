package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.AudioEngineState
import com.example.data.TrackEntity
import com.example.model.AppLanguage
import com.example.ui.DeckViewModel
import com.example.ui.MainDestination
import com.example.ui.components.DeckArtwork
import com.example.ui.components.DeveloperInfoDialog
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.SettingsDialog
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.theme.CassetteDeckTheme
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.displayName
import com.example.ui.theme.stringsFor
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: DeckViewModel = viewModel()
      val themeMode by vm.themeMode.collectAsStateWithLifecycle()
      val appLanguage by vm.appLanguage.collectAsStateWithLifecycle()
      val layoutDirection = if (appLanguage == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
      CassetteDeckTheme(themeMode = themeMode) {
        CompositionLocalProvider(
          LocalLayoutDirection provides layoutDirection,
          LocalAppStrings provides stringsFor(appLanguage),
        ) {
          CassetteDeckApp(viewModel = vm)
        }
      }
    }
  }
}

@Composable
private fun CassetteDeckApp(viewModel: DeckViewModel) {
  val context = LocalContext.current
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
  val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
  val destination by viewModel.destination.collectAsStateWithLifecycle()
  val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
  val scopedTracks by viewModel.scopedTracks.collectAsStateWithLifecycle()
  val artistTracks by viewModel.currentArtistTracks.collectAsStateWithLifecycle()
  val folderTracks by viewModel.currentFolderTracks.collectAsStateWithLifecycle()
  val libraryTab by viewModel.libraryTab.collectAsStateWithLifecycle()
  val browsingGroup by viewModel.browsingGroup.collectAsStateWithLifecycle()
  val groups by viewModel.groupsForTab.collectAsStateWithLifecycle()
  val visibleTracks by viewModel.visibleTracksInLibrary.collectAsStateWithLifecycle()
  val activeScope by viewModel.activeScope.collectAsStateWithLifecycle()
  val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val dspConfig by viewModel.dspConfig.collectAsStateWithLifecycle()
  val savedPresets by viewModel.savedPresets.collectAsStateWithLifecycle()
  val audioState by viewModel.audioState.collectAsStateWithLifecycle()
  val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
  val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
  val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  var showSettingsDialog by remember { mutableStateOf(false) }
  var showDeveloperDialog by remember { mutableStateOf(false) }
  var requestedNotifPermission by remember { mutableStateOf(false) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ -> }

  LaunchedEffect(audioState.isPlaying) {
    if (
      audioState.isPlaying &&
      !requestedNotifPermission &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        requestedNotifPermission = true
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  LaunchedEffect(statusToast) {
    val msg = statusToast ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearToast()
  }

  if (showSettingsDialog) {
    SettingsDialog(
      themeMode = themeMode,
      appLanguage = appLanguage,
      onSelectTheme = viewModel::setThemeMode,
      onSelectLanguage = viewModel::setAppLanguage,
      onOpenDeveloperInfo = {
        showSettingsDialog = false
        showDeveloperDialog = true
      },
      onDismiss = { showSettingsDialog = false },
    )
  }

  if (showDeveloperDialog) {
    DeveloperInfoDialog(
      onDismiss = { showDeveloperDialog = false },
      onShowMessage = { msg ->
        coroutineScope.launch {
          snackbarHostState.showSnackbar(msg)
        }
      },
    )
  }

  val folderPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { treeUri ->
    if (treeUri != null) {
      try {
        context.contentResolver.takePersistableUriPermission(
          treeUri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      } catch (_: Exception) {}
      viewModel.importFolder(treeUri)
    }
  }

  val filesPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isNotEmpty()) {
      uris.forEach { uri ->
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: Exception) {}
      }
      viewModel.importFiles(uris)
    }
  }

  val openFilesPicker = {
    filesPickerLauncher.launch(
      arrayOf(
        "audio/mpeg",
        "audio/wav",
        "audio/x-wav",
        "audio/mp4",
        "audio/x-m4a",
        "audio/aac",
        "audio/*",
      )
    )
  }

  BackHandler(enabled = destination != MainDestination.PLAYER && browsingGroup == null) {
    viewModel.navigateTo(MainDestination.PLAYER)
  }

  BoxWithConstraints(
    modifier = Modifier.fillMaxSize(),
  ) {
    val isExpanded = maxWidth >= 720.dp

    GlassAmbientBackdrop(artworkPath = currentTrack?.artworkPath)

    if (isExpanded) {
      Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
          DeckNavigationRail(
            destination = destination,
            trackCount = allTracks.size,
            onNavigate = viewModel::navigateTo,
            onOpenSettings = { showSettingsDialog = true },
          )

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          ) {
            when (destination) {
              MainDestination.PLAYER -> {
                Row(modifier = Modifier.fillMaxSize()) {
                  PlayerScreen(
                    currentTrack = currentTrack,
                    activeScope = activeScope,
                    scopedCount = scopedTracks.size,
                    artistTracks = artistTracks,
                    folderTracks = folderTracks,
                    dspConfig = dspConfig,
                    audioState = audioState,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::playNext,
                    onPrevious = viewModel::playPrevious,
                    onSeekTo = viewModel::seekTo,
                    onVolumeChange = viewModel::setVolume,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onCycleEq = viewModel::cycleEqPreset,
                    onToggleLoudness = viewModel::toggleLoudness,
                    onPlayTrack = viewModel::playTrackFromQueue,
                    onToggleSurround = viewModel::toggleSurround,
                    onToggleDspEnabled = viewModel::toggleDspEnabled,
                    onOpenLibrary = { viewModel.navigateTo(MainDestination.LIBRARY) },
                    modifier = Modifier
                      .weight(1.05f)
                      .fillMaxHeight(),
                  )
                  Box(
                    modifier = Modifier
                      .width(1.dp)
                      .fillMaxHeight()
                      .background(palette.border.copy(alpha = 0.55f)),
                  )
                  LibraryScreen(
                    libraryTab = libraryTab,
                    browsingGroup = browsingGroup,
                    activeScope = activeScope,
                    groups = groups,
                    visibleTracks = visibleTracks,
                    currentTrack = currentTrack,
                    searchQuery = searchQuery,
                    isScanning = isScanning,
                    scanProgress = scanProgress,
                    onSelectTab = viewModel::setLibraryTab,
                    onOpenGroup = viewModel::openGroup,
                    onCloseGroup = viewModel::closeGroup,
                    onSearchChange = viewModel::setSearchQuery,
                    onPickFolder = { folderPickerLauncher.launch(null) },
                    onPickFiles = openFilesPicker,
                    onPlayTrack = { viewModel.playTrackFromCurrentView(it) },
                    onPlayGroup = { grp, shuf -> viewModel.playGroup(grp, shuf) },
                    onDeleteTrack = viewModel::deleteTrackFromLibrary,
                    onClearScope = viewModel::clearScope,
                    modifier = Modifier
                      .weight(0.95f)
                      .fillMaxHeight(),
                  )
                }
              }

              MainDestination.LIBRARY -> {
                LibraryScreen(
                  libraryTab = libraryTab,
                  browsingGroup = browsingGroup,
                  activeScope = activeScope,
                  groups = groups,
                  visibleTracks = visibleTracks,
                  currentTrack = currentTrack,
                  searchQuery = searchQuery,
                  isScanning = isScanning,
                  scanProgress = scanProgress,
                  onSelectTab = viewModel::setLibraryTab,
                  onOpenGroup = viewModel::openGroup,
                  onCloseGroup = viewModel::closeGroup,
                  onSearchChange = viewModel::setSearchQuery,
                  onPickFolder = { folderPickerLauncher.launch(null) },
                  onPickFiles = openFilesPicker,
                  onPlayTrack = { viewModel.playTrackFromCurrentView(it) },
                  onPlayGroup = { grp, shuf -> viewModel.playGroup(grp, shuf) },
                  onDeleteTrack = viewModel::deleteTrackFromLibrary,
                  onClearScope = viewModel::clearScope,
                  modifier = Modifier.fillMaxSize(),
                )
              }

              MainDestination.EQUALIZER -> {
                Row(modifier = Modifier.fillMaxSize()) {
                  EqualizerScreen(
                    dspConfig = dspConfig,
                    audioState = audioState,
                    savedPresets = savedPresets,
                    onCycleEq = viewModel::cycleEqPreset,
                    onSelectPreset = viewModel::selectEqPreset,
                    onToggleLoudness = viewModel::toggleLoudness,
                    onUpdateLowBand = viewModel::updateLowBand,
                    onUpdateMidBand = viewModel::updateMidBand,
                    onUpdateHighBand = viewModel::updateHighBand,
                    onUpdateGraphicBand = viewModel::updateGraphicBand,
                    onResetFlat = viewModel::resetGraphicBandsToFlat,
                    onBassBoostChange = viewModel::setBassBoostDb,
                    onTrebleBoostChange = viewModel::setTrebleBoostDb,
                    onResetBassTreble = viewModel::resetBassTreble,
                    onSelectSurroundMode = viewModel::setSurroundMode,
                    onSurroundIntensityChange = viewModel::setSurroundIntensity,
                    onStereoWidthChange = viewModel::setStereoWidth,
                    onToggleEcho = viewModel::toggleEcho,
                    onEchoDelayChange = viewModel::setEchoDelayMs,
                    onEchoFeedbackChange = viewModel::setEchoFeedback,
                    onEchoMixChange = viewModel::setEchoMix,
                    onSaveCurrentPreset = viewModel::saveCurrentEqPreset,
                    onApplySavedPreset = viewModel::applySavedEqPreset,
                    onDeleteSavedPreset = viewModel::deleteSavedEqPreset,
                    onImportPresetText = viewModel::importEqPresetFromText,
                    modifier = Modifier
                      .weight(1.25f)
                      .fillMaxHeight(),
                  )
                  Box(
                    modifier = Modifier
                      .width(1.dp)
                      .fillMaxHeight()
                      .background(palette.border.copy(alpha = 0.55f)),
                  )
                  PlayerScreen(
                    currentTrack = currentTrack,
                    activeScope = activeScope,
                    scopedCount = scopedTracks.size,
                    artistTracks = artistTracks,
                    folderTracks = folderTracks,
                    dspConfig = dspConfig,
                    audioState = audioState,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::playNext,
                    onPrevious = viewModel::playPrevious,
                    onSeekTo = viewModel::seekTo,
                    onVolumeChange = viewModel::setVolume,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onCycleEq = viewModel::cycleEqPreset,
                    onToggleLoudness = viewModel::toggleLoudness,
                    onPlayTrack = viewModel::playTrackFromQueue,
                    onToggleSurround = viewModel::toggleSurround,
                    onToggleDspEnabled = viewModel::toggleDspEnabled,
                    onOpenLibrary = { viewModel.navigateTo(MainDestination.LIBRARY) },
                    modifier = Modifier
                      .weight(0.75f)
                      .fillMaxHeight(),
                  )
                }
              }
            }
          }
        }
      }
    } else {
      Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
          DeckTopHeader(
            destination = destination,
            trackCount = allTracks.size,
            eqName = dspConfig.preset.displayName(s.isArabic),
            onQuickEqClick = viewModel::cycleEqPreset,
            onOpenSettings = { showSettingsDialog = true },
          )
        },
        bottomBar = {
          Column(modifier = Modifier.fillMaxWidth()) {
            if (destination != MainDestination.PLAYER && currentTrack != null) {
              MiniPlayerBar(
                track = currentTrack!!,
                audioState = audioState,
                onTogglePlayPause = viewModel::togglePlayPause,
                onNext = viewModel::playNext,
                onClick = { viewModel.navigateTo(MainDestination.PLAYER) },
              )
            }
            DeckBottomNavigation(
              destination = destination,
              onNavigate = viewModel::navigateTo,
            )
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          contentAlignment = Alignment.TopCenter,
        ) {
          when (destination) {
            MainDestination.PLAYER -> PlayerScreen(
              currentTrack = currentTrack,
              activeScope = activeScope,
              scopedCount = scopedTracks.size,
              artistTracks = artistTracks,
              folderTracks = folderTracks,
              dspConfig = dspConfig,
              audioState = audioState,
              onTogglePlayPause = viewModel::togglePlayPause,
              onNext = viewModel::playNext,
              onPrevious = viewModel::playPrevious,
              onSeekTo = viewModel::seekTo,
              onVolumeChange = viewModel::setVolume,
              onToggleShuffle = viewModel::toggleShuffle,
              onCycleRepeat = viewModel::cycleRepeatMode,
              onCycleEq = viewModel::cycleEqPreset,
              onToggleLoudness = viewModel::toggleLoudness,
              onPlayTrack = viewModel::playTrackFromQueue,
              onToggleSurround = viewModel::toggleSurround,
              onToggleDspEnabled = viewModel::toggleDspEnabled,
              onOpenLibrary = { viewModel.navigateTo(MainDestination.LIBRARY) },
              modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            )

            MainDestination.LIBRARY -> LibraryScreen(
              libraryTab = libraryTab,
              browsingGroup = browsingGroup,
              activeScope = activeScope,
              groups = groups,
              visibleTracks = visibleTracks,
              currentTrack = currentTrack,
              searchQuery = searchQuery,
              isScanning = isScanning,
              scanProgress = scanProgress,
              onSelectTab = viewModel::setLibraryTab,
              onOpenGroup = viewModel::openGroup,
              onCloseGroup = viewModel::closeGroup,
              onSearchChange = viewModel::setSearchQuery,
              onPickFolder = { folderPickerLauncher.launch(null) },
              onPickFiles = openFilesPicker,
              onPlayTrack = {
                viewModel.playTrackFromCurrentView(it)
                viewModel.navigateTo(MainDestination.PLAYER)
              },
              onPlayGroup = { grp, shuf -> viewModel.playGroup(grp, shuf) },
              onDeleteTrack = viewModel::deleteTrackFromLibrary,
              onClearScope = viewModel::clearScope,
              modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            )

            MainDestination.EQUALIZER -> EqualizerScreen(
              dspConfig = dspConfig,
              audioState = audioState,
              savedPresets = savedPresets,
              onCycleEq = viewModel::cycleEqPreset,
              onSelectPreset = viewModel::selectEqPreset,
              onToggleLoudness = viewModel::toggleLoudness,
              onUpdateLowBand = viewModel::updateLowBand,
              onUpdateMidBand = viewModel::updateMidBand,
              onUpdateHighBand = viewModel::updateHighBand,
              onUpdateGraphicBand = viewModel::updateGraphicBand,
              onResetFlat = viewModel::resetGraphicBandsToFlat,
              onBassBoostChange = viewModel::setBassBoostDb,
              onTrebleBoostChange = viewModel::setTrebleBoostDb,
              onResetBassTreble = viewModel::resetBassTreble,
              onSelectSurroundMode = viewModel::setSurroundMode,
              onSurroundIntensityChange = viewModel::setSurroundIntensity,
              onStereoWidthChange = viewModel::setStereoWidth,
              onToggleEcho = viewModel::toggleEcho,
              onEchoDelayChange = viewModel::setEchoDelayMs,
              onEchoFeedbackChange = viewModel::setEchoFeedback,
              onEchoMixChange = viewModel::setEchoMix,
              onSaveCurrentPreset = viewModel::saveCurrentEqPreset,
              onApplySavedPreset = viewModel::applySavedEqPreset,
              onDeleteSavedPreset = viewModel::deleteSavedEqPreset,
              onImportPresetText = viewModel::importEqPresetFromText,
              modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = palette.chipInactiveFill,
    border = BorderStroke(0.8.dp, palette.rowGlassBorder),
    modifier = modifier
      .size(48.dp)
      .clickable(onClick = onClick)
      .testTag("settings_btn"),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = Icons.Rounded.Settings,
        contentDescription = s.settingsTitle,
        tint = palette.textSecondary,
        modifier = Modifier.size(21.dp),
      )
    }
  }
}

@Composable
private fun DeckTopHeader(
  destination: MainDestination,
  trackCount: Int,
  eqName: String,
  onQuickEqClick: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val destLabel = when (destination) {
    MainDestination.PLAYER -> s.tabPlayer
    MainDestination.LIBRARY -> s.tabLibrary
    MainDestination.EQUALIZER -> s.tabEqualizer
  }
  Surface(
    color = palette.navGlassFill,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.statusBarsPadding()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .padding(end = 6.dp),
        ) {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge.copy(
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$destLabel • ${s.tracksCount(trackCount)}",
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SettingsButton(onClick = onOpenSettings)
          Surface(
            modifier = Modifier
              .clickable(onClick = onQuickEqClick)
              .testTag("header_eq_pill"),
            shape = RoundedCornerShape(12.dp),
            color = palette.cyan.copy(alpha = if (palette.isLight) 0.12f else 0.12f),
            border = BorderStroke(0.8.dp, palette.cyan.copy(alpha = 0.55f)),
          ) {
            Text(
              text = "EQ · $eqName",
              style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                color = palette.cyan,
                fontWeight = FontWeight.SemiBold,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            )
          }
        }
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(0.8.dp)
          .background(palette.border.copy(alpha = 0.55f)),
      )
    }
  }
}

@Composable
private fun MiniPlayerBar(
  track: TrackEntity,
  audioState: AudioEngineState,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onClick: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val total = maxOf(audioState.durationMs, track.durationMs)
  val progress = if (total > 0L) (audioState.positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

  Surface(
    color = palette.navGlassFill,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("mini_player_bar"),
  ) {
    Column {
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
          .fillMaxWidth()
          .height(2.5.dp),
        color = palette.cyan,
        trackColor = palette.wellTop,
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        DeckArtwork(
          artworkPath = track.artworkPath,
          contentDescription = track.title,
          modifier = Modifier.size(44.dp),
          cornerRadius = 10.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall.copy(color = palette.textPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = track.artist,
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.cyan),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onTogglePlayPause) {
          Icon(
            imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (audioState.isPlaying) s.cdPause else s.cdPlay,
            tint = palette.cyan,
            modifier = Modifier.size(28.dp),
          )
        }
        IconButton(onClick = onNext) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = s.cdNext,
            tint = palette.textPrimary,
            modifier = Modifier.size(26.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun DeckBottomNavigation(
  destination: MainDestination,
  onNavigate: (MainDestination) -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(0.8.dp)
        .background(palette.border.copy(alpha = 0.55f)),
    )
    NavigationBar(
      containerColor = palette.navGlassFill,
      tonalElevation = 0.dp,
      windowInsets = WindowInsets.navigationBars,
    ) {
      val items = listOf(
        Triple(MainDestination.PLAYER, s.tabPlayer, Icons.Rounded.Radio),
        Triple(MainDestination.LIBRARY, s.tabLibrary, Icons.Rounded.LibraryMusic),
        Triple(MainDestination.EQUALIZER, s.tabEqualizer, Icons.Rounded.GraphicEq),
      )
      items.forEach { (dest, label, icon) ->
        val selected = destination == dest
        NavigationBarItem(
          selected = selected,
          onClick = { onNavigate(dest) },
          icon = {
            Icon(
              imageVector = icon,
              contentDescription = label,
            )
          },
          label = {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge,
            )
          },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = palette.onCyan,
            selectedTextColor = palette.cyan,
            indicatorColor = palette.cyan,
            unselectedIconColor = palette.textMuted,
            unselectedTextColor = palette.textSecondary,
          ),
          modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
        )
      }
    }
  }
}

@Composable
private fun DeckNavigationRail(
  destination: MainDestination,
  trackCount: Int,
  onNavigate: (MainDestination) -> Unit,
  onOpenSettings: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  NavigationRail(
    containerColor = palette.navGlassFill,
    header = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(palette.cyan.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "MSA",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = palette.cyan,
            ),
          )
        }
        Text(
          text = "$trackCount",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = palette.amber,
          ),
        )
        SettingsButton(onClick = onOpenSettings)
      }
    },
  ) {
    Spacer(modifier = Modifier.height(8.dp))
    val items = listOf(
      Triple(MainDestination.PLAYER, s.tabPlayer, Icons.Rounded.Radio),
      Triple(MainDestination.LIBRARY, s.tabLibrary, Icons.Rounded.LibraryMusic),
      Triple(MainDestination.EQUALIZER, s.tabEqualizer, Icons.Rounded.GraphicEq),
    )
    items.forEach { (dest, label, icon) ->
      val selected = destination == dest
      NavigationRailItem(
        selected = selected,
        onClick = { onNavigate(dest) },
        icon = {
          Icon(
            imageVector = icon,
            contentDescription = label,
          )
        },
        label = {
          Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
          )
        },
        colors = NavigationRailItemDefaults.colors(
          selectedIconColor = palette.onCyan,
          selectedTextColor = palette.cyan,
          indicatorColor = palette.cyan,
          unselectedIconColor = palette.textMuted,
          unselectedTextColor = palette.textSecondary,
        ),
        modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
      )
    }
  }
}
