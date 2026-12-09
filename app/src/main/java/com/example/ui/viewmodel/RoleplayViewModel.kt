package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.dialogue.ActiveDraftInfo
import com.example.data.dialogue.AssetScenarioPackLoader
import com.example.data.dialogue.DialogueSessionRepository
import com.example.data.dialogue.LoadedDialogueSession
import com.example.data.dialogue.PersistedTurnOutcome
import com.example.model.ChatMessage
import com.example.model.InputMode
import com.example.model.MissionState
import com.example.model.Scenario
import com.example.model.SessionSummaryRecord
import com.example.model.SuggestedReply
import com.example.model.VoiceAccent
import com.example.model.XpBreakdown
import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.MissionProgress
import com.falaup.dialogue.contract.MissionStatus
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class PendingRetryTurn(
    val turnId: String,
    val text: String,
    val source: InputSource
)

data class RoleplayUiState(
    val sessionId: String = "",
    val scenario: Scenario? = null,
    val isDailyChallenge: Boolean = false,
    val accent: VoiceAccent = VoiceAccent.US,
    val speechRate: Float = 1.0f,
    val autoPlayAudio: Boolean = true,
    val messages: List<ChatMessage> = emptyList(),
    val missions: List<MissionState> = emptyList(),
    val inputText: String = "",
    val inputMode: InputMode = InputMode.VOICE,
    val isSending: Boolean = false,
    val showSuggestions: Boolean = false,
    val currentSuggestions: List<SuggestedReply> = emptyList(),
    val shouldSuggestWrapUp: Boolean = false,
    val isSessionFinished: Boolean = false,
    val guidedModeRecommended: Boolean = false,
    val consecutiveFailures: Int = 0,
    val expandedTipIds: Set<String> = emptySet(),
    val translatedMessageIds: Set<String> = emptySet(),
    val savedEnglishLower: Set<String> = emptySet(),
    val missionCelebrationText: String? = null,
    val missionBannerIsRevocation: Boolean = false,
    val isEvaluating: Boolean = false,
    val completedRecord: SessionSummaryRecord? = null,
    val xpBreakdown: XpBreakdown? = null,
    val errorMessage: String? = null,
    val pendingRetryTurn: PendingRetryTurn? = null,
    val isPlaceholderAi: Boolean = false,
    val pendingAutoSpeakMessage: ChatMessage? = null
) {
    val userTurnCount: Int
        get() = messages.count { it.isUser }

    val completedMissionCount: Int
        get() = missions.count { it.completed && it.required }

    val requiredMissionCount: Int
        get() = missions.count { it.required }.takeIf { it > 0 } ?: missions.size
}

