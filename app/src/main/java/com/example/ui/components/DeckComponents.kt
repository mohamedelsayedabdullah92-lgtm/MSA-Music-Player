package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.StereoBiquadFilter
import com.example.model.DspConfig
import com.example.model.SurroundMode
import com.example.ui.theme.DeckTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun LtrContent(content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    content()
  }
}

@Composable
fun DeckPanelCard(
  modifier: Modifier = Modifier,
  borderColor: Color? = null,
  backgroundColor: Color? = null,
  cornerRadius: Dp = 18.dp,
  contentPadding: Dp = 14.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val palette = DeckTheme.colors
  val resolvedBorder = borderColor ?: palette.cardBottomRim
  val resolvedBg = backgroundColor ?: palette.cardBottom
  val shape = RoundedCornerShape(cornerRadius)

  Box(
    modifier = modifier
      .clip(shape)
      .background(
        brush = Brush.verticalGradient(
          colors = listOf(
            palette.cardTop,
            resolvedBg,
            palette.cardTail,
          )
        )
      )
      .border(
        width = 0.8.dp,
        brush = Brush.verticalGradient(
          colors = listOf(
            palette.cardTopHighlight,
            resolvedBorder.copy(alpha = 0.55f),
            palette.cardEdgeSoft,
          )
        ),
        shape = shape,
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(contentPadding),
      content = content,
    )
  }
}

@Composable
fun DeckDisplayWell(
  modifier: Modifier = Modifier,
  borderColor: Color? = null,
  cornerRadius: Dp = 16.dp,
  contentPadding: Dp = 12.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val palette = DeckTheme.colors
  val resolvedBorder = borderColor ?: palette.wellBorder
  val shape = RoundedCornerShape(cornerRadius)

  Column(
    modifier = modifier
      .clip(shape)
      .background(
        brush = Brush.verticalGradient(
          colors = listOf(
            palette.wellTop,
            palette.wellBottom,
          )
        )
      )
      .border(
        width = 0.8.dp,
        brush = Brush.verticalGradient(
          colors = listOf(
            resolvedBorder,
            palette.cardEdgeSoft,
          )
        ),
        shape = shape,
      )
      .padding(contentPadding),
    content = content,
  )
}

@Composable
fun DeckArtwork(
  artworkPath: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 16.dp,
  isCircular: Boolean = false,
) {
  val palette = DeckTheme.colors
  val shape = if (isCircular) CircleShape else RoundedCornerShape(cornerRadius)
  val hasFile = remember(artworkPath) {
    !artworkPath.isNullOrBlank() && File(artworkPath).exists()
  }
  Box(
    modifier = modifier
      .clip(shape)
      .background(palette.wellTop)
      .border(0.8.dp, palette.wellBorder, shape),
    contentAlignment = Alignment.Center,
  ) {
    if (hasFile) {
      AsyncImage(
        model = File(artworkPath!!),
        contentDescription = contentDescription,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        error = painterResource(id = R.drawable.img_default_album_art),
        placeholder = painterResource(id = R.drawable.img_default_album_art),
      )
    } else {
      Image(
        painter = painterResource(id = R.drawable.img_default_album_art),
        contentDescription = contentDescription,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
    }
  }
}

@Composable
fun SpectrumAnalyzerCanvas(
  bands: FloatArray,
  peaks: FloatArray,
  modifier: Modifier = Modifier,
  segmentsPerBar: Int = 14,
) {
  val palette = DeckTheme.colors
  Canvas(modifier = modifier) {
    val count = bands.size.coerceAtLeast(1)
    val totalW = size.width
    val totalH = size.height
    val gapX = 3.dp.toPx()
    val barW = ((totalW - gapX * (count - 1)) / count).coerceAtLeast(2f)
    val gapY = 2.dp.toPx()
    val segH = ((totalH - gapY * (segmentsPerBar - 1)) / segmentsPerBar).coerceAtLeast(2f)

    for (i in 0 until count) {
      val x = i * (barW + gapX)
      val level = bands[i].coerceIn(0f, 1f)
      val activeSegs = (level * segmentsPerBar).toInt()
      val peakPos = peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
      val peakSeg = (peakPos * (segmentsPerBar - 1)).toInt()

      for (s in 0 until segmentsPerBar) {
        val y = totalH - (s + 1) * segH - s * gapY
        val ratio = s.toFloat() / (segmentsPerBar - 1).coerceAtLeast(1)
        val litColor = when {
          ratio >= 0.86f -> palette.amber
          ratio >= 0.48f -> palette.emerald
          else -> palette.cyan
        }
        val color = when {
          s < activeSegs -> litColor
          s == peakSeg && peakPos > 0.04f -> palette.emerald
          else -> palette.wellEmptySegment
        }
        drawRoundRect(
          color = color,
          topLeft = Offset(x, y),
          size = Size(barW, segH),
          cornerRadius = CornerRadius(2f, 2f),
        )
      }
    }
  }
}

@Composable
fun StereoVuMeterBar(
  vuLeft: Float,
  vuRight: Float,
  modifier: Modifier = Modifier,
) {
  LtrContent {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      VuRow(channel = "L", level = vuLeft)
      VuRow(channel = "R", level = vuRight)
    }
  }
}

