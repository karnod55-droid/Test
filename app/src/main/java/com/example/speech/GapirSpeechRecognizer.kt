package com.example.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.model.SpeechLanguage

private const val TAG = "GapirSpeechRecognizer"

enum class SpeechErrorKind {
    SERVICE_UNAVAILABLE,
    START_FAILED,
    RECOGNIZER_CODE
}

sealed interface SpeechEvent {
    data object Ready : SpeechEvent
    data class RmsLevel(val normalized: Float) : SpeechEvent
    data class Partial(val text: String) : SpeechEvent
    data class Final(val text: String) : SpeechEvent
    data class Error(
        val kind: SpeechErrorKind,
        val code: Int,
        val isRecoverableSilence: Boolean
    ) : SpeechEvent
    data object Ended : SpeechEvent
}

class GapirSpeechRecognizer(
    private val context: Context,
    private val onEvent: (SpeechEvent) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isActive = false

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(language: SpeechLanguage) {
        mainHandler.post {
            try {
                if (!isAvailable()) {
                    onEvent(
                        SpeechEvent.Error(
                            kind = SpeechErrorKind.SERVICE_UNAVAILABLE,
                            code = SpeechRecognizer.ERROR_CLIENT,
                            isRecoverableSilence = false
                        )
                    )
                    return@post
                }

                ensureRecognizer()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }

                isActive = true
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start listening", e)
                isActive = false
                onEvent(
                    SpeechEvent.Error(
                        kind = SpeechErrorKind.START_FAILED,
                        code = SpeechRecognizer.ERROR_CLIENT,
                        isRecoverableSilence = false
                    )
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            isActive = false
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening ignored", e)
            }
        }
    }

    fun cancel() {
        mainHandler.post {
            isActive = false
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "cancel ignored", e)
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            isActive = false
            try {
                speechRecognizer?.destroy()
            } catch (e: Exception) {
                Log.w(TAG, "destroy ignored", e)
            } finally {
                speechRecognizer = null
            }
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onEvent(SpeechEvent.Ready)
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                    onEvent(SpeechEvent.RmsLevel(normalized))
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    onEvent(SpeechEvent.Ended)
                }

                override fun onError(error: Int) {
                    isActive = false
                    val isSilence = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    onEvent(
                        SpeechEvent.Error(
                            kind = SpeechErrorKind.RECOGNIZER_CODE,
                            code = error,
                            isRecoverableSilence = isSilence
                        )
                    )
                }

                override fun onResults(results: Bundle?) {
                    isActive = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    onEvent(SpeechEvent.Final(best))
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull().orEmpty().trim()
                    if (partial.isNotEmpty()) {
                        onEvent(SpeechEvent.Partial(partial))
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
    }
}
