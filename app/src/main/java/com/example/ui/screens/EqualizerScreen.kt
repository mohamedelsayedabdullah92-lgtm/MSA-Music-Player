package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioEngineState
import com.example.data.SavedEqPresetEntity
import com.example.model.DspConfig
import com.example.model.EqPreset
import com.example.model.FormatUtils
import com.example.model.ParametricBandConfig
import com.example.model.SurroundMode
import com.example.ui.components.DeckDisplayWell
import com.example.ui.components.DeckGlowChip
import com.example.ui.components.DeckPanelCard
import com.example.ui.components.DeckStatusBadge
import com.example.ui.components.EqResponseCurveCanvas
import com.example.ui.components.IrEnvelopeCanvas
import com.example.ui.components.LtrContent
import com.example.ui.components.SavedEqPresetsCard
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.description
import com.example.ui.theme.displayName
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
  dspConfig: DspConfig,
  audioState: AudioEngineState,
  savedPresets: List<SavedEqPresetEntity>,
  onCycleEq: () -> Unit,
  onSelectPreset: (EqPreset) -> Unit,
  onToggleLoudness: () -> Unit,
  onUpdateLowBand: (Int?, Float?, Float?) -> Unit,
  onUpdateMidBand: (Int?, Float?, Float?) -> Unit,
  onUpdateHighBand: (Int?, Float?, Float?) -> Unit,
  onUpdateGraphicBand: (Int, Float) -> Unit,
  onResetFlat: () -> Unit,
  onBassBoostChange: (Float) -> Unit,
  onTrebleBoostChange: (Float) -> Unit,
  onResetBassTreble: () -> Unit,
  onSelectSurroundMode: (SurroundMode) -> Unit,
  onSurroundIntensityChange: (Float) -> Unit,
  onStereoWidthChange: (Float) -> Unit,
  onToggleEcho: () -> Unit,
  onEchoDelayChange: (Float) -> Unit,
  onEchoFeedbackChange: (Float) -> Unit,
  onEchoMixChange: (Float) -> Unit,
  onSaveCurrentPreset: (String) -> Unit,
  onApplySavedPreset: (SavedEqPresetEntity) -> Unit,
  onDeleteSavedPreset: (SavedEqPresetEntity) -> Unit,
  onImportPresetText: (String) -> Boolean,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val scrollState = rememberScrollState()
  val autoAttenDb = dspConfig.computeAutoAttenuationDb()

  Column(
    modifier = modifier
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    DeckDisplayWell(borderColor = palette.cyan.copy(alpha = 0.35f), cornerRadius = 16.dp) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.cyan, modifier = Modifier.size(18.dp))
          Text(
            text = s.freqCurveTitle,
            style = MaterialTheme.typography.titleSmall.copy(color = palette.textPrimary),
          )
        }
        DeckStatusBadge(
          label = if (autoAttenDb < -0.2f) String.format(java.util.Locale.US, "HEADROOM %.1f dB", autoAttenDb) else "0.0 dB",
          active = autoAttenDb < -0.2f,
          accentColor = if (autoAttenDb < -6f) palette.crimson else palette.amber,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      EqResponseCurveCanvas(
        dspConfig = dspConfig,
        modifier = Modifier
          .fillMaxWidth()
          .height(118.dp),
      )

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = s.autoHeadroomNote,
        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textMuted, fontSize = 11.sp),
      )
    }

    val toneActive = dspConfig.bassBoostDb != 0f || dspConfig.trebleBoostDb != 0f
    DeckPanelCard(
      borderColor = if (toneActive) palette.cyan.copy(alpha = 0.45f) else palette.cardBottomRim,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            Icons.Rounded.Tune,
            contentDescription = null,
            tint = palette.cyan,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = s.bassTrebleTitle,
            style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
          )
        }
        TextButton(
          onClick = onResetBassTreble,
          enabled = toneActive,
          modifier = Modifier.testTag("tone_reset_btn"),
        ) {
          Icon(
            Icons.Rounded.Refresh,
            contentDescription = null,
            tint = if (toneActive) palette.cyan else palette.textMuted,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = s.resetBtn,
            color = if (toneActive) palette.cyan else palette.textMuted,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      ToneControlSlider(
        label = s.bassLabel,
        freqHint = "100 Hz",
        valueDb = dspConfig.bassBoostDb,
        onValueChange = onBassBoostChange,
        sliderTag = "bass_boost_slider",
      )

      Spacer(modifier = Modifier.height(10.dp))

      ToneControlSlider(
        label = s.trebleLabel,
        freqHint = "8 kHz",
        valueDb = dspConfig.trebleBoostDb,
        onValueChange = onTrebleBoostChange,
        sliderTag = "treble_boost_slider",
      )
    }

    DeckPanelCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          modifier = Modifier
            .weight(1.25f)
            .height(48.dp)
            .clickable(onClick = onCycleEq)
            .testTag("eq_cycle_button"),
          shape = RoundedCornerShape(12.dp),
          color = palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.18f),
          border = BorderStroke(1.5.dp, palette.cyan),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.cyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "EQ: ${dspConfig.preset.displayName(s.isArabic)}",
              style = MaterialTheme.typography.labelLarge.copy(color = palette.cyan),
              maxLines = 1,
            )
          }
        }

        Surface(
          modifier = Modifier
            .weight(0.95f)
            .height(48.dp)
            .clickable(onClick = onToggleLoudness)
            .testTag("eq_loudness_toggle"),
          shape = RoundedCornerShape(12.dp),
          color = if (dspConfig.loudnessEnabled) palette.amber.copy(alpha = if (palette.isLight) 0.15f else 0.18f) else palette.chipInactiveFill,
          border = BorderStroke(1.5.dp, if (dspConfig.loudnessEnabled) palette.amber else palette.chipInactiveBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = null,
              tint = if (dspConfig.loudnessEnabled) palette.amber else palette.textMuted,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "LOUD",
              style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (dspConfig.loudnessEnabled) palette.amber else palette.textSecondary,
              ),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = s.carrozzeriaPresetsTitle,
        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 12.sp),
      )
      Spacer(modifier = Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EqPreset.cycleOrder) { preset ->
          DeckGlowChip(
            text = preset.displayName(s.isArabic),
            selected = dspConfig.preset == preset,
            onClick = { onSelectPreset(preset) },
            accentColor = palette.cyan,
            isMono = true,
            modifier = Modifier.testTag("preset_${preset.id.lowercase()}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = s.extraPresetsTitle,
        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 12.sp),
      )
      Spacer(modifier = Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EqPreset.extraPresets) { preset ->
          DeckGlowChip(
            text = preset.displayName(s.isArabic),
            selected = dspConfig.preset == preset,
            onClick = { onSelectPreset(preset) },
            accentColor = palette.amber,
            isMono = preset != EqPreset.TARAB,
            modifier = Modifier.testTag("preset_${preset.id.lowercase()}"),
          )
        }
      }
    }

    SavedEqPresetsCard(
      dspConfig = dspConfig,
      savedPresets = savedPresets,
      onSavePreset = onSaveCurrentPreset,
      onApplyPreset = onApplySavedPreset,
      onDeletePreset = onDeleteSavedPreset,
      onImportPresetText = onImportPresetText,
    )

    DeckPanelCard(
      borderColor = if (dspConfig.surroundMode != SurroundMode.OFF) palette.emerald.copy(alpha = 0.55f) else palette.cardBottomRim,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = palette.emerald, modifier = Modifier.size(20.dp))
          Text(
            text = s.surroundTitle,
            style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
          )
        }
        DeckStatusBadge(
          label = dspConfig.surroundMode.displayName(s.isArabic),
          active = dspConfig.surroundMode != SurroundMode.OFF,
          accentColor = palette.emerald,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      DeckDisplayWell(cornerRadius = 10.dp) {
        IrEnvelopeCanvas(
          irPreview = audioState.irPreview,
          active = dspConfig.surroundMode != SurroundMode.OFF,
          modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = dspConfig.surroundMode.description(s.isArabic),
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 11.sp),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SurroundMode.entries) { mode ->
          DeckGlowChip(
            text = mode.displayName(s.isArabic),
            selected = dspConfig.surroundMode == mode,
            onClick = { onSelectSurroundMode(mode) },
            accentColor = if (mode == SurroundMode.CONCERT) palette.amber else palette.emerald,
            isMono = mode == SurroundMode.OFF || mode == SurroundMode.CONCERT,
            modifier = Modifier.testTag("surround_${mode.id.lowercase()}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      LtrContent {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = s.surroundMixLabel,
              style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
            )
            Text(
              text = "${(dspConfig.surroundIntensity * 100).toInt()}%",
              style = MaterialTheme.typography.labelMedium.copy(color = palette.emerald, fontWeight = FontWeight.Bold),
            )
          }
          Slider(
            value = dspConfig.surroundIntensity,
            onValueChange = onSurroundIntensityChange,
            colors = SliderDefaults.colors(
              thumbColor = palette.emerald,
              activeTrackColor = palette.emerald,
              inactiveTrackColor = palette.borderBright.copy(alpha = 0.45f),
            ),
            modifier = Modifier.testTag("surround_intensity_slider"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = s.stereoWidthLabel,
              style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
            )
            Text(
              text = "${(dspConfig.stereoWidth * 100).toInt()}%",
              style = MaterialTheme.typography.labelMedium.copy(color = palette.cyan, fontWeight = FontWeight.Bold),
            )
          }
          Slider(
            value = dspConfig.stereoWidth,
            onValueChange = onStereoWidthChange,
            valueRange = 0f..2f,
            colors = SliderDefaults.colors(
              thumbColor = palette.cyan,
              activeTrackColor = palette.cyan,
              inactiveTrackColor = palette.borderBright.copy(alpha = 0.45f),
            ),
            modifier = Modifier.testTag("stereo_width_slider"),
          )
        }
      }
    }

    DeckPanelCard(
      borderColor = if (dspConfig.echoEnabled) palette.violet.copy(alpha = 0.65f) else palette.cardBottomRim,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = palette.violet,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = s.echoTitle,
            style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
          )
        }
        Surface(
          modifier = Modifier
            .clickable(onClick = onToggleEcho)
            .testTag("echo_toggle_btn"),
          shape = RoundedCornerShape(10.dp),
          color = if (dspConfig.echoEnabled) palette.violet.copy(alpha = if (palette.isLight) 0.16f else 0.24f) else palette.chipInactiveFill,
          border = BorderStroke(
            width = 1.4.dp,
            color = if (dspConfig.echoEnabled) palette.violet else palette.chipInactiveBorder,
          ),
        ) {
          Text(
            text = if (dspConfig.echoEnabled) s.onLabel else s.offLabel,
            style = MaterialTheme.typography.labelLarge.copy(
              color = if (dspConfig.echoEnabled) palette.violet else palette.textSecondary,
              fontSize = 12.sp,
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      LtrContent {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(160f to "160ms", 280f to "280ms", 420f to "420ms", 600f to "600ms").forEach { (ms, lbl) ->
            DeckGlowChip(
              text = lbl,
              selected = kotlin.math.abs(dspConfig.echoDelayMs - ms) < 15f,
              onClick = {
                if (!dspConfig.echoEnabled) onToggleEcho()
                onEchoDelayChange(ms)
              },
              accentColor = palette.violet,
              isMono = true,
              modifier = Modifier
                .weight(1f)
                .testTag("echo_preset_${ms.toInt()}"),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = s.echoDelayLabel,
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
          )
          Text(
            text = "${dspConfig.echoDelayMs.toInt()} ms",
            style = MaterialTheme.typography.labelMedium.copy(color = palette.violet, fontWeight = FontWeight.Bold),
          )
        }
        Slider(
          value = dspConfig.echoDelayMs,
          onValueChange = onEchoDelayChange,
          valueRange = 80f..750f,
          colors = SliderDefaults.colors(
            thumbColor = palette.violet,
            activeTrackColor = palette.violet,
            inactiveTrackColor = palette.borderBright.copy(alpha = 0.45f),
          ),
          modifier = Modifier.testTag("echo_delay_slider"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = s.echoFeedbackLabel,
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
          )
          Text(
            text = "${(dspConfig.echoFeedback * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium.copy(color = palette.cyan, fontWeight = FontWeight.Bold),
          )
        }
        Slider(
          value = dspConfig.echoFeedback,
          onValueChange = onEchoFeedbackChange,
          valueRange = 0f..0.75f,
          colors = SliderDefaults.colors(
            thumbColor = palette.cyan,
            activeTrackColor = palette.cyan,
            inactiveTrackColor = palette.borderBright.copy(alpha = 0.45f),
          ),
          modifier = Modifier.testTag("echo_feedback_slider"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = s.echoMixLabel,
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
          )
          Text(
            text = "${(dspConfig.echoMix * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium.copy(color = palette.amber, fontWeight = FontWeight.Bold),
          )
        }
        Slider(
          value = dspConfig.echoMix,
          onValueChange = onEchoMixChange,
          valueRange = 0f..1f,
          colors = SliderDefaults.colors(
            thumbColor = palette.amber,
            activeTrackColor = palette.amber,
            inactiveTrackColor = palette.borderBright.copy(alpha = 0.45f),
          ),
          modifier = Modifier.testTag("echo_mix_slider"),
        )
      }
    }

    DeckPanelCard {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.Tune, contentDescription = null, tint = palette.cyan, modifier = Modifier.size(18.dp))
        Text(
          text = s.parametricTitle,
          style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
        )
      }
      Spacer(modifier = Modifier.height(10.dp))

      ParametricBandControlCard(
        title = s.lowBandTitle,
        band = dspConfig.lowBand,
        freqOptions = DspConfig.LOW_FREQS,
        accentColor = palette.amber,
        tagPrefix = "param_low",
        onFreqSelected = { onUpdateLowBand(it, null, null) },
        onGainChange = { onUpdateLowBand(null, it, null) },
        onQSelected = { onUpdateLowBand(null, null, it) },
      )
      Spacer(modifier = Modifier.height(10.dp))

      ParametricBandControlCard(
        title = s.midBandTitle,
        band = dspConfig.midBand,
        freqOptions = DspConfig.MID_FREQS,
        accentColor = palette.cyan,
        tagPrefix = "param_mid",
        onFreqSelected = { onUpdateMidBand(it, null, null) },
        onGainChange = { onUpdateMidBand(null, it, null) },
        onQSelected = { onUpdateMidBand(null, null, it) },
      )
      Spacer(modifier = Modifier.height(10.dp))

      ParametricBandControlCard(
        title = s.highBandTitle,
        band = dspConfig.highBand,
        freqOptions = DspConfig.HIGH_FREQS,
        accentColor = palette.emerald,
        tagPrefix = "param_high",
        onFreqSelected = { onUpdateHighBand(it, null, null) },
        onGainChange = { onUpdateHighBand(null, it, null) },
        onQSelected = { onUpdateHighBand(null, null, it) },
      )
    }

    DeckPanelCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = s.graphicEqTitle,
          style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
        )
        TextButton(
          onClick = onResetFlat,
          modifier = Modifier.testTag("eq_reset_flat_btn"),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.amber, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(s.resetBtn, color = palette.amber, style = MaterialTheme.typography.labelLarge)
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      DeckDisplayWell(cornerRadius = 12.dp, contentPadding = 8.dp) {
        LtrContent {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DspConfig.GRAPHIC_LABELS.forEachIndexed { index, label ->
              val gain = dspConfig.graphicBands.getOrElse(index) { 0f }
              VerticalEqFader(
                label = label,
                gainDb = gain,
                onGainChange = { onUpdateGraphicBand(index, it) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("graphic_band_$index"),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToneControlSlider(
  label: String,
  freqHint: String,
  valueDb: Float,
  onValueChange: (Float) -> Unit,
  sliderTag: String,
) {
  val palette = DeckTheme.colors
  val isBoosted = valueDb != 0f
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium.copy(
            color = palette.textPrimary,
            fontWeight = FontWeight.Medium,
          ),
        )
        LtrContent {
          Text(
            text = freqHint,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              color = palette.textMuted,
              fontSize = 10.sp,
            ),
          )
        }
      }
      LtrContent {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (isBoosted) palette.cyan.copy(alpha = 0.14f) else palette.chipInactiveFill,
          border = BorderStroke(0.8.dp, if (isBoosted) palette.cyan.copy(alpha = 0.45f) else palette.border),
        ) {
          Text(
            text = FormatUtils.formatDb(valueDb),
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = if (isBoosted) palette.cyan else palette.textSecondary,
              fontSize = 11.sp,
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
    LtrContent {
      Slider(
        value = valueDb,
        onValueChange = { raw ->
          val snapped = (raw * 2f).roundToInt() / 2f
          onValueChange(snapped.coerceIn(-12f, 12f))
        },
        valueRange = -12f..12f,
        thumb = {
          Box(
            modifier = Modifier
              .size(16.dp)
              .clip(CircleShape)
              .background(palette.cyan),
          )
        },
        track = { sliderState ->
          SliderDefaults.Track(
            sliderState = sliderState,
            modifier = Modifier.height(4.dp),
            colors = SliderDefaults.colors(
              activeTrackColor = palette.cyan,
              inactiveTrackColor = palette.border.copy(alpha = 0.65f),
            ),
          )
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag(sliderTag),
      )
    }
  }
}

@Composable
private fun ParametricBandControlCard(
  title: String,
  band: ParametricBandConfig,
  freqOptions: List<Int>,
  accentColor: Color,
  tagPrefix: String,
  onFreqSelected: (Int) -> Unit,
  onGainChange: (Float) -> Unit,
  onQSelected: (Float) -> Unit,
) {
  val palette = DeckTheme.colors
  DeckDisplayWell(
    borderColor = accentColor.copy(alpha = 0.35f),
    cornerRadius = 12.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(color = accentColor, fontWeight = FontWeight.Bold),
      )
      LtrContent {
        Text(
          text = "${FormatUtils.formatFreqHz(band.freqHz)}  •  ${FormatUtils.formatDb(band.gainDb)}  •  Q ${FormatUtils.formatQ(band.q)}",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LtrContent {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        freqOptions.forEach { freq ->
          DeckGlowChip(
            text = FormatUtils.formatFreqShort(freq),
            selected = band.freqHz == freq,
            onClick = { onFreqSelected(freq) },
            accentColor = accentColor,
            isMono = true,
            modifier = Modifier
              .weight(1f)
              .testTag("${tagPrefix}_freq_$freq"),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Slider(
        value = band.gainDb,
        onValueChange = { onGainChange(kotlin.math.round(it * 2f) / 2f) },
        valueRange = -12f..12f,
        colors = SliderDefaults.colors(
          thumbColor = accentColor,
          activeTrackColor = accentColor,
          inactiveTrackColor = palette.borderBright.copy(alpha = 0.45f),
        ),
        modifier = Modifier.testTag("${tagPrefix}_gain_slider"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Q",
          style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = palette.textMuted,
            fontWeight = FontWeight.Bold,
          ),
          modifier = Modifier.width(16.dp),
        )
        DspConfig.Q_VALUES.forEach { qVal ->
          DeckGlowChip(
            text = FormatUtils.formatQ(qVal),
            selected = kotlin.math.abs(band.q - qVal) < 0.02f,
            onClick = { onQSelected(qVal) },
            accentColor = accentColor,
            isMono = true,
            modifier = Modifier
              .weight(1f)
              .testTag("${tagPrefix}_q_${(qVal * 100).toInt()}"),
          )
        }
      }
    }
  }
}

@Composable
private fun VerticalEqFader(
  label: String,
  gainDb: Float,
  onGainChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  var trackHeightPx by remember { mutableFloatStateOf(1f) }

  fun updateFromY(y: Float) {
    val norm = (1f - (y / trackHeightPx)).coerceIn(0f, 1f)
    val db = -12f + norm * 24f
    val snapped = kotlin.math.round(db * 2f) / 2f
    onGainChange(snapped)
  }

  val faderHeightDp = 152f
  val knobHeightDp = 18f

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Text(
      text = if (gainDb > 0f) "+${gainDb.toInt()}" else "${gainDb.toInt()}",
      maxLines = 1,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = when {
          gainDb > 0.2f -> palette.cyan
          gainDb < -0.2f -> palette.textSecondary
          else -> palette.textMuted
        },
        fontSize = 8.5.sp,
      ),
    )

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(faderHeightDp.dp)
        .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
        .pointerInput(Unit) {
          detectTapGestures { offset -> updateFromY(offset.y) }
        }
        .pointerInput(Unit) {
          detectDragGestures { change, _ ->
            change.consume()
            updateFromY(change.position.y)
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .width(4.dp)
          .fillMaxHeight()
          .clip(RoundedCornerShape(2.dp))
          .background(palette.faderRail),
      )

      Box(
        modifier = Modifier
          .width(14.dp)
          .height(1.5.dp)
          .background(palette.borderBright.copy(alpha = 0.7f)),
      )

      val norm = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
      val barTopFrac = if (norm >= 0.5f) 1f - norm else 0.5f
      val barBottomFrac = if (norm >= 0.5f) 0.5f else norm
      val barHeightFrac = (1f - barTopFrac - barBottomFrac).coerceAtLeast(0f)

      if (barHeightFrac > 0.01f) {
        Box(
          modifier = Modifier
            .align(if (norm >= 0.5f) Alignment.BottomCenter else Alignment.TopCenter)
            .padding(
              bottom = if (norm >= 0.5f) (faderHeightDp / 2f).dp else 0.dp,
              top = if (norm < 0.5f) (faderHeightDp / 2f).dp else 0.dp,
            )
            .width(4.dp)
            .height((barHeightFrac * faderHeightDp).dp)
            .clip(RoundedCornerShape(2.dp))
            .background(
              Brush.verticalGradient(
                if (norm >= 0.5f) listOf(palette.cyan, palette.emerald)
                else listOf(palette.cyan.copy(alpha = 0.55f), palette.textMuted)
              )
            ),
        )
      }

      val topOffset = ((1f - norm) * (faderHeightDp - knobHeightDp)).dp
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = topOffset)
          .width(22.dp)
          .height(knobHeightDp.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(
            Brush.verticalGradient(
              listOf(palette.faderKnobTop, palette.faderKnobBottom)
            )
          )
          .border(
            width = 0.8.dp,
            color = if (kotlin.math.abs(gainDb) > 0.2f) palette.cyan else palette.borderBright,
            shape = RoundedCornerShape(4.dp),
          ),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .width(12.dp)
            .height(1.5.dp)
            .background(if (gainDb >= 0f) palette.cyan else palette.textSecondary),
        )
      }
    }

    Text(
      text = label,
      maxLines = 1,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        color = palette.textSecondary,
        fontSize = 8.5.sp,
      ),
    )
  }
}
