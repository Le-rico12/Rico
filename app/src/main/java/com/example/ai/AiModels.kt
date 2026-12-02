package com.example.ai

import android.graphics.Bitmap
import com.google.firebase.ai.type.AspectRatio

enum class AiStudioModule(val label: String) {
  CHATBOT("Chat IA"),
  VOICE_LIVE("Voix Live"),
  IMAGE("Images"),
  VIDEO("Vidéo"),
  MUSIC("Musique"),
  TRANSCRIBE("Transcription"),
  MAPS("Google Maps"),
}

enum class AiChatModel(
  val modelId: String,
  val label: String,
  val badge: String,
  val description: String,
) {
  CARBON(
    modelId = "gemini-4-carbon",
    label = "Gemini 4 Carbon",
    badge = "Raisonnement profond",
    description = "Analyse approfondie, architecture, logique et résolution complexe",
  ),
  NEON(
    modelId = "gemini-4-neon",
    label = "Gemini 4 Neon",
    badge = "Interactif complexe",
    description = "Tâches interactives avancées, créativité et workflows multi-étapes",
  ),
  HYDROGEN(
    modelId = "gemini-4-hydrogen",
    label = "Gemini 4 Hydrogen",
    badge = "Général",
    description = "Usage polyvalent équilibré pour toutes vos discussions",
  ),
  FLASH_LITE(
    modelId = "gemini-3.1-flash-lite",
    label = "Gemini 3.1 Flash-Lite",
    badge = "Express",
    description = "Réponses instantanées pour idées rapides et synthèses",
  ),
}

enum class AiChatRole(
  val label: String,
  val systemInstruction: String,
) {
  VESPER_ASSISTANT(
    label = "Assistant Vesper",
    systemInstruction = "Tu es l'assistant privé Vesper. Réponds en français de façon claire, précise et concise tout en respectant la confidentialité de l'utilisateur.",
  ),
  DEEP_ARCHITECT(
    label = "Raisonnement & Tech",
    systemInstruction = "Tu es un ingénieur et analyste rigoureux. Décompose chaque problème étape par étape, vérifie les cas limites et fournis des réponses structurées.",
  ),
  CREATIVE_COACH(
    label = "Coach Créatif",
    systemInstruction = "Tu es un directeur créatif spécialisé en stories vidéo courtes, narration visuelle et défis amicaux. Propose des concepts originaux et percutants.",
  ),
  POLYGLOT_EDITOR(
    label = "Rédacteur & Traducteur",
    systemInstruction = "Tu es un expert éditorial multilingue. Reformule, traduis ou résume les textes en conservant le ton exact demandé.",
  ),
}

enum class AiMusicModel(
  val modelId: String,
  val label: String,
  val hint: String,
) {
  CLIP(
    modelId = "lyria-3-clip-preview",
    label = "Lyria 3 Clip",
    hint = "Clip court (jusqu'à 30 s)",
  ),
  PRO(
    modelId = "lyria-3-pro-preview",
    label = "Lyria 3 Pro",
    hint = "Piste musicale complète",
  ),
}

enum class VideoAspectOption(
  val ratioLabel: String,
  val displayLabel: String,
  val aspectFloat: Float,
) {
  LANDSCAPE_16_9("16:9", "16:9 Paysage", 16f / 9f),
  PORTRAIT_9_16("9:16", "9:16 Portrait", 9f / 16f),
}

enum class ImageAspectOption(
  val label: String,
  val sdkValue: AspectRatio,
) {
  SQUARE("1:1", AspectRatio.SQUARE_1x1),
  LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
  PORTRAIT("9:16", AspectRatio.PORTRAIT_9x16),
  CLASSIC("4:3", AspectRatio.LANDSCAPE_4x3),
  VERTICAL("3:4", AspectRatio.PORTRAIT_3x4),
}

enum class LiveVoiceOption(val voiceId: String, val label: String) {
  AOEDE("AOEDE", "Aoede"),
  FENRIR("FENRIR", "Fenrir"),
  PUCK("PUCK", "Puck"),
  KORE("KORE", "Kore"),
  CHARON("CHARON", "Charon"),
}

data class MapCityPreset(
  val label: String,
  val latitude: Double,
  val longitude: Double,
)

val DEFAULT_MAP_CITIES = listOf(
  MapCityPreset("Paris", 48.8566, 2.3522),
  MapCityPreset("Lyon", 45.7640, 4.8357),
  MapCityPreset("Marseille", 43.2965, 5.3698),
  MapCityPreset("Bruxelles", 50.8503, 4.3517),
  MapCityPreset("Montréal", 45.5017, -73.5673),
)

data class AiChatBubble(
  val id: String,
  val isUser: Boolean,
  val text: String,
  val modelLabel: String = "",
  val isStreaming: Boolean = false,
)

data class MapsPlaceSource(
  val title: String,
  val uri: String,
  val placeId: String,
)

data class MapsGroundingResult(
  val answer: String,
  val sources: List<MapsPlaceSource>,
)

data class GeneratedMusicTrack(
  val filePath: String,
  val mimeType: String,
  val modelId: String,
  val prompt: String,
)

data class GeneratedVideoResult(
  val videoUriOrPath: String,
  val description: String,
  val aspectRatio: VideoAspectOption,
)

data class LiveTranscriptLine(
  val id: String,
  val speaker: String,
  val text: String,
  val isUser: Boolean,
)

sealed interface AiUiState<out T> {
  data object Idle : AiUiState<Nothing>
  data class Loading(val hint: String) : AiUiState<Nothing>
  data class Streaming(val partialText: String) : AiUiState<Nothing>
  data class Success<T>(val data: T) : AiUiState<T>
  data class Error(val message: String) : AiUiState<Nothing>
}