class RoleplayViewModel(
    private val packLoader: AssetScenarioPackLoader,
    private val sessionRepository: DialogueSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RoleplayUiState())
    val uiState: StateFlow<RoleplayUiState> = _uiState.asStateFlow()

    private val _activeDraft = MutableStateFlow<ActiveDraftInfo?>(null)
    val activeDraft: StateFlow<ActiveDraftInfo?> = _activeDraft.asStateFlow()

    private var activeCompiledScenario: CompiledScenario? = null
    private var activeJob: Job? = null

    fun checkActiveDraft(scenarioId: String) {
        viewModelScope.launch {
            val draft = withContext(Dispatchers.IO) {
                runCatching { sessionRepository.findActiveDraft(scenarioId) }.getOrNull()
            }
            _activeDraft.value = draft
        }
    }

    fun startSession(
        scenario: Scenario,
        accent: VoiceAccent,
        speechRate: Float,
        autoPlayAudio: Boolean,
        isDailyChallenge: Boolean,
        initialSavedPhrasesLower: Set<String>
    ) {
        activeJob?.cancel()
        _uiState.value = RoleplayUiState(
            scenario = scenario,
            isDailyChallenge = isDailyChallenge,
            accent = accent,
            speechRate = speechRate,
            autoPlayAudio = autoPlayAudio,
            inputMode = InputMode.VOICE,
            savedEnglishLower = initialSavedPhrasesLower,
            isSending = true
        )
        activeJob = viewModelScope.launch {
            try {
                val (compiled, loaded) = withContext(Dispatchers.IO) {
                    val comp = packLoader.loadScenario(scenario.id)
                    val sess = sessionRepository.startNewSession(
                        compiled = comp,
                        accent = accent,
                        speechRate = speechRate,
                        isDailyChallenge = isDailyChallenge
                    )
                    comp to sess
                }
                activeCompiledScenario = compiled
                _activeDraft.value = null
                val openingMsg = loaded.messages.lastOrNull { !it.isUser }
                applyLoadedSession(
                    catalogScenario = scenario,
                    loaded = loaded,
                    autoPlayAudio = autoPlayAudio,
                    savedLower = initialSavedPhrasesLower,
                    autoSpeak = if (autoPlayAudio) openingMsg else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSending = false,
                    errorMessage = e.localizedMessage ?: "Falha ao carregar cenário offline."
                )
            }
        }
    }

    fun resumeSession(
        sessionId: String,
        scenario: Scenario,
        autoPlayAudio: Boolean,
        initialSavedPhrasesLower: Set<String>,
        fallbackAccent: VoiceAccent,
        fallbackSpeechRate: Float,
        isDailyChallenge: Boolean
    ) {
        activeJob?.cancel()
        _uiState.value = RoleplayUiState(
            scenario = scenario,
            isDailyChallenge = isDailyChallenge,
            accent = fallbackAccent,
            speechRate = fallbackSpeechRate,
            autoPlayAudio = autoPlayAudio,
            savedEnglishLower = initialSavedPhrasesLower,
            isSending = true
        )
        activeJob = viewModelScope.launch {
            try {
                val (compiled, loaded) = withContext(Dispatchers.IO) {
                    val comp = packLoader.loadScenario(scenario.id)
                    val resumed = sessionRepository.resumeSession(sessionId, comp)
                        ?: sessionRepository.startNewSession(
                            compiled = comp,
                            accent = fallbackAccent,
                            speechRate = fallbackSpeechRate,
                            isDailyChallenge = isDailyChallenge
                        )
                    comp to resumed
                }
                activeCompiledScenario = compiled
                _activeDraft.value = null
                applyLoadedSession(
                    catalogScenario = scenario,
                    loaded = loaded,
                    autoPlayAudio = autoPlayAudio,
                    savedLower = initialSavedPhrasesLower,
                    autoSpeak = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSending = false,
                    errorMessage = e.localizedMessage ?: "Não foi possível retomar a sessão salva."
                )
            }
        }
    }

    fun cancelActiveWork() {
        activeJob?.cancel()
        activeJob = null
    }

    fun discardAndAbandonCurrentSession() {
        val currentId = _uiState.value.sessionId
        activeJob?.cancel()
        activeJob = null
        if (currentId.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { sessionRepository.abandonSession(currentId) }
            }
        }
        _activeDraft.value = null
    }

    fun consumePendingAutoSpeak() {
        _uiState.value = _uiState.value.copy(pendingAutoSpeakMessage = null)
    }

    fun setInputText(text: String) {
        _uiState.value = _uiState.value.copy(inputText = text, errorMessage = null)
    }

    fun toggleInputMode() {
        val next = if (_uiState.value.inputMode == InputMode.VOICE) InputMode.TEXT else InputMode.VOICE
        _uiState.value = _uiState.value.copy(inputMode = next)
    }

    fun setInputMode(mode: InputMode) {
        _uiState.value = _uiState.value.copy(inputMode = mode)
    }

    fun toggleSpeechRate() {
        val next = if (_uiState.value.speechRate < 0.9f) 1.0f else 0.75f
        _uiState.value = _uiState.value.copy(speechRate = next)
    }

    fun toggleSuggestions() {
        _uiState.value = _uiState.value.copy(showSuggestions = !_uiState.value.showSuggestions)
    }

    fun toggleTipExpanded(messageId: String) {
        val current = _uiState.value.expandedTipIds
        val updated = if (messageId in current) current - messageId else current + messageId
        _uiState.value = _uiState.value.copy(expandedTipIds = updated)
    }

    fun toggleTranslation(messageId: String) {
        val current = _uiState.value.translatedMessageIds
        val updated = if (messageId in current) current - messageId else current + messageId
        _uiState.value = _uiState.value.copy(translatedMessageIds = updated)
    }

    fun dismissMissionCelebration() {
        _uiState.value = _uiState.value.copy(
            missionCelebrationText = null,
            missionBannerIsRevocation = false
        )
    }

    fun retryPendingTurn() {
        val pending = _uiState.value.pendingRetryTurn ?: return
        sendUserMessageInternal(pending.text, pending.source, pending.turnId)
    }

    fun sendUserMessage(rawText: String, source: InputSource = InputSource.TYPED) {
        val clean = rawText.trim()
        if (clean.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Digite ou fale uma frase antes de enviar.")
            return
        }
        sendUserMessageInternal(clean, source, turnId = "t_${UUID.randomUUID()}")
    }

    private fun sendUserMessageInternal(rawText: String, source: InputSource, turnId: String) {
        val state = _uiState.value
        val compiled = activeCompiledScenario ?: return
        val sessionId = state.sessionId
        if (sessionId.isBlank() || state.isSending || state.isEvaluating) return

        _uiState.value = state.copy(
            isSending = true,
            showSuggestions = false,
            errorMessage = null,
            pendingRetryTurn = null
        )

        val expectedSessionId = sessionId
        activeJob = viewModelScope.launch {
            try {
                val persisted = withContext(Dispatchers.IO) {
                    sessionRepository.executeTurnAtomically(
                        sessionId = expectedSessionId,
                        compiled = compiled,
                        input = TurnInput(turnId = turnId, text = rawText, source = source)
                    )
                }
                // Discard stale callback if user switched sessions while awaiting disk
                if (_uiState.value.sessionId != expectedSessionId) return@launch

                when (persisted) {
                    is PersistedTurnOutcome.Rejected -> {
                        _uiState.value = _uiState.value.copy(
                            isSending = false,
                            errorMessage = persisted.messagePt,
                            inputText = rawText
                        )
                    }
                    is PersistedTurnOutcome.Applied -> {
                        val loaded = persisted.session
                        val finished = loaded.engineState.status == SessionStatus.COMPLETED
                        val failures = loaded.engineState.consecutiveFailures
                        val autoExpandSuggestions = !finished && failures >= 2
                        val (bannerText, isRevocation) = when {
                            persisted.newlyRevokedTitlesPt.isNotEmpty() ->
                                "Objetivo revogado: ${persisted.newlyRevokedTitlesPt.first()}" to true
                            persisted.newlyAchievedTitlesPt.isNotEmpty() ->
                                "Objetivo cumprido: ${persisted.newlyAchievedTitlesPt.first()}" to false
                            else -> null to false
                        }
                        val speakMsg = if (
                            _uiState.value.autoPlayAudio &&
                            persisted.assistantMessage != null &&
                            !persisted.wasIdempotentReplay &&
                            persisted.turnResult.outcome != TurnOutcome.ALREADY_FINISHED
                        ) {
                            persisted.assistantMessage
                        } else null

                        _uiState.value = _uiState.value.copy(
                            messages = loaded.messages,
                            missions = loaded.engineState.missionStates.toUiMissions(),
                            inputText = "",
                            isSending = false,
                            showSuggestions = autoExpandSuggestions,
                            currentSuggestions = loaded.suggestions,
                            shouldSuggestWrapUp = finished,
                            isSessionFinished = finished,
                            guidedModeRecommended = loaded.guidedModeRecommended,
                            consecutiveFailures = failures,
                            missionCelebrationText = bannerText,
                            missionBannerIsRevocation = isRevocation,
                            errorMessage = null,
                            pendingRetryTurn = null,
                            pendingAutoSpeakMessage = speakMsg
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value.sessionId != expectedSessionId) return@launch
                _uiState.value = _uiState.value.copy(
                    isSending = false,
                    errorMessage = "Falha ao salvar turno localmente. Toque em tentar novamente (sem duplicar).",
                    pendingRetryTurn = PendingRetryTurn(turnId, rawText, source)
                )
            }
        }
    }

    fun markPhraseSavedLocally(englishText: String) {
        _uiState.value = _uiState.value.copy(
            savedEnglishLower = _uiState.value.savedEnglishLower + englishText.trim().lowercase()
        )
    }

    fun finishAndEvaluate(onReady: (SessionSummaryRecord, XpBreakdown) -> Unit) {
        val state = _uiState.value
        val catalogScenario = state.scenario ?: return
        val compiled = activeCompiledScenario ?: return
        val sessionId = state.sessionId
        if (sessionId.isBlank() || state.isSending || state.isEvaluating) return

        _uiState.value = state.copy(isEvaluating = true, errorMessage = null)

        val expectedSessionId = sessionId
        activeJob = viewModelScope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    sessionRepository.completeSessionIdempotently(
                        sessionId = expectedSessionId,
                        catalogScenario = catalogScenario,
                        compiled = compiled
                    )
                }
                if (_uiState.value.sessionId != expectedSessionId) return@launch
                _activeDraft.value = null
                _uiState.value = _uiState.value.copy(
                    isEvaluating = false,
                    completedRecord = outcome.record,
                    xpBreakdown = outcome.xpBreakdown
                )
                onReady(outcome.record, outcome.xpBreakdown)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value.sessionId != expectedSessionId) return@launch
                _uiState.value = _uiState.value.copy(
                    isEvaluating = false,
                    errorMessage = e.localizedMessage ?: "Erro ao finalizar e salvar sessão."
                )
            }
        }
    }

    private fun applyLoadedSession(
        catalogScenario: Scenario,
        loaded: LoadedDialogueSession,
        autoPlayAudio: Boolean,
        savedLower: Set<String>,
        autoSpeak: ChatMessage?
    ) {
        val finished = loaded.engineState.status == SessionStatus.COMPLETED
        _uiState.value = RoleplayUiState(
            sessionId = loaded.sessionId,
            scenario = catalogScenario,
            isDailyChallenge = loaded.isDailyChallenge,
            accent = loaded.accent,
            speechRate = loaded.speechRate,
            autoPlayAudio = autoPlayAudio,
            messages = loaded.messages,
            missions = loaded.engineState.missionStates.toUiMissions(),
            inputMode = InputMode.VOICE,
            isSending = false,
            showSuggestions = !finished && loaded.engineState.consecutiveFailures >= 2,
            currentSuggestions = loaded.suggestions,
            shouldSuggestWrapUp = finished,
            isSessionFinished = finished,
            guidedModeRecommended = loaded.guidedModeRecommended,
            consecutiveFailures = loaded.engineState.consecutiveFailures,
            savedEnglishLower = savedLower,
            isPlaceholderAi = false,
            pendingAutoSpeakMessage = autoSpeak
        )
    }

    private fun List<MissionProgress>.toUiMissions(): List<MissionState> =
        mapIndexed { idx, mp ->
            MissionState(
                index = idx,
                id = mp.id,
                titlePt = mp.titlePt,
                required = mp.required,
                completed = mp.status == MissionStatus.ACHIEVED,
                revoked = mp.status == MissionStatus.REVOKED
            )
        }

    class Factory(
        private val packLoader: AssetScenarioPackLoader,
        private val sessionRepository: DialogueSessionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoleplayViewModel(packLoader, sessionRepository) as T
        }
    }
}
