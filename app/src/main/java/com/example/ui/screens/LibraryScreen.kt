package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ScanProgress
import com.example.data.TrackEntity
import com.example.model.FormatUtils
import com.example.model.LibraryTab
import com.example.model.PlaybackScope
import com.example.model.ScopeType
import com.example.ui.LibraryGroupItem
import com.example.ui.components.DeckArtwork
import com.example.ui.components.DeckGlowChip
import com.example.ui.components.DeckPanelCard
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.label

@Composable
fun LibraryScreen(
  libraryTab: LibraryTab,
  browsingGroup: LibraryGroupItem?,
  activeScope: PlaybackScope,
  groups: List<LibraryGroupItem>,
  visibleTracks: List<TrackEntity>,
  currentTrack: TrackEntity?,
  searchQuery: String,
  isScanning: Boolean,
  scanProgress: ScanProgress?,
  onSelectTab: (LibraryTab) -> Unit,
  onOpenGroup: (LibraryGroupItem) -> Unit,
  onCloseGroup: () -> Unit,
  onSearchChange: (String) -> Unit,
  onPickFolder: () -> Unit,
  onPickFiles: () -> Unit,
  onPlayTrack: (TrackEntity) -> Unit,
  onPlayGroup: (LibraryGroupItem, Boolean) -> Unit,
  onDeleteTrack: (TrackEntity) -> Unit,
  onClearScope: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  var pendingDelete by remember { mutableStateOf<TrackEntity?>(null) }

  BackHandler(enabled = browsingGroup != null) {
    onCloseGroup()
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onPickFolder,
        enabled = !isScanning,
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.cyan,
          contentColor = palette.onCyan,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("pick_folder_btn"),
      ) {
        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = s.pickFolder,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          style = MaterialTheme.typography.labelLarge,
        )
      }

      OutlinedButton(
        onClick = onPickFiles,
        enabled = !isScanning,
        border = BorderStroke(1.2.dp, palette.amber.copy(alpha = 0.8f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.amber),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("pick_files_btn"),
      ) {
        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = s.pickFiles,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }

    Text(
      text = s.minSizeNotice,
      style = MaterialTheme.typography.bodyMedium.copy(
        color = palette.textMuted,
        fontSize = 11.sp,
      ),
    )

    if (isScanning) {
      DeckPanelCard(borderColor = palette.cyan.copy(alpha = 0.45f)) {
        val label = if (scanProgress != null && scanProgress.totalFound > 0) {
          s.scanningProgress(scanProgress.scannedCount, scanProgress.totalFound, scanProgress.currentFile)
        } else {
          scanProgress?.currentFile ?: s.scanningFolders
        }
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.cyan),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (scanProgress != null && scanProgress.totalFound > 0) {
          LinearProgressIndicator(
            progress = { (scanProgress.scannedCount.toFloat() / scanProgress.totalFound).coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = palette.cyan,
            trackColor = palette.wellTop,
          )
        } else {
          LinearProgressIndicator(
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = palette.cyan,
            trackColor = palette.wellTop,
          )
        }
      }
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      placeholder = {
        Text(
          text = s.searchHint,
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textMuted),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      leadingIcon = {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.cyan)
      },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(
            onClick = { onSearchChange("") },
            modifier = Modifier.testTag("clear_search_btn"),
          ) {
            Icon(
              Icons.Rounded.Close,
              contentDescription = s.cdClearSearch,
              tint = palette.textSecondary,
            )
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.inputFocusedFill,
        unfocusedContainerColor = palette.inputUnfocusedFill,
        focusedBorderColor = palette.cyan,
        unfocusedBorderColor = palette.rowGlassBorder,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.cyan,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("library_search_input"),
    )

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      items(LibraryTab.entries) { tab ->
        DeckGlowChip(
          text = tab.label(s.isArabic),
          selected = libraryTab == tab && browsingGroup == null,
          onClick = { onSelectTab(tab) },
          accentColor = palette.cyan,
          modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}"),
        )
      }
    }

    if (activeScope.type != ScopeType.ALL && browsingGroup == null) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.amber.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.5f)),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = s.scopeLockedTo(activeScope.label),
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.amber, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onClearScope,
            modifier = Modifier.testTag("clear_scope_btn"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = s.clearScopeCd, tint = palette.amber)
          }
        }
      }
    }

    if (browsingGroup != null) {
      DeckPanelCard(borderColor = palette.cyan.copy(alpha = 0.45f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IconButton(
            onClick = onCloseGroup,
            modifier = Modifier.testTag("group_back_btn"),
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = s.cdBack,
              tint = palette.cyan,
            )
          }
          DeckArtwork(
            artworkPath = browsingGroup.artworkPath,
            contentDescription = browsingGroup.title,
            modifier = Modifier.size(52.dp),
            cornerRadius = 10.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = browsingGroup.title,
              style = MaterialTheme.typography.titleMedium.copy(color = palette.textPrimary),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = s.groupSubtitle(visibleTracks.size),
              style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 11.sp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { onPlayGroup(browsingGroup, false) },
            colors = ButtonDefaults.buttonColors(containerColor = palette.cyan, contentColor = palette.onCyan),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("group_play_all_btn"),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(s.playAll, style = MaterialTheme.typography.labelLarge)
          }
          OutlinedButton(
            onClick = { onPlayGroup(browsingGroup, true) },
            border = BorderStroke(1.dp, palette.amber),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.amber),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("group_shuffle_btn"),
          ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(s.shuffleBtn, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    if (browsingGroup == null && libraryTab != LibraryTab.ALL) {
      if (groups.isEmpty()) {
        EmptyLibraryBox(
          message = when (libraryTab) {
            LibraryTab.FOLDERS -> s.emptyFolders
            LibraryTab.ARTISTS -> s.emptyArtists
            LibraryTab.ALBUMS -> s.emptyAlbums
            else -> s.emptyLibrary
          },
        )
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f),
          contentPadding = PaddingValues(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(groups, key = { "${it.scopeType.name}_${it.key}" }) { group ->
            GroupListRow(
              group = group,
              onClick = { onOpenGroup(group) },
              onPlayClick = { onPlayGroup(group, false) },
            )
          }
        }
      }
    } else {
      if (visibleTracks.isEmpty()) {
        EmptyLibraryBox(
          message = if (searchQuery.isNotBlank()) s.emptySearch else s.emptyLibrary,
        )
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f),
          contentPadding = PaddingValues(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(visibleTracks, key = { it.id }) { track ->
            TrackListRow(
              track = track,
              isCurrent = track.id == currentTrack?.id,
              showTrackNumber = browsingGroup?.scopeType == ScopeType.ALBUM,
              onClick = { onPlayTrack(track) },
              onDeleteClick = { pendingDelete = track },
            )
          }
        }
      }
    }
  }

  pendingDelete?.let { trackToDelete ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      containerColor = palette.dialogBg,
      titleContentColor = palette.textPrimary,
      textContentColor = palette.textSecondary,
      title = {
        Text(
          text = s.deleteTrackTitle,
          style = MaterialTheme.typography.titleMedium,
        )
      },
      text = {
        Text(
          text = s.deleteTrackMsg(trackToDelete.title),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteTrack(trackToDelete)
            pendingDelete = null
          },
          modifier = Modifier.testTag("confirm_delete_btn"),
        ) {
          Text(s.actionDelete, color = palette.crimson, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text(s.actionCancel, color = palette.textSecondary)
        }
      },
    )
  }
}

