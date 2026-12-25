package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioEngineState
import com.example.data.TrackEntity
import com.example.model.DspConfig
import com.example.model.FormatUtils
import com.example.model.PlaybackScope
import com.example.model.RepeatMode
import com.example.model.ScopeType
import com.example.model.SurroundMode
import com.example.ui.components.DeckArtwork
import com.example.ui.components.DeckDisplayWell
import com.example.ui.components.DeckPanelCard
import com.example.ui.components.DeckStatusBadge
import com.example.ui.components.LtrContent
import com.example.ui.components.SpectrumAnalyzerCanvas
import com.example.ui.components.StereoVuMeterBar
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.displayName
import java.util.Locale

private enum class PlayerQueueMode {
  ARTIST,
  FOLDER,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
  currentTrack: TrackEntity?,
  activeScope: PlaybackScope,
  scopedCount: Int,
  artistTracks: List<TrackEntity>,
  folderTracks: List<TrackEntity>,
  dspConfig: DspConfig,
  audioState: AudioEngineState,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onCycleEq: () -> Unit,
  onToggleLoudness: () -> Unit,
  onPlayTrack: (TrackEntity) -> Unit,
  onToggleSurround: () -> Unit,
  onToggleDspEnabled: () -> Unit,
  onOpenLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  var isDraggingSeek by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableFloatStateOf(0f) }
  var queueMode by remember { mutableStateOf(PlayerQueueMode.ARTIST) }
  val shownQueueTracks = if (queueMode == PlayerQueueMode.ARTIST) artistTracks else folderTracks

  val totalDuration = maxOf(audioState.durationMs, currentTrack?.durationMs ?: 0L)
  val liveFraction = if (totalDuration > 0L) {
    (audioState.positionMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
  } else 0f
  val shownFraction = if (isDraggingSeek) dragProgress else liveFraction
  val shownMs = if (isDraggingSeek) (dragProgress * totalDuration).toLong() else audioState.positionMs

  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 1. Equalizer / Spectrum Analyzer Display
    item(key = "vfd_well") {
      DeckDisplayWell(
        borderColor = palette.wellBorder,
        cornerRadius = 18.dp,
        contentPadding = 14.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Limited amber cue for status/connection dot
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (audioState.isPlaying) palette.cyan else palette.amber),
            )
            Text(
              text = "DEH-6600 DSP",
              style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = palette.cyan,
                fontSize = 11.5.sp,
              ),
            )
          }

          LtrContent {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              if (!dspConfig.dspEnabled) {
                DeckStatusBadge(
                  label = "FX OFF",
                  active = true,
                  accentColor = palette.amber,
                )
              } else {
                DeckStatusBadge(
                  label = if (dspConfig.loudnessEnabled) "LOUD" else "LOUD OFF",
                  active = dspConfig.loudnessEnabled,
                  accentColor = palette.amber, // Limited amber for LOUD indicator
                )
                DeckStatusBadge(
                  label = if (dspConfig.surroundMode == SurroundMode.OFF) {
                    "SURR OFF"
                  } else {
                    dspConfig.surroundMode.displayName(s.isArabic)
                  },
                  active = dspConfig.surroundMode != SurroundMode.OFF,
                  accentColor = palette.cyan,
                )
                if (dspConfig.echoEnabled) {
                  DeckStatusBadge(
                    label = "ECHO",
                    active = true,
                    accentColor = palette.cyan,
                  )
                }
                if (audioState.autoAttenuationDb < -0.4f) {
                  // Neutral/cyan headroom readout (replaces pink/crimson badge)
                  DeckStatusBadge(
                    label = String.format(Locale.US, "%.1fdB", audioState.autoAttenuationDb),
                    active = false,
                    accentColor = palette.cyan,
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SpectrumAnalyzerCanvas(
          bands = audioState.spectrumBands,
          peaks = audioState.peakBands,
          modifier = Modifier
            .fillMaxWidth()
            .height(88.dp),
          segmentsPerBar = 14,
        )

        Spacer(modifier = Modifier.height(10.dp))

        StereoVuMeterBar(
          vuLeft = audioState.vuLeft,
          vuRight = audioState.vuRight,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 2. Unified Now Playing & Playback Controls Card
    item(key = "now_playing_and_transport") {
      DeckPanelCard(cornerRadius = 18.dp, contentPadding = 14.dp) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          DeckArtwork(
            artworkPath = currentTrack?.artworkPath,
            contentDescription = s.cdAlbumArt,
            modifier = Modifier.size(60.dp),
            cornerRadius = 12.dp,
          )

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            if (currentTrack != null) {
              Text(
                text = currentTrack.title,
                style = MaterialTheme.typography.titleMedium.copy(
                  color = palette.textPrimary,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.5.sp,
                  lineHeight = 20.sp,
                ),
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
              )
              Text(
                text = currentTrack.artist,
                style = MaterialTheme.typography.bodyMedium.copy(
                  color = palette.cyan,
                  fontSize = 12.5.sp,
                  lineHeight = 16.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = buildString {
                  append(currentTrack.album)
                  if (currentTrack.trackNumber > 0) {
                    append(" • #")
                    append(currentTrack.trackNumber)
                  }
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                  color = palette.textSecondary,
                  fontSize = 11.5.sp,
                  lineHeight = 15.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            } else {
              Text(
                text = s.noTrackTitle,
                style = MaterialTheme.typography.titleSmall.copy(
                  color = palette.textPrimary,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = s.noTrackSubtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                  color = palette.textSecondary,
                  fontSize = 11.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (currentTrack == null) {
            FilledTonalButton(
              onClick = onOpenLibrary,
              colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = palette.cyan.copy(alpha = 0.14f),
                contentColor = palette.cyan,
              ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("open_library_empty_btn"),
            ) {
              Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = s.libraryBtn,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
              )
            }
          }
        }

        if (activeScope.type != ScopeType.ALL) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.cyan.copy(alpha = 0.10f),
            border = BorderStroke(0.8.dp, palette.cyan.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = s.playbackScopePrefix(activeScope.label),
                style = MaterialTheme.typography.bodyMedium.copy(
                  color = palette.cyan,
                  fontWeight = FontWeight.Medium,
                  fontSize = 12.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = s.tracksCount(scopedCount),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  color = palette.textSecondary,
                ),
              )
            }
          }
        }

        if (!audioState.errorMessage.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = audioState.errorMessage,
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.amber, fontSize = 12.sp),
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Seek bar
        LtrContent {
          Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
              value = shownFraction,
              onValueChange = {
                isDraggingSeek = true
                dragProgress = it
              },
              onValueChangeFinished = {
                isDraggingSeek = false
                onSeekTo((dragProgress * totalDuration).toLong())
              },
              enabled = totalDuration > 0L,
              thumb = {
                Box(
                  modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (totalDuration > 0L) palette.cyan else palette.textMuted.copy(alpha = 0.45f)),
                )
              },
              track = { sliderState ->
                SliderDefaults.Track(
                  sliderState = sliderState,
                  modifier = Modifier.height(4.dp),
                  colors = SliderDefaults.colors(
                    activeTrackColor = palette.cyan,
                    inactiveTrackColor = palette.border.copy(alpha = 0.65f),
                    disabledActiveTrackColor = palette.border,
                    disabledInactiveTrackColor = palette.border.copy(alpha = 0.45f),
                  ),
                  drawStopIndicator = null,
                  thumbTrackGapSize = 0.dp,
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .testTag("player_seek_slider"),
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = FormatUtils.formatDuration(shownMs),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  color = palette.cyan,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
              Text(
                text = FormatUtils.formatDuration(totalDuration),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  color = palette.textMuted,
                ),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.8.dp, color = palette.border.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        // Transport controls
        LtrContent {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onToggleShuffle,
              modifier = Modifier.testTag("player_shuffle_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = s.cdShuffle,
                tint = if (dspConfig.shuffleEnabled) palette.cyan else palette.textMuted,
                modifier = Modifier.size(21.dp),
              )
            }

            Surface(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onPrevious)
                .testTag("player_prev_btn"),
              shape = CircleShape,
              color = palette.chipInactiveFill,
              border = BorderStroke(0.8.dp, palette.rowGlassBorder),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.SkipPrevious,
                  contentDescription = s.cdPrevious,
                  tint = palette.textPrimary,
                  modifier = Modifier.size(24.dp),
                )
              }
            }

            Box(
              modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(
                  brush = Brush.verticalGradient(
                    colors = listOf(palette.cyan, palette.cyan.copy(alpha = 0.82f)),
                  )
                )
                .clickable(onClick = onTogglePlayPause)
                .testTag("player_play_pause_btn"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (audioState.isPlaying) s.cdPause else s.cdPlay,
                tint = palette.onCyan,
                modifier = Modifier.size(30.dp),
              )
            }

            Surface(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onNext)
                .testTag("player_next_btn"),
              shape = CircleShape,
              color = palette.chipInactiveFill,
              border = BorderStroke(0.8.dp, palette.rowGlassBorder),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.SkipNext,
                  contentDescription = s.cdNext,
                  tint = palette.textPrimary,
                  modifier = Modifier.size(24.dp),
                )
              }
            }

            IconButton(
              onClick = onCycleRepeat,
              modifier = Modifier.testTag("player_repeat_btn"),
            ) {
              val icon = if (dspConfig.repeatMode == RepeatMode.ONE) {
                Icons.Rounded.RepeatOne
              } else {
                Icons.Rounded.Repeat
              }
              Icon(
                imageVector = icon,
                contentDescription = s.cdRepeat,
                tint = if (dspConfig.repeatMode != RepeatMode.OFF) palette.cyan else palette.textMuted,
                modifier = Modifier.size(21.dp),
              )
            }
          }
        }
      }
    }

    // 3. Unified Sound Settings Card (Volume + EQ / LOUD / Surround + 3-Band Summary)
    item(key = "sound_settings_card") {
      DeckPanelCard(cornerRadius = 18.dp, contentPadding = 14.dp) {
        // Volume row (unified cyan accent)
        LtrContent {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = s.cdVolume,
              tint = palette.cyan,
              modifier = Modifier.size(19.dp),
            )
            Slider(
              value = dspConfig.volume,
              onValueChange = onVolumeChange,
              thumb = {
                Box(
                  modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(palette.cyan),
                )
              },
              track = { sliderState ->
                SliderDefaults.Track(
                  sliderState = sliderState,
                  modifier = Modifier.height(5.dp),
                  colors = SliderDefaults.colors(
                    activeTrackColor = palette.cyan,
                    inactiveTrackColor = palette.border.copy(alpha = 0.65f),
                  ),
                  drawStopIndicator = null,
                  thumbTrackGapSize = 0.dp,
                )
              },
              modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .testTag("player_volume_slider"),
            )
            Text(
              text = "${(dspConfig.volume * 100).toInt()}%",
              style = MaterialTheme.typography.labelSmall.copy(
                color = palette.textSecondary,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
              ),
              modifier = Modifier.width(36.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Master EQ & Audio Effects Bypass toggle button
        val fxEnabled = dspConfig.dspEnabled
        val fxAccent = if (fxEnabled) palette.cyan else palette.amber
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleDspEnabled)
            .testTag("player_dsp_bypass_btn"),
          shape = RoundedCornerShape(12.dp),
          color = if (fxEnabled) palette.cyan.copy(alpha = 0.12f) else palette.wellTop,
          border = BorderStroke(
            width = 0.9.dp,
            color = fxAccent.copy(alpha = if (fxEnabled) 0.50f else 0.60f),
          ),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = s.dspEffectsLabel,
                tint = fxAccent,
                modifier = Modifier.size(19.dp),
              )
              Text(
                text = s.dspEffectsLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                  color = palette.textPrimary,
                  fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(fxAccent),
              )
              Text(
                text = if (fxEnabled) s.dspEffectsOn else s.dspEffectsOff,
                style = MaterialTheme.typography.labelSmall.copy(
                  color = fxAccent,
                  fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sound quick controls row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .alpha(if (fxEnabled) 1f else 0.50f),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          DeckHardwareButton(
            title = "EQ",
            value = dspConfig.preset.displayName(s.isArabic),
            icon = Icons.Rounded.GraphicEq,
            accentColor = palette.cyan,
            active = fxEnabled,
            onClick = onCycleEq,
            modifier = Modifier
              .weight(1.2f)
              .testTag("player_eq_cycle_btn"),
          )
          DeckHardwareButton(
            title = "LOUD",
            value = if (dspConfig.loudnessEnabled) s.eqLoudOn else s.eqLoudOff,
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            accentColor = palette.amber, // Limited amber touch for LOUD button
            active = fxEnabled && dspConfig.loudnessEnabled,
            onClick = onToggleLoudness,
            modifier = Modifier
              .weight(0.95f)
              .testTag("player_loudness_btn"),
          )
          DeckHardwareButton(
            title = s.surroundLabel,
            value = if (dspConfig.surroundMode == SurroundMode.OFF) {
              s.offLabel
            } else {
              dspConfig.surroundMode.displayName(s.isArabic)
            },
            icon = Icons.Rounded.SurroundSound,
            accentColor = palette.cyan,
            active = fxEnabled && dspConfig.surroundMode != SurroundMode.OFF,
            onClick = onToggleSurround,
            modifier = Modifier
              .weight(1f)
              .testTag("player_surround_toggle_btn"),
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Inline 3-band EQ summary well
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = palette.wellTop,
          border = BorderStroke(0.8.dp, palette.wellBorder),
          modifier = Modifier
            .fillMaxWidth()
            .alpha(if (fxEnabled) 1f else 0.50f),
        ) {
          LtrContent {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceAround,
            ) {
              BandSummaryItem("LOW", FormatUtils.formatFreqShort(dspConfig.lowBand.freqHz), dspConfig.lowBand.gainDb)
              BandSummaryItem("MID", FormatUtils.formatFreqShort(dspConfig.midBand.freqHz), dspConfig.midBand.gainDb)
              BandSummaryItem("HIGH", FormatUtils.formatFreqShort(dspConfig.highBand.freqHz), dspConfig.highBand.gainDb)
            }
          }
        }
      }
    }

    // 4. Library Queue Section (Unified Artist / Folder Segmented Toggle)
    item(key = "queue_header") {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.wellTop,
          border = BorderStroke(0.8.dp, palette.wellBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            QueueModeTabChip(
              label = s.sameArtistTab,
              icon = Icons.Rounded.Person,
              selected = queueMode == PlayerQueueMode.ARTIST,
              onClick = { queueMode = PlayerQueueMode.ARTIST },
              modifier = Modifier
                .weight(1f)
                .testTag("player_queue_tab_artist"),
            )
            QueueModeTabChip(
              label = s.sameFolderTab,
              icon = Icons.Rounded.Folder,
              selected = queueMode == PlayerQueueMode.FOLDER,
              onClick = { queueMode = PlayerQueueMode.FOLDER },
              modifier = Modifier
                .weight(1f)
                .testTag("player_queue_tab_folder"),
            )
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
              contentDescription = null,
              tint = palette.cyan,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = when {
                currentTrack == null -> s.noSongSelected
                queueMode == PlayerQueueMode.ARTIST -> currentTrack.artist
                else -> currentTrack.folderName
              },
              style = MaterialTheme.typography.labelMedium.copy(
                color = palette.cyan,
                fontWeight = FontWeight.SemiBold,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = s.tracksCount(shownQueueTracks.size),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              color = palette.textSecondary,
            ),
          )
        }
      }
    }

    if (shownQueueTracks.isEmpty()) {
      item(key = "queue_empty") {
        DeckPanelCard(cornerRadius = 18.dp, contentPadding = 14.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = when {
                currentTrack == null -> s.emptyQueueNoTrack
                queueMode == PlayerQueueMode.ARTIST -> s.emptyQueueArtist
                else -> s.emptyQueueFolder
              },
              style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
              onClick = onOpenLibrary,
              colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = palette.cyan.copy(alpha = 0.14f),
                contentColor = palette.cyan,
              ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("queue_open_library_btn"),
            ) {
              Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = s.pickSongsBtn,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
      }
    } else {
      items(shownQueueTracks, key = { it.id }) { track ->
        QueueTrackRow(
          track = track,
          isCurrent = track.id == currentTrack?.id,
          isPlaying = track.id == currentTrack?.id && audioState.isPlaying,
          showTrackNumber = track.trackNumber > 0,
          subtitleText = if (queueMode == PlayerQueueMode.ARTIST) track.album else track.artist,
          onClick = { onPlayTrack(track) },
        )
      }
    }
  }
}

