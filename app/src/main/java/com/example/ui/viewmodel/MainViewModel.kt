package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ads.RewardedAdProvider
import com.example.ads.RewardedAdState
import com.example.data.GamificationRules
import com.example.data.ProgressRepository
import com.example.data.ScenarioCatalog
import com.example.data.energy.AdRewardApplyOutcome
import com.example.data.energy.EnergyFeedbackEvent
import com.example.data.energy.EnergyRepository
import com.example.data.energy.EnergyWalletUiState
import com.example.data.energy.LevelUpEnergyOutcome
import com.example.data.energy.MissionCostDisplay
import com.example.model.AppUniverse
import com.example.model.CefrLevel
import com.example.model.SavedPhrase
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.SessionSummaryRecord
import com.example.model.ThemePreference
import com.example.model.UserProfile
import com.example.model.VoiceAccent
import com.falaup.economy.contract.MissionTier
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
    private val progressRepository: ProgressRepository,
    private val energyRepository: EnergyRepository,
    private val rewardedAdProvider: RewardedAdProvider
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

    val energyWallet: StateFlow<EnergyWalletUiState> = energyRepository.walletUiFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = EnergyWalletUiState()
        )

    val rewardedAdState: StateFlow<RewardedAdState> = rewardedAdProvider.state
    val isDebugAdSimulation: Boolean get() = rewardedAdProvider.isDebugSimulated

    private val _filterState = MutableStateFlow(CatalogFilterState())
    val filterState: StateFlow<CatalogFilterState> = _filterState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _energyFeedback = MutableStateFlow<EnergyFeedbackEvent?>(null)
    val energyFeedback: StateFlow<EnergyFeedbackEvent?> = _energyFeedback.asStateFlow()

    private val _pendingLevelUp = MutableStateFlow<LevelUpEnergyOutcome?>(null)
    val pendingLevelUp: StateFlow<LevelUpEnergyOutcome?> = _pendingLevelUp.asStateFlow()

    private val _missionCostDisplay = MutableStateFlow(
        MissionCostDisplay(
            cost = 1,
            tier = MissionTier.STANDARD,
            isFreeDailyAttempt = false,
            isResumeFree = false
        )
    )
    val missionCostDisplay: StateFlow<MissionCostDisplay> = _missionCostDisplay.asStateFlow()

    init {
        viewModelScope.launch {
            progressRepository.ensureProfileInitialized()
            refreshEnergyState(showGainBanner = false)
        }
    }

    fun refreshEnergyState(showGainBanner: Boolean = true) {
        viewModelScope.launch {
            val gained = energyRepository.refreshNaturalRecharge()
            if (showGainBanner && gained > 0) {
                val snap = energyWallet.value
                _energyFeedback.value = EnergyFeedbackEvent.NaturalRecharge(
                    unitsGained = gained,
                    newBalance = snap.balance,
                    maxCapacity = snap.maxCapacity
                )
            }
        }
    }

    fun refreshMissionCost(isDailyChallenge: Boolean, hasResumableDraft: Boolean) {
        viewModelScope.launch {
            _missionCostDisplay.value = energyRepository.evaluateMissionCost(
                tier = MissionTier.STANDARD,
                isDailyChallenge = isDailyChallenge,
                hasResumableDraft = hasResumableDraft
            )
        }
    }

    fun prepareRewardedAd() {
        val currentWallet = energyWallet.value
        if (currentWallet.isFull || currentWallet.remainingAdsToday <= 0) return
        val adState = rewardedAdState.value
        if (adState is RewardedAdState.Idle ||
            adState is RewardedAdState.Cancelled ||
            adState is RewardedAdState.Failed ||
            adState is RewardedAdState.Completed
        ) {
            viewModelScope.launch {
                rewardedAdProvider.loadAd()
            }
        }
    }

    fun watchRewardedAd() {
        val currentWallet = energyWallet.value
        if (currentWallet.isFull) {
            _toastMessage.value = "Sua energia já está no máximo."
            return
        }
        if (currentWallet.remainingAdsToday <= 0) {
            _toastMessage.value = "Você atingiu o limite de ${currentWallet.maxAdsPerDay} anúncios hoje."
            return
        }
        viewModelScope.launch {
            rewardedAdProvider.showAd()
            when (val finalState = rewardedAdProvider.state.value) {
                is RewardedAdState.Completed -> {
                    when (val res = energyRepository.applyRewardedAdGrant(finalState.rewardId)) {
                        is AdRewardApplyOutcome.Applied -> {
                            _energyFeedback.value = EnergyFeedbackEvent.RewardedAdGranted(
                                unitsGained = res.energyAdded,
                                newBalance = res.newBalance,
                                maxCapacity = res.maxCapacity
                            )
                            _toastMessage.value = "+${res.energyAdded} de energia recuperada!"
                        }
                        is AdRewardApplyOutcome.Rejected -> {
                            _toastMessage.value = res.messagePt
                        }
                    }
                }
                is RewardedAdState.Cancelled -> {
                    _toastMessage.value = "Anúncio cancelado. Nenhuma energia adicionada."
                }
                is RewardedAdState.Unavailable -> {
                    _toastMessage.value = finalState.reasonPt
                }
                is RewardedAdState.Failed -> {
                    _toastMessage.value = finalState.reasonPt
                }
                else -> Unit
            }
        }
    }

    fun resetAdIfSafe() {
        val adState = rewardedAdState.value
        if (adState !is RewardedAdState.Showing && adState !is RewardedAdState.Loading) {
            rewardedAdProvider.reset()
        }
    }

    fun onConfirmedLevelUp(outcome: LevelUpEnergyOutcome?) {
        if (outcome != null && !outcome.wasAlreadyProcessed) {
            _pendingLevelUp.value = outcome
        }
    }

    fun dismissLevelUpCelebration() {
        _pendingLevelUp.value = null
    }

    fun consumeEnergyFeedback() {
        _energyFeedback.value = null
    }

    fun notifyTechnicalRefund(unitsRestored: Int, newBalance: Int, maxCapacity: Int) {
        _energyFeedback.value = EnergyFeedbackEvent.TechnicalRefundGranted(
            unitsRestored = unitsRestored,
            newBalance = newBalance,
            maxCapacity = maxCapacity
        )
    }

    fun showTransientMessage(message: String) {
        _toastMessage.value = message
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
            val outcome = progressRepository.setPhraseMastered(
                phraseId = phrase.id,
                mastered = nextMastered,
                awardXp = shouldAward
            )
            if (nextMastered) {
                _toastMessage.value = if (outcome.xpAwarded > 0) {
                    "Frase dominada! +${outcome.xpAwarded} XP"
                } else {
                    "Marcada como dominada!"
                }
            }
            if (outcome.levelUpOutcome != null && !outcome.levelUpOutcome.wasAlreadyProcessed) {
                _pendingLevelUp.value = outcome.levelUpOutcome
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

    class Factory(
        private val repository: ProgressRepository,
        private val energyRepository: EnergyRepository,
        private val rewardedAdProvider: RewardedAdProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, energyRepository, rewardedAdProvider) as T
        }
    }
}
