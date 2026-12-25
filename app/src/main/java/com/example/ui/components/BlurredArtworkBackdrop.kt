package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.ui.theme.DeckTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class BlurredArtworkData(
  val image: ImageBitmap?,
  val tint: Color,
)

/**
 * Renders the current track's album art heavily blurred (cross-API fast CPU box blur, works API 24+)
 * with smooth crossfade transitions when tracks change, layered underneath a calibrated dark scrim
 * so the glassmorphic cards breathe the song's colors while keeping text ultra-legible.
 */
@Composable
fun GlassAmbientBackdrop(
  artworkPath: String? = null,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val context = LocalContext.current

  val artData by produceState(
    initialValue = BlurredArtworkData(null, palette.auroraPrimary),
    key1 = artworkPath,
    key2 = palette.supportsArtworkBackdrop,
  ) {
    if (!palette.supportsArtworkBackdrop) {
      value = BlurredArtworkData(null, Color.Transparent)
      return@produceState
    }
    value = withContext(Dispatchers.IO) {
      loadAndBlurArtwork(context, artworkPath, palette.auroraPrimary)
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // 1. Base gradient layer
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.verticalGradient(
          colors = listOf(palette.bgGradientTop, palette.bgGradientMid, palette.bgGradientBottom),
        )
      )
    }

    // 2. Full-bleed blurred album artwork layer (Dark Glass mode)
    if (palette.supportsArtworkBackdrop) {
      Crossfade(
        targetState = artData,
        animationSpec = tween(durationMillis = 650),
        label = "artwork_backdrop_crossfade",
        modifier = Modifier.fillMaxSize(),
      ) { state ->
        Box(modifier = Modifier.fillMaxSize()) {
          state.image?.let { bmp ->
            Image(
              bitmap = bmp,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              alpha = 0.58f,
              modifier = Modifier.fillMaxSize(),
            )
          }

          // Subtle dominant-color atmospheric tint from the cover itself
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.radialGradient(
                  colors = listOf(
                    state.tint.copy(alpha = 0.20f),
                    Color.Transparent,
                  )
                )
              ),
          )
        }
      }

      // Calibrated dark smoked-glass scrim preserving contrast for Arabic text & cyan instruments
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                palette.backdropScrimTop,
                palette.backdropScrimMid,
                palette.backdropScrimBottom,
              )
            )
          ),
      )
    } else if (palette.showAuroraOrbs) {
      // Harmonious aurora glow orbs for Pearl Light Glass mode
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(palette.auroraPrimary, Color.Transparent),
            center = Offset(w * 0.84f, h * 0.12f),
            radius = w * 0.72f,
          ),
          center = Offset(w * 0.84f, h * 0.12f),
          radius = w * 0.72f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(palette.auroraSecondary, Color.Transparent),
            center = Offset(w * 0.14f, h * 0.45f),
            radius = w * 0.78f,
          ),
          center = Offset(w * 0.14f, h * 0.45f),
          radius = w * 0.78f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(palette.auroraWarm, Color.Transparent),
            center = Offset(w * 0.78f, h * 0.82f),
            radius = w * 0.62f,
          ),
          center = Offset(w * 0.78f, h * 0.82f),
          radius = w * 0.62f,
        )
      }
    }
  }
}

private fun loadAndBlurArtwork(
  context: Context,
  artworkPath: String?,
  fallbackTint: Color,
): BlurredArtworkData {
  val rawBitmap = try {
    val file = artworkPath?.takeIf { it.isNotBlank() }?.let { File(it) }
    if (file != null && file.exists()) {
      decodeSampledFile(file, 144)
    } else {
      decodeSampledResource(context, R.drawable.img_default_album_art, 144)
    }
  } catch (_: Exception) {
    null
  } ?: return BlurredArtworkData(null, fallbackTint)

  // Scale down to soft 96px working buffer for instant silky-smooth blur on any Android device
  val targetW = 96
  val aspect = (rawBitmap.height.toFloat() / rawBitmap.width.coerceAtLeast(1)).coerceIn(0.6f, 1.6f)
  val targetH = (targetW * aspect).toInt().coerceIn(64, 144)
  val scaled = Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
  if (scaled !== rawBitmap) rawBitmap.recycle()

  val avgColor = extractAverageColor(scaled)
  // Two-pass separable box blur produces a rich Gaussian-like frosted glass bokeh
  val blurred = fastGaussianApproxBlur(scaled, radius = 9, passes = 2)
  if (blurred !== scaled) scaled.recycle()

  return BlurredArtworkData(
    image = blurred.asImageBitmap(),
    tint = avgColor,
  )
}

