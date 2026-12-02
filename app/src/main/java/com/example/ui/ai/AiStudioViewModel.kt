package com.example.ui.ai

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiChatBubble
import com.example.ai.AiChatModel
import com.example.ai.AiChatRole
import com.example.ai.AiMusicModel
import com.example.ai.AiStudioModule
import com.example.ai.AiStudioRepository
import com.example.ai.AiUiState
import com.example.ai.DEFAULT_MAP_CITIES
import com.example.ai.GeneratedMusicTrack
import com.example.ai.GeneratedVideoResult
import com.example.ai.ImageAspectOption
import com.example.ai.LiveTranscriptLine
import com.example.ai.LiveVoiceOption
import com.example.ai.MapCityPreset
import com.example.ai.MapsGroundingResult
import com.example.ai.VideoAspectOption
import com.example.media.VoiceRecorderHelper
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.liveAudioConversationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class AiStudioViewModel(
  private val appContext: Context,
  private val repository: AiStudioRepository,
) : ViewModel() {

  private val recorderHelper = VoiceRecorderHelper(appContext)

  private val _selectedModule = MutableStateFlow(AiStudioModule.CHATBOT)
  val selectedModule: StateFlow<AiStudioModule> = _selectedModule.asStateFlow()

  // --- 1. Multi-turn Chatbot ---
  private val _chatModel = MutableStateFlow(AiChatModel.HYDROGEN)
  val chatModel: StateFlow<AiChatModel> = _chatModel.asStateFlow()

  private val _chatRole = MutableStateFlow(AiChatRole.VESPER_ASSISTANT)
  val chatRole: StateFlow<AiChatRole> = _chatRole.asStateFlow()

  private val _systemInstruction = MutableStateFlow(AiChatRole.VESPER_ASSISTANT.systemInstruction)
  val systemInstruction: StateFlow<String> = _systemInstruction.asStateFlow()

  private val _chatMessages = MutableStateFlow<List<AiChatBubble>>(emptyList())
  val chatMessages: StateFlow<List<AiChatBubble>> = _chatMessages.asStateFlow()

  private val _chatBusy = MutableStateFlow(false)
  val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

  private val _chatError = MutableStateFlow<String?>(null)
  val chatError: StateFlow<String?> = _chatError.asStateFlow()

  private var chatJob: Job? = null

  // --- 2. Voice Live Conversation (gemini-3.8-live) ---
  private val _liveVoice = MutableStateFlow(LiveVoiceOption.AOEDE)
  val liveVoice: StateFlow<LiveVoiceOption> = _liveVoice.asStateFlow()

  private val _liveSystemPrompt = MutableStateFlow(
    "Tu es Vesper Live. Réponds naturellement en français avec des phrases courtes et précises."
  )
  val liveSystemPrompt: StateFlow<String> = _liveSystemPrompt.asStateFlow()

  private val _liveConnected = MutableStateFlow(false)
  val liveConnected: StateFlow<Boolean> = _liveConnected.asStateFlow()

  private val _liveConnecting = MutableStateFlow(false)
  val liveConnecting: StateFlow<Boolean> = _liveConnecting.asStateFlow()

  private val _liveTranscripts = MutableStateFlow<List<LiveTranscriptLine>>(emptyList())
  val liveTranscripts: StateFlow<List<LiveTranscriptLine>> = _liveTranscripts.asStateFlow()

  private val _liveError = MutableStateFlow<String?>(null)
  val liveError: StateFlow<String?> = _liveError.asStateFlow()

  @OptIn(PublicPreviewAPI::class)
  private var activeLiveSession: LiveSession? = null

  // --- 3. Image Create & Edit (gemini-nano-banana-2.1) ---
  private val _imageInputBitmap = MutableStateFlow<Bitmap?>(null)
  val imageInputBitmap: StateFlow<Bitmap?> = _imageInputBitmap.asStateFlow()

  private val _imageAspect = MutableStateFlow(ImageAspectOption.SQUARE)
  val imageAspect: StateFlow<ImageAspectOption> = _imageAspect.asStateFlow()

  private val _imageState = MutableStateFlow<AiUiState<Pair<Bitmap, String>>>(AiUiState.Idle)
  val imageState: StateFlow<AiUiState<Pair<Bitmap, String>>> = _imageState.asStateFlow()

  // --- 4 & 7. Video Generation & Image Animation (gemini-omni-1.2-flash) ---
  private val _videoSourceBitmap = MutableStateFlow<Bitmap?>(null)
  val videoSourceBitmap: StateFlow<Bitmap?> = _videoSourceBitmap.asStateFlow()

  private val _videoAspect = MutableStateFlow(VideoAspectOption.PORTRAIT_9_16)
  val videoAspect: StateFlow<VideoAspectOption> = _videoAspect.asStateFlow()

  private val _videoState = MutableStateFlow<AiUiState<GeneratedVideoResult>>(AiUiState.Idle)
  val videoState: StateFlow<AiUiState<GeneratedVideoResult>> = _videoState.asStateFlow()

  // --- 5. Music Generation (lyria-3-clip-preview / lyria-3-pro-preview) ---
  private val _musicModel = MutableStateFlow(AiMusicModel.CLIP)
  val musicModel: StateFlow<AiMusicModel> = _musicModel.asStateFlow()

  private val _musicState = MutableStateFlow<AiUiState<GeneratedMusicTrack>>(AiUiState.Idle)
  val musicState: StateFlow<AiUiState<GeneratedMusicTrack>> = _musicState.asStateFlow()

  // --- 6. Audio Transcription (gemini-3.5-transcribe) ---
  private val _isRecordingAudio = MutableStateFlow(false)
  val isRecordingAudio: StateFlow<Boolean> = _isRecordingAudio.asStateFlow()

  private val _recordingSeconds = MutableStateFlow(0)
  val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

  private val _transcribeState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
  val transcribeState: StateFlow<AiUiState<String>> = _transcribeState.asStateFlow()

  private var recordingTimerJob: Job? = null

  // --- 8. Google Maps Grounding (gemini-4-hydrogen + googleMaps tool) ---
  private val _selectedCity = MutableStateFlow<MapCityPreset?>(DEFAULT_MAP_CITIES.first())
  val selectedCity: StateFlow<MapCityPreset?> = _selectedCity.asStateFlow()

  private val _customLocationCoords = MutableStateFlow<Pair<Double, Double>?>(null)
  val customLocationCoords: StateFlow<Pair<Double, Double>?> = _customLocationCoords.asStateFlow()

  private val _mapsState = MutableStateFlow<AiUiState<MapsGroundingResult>>(AiUiState.Idle)
  val mapsState: StateFlow<AiUiState<MapsGroundingResult>> = _mapsState.asStateFlow()

  fun selectModule(module: AiStudioModule) {
    _selectedModule.value = module
  }

  // Chatbot actions
  fun selectChatModel(model: AiChatModel) {
    _chatModel.value = model
  }

  fun selectChatRole(role: AiChatRole) {
    _chatRole.value = role
    _systemInstruction.value = role.systemInstruction
  }

  fun updateSystemInstruction(text: String) {
    _systemInstruction.value = text
  }

  fun clearChatHistory() {
    chatJob?.cancel()
    _chatBusy.value = false
    _chatError.value = null
    _chatMessages.value = emptyList()
  }

  fun sendChatMessage(rawPrompt: String) {
    val prompt = rawPrompt.trim()
    if (prompt.isEmpty() || _chatBusy.value) return

    val activeModel = _chatModel.value
    val activeInstruction = _systemInstruction.value
    val priorHistory = _chatMessages.value
    val userBubble = AiChatBubble(
      id = UUID.randomUUID().toString(),
      isUser = true,
      text = prompt,
    )
    val assistantId = UUID.randomUUID().toString()
    val placeholder = AiChatBubble(
      id = assistantId,
      isUser = false,
      text = "",
      modelLabel = activeModel.label,
      isStreaming = true,
    )

    _chatError.value = null
    _chatBusy.value = true
    _chatMessages.value = priorHistory + userBubble + placeholder

    chatJob?.cancel()
    chatJob = viewModelScope.launch {
      try {
        repository.streamChatReply(
          model = activeModel,
          systemInstruction = activeInstruction,
          history = priorHistory,
          userMessage = prompt,
        ).collect { accumulated ->
          _chatMessages.value = _chatMessages.value.map { item ->
            if (item.id == assistantId) {
              item.copy(text = accumulated, isStreaming = true)
            } else {
              item
            }
          }
        }
        _chatMessages.value = _chatMessages.value.map { item ->
          if (item.id == assistantId) item.copy(isStreaming = false) else item
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Chat timed out", e)
        _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantId && it.text.isBlank() }
          .map { if (it.id == assistantId) it.copy(isStreaming = false) else it }
        _chatError.value = "Délai dépassé après 60 secondes. Veuillez réessayer."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Chat failed", e)
        _chatMessages.value = _chatMessages.value.filterNot { it.id == assistantId && it.text.isBlank() }
          .map { if (it.id == assistantId) it.copy(isStreaming = false) else it }
        _chatError.value = e.localizedMessage ?: "Erreur lors de l'appel à ${activeModel.modelId}."
      } finally {
        _chatBusy.value = false
      }
    }
  }

  // Live API actions
  fun selectLiveVoice(voice: LiveVoiceOption) {
    _liveVoice.value = voice
  }

  fun updateLiveSystemPrompt(prompt: String) {
    _liveSystemPrompt.value = prompt
  }

  @SuppressLint("MissingPermission")
  @OptIn(PublicPreviewAPI::class)
  fun startLiveConversation() {
    if (_liveConnecting.value || _liveConnected.value) return
    _liveError.value = null
    _liveConnecting.value = true

    viewModelScope.launch {
      try {
        val model = repository.createLiveVoiceModel(
          voice = _liveVoice.value,
          systemInstruction = _liveSystemPrompt.value,
        )
        val session = model.connect()
        activeLiveSession = session
        _liveConnected.value = true
        _liveConnecting.value = false

        val config = liveAudioConversationConfig {
          enableInterruptions = true
          transcriptHandler = { inputTranscript, outputTranscript ->
            val inText = inputTranscript?.text?.trim().orEmpty()
            val outText = outputTranscript?.text?.trim().orEmpty()
            if (inText.isNotBlank()) {
              appendLiveTranscript(speaker = "Vous", text = inText, isUser = true)
            }
            if (outText.isNotBlank()) {
              appendLiveTranscript(speaker = "Gemini Live", text = outText, isUser = false)
            }
          }
          goAwayHandler = { _ ->
            _liveError.value = "La session vocale Live arrive à expiration."
          }
        }
        session.startAudioConversation(config)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Live API conversation failed", e)
        _liveError.value = e.localizedMessage ?: "Connexion vocale Live impossible."
        stopLiveConversation()
      } finally {
        _liveConnecting.value = false
      }
    }
  }

  fun sendLiveTextMessage(text: String) {
    val clean = text.trim()
    if (clean.isBlank()) return
    @OptIn(PublicPreviewAPI::class)
    val session = activeLiveSession ?: return
    viewModelScope.launch {
      try {
        appendLiveTranscript(speaker = "Vous (texte)", text = clean, isUser = true)
        @OptIn(PublicPreviewAPI::class)
        session.send(clean)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed sending live text", e)
        _liveError.value = e.localizedMessage ?: "Impossible d'envoyer le message au canal Live."
      }
    }
  }

  @OptIn(PublicPreviewAPI::class)
  fun stopLiveConversation() {
    val session = activeLiveSession
    activeLiveSession = null
    _liveConnected.value = false
    _liveConnecting.value = false
    if (session != null) {
      viewModelScope.launch {
        try {
          session.stopAudioConversation()
        } catch (_: Exception) {
        }
        try {
          session.close()
        } catch (_: Exception) {
        }
      }
    }
  }

  private fun appendLiveTranscript(speaker: String, text: String, isUser: Boolean) {
    val current = _liveTranscripts.value
    val last = current.lastOrNull()
    _liveTranscripts.value = if (last != null && last.isUser == isUser && last.speaker == speaker) {
      current.dropLast(1) + last.copy(text = "${last.text} $text".trim())
    } else {
      current + LiveTranscriptLine(
        id = UUID.randomUUID().toString(),
        speaker = speaker,
        text = text,
        isUser = isUser,
      )
    }
  }

  // Image Studio actions
  fun selectImageAspect(option: ImageAspectOption) {
    _imageAspect.value = option
  }

  fun loadImageInputFromUri(uri: Uri) {
    viewModelScope.launch {
      val bitmap = decodeBitmapFromUri(uri)
      if (bitmap != null) {
        _imageInputBitmap.value = bitmap
      } else {
        _imageState.value = AiUiState.Error("Impossible de charger l'image sélectionnée.")
      }
    }
  }

  fun clearImageInput() {
    _imageInputBitmap.value = null
  }

  fun useGeneratedImageForEdit(bitmap: Bitmap) {
    _imageInputBitmap.value = bitmap
  }

  fun sendImageToVideoAnimator(bitmap: Bitmap) {
    _videoSourceBitmap.value = bitmap
    _selectedModule.value = AiStudioModule.VIDEO
  }

  fun generateOrEditImage(prompt: String) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    val input = _imageInputBitmap.value
    val aspect = _imageAspect.value

    viewModelScope.launch {
      _imageState.value = AiUiState.Loading(
        if (input != null) "Édition de l'image avec gemini-nano-banana-2.1..."
        else "Création de l'image avec gemini-nano-banana-2.1..."
      )
      repository.generateOrEditImage(clean, input, aspect)
        .onSuccess { result ->
          _imageState.value = AiUiState.Success(result)
        }
        .onFailure { err ->
          _imageState.value = AiUiState.Error(
            err.localizedMessage ?: "Échec de génération d'image."
          )
        }
    }
  }

  // Video Studio actions
  fun selectVideoAspect(option: VideoAspectOption) {
    _videoAspect.value = option
  }

  fun loadVideoSourceImageFromUri(uri: Uri) {
    viewModelScope.launch {
      val bitmap = decodeBitmapFromUri(uri)
      if (bitmap != null) {
        _videoSourceBitmap.value = bitmap
      } else {
        _videoState.value = AiUiState.Error("Impossible de charger la photo sélectionnée.")
      }
    }
  }

  fun clearVideoSourceBitmap() {
    _videoSourceBitmap.value = null
  }

  fun generateVideo(prompt: String) {
    val clean = prompt.trim()
    val source = _videoSourceBitmap.value
    if (clean.isEmpty() && source == null) return
    val effectivePrompt = clean.ifBlank { "Anime subtilement cette scène avec un mouvement cinématique fluide" }
    val aspect = _videoAspect.value

    viewModelScope.launch {
      _videoState.value = AiUiState.Loading(
        if (source != null) "Animation de votre photo (${aspect.ratioLabel}) via gemini-omni-1.2-flash..."
        else "Génération vidéo (${aspect.ratioLabel}) via gemini-omni-1.2-flash..."
      )
      repository.generateVideo(effectivePrompt, source, aspect)
        .onSuccess { res ->
          _videoState.value = AiUiState.Success(res)
        }
        .onFailure { err ->
          _videoState.value = AiUiState.Error(
            err.localizedMessage ?: "Échec de génération vidéo."
          )
        }
    }
  }

  // Music Studio actions
  fun selectMusicModel(model: AiMusicModel) {
    _musicModel.value = model
  }

  fun generateMusic(prompt: String) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    val model = _musicModel.value
    viewModelScope.launch {
      _musicState.value = AiUiState.Loading("Composition musicale avec ${model.modelId}...")
      repository.generateMusic(clean, model)
        .onSuccess { track ->
          _musicState.value = AiUiState.Success(track)
        }
        .onFailure { err ->
          _musicState.value = AiUiState.Error(
            err.localizedMessage ?: "Échec de génération musicale."
          )
        }
    }
  }

  // Audio Transcription actions
  fun startAudioRecording() {
    if (_isRecordingAudio.value) return
    recorderHelper.startRecording()
      .onSuccess {
        _isRecordingAudio.value = true
        _recordingSeconds.value = 0
        _transcribeState.value = AiUiState.Idle
        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
          while (_isRecordingAudio.value) {
            delay(1000L)
            _recordingSeconds.value += 1
          }
        }
      }
      .onFailure { err ->
        _transcribeState.value = AiUiState.Error(
          err.localizedMessage ?: "Impossible d'accéder au microphone."
        )
      }
  }

  fun stopRecordingAndTranscribe() {
    recordingTimerJob?.cancel()
    _isRecordingAudio.value = false
    val recorded = recorderHelper.stopRecording()
    if (recorded == null) {
      _transcribeState.value = AiUiState.Error("Enregistrement trop court ou invalide.")
      return
    }
    transcribeFile(recorded, "audio/mp4")
  }

  fun transcribeAudioUri(uri: Uri) {
    viewModelScope.launch {
      _transcribeState.value = AiUiState.Loading("Lecture du fichier audio...")
      try {
        val (bytes, mime) = withContext(Dispatchers.IO) {
          val detectedMime = appContext.contentResolver.getType(uri) ?: "audio/mpeg"
          val raw = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Impossible de lire le fichier audio.")
          raw to detectedMime
        }
        streamTranscriptionBytes(bytes, mime)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Audio URI read failed", e)
        _transcribeState.value = AiUiState.Error(e.localizedMessage ?: "Lecture audio impossible.")
      }
    }
  }

  private fun transcribeFile(file: File, mimeType: String) {
    viewModelScope.launch {
      _transcribeState.value = AiUiState.Loading("Transcription avec gemini-3.5-transcribe...")
      try {
        val bytes = withContext(Dispatchers.IO) { file.readBytes() }
        streamTranscriptionBytes(bytes, mimeType)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Transcription file failed", e)
        _transcribeState.value = AiUiState.Error(e.localizedMessage ?: "Transcription impossible.")
      }
    }
  }

  private suspend fun streamTranscriptionBytes(bytes: ByteArray, mimeType: String) {
    _transcribeState.value = AiUiState.Loading("Transcription en cours (gemini-3.5-transcribe)...")
    var latest = ""
    try {
      repository.transcribeAudio(bytes, mimeType).collect { partial ->
        latest = partial
        _transcribeState.value = AiUiState.Streaming(partial)
      }
      _transcribeState.value = AiUiState.Success(latest)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Transcription timed out", e)
      _transcribeState.value = AiUiState.Error("Transcription expirée après 60 secondes.")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Transcription failed", e)
      _transcribeState.value = AiUiState.Error(e.localizedMessage ?: "Échec de transcription audio.")
    }
  }

  // Google Maps Grounding actions
  fun selectMapCity(city: MapCityPreset) {
    _selectedCity.value = city
    _customLocationCoords.value = null
  }

  fun setGpsCoordinates(lat: Double, lng: Double) {
    _selectedCity.value = null
    _customLocationCoords.value = lat to lng
  }

  fun searchMapsGrounding(query: String) {
    val clean = query.trim()
    if (clean.isEmpty()) return
    val coords = _customLocationCoords.value ?: _selectedCity.value?.let { it.latitude to it.longitude }

    viewModelScope.launch {
      _mapsState.value = AiUiState.Loading("Recherche Google Maps via gemini-4-hydrogen...")
      repository.askWithGoogleMaps(
        query = clean,
        latitude = coords?.first,
        longitude = coords?.second,
      ).onSuccess { result ->
        _mapsState.value = AiUiState.Success(result)
      }.onFailure { err ->
        _mapsState.value = AiUiState.Error(
          err.localizedMessage ?: "Recherche Google Maps impossible."
        )
      }
    }
  }

  private suspend fun decodeBitmapFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    try {
      appContext.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed decoding bitmap from uri", e)
      null
    }
  }

  @OptIn(PublicPreviewAPI::class)
  override fun onCleared() {
    super.onCleared()
    recordingTimerJob?.cancel()
    recorderHelper.stopAndDiscard()
    val session = activeLiveSession
    activeLiveSession = null
    if (session != null) {
      try {
        session.stopAudioConversation()
      } catch (_: Exception) {
      }
    }
  }

  companion object {
    private const val TAG = "AiStudioVM"

    fun provideFactory(appContext: Context): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        AiStudioViewModel(
          appContext = appContext.applicationContext,
          repository = AiStudioRepository(appContext.applicationContext),
        )
      }
    }
  }
}
