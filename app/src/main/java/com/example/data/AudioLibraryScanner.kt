package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScanProgress(
  val scannedCount: Int,
  val totalFound: Int,
  val currentFile: String,
)

data class ScanResult(
  val tracks: List<TrackEntity>,
  val skippedSmallCount: Int,
)

class AudioLibraryScanner(private val context: Context) {
  private val resolver: ContentResolver = context.contentResolver
  private val artworkDir: File = File(context.filesDir, "artwork").apply { mkdirs() }

  private val supportedExtensions = setOf("mp3", "wav", "m4a")
  private val supportedMimeHints = setOf(
    "audio/mpeg",
    "audio/mp3",
    "audio/wav",
    "audio/x-wav",
    "audio/wave",
    "audio/mp4",
    "audio/x-m4a",
    "audio/m4a",
    "audio/aac",
  )

  private data class DiscoveredAudio(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val folderName: String,
    val relativeFolderPath: String,
    val sizeBytes: Long,
  )

  suspend fun scanTree(
    treeUri: Uri,
    onProgress: (ScanProgress) -> Unit = {},
  ): ScanResult = withContext(Dispatchers.IO) {
    val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
    val rootName = queryDisplayName(treeUri, rootDocId) ?: "المجلد الرئيسي"
    val discovered = mutableListOf<DiscoveredAudio>()
    val skippedCounter = intArrayOf(0)

    collectAudioRecursive(
      treeUri = treeUri,
      parentDocId = rootDocId,
      folderName = rootName,
      relativePath = rootName,
      out = discovered,
      skippedCounter = skippedCounter,
      depth = 0,
    )

    val tracks = extractMetadataBatch(discovered, onProgress)
    ScanResult(tracks = tracks, skippedSmallCount = skippedCounter[0])
  }

  suspend fun scanFiles(
    uris: List<Uri>,
    onProgress: (ScanProgress) -> Unit = {},
  ): ScanResult = withContext(Dispatchers.IO) {
    var skippedSmall = 0
    val discovered = uris.mapNotNull { uri ->
      val info = queryOpenableInfo(uri) ?: return@mapNotNull null
      if (!isSupportedAudio(info.name, info.mime)) return@mapNotNull null
      val actualSize = if (info.sizeBytes > 0L) info.sizeBytes else probeUriSize(uri)
      if (actualSize in 1L until MIN_FILE_SIZE_BYTES) {
        skippedSmall++
        return@mapNotNull null
      }
      DiscoveredAudio(
        uri = uri,
        fileName = info.name,
        mimeType = info.mime.ifBlank { inferMime(info.name) },
        folderName = "ملفات مضافة",
        relativeFolderPath = "ملفات مضافة",
        sizeBytes = actualSize,
      )
    }

    val tracks = extractMetadataBatch(discovered, onProgress)
    ScanResult(tracks = tracks, skippedSmallCount = skippedSmall)
  }

