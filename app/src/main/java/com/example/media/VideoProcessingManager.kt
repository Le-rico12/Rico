package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.data.model.ArMaskPreset
import com.example.data.model.TimedSubtitle
import com.example.data.model.VideoEffectPreset
import com.example.data.model.VideoFilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.min

object VideoProcessingManager {

  private val bitmapCache = object : LruCache<Int, ImageBitmap>(64) {}

  fun decodeBase64Frame(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    val key = base64.hashCode()
    bitmapCache.get(key)?.let { return it }
    return try {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
      val img = bmp.asImageBitmap()
      bitmapCache.put(key, img)
      img
    } catch (_: Exception) {
      null
    }
  }

  suspend fun extractKeyframesFromUri(
    context: Context,
    videoUri: Uri,
    trimStartMs: Long,
    trimEndMs: Long,
    dataSaverMode: Boolean,
    frameCount: Int = 5,
  ): List<String> = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    val frames = mutableListOf<String>()
    try {
      retriever.setDataSource(context, videoUri)
      val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 6000L
      val start = trimStartMs.coerceIn(0L, durationMs - 500L)
      val end = trimEndMs.coerceIn(start + 500L, durationMs)
      val span = (end - start).coerceAtLeast(500L)

      val maxDim = if (dataSaverMode) 280 else 420
      val quality = if (dataSaverMode) 56 else 72

      for (i in 0 until frameCount) {
        val ratio = if (frameCount == 1) 0f else i.toFloat() / (frameCount - 1)
        val timeUs = (start + (span * ratio).toLong()) * 1000L
        val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: continue
        val scaled = scaleBitmap(raw, maxDim)
        frames.add(encodeBitmapToBase64(scaled, quality))
        if (scaled !== raw) scaled.recycle()
        raw.recycle()
      }
    } catch (e: Exception) {
      Log.w("VideoProcessing", "Frame extraction fallback triggered", e)
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }
    frames
  }

  suspend fun generateStudioCapsuleFrames(
    title: String,
    authorName: String,
    filter: VideoFilterPreset,
    arMask: ArMaskPreset,
    dataSaverMode: Boolean,
  ): List<String> = withContext(Dispatchers.Default) {
    val width = if (dataSaverMode) 240 else 320
    val height = if (dataSaverMode) 360 else 480
    val quality = if (dataSaverMode) 60 else 75

    val palette = when (filter) {
      VideoFilterPreset.CINEMA -> intArrayOf(0xFF0F172A.toInt(), 0xFF065F46.toInt())
      VideoFilterPreset.RETRO -> intArrayOf(0xFF78350F.toInt(), 0xFFD97706.toInt())
      VideoFilterPreset.NEON -> intArrayOf(0xFF064E3B.toInt(), 0xFF0891B2.toInt())
      VideoFilterPreset.BW -> intArrayOf(0xFF1F2937.toInt(), 0xFF6B7280.toInt())
      VideoFilterPreset.COOL -> intArrayOf(0xFF1E3A8A.toInt(), 0xFF0284C7.toInt())
      VideoFilterPreset.NATURAL -> intArrayOf(0xFF059669.toInt(), 0xFF0D9488.toInt())
    }

    (0 until 4).map { step ->
      val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          0f,
          step * 30f,
          width.toFloat(),
          height.toFloat() - step * 25f,
          palette[0],
          palette[1],
          Shader.TileMode.MIRROR,
        )
      }
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

      // Animated pulse rings
      val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = 0x55FFFFFF
      }
      val radius = (width * 0.22f) + (step * 18f)
      canvas.drawCircle(width / 2f, height * 0.44f, radius, ringPaint)
      canvas.drawCircle(width / 2f, height * 0.44f, radius * 0.65f, ringPaint)

      // Initials badge
      val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = width * 0.16f
        isFakeBoldText = true
      }
      val initial = authorName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "V"
      canvas.drawText(initial, width / 2f, height * 0.47f, badgePaint)

      val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xEEFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = width * 0.065f
      }
      val subtitleLine = title.ifBlank { "Capsule Studio Vesper" }.take(24)
      canvas.drawText(subtitleLine, width / 2f, height * 0.64f, subPaint)

      if (arMask != ArMaskPreset.NONE) {
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xDDFFFFFF.toInt()
          textAlign = Paint.Align.CENTER
          textSize = width * 0.10f
        }
        canvas.drawText(arMask.badge, width / 2f, height * 0.28f, maskPaint)
      }

      val encoded = encodeBitmapToBase64(bmp, quality)
      bmp.recycle()
      encoded
    }
  }

  @OptIn(UnstableApi::class)
  suspend fun exportEditedVideoWithMedia3(
    context: Context,
    sourceUri: Uri,
    trimStartMs: Long,
    trimEndMs: Long,
    filter: VideoFilterPreset,
    effect: VideoEffectPreset,
  ): String? = withContext(Dispatchers.Main) {
    val clipDir = File(context.filesDir, "vesper_clips").apply { mkdirs() }
    val outFile = File(clipDir, "vesper_${System.currentTimeMillis()}.mp4")

    val clipping = MediaItem.ClippingConfiguration.Builder()
      .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
      .setEndPositionMs(trimEndMs.coerceAtLeast(trimStartMs + 1000L))
      .build()

    val mediaItem = MediaItem.Builder()
      .setUri(sourceUri)
      .setClippingConfiguration(clipping)
      .build()

    val videoEffects = mutableListOf<Effect>()
    when (filter) {
      VideoFilterPreset.BW -> videoEffects.add(RgbFilter.createGrayscaleFilter())
      VideoFilterPreset.RETRO -> videoEffects.add(RgbFilter.createInvertedFilter())
      VideoFilterPreset.CINEMA -> videoEffects.add(Contrast(0.22f))
      VideoFilterPreset.NEON -> videoEffects.add(Contrast(0.32f))
      VideoFilterPreset.COOL -> videoEffects.add(Contrast(0.12f))
      VideoFilterPreset.NATURAL -> Unit
    }
    if (effect == VideoEffectPreset.MIRROR) {
      videoEffects.add(
        ScaleAndRotateTransformation.Builder()
          .setScale(-1f, 1f)
          .build()
      )
    }

    val edited = EditedMediaItem.Builder(mediaItem)
      .setEffects(Effects(emptyList(), videoEffects))
      .build()

    suspendCancellableCoroutine { continuation ->
      val transformer = Transformer.Builder(context)
        .addListener(object : Transformer.Listener {
          override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            if (continuation.isActive) {
              continuation.resume(outFile.absolutePath)
            }
          }

          override fun onError(
            composition: Composition,
            exportResult: ExportResult,
            exportException: ExportException,
          ) {
            Log.w("VideoProcessing", "Media3 Transformer fallback", exportException)
            if (outFile.exists()) outFile.delete()
            if (continuation.isActive) {
              continuation.resume(null)
            }
          }
        })
        .build()

      try {
        transformer.start(edited, outFile.absolutePath)
      } catch (e: Exception) {
        Log.w("VideoProcessing", "Unable to start Transformer", e)
        if (continuation.isActive) continuation.resume(null)
      }

      continuation.invokeOnCancellation {
        try {
          transformer.cancel()
        } catch (_: Exception) {
        }
      }
    }
  }

  fun generateAutoSubtitles(
    sourceText: String,
    totalDurationSec: Float,
  ): List<TimedSubtitle> {
    val clean = sourceText.trim()
    if (clean.isEmpty()) {
      return listOf(
        TimedSubtitle(0.0f, (totalDurationSec * 0.5f).coerceAtLeast(1.5f), "Moment partagé en privé"),
        TimedSubtitle((totalDurationSec * 0.5f).coerceAtLeast(1.5f), totalDurationSec.coerceAtLeast(3.0f), "Chiffré sur Vesper 🔒"),
      )
    }
    val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()

    val chunks = words.chunked(4).map { it.joinToString(" ") }
    val span = (totalDurationSec.coerceAtLeast(2.0f)) / chunks.size.coerceAtLeast(1)
    return chunks.mapIndexed { idx, line ->
      TimedSubtitle(
        startSec = idx * span,
        endSec = (idx + 1) * span,
        text = line,
      )
    }
  }

  private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
    val ratio = min(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height)
    if (ratio >= 1f) return src
    val w = (src.width * ratio).toInt().coerceAtLeast(1)
    val h = (src.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(src, w, h, true)
  }

  private fun encodeBitmapToBase64(bmp: Bitmap, quality: Int): String {
    val baos = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
    return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
  }
}