private fun decodeSampledFile(file: File, maxDim: Int): Bitmap? {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeFile(file.absolutePath, bounds)
  var sample = 1
  while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
    sample *= 2
  }
  return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun decodeSampledResource(context: Context, resId: Int, maxDim: Int): Bitmap? {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeResource(context.resources, resId, bounds)
  var sample = 1
  while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
    sample *= 2
  }
  return BitmapFactory.decodeResource(context.resources, resId, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun extractAverageColor(bitmap: Bitmap): Color {
  val w = bitmap.width
  val h = bitmap.height
  val pixels = IntArray(w * h)
  bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
  var r = 0L
  var g = 0L
  var b = 0L
  val step = 4
  var count = 0
  var i = 0
  while (i < pixels.size) {
    val c = pixels[i]
    r += (c shr 16) and 0xFF
    g += (c shr 8) and 0xFF
    b += c and 0xFF
    count++
    i += step
  }
  if (count == 0) return Color(0xFF38BDF8)
  return Color(
    red = (r / count).toInt().coerceIn(0, 255),
    green = (g / count).toInt().coerceIn(0, 255),
    blue = (b / count).toInt().coerceIn(0, 255),
  )
}

private fun fastGaussianApproxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
  val w = src.width
  val h = src.height
  val pixels = IntArray(w * h)
  val temp = IntArray(w * h)
  src.getPixels(pixels, 0, w, 0, 0, w, h)

  repeat(passes) {
    // Horizontal pass
    for (y in 0 until h) {
      val rowOffset = y * w
      var rSum = 0
      var gSum = 0
      var bSum = 0
      val count = radius * 2 + 1
      for (dx in -radius..radius) {
        val px = pixels[rowOffset + dx.coerceIn(0, w - 1)]
        rSum += (px shr 16) and 0xFF
        gSum += (px shr 8) and 0xFF
        bSum += px and 0xFF
      }
      for (x in 0 until w) {
        temp[rowOffset + x] = (0xFF shl 24) or
          ((rSum / count) shl 16) or
          ((gSum / count) shl 8) or
          (bSum / count)

        val outX = (x - radius).coerceIn(0, w - 1)
        val inX = (x + radius + 1).coerceIn(0, w - 1)
        val pOut = pixels[rowOffset + outX]
        val pIn = pixels[rowOffset + inX]
        rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
        gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
        bSum += (pIn and 0xFF) - (pOut and 0xFF)
      }
    }

    // Vertical pass
    for (x in 0 until w) {
      var rSum = 0
      var gSum = 0
      var bSum = 0
      val count = radius * 2 + 1
      for (dy in -radius..radius) {
        val px = temp[dy.coerceIn(0, h - 1) * w + x]
        rSum += (px shr 16) and 0xFF
        gSum += (px shr 8) and 0xFF
        bSum += px and 0xFF
      }
      for (y in 0 until h) {
        pixels[y * w + x] = (0xFF shl 24) or
          ((rSum / count) shl 16) or
          ((gSum / count) shl 8) or
          (bSum / count)

        val outY = (y - radius).coerceIn(0, h - 1)
        val inY = (y + radius + 1).coerceIn(0, h - 1)
        val pOut = temp[outY * w + x]
        val pIn = temp[inY * w + x]
        rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
        gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
        bSum += (pIn and 0xFF) - (pOut and 0xFF)
      }
    }
  }

  return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}
