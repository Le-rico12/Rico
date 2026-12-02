package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DarkModePreset(val labelFr: String, val subtitleFr: String) {
  LIGHT("Blanc Pur", "Interface claire, lumineuse et épurée"),
  OBSIDIAN("Obsidienne", "Noir velours & profondeur ardoise"),
  AMOLED("AMOLED Pur", "Noir absolu pour écrans OLED"),
  MIDNIGHT_EMERALD("Émeraude Nuit", "Reflets sombres forêt cryptée");

  companion object {
    fun safeValueOf(raw: String?): DarkModePreset =
      entries.firstOrNull { it.name == raw } ?: LIGHT
  }
}

enum class AccentPreset(val labelFr: String) {
  EMERALD("Émeraude"),
  CYAN("Cyan"),
  AMBER("Ambre"),
  VIOLET("Violet");

  companion object {
    fun safeValueOf(raw: String?): AccentPreset =
      entries.firstOrNull { it.name == raw } ?: EMERALD
  }
}

@Keep
@IgnoreExtraProperties
data class PrivateUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String = "",
  val phoneNumber: String = "",
  val email: String = "",
  val publicKey: String = "",
  val keyFingerprint: String = "",
  val e2eeDefault: Boolean = true,
  val darkModePreset: String = DarkModePreset.LIGHT.name,
  val accentPreset: String = AccentPreset.EMERALD.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String = "",
  val maskedPhone: String = "",
  val phoneHash: String = "",
  val publicKey: String = "",
  val keyFingerprint: String = "",
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PhoneIndexEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val publicKey: String = "",
  val keyFingerprint: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
  @DocumentId val id: String = "",
  val contactUid: String = "",
  val displayName: String = "",
  val photoUrl: String = "",
  val maskedPhone: String = "",
  val publicKey: String = "",
  val keyFingerprint: String = "",
  val verifiedKey: Boolean = false,
  val avatarColorIndex: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val participantNames: Map<String, String> = emptyMap(),
  val lastMessagePreview: String = "",
  val lastMessageCiphertext: String = "",
  val lastMessageIv: String = "",
  val lastMessageEncrypted: Boolean = false,
  val lastSenderId: String = "",
  val e2eeEnabled: Boolean = true,
  val ephemeralHours: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun peerUid(currentUid: String): String =
    participantUids.firstOrNull { it != currentUid } ?: currentUid

  fun isSelfChat(currentUid: String): Boolean =
    participantUids.size == 1 && participantUids.firstOrNull() == currentUid

  fun displayTitle(currentUid: String): String {
    if (isSelfChat(currentUid)) return "Notes chiffrées"
    val peer = peerUid(currentUid)
    return participantNames[peer]?.takeIf { it.isNotBlank() } ?: "Ami Vesper"
  }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val chatId: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val participantUids: List<String> = emptyList(),
  val content: String = "",
  val iv: String = "",
  val keyFingerprint: String = "",
  val encrypted: Boolean = true,
  val ephemeralHours: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class DecryptedMessage(
  val raw: ChatMessage,
  val displayText: String,
  val decryptionFailed: Boolean = false,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

enum class VideoFilterPreset(val labelFr: String) {
  NATURAL("Naturel"),
  CINEMA("Cinéma"),
  BW("N&B"),
  RETRO("Rétro"),
  NEON("Néon"),
  COOL("Polair");

  companion object {
    fun safeValueOf(raw: String?): VideoFilterPreset =
      entries.firstOrNull { it.name == raw } ?: NATURAL
  }
}

enum class VideoEffectPreset(val labelFr: String) {
  NONE("Aucun"),
  VIGNETTE("Vignette"),
  ZOOM("Zoom Doux"),
  PULSE("Pulsation"),
  MIRROR("Miroir");

  companion object {
    fun safeValueOf(raw: String?): VideoEffectPreset =
      entries.firstOrNull { it.name == raw } ?: NONE
  }
}

enum class ArMaskPreset(val labelFr: String, val badge: String) {
  NONE("Sans masque", "✨"),
  CYBER_GLASSES("Lunettes Cyber", "🕶️"),
  NEON_HALO("Halo Néon", "⭕"),
  STUDIO_FRAME("Cadre Studio", "🎬"),
  STAR_RAIN("Pluie d'Étoiles", "🌟"),
  PIXEL_EARS("Oreilles Pixel", "👾");

  companion object {
    fun safeValueOf(raw: String?): ArMaskPreset =
      entries.firstOrNull { it.name == raw } ?: NONE
  }
}

enum class RoyaltyFreeSound(
  val titleFr: String,
  val styleFr: String,
  val bpm: Int,
  val rootHz: Double,
  val chordOffsets: List<Double>,
) {
  NONE("Son original", "Sans musique ajoutée", 0, 0.0, emptyList()),
  AUBE_EMERAUDE("Aube Émeraude", "Lo-Fi Doux • Libre", 90, 261.63, listOf(1.0, 1.25, 1.5, 1.875)),
  PULSATION("Pulsation Urbaine", "Beat Électro • Libre", 118, 220.0, listOf(1.0, 1.2, 1.5, 1.78)),
  HORIZON("Horizon Solaire", "Synthwave • Libre", 105, 293.66, listOf(1.0, 1.25, 1.5, 2.0)),
  PLUIE_NOCTURNE("Pluie Nocturne", "Piano Minimal • Libre", 76, 246.94, listOf(1.0, 1.189, 1.498, 1.782)),
  ELAN("Élan Sportif", "Groove Défi • Libre", 126, 329.63, listOf(1.0, 1.25, 1.5, 1.667));

  companion object {
    fun safeValueOf(raw: String?): RoyaltyFreeSound =
      entries.firstOrNull { it.name == raw } ?: NONE
  }
}

enum class StoryFeedSortMode(val labelFr: String, val subtitleFr: String) {
  CHRONOLOGICAL("Chronologique", "Ordre d'arrivée réel sans algorithme"),
  LOCAL_AFFINITY("Pour vous (local)", "Tri 100% sur l'appareil • 0 suivi serveur"),
}

data class TimedSubtitle(
  val startSec: Float,
  val endSec: Float,
  val text: String,
) {
  fun encode(): String = String.format(java.util.Locale.US, "%.1f-%.1f|%s", startSec, endSec, text.trim())

  companion object {
    fun decode(raw: String): TimedSubtitle? {
      val parts = raw.split("|", limit = 2)
      if (parts.size != 2) return null
      val range = parts[0].split("-", limit = 2)
      if (range.size != 2) return null
      val start = range[0].toFloatOrNull() ?: return null
      val end = range[1].toFloatOrNull() ?: return null
      val label = parts[1].trim()
      if (label.isEmpty()) return null
      return TimedSubtitle(start, end, label)
    }
  }
}

@Keep
@IgnoreExtraProperties
data class VideoStory(
  @DocumentId val id: String = "",
  val authorUid: String = "",
  val authorName: String = "",
  val allowedUids: List<String> = emptyList(),
  val caption: String = "",
  val subtitles: List<String> = emptyList(),
  val filterId: String = VideoFilterPreset.NATURAL.name,
  val effectId: String = VideoEffectPreset.NONE.name,
  val arMaskId: String = ArMaskPreset.NONE.name,
  val stickerText: String = "",
  val soundId: String = RoyaltyFreeSound.NONE.name,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 6000L,
  val playbackSpeed: Double = 1.0,
  val dataSaverMode: Boolean = true,
  val framesBase64: List<String> = emptyList(),
  val localVideoUri: String = "",
  val challengeId: String = "",
  val challengeTitle: String = "",
  val duetParentStoryId: String = "",
  val duetParentAuthorName: String = "",
  val duetParentFramesBase64: List<String> = emptyList(),
  val likedByUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedSubtitles(): List<TimedSubtitle> = subtitles.mapNotNull { TimedSubtitle.decode(it) }
  fun filterPreset(): VideoFilterPreset = VideoFilterPreset.safeValueOf(filterId)
  fun effectPreset(): VideoEffectPreset = VideoEffectPreset.safeValueOf(effectId)
  fun arMaskPreset(): ArMaskPreset = ArMaskPreset.safeValueOf(arMaskId)
  fun soundPreset(): RoyaltyFreeSound = RoyaltyFreeSound.safeValueOf(soundId)
  fun isDuet(): Boolean = duetParentStoryId.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class PrivateChallenge(
  @DocumentId val id: String = "",
  val creatorUid: String = "",
  val creatorName: String = "",
  val title: String = "",
  val description: String = "",
  val badgeEmoji: String = "⚡",
  val participantUids: List<String> = emptyList(),
  val submissionCount: Long = 0L,
  val durationDays: Long = 7L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
