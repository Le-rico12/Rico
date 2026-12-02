package com.example.ui.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiUiState
import com.example.ai.DEFAULT_MAP_CITIES
import com.example.ui.theme.LocalVesperColors
import java.util.Locale

@Composable
fun AiTranscribeModule(
  viewModel: AiStudioViewModel,
  onShareTranscription: (String) -> Unit,
  onShowFeedback: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val vesperColors = LocalVesperColors.current

  val isRecording by viewModel.isRecordingAudio.collectAsStateWithLifecycle()
  val seconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
  val uiState by viewModel.transcribeState.collectAsStateWithLifecycle()
  var permissionError by remember { mutableStateOf<String?>(null) }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      permissionError = null
      viewModel.startAudioRecording()
    } else {
      permissionError = "Permission microphone refusée. Activez le micro pour dicter."
    }
  }

  val audioFilePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent(),
  ) { uri ->
    if (uri != null) {
      viewModel.transcribeAudioUri(uri)
    }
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
      Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Transcription Audio • gemini-3.5-transcribe",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )

        Box(
          modifier = Modifier
            .size(84.dp)
            .clip(CircleShape)
            .background(
              if (isRecording) MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
              else vesperColors.encryptedBadgeBg
            ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = if (isRecording) "Enregistrement en cours" else "Microphone prêt",
            tint = if (isRecording) MaterialTheme.colorScheme.error else vesperColors.encryptedBadgeFg,
            modifier = Modifier.size(36.dp),
          )
        }

        Text(
          text = if (isRecording) {
            String.format(Locale.US, "Enregistrement en cours : %02d:%02d", seconds / 60, seconds % 60)
          } else {
            "Dictez une note vocale ou importez un fichier audio à transcrire"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
          onClick = {
            if (isRecording) {
              viewModel.stopRecordingAndTranscribe()
            } else {
              val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
              ) == PackageManager.PERMISSION_GRANTED
              if (hasMic) {
                permissionError = null
                viewModel.startAudioRecording()
              } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("transcribe_mic_button"),
        ) {
          Icon(
            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = null,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (isRecording) "Arrêter et transcrire" else "Enregistrer au micro")
        }

        OutlinedButton(
          onClick = { audioFilePicker.launch("audio/*") },
          enabled = !isRecording && uiState !is AiUiState.Loading,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("transcribe_pick_audio_button"),
        ) {
          Icon(Icons.Rounded.AudioFile, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Choisir un fichier audio (.mp3, .m4a, .wav)")
        }
      }
    }

    if (!permissionError.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = permissionError.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    when (val state = uiState) {
      is AiUiState.Loading -> {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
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
      is AiUiState.Streaming -> {
        TranscriptResultCard(
          text = state.partialText,
          isFinal = false,
          onCopy = {},
          onShare = {},
        )
      }
      is AiUiState.Success -> {
        TranscriptResultCard(
          text = state.data,
          isFinal = true,
          onCopy = {
            clipboard.setText(AnnotatedString(state.data))
            onShowFeedback("Transcription copiée")
          },
          onShare = { onShareTranscription(state.data) },
        )
      }
      else -> Unit
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun TranscriptResultCard(
  text: String,
  isFinal: Boolean,
  onCopy: () -> Unit,
  onShare: () -> Unit,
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
        text = if (isFinal) "Transcription terminée" else "Transcription en direct...",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      Text(text = text, style = MaterialTheme.typography.bodyLarge)
      if (isFinal) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copier")
          }
          Button(onClick = onShare, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Envoyer E2EE")
          }
        }
      }
    }
  }
}

