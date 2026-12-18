package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VoiceRecorderManager(private val context: Context) {

  private var recorder: MediaRecorder? = null
  private var previewPlayer: MediaPlayer? = null
  private var timerJob: Job? = null
  private val scope = CoroutineScope(Dispatchers.Main)

  private val _isRecording = MutableStateFlow(false)
  val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

  private val _elapsedSeconds = MutableStateFlow(0f)
  val elapsedSeconds: StateFlow<Float> = _elapsedSeconds.asStateFlow()

  private val _isPlayingPreview = MutableStateFlow(false)
  val isPlayingPreview: StateFlow<Boolean> = _isPlayingPreview.asStateFlow()

  private var activeFile: File? = null

  fun startRecording(outputFile: File, maxSeconds: Int = 10, onAutoStopped: () -> Unit = {}): Boolean {
    stopPreview()
    stopRecording()

    return runCatching {
      outputFile.parentFile?.mkdirs()
      val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context.applicationContext)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }
      rec.setAudioSource(MediaRecorder.AudioSource.MIC)
      rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      rec.setAudioEncodingBitRate(96000)
      rec.setAudioSamplingRate(44100)
      rec.setMaxDuration(maxSeconds * 1000)
      rec.setOutputFile(outputFile.absolutePath)
      var autoStoppedTriggered = false
      fun triggerAutoStop() {
        if (autoStoppedTriggered) return
        autoStoppedTriggered = true
        stopRecording()
        onAutoStopped()
      }

      rec.setOnInfoListener { _, what, _ ->
        if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
          triggerAutoStop()
        }
      }
      rec.prepare()
      rec.start()
      recorder = rec
      activeFile = outputFile
      _isRecording.value = true
      _elapsedSeconds.value = 0f

      timerJob?.cancel()
      timerJob = scope.launch {
        val startMs = System.currentTimeMillis()
        while (_isRecording.value) {
          val elapsed = (System.currentTimeMillis() - startMs) / 1000f
          _elapsedSeconds.value = elapsed.coerceAtMost(maxSeconds.toFloat())
          if (elapsed >= maxSeconds.toFloat()) {
            triggerAutoStop()
            break
          }
          delay(100)
        }
      }
      true
    }.getOrElse {
      _isRecording.value = false
      false
    }
  }

  fun stopRecording(): File? {
    timerJob?.cancel()
    timerJob = null
    val wasRecording = _isRecording.value
    _isRecording.value = false
    recorder?.let { rec ->
      runCatching {
        if (wasRecording) rec.stop()
        rec.release()
      }
    }
    recorder = null
    return activeFile?.takeIf { it.exists() && it.length() > 0L }
  }

  fun playPreview(file: File) {
    if (!file.exists()) return
    stopPreview()
    runCatching {
      val player = MediaPlayer()
      player.setDataSource(file.absolutePath)
      player.setOnCompletionListener { mp ->
        mp.release()
        if (previewPlayer === mp) previewPlayer = null
        _isPlayingPreview.value = false
      }
      player.setOnErrorListener { mp, _, _ ->
        mp.release()
        if (previewPlayer === mp) previewPlayer = null
        _isPlayingPreview.value = false
        true
      }
      player.prepare()
      player.start()
      previewPlayer = player
      _isPlayingPreview.value = true
    }.onFailure {
      _isPlayingPreview.value = false
    }
  }

  fun stopPreview() {
    previewPlayer?.let { player ->
      runCatching {
        if (player.isPlaying) player.stop()
        player.release()
      }
    }
    previewPlayer = null
    _isPlayingPreview.value = false
  }

  fun release() {
    stopRecording()
    stopPreview()
  }
}
