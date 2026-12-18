package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.model.PlacedItem
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpeechAudioManager(context: Context) {

  private val appContext = context.applicationContext
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var mediaPlayer: MediaPlayer? = null
  private var pendingSpeech: String? = null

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
              _isSpeaking.value = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
              _isSpeaking.value = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
              _isSpeaking.value = false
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
    stopAudioClip()
    if (!ttsReady) {
      pendingSpeech = text
      return
    }
    _isSpeaking.value = true
    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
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

  fun stopAll() {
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