@Composable
private fun VuRow(channel: String, level: Float) {
  val palette = DeckTheme.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = channel,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = palette.cyan,
      ),
      modifier = Modifier.width(14.dp),
    )
    Canvas(
      modifier = Modifier
        .weight(1f)
        .height(7.dp),
    ) {
      val segments = 24
      val gap = 2.dp.toPx()
      val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
      val active = (level.coerceIn(0f, 1f) * segments).toInt()
      for (i in 0 until segments) {
        val ratio = i.toFloat() / segments
        val c = when {
          i >= active -> palette.wellEmptySegment
          ratio >= 0.86f -> palette.amber
          ratio >= 0.48f -> palette.emerald
          else -> palette.cyan
        }
        drawRoundRect(
          color = c,
          topLeft = Offset(i * (segW + gap), 0f),
          size = Size(segW, size.height),
          cornerRadius = CornerRadius(2f, 2f),
        )
      }
    }
  }
}

@Composable
fun EqResponseCurveCanvas(
  dspConfig: DspConfig,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val points = remember(dspConfig) {
    val sampleCount = 72
    if (!dspConfig.dspEnabled) {
      return@remember FloatArray(sampleCount) { 0f }
    }
    val minLog = log10(25.0)
    val maxLog = log10(19000.0)
    val loudScale = if (dspConfig.loudnessEnabled) (1.0 - dspConfig.volume * 0.42).coerceIn(0.35, 1.0) else 0.0
    val clubBassDb = if (dspConfig.surroundMode == SurroundMode.CLUB) 4.5 * dspConfig.surroundIntensity else 0.0

    FloatArray(sampleCount) { idx ->
      val t = idx.toDouble() / (sampleCount - 1)
      val freq = 10.0.pow(minLog + t * (maxLog - minLog))
      var db = 0.0
      db += StereoBiquadFilter.peakingResponseDb(freq, dspConfig.lowBand.freqHz.toDouble(), dspConfig.lowBand.gainDb.toDouble(), dspConfig.lowBand.q.toDouble())
      db += StereoBiquadFilter.peakingResponseDb(freq, dspConfig.midBand.freqHz.toDouble(), dspConfig.midBand.gainDb.toDouble(), dspConfig.midBand.q.toDouble())
      db += StereoBiquadFilter.peakingResponseDb(freq, dspConfig.highBand.freqHz.toDouble(), dspConfig.highBand.gainDb.toDouble(), dspConfig.highBand.q.toDouble())
      for (g in 0 until 10) {
        val gGain = dspConfig.graphicBands.getOrElse(g) { 0f }.toDouble()
        db += StereoBiquadFilter.peakingResponseDb(freq, DspConfig.GRAPHIC_FREQS[g].toDouble(), gGain, 1.41)
      }
      if (loudScale > 0.0) {
        db += StereoBiquadFilter.shelfResponseDb(freq, 75.0, 5.5 * loudScale, isHigh = false)
        db += StereoBiquadFilter.shelfResponseDb(freq, 9500.0, 3.8 * loudScale, isHigh = true)
      }
      if (clubBassDb > 0.0) {
        db += StereoBiquadFilter.shelfResponseDb(freq, 85.0, clubBassDb, isHigh = false)
      }
      if (dspConfig.bassBoostDb != 0f) {
        db += StereoBiquadFilter.shelfResponseDb(freq, 100.0, dspConfig.bassBoostDb.toDouble(), isHigh = false)
      }
      if (dspConfig.trebleBoostDb != 0f) {
        db += StereoBiquadFilter.shelfResponseDb(freq, 8000.0, dspConfig.trebleBoostDb.toDouble(), isHigh = true)
      }
      db.toFloat().coerceIn(-16f, 16f)
    }
  }

  LtrContent {
    Column(modifier = modifier) {
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val dbRange = 16f

        listOf(-12f, -6f, 0f, 6f, 12f).forEach { db ->
          val y = midY - (db / dbRange) * (h * 0.44f)
          drawLine(
            color = if (db == 0f) palette.amber.copy(alpha = 0.48f) else palette.border.copy(alpha = 0.45f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = if (db == 0f) 1.5f else 1f,
          )
        }

        listOf(50.0, 100.0, 250.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0).forEach { hz ->
          val x = ((log10(hz) - log10(25.0)) / (log10(19000.0) - log10(25.0))).toFloat() * w
          drawLine(
            color = palette.border.copy(alpha = 0.30f),
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = 1f,
          )
        }

        val linePath = Path()
        val fillPath = Path()
        points.forEachIndexed { idx, db ->
          val x = (idx.toFloat() / (points.size - 1)) * w
          val y = midY - (db / dbRange) * (h * 0.44f)
          if (idx == 0) {
            linePath.moveTo(x, y)
            fillPath.moveTo(x, midY)
            fillPath.lineTo(x, y)
          } else {
            linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
          }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(palette.cyanGlow.copy(alpha = 0.45f), Color.Transparent, palette.amberGlow.copy(alpha = 0.22f)),
          ),
        )
        drawPath(
          path = linePath,
          color = palette.cyan,
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        listOf("31", "100", "500", "1K", "4K", "16K").forEach { lbl ->
          Text(
            text = lbl,
            style = MaterialTheme.typography.labelSmall.copy(
              color = palette.textMuted,
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 9.sp,
            ),
          )
        }
      }
    }
  }
}

