package com.example.ui.ai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.ai.AiMusicModel
import com.example.ai.AiUiState
import com.example.ai.ImageAspectOption
import com.example.ai.VideoAspectOption
import com.example.ui.stories.Media3LocalVideoView
import com.example.ui.theme.LocalVesperColors
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun AiImageModule(
  viewModel: AiStudioViewModel,
  modifier: Modifier = Modifier,
) {
  val inputBitmap by viewModel.imageInputBitmap.collectAsStateWithLifecycle()
  val aspect by viewModel.imageAspect.collectAsStateWithLifecycle()
  val uiState by viewModel.imageState.collectAsStateWithLifecycle()

  var prompt by remember { mutableStateOf("") }
  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) viewModel.loadImageInputFromUri(uri)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Création & Édition d'Images • gemini-nano-banana-2.1",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )

        if (inputBitmap != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(160.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant),
          ) {
            Image(
              bitmap = inputBitmap!!.asImageBitmap(),
              contentDescription = "Image source à éditer",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
            IconButton(
              onClick = viewModel::clearImageInput,
              modifier = Modifier.align(Alignment.TopEnd),
            ) {
              Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Retirer l'image source",
                  modifier = Modifier.padding(6.dp),
                )
              }
            }
          }
        }

        OutlinedButton(
          onClick = {
            photoPicker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("image_pick_source_button"),
        ) {
          Icon(Icons.Rounded.Image, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            if (inputBitmap == null) "Importer une photo pour l'éditer (optionnel)"
            else "Changer la photo à éditer"
          )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(ImageAspectOption.entries) { option ->
            FilterChip(
              selected = aspect == option,
              onClick = { viewModel.selectImageAspect(option) },
              label = { Text(option.label) },
            )
          }
        }

        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = {
            Text(
              if (inputBitmap != null) "Instructions d'édition"
              else "Décrivez l'image à créer"
            )
          },
          placeholder = {
            Text(
              if (inputBitmap != null) "Ex : Ajoute une lumière dorée de coucher de soleil"
              else "Ex : Un café parisien minimaliste sous une pluie douce, lumière naturelle"
            )
          },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("ai_image_prompt"),
        )

        Button(
          onClick = { viewModel.generateOrEditImage(prompt) },
          enabled = prompt.isNotBlank() && uiState !is AiUiState.Loading,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_image_generate_button"),
        ) {
          Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (inputBitmap != null) "Éditer l'image" else "Générer l'image")
        }
      }
    }

    when (val state = uiState) {
      is AiUiState.Loading -> {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(12.dp))
            Text(state.hint, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
      is AiUiState.Error -> {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = state.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(14.dp),
          )
        }
      }
      is AiUiState.Success -> {
        val (bitmap, caption) = state.data
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
              bitmap = bitmap.asImageBitmap(),
              contentDescription = "Image générée par Gemini",
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp)),
            )
            if (caption.isNotBlank()) {
              Text(text = caption, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { viewModel.useGeneratedImageForEdit(bitmap) },
                modifier = Modifier.weight(1f),
              ) {
                Text("Ré-éditer")
              }
              Button(
                onClick = { viewModel.sendImageToVideoAnimator(bitmap) },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Animer")
              }
            }
          }
        }
      }
      else -> Unit
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
fun AiVideoModule(
  viewModel: AiStudioViewModel,
  onUseVideoInStory: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sourceBitmap by viewModel.videoSourceBitmap.collectAsStateWithLifecycle()
  val aspect by viewModel.videoAspect.collectAsStateWithLifecycle()
  val uiState by viewModel.videoState.collectAsStateWithLifecycle()

  var prompt by remember { mutableStateOf("") }
  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) viewModel.loadVideoSourceImageFromUri(uri)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Vidéo Texte & Animation Photo • gemini-omni-1.2-flash",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )

        if (sourceBitmap != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(150.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant),
          ) {
            Image(
              bitmap = sourceBitmap!!.asImageBitmap(),
              contentDescription = "Photo à animer",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
            IconButton(
              onClick = viewModel::clearVideoSourceBitmap,
              modifier = Modifier.align(Alignment.TopEnd),
            ) {
              Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Retirer la photo",
                  modifier = Modifier.padding(6.dp),
                )
              }
            }
          }
        }

        OutlinedButton(
          onClick = {
            photoPicker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("video_pick_photo_button"),
        ) {
          Icon(Icons.Rounded.Image, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            if (sourceBitmap == null) "Choisir une photo à animer (optionnel)"
            else "Changer la photo à animer"
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          VideoAspectOption.entries.forEach { option ->
            FilterChip(
              selected = aspect == option,
              onClick = { viewModel.selectVideoAspect(option) },
              label = { Text(option.displayLabel) },
              modifier = Modifier.testTag("video_aspect_${option.ratioLabel}"),
            )
          }
        }

        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = {
            Text(
              if (sourceBitmap != null) "Mouvement & ambiance vidéo"
              else "Décrivez la vidéo à générer"
            )
          },
          placeholder = {
            Text(
              if (sourceBitmap != null) "Ex : Travellings doux, reflets de lumière et vent dans les feuilles"
              else "Ex : Survol lent d'un lac alpin au lever du jour dans une brume légère"
            )
          },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("ai_video_prompt"),
        )

        Button(
          onClick = { viewModel.generateVideo(prompt) },
          enabled = (prompt.isNotBlank() || sourceBitmap != null) && uiState !is AiUiState.Loading,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_video_generate_button"),
        ) {
          Icon(Icons.Rounded.VideoCall, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (sourceBitmap != null) "Animer la photo en vidéo" else "Générer la vidéo")
        }
      }
    }

    when (val state = uiState) {
      is AiUiState.Loading -> {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(12.dp))
            Text(state.hint, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
      is AiUiState.Error -> {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = state.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(14.dp),
          )
        }
      }
      is AiUiState.Success -> {
        val result = state.data
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Media3LocalVideoView(
              uriString = result.videoUriOrPath,
              isActive = true,
              isMuted = false,
              playbackSpeed = 1.0f,
              trimStartMs = 0L,
              trimEndMs = 30_000L,
              modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(result.aspectRatio.aspectFloat)
                .clip(RoundedCornerShape(14.dp)),
            )
            Text(text = result.description, style = MaterialTheme.typography.bodySmall)
            Button(
              onClick = { onUseVideoInStory(result.videoUriOrPath) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Utiliser dans une Story Vesper")
            }
          }
        }
      }
      else -> Unit
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
fun AiMusicModule(
  viewModel: AiStudioViewModel,
  onShareTrackInfo: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val vesperColors = LocalVesperColors.current
  val musicModel by viewModel.musicModel.collectAsStateWithLifecycle()
  val uiState by viewModel.musicState.collectAsStateWithLifecycle()

  var prompt by remember { mutableStateOf("") }
  val stylePresets = listOf(
    "Lo-Fi chaleureux 85 BPM avec piano électrique et vinyle doux",
    "Électro cinématique progressive avec synthés aériens",
    "Guitare acoustique folk lumineuse et percussions légères",
    "Afro-beat chill solaire 102 BPM avec basse profonde",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Génération Musicale • ${musicModel.modelId}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AiMusicModel.entries.forEach { model ->
            FilterChip(
              selected = musicModel == model,
              onClick = { viewModel.selectMusicModel(model) },
              label = { Text("${model.label} (${model.hint})") },
              modifier = Modifier.testTag("music_model_${model.name.lowercase()}"),
            )
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(stylePresets) { preset ->
            FilterChip(
              selected = prompt == preset,
              onClick = { prompt = preset },
              label = { Text(preset.substringBefore(" avec").take(26)) },
            )
          }
        }

        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = { Text("Ambiance, instruments, tempo") },
          placeholder = { Text("Ex : Jazz nocturne apaisant au saxophone et contrebasse") },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("ai_music_prompt"),
        )

        Button(
          onClick = { viewModel.generateMusic(prompt) },
          enabled = prompt.isNotBlank() && uiState !is AiUiState.Loading,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_music_generate_button"),
        ) {
          Icon(Icons.Rounded.MusicNote, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Composer avec ${musicModel.label}")
        }
      }
    }

    when (val state = uiState) {
      is AiUiState.Loading -> {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(state.hint, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
      is AiUiState.Error -> {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = state.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(14.dp),
          )
        }
      }
      is AiUiState.Success -> {
        val track = state.data
        var isPlaying by remember(track.filePath) { mutableStateOf(false) }
        var progress by remember(track.filePath) { mutableFloatStateOf(0f) }

        val exoPlayer = remember(track.filePath) {
          ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(track.filePath))))
            prepare()
            addListener(object : Player.Listener {
              override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
              }
            })
          }
        }
        DisposableEffect(exoPlayer) {
          onDispose { exoPlayer.release() }
        }
        LaunchedEffect(exoPlayer, isPlaying) {
          while (isPlaying) {
            val dur = exoPlayer.duration.coerceAtLeast(1L)
            progress = (exoPlayer.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            delay(250L)
          }
        }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = vesperColors.encryptedBadgeBg.copy(alpha = 0.55f),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = {
                  if (exoPlayer.isPlaying) {
                    exoPlayer.pause()
                  } else {
                    if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                    exoPlayer.play()
                  }
                },
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Lire la musique",
                  tint = MaterialTheme.colorScheme.onPrimary,
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Piste ${track.modelId}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = track.prompt,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                )
              }
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            OutlinedButton(
              onClick = { onShareTrackInfo("🎵 Création musicale (${track.modelId}) : ${track.prompt}") },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Partager l'idée dans Vesper")
            }
          }
        }
      }
      else -> Unit
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}