@Composable
fun AiMapsModule(
  viewModel: AiStudioViewModel,
  onSharePlaceInfo: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current
  val vesperColors = LocalVesperColors.current

  val selectedCity by viewModel.selectedCity.collectAsStateWithLifecycle()
  val customCoords by viewModel.customLocationCoords.collectAsStateWithLifecycle()
  val uiState by viewModel.mapsState.collectAsStateWithLifecycle()

  var query by remember { mutableStateOf("") }
  var gpsStatus by remember { mutableStateOf<String?>(null) }

  val quickQueries = listOf(
    "Meilleurs cafés calmes avec Wi-Fi ouverts ce soir",
    "Restaurants conviviaux bien notés pour dîner entre amis",
    "Pharmacies et points essentiels ouverts maintenant",
    "Parcs et musées incontournables à proximité",
  )

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      val coords = readBestLastKnownLocation(context)
      if (coords != null) {
        viewModel.setGpsCoordinates(coords.first, coords.second)
        gpsStatus = String.format(Locale.US, "Position détectée : %.4f, %.4f", coords.first, coords.second)
      } else {
        gpsStatus = "Signal GPS indisponible sur cet appareil : ville sélectionnée utilisée."
      }
    } else {
      gpsStatus = "Localisation refusée : utilisation de la ville sélectionnée."
    }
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
          text = "Données Locales • gemini-4-hydrogen + Google Maps",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = customCoords != null,
              onClick = {
                val hasPerm = ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                  val coords = readBestLastKnownLocation(context)
                  if (coords != null) {
                    viewModel.setGpsCoordinates(coords.first, coords.second)
                    gpsStatus = String.format(Locale.US, "GPS : %.4f, %.4f", coords.first, coords.second)
                  } else {
                    gpsStatus = "Aucune dernière position GPS disponible."
                  }
                } else {
                  locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
              },
              leadingIcon = {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              label = { Text("Ma position") },
            )
          }
          items(DEFAULT_MAP_CITIES) { city ->
            FilterChip(
              selected = selectedCity == city && customCoords == null,
              onClick = {
                gpsStatus = null
                viewModel.selectMapCity(city)
              },
              label = { Text(city.label) },
            )
          }
        }

        if (!gpsStatus.isNullOrBlank()) {
          Text(
            text = gpsStatus.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(quickQueries) { suggestion ->
            FilterChip(
              selected = query == suggestion,
              onClick = { query = suggestion },
              label = { Text(suggestion.take(32)) },
            )
          }
        }

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("Que cherchez-vous ?") },
          placeholder = { Text("Ex : Bornes de recharge rapides ou restaurants italiens ouverts") },
          minLines = 2,
          maxLines = 3,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("ai_maps_query_input"),
        )

        Button(
          onClick = { viewModel.searchMapsGrounding(query) },
          enabled = query.isNotBlank() && uiState !is AiUiState.Loading,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_maps_search_button"),
        ) {
          Icon(Icons.Rounded.Search, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Rechercher avec Google Maps")
        }
      }
    }

    when (val state = uiState) {
      is AiUiState.Loading -> {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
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
        val result = state.data
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = result.answer, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
              onClick = {
                val summary = buildString {
                  append(result.answer)
                  if (result.sources.isNotEmpty()) {
                    append("\n\nSources Google Maps :")
                    result.sources.take(3).forEach { src ->
                      append("\n• ${src.title} : ${src.uri}")
                    }
                  }
                }
                onSharePlaceInfo(summary)
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Partager dans une discussion Vesper")
            }

            if (result.sources.isNotEmpty()) {
              HorizontalDivider(color = vesperColors.subtleDivider)
              // Required Google Maps text attribution (exact spelling, normal weight, single line, 12-16sp)
              Text(
                text = "Google Maps",
                color = if (vesperColors.isDark) Color.White else Color(0xFF5E5E5E),
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
              )
              result.sources.forEach { source ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { uriHandler.openUri(source.uri) },
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.LocationOn,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = source.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Text(
                        text = "Google Maps",
                        color = if (vesperColors.isDark) Color.White else Color(0xFF5E5E5E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                      )
                    }
                    Icon(
                      imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                      contentDescription = "Ouvrir dans Google Maps",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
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

private fun readBestLastKnownLocation(context: Context): Pair<Double, Double>? {
  return try {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val hasCoarse = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasCoarse) return null
    @Suppress("MissingPermission")
    val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
      ?: lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
      ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
    loc?.let { it.latitude to it.longitude }
  } catch (_: Exception) {
    null
  }
}