@Composable
fun IrEnvelopeCanvas(
  irPreview: FloatArray,
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  Canvas(modifier = modifier) {
    val count = irPreview.size.coerceAtLeast(1)
    val w = size.width
    val h = size.height
    val gap = 2.dp.toPx()
    val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(1.5f)
    val midY = h / 2f

    drawLine(
      color = palette.border.copy(alpha = 0.5f),
      start = Offset(0f, midY),
      end = Offset(w, midY),
      strokeWidth = 1f,
    )

    for (i in 0 until count) {
      val v = irPreview[i].coerceIn(0f, 1f)
      val barH = (v * h * 0.88f).coerceAtLeast(2f)
      val x = i * (barW + gap)
      val color = if (!active) palette.textMuted.copy(alpha = 0.35f)
      else if (i == 0) palette.amber
      else palette.cyan.copy(alpha = 0.45f + 0.55f * v)
      drawRoundRect(
        color = color,
        topLeft = Offset(x, midY - barH / 2f),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(2f, 2f),
      )
    }
  }
}

@Composable
fun DeckGlowChip(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color? = null,
  isMono: Boolean = false,
) {
  val palette = DeckTheme.colors
  val resolvedAccent = accentColor ?: palette.cyan
  Surface(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(11.dp),
    color = if (selected) resolvedAccent.copy(alpha = if (palette.isLight) 0.16f else 0.22f) else palette.chipInactiveFill,
    border = BorderStroke(
      width = if (selected) 1.4.dp else 1.dp,
      color = if (selected) resolvedAccent.copy(alpha = 0.92f) else palette.chipInactiveBorder,
    ),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = if (isMono) {
          MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = if (selected) resolvedAccent else palette.textSecondary,
          )
        } else {
          MaterialTheme.typography.labelLarge.copy(
            color = if (selected) resolvedAccent else palette.textPrimary,
            fontSize = 12.sp,
          )
        },
      )
    }
  }
}

@Composable
fun DeckStatusBadge(
  label: String,
  active: Boolean,
  accentColor: Color? = null,
  modifier: Modifier = Modifier,
) {
  val palette = DeckTheme.colors
  val resolvedAccent = accentColor ?: palette.cyan
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = if (active) resolvedAccent.copy(alpha = if (palette.isLight) 0.14f else 0.14f) else palette.chipInactiveFill,
    border = BorderStroke(
      width = 0.8.dp,
      color = if (active) resolvedAccent.copy(alpha = 0.65f) else palette.wellBorder,
    ),
  ) {
    Text(
      text = label,
      maxLines = 1,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = if (active) resolvedAccent else palette.textMuted,
        fontSize = 9.5.sp,
      ),
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}
