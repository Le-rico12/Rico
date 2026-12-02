package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.example.data.model.RoyaltyFreeSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class RoyaltyFreeAudioEngine(private val context: Context) {

  private var previewPlayer: MediaPlayer? = null
  private var activePreviewSound: RoyaltyFreeSound = RoyaltyFreeSound.NONE

  suspend fun getOrCreateAudioFile(sound: RoyaltyFreeSound): File? = withContext(Dispatchers.IO) {
    if (sound == RoyaltyFreeSound.NONE) return@withContext null
    val dir = File(context.cacheDir, "vesper_royalty_free_audio").apply { mkdirs() }
    val target = File(dir, "${sound.name.lowercase()}.wav")
    if (target.exists() && target.length() > 1024L) {
      return@withContext target
    }

    val sampleRate = 22050
    val beatSeconds = 60.0 / sound.bpm.coerceAtLeast(60)
    val bars = 4
    val totalBeats = bars * 4
    val durationSec = beatSeconds * totalBeats
    val numSamples = (sampleRate * durationSec).toInt()
    val samples = ShortArray(numSamples)

    val offsets = sound.chordOffsets.ifEmpty { listOf(1.0, 1.25, 1.5, 2.0) }
    val baseFreq = sound.rootHz.coerceAtLeast(180.0)

    for (i in 0 until numSamples) {
      val t = i.toDouble() / sampleRate
      val beatPos = t / beatSeconds
      val beatIndex = beatPos.toInt() % offsets.size
      val beatFrac = beatPos - beatPos.toInt()

      val noteFreq = baseFreq * offsets[beatIndex]
      val env = exp(-beatFrac * 3.4) * (1.0 - exp(-beatFrac * 45.0))

      // Warm harmonic synthesis (fundamental + soft 2nd harmonic + gentle pad)
      val fundamental = sin(2.0 * PI * noteFreq * t)
      val harmonic = 0.35 * sin(2.0 * PI * (noteFreq * 2.0) * t)
      val pad = 0.28 * sin(2.0 * PI * (baseFreq * 0.5) * t)

      // Subtle rhythmic pulse for upbeat tracks
      val kickPulse = if (sound == RoyaltyFreeSound.PULSATION || sound == RoyaltyFreeSound.ELAN) {
        val kickEnv = exp(-beatFrac * 18.0)
        0.40 * kickEnv * sin(2.0 * PI * (55.0 + 90.0 * kickEnv) * t)
      } else {
        0.0
      }

      val mixed = ((fundamental + harmonic) * env * 0.45) + (pad * 0.25) + kickPulse
      val clamped = (mixed.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
      samples[i] = clamped
    }

    writeWavFile(target, samples, sampleRate)
    target
  }

  suspend fun getAudioUri(sound: RoyaltyFreeSound): Uri? {
    val file = getOrCreateAudioFile(sound) ?: return null
    return Uri.fromFile(file)
  }

  suspend fun togglePreview(sound: RoyaltyFreeSound, onStopped: () -> Unit = {}): Boolean {
    if (sound == RoyaltyFreeSound.NONE) {
      stopPreview()
      return false
    }
    if (activePreviewSound == sound && previewPlayer?.isPlaying == true) {
      stopPreview()
      return false
    }
    stopPreview()
    val file = getOrCreateAudioFile(sound) ?: return false
    return try {
      val player = MediaPlayer().apply {
        setDataSource(file.absolutePath)
        isLooping = true
        prepare()
        start()
        setOnErrorListener { _, _, _ ->
          onStopped()
          true
        }
      }
      previewPlayer = player
      activePreviewSound = sound
      true
    } catch (e: Exception) {
      Log.w("RoyaltyFreeAudio", "Preview failed", e)
      stopPreview()
      false
    }
  }

  fun stopPreview() {
    try {
      previewPlayer?.stop()
    } catch (_: Exception) {
    }
    try {
      previewPlayer?.release()
    } catch (_: Exception) {
    }
    previewPlayer = null
    activePreviewSound = RoyaltyFreeSound.NONE
  }

  private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
    val dataSize = pcm.size * 2
    val totalChunkSize = 36 + dataSize
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
      put("RIFF".toByteArray(Charsets.US_ASCII))
      putInt(totalChunkSize)
      put("WAVE".toByteArray(Charsets.US_ASCII))
      put("fmt ".toByteArray(Charsets.US_ASCII))
      putInt(16) // PCM chunk size
      putShort(1) // PCM format
      putShort(1) // Mono
      putInt(sampleRate)
      putInt(sampleRate * 2)
      putShort(2) // Block align
      putShort(16) // Bits per sample
      put("data".toByteArray(Charsets.US_ASCII))
      putInt(dataSize)
    }.array()

    FileOutputStream(file).use { out ->
      out.write(header)
      val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
      pcm.forEach { pcmBytes.putShort(it) }
      out.write(pcmBytes.array())
    }
  }
}
