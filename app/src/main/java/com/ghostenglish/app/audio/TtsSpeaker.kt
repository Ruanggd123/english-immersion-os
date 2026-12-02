package com.ghostenglish.app.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

object TtsSpeaker {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleShutdownRunnable = Runnable { shutdown() }
    private var pendingAction: (() -> Unit)? = null
    private val utteranceCallbacks = mutableMapOf<String, () -> Unit>()

    private fun resetIdleTimer() {
        mainHandler.removeCallbacks(idleShutdownRunnable)
        mainHandler.postDelayed(idleShutdownRunnable, 20_000L)
    }

    @Synchronized
    private fun ensureInit(context: Context, onReady: () -> Unit) {
        resetIdleTimer()
        if (tts != null && isReady) {
            onReady()
            return
        }
        pendingAction = onReady
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                synchronized(this) {
                    if (status == TextToSpeech.SUCCESS) {
                        isReady = true
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) {
                                utteranceId ?: return
                                val cb = synchronized(TtsSpeaker) { utteranceCallbacks.remove(utteranceId) }
                                if (cb != null) mainHandler.post { cb() }
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                utteranceId ?: return
                                val cb = synchronized(TtsSpeaker) { utteranceCallbacks.remove(utteranceId) }
                                if (cb != null) mainHandler.post { cb() }
                            }
                        })
                        val action = pendingAction
                        pendingAction = null
                        if (action != null) mainHandler.post { action() }
                    } else {
                        isReady = false
                        pendingAction = null
                    }
                }
            }
        }
    }

    fun speakEnglish(context: Context, text: String, onDone: (() -> Unit)? = null) {
        speak(context, text, Locale.US, 0.88f, onDone)
    }

    fun speakPortuguese(context: Context, text: String, onDone: (() -> Unit)? = null) {
        speak(context, text, Locale("pt", "BR"), 0.95f, onDone)
    }

    private fun speak(context: Context, text: String, locale: Locale, rate: Float, onDone: (() -> Unit)?) {
        ensureInit(context) {
            val engine = tts ?: run {
                onDone?.invoke()
                return@ensureInit
            }
            engine.language = locale
            engine.setSpeechRate(rate)
            val id = UUID.randomUUID().toString()
            if (onDone != null) {
                synchronized(this) { utteranceCallbacks[id] = onDone }
            }
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            resetIdleTimer()
        }
    }

    @Synchronized
    fun shutdown() {
        mainHandler.removeCallbacks(idleShutdownRunnable)
        pendingAction = null
        utteranceCallbacks.clear()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            isReady = false
        }
    }
}
