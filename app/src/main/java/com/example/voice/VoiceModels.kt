package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.model.VoiceAccent

enum class VoiceCaptureState {
    IDLE,
    LISTENING,
    PROCESSING,
    REVIEWING,
    SENDING,
    FAILED
}

enum class VoiceResponseOrigin {
    SPOKEN_TRANSCRIPT,
    SPOKEN_WITH_GUIDED_REFERENCE,
    EDITED_TRANSCRIPT,
    SUGGESTED_PHRASE,
    TYPED_FREE
}

data class VoiceDraftState(
    val recordingId: Long = 0L,
    val sessionId: String = "",
    val turnRevision: Int = 0,
    val partialTranscript: String = "",
    val finalTranscriptOriginal: String = "",
    val alternatives: List<String> = emptyList(),
    val confidenceScores: List<Float> = emptyList(),
    val editedText: String = "",
    val expectedPhrase: String? = null,
    val expectedTranslationPt: String? = null,
    val origin: VoiceResponseOrigin = VoiceResponseOrigin.SPOKEN_TRANSCRIPT,
    val isPartialFallback: Boolean = false,
    val confirmed: Boolean = false,
    val errorMessage: String? = null
) {
    val wasEditedByStudent: Boolean
        get() = finalTranscriptOriginal.isNotBlank() &&
            editedText.trim() != finalTranscriptOriginal.trim()

    val currentReviewText: String
        get() = editedText.ifBlank { finalTranscriptOriginal.ifBlank { partialTranscript } }
}

data class VoiceUiState(
    val ttsReady: Boolean = false,
    val speakingId: String? = null,
    val captureState: VoiceCaptureState = VoiceCaptureState.IDLE,
    val rmsLevel: Float = 0f,
    val sttAvailable: Boolean = false,
    val statusError: String? = null,
    val draft: VoiceDraftState = VoiceDraftState()
) {
    val isListening: Boolean
        get() = captureState == VoiceCaptureState.LISTENING

    val isProcessing: Boolean
        get() = captureState == VoiceCaptureState.PROCESSING

    val isReviewing: Boolean
        get() = captureState == VoiceCaptureState.REVIEWING

    val isSending: Boolean
        get() = captureState == VoiceCaptureState.SENDING

    val partialTranscript: String
        get() = draft.partialTranscript
}

interface SpeechRecognitionCallbacks {
    fun onReadyForSpeech()
    fun onBeginningOfSpeech()
    fun onRmsChanged(rmsdB: Float)
    fun onEndOfSpeech()
    fun onPartialResults(matches: List<String>)
    fun onResults(matches: List<String>, confidences: List<Float>)
    fun onError(errorCode: Int)
}

interface SpeechRecognizerGateway {
    fun isAvailable(): Boolean
    fun startListening(
        accent: VoiceAccent,
        biasingPhrases: List<String>,
        callbacks: SpeechRecognitionCallbacks
    )

    fun stopListening()
    fun cancel()
    fun destroy()
}

class AndroidSpeechRecognizerGateway(
    private val appContext: Context
) : SpeechRecognizerGateway {

    private var speechRecognizer: SpeechRecognizer? = null

    override fun isAvailable(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

    override fun startListening(
        accent: VoiceAccent,
        biasingPhrases: List<String>,
        callbacks: SpeechRecognitionCallbacks
    ) {
        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = callbacks.onReadyForSpeech()

            override fun onBeginningOfSpeech() = callbacks.onBeginningOfSpeech()

            override fun onRmsChanged(rmsdB: Float) = callbacks.onRmsChanged(rmsdB)

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = callbacks.onEndOfSpeech()

            override fun onError(error: Int) = callbacks.onError(error)

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val scores = runCatching {
                    results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.toList().orEmpty()
                }.getOrDefault(emptyList())
                callbacks.onResults(matches, scores)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                callbacks.onPartialResults(matches)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, accent.languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, accent.languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && biasingPhrases.isNotEmpty()) {
                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_BIASING_STRINGS,
                    ArrayList(biasingPhrases.distinct().take(12))
                )
            }
        }
        recognizer.startListening(intent)
    }

    override fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
    }

    override fun cancel() {
        runCatching { speechRecognizer?.cancel() }
    }

    override fun destroy() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }
}
