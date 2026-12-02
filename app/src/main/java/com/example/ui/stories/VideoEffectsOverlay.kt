package com.example.ui.stories

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.ArMaskPreset
import com.example.data.model.RoyaltyFreeSound
import com.example.data.model.TimedSubtitle
import com.example.data.model.VideoEffectPreset
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoStory
import com.example.media.RoyaltyFreeAudioEngine
import com.example.media.VideoProcessingManager
import kotlinx.coroutines.delay
import java.io.File

fun videoFilterColorFilter(preset: VideoFilterPreset): ColorFilter? {
  val matrix = when (preset) {
    VideoFilterPreset.NATURAL -> return null
    VideoFilterPreset.BW -> ColorMatrix().apply { setToSaturation(0f) }
    VideoFilterPreset.CINEMA -> ColorMatrix(
      floatArrayOf(
        1.12f, 0f, 0f, 0f, -12f,
        0f, 1.05f, 0.04f, 0f, -6f,
        0f, 0.04f, 1.10f, 0f, 8f,
        0f, 0f, 0f, 1f, 0f,
      )
    )
    VideoFilterPreset.RETRO -> ColorMatrix(
      floatArrayOf(
        1.15f, 0.12f, 0f, 0f, 16f,
        0.04f, 1.02f, 0f, 0f, 6f,
        0f, 0f, 0.78f, 0f, -8f,
        0f, 0f, 0f, 1f, 0f,
      )
    )
    VideoFilterPreset.NEON -> ColorMatrix(
      floatArrayOf(
        0.90f, 0f, 0.15f, 0f, -8f,
        0f, 1.24f, 0.10f, 0f, 10f,
        0.05f, 0.12f, 1.20f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f,
      )
    )
    VideoFilterPreset.COOL -> ColorMatrix(
      floatArrayOf(
        0.88f, 0f, 0f, 0f, -6f,
        0f, 1.02f, 0.05f, 0f, 0f,
        0f, 0.08f, 1.22f, 0f, 14f,
        0f, 0f, 0f, 1f, 0f,
      )
    )
  }
  return ColorFilter.colorMatrix(matrix)
}