@Composable
private fun GroupListRow(
  group: LibraryGroupItem,
  onClick: () -> Unit,
  onPlayClick: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("group_item_${group.key.hashCode()}"),
    shape = RoundedCornerShape(16.dp),
    color = palette.rowGlassFill,
    border = BorderStroke(1.dp, palette.rowGlassBorder),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (group.artworkPath != null) {
        DeckArtwork(
          artworkPath = group.artworkPath,
          contentDescription = group.title,
          modifier = Modifier.size(50.dp),
          cornerRadius = 10.dp,
        )
      } else {
        Box(
          modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.wellTop),
          contentAlignment = Alignment.Center,
        ) {
          val icon = when (group.scopeType) {
            ScopeType.FOLDER -> Icons.Rounded.Folder
            ScopeType.ARTIST -> Icons.Rounded.Person
            ScopeType.ALBUM -> Icons.Rounded.Album
            ScopeType.ALL -> Icons.Rounded.LibraryMusic
          }
          Icon(icon, contentDescription = null, tint = palette.cyan, modifier = Modifier.size(26.dp))
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = group.title,
          style = MaterialTheme.typography.titleSmall.copy(color = palette.textPrimary),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = group.subtitle,
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 12.sp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.wellTop,
        border = BorderStroke(1.dp, palette.borderBright.copy(alpha = 0.6f)),
      ) {
        Text(
          text = "${group.trackCount}",
          style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = palette.amber,
          ),
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }

      IconButton(onClick = onPlayClick) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = s.cdPlayGroup, tint = palette.cyan)
      }
    }
  }
}

@Composable
private fun TrackListRow(
  track: TrackEntity,
  isCurrent: Boolean,
  showTrackNumber: Boolean,
  onClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("track_item_${track.id}"),
    shape = RoundedCornerShape(16.dp),
    color = if (isCurrent) palette.cyan.copy(alpha = if (palette.isLight) 0.14f else 0.18f) else palette.rowGlassFill,
    border = BorderStroke(
      width = 1.dp,
      color = if (isCurrent) palette.cyan.copy(alpha = 0.85f) else palette.rowGlassBorder,
    ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (showTrackNumber) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isCurrent) palette.cyan.copy(alpha = 0.2f) else palette.wellTop),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (track.trackNumber > 0) "%02d".format(track.trackNumber) else "--",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = if (isCurrent) palette.cyan else palette.amber,
            ),
          )
        }
      } else {
        DeckArtwork(
          artworkPath = track.artworkPath,
          contentDescription = track.title,
          modifier = Modifier.size(48.dp),
          cornerRadius = 10.dp,
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleSmall.copy(
            color = if (isCurrent) palette.cyan else palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${track.artist} • ${track.album}",
          style = MaterialTheme.typography.bodyMedium.copy(color = palette.textSecondary, fontSize = 12.sp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (track.durationMs > 0L) {
        Text(
          text = FormatUtils.formatDuration(track.durationMs),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = palette.textMuted,
          ),
        )
      }

      IconButton(
        onClick = onDeleteClick,
        modifier = Modifier.testTag("delete_track_${track.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = s.cdDeleteTrack,
          tint = palette.textMuted,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun EmptyLibraryBox(message: String) {
  val palette = DeckTheme.colors
  val s = LocalAppStrings.current
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 48.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Icon(
        imageVector = Icons.Rounded.LibraryMusic,
        contentDescription = null,
        tint = palette.cyan.copy(alpha = 0.55f),
        modifier = Modifier.size(56.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge.copy(color = palette.textSecondary),
      )
      Text(
        text = s.localOnlyNotice,
        style = MaterialTheme.typography.bodyMedium.copy(color = palette.textMuted, fontSize = 12.sp),
      )
    }
  }
}