@Composable
private fun QueueModeTabChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  Surface(
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(10.dp),
    color = if (selected) palette.cyan.copy(alpha = if (palette.isLight) 0.16f else 0.18f) else Color.Transparent,
    border = if (selected) BorderStroke(0.8.dp, palette.cyan.copy(alpha = 0.55f)) else null,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) palette.cyan else palette.textMuted,
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          color = if (selected) palette.cyan else palette.textSecondary,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          fontSize = 13.sp,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DeckHardwareButton(
  title: String,
  value: String,
  icon: ImageVector,
  accentColor: Color,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  Surface(
    modifier = modifier
      .height(54.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(12.dp),
    color = if (active) accentColor.copy(alpha = if (palette.isLight) 0.14f else 0.14f) else palette.wellTop,
    border = BorderStroke(
      width = 0.8.dp,
      color = if (active) accentColor.copy(alpha = 0.60f) else palette.wellBorder,
    ),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (active) accentColor else palette.textMuted,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall.copy(
            color = if (active) accentColor else palette.textMuted,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
      Text(
        text = value,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelMedium.copy(
          color = if (active) palette.textPrimary else palette.textSecondary,
          fontWeight = FontWeight.SemiBold,
          fontSize = 11.5.sp,
        ),
      )
    }
  }
}

@Composable
private fun BandSummaryItem(label: String, freq: String, db: Float) {
  val palette = DeckTheme.colors
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = "$label · $freq",
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        color = palette.textMuted,
        fontSize = 10.sp,
      ),
    )
    Text(
      text = FormatUtils.formatDb(db),
      style = MaterialTheme.typography.labelMedium.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = if (kotlin.math.abs(db) > 0.2f) palette.cyan else palette.textSecondary,
      ),
    )
  }
}