@Composable
fun ArMaskCanvasOverlay(
  arMask: ArMaskPreset,
  modifier: Modifier = Modifier,
) {
  if (arMask == ArMaskPreset.NONE) return

  val infinite = rememberInfiniteTransition(label = "ar_anim")
  val phase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(2200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "ar_phase",
  )

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    when (arMask) {
      ArMaskPreset.CYBER_GLASSES -> {
        val eyeY = h * 0.36f
        val glassW = w * 0.24f
        val glassH = h * 0.075f
        val leftX = w * 0.23f
        val rightX = w * 0.53f
        val lensColor = Color(0xCC06B6D4)
        val frameColor = Color(0xFF10B981)
        drawRoundRect(
          color = lensColor,
          topLeft = Offset(leftX, eyeY),
          size = Size(glassW, glassH),
          cornerRadius = CornerRadius(18f, 18f),
        )
        drawRoundRect(
          color = lensColor,
          topLeft = Offset(rightX, eyeY),
          size = Size(glassW, glassH),
          cornerRadius = CornerRadius(18f, 18f),
        )
        drawRoundRect(
          color = frameColor,
          topLeft = Offset(leftX, eyeY),
          size = Size(glassW, glassH),
          cornerRadius = CornerRadius(18f, 18f),
          style = Stroke(width = 5f),
        )
        drawRoundRect(
          color = frameColor,
          topLeft = Offset(rightX, eyeY),
          size = Size(glassW, glassH),
          cornerRadius = CornerRadius(18f, 18f),
          style = Stroke(width = 5f),
        )
        drawLine(
          color = frameColor,
          start = Offset(leftX + glassW, eyeY + glassH * 0.4f),
          end = Offset(rightX, eyeY + glassH * 0.4f),
          strokeWidth = 6f,
          cap = StrokeCap.Round,
        )
      }

      ArMaskPreset.NEON_HALO -> {
        val center = Offset(w * 0.5f, h * 0.21f)
        val rx = w * (0.20f + 0.02f * kotlin.math.sin(phase * 6.28f))
        val ry = h * 0.045f
        drawOval(
          color = Color(0xFF34D399).copy(alpha = 0.38f),
          topLeft = Offset(center.x - rx, center.y - ry),
          size = Size(rx * 2f, ry * 2f),
          style = Stroke(width = 18f),
        )
        drawOval(
          color = Color(0xFFECFDF5),
          topLeft = Offset(center.x - rx, center.y - ry),
          size = Size(rx * 2f, ry * 2f),
          style = Stroke(width = 5f),
        )
      }

      ArMaskPreset.STUDIO_FRAME -> {
        val pad = 26f
        val corner = 42f
        val c = Color(0xFF10B981)
        val stroke = 6f
        // Top-left corner
        drawLine(c, Offset(pad, pad), Offset(pad + corner, pad), stroke)
        drawLine(c, Offset(pad, pad), Offset(pad, pad + corner), stroke)
        // Top-right corner
        drawLine(c, Offset(w - pad - corner, pad), Offset(w - pad, pad), stroke)
        drawLine(c, Offset(w - pad, pad), Offset(w - pad, pad + corner), stroke)
        // Bottom-left
        drawLine(c, Offset(pad, h - pad), Offset(pad + corner, h - pad), stroke)
        drawLine(c, Offset(pad, h - pad - corner), Offset(pad, h - pad), stroke)
        // Bottom-right
        drawLine(c, Offset(w - pad - corner, h - pad), Offset(w - pad, h - pad), stroke)
        drawLine(c, Offset(w - pad, h - pad - corner), Offset(w - pad, h - pad), stroke)
        // Live REC dot
        if ((phase * 2).toInt() % 2 == 0) {
          drawCircle(Color(0xFFEF4444), radius = 10f, center = Offset(pad + 26f, pad + 28f))
        }
      }

      ArMaskPreset.STAR_RAIN -> {
        val starOffsets = listOf(0.14f, 0.31f, 0.52f, 0.71f, 0.86f)
        starOffsets.forEachIndexed { idx, xRatio ->
          val yRatio = ((phase + idx * 0.21f) % 1f)
          val cx = w * xRatio
          val cy = h * yRatio
          drawCircle(
            color = Color(0xFFFBBF24).copy(alpha = 0.85f),
            radius = 9f,
            center = Offset(cx, cy),
          )
          drawLine(
            color = Color.White.copy(alpha = 0.7f),
            start = Offset(cx, cy - 16f),
            end = Offset(cx, cy + 16f),
            strokeWidth = 3f,
          )
          drawLine(
            color = Color.White.copy(alpha = 0.7f),
            start = Offset(cx - 16f, cy),
            end = Offset(cx + 16f, cy),
            strokeWidth = 3f,
          )
        }
      }

      ArMaskPreset.PIXEL_EARS -> {
        val earColor = Color(0xFF8B5CF6)
        val innerColor = Color(0xFFF472B6)
        val earSize = w * 0.14f
        val y = h * 0.19f
        // Left pixel ear
        drawRoundRect(
          color = earColor,
          topLeft = Offset(w * 0.22f, y),
          size = Size(earSize, earSize),
          cornerRadius = CornerRadius(14f, 14f),
        )
        drawRoundRect(
          color = innerColor,
          topLeft = Offset(w * 0.25f, y + earSize * 0.22f),
          size = Size(earSize * 0.55f, earSize * 0.55f),
          cornerRadius = CornerRadius(8f, 8f),
        )
        // Right pixel ear
        drawRoundRect(
          color = earColor,
          topLeft = Offset(w * 0.64f, y),
          size = Size(earSize, earSize),
          cornerRadius = CornerRadius(14f, 14f),
        )
        drawRoundRect(
          color = innerColor,
          topLeft = Offset(w * 0.67f, y + earSize * 0.22f),
          size = Size(earSize * 0.55f, earSize * 0.55f),
          cornerRadius = CornerRadius(8f, 8f),
        )
      }

      ArMaskPreset.NONE -> Unit
    }
  }
}

@Composable
fun EffectOverlayLayer(
  effect: VideoEffectPreset,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "effect_anim")
  val pulseAlpha by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 0.22f,
    animationSpec = infiniteRepeatable(
      animation = tween(550, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_alpha",
  )

  when (effect) {
    VideoEffectPreset.VIGNETTE -> {
      Box(
        modifier = modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f)),
            )
          )
      )
    }
    VideoEffectPreset.PULSE -> {
      Box(
        modifier = modifier
          .fillMaxSize()
          .background(Color.White.copy(alpha = pulseAlpha))
      )
    }
    else -> Unit
  }
}

