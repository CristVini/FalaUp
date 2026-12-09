package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.VoiceAccent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "VoiceController"

data class VoiceUiState(
    val ttsReady: Boolean = false,
    val speakingId: String? = null,
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val sttAvailable: Boolean = false,
    val statusError: String? = null
)

class VoiceController(private val appContext: Context) {

    private val _state = MutableStateFlow(
        VoiceUiState(sttAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var onFinalTranscript: ((String) -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(speakingId = utteranceId)
                        }

                        override fun onDone(utteranceId: String?) {
                            if (_state.value.speakingId == utteranceId) {
                                _state.value = _state.value.copy(speakingId = null)
                            }
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onError(utteranceId: String?) {
                            if (_state.value.speakingId == utteranceId) {
                                _state.value = _state.value.copy(speakingId = null)
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            if (_state.value.speakingId == utteranceId) {
                                _state.value = _state.value.copy(speakingId = null)
                            }
                        }
                    })
                    _state.value = _state.value.copy(ttsReady = true)
                } else {
                    Log.w(TAG, "TTS initialization returned status=$status")
                }
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to initialize TTS", e)
        }
    }

    fun speak(
        id: String,
        text: String,
        accent: VoiceAccent = VoiceAccent.US,
        rate: Float = 1.0f
    ) {
        val engine = tts ?: return
        if (!_state.value.ttsReady) return
        if (_state.value.speakingId == id) {
            stopSpeaking()
            return
        }
        runCatching {
            val locale = if (accent == VoiceAccent.UK) Locale.UK else Locale.US
            val availability = engine.setLanguage(locale)
            if (availability == TextToSpeech.LANG_MISSING_DATA ||
                availability == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                engine.setLanguage(Locale.ENGLISH)
            }
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.3f))
            _state.value = _state.value.copy(speakingId = id)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }.onFailure { e ->
            Log.e(TAG, "TTS speak failed", e)
            _state.value = _state.value.copy(speakingId = null)
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _state.value = _state.value.copy(speakingId = null)
    }

    fun startListening(
        accent: VoiceAccent,
        onResult: (String) -> Unit
    ) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                sttAvailable = false,
                isListening = false,
                statusError = "Reconhecimento de voz indisponível neste dispositivo. Use o teclado para conversar!"
            )
            return
        }

        onFinalTranscript = onResult
        _state.value = _state.value.copy(
            isListening = true,
            partialTranscript = "",
            rmsLevel = 0.15f,
            statusError = null
        )

        runCatching {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(isListening = true, statusError = null)
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                    _state.value = _state.value.copy(rmsLevel = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(rmsLevel = 0.08f)
                }

                override fun onError(error: Int) {
                    val partial = _state.value.partialTranscript.trim()
                    val errorMsg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Não ouvi nenhuma frase em inglês. Tente falar de novo ou use o teclado."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Permissão de microfone necessária para falar."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Sem conexão para reconhecimento de voz. Use o teclado!"
                        else ->
                            "Não foi possível captar o áudio agora. Você pode digitar sua resposta."
                    }
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsLevel = 0f,
                        partialTranscript = "",
                        statusError = if (partial.isNotBlank()) null else errorMsg
                    )
                    if (partial.isNotBlank()) {
                        onFinalTranscript?.invoke(partial)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                        .ifBlank { _state.value.partialTranscript.trim() }
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsLevel = 0f,
                        partialTranscript = ""
                    )
                    if (best.isNotBlank()) {
                        onFinalTranscript?.invoke(best)
                    } else {
                        _state.value = _state.value.copy(
                            statusError = "Não consegui entender. Tente falar novamente ou digite."
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = _state.value.copy(partialTranscript = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, accent.languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, accent.languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        }.onFailure { e ->
            Log.e(TAG, "SpeechRecognizer startListening failed", e)
            _state.value = _state.value.copy(
                isListening = false,
                rmsLevel = 0f,
                statusError = "Microfone indisponível neste momento. Use o teclado para continuar!"
            )
        }
    }

    fun stopListeningAndCommit() {
        val partial = _state.value.partialTranscript.trim()
        runCatching { speechRecognizer?.stopListening() }
        if (partial.isNotBlank()) {
            _state.value = _state.value.copy(
                isListening = false,
                rmsLevel = 0f,
                partialTranscript = ""
            )
            onFinalTranscript?.invoke(partial)
            onFinalTranscript = null
        } else {
            _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
        }
    }

    fun cancelListening() {
        onFinalTranscript = null
        runCatching { speechRecognizer?.cancel() }
        _state.value = _state.value.copy(
            isListening = false,
            rmsLevel = 0f,
            partialTranscript = ""
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(statusError = null)
    }

    fun release() {
        cancelListening()
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
