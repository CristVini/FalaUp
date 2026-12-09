package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GamificationRules
import com.example.data.ProgressRepository
import com.example.data.ScenarioCatalog
import com.example.model.AppUniverse
import com.example.model.CefrLevel
import com.example.model.SavedPhrase
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.SessionSummaryRecord
import com.example.model.ThemePreference
import com.example.model.UserProfile
import com.example.model.VoiceAccent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogFilterState(
    val selectedCategory: ScenarioCategory? = null,
    val selectedLevel: CefrLevel? = null,
    val searchQuery: String = ""
)

class MainViewModel(
    private val progressRepository: ProgressRepository
) : ViewModel() {

    val scenarios: List<Scenario> = ScenarioCatalog.all
    val dailyChallenge: Scenario = GamificationRules.dailyChallengeScenario(scenarios)

    val profile: StateFlow<UserProfile> = progressRepository.profileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserProfile(hasChosenUniverse = true)
        )

    val sessions: StateFlow<List<SessionSummaryRecord>> = progressRepository.sessionsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val bestScoreByScenario: StateFlow<Map<String, Int>> = progressRepository.sessionsFlow
        .map { records ->
            records.groupBy { it.scenarioId }
                .mapValues { (_, list) -> list.maxOf { it.overallScore } }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    val savedPhrases: StateFlow<List<SavedPhrase>> = progressRepository.phrasesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _filterState = MutableStateFlow(CatalogFilterState())
    val filterState: StateFlow<CatalogFilterState> = _filterState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            progressRepository.ensureProfileInitialized()
        }
    }

    fun selectCategoryFilter(category: ScenarioCategory?) {
        _filterState.value = _filterState.value.copy(selectedCategory = category)
    }

    fun selectLevelFilter(level: CefrLevel?) {
        _filterState.value = _filterState.value.copy(selectedLevel = level)
    }

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun clearFilters() {
        _filterState.value = CatalogFilterState()
    }

    fun savePhrase(
        english: String,
        portuguese: String,
        notePt: String,
        category: ScenarioCategory,
        sourceTitlePt: String
    ) {
        viewModelScope.launch {
            val inserted = progressRepository.savePhrase(
                englishText = english,
                portugueseText = portuguese,
                notePt = notePt,
                category = category,
                sourceScenarioTitlePt = sourceTitlePt
            )
            _toastMessage.value = if (inserted) {
                "Frase salva no caderno!"
            } else {
                "Essa frase já está no seu caderno."
            }
        }
    }

    fun togglePhraseMastered(phrase: SavedPhrase, awardXpIfMastering: Boolean = true) {
        viewModelScope.launch {
            val nextMastered = !phrase.mastered
            val shouldAward = nextMastered && awardXpIfMastering && phrase.practiceCount == 0
            progressRepository.setPhraseMastered(phrase.id, nextMastered, awardXp = shouldAward)
            if (nextMastered) {
                _toastMessage.value = if (shouldAward) {
                    "Frase dominada! +${GamificationRules.PHRASE_MASTER_XP} XP"
                } else {
                    "Marcada como dominada!"
                }
            }
        }
    }

    fun deletePhrase(phraseId: Long) {
        viewModelScope.launch {
            progressRepository.deletePhrase(phraseId)
            _toastMessage.value = "Frase removida do caderno."
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            progressRepository.updateDisplayName(name)
            _toastMessage.value = "Nome atualizado!"
        }
    }

    fun updateDailyGoal(goal: Int) {
        viewModelScope.launch {
            progressRepository.updateDailyGoal(goal)
        }
    }

    fun updatePreferredLevel(level: CefrLevel) {
        viewModelScope.launch {
            progressRepository.updatePreferredLevel(level)
        }
    }

    fun updateVoicePreferences(accent: VoiceAccent, rate: Float, autoPlay: Boolean) {
        viewModelScope.launch {
            progressRepository.updateVoicePreferences(accent, rate, autoPlay)
        }
    }

    fun updateTheme(theme: ThemePreference) {
        viewModelScope.launch {
            progressRepository.updateTheme(theme)
        }
    }

    fun updateUniverse(universe: AppUniverse, showToast: Boolean = true) {
        viewModelScope.launch {
            progressRepository.updateUniverse(universe, markChosen = true)
            if (showToast) {
                _toastMessage.value = "Temática ${universe.labelPt} ativada: ${universe.worldNamePt}!"
            }
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    class Factory(private val repository: ProgressRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