@OptIn(UnstableApi::class)
@Composable
fun StoryVideoPlayerSurface(
  story: VideoStory,
  isActivePage: Boolean,
  isMuted: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val audioEngine = remember(context) { RoyaltyFreeAudioEngine(context.applicationContext) }
  var isPaused by remember(story.id) { mutableStateOf(false) }
  var elapsedSec by remember(story.id) { mutableFloatStateOf(0f) }

  val totalSec = ((story.trimEndMs - story.trimStartMs).coerceAtLeast(2000L) / 1000f)
  val filter = story.filterPreset()
  val effect = story.effectPreset()
  val arMask = story.arMaskPreset()
  val sound = story.soundPreset()
  val subtitles = remember(story.subtitles) { story.parsedSubtitles() }

  val canPlayLocalVideo = remember(story.localVideoUri) {
    val raw = story.localVideoUri
    if (raw.isBlank()) false
    else if (raw.startsWith("/")) File(raw).exists()
    else raw.startsWith("content://") || raw.startsWith("file://")
  }

  // Synchronized Media3 ExoPlayer for royalty-free soundtrack (when active)
  var soundPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
  DisposableEffect(story.id, sound, isActivePage) {
    var active = true
    var createdPlayer: ExoPlayer? = null
    if (isActivePage && sound != RoyaltyFreeSound.NONE) {
      val player = ExoPlayer.Builder(context).build().apply {
        repeatMode = Player.REPEAT_MODE_ALL
        volume = if (isMuted) 0f else 0.7f
      }
      createdPlayer = player
      soundPlayer = player
    }
    onDispose {
      active = false
      createdPlayer?.release()
      if (soundPlayer === createdPlayer) soundPlayer = null
    }
  }

  LaunchedEffect(soundPlayer, sound, isActivePage, isPaused, isMuted) {
    val player = soundPlayer ?: return@LaunchedEffect
    if (isActivePage && sound != RoyaltyFreeSound.NONE) {
      val audioUri = audioEngine.getAudioUri(sound)
      if (audioUri != null && player.mediaItemCount == 0) {
        player.setMediaItem(MediaItem.fromUri(audioUri))
        player.prepare()
      }
      player.volume = if (isMuted) 0f else 0.75f
      player.playWhenReady = !isPaused
    } else {
      player.playWhenReady = false
    }
  }

  // Animated progress & storyboard timer
  val frames = story.framesBase64
  var frameIndex by remember(story.id) { mutableIntStateOf(0) }
  LaunchedEffect(story.id, isActivePage, isPaused, frames.size, story.playbackSpeed) {
    if (!isActivePage) return@LaunchedEffect
    val stepMs = (750L / story.playbackSpeed.coerceIn(0.5, 2.0)).toLong().coerceAtLeast(250L)
    while (true) {
      delay(200L)
      if (!isPaused) {
        elapsedSec = (elapsedSec + 0.2f * story.playbackSpeed.toFloat()) % totalSec.coerceAtLeast(2f)
        if (frames.isNotEmpty()) {
          frameIndex = ((elapsedSec * 1000f) / stepMs).toInt() % frames.size
        }
      }
    }
  }

  val zoomScale = if (effect == VideoEffectPreset.ZOOM && !isPaused) {
    1.0f + ((elapsedSec / totalSec.coerceAtLeast(1f)) * 0.14f)
  } else {
    1.0f
  }
  val mirrorX = if (effect == VideoEffectPreset.MIRROR) -1f else 1f

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF0A0E14))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) { isPaused = !isPaused },
  ) {
    if (story.isDuet()) {
      // Side-by-side Split-Screen Duet (Left = Contact's Original, Right = Reaction)
      Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          AnimatedStoryboardFrame(
            frames = story.duetParentFramesBase64.ifEmpty { frames },
            frameIndex = frameIndex,
            colorFilter = null,
            modifier = Modifier.fillMaxSize(),
          )
          Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(top = 74.dp, start = 10.dp),
          ) {
            Text(
              text = "Original • ${story.duetParentAuthorName.ifBlank { "Ami" }}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .graphicsLayer {
              scaleX = zoomScale * mirrorX
              scaleY = zoomScale
            },
        ) {
          if (canPlayLocalVideo && isActivePage) {
            Media3LocalVideoView(
              uriString = story.localVideoUri,
              isActive = isActivePage && !isPaused,
              isMuted = isMuted || sound != RoyaltyFreeSound.NONE,
              playbackSpeed = story.playbackSpeed.toFloat(),
              trimStartMs = story.trimStartMs,
              trimEndMs = story.trimEndMs,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            AnimatedStoryboardFrame(
              frames = frames,
              frameIndex = frameIndex,
              colorFilter = videoFilterColorFilter(filter),
              modifier = Modifier.fillMaxSize(),
            )
          }
          ArMaskCanvasOverlay(arMask = arMask)
        }
      }
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            scaleX = zoomScale * mirrorX
            scaleY = zoomScale
          },
      ) {
        if (canPlayLocalVideo && isActivePage) {
          Media3LocalVideoView(
            uriString = story.localVideoUri,
            isActive = isActivePage && !isPaused,
            isMuted = isMuted || sound != RoyaltyFreeSound.NONE,
            playbackSpeed = story.playbackSpeed.toFloat(),
            trimStartMs = story.trimStartMs,
            trimEndMs = story.trimEndMs,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          AnimatedStoryboardFrame(
            frames = frames,
            frameIndex = frameIndex,
            colorFilter = videoFilterColorFilter(filter),
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      EffectOverlayLayer(effect = effect)
      ArMaskCanvasOverlay(arMask = arMask)
    }

    // Top linear progress bar
    val progress = (elapsedSec / totalSec.coerceAtLeast(1f)).coerceIn(0f, 1f)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp)
        .height(3.dp)
        .clip(RoundedCornerShape(50))
        .background(Color.White.copy(alpha = 0.25f))
        .align(Alignment.TopCenter),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(progress)
          .fillMaxHeight()
          .background(MaterialTheme.colorScheme.primary)
      )
    }

    // Sticker badge
    if (story.stickerText.isNotBlank()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 110.dp)
          .border(1.5.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(16.dp)),
      ) {
        Text(
          text = story.stickerText,
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
      }
    }

    // Active timed subtitle
    val activeSubtitle = subtitles.firstOrNull { elapsedSec >= it.startSec && elapsedSec <= it.endSec }
      ?: subtitles.firstOrNull()
    if (activeSubtitle != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.72f),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 128.dp, start = 28.dp, end = 76.dp),
      ) {
        Text(
          text = activeSubtitle.text,
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }
    }

    if (isPaused) {
      Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.55f),
        modifier = Modifier.align(Alignment.Center).size(64.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Reprendre",
            tint = Color.White,
            modifier = Modifier.size(36.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun AnimatedStoryboardFrame(
  frames: List<String>,
  frameIndex: Int,
  colorFilter: ColorFilter?,
  modifier: Modifier = Modifier,
) {
  val frameBase64 = frames.getOrNull(frameIndex.coerceIn(0, (frames.size - 1).coerceAtLeast(0)))
  val bitmap = remember(frameBase64) {
    frameBase64?.let { VideoProcessingManager.decodeBase64Frame(it) }
  }
  if (bitmap != null) {
    Image(
      bitmap = bitmap,
      contentDescription = "Capsule vidéo",
      contentScale = ContentScale.Crop,
      colorFilter = colorFilter,
      modifier = modifier,
    )
  } else {
    Box(
      modifier = modifier.background(
        Brush.verticalGradient(
          colors = listOf(Color(0xFF065F46), Color(0xFF0F172A))
        )
      )
    )
  }
}

@OptIn(UnstableApi::class)
@Composable
fun Media3LocalVideoView(
  uriString: String,
  isActive: Boolean,
  isMuted: Boolean,
  playbackSpeed: Float,
  trimStartMs: Long,
  trimEndMs: Long,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val exoPlayer = remember(uriString, trimStartMs, trimEndMs) {
    val uri = if (uriString.startsWith("/")) Uri.fromFile(File(uriString)) else Uri.parse(uriString)
    val clipped = MediaItem.Builder()
      .setUri(uri)
      .setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
          .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
          .setEndPositionMs(trimEndMs.coerceAtLeast(trimStartMs + 1000L))
          .build()
      )
      .build()
    ExoPlayer.Builder(context).build().apply {
      setMediaItem(clipped)
      repeatMode = Player.REPEAT_MODE_ALL
      prepare()
    }
  }

  LaunchedEffect(exoPlayer, isActive, isMuted, playbackSpeed) {
    exoPlayer.volume = if (isMuted) 0f else 1f
    exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 2.0f))
    exoPlayer.playWhenReady = isActive
  }

  DisposableEffect(exoPlayer) {
    onDispose { exoPlayer.release() }
  }

  AndroidView(
    factory = { ctx ->
      PlayerView(ctx).apply {
        useController = false
        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        player = exoPlayer
      }
    },
    update = { view ->
      view.player = exoPlayer
    },
    modifier = modifier,
  )
}
