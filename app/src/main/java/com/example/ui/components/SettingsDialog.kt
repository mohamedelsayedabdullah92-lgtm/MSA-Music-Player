package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.LocalAppStrings

@Composable
fun SettingsDialog(
  themeMode: AppThemeMode,
  appLanguage: AppLanguage,
  onSelectTheme: (AppThemeMode) -> Unit,
  onSelectLanguage: (AppLanguage) -> Unit,
  onOpenDeveloperInfo: () -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = palette.dialogBg,
      border = BorderStroke(1.dp, palette.cardTopHighlight),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("settings_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.18f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = s.settingsTitle,
              tint = palette.cyan,
              modifier = Modifier.size(24.dp),
            )
          }
          Text(
            text = s.settingsTitle,
            style = MaterialTheme.typography.titleLarge.copy(
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
            ),
          )
        }

        // Theme section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = s.themeSectionTitle,
            style = MaterialTheme.typography.labelLarge.copy(
              color = palette.textSecondary,
              fontWeight = FontWeight.Bold,
            ),
          )
          val themeItems = listOf(
            Triple(AppThemeMode.DARK_GLASS, s.themeDarkGlass, Icons.Rounded.AutoAwesome),
            Triple(AppThemeMode.AMOLED, s.themeAmoled, Icons.Rounded.Contrast),
            Triple(AppThemeMode.LIGHT, s.themeLight, Icons.Rounded.LightMode),
          )
          themeItems.forEach { (mode, label, icon) ->
            SettingsSelectableRow(
              label = label,
              icon = icon,
              selected = mode == themeMode,
              accentColor = palette.cyan,
              onClick = { onSelectTheme(mode) },
              modifier = Modifier.testTag("settings_theme_${mode.id.lowercase()}"),
            )
          }
        }

        // Language section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = s.languageSectionTitle,
            style = MaterialTheme.typography.labelLarge.copy(
              color = palette.textSecondary,
              fontWeight = FontWeight.Bold,
            ),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AppLanguage.entries.forEach { lang ->
              val selected = lang == appLanguage
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                  palette.amber.copy(alpha = if (palette.isLight) 0.16f else 0.18f)
                } else {
                  palette.rowGlassFill
                },
                border = BorderStroke(
                  width = if (selected) 1.4.dp else 1.dp,
                  color = if (selected) palette.amber.copy(alpha = 0.85f) else palette.rowGlassBorder,
                ),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onSelectLanguage(lang) }
                  .testTag("settings_lang_${lang.code}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = if (selected) palette.amber else palette.textMuted,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = lang.nativeName,
                    style = MaterialTheme.typography.labelLarge.copy(
                      color = if (selected) palette.amber else palette.textPrimary,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }

        // Developer Info section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = s.aboutSectionTitle,
            style = MaterialTheme.typography.labelLarge.copy(
              color = palette.textSecondary,
              fontWeight = FontWeight.Bold,
            ),
          )
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.rowGlassFill,
            border = BorderStroke(1.dp, palette.rowGlassBorder),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 56.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onOpenDeveloperInfo)
              .testTag("settings_developer_info_btn"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Person,
                  contentDescription = null,
                  tint = palette.cyan,
                  modifier = Modifier.size(20.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = s.devDialogTitle,
                  style = MaterialTheme.typography.titleSmall.copy(
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = DEVELOPER_NAME,
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.textSecondary,
                  ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textMuted,
              )
            }
          }
        }

        // Close button
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.CenterEnd,
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("settings_dialog_close_btn"),
          ) {
            Text(
              text = s.closeBtn,
              style = MaterialTheme.typography.labelLarge.copy(
                color = palette.textSecondary,
                fontWeight = FontWeight.SemiBold,
              ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSelectableRow(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  accentColor: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) {
      accentColor.copy(alpha = if (palette.isLight) 0.14f else 0.16f)
    } else {
      palette.rowGlassFill
    },
    border = BorderStroke(
      width = if (selected) 1.4.dp else 1.dp,
      color = if (selected) accentColor.copy(alpha = 0.85f) else palette.rowGlassBorder,
    ),
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) accentColor else palette.textSecondary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(
          color = if (selected) accentColor else palette.textPrimary,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        ),
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (selected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}
