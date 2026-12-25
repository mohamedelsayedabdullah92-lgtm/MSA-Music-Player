package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.SavedEqPresetEntity
import com.example.model.DspConfig
import com.example.model.EqShareCodec
import com.example.model.FormatUtils
import com.example.model.SurroundMode
import com.example.ui.theme.AppStrings
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.displayName

@Composable
fun SavedEqPresetsCard(
  dspConfig: DspConfig,
  savedPresets: List<SavedEqPresetEntity>,
  onSavePreset: (String) -> Unit,
  onApplyPreset: (SavedEqPresetEntity) -> Unit,
  onDeletePreset: (SavedEqPresetEntity) -> Unit,
  onImportPresetText: (String) -> Boolean,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val context = LocalContext.current
  var showSaveDialog by remember { mutableStateOf(false) }
  var showImportDialog by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<SavedEqPresetEntity?>(null) }

  if (showSaveDialog) {
    SaveEqPresetDialog(
      defaultName = s.defaultPresetName(savedPresets.size + 1),
      onDismiss = { showSaveDialog = false },
      onConfirm = { name ->
        onSavePreset(name)
        showSaveDialog = false
      },
    )
  }

  if (showImportDialog) {
    ImportEqPresetDialog(
      onDismiss = { showImportDialog = false },
      onImport = { raw ->
        val ok = onImportPresetText(raw)
        if (ok) showImportDialog = false
        ok
      },
    )
  }

  pendingDelete?.let { target ->
    DeleteEqPresetDialog(
      presetName = target.name,
      onDismiss = { pendingDelete = null },
      onConfirm = {
        onDeletePreset(target)
        pendingDelete = null
      },
    )
  }

  DeckPanelCard {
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
          imageVector = Icons.Rounded.Bookmarks,
          contentDescription = null,
          tint = palette.cyan,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = s.savedPresetsTitle,
          style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
        )
      }
      DeckStatusBadge(
        label = "${savedPresets.size}",
        active = savedPresets.isNotEmpty(),
        accentColor = palette.cyan,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        modifier = Modifier
          .weight(1.1f)
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable { showSaveDialog = true }
          .testTag("eq_save_current_btn"),
        shape = RoundedCornerShape(12.dp),
        color = palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.18f),
        border = BorderStroke(1.2.dp, palette.cyan.copy(alpha = 0.8f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.BookmarkAdd,
            contentDescription = null,
            tint = palette.cyan,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = s.saveCurrentBtn,
            style = MaterialTheme.typography.labelMedium.copy(
              color = palette.cyan,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
        }
      }

      Surface(
        modifier = Modifier
          .weight(0.95f)
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable {
            shareEqProfile(
              context = context,
              s = s,
              name = dspConfig.preset.displayName(s.isArabic),
              cfg = dspConfig,
            )
          }
          .testTag("eq_share_current_btn"),
        shape = RoundedCornerShape(12.dp),
        color = palette.amber.copy(alpha = if (palette.isLight) 0.14f else 0.16f),
        border = BorderStroke(1.2.dp, palette.amber.copy(alpha = 0.72f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            tint = palette.amber,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = s.shareBtn,
            style = MaterialTheme.typography.labelMedium.copy(
              color = palette.amber,
              fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
          )
        }
      }

      Surface(
        modifier = Modifier
          .weight(0.95f)
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable { showImportDialog = true }
          .testTag("eq_import_btn"),
        shape = RoundedCornerShape(12.dp),
        color = palette.chipInactiveFill,
        border = BorderStroke(1.dp, palette.rowGlassBorder),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentPaste,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = s.importBtn,
            style = MaterialTheme.typography.labelMedium.copy(
              color = palette.textPrimary,
              fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (savedPresets.isEmpty()) {
      DeckDisplayWell(cornerRadius = 12.dp) {
        Text(
          text = s.savedPresetsEmptyHint,
          style = MaterialTheme.typography.bodyMedium.copy(
            color = palette.textMuted,
            fontSize = 11.5.sp,
          ),
        )
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        savedPresets.forEach { preset ->
          SavedPresetRow(
            preset = preset,
            onApply = { onApplyPreset(preset) },
            onShare = {
              val previewCfg = DspConfig(
                lowBand = com.example.model.ParametricBandConfig(preset.lowFreq, preset.lowGain, preset.lowQ),
                midBand = com.example.model.ParametricBandConfig(preset.midFreq, preset.midGain, preset.midQ),
                highBand = com.example.model.ParametricBandConfig(preset.highFreq, preset.highGain, preset.highQ),
                graphicBands = com.example.data.MusicRepository.parseGraphicCsv(preset.graphicCsv),
                bassBoostDb = preset.bassBoostDb,
                trebleBoostDb = preset.trebleBoostDb,
                loudnessEnabled = preset.loudnessEnabled,
                surroundMode = SurroundMode.fromId(preset.surroundModeId),
                surroundIntensity = preset.surroundIntensity,
                stereoWidth = preset.stereoWidth,
                echoEnabled = preset.echoEnabled,
                echoDelayMs = preset.echoDelayMs,
                echoFeedback = preset.echoFeedback,
                echoMix = preset.echoMix,
              )
              shareEqProfile(context, s, preset.name, previewCfg)
            },
            onDelete = { pendingDelete = preset },
          )
        }
      }
    }
  }
}

@Composable
private fun SavedPresetRow(
  preset: SavedEqPresetEntity,
  onApply: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val surr = SurroundMode.fromId(preset.surroundModeId)
  val summary = buildString {
    append("L ${FormatUtils.formatDb(preset.lowGain)}")
    append(" · M ${FormatUtils.formatDb(preset.midGain)}")
    append(" · H ${FormatUtils.formatDb(preset.highGain)}")
    if (preset.bassBoostDb != 0f) append(" · B ${FormatUtils.formatDb(preset.bassBoostDb)}")
    if (preset.trebleBoostDb != 0f) append(" · T ${FormatUtils.formatDb(preset.trebleBoostDb)}")
    if (preset.loudnessEnabled) append(" · LOUD")
    if (surr != SurroundMode.OFF) append(" · ${surr.displayName(s.isArabic)}")
    if (preset.echoEnabled) append(" · ECHO")
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onApply)
      .testTag("saved_preset_item_${preset.id}"),
    shape = RoundedCornerShape(12.dp),
    color = palette.rowGlassFill,
    border = BorderStroke(1.dp, palette.rowGlassBorder),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = preset.name,
          style = MaterialTheme.typography.titleSmall.copy(
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        LtrContent {
          Text(
            text = summary,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              color = palette.cyan,
              fontSize = 10.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onShare,
        modifier = Modifier.testTag("saved_preset_share_${preset.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Share,
          contentDescription = s.cdSharePreset(preset.name),
          tint = palette.amber,
          modifier = Modifier.size(19.dp),
        )
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("saved_preset_delete_${preset.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = s.cdDeletePreset(preset.name),
          tint = palette.crimson,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

@Composable
private fun SaveEqPresetDialog(
  defaultName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  var name by remember { mutableStateOf(defaultName) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = palette.dialogBg,
      border = BorderStroke(1.dp, palette.cardTopHighlight),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("save_eq_preset_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = s.saveDialogTitle,
          style = MaterialTheme.typography.titleMedium.copy(
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
          ),
        )
        Text(
          text = s.saveDialogMsg,
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 12.sp),
        )
        OutlinedTextField(
          value = name,
          onValueChange = { if (it.length <= 48) name = it },
          label = { Text(s.presetNameLabel) },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.cyan,
            unfocusedBorderColor = palette.borderBright,
            focusedLabelColor = palette.cyan,
            unfocusedLabelColor = palette.textMuted,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.inputFocusedFill,
            unfocusedContainerColor = palette.inputUnfocusedFill,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("save_eq_name_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(s.actionCancel, color = palette.textSecondary)
          }
          Button(
            onClick = { onConfirm(name.trim().ifEmpty { defaultName }) },
            colors = ButtonDefaults.buttonColors(
              containerColor = palette.cyan,
              contentColor = palette.onCyan,
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("save_eq_confirm_btn"),
          ) {
            Text(s.saveBtn, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun ImportEqPresetDialog(
  onDismiss: () -> Unit,
  onImport: (String) -> Boolean,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  val context = LocalContext.current
  var rawText by remember { mutableStateOf("") }
  var hasError by remember { mutableStateOf(false) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = palette.dialogBg,
      border = BorderStroke(1.dp, palette.cardTopHighlight),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("import_eq_preset_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = s.importDialogTitle,
          style = MaterialTheme.typography.titleMedium.copy(
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
          ),
        )
        Text(
          text = s.importDialogMsg,
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 12.sp),
        )
        OutlinedTextField(
          value = rawText,
          onValueChange = {
            rawText = it
            hasError = false
          },
          label = { Text(s.importCodeLabel) },
          minLines = 3,
          maxLines = 5,
          isError = hasError,
          supportingText = if (hasError) {
            { Text(s.importCodeError, color = palette.crimson) }
          } else null,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.cyan,
            unfocusedBorderColor = palette.borderBright,
            focusedLabelColor = palette.cyan,
            unfocusedLabelColor = palette.textMuted,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.inputFocusedFill,
            unfocusedContainerColor = palette.inputUnfocusedFill,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("import_eq_code_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilledTonalButton(
            onClick = {
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
              if (clipText.isNotBlank()) {
                rawText = clipText
                hasError = false
              }
            },
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = palette.chipInactiveFill,
              contentColor = palette.textPrimary,
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("import_eq_paste_btn"),
          ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(s.pasteBtn)
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(
              onClick = onDismiss,
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text(s.actionCancel, color = palette.textSecondary)
            }
            Button(
              onClick = {
                val ok = onImport(rawText)
                if (!ok) hasError = true
              },
              enabled = rawText.isNotBlank(),
              colors = ButtonDefaults.buttonColors(
                containerColor = palette.cyan,
                contentColor = palette.onCyan,
              ),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("import_eq_confirm_btn"),
            ) {
              Text(s.importBtn, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeleteEqPresetDialog(
  presetName: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = palette.dialogBg,
      border = BorderStroke(1.dp, palette.cardTopHighlight),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = s.deletePresetTitle,
          style = MaterialTheme.typography.titleMedium.copy(
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
          ),
        )
        Text(
          text = s.deletePresetMsg(presetName),
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(s.actionCancel, color = palette.textSecondary)
          }
          Button(
            onClick = onConfirm,
            colors = ButtonDefaults.buttonColors(
              containerColor = palette.crimson,
              contentColor = palette.textPrimary,
            ),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(s.actionDelete, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private fun shareEqProfile(
  context: Context,
  s: AppStrings,
  name: String,
  cfg: DspConfig,
) {
  val shareText = EqShareCodec.encodeShareText(name, cfg, isArabic = s.isArabic)
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, s.sharePresetSubject(name))
    putExtra(Intent.EXTRA_TEXT, shareText)
  }
  try {
    context.startActivity(Intent.createChooser(sendIntent, s.shareChooserTitle))
  } catch (_: Exception) {
    Toast.makeText(context, s.shareErrorToast, Toast.LENGTH_SHORT).show()
  }
}