  private fun collectAudioRecursive(
    treeUri: Uri,
    parentDocId: String,
    folderName: String,
    relativePath: String,
    out: MutableList<DiscoveredAudio>,
    skippedCounter: IntArray,
    depth: Int,
  ) {
    if (depth > 10) return
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection = arrayOf(
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_SIZE,
    )

    try {
      resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

        while (cursor.moveToNext()) {
          val docId = if (idCol >= 0) cursor.getString(idCol) else continue
          val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
          val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else -1L

          if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
            val childFolder = name.ifBlank { "مجلد فرعي" }
            collectAudioRecursive(
              treeUri = treeUri,
              parentDocId = docId,
              folderName = childFolder,
              relativePath = "$relativePath / $childFolder",
              out = out,
              skippedCounter = skippedCounter,
              depth = depth + 1,
            )
          } else if (isSupportedAudio(name, mime)) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val resolvedSize = if (sizeBytes > 0L) sizeBytes else probeUriSize(docUri)
            if (resolvedSize in 1L until MIN_FILE_SIZE_BYTES) {
              skippedCounter[0]++
              continue
            }
            out.add(
              DiscoveredAudio(
                uri = docUri,
                fileName = name.ifBlank { "audio.mp3" },
                mimeType = mime.ifBlank { inferMime(name) },
                folderName = folderName,
                relativeFolderPath = relativePath,
                sizeBytes = resolvedSize,
              )
            )
          }
        }
      }
    } catch (_: Exception) {
      // Skip inaccessible subtrees safely without aborting the entire scan
    }
  }

  private fun probeUriSize(uri: Uri): Long =
    try {
      resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
        afd.length
      } ?: -1L
    } catch (_: Exception) {
      -1L
    }

  private fun extractMetadataBatch(
    discovered: List<DiscoveredAudio>,
    onProgress: (ScanProgress) -> Unit,
  ): List<TrackEntity> {
    val total = discovered.size
    val results = ArrayList<TrackEntity>(total)
    val retriever = MediaMetadataRetriever()

    try {
      discovered.forEachIndexed { index, item ->
        onProgress(ScanProgress(index + 1, total, item.fileName))
        val track = extractSingleTrack(retriever, item)
        results.add(track)
      }
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {}
    }

    return results
  }

  private fun extractSingleTrack(
    retriever: MediaMetadataRetriever,
    item: DiscoveredAudio,
  ): TrackEntity {
    val id = hashId(item.uri.toString())
    val fallbackTitle = item.fileName.substringBeforeLast('.').ifBlank { item.fileName }
    var title = fallbackTitle
    var artist = "غير معروف"
    var album = "غير معروف"
    var trackNumber = 0
    var durationMs = 0L
    var artworkPath: String? = null

    try {
      retriever.setDataSource(context, item.uri)

      ArabicTagDecoder.clean(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE))
        ?.let { title = it }

      val metaArtist =
        ArabicTagDecoder.clean(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
          ?: ArabicTagDecoder.clean(
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
          )
      if (!metaArtist.isNullOrBlank()) {
        artist = metaArtist
      }

      ArabicTagDecoder.clean(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM))
        ?.let { album = it }

      trackNumber = ArabicTagDecoder.parseTrackNumber(
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
      )

      durationMs =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull()
          ?.coerceAtLeast(0L) ?: 0L

      val pictureBytes = retriever.embeddedPicture
      if (pictureBytes != null && pictureBytes.isNotEmpty()) {
        artworkPath = saveThumbnail(id, pictureBytes)
      }
    } catch (_: Exception) {
      // Fall back gracefully to filename & "غير معروف" when metadata is unreadable
    }

    return TrackEntity(
      id = id,
      uriString = item.uri.toString(),
      title = title,
      artist = artist,
      album = album,
      folderName = item.folderName,
      relativeFolderPath = item.relativeFolderPath,
      trackNumber = trackNumber,
      durationMs = durationMs,
      artworkPath = artworkPath,
      fileName = item.fileName,
      mimeType = item.mimeType,
    )
  }

  private fun saveThumbnail(id: String, rawBytes: ByteArray): String? {
    val target = File(artworkDir, "$id.jpg")
    if (target.exists() && target.length() > 0L) return target.absolutePath

    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
      val maxDim = 512
      var sample = 1
      while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
      FileOutputStream(target).use { out ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
      }
      bmp.recycle()
      target.absolutePath
    } catch (_: Exception) {
      null
    }
  }

  private fun queryDisplayName(treeUri: Uri, docId: String): String? {
    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    return try {
      resolver.query(
        uri,
        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
        null,
        null,
        null,
      )?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    } catch (_: Exception) {
      null
    }
  }

  private data class OpenableInfo(val name: String, val mime: String, val sizeBytes: Long)

  private fun queryOpenableInfo(uri: Uri): OpenableInfo? {
    val mime = resolver.getType(uri).orEmpty()
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: ""
    var sizeBytes = -1L
    try {
      resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
      )?.use { c ->
        if (c.moveToFirst()) {
          val n = c.getString(0)
          if (!n.isNullOrBlank()) name = n
          if (!c.isNull(1)) sizeBytes = c.getLong(1)
        }
      }
    } catch (_: Exception) {}
    return if (name.isBlank()) null else OpenableInfo(name, mime, sizeBytes)
  }

  private fun isSupportedAudio(name: String, mime: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    if (ext in supportedExtensions) return true
    val lowerMime = mime.lowercase()
    return lowerMime in supportedMimeHints && ext.isEmpty()
  }

  private fun inferMime(name: String): String =
    when (name.substringAfterLast('.', "").lowercase()) {
      "mp3" -> "audio/mpeg"
      "wav" -> "audio/wav"
      "m4a" -> "audio/mp4"
      else -> "audio/*"
    }

  private fun hashId(input: String): String {
    val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(24)
  }

  companion object {
    const val MIN_FILE_SIZE_BYTES: Long = 2L * 1024L * 1024L // 2 MB minimum
  }
}
