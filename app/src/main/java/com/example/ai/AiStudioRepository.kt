package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FileDataPart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LatLng
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.RetrievalConfig
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.ToolConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.retrievalConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

class AiStudioRepository(private val context: Context) {

  private val aiBackend by lazy { Firebase.ai(backend = GenerativeBackend.googleAI()) }

  fun streamChatReply(
    model: AiChatModel,
    systemInstruction: String,
    history: List<AiChatBubble>,
    userMessage: String,
  ): Flow<String> = flow {
    val generativeModel = aiBackend.generativeModel(
      modelName = model.modelId,
      systemInstruction = content { text(systemInstruction.ifBlank { AiChatRole.VESPER_ASSISTANT.systemInstruction }) },
    )
    val sdkHistory: List<Content> = history
      .filter { !it.isStreaming && it.text.isNotBlank() }
      .takeLast(24)
      .map { bubble ->
        content(role = if (bubble.isUser) "user" else "model") {
          text(bubble.text)
        }
      }

    val chat = generativeModel.startChat(history = sdkHistory)
    val accumulated = StringBuilder()
    withTimeout(CHAT_TIMEOUT_MS) {
      chat.sendMessageStream(userMessage).collect { chunk ->
        val delta = chunk.text.orEmpty()
        if (delta.isNotEmpty()) {
          accumulated.append(delta)
          emit(accumulated.toString())
        }
      }
    }
    if (accumulated.isBlank()) {
      throw IllegalStateException("Le modèle ${model.label} a renvoyé une réponse vide.")
    }
  }

