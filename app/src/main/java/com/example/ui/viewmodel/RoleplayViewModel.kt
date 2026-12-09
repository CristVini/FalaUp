package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ProgressRepository
import com.example.data.ai.AiConversationRepository
import com.example.model.ChatMessage
import com.example.model.InputMode
import com.example.model.MissionState
import com.example.model.Scenario
import com.example.model.SessionSummaryRecord
import com.example.model.SuggestedReply
import com.example.model.VoiceAccent
import com.example.model.XpBreakdown
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class RoleplayUiState(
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
    val expandedTipIds: Set<String> = emptySet(),
    val translatedMessageIds: Set<String> = emptySet(),
    val savedEnglishLower: Set<String> = emptySet(),
    val missionCelebrationText: String? = null,
    val isEvaluating: Boolean = false,
    val completedRecord: SessionSummaryRecord? = null,
    val xpBreakdown: XpBreakdown? = null,
    val errorMessage: String? = null,
    val isPlaceholderAi: Boolean = true,
    val pendingAutoSpeakMessage: ChatMessage? = null
) {
    val userTurnCount: Int
        get() = messages.count { it.isUser }

    val completedMissionCount: Int
        get() = missions.count { it.completed }
}

class RoleplayViewModel(
    private val aiRepository: AiConversationRepository,
    private val progressRepository: ProgressRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RoleplayUiState(isPlaceholderAi = aiRepository.isPlaceholderMode)
    )
    val uiState: StateFlow<RoleplayUiState> = _uiState.asStateFlow()

    fun startSession(
        scenario: Scenario,
        accent: VoiceAccent,
        speechRate: Float,
        autoPlayAudio: Boolean,
        isDailyChallenge: Boolean,
        initialSavedPhrasesLower: Set<String>
    ) {
        val openingMsg = ChatMessage(
            id = "open_${UUID.randomUUID()}",
            isUser = false,
            textEn = scenario.openingLineEn,
            translationPt = scenario.openingLinePt,
            isSampleAi = aiRepository.isPlaceholderMode
        )
        _uiState.value = RoleplayUiState(
            scenario = scenario,
            isDailyChallenge = isDailyChallenge,
            accent = accent,
            speechRate = speechRate,
            autoPlayAudio = autoPlayAudio,
            messages = listOf(openingMsg),
            missions = scenario.missionsPt.mapIndexed { idx, title ->
                MissionState(index = idx, titlePt = title, completed = false)
            },
            inputMode = InputMode.VOICE,
            currentSuggestions = scenario.starterSuggestions,
            savedEnglishLower = initialSavedPhrasesLower,
            isPlaceholderAi = aiRepository.isPlaceholderMode,
            pendingAutoSpeakMessage = if (autoPlayAudio) openingMsg else null
        )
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
        _uiState.value = _uiState.value.copy(missionCelebrationText = null)
    }

    fun sendUserMessage(rawText: String) {
        val state = _uiState.value
        val scenario = state.scenario ?: return
        val clean = rawText.trim()
        if (clean.isBlank() || state.isSending || state.isEvaluating) return

        val userMsgId = "user_${UUID.randomUUID()}"
        val userMsg = ChatMessage(
            id = userMsgId,
            isUser = true,
            textEn = clean
        )
        val updatedMessages = state.messages + userMsg
        val nextTurnNumber = state.userTurnCount + 1

        _uiState.value = state.copy(
            messages = updatedMessages,
            inputText = "",
            isSending = true,
            showSuggestions = false,
            errorMessage = null
        )

        viewModelScope.launch {
            try {
                val alreadyCompleted = state.missions.filter { it.completed }.map { it.index }.toSet()
                val response = aiRepository.generateTurnReply(
                    scenario = scenario,
                    history = updatedMessages,
                    userTextEn = clean,
                    completedMissionIndices = alreadyCompleted,
                    userTurnNumber = nextTurnNumber
                )

                val aiMsg = ChatMessage(
                    id = "ai_${UUID.randomUUID()}",
                    isUser = false,
                    textEn = response.replyEn,
                    translationPt = response.replyPt,
                    isSampleAi = response.isSampleAi
                )

                val messagesWithTip = updatedMessages.map { msg ->
                    if (msg.id == userMsgId) msg.copy(tip = response.userTurnTip) else msg
                } + aiMsg

                val nextMissions = state.missions.map { m ->
                    if (m.index in response.newlyCompletedMissionIndices) m.copy(completed = true) else m
                }

                val celebration = response.newlyCompletedMissionIndices.firstOrNull()?.let { idx ->
                    scenario.missionsPt.getOrNull(idx)?.let { "Missão concluída: $it" }
                }

                _uiState.value = _uiState.value.copy(
                    messages = messagesWithTip,
                    missions = nextMissions,
                    isSending = false,
                    currentSuggestions = response.suggestedReplies,
                    shouldSuggestWrapUp = response.shouldSuggestWrapUp,
                    missionCelebrationText = celebration,
                    pendingAutoSpeakMessage = if (_uiState.value.autoPlayAudio) aiMsg else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSending = false,
                    errorMessage = e.localizedMessage ?: "Não foi possível gerar resposta. Tente novamente."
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
        val scenario = state.scenario ?: return
        if (state.isEvaluating) return

        _uiState.value = state.copy(isEvaluating = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val completedIndices = state.missions.filter { it.completed }.map { it.index }.toSet()
                val evaluation = aiRepository.evaluateSession(
                    scenario = scenario,
                    history = state.messages,
                    completedMissionIndices = completedIndices
                )
                val completedTitles = state.missions.filter { it.completed }.map { it.titlePt }
                val (record, breakdown) = progressRepository.recordCompletedSession(
                    scenario = scenario,
                    evaluation = evaluation,
                    completedMissionTitles = completedTitles,
                    turnCount = state.userTurnCount,
                    isDailyChallenge = state.isDailyChallenge
                )
                _uiState.value = _uiState.value.copy(
                    isEvaluating = false,
                    completedRecord = record,
                    xpBreakdown = breakdown
                )
                onReady(record, breakdown)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isEvaluating = false,
                    errorMessage = e.localizedMessage ?: "Erro ao gerar avaliação."
                )
            }
        }
    }

    class Factory(
        private val aiRepository: AiConversationRepository,
        private val progressRepository: ProgressRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoleplayViewModel(aiRepository, progressRepository) as T
        }
    }
}
