package com.example.voice

import android.content.Context
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.VoiceAccent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "VoiceController"

class VoiceController(
    private val appContext: Context,
    private val gateway: SpeechRecognizerGateway = AndroidSpeechRecognizerGateway(appContext),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val enableTts: Boolean = true
) {
    constructor(appContext: Context) : this(
        appContext = appContext,
        gateway = AndroidSpeechRecognizerGateway(appContext),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        enableTts = true
    )

    private val _state = MutableStateFlow(
        VoiceUiState(sttAvailable = gateway.isAvailable())
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var recordingCounter: Long = 0L
    private var activeRecordingId: Long = 0L
    private var activeSessionId: String = ""
    private var activeTurnRevision: Int = 0
    private val finalizedRecordingIds = HashSet<Long>()
    private var finalTimeoutJob: Job? = null

    init {
        if (enableTts) {
            initTts()
        }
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
        // Never reproduce character speech while microphone is actively listening or processing audio
        val capture = _state.value.captureState
        if (capture == VoiceCaptureState.LISTENING || capture == VoiceCaptureState.PROCESSING) {
            return
        }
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
        if (_state.value.speakingId != null) {
            _state.value = _state.value.copy(speakingId = null)
        }
    }

    fun syncSessionTurnContext(sessionId: String, turnRevision: Int) {
        if (activeSessionId == sessionId && activeTurnRevision == turnRevision) return
        finalTimeoutJob?.cancel()
        finalTimeoutJob = null
        activeRecordingId = ++recordingCounter
        activeSessionId = sessionId
        activeTurnRevision = turnRevision
        if (_state.value.captureState == VoiceCaptureState.LISTENING ||
            _state.value.captureState == VoiceCaptureState.PROCESSING
        ) {
            gateway.cancel()
        }
        _state.value = _state.value.copy(
            captureState = VoiceCaptureState.IDLE,
            rmsLevel = 0f,
            statusError = null,
            draft = VoiceDraftState(
                recordingId = activeRecordingId,
                sessionId = sessionId,
                turnRevision = turnRevision
            )
        )
    }

    fun selectGuidedReference(
        phraseEn: String?,
        translationPt: String?,
        sessionId: String,
        turnRevision: Int
    ) {
        if (activeSessionId != sessionId || activeTurnRevision != turnRevision) {
            syncSessionTurnContext(sessionId, turnRevision)
        }
        val cur = _state.value
        val updatedDraft = cur.draft.copy(
            sessionId = sessionId,
            turnRevision = turnRevision,
            expectedPhrase = phraseEn?.trim()?.takeIf { it.isNotBlank() },
            expectedTranslationPt = translationPt?.trim()?.takeIf { it.isNotBlank() }
        )
        _state.value = cur.copy(draft = updatedDraft, statusError = null)
    }

    fun startListening(
        accent: VoiceAccent,
        sessionId: String = activeSessionId,
        turnRevision: Int = activeTurnRevision,
        expectedPhrase: String? = _state.value.draft.expectedPhrase,
        expectedTranslationPt: String? = _state.value.draft.expectedTranslationPt,
        biasingPhrases: List<String> = emptyList(),
        finalWaitTimeoutMs: Long = DEFAULT_FINAL_WAIT_TIMEOUT_MS
    ) {
        stopSpeaking()
        finalTimeoutJob?.cancel()
        finalTimeoutJob = null

        activeSessionId = sessionId
        activeTurnRevision = turnRevision

        if (!gateway.isAvailable()) {
            _state.value = _state.value.copy(
                sttAvailable = false,
                captureState = VoiceCaptureState.FAILED,
                rmsLevel = 0f,
                statusError = "Reconhecimento de voz indisponível neste dispositivo. Use o teclado para conversar!",
                draft = VoiceDraftState(
                    recordingId = activeRecordingId,
                    sessionId = sessionId,
                    turnRevision = turnRevision,
                    expectedPhrase = expectedPhrase,
                    expectedTranslationPt = expectedTranslationPt
                )
            )
            return
        }

        val capturedRecordingId = ++recordingCounter
        activeRecordingId = capturedRecordingId
        val capturedSessionId = sessionId
        val capturedTurnRevision = turnRevision
        val cleanExpected = expectedPhrase?.trim()?.takeIf { it.isNotBlank() }
        val cleanExpectedPt = expectedTranslationPt?.trim()?.takeIf { it.isNotBlank() }

        _state.value = _state.value.copy(
            sttAvailable = true,
            captureState = VoiceCaptureState.LISTENING,
            rmsLevel = 0.15f,
            statusError = null,
            draft = VoiceDraftState(
                recordingId = capturedRecordingId,
                sessionId = capturedSessionId,
                turnRevision = capturedTurnRevision,
                expectedPhrase = cleanExpected,
                expectedTranslationPt = cleanExpectedPt,
                origin = resolveOrigin(cleanExpected, edited = false),
                confirmed = false
            )
        )

        val biasing = buildList {
            if (cleanExpected != null) add(cleanExpected)
            addAll(biasingPhrases)
        }

        runCatching {
            gateway.startListening(
                accent = accent,
                biasingPhrases = biasing,
                callbacks = object : SpeechRecognitionCallbacks {
                    override fun onReadyForSpeech() {
                        if (!isCallbackCurrent(capturedRecordingId, capturedSessionId, capturedTurnRevision)) return
                        _state.value = _state.value.copy(
                            captureState = VoiceCaptureState.LISTENING,
                            statusError = null
                        )
                    }

                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) {
                        if (!isCallbackCurrent(capturedRecordingId, capturedSessionId, capturedTurnRevision)) return
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                        _state.value = _state.value.copy(rmsLevel = normalized)
                    }

                    override fun onEndOfSpeech() {
                        if (!isCallbackCurrent(capturedRecordingId, capturedSessionId, capturedTurnRevision)) return
                        if (_state.value.captureState == VoiceCaptureState.LISTENING) {
                            _state.value = _state.value.copy(
                                captureState = VoiceCaptureState.PROCESSING,
                                rmsLevel = 0.08f
                            )
                            scheduleFinalResultTimeout(
                                recordingId = capturedRecordingId,
                                sessionId = capturedSessionId,
                                turnRevision = capturedTurnRevision,
                                timeoutMs = finalWaitTimeoutMs
                            )
                        }
                    }

                    override fun onPartialResults(matches: List<String>) {
                        if (!isCallbackCurrent(capturedRecordingId, capturedSessionId, capturedTurnRevision)) return
                        val partial = matches.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotBlank()) {
                            val current = _state.value
                            current.draft.copy(partialTranscript = partial).let { nextDraft ->
                                _state.value = current.copy(draft = nextDraft)
                            }
                        }
                    }

                    override fun onResults(matches: List<String>, confidences: List<Float>) {
                        if (!isCallbackCurrent(capturedRecordingId, capturedSessionId, capturedTurnRevision)) return
                        finalTimeoutJob?.cancel()
                        finalTimeoutJob = null
                        finalizedRecordingIds.add(capturedRecordingId)

                        val cleanMatches = matches.map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .take(MAX_HYPOTHESES)
                        val partial = _state.value.draft.partialTranscript.trim()
                        val best = cleanMatches.firstOrNull().orEmpty().ifBlank { partial }

                        if (best.isBlank()) {
                            _state.value = _state.value.copy(
                                captureState = VoiceCaptureState.FAILED,
                                rmsLevel = 0f,
                                statusError = "Não consegui entender. Tente falar novamente ou digite."
                            )
                            return
                        }

                        val isFallbackOnly = cleanMatches.isEmpty() && partial.isNotBlank()
                        val finalAlternatives = cleanMatches.ifEmpty { listOf(best) }
                        val currentDraft = _state.value.draft
                        _state.value = _state.value.copy(
                            captureState = VoiceCaptureState.REVIEWING,
                            rmsLevel = 0f,
                            statusError = null,
                            draft = currentDraft.copy(
                                partialTranscript = partial,
                                finalTranscriptOriginal = best,
                                alternatives = finalAlternatives,
                                confidenceScores = confidences.take(finalAlternatives.size),
                                editedText = best,
                                origin = resolveOrigin(currentDraft.expectedPhrase, edited = false),
                                isPartialFallback = isFallbackOnly,
                                confirmed = false,
                                errorMessage = if (isFallbackOnly) {
                                    "Transcrição parcial mantida como rascunho. Confira antes de confirmar."
                                } else null
                            )
                        )
                    }

                    override fun onError(errorCode: Int) {
                        if (!isCallbackCurrent(capturedRecordingId, capturedSessionId, capturedTurnRevision)) return
                        finalTimeoutJob?.cancel()
                        finalTimeoutJob = null
                        finalizedRecordingIds.add(capturedRecordingId)

                        val currentDraft = _state.value.draft
                        val partial = currentDraft.partialTranscript.trim()
                        if (partial.isNotBlank()) {
                            // Never auto-send partial transcripts on STT errors; present as incomplete draft for review!
                            _state.value = _state.value.copy(
                                captureState = VoiceCaptureState.REVIEWING,
                                rmsLevel = 0f,
                                statusError = null,
                                draft = currentDraft.copy(
                                    finalTranscriptOriginal = partial,
                                    alternatives = listOf(partial),
                                    confidenceScores = emptyList(),
                                    editedText = partial,
                                    origin = resolveOrigin(currentDraft.expectedPhrase, edited = false),
                                    isPartialFallback = true,
                                    confirmed = false,
                                    errorMessage = "O áudio terminou antes do resultado final. Revise ou regrave este rascunho."
                                )
                            )
                        } else {
                            _state.value = _state.value.copy(
                                captureState = VoiceCaptureState.FAILED,
                                rmsLevel = 0f,
                                statusError = errorMessageForCode(errorCode),
                                draft = currentDraft.copy(
                                    confirmed = false,
                                    errorMessage = errorMessageForCode(errorCode)
                                )
                            )
                        }
                    }
                }
            )
        }.onFailure { e ->
            Log.e(TAG, "SpeechRecognizer startListening failed", e)
            finalizedRecordingIds.add(capturedRecordingId)
            _state.value = _state.value.copy(
                captureState = VoiceCaptureState.FAILED,
                rmsLevel = 0f,
                statusError = "Microfone indisponível neste momento. Use o teclado para continuar!"
            )
        }
    }

    /**
     * Stops active microphone capture and transitions to [VoiceCaptureState.PROCESSING] while waiting
     * up to [timeoutMs] for [SpeechRecognitionCallbacks.onResults].
     * Never dispatches or confirms a transcript automatically.
     */
    fun finishListeningAndWaitForFinal(timeoutMs: Long = DEFAULT_FINAL_WAIT_TIMEOUT_MS) {
        val current = _state.value
        if (current.captureState != VoiceCaptureState.LISTENING) return
        val recId = activeRecordingId
        val sessId = activeSessionId
        val turnRev = activeTurnRevision

        _state.value = current.copy(
            captureState = VoiceCaptureState.PROCESSING,
            rmsLevel = 0.08f
        )
        gateway.stopListening()
        scheduleFinalResultTimeout(
            recordingId = recId,
            sessionId = sessId,
            turnRevision = turnRev,
            timeoutMs = timeoutMs
        )
    }

    private fun scheduleFinalResultTimeout(
        recordingId: Long,
        sessionId: String,
        turnRevision: Int,
        timeoutMs: Long
    ) {
        finalTimeoutJob?.cancel()
        finalTimeoutJob = scope.launch {
            delay(timeoutMs)
            if (!isCallbackCurrent(recordingId, sessionId, turnRevision)) return@launch
            if (_state.value.captureState != VoiceCaptureState.PROCESSING) return@launch

            finalizedRecordingIds.add(recordingId)
            gateway.cancel()

            val currentDraft = _state.value.draft
            val partial = currentDraft.partialTranscript.trim()
            if (partial.isNotBlank()) {
                _state.value = _state.value.copy(
                    captureState = VoiceCaptureState.REVIEWING,
                    rmsLevel = 0f,
                    statusError = null,
                    draft = currentDraft.copy(
                        finalTranscriptOriginal = partial,
                        alternatives = listOf(partial),
                        confidenceScores = emptyList(),
                        editedText = partial,
                        origin = resolveOrigin(currentDraft.expectedPhrase, edited = false),
                        isPartialFallback = true,
                        confirmed = false,
                        errorMessage = "O reconhecimento final demorou; este rascunho veio da prévia parcial."
                    )
                )
            } else {
                _state.value = _state.value.copy(
                    captureState = VoiceCaptureState.FAILED,
                    rmsLevel = 0f,
                    statusError = "Tempo esgotado aguardando o reconhecimento. Tente falar novamente ou digite."
                )
            }
        }
    }

    fun updateDraftText(newText: String) {
        val current = _state.value
        val curDraft = current.draft
        val edited = curDraft.finalTranscriptOriginal.isNotBlank() &&
            newText.trim() != curDraft.finalTranscriptOriginal.trim()
        _state.value = current.copy(
            draft = curDraft.copy(
                editedText = newText,
                origin = resolveOrigin(curDraft.expectedPhrase, edited = edited),
                confirmed = false
            )
        )
    }

    fun selectAlternativeHypothesis(hypothesis: String) {
        val clean = hypothesis.trim()
        if (clean.isBlank()) return
        val current = _state.value
        val curDraft = current.draft
        val edited = curDraft.finalTranscriptOriginal.isNotBlank() &&
            clean != curDraft.finalTranscriptOriginal.trim()
        _state.value = current.copy(
            draft = curDraft.copy(
                editedText = clean,
                origin = resolveOrigin(curDraft.expectedPhrase, edited = edited),
                confirmed = false
            )
        )
    }

    fun prepareSend(): VoiceDraftState? {
        val current = _state.value
        if (current.captureState != VoiceCaptureState.REVIEWING) return null
        val text = current.draft.editedText.trim()
        if (text.isBlank()) return null

        val wasEdited = current.draft.finalTranscriptOriginal.isNotBlank() &&
            text != current.draft.finalTranscriptOriginal.trim()
        val confirmedDraft = current.draft.copy(
            editedText = text,
            origin = resolveOrigin(current.draft.expectedPhrase, edited = wasEdited),
            confirmed = true
        )
        _state.value = current.copy(
            captureState = VoiceCaptureState.SENDING,
            draft = confirmedDraft,
            statusError = null
        )
        return confirmedDraft
    }

    fun markSendSucceeded() {
        finalTimeoutJob?.cancel()
        finalTimeoutJob = null
        _state.value = _state.value.copy(
            captureState = VoiceCaptureState.IDLE,
            rmsLevel = 0f,
            statusError = null,
            draft = VoiceDraftState(
                recordingId = activeRecordingId,
                sessionId = activeSessionId,
                turnRevision = activeTurnRevision
            )
        )
    }

    fun markSendFailed(errorMessage: String) {
        val current = _state.value
        if (current.captureState != VoiceCaptureState.SENDING &&
            current.captureState != VoiceCaptureState.REVIEWING
        ) {
            return
        }
        _state.value = current.copy(
            captureState = VoiceCaptureState.REVIEWING,
            statusError = errorMessage,
            draft = current.draft.copy(confirmed = false, errorMessage = errorMessage)
        )
    }

    fun cancelListening(keepGuidedSelection: Boolean = true) {
        finalTimeoutJob?.cancel()
        finalTimeoutJob = null
        finalizedRecordingIds.add(activeRecordingId)
        activeRecordingId = ++recordingCounter
        gateway.cancel()

        val curDraft = _state.value.draft
        _state.value = _state.value.copy(
            captureState = VoiceCaptureState.IDLE,
            rmsLevel = 0f,
            draft = VoiceDraftState(
                recordingId = activeRecordingId,
                sessionId = activeSessionId,
                turnRevision = activeTurnRevision,
                expectedPhrase = if (keepGuidedSelection) curDraft.expectedPhrase else null,
                expectedTranslationPt = if (keepGuidedSelection) curDraft.expectedTranslationPt else null
            )
        )
    }

    fun discardDraft(keepGuidedSelection: Boolean = true) {
        cancelListening(keepGuidedSelection = keepGuidedSelection)
        _state.value = _state.value.copy(statusError = null)
    }

    fun clearError() {
        _state.value = _state.value.copy(
            statusError = null,
            captureState = if (_state.value.captureState == VoiceCaptureState.FAILED) {
                VoiceCaptureState.IDLE
            } else {
                _state.value.captureState
            }
        )
    }

    fun release() {
        cancelListening(keepGuidedSelection = false)
        finalTimeoutJob?.cancel()
        runCatching { gateway.destroy() }
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        scope.cancel()
    }

    private fun isCallbackCurrent(
        recordingId: Long,
        sessionId: String,
        turnRevision: Int
    ): Boolean {
        if (recordingId != activeRecordingId) return false
        if (sessionId != activeSessionId || turnRevision != activeTurnRevision) return false
        if (recordingId in finalizedRecordingIds) return false
        val st = _state.value.captureState
        return st == VoiceCaptureState.LISTENING || st == VoiceCaptureState.PROCESSING
    }

    private fun resolveOrigin(expectedPhrase: String?, edited: Boolean): VoiceResponseOrigin = when {
        edited -> VoiceResponseOrigin.EDITED_TRANSCRIPT
        !expectedPhrase.isNullOrBlank() -> VoiceResponseOrigin.SPOKEN_WITH_GUIDED_REFERENCE
        else -> VoiceResponseOrigin.SPOKEN_TRANSCRIPT
    }

    private fun errorMessageForCode(errorCode: Int): String = when (errorCode) {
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

    companion object {
        const val DEFAULT_FINAL_WAIT_TIMEOUT_MS = 1600L
        const val MAX_HYPOTHESES = 5
    }
}
