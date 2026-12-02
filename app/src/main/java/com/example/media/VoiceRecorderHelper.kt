package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

class VoiceRecorderHelper(private val context: Context) {

  private var recorder: MediaRecorder? = null
  private var activeFile: File? = null

  fun startRecording(): Result<File> {
    stopAndDiscard()
    return try {
      val dir = File(context.cacheDir, "vesper_ai_audio").apply { mkdirs() }
      val output = File(dir, "voice_${System.currentTimeMillis()}.m4a")
      val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }
      mr.apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioEncodingBitRate(64_000)
        setAudioSamplingRate(16_000)
        setOutputFile(output.absolutePath)
        prepare()
        start()
      }
      recorder = mr
      activeFile = output
      Result.success(output)
    } catch (e: Exception) {
      Log.e("VoiceRecorder", "Failed to start audio recording", e)
      stopAndDiscard()
      Result.failure(e)
    }
  }

  fun stopRecording(): File? {
    val file = activeFile
    val mr = recorder
    recorder = null
    activeFile = null
    if (mr != null) {
      try {
        mr.stop()
      } catch (e: Exception) {
        Log.w("VoiceRecorder", "MediaRecorder stop failed", e)
      }
      try {
        mr.release()
      } catch (_: Exception) {
      }
    }
    return file?.takeIf { it.exists() && it.length() > 128L }
  }

  fun stopAndDiscard() {
    val file = stopRecording()
    file?.delete()
  }
}