@Composable
private fun QueueTrackRow(
  track: TrackEntity,
  isCurrent: Boolean,
  isPlaying: Boolean,
  showTrackNumber: Boolean,
  subtitleText: String,
  onClick: () -> Unit,
) {
  val palette = DeckTheme.colors
  val containerColor = if (isCurrent) {
    palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.14f)
  } else {
    palette.rowGlassFill
  }
  val borderColor = if (isCurrent) {
    palette.cyan.copy(alpha = 0.55f)
  } else {
    palette.rowGlassBorder
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("queue_item_${track.id}"),
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    border = BorderStroke(0.8.dp, borderColor),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (showTrackNumber) {
        Text(
          text = track.trackNumber.toString().padStart(2, '0'),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = if (isCurrent) palette.cyan else palette.textMuted,
            fontWeight = FontWeight.Bold,
          ),
          modifier = Modifier.width(22.dp),
        )
      }

      Box(
        modifier = Modifier.size(42.dp),
        contentAlignment = Alignment.Center,
      ) {
        DeckArtwork(
          artworkPath = track.artworkPath,
          contentDescription = track.title,
          modifier = Modifier.size(42.dp),
          cornerRadius = 8.dp,
        )
        if (isCurrent) {
          Box(
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Color.Black.copy(alpha = 0.50f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = palette.cyan,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(1.dp),
      ) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.bodyMedium.copy(
            color = if (isCurrent) palette.cyan else palette.textPrimary,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitleText,
          style = MaterialTheme.typography.labelSmall.copy(
            color = palette.textSecondary,
            fontSize = 11.sp,
            lineHeight = 14.sp,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      LtrContent {
        Text(
          text = FormatUtils.formatDuration(track.durationMs),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = if (isCurrent) palette.cyan else palette.textMuted,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp,
          ),
        )
      }
    }
  }
}
