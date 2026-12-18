package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.model.PlacedItem
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class SceneSpeechSegment(
  val audioPath: String?,
  val fallbackPhrase: String,
  val colorPrefix: String? = null,
)

class SpeechAudioManager(context: Context) {

  private val appContext = context.applicationContext
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var mediaPlayer: MediaPlayer? = null
  private var pendingSpeech: String? = null
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private var sequenceJob: Job? = null
  private val utteranceCallbacks = ConcurrentHashMap<String, () -> Unit>()

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  init {
    tts = TextToSpeech(appContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        val engine = tts ?: return@TextToSpeech
        val res = engine.setLanguage(Locale.US)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
          engine.setLanguage(Locale.ENGLISH)
        }
        engine.setSpeechRate(0.92f)
        engine.setPitch(1.02f)
        engine.setOnUtteranceProgressListener(
          object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
              _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
              val cb = utteranceId?.let { utteranceCallbacks.remove(it) }
              if (cb != null) {
                cb()
              } else {
                _isSpeaking.value = false
              }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
              val cb = utteranceId?.let { utteranceCallbacks.remove(it) }
              if (cb != null) cb() else _isSpeaking.value = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
              val cb = utteranceId?.let { utteranceCallbacks.remove(it) }
              if (cb != null) cb() else _isSpeaking.value = false
            }
          }
        )
        ttsReady = true
        pendingSpeech?.let { queued ->
          pendingSpeech = null
          speakText(queued)
        }
      }
    }
  }

  fun speakPlacedItem(item: PlacedItem, customPronunciationPath: String? = null) {
    val audioPath = customPronunciationPath ?: item.catalogItem.customAudioPath
    if (audioPath != null && File(audioPath).exists()) {
      playAudioFile(audioPath) {
        _isSpeaking.value = false
      }
    } else {
      speakText(item.vocabularyPhrase())
    }
  }

  fun speakText(text: String) {
    if (text.isBlank()) return
    cancelSequence()
    stopAudioClip()
    if (!ttsReady) {
      pendingSpeech = text
      return
    }
    _isSpeaking.value = true
    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
  }

  /**
   * Reads the entire scene sequentially, using the user's recorded voice clips by default
   * for any item that has a recording and falling back to English TTS for others.
   */
  fun speakSceneSegments(segments: List<SceneSpeechSegment>, emptyFallback: String) {
    if (segments.isEmpty()) {
      speakText(emptyFallback)
      return
    }
    val hasAnyRecording = segments.any { it.audioPath != null && File(it.audioPath).exists() }
    if (!hasAnyRecording) {
      // Pure TTS natural sentence when no custom recordings exist
      speakText(emptyFallback)
      return
    }

    stopAll()
    sequenceJob = scope.launch {
      _isSpeaking.value = true
      try {
        speakTtsAndWait("I can see")
        delay(120)
        segments.forEachIndexed { index, segment ->
          if (index > 0) {
            if (index == segments.lastIndex) {
              speakTtsAndWait("and")
              delay(80)
            } else {
              delay(180)
            }
          }
          val clipPath = segment.audioPath?.takeIf { File(it).exists() }
          if (clipPath != null) {
            if (!segment.colorPrefix.isNullOrBlank()) {
              speakTtsAndWait(segment.colorPrefix)
              delay(60)
            }
            playAudioAndWait(clipPath)
          } else {
            speakTtsAndWait(segment.fallbackPhrase)
          }
        }
      } finally {
        _isSpeaking.value = false
      }
    }
  }

  private suspend fun speakTtsAndWait(text: String) {
    if (text.isBlank()) return
    if (!ttsReady) {
      delay(250)
      if (!ttsReady) return
    }
    suspendCancellableCoroutine<Unit> { cont ->
      val id = UUID.randomUUID().toString()
      utteranceCallbacks[id] = {
        if (cont.isActive) cont.resume(Unit)
      }
      cont.invokeOnCancellation {
        utteranceCallbacks.remove(id)
        tts?.stop()
      }
      val status = tts?.speak(text, TextToSpeech.QUEUE_ADD, null, id)
      if (status != TextToSpeech.SUCCESS) {
        utteranceCallbacks.remove(id)
        if (cont.isActive) cont.resume(Unit)
      }
    }
  }

  private suspend fun playAudioAndWait(path: String) {
    val file = File(path)
    if (!file.exists()) return
    suspendCancellableCoroutine<Unit> { cont ->
      runCatching {
        val player = MediaPlayer()
        player.setDataSource(file.absolutePath)
        player.setOnCompletionListener { mp ->
          mp.release()
          if (mediaPlayer === mp) mediaPlayer = null
          if (cont.isActive) cont.resume(Unit)
        }
        player.setOnErrorListener { mp, _, _ ->
          mp.release()
          if (mediaPlayer === mp) mediaPlayer = null
          if (cont.isActive) cont.resume(Unit)
          true
        }
        cont.invokeOnCancellation {
          runCatching {
            if (player.isPlaying) player.stop()
            player.release()
          }
          if (mediaPlayer === player) mediaPlayer = null
        }
        player.prepare()
        player.start()
        mediaPlayer = player
      }.onFailure {
        if (cont.isActive) cont.resume(Unit)
      }
    }
  }

  fun playAudioFile(path: String, onFinished: (() -> Unit)? = null) {
    val file = File(path)
    if (!file.exists()) {
      onFinished?.invoke()
      return
    }
    stopAll()
    runCatching {
      val player = MediaPlayer()
      player.setDataSource(file.absolutePath)
      player.setOnCompletionListener { mp ->
        mp.release()
        if (mediaPlayer === mp) mediaPlayer = null
        _isSpeaking.value = false
        onFinished?.invoke()
      }
      player.setOnErrorListener { mp, _, _ ->
        mp.release()
        if (mediaPlayer === mp) mediaPlayer = null
        _isSpeaking.value = false
        onFinished?.invoke()
        true
      }
      player.prepare()
      player.start()
      mediaPlayer = player
      _isSpeaking.value = true
    }.onFailure {
      _isSpeaking.value = false
      onFinished?.invoke()
    }
  }

  fun stopAudioClip() {
    mediaPlayer?.let { player ->
      runCatching {
        if (player.isPlaying) player.stop()
        player.release()
      }
    }
    mediaPlayer = null
  }

  private fun cancelSequence() {
    sequenceJob?.cancel()
    sequenceJob = null
    utteranceCallbacks.clear()
  }

  fun stopAll() {
    cancelSequence()
    stopAudioClip()
    tts?.stop()
    _isSpeaking.value = false
  }

  fun release() {
    stopAll()
    tts?.shutdown()
    tts = null
    ttsReady = false
  }
}
