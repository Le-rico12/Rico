package com.example.ui.stories

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.ArMaskPreset
import com.example.data.model.ContactEntry
import com.example.data.model.PrivateChallenge
import com.example.data.model.RoyaltyFreeSound
import com.example.data.model.TimedSubtitle
import com.example.data.model.VideoEffectPreset
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoStory
import com.example.media.RoyaltyFreeAudioEngine
import com.example.media.VideoProcessingManager
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class EditorToolTab(val labelFr: String) {
  TRIM("Découpe"),
  FILTERS("Filtres"),
  AR("AR & Effets"),
  TEXT("Texte & S.T."),
  AUDIO("Sons libres"),
  AUDIENCE("Proches"),
}

private enum class VideoSourceMode {
  STUDIO_CAPSULE,
  CAMERA_LIVE,
  LOCAL_VIDEO,
}

@Composable
fun VideoEditorDialog(
  authorName: String,
  contacts: List<ContactEntry>,
  activeChallenge: PrivateChallenge?,
  duetParentStory: VideoStory?,
  initialVideoUri: String? = null,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onPublish: (
    allowedContactUids: List<String>,
    caption: String,
    subtitles: List<String>,
    filter: VideoFilterPreset,
    effect: VideoEffectPreset,
    arMask: ArMaskPreset,
    stickerText: String,
    sound: RoyaltyFreeSound,
    trimStartMs: Long,
    trimEndMs: Long,
    playbackSpeed: Double,
    dataSaverMode: Boolean,
    framesBase64: List<String>,
    localVideoUri: String?,
  ) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val audioEngine = remember(context) { RoyaltyFreeAudioEngine(context.applicationContext) }

  val resolvedInitialUri = remember(initialVideoUri) {
    initialVideoUri?.takeIf { it.isNotBlank() }?.let { raw ->
      if (raw.startsWith("/")) Uri.fromFile(File(raw)) else Uri.parse(raw)
    }
  }
  var sourceMode by remember(resolvedInitialUri) {
    mutableStateOf(
      if (resolvedInitialUri != null) VideoSourceMode.LOCAL_VIDEO else VideoSourceMode.STUDIO_CAPSULE
    )
  }
  var pickedVideoUri by remember(resolvedInitialUri) { mutableStateOf<Uri?>(resolvedInitialUri) }
  var videoDurationMs by remember { mutableLongStateOf(8000L) }
  var trimRange by remember { mutableStateOf(0f..6f) }
  var playbackSpeed by remember { mutableDoubleStateOf(1.0) }
  var dataSaverMode by remember { mutableStateOf(true) }

  var selectedFilter by remember { mutableStateOf(VideoFilterPreset.NATURAL) }
  var selectedEffect by remember { mutableStateOf(VideoEffectPreset.NONE) }
  var selectedArMask by remember { mutableStateOf(ArMaskPreset.NONE) }
  var selectedSound by remember { mutableStateOf(RoyaltyFreeSound.AUBE_EMERAUDE) }
  var playingPreviewSound by remember { mutableStateOf<RoyaltyFreeSound?>(null) }

  var caption by remember {
    mutableStateOf(
      when {
        activeChallenge != null -> "${activeChallenge.badgeEmoji} ${activeChallenge.title}"
        duetParentStory != null -> "Ma réaction en Duo avec ${duetParentStory.authorName}"
        else -> ""
      }
    )
  }
  var stickerText by remember {
    mutableStateOf(
      if (activeChallenge != null) "${activeChallenge.badgeEmoji} Défi"
      else if (duetParentStory != null) "👥 Duo"
      else ""
    )
  }
  var subtitleScript by remember { mutableStateOf("") }
  var subtitlesList by remember { mutableStateOf<List<TimedSubtitle>>(emptyList()) }

  var selectedAudienceUids by remember(contacts, duetParentStory, activeChallenge) {
    val initial = buildSet {
      contacts.forEach { add(it.contactUid) }
      duetParentStory?.authorUid?.takeIf { it.isNotBlank() }?.let { add(it) }
      activeChallenge?.participantUids?.forEach { add(it) }
    }
    mutableStateOf(initial)
  }

  var activeTab by remember { mutableStateOf(EditorToolTab.FILTERS) }
  var isExporting by remember { mutableStateOf(false) }
  var cameraError by remember { mutableStateOf<String?>(null) }
  var useFrontCamera by remember { mutableStateOf(true) }

  DisposableEffect(Unit) {
    onDispose { audioEngine.stopPreview() }
  }

  // Zero-permission Android Photo Picker for videos
  val videoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      pickedVideoUri = uri
      sourceMode = VideoSourceMode.LOCAL_VIDEO
      val retriever = MediaMetadataRetriever()
      val durMs = try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull()?.coerceIn(2000L, 60_000L) ?: 8000L
      } catch (_: Exception) {
        8000L
      } finally {
        try { retriever.release() } catch (_: Exception) {}
      }
      videoDurationMs = durMs
      val maxSec = (durMs / 1000f).coerceAtLeast(2f)
      trimRange = 0f..maxSec.coerceAtMost(15f)
    }
  }

  // Runtime permission for CameraX + Audio recording
  val cameraPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val camGranted = grants[Manifest.permission.CAMERA] == true
    if (camGranted) {
      cameraError = null
      sourceMode = VideoSourceMode.CAMERA_LIVE
    } else {
      cameraError = "Permission caméra refusée. Utilisez la galerie ou la Capsule Studio."
    }
  }

  // Optional on-device voice dictation for auto-subtitles
  val speechLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    val spoken = result.data
      ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
      ?.firstOrNull()
    if (!spoken.isNullOrBlank()) {
      subtitleScript = spoken
      val totalSec = (trimRange.endInclusive - trimRange.start).coerceAtLeast(2f)
      subtitlesList = VideoProcessingManager.generateAutoSubtitles(spoken, totalSec)
    }
  }

  Dialog(
    onDismissRequest = {
      audioEngine.stopPreview()
      onDismiss()
    },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.background,
      modifier = Modifier.fillMaxSize(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
      ) {
        // Top Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          IconButton(
            onClick = {
              audioEngine.stopPreview()
              onDismiss()
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("close_video_editor"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Fermer l'éditeur")
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = when {
                duetParentStory != null -> "Duo Vidéo Privé"
                activeChallenge != null -> "Réponse Défi Privé"
                else -> "Studio Vidéo Vesper"
              },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Montage local • Partage contacts uniquement",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Button(
            onClick = {
              audioEngine.stopPreview()
              scope.launch {
                isExporting = true
                val startMs = (trimRange.start * 1000f).toLong()
                val endMs = (trimRange.endInclusive * 1000f).toLong().coerceAtLeast(startMs + 1000L)

                var finalLocalUri: String? = null
                val frames: List<String>

                val sourceUri = pickedVideoUri
                if (sourceUri != null && sourceMode == VideoSourceMode.LOCAL_VIDEO) {
                  val exportedPath = VideoProcessingManager.exportEditedVideoWithMedia3(
                    context = context,
                    sourceUri = sourceUri,
                    trimStartMs = startMs,
                    trimEndMs = endMs,
                    filter = selectedFilter,
                    effect = selectedEffect,
                  )
                  finalLocalUri = exportedPath ?: sourceUri.toString()
                  frames = VideoProcessingManager.extractKeyframesFromUri(
                    context = context,
                    videoUri = if (exportedPath != null) Uri.fromFile(File(exportedPath)) else sourceUri,
                    trimStartMs = if (exportedPath != null) 0L else startMs,
                    trimEndMs = if (exportedPath != null) (endMs - startMs) else endMs,
                    dataSaverMode = dataSaverMode,
                  ).ifEmpty {
                    VideoProcessingManager.generateStudioCapsuleFrames(
                      title = caption,
                      authorName = authorName,
                      filter = selectedFilter,
                      arMask = selectedArMask,
                      dataSaverMode = dataSaverMode,
                    )
                  }
                } else {
                  frames = VideoProcessingManager.generateStudioCapsuleFrames(
                    title = caption.ifBlank { activeChallenge?.title ?: "Moment Vesper" },
                    authorName = authorName,
                    filter = selectedFilter,
                    arMask = selectedArMask,
                    dataSaverMode = dataSaverMode,
                  )
                }

                val encodedSubtitles = subtitlesList.map { it.encode() }
                isExporting = false
                onPublish(
                  selectedAudienceUids.toList(),
                  caption,
                  encodedSubtitles,
                  selectedFilter,
                  selectedEffect,
                  selectedArMask,
                  stickerText,
                  selectedSound,
                  startMs,
                  endMs,
                  playbackSpeed,
                  dataSaverMode,
                  frames,
                  finalLocalUri,
                )
              }
            },
            enabled = !isBusy && !isExporting,
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("publish_story_button"),
          ) {
            if (isBusy || isExporting) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Text("Publier")
            }
          }
        }

        // Source Selector Pills (CameraX / Photo Picker / Studio Capsule)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = sourceMode == VideoSourceMode.STUDIO_CAPSULE,
            onClick = { sourceMode = VideoSourceMode.STUDIO_CAPSULE },
            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Capsule Studio") },
          )
          FilterChip(
            selected = sourceMode == VideoSourceMode.CAMERA_LIVE,
            onClick = {
              val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
              val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
              if (camOk && micOk) {
                sourceMode = VideoSourceMode.CAMERA_LIVE
              } else {
                cameraPermLauncher.launch(
                  arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
              }
            },
            leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Caméra live") },
          )
          FilterChip(
            selected = sourceMode == VideoSourceMode.LOCAL_VIDEO,
            onClick = {
              videoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
              )
            },
            leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Galerie vidéo") },
          )
        }

        if (!cameraError.isNullOrBlank()) {
          Text(
            text = cameraError!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }

        // Video Preview Viewport (with Duet split-screen support & live AR/Filters/Subtitles)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0A0E14))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
        ) {
          val previewRightModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = if (selectedEffect == VideoEffectPreset.MIRROR) -1f else 1f
            }

          if (duetParentStory != null) {
            Row(modifier = Modifier.fillMaxSize()) {
              Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val frame = duetParentStory.framesBase64.firstOrNull()
                val bmp = remember(frame) { frame?.let { VideoProcessingManager.decodeBase64Frame(it) } }
                if (bmp != null) {
                  androidx.compose.foundation.Image(
                    bitmap = bmp,
                    contentDescription = "Vidéo originale",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                Surface(
                  color = Color.Black.copy(alpha = 0.6f),
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                ) {
                  Text(
                    text = duetParentStory.authorName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                EditorRightPreviewPane(
                  sourceMode = sourceMode,
                  pickedVideoUri = pickedVideoUri,
                  useFrontCamera = useFrontCamera,
                  filter = selectedFilter,
                  effect = selectedEffect,
                  arMask = selectedArMask,
                  caption = caption,
                  trimStartMs = (trimRange.start * 1000f).toLong(),
                  trimEndMs = (trimRange.endInclusive * 1000f).toLong(),
                  playbackSpeed = playbackSpeed,
                  onToggleCameraLens = { useFrontCamera = !useFrontCamera },
                  onVideoRecorded = { uri ->
                    pickedVideoUri = uri
                    sourceMode = VideoSourceMode.LOCAL_VIDEO
                  },
                  onCameraUnavailable = { err ->
                    cameraError = err
                    sourceMode = VideoSourceMode.STUDIO_CAPSULE
                  },
                  modifier = previewRightModifier,
                )
              }
            }
          } else {
            EditorRightPreviewPane(
              sourceMode = sourceMode,
              pickedVideoUri = pickedVideoUri,
              useFrontCamera = useFrontCamera,
              filter = selectedFilter,
              effect = selectedEffect,
              arMask = selectedArMask,
              caption = caption,
              trimStartMs = (trimRange.start * 1000f).toLong(),
              trimEndMs = (trimRange.endInclusive * 1000f).toLong(),
              playbackSpeed = playbackSpeed,
              onToggleCameraLens = { useFrontCamera = !useFrontCamera },
              onVideoRecorded = { uri ->
                pickedVideoUri = uri
                sourceMode = VideoSourceMode.LOCAL_VIDEO
              },
              onCameraUnavailable = { err ->
                cameraError = err
                sourceMode = VideoSourceMode.STUDIO_CAPSULE
              },
              modifier = previewRightModifier,
            )
          }

          if (stickerText.isNotBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.primary,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
            ) {
              Text(
                text = stickerText,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          subtitlesList.firstOrNull()?.let { firstSub ->
            Surface(
              color = Color.Black.copy(alpha = 0.72f),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            ) {
              Text(
                text = firstSub.text,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        }

        // Editor Tool Tabs
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          EditorToolTab.entries.forEach { tab ->
            FilterChip(
              selected = activeTab == tab,
              onClick = { activeTab = tab },
              label = { Text(tab.labelFr) },
              modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}"),
            )
          }
        }

        // Active Tool Controls
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          when (activeTab) {
            EditorToolTab.TRIM -> {
              val maxSec = (videoDurationMs / 1000f).coerceAtLeast(3f)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = String.format(
                    Locale.FRANCE,
                    "Découpage : %.1fs → %.1fs",
                    trimRange.start,
                    trimRange.endInclusive,
                  ),
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              RangeSlider(
                value = trimRange,
                onValueChange = { next ->
                  if (next.endInclusive - next.start >= 1.5f) {
                    trimRange = next
                  }
                },
                valueRange = 0f..maxSec,
              )

              Text("Vitesse de lecture", style = MaterialTheme.typography.titleSmall)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5 to "0.5x Ralenti", 1.0 to "1.0x Normal", 1.5 to "1.5x Rapide").forEach { (spd, label) ->
                  FilterChip(
                    selected = playbackSpeed == spd,
                    onClick = { playbackSpeed = spd },
                    label = { Text(label) },
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Icon(Icons.Rounded.DataSaverOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Spacer(modifier = Modifier.width(8.dp))
                  Column {
                    Text("Mode Économie de données", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Compression vidéo optimisée (faible conso data)",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Switch(checked = dataSaverMode, onCheckedChange = { dataSaverMode = it })
              }
            }

            EditorToolTab.FILTERS -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Filtres couleur", style = MaterialTheme.typography.titleMedium)
              }
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                VideoFilterPreset.entries.forEach { preset ->
                  FilterChip(
                    selected = selectedFilter == preset,
                    onClick = { selectedFilter = preset },
                    label = { Text(preset.labelFr) },
                  )
                }
              }
            }

            EditorToolTab.AR -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FaceRetouchingNatural, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Réalité Augmentée (traitée sur l'appareil)", style = MaterialTheme.typography.titleMedium)
              }
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ArMaskPreset.entries.forEach { mask ->
                  FilterChip(
                    selected = selectedArMask == mask,
                    onClick = { selectedArMask = mask },
                    label = { Text("${mask.badge} ${mask.labelFr}") },
                  )
                }
              }

              Text("Effets visuels", style = MaterialTheme.typography.titleSmall)
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                VideoEffectPreset.entries.forEach { eff ->
                  FilterChip(
                    selected = selectedEffect == eff,
                    onClick = { selectedEffect = eff },
                    label = { Text(eff.labelFr) },
                  )
                }
              }
            }

            EditorToolTab.TEXT -> {
              OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(300) },
                label = { Text("Légende / Texte superposé") },
                placeholder = { Text("Écrivez un message pour vos amis...") },
                modifier = Modifier.fillMaxWidth().testTag("story_caption_input"),
              )

              Text("Autocollants rapides", style = MaterialTheme.typography.titleSmall)
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                listOf("", "🔥 Top", "🔒 Privé", "⚡ Défi", "🎵 Vibe", "🎉 Bravo", "💬 Réponds !").forEach { st ->
                  FilterChip(
                    selected = stickerText == st,
                    onClick = { stickerText = st },
                    label = { Text(st.ifBlank { "Aucun" }) },
                  )
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sous-titres automatiques (sur l'appareil)", style = MaterialTheme.typography.titleSmall)
              }

              OutlinedTextField(
                value = subtitleScript,
                onValueChange = { subtitleScript = it },
                label = { Text("Texte à découper en sous-titres") },
                placeholder = { Text("Dictez ou tapez votre phrase...") },
                trailingIcon = {
                  IconButton(
                    onClick = {
                      try {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                          putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.FRENCH.toLanguageTag())
                        }
                        speechLauncher.launch(intent)
                      } catch (_: Exception) {
                        val fallbackText = subtitleScript.ifBlank { caption.ifBlank { "Salut les amis sur Vesper" } }
                        subtitleScript = fallbackText
                        subtitlesList = VideoProcessingManager.generateAutoSubtitles(
                          fallbackText,
                          (trimRange.endInclusive - trimRange.start).coerceAtLeast(3f),
                        )
                      }
                    }
                  ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Dicter")
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              )

              OutlinedButton(
                onClick = {
                  val source = subtitleScript.ifBlank { caption }
                  subtitlesList = VideoProcessingManager.generateAutoSubtitles(
                    source,
                    (trimRange.endInclusive - trimRange.start).coerceAtLeast(3f),
                  )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Générer les sous-titres synchronisés (${subtitlesList.size})")
              }

              subtitlesList.forEach { seg ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = String.format(Locale.FRANCE, "%.1fs - %.1fs : %s", seg.startSec, seg.endSec, seg.text),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                  )
                }
              }
            }

            EditorToolTab.AUDIO -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text("Bibliothèque de sons libres de droits", style = MaterialTheme.typography.titleMedium)
                  Text(
                    "Pistes synthétisées localement • 0 risque juridique",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              RoyaltyFreeSound.entries.forEach { track ->
                val isSelected = selectedSound == track
                val isPreviewing = playingPreviewSound == track
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                  else MaterialTheme.colorScheme.surface,
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(
                      width = if (isSelected) 1.5.dp else 1.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                      shape = RoundedCornerShape(16.dp),
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { selectedSound = track },
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(track.titleFr, style = MaterialTheme.typography.titleSmall)
                      Text(
                        if (track.bpm > 0) "${track.styleFr} • ${track.bpm} BPM" else track.styleFr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (track != RoyaltyFreeSound.NONE) {
                      IconButton(
                        onClick = {
                          scope.launch {
                            val started = audioEngine.togglePreview(track) {
                              playingPreviewSound = null
                            }
                            playingPreviewSound = if (started) track else null
                          }
                        },
                      ) {
                        Icon(
                          imageVector = if (isPreviewing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                          contentDescription = "Pré-écouter",
                          tint = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                    if (isSelected) {
                      Icon(Icons.Rounded.Check, contentDescription = "Sélectionné", tint = MaterialTheme.colorScheme.primary)
                    }
                  }
                }
              }
            }

            EditorToolTab.AUDIENCE -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text("Audience privée (contacts uniquement)", style = MaterialTheme.typography.titleMedium)
                  Text(
                    "Jamais publié publiquement • Aucun algorithme serveur",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (contacts.isEmpty()) {
                Text(
                  text = "Ajoutez des amis via leur numéro dans Messages pour partager vos stories avec eux. Cette capsule sera visible dans votre espace privé.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                contacts.forEach { contact ->
                  val checked = contact.contactUid in selectedAudienceUids
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                      .fillMaxWidth()
                      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                      .clip(RoundedCornerShape(14.dp))
                      .clickable {
                        selectedAudienceUids = if (checked) {
                          selectedAudienceUids - contact.contactUid
                        } else {
                          selectedAudienceUids + contact.contactUid
                        }
                      },
                  ) {
                    Row(
                      modifier = Modifier.padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column {
                        Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                        if (contact.maskedPhone.isNotBlank()) {
                          Text(
                            contact.maskedPhone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                      androidx.compose.material3.Checkbox(
                        checked = checked,
                        onCheckedChange = {
                          selectedAudienceUids = if (checked) {
                            selectedAudienceUids - contact.contactUid
                          } else {
                            selectedAudienceUids + contact.contactUid
                          }
                        },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EditorRightPreviewPane(
  sourceMode: VideoSourceMode,
  pickedVideoUri: Uri?,
  useFrontCamera: Boolean,
  filter: VideoFilterPreset,
  effect: VideoEffectPreset,
  arMask: ArMaskPreset,
  caption: String,
  trimStartMs: Long,
  trimEndMs: Long,
  playbackSpeed: Double,
  onToggleCameraLens: () -> Unit,
  onVideoRecorded: (Uri) -> Unit,
  onCameraUnavailable: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  Box(modifier = modifier.fillMaxSize()) {
    when {
      sourceMode == VideoSourceMode.LOCAL_VIDEO && pickedVideoUri != null -> {
        Media3LocalVideoView(
          uriString = pickedVideoUri.toString(),
          isActive = true,
          isMuted = false,
          playbackSpeed = playbackSpeed.toFloat(),
          trimStartMs = trimStartMs,
          trimEndMs = trimEndMs,
          modifier = Modifier.fillMaxSize(),
        )
      }

      sourceMode == VideoSourceMode.CAMERA_LIVE -> {
        var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
        var activeRecording by remember { mutableStateOf<Recording?>(null) }
        var isRecording by remember { mutableStateOf(false) }

        DisposableEffect(Unit) {
          onDispose {
            try { activeRecording?.stop() } catch (_: Exception) {}
          }
        }

        AndroidView(
          factory = { ctx ->
            PreviewView(ctx).apply {
              scaleType = PreviewView.ScaleType.FILL_CENTER
            }
          },
          update = { previewView ->
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
              try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                  it.surfaceProvider = previewView.surfaceProvider
                }
                val recorder = Recorder.Builder()
                  .setQualitySelector(QualitySelector.from(Quality.SD))
                  .build()
                val capture = VideoCapture.withOutput(recorder)
                videoCapture = capture

                val selector = if (useFrontCamera && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                  CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                  CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
              } catch (e: Exception) {
                Log.w("VesperCameraX", "Camera unavailable", e)
                onCameraUnavailable("Caméra indisponible sur cet appareil. Mode Capsule Studio activé.")
              }
            }, ContextCompat.getMainExecutor(context))
          },
          modifier = Modifier.fillMaxSize(),
        )

        Row(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onToggleCameraLens,
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.55f)),
          ) {
            Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Basculer caméra", tint = Color.White)
          }

          Surface(
            shape = CircleShape,
            color = if (isRecording) Color(0xFFEF4444) else Color.White,
            modifier = Modifier
              .size(54.dp)
              .clip(CircleShape)
              .clickable {
                val capture = videoCapture ?: return@clickable
                if (isRecording) {
                  activeRecording?.stop()
                  activeRecording = null
                } else {
                  val outDir = File(context.cacheDir, "vesper_recordings").apply { mkdirs() }
                  val outFile = File(outDir, "rec_${System.currentTimeMillis()}.mp4")
                  val outputOptions = FileOutputOptions.Builder(outFile).build()
                  var pending = capture.output.prepareRecording(context, outputOptions)
                  val micGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                  ) == PackageManager.PERMISSION_GRANTED
                  if (micGranted) {
                    pending = pending.withAudioEnabled()
                  }
                  activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                      is VideoRecordEvent.Start -> isRecording = true
                      is VideoRecordEvent.Finalize -> {
                        isRecording = false
                        if (!event.hasError()) {
                          onVideoRecorded(event.outputResults.outputUri)
                        }
                      }
                    }
                  }
                }
              },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                contentDescription = if (isRecording) "Arrêter" else "Enregistrer",
                tint = if (isRecording) Color.White else Color(0xFFEF4444),
                modifier = Modifier.size(28.dp),
              )
            }
          }
        }
      }

      else -> {
        val colors = when (filter) {
          VideoFilterPreset.CINEMA -> listOf(Color(0xFF0F172A), Color(0xFF065F46))
          VideoFilterPreset.RETRO -> listOf(Color(0xFF78350F), Color(0xFFD97706))
          VideoFilterPreset.NEON -> listOf(Color(0xFF064E3B), Color(0xFF0891B2))
          VideoFilterPreset.BW -> listOf(Color(0xFF1F2937), Color(0xFF6B7280))
          VideoFilterPreset.COOL -> listOf(Color(0xFF1E3A8A), Color(0xFF0284C7))
          VideoFilterPreset.NATURAL -> listOf(Color(0xFF059669), Color(0xFF0D9488))
        }
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors)),
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
            Text(
              text = caption.ifBlank { "Aperçu Studio Vesper" },
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Filtre ${filter.labelFr} • Vitesse ${playbackSpeed}x",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White.copy(alpha = 0.85f),
            )
          }
        }
      }
    }

    EffectOverlayLayer(effect = effect)
    ArMaskCanvasOverlay(arMask = arMask)
  }
}