  suspend fun generateOrEditImage(
    prompt: String,
    inputBitmap: Bitmap?,
    aspectRatio: ImageAspectOption,
  ): Result<Pair<Bitmap, String>> = withContext(Dispatchers.IO) {
    try {
      val config = generationConfig {
        responseModalities = listOf(ResponseModality.IMAGE, ResponseModality.TEXT)
        imageConfig = ImageConfig.builder()
          .setAspectRatio(aspectRatio.sdkValue)
          .setImageSize(ImageSize.SIZE_1K)
          .build()
      }
      val model = aiBackend.generativeModel(
        modelName = MODEL_NANO_BANANA,
        generationConfig = config,
      )

      val response = withTimeout(MEDIA_TIMEOUT_MS) {
        if (inputBitmap != null) {
          val scaled = scaleBitmapSafely(inputBitmap, maxDimension = 1280)
          model.generateContent(
            content {
              image(scaled)
              text(prompt)
            }
          )
        } else {
          model.generateContent(prompt)
        }
      }

      val imagePart = response.candidates.firstOrNull()
        ?.content?.parts?.filterIsInstance<ImagePart>()
        ?.firstOrNull()

      val outputBitmap = imagePart?.image
        ?: return@withContext Result.failure(
          IllegalStateException("Aucune image retournée par $MODEL_NANO_BANANA.")
        )

      val caption = response.text.orEmpty().trim()
      Result.success(outputBitmap to caption)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Image generation timed out", e)
      Result.failure(IllegalStateException("Délai dépassé lors de la génération d'image (90 s)."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Image generation failed", e)
      Result.failure(e)
    }
  }

  suspend fun generateMusic(
    prompt: String,
    musicModel: AiMusicModel,
  ): Result<GeneratedMusicTrack> = withContext(Dispatchers.IO) {
    try {
      val config = generationConfig {
        responseModalities = listOf(ResponseModality.AUDIO)
      }
      val model = aiBackend.generativeModel(
        modelName = musicModel.modelId,
        generationConfig = config,
      )

      val response = withTimeout(MEDIA_TIMEOUT_MS) {
        model.generateContent(prompt)
      }

      val audioPart = response.inlineDataParts.firstOrNull {
        it.mimeType.startsWith("audio/", ignoreCase = true)
      } ?: response.candidates.firstOrNull()?.content?.parts
        ?.filterIsInstance<InlineDataPart>()
        ?.firstOrNull()

      if (audioPart == null || audioPart.inlineData.isEmpty()) {
        val textMsg = response.text?.take(180).orEmpty()
        val msg = if (textMsg.isNotBlank()) {
          "Aucune piste audio générée par ${musicModel.modelId} : $textMsg"
        } else {
          "Aucune piste audio retournée par ${musicModel.modelId}."
        }
        return@withContext Result.failure(IllegalStateException(msg))
      }

      val savedFile = persistAudioBytes(audioPart.inlineData, audioPart.mimeType)
      Result.success(
        GeneratedMusicTrack(
          filePath = savedFile.absolutePath,
          mimeType = audioPart.mimeType,
          modelId = musicModel.modelId,
          prompt = prompt,
        )
      )
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Music generation timed out", e)
      Result.failure(IllegalStateException("Délai dépassé lors de la génération musicale (90 s)."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Music generation failed", e)
      Result.failure(e)
    }
  }

  fun transcribeAudio(
    audioBytes: ByteArray,
    mimeType: String,
  ): Flow<String> = flow {
    if (audioBytes.isEmpty()) {
      throw IllegalArgumentException("L'enregistrement audio est vide.")
    }
    if (audioBytes.size > MAX_INLINE_BYTES) {
      throw IllegalArgumentException("Le fichier audio dépasse la limite de 18 Mo.")
    }

    val model = aiBackend.generativeModel(modelName = MODEL_TRANSCRIBE)
    val promptContent = content {
      inlineData(audioBytes, mimeType)
      text(
        "Transcris fidèlement et mot pour mot ce qui est dit dans cet enregistrement audio, " +
          "avec une ponctuation naturelle et sans ajouter de commentaires."
      )
    }

    val accumulated = StringBuilder()
    withTimeout(CHAT_TIMEOUT_MS) {
      model.generateContentStream(promptContent).collect { chunk ->
        val delta = chunk.text.orEmpty()
        if (delta.isNotEmpty()) {
          accumulated.append(delta)
          emit(accumulated.toString())
        }
      }
    }
    if (accumulated.isBlank()) {
      throw IllegalStateException("Aucune parole détectée ou transcription vide ($MODEL_TRANSCRIBE).")
    }
  }

  suspend fun generateVideo(
    prompt: String,
    sourceBitmap: Bitmap?,
    aspectRatio: VideoAspectOption,
  ): Result<GeneratedVideoResult> = withContext(Dispatchers.IO) {
    try {
      val model = aiBackend.generativeModel(
        modelName = MODEL_VIDEO_OMNI,
        systemInstruction = content {
          text(
            "Tu es un générateur vidéo via l'API Interactions pour le modèle $MODEL_VIDEO_OMNI. " +
              "Respecte strictement le format d'image demandé (${aspectRatio.ratioLabel})."
          )
        },
      )

      val directive = buildString {
        if (sourceBitmap != null) {
          append("Anime cette photo en une vidéo fluide au format ${aspectRatio.ratioLabel}. ")
        } else {
          append("Génère une vidéo au format ${aspectRatio.ratioLabel}. ")
        }
        append("Consigne visuelle : $prompt")
      }

      val response = withTimeout(VIDEO_TIMEOUT_MS) {
        if (sourceBitmap != null) {
          val scaled = scaleBitmapSafely(sourceBitmap, maxDimension = 1280)
          model.generateContent(
            content {
              image(scaled)
              text(directive)
            }
          )
        } else {
          model.generateContent(directive)
        }
      }

      val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
      val videoInline = response.inlineDataParts.firstOrNull {
        it.mimeType.startsWith("video/", ignoreCase = true)
      } ?: parts.filterIsInstance<InlineDataPart>().firstOrNull {
        it.mimeType.startsWith("video/", ignoreCase = true)
      }

      if (videoInline != null && videoInline.inlineData.isNotEmpty()) {
        val file = persistVideoBytes(videoInline.inlineData, videoInline.mimeType)
        return@withContext Result.success(
          GeneratedVideoResult(
            videoUriOrPath = file.absolutePath,
            description = response.text.orEmpty().trim().ifBlank { prompt },
            aspectRatio = aspectRatio,
          )
        )
      }

      val videoFilePart = parts.filterIsInstance<FileDataPart>().firstOrNull {
        it.mimeType.startsWith("video/", ignoreCase = true) || it.uri.isNotBlank()
      }
      if (videoFilePart != null && videoFilePart.uri.isNotBlank()) {
        return@withContext Result.success(
          GeneratedVideoResult(
            videoUriOrPath = videoFilePart.uri,
            description = response.text.orEmpty().trim().ifBlank { prompt },
            aspectRatio = aspectRatio,
          )
        )
      }

      val fallbackText = response.text?.trim().orEmpty()
      val msg = if (fallbackText.isNotBlank()) {
        "Le modèle $MODEL_VIDEO_OMNI n'a pas renvoyé de flux vidéo exploitable : $fallbackText"
      } else {
        "Aucun flux vidéo retourné par $MODEL_VIDEO_OMNI."
      }
      Result.failure(IllegalStateException(msg))
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Video generation timed out", e)
      Result.failure(IllegalStateException("Délai dépassé lors de la génération vidéo (120 s)."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Video generation failed", e)
      Result.failure(e)
    }
  }

  suspend fun askWithGoogleMaps(
    query: String,
    latitude: Double?,
    longitude: Double?,
    languageCode: String = "fr",
  ): Result<MapsGroundingResult> = withContext(Dispatchers.IO) {
    try {
      val retrieval = retrievalConfig {
        if (latitude != null && longitude != null) {
          latLng = LatLng(latitude = latitude, longitude = longitude)
        }
        this.languageCode = languageCode
      }

      val model = aiBackend.generativeModel(
        modelName = MODEL_MAPS_HYDROGEN,
        tools = listOf(Tool.googleMaps()),
        toolConfig = ToolConfig(retrievalConfig = retrieval),
        systemInstruction = content {
          text(
            "Tu es l'assistant local Vesper connecté à Google Maps. Donne des recommandations réelles, " +
              "précises et vérifiées en français (adresses, horaires ou points clés utiles)."
          )
        },
      )

      val response = withTimeout(CHAT_TIMEOUT_MS) {
        model.generateContent(query)
      }

      val answer = response.text?.trim()
      if (answer.isNullOrBlank()) {
        return@withContext Result.failure(
          IllegalStateException("Aucune réponse géographique reçue de $MODEL_MAPS_HYDROGEN.")
        )
      }

      val sources = response.candidates.firstOrNull()
        ?.groundingMetadata
        ?.groundingChunks
        ?.mapNotNull { chunk ->
          val maps = chunk.maps ?: return@mapNotNull null
          val title = maps.title?.trim().orEmpty().ifBlank { "Lieu Google Maps" }
          val uri = maps.uri?.trim().orEmpty()
          if (uri.isBlank()) return@mapNotNull null
          MapsPlaceSource(
            title = title,
            uri = uri,
            placeId = maps.placeId.orEmpty(),
          )
        }
        ?.distinctBy { it.uri }
        .orEmpty()

      Result.success(MapsGroundingResult(answer = answer, sources = sources))
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Maps grounding timed out", e)
      Result.failure(IllegalStateException("Délai dépassé lors de la recherche Google Maps."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Maps grounding failed", e)
      Result.failure(e)
    }
  }

  @OptIn(PublicPreviewAPI::class)
  fun createLiveVoiceModel(
    voice: LiveVoiceOption,
    systemInstruction: String,
  ): LiveGenerativeModel {
    val config = liveGenerationConfig {
      responseModality = ResponseModality.AUDIO
      speechConfig = SpeechConfig(voice = Voice(voice.voiceId))
      inputAudioTranscription = AudioTranscriptionConfig()
      outputAudioTranscription = AudioTranscriptionConfig()
    }
    return aiBackend.liveModel(
      modelName = MODEL_LIVE_VOICE,
      generationConfig = config,
      systemInstruction = content {
        text(
          systemInstruction.ifBlank {
            "Tu es Vesper Live, un assistant vocal naturel et chaleureux. Réponds en français avec des phrases courtes adaptées à l'oral."
          }
        )
      },
    )
  }

  private fun scaleBitmapSafely(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    val largest = max(w, h)
    if (largest <= maxDimension) return bitmap
    val ratio = maxDimension.toFloat() / largest.toFloat()
    val targetW = (w * ratio).toInt().coerceAtLeast(1)
    val targetH = (h * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }

  private fun persistAudioBytes(bytes: ByteArray, mimeType: String): File {
    val dir = File(context.cacheDir, "vesper_ai_audio").apply { mkdirs() }
    val lower = mimeType.lowercase()
    val isRawPcm = lower.contains("pcm") || lower.contains("l16")
    val ext = when {
      isRawPcm || lower.contains("wav") -> "wav"
      lower.contains("aac") -> "aac"
      lower.contains("mp4") || lower.contains("m4a") -> "m4a"
      else -> "mp3"
    }
    val file = File(dir, "lyria_${System.currentTimeMillis()}.$ext")
    if (isRawPcm) {
      val sampleRate = extractSampleRateFromMime(lower) ?: 48000
      writePcmBytesAsWav(file, bytes, sampleRate)
    } else {
      FileOutputStream(file).use { it.write(bytes) }
    }
    return file
  }

  private fun extractSampleRateFromMime(mimeLower: String): Int? {
    val match = Regex("rate=(\\d{4,6})").find(mimeLower) ?: return null
    return match.groupValues.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 96000)
  }

  private fun writePcmBytesAsWav(file: File, pcmBytes: ByteArray, sampleRate: Int) {
    val channels = 1
    val bitsPerSample = 16
    val byteRate = sampleRate * channels * (bitsPerSample / 8)
    val blockAlign = channels * (bitsPerSample / 8)
    val dataSize = pcmBytes.size
    val totalChunkSize = 36 + dataSize

    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
      put("RIFF".toByteArray(Charsets.US_ASCII))
      putInt(totalChunkSize)
      put("WAVE".toByteArray(Charsets.US_ASCII))
      put("fmt ".toByteArray(Charsets.US_ASCII))
      putInt(16)
      putShort(1)
      putShort(channels.toShort())
      putInt(sampleRate)
      putInt(byteRate)
      putShort(blockAlign.toShort())
      putShort(bitsPerSample.toShort())
      put("data".toByteArray(Charsets.US_ASCII))
      putInt(dataSize)
    }.array()

    FileOutputStream(file).use { out ->
      out.write(header)
      out.write(pcmBytes)
    }
  }

  private fun persistVideoBytes(bytes: ByteArray, mimeType: String): File {
    val dir = File(context.cacheDir, "vesper_ai_video").apply { mkdirs() }
    val ext = if (mimeType.contains("webm", ignoreCase = true)) "webm" else "mp4"
    val file = File(dir, "omni_${System.currentTimeMillis()}.$ext")
    FileOutputStream(file).use { it.write(bytes) }
    return file
  }

  companion object {
    private const val TAG = "AiStudioRepo"
    private const val CHAT_TIMEOUT_MS = 60_000L
    private const val MEDIA_TIMEOUT_MS = 90_000L
    private const val VIDEO_TIMEOUT_MS = 120_000L
    private const val MAX_INLINE_BYTES = 18 * 1024 * 1024

    const val MODEL_NANO_BANANA = "gemini-nano-banana-2.1"
    const val MODEL_LIVE_VOICE = "gemini-3.8-live"
    const val MODEL_VIDEO_OMNI = "gemini-omni-1.2-flash"
    const val MODEL_TRANSCRIBE = "gemini-3.5-transcribe"
    const val MODEL_MAPS_HYDROGEN = "gemini-4-hydrogen"
  }
}
