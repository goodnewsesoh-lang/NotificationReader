package com.notifreader.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** One shared text-to-speech engine for the whole app. */
object Speaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val waiting = mutableListOf<(TextToSpeech) -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    private var inFlight = 0
    private var focusRequest: AudioFocusRequest? = null
    private var appContext: Context? = null

    /** Runs [block] on the main thread as soon as the speech engine is ready. */
    fun withTts(context: Context, block: (TextToSpeech) -> Unit) {
        val app = context.applicationContext
        main.post {
            appContext = app
            val current = tts
            if (current != null && ready) {
                block(current)
                return@post
            }
            waiting.add(block)
            if (current == null) {
                tts = TextToSpeech(app) { status -> main.post { onInit(status) } }
            }
        }
    }

    private fun onInit(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            t.shutdown()
            tts = null
            ready = false
            waiting.clear()
            return
        }
        t.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { finished() }
            override fun onError(utteranceId: String?) { finished() }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { finished() }
        })
        ready = true
        val callbacks = waiting.toList()
        waiting.clear()
        callbacks.forEach { it(t) }
    }

    fun speak(context: Context, text: String, flush: Boolean) {
        val prefs = Prefs(context)
        withTts(context) { t ->
            applyVoice(t, prefs)
            requestFocus()
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, prefs.volume)
            }
            if (flush) inFlight = 0
            inFlight++
            t.speak(
                text,
                if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                params,
                "n" + System.nanoTime()
            )
        }
    }

    fun stopSpeaking() {
        main.post {
            tts?.stop()
            inFlight = 0
            abandonFocus()
        }
    }

    private fun applyVoice(t: TextToSpeech, prefs: Prefs) {
        val tag = prefs.languageTag
        val locale = if (tag.isEmpty()) Locale.getDefault() else Locale.forLanguageTag(tag)
        t.setLanguage(locale)
        if (prefs.voiceName.isNotEmpty()) {
            val voice = t.voices?.firstOrNull { it.name == prefs.voiceName }
            if (voice != null) t.setVoice(voice)
        }
        t.setSpeechRate(prefs.rate)
    }

    private fun finished() {
        main.post {
            inFlight = (inFlight - 1).coerceAtLeast(0)
            if (inFlight == 0) abandonFocus()
        }
    }

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        val am = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            var request = focusRequest
            if (request == null) {
                request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                focusRequest = request
            }
            am.requestAudioFocus(request)
        } else {
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        val am = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            am.abandonAudioFocus(null)
        }
    }
}
