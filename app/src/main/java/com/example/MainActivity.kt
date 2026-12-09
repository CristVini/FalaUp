package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.RewardedAdProviderFactory
import com.example.data.GamificationRules
import com.example.data.ProgressRepository
import com.example.data.ScenarioCatalog
import com.example.data.dialogue.AssetScenarioPackLoader
import com.example.data.dialogue.DialogueSessionRepository
import com.example.data.energy.EnergyRepository
import com.example.data.local.FalaUpDatabase
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import com.example.model.AppUniverse
import com.example.model.MainTab
import com.example.model.Scenario
import com.example.model.SessionSummaryRecord
import com.example.model.XpBreakdown
import com.example.ui.components.EnergyRechargeSheet
import com.example.ui.components.EnergyRewardFeedback
import com.example.ui.components.FloatingFluidNavDock
import com.example.ui.components.FluidNavItem
import com.example.ui.components.InsufficientEnergySheet
import com.example.ui.components.LevelUpEnergyCelebration
import com.example.ui.components.UniverseBackdrop
import com.example.ui.components.UniversePickerDialog
import com.example.ui.screens.BriefingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoleplayScreen
import com.example.ui.screens.ScenariosScreen
import com.example.ui.screens.SessionSummaryScreen
import com.example.ui.theme.FalaUpTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.RoleplayViewModel
import com.example.voice.VoiceController
import kotlinx.coroutines.delay

private sealed interface AppDestination {
    data object Shell : AppDestination
    data class Briefing(val scenario: Scenario, val isDailyChallenge: Boolean) : AppDestination
    data object Roleplay : AppDestination
    data class Summary(
        val record: SessionSummaryRecord,
        val xpBreakdown: XpBreakdown?
    ) : AppDestination
}

class MainActivity : ComponentActivity() {

    private lateinit var voiceController: VoiceController
    private lateinit var energyRepository: EnergyRepository
    private lateinit var progressRepository: ProgressRepository
    private lateinit var packLoader: AssetScenarioPackLoader
    private lateinit var sessionRepository: DialogueSessionRepository
    private var mainViewModelRef: MainViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = FalaUpDatabase.getInstance(applicationContext)
        energyRepository = EnergyRepository(db)
        progressRepository = ProgressRepository(db, energyRepository)
        packLoader = AssetScenarioPackLoader(applicationContext.assets)
        val feedbackRegistry = runCatching { packLoader.loadFeedbackRegistry() }
            .getOrElse { com.falaup.dialogue.feedback.FeedbackRuleRegistry.defaultBuiltIn() }
        val dialogueEngine = RuleBasedDialogueEngine(feedbackRegistry)
        sessionRepository = DialogueSessionRepository(db, dialogueEngine, energyRepository)
        val rewardedAdProvider = RewardedAdProviderFactory.create()
        voiceController = VoiceController(applicationContext)

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(progressRepository, energyRepository, rewardedAdProvider)
            )
            val roleplayViewModel: RoleplayViewModel = viewModel(
                factory = RoleplayViewModel.Factory(packLoader, sessionRepository)
            )
            mainViewModelRef = mainViewModel

            FalaUpAppRoot(
                mainViewModel = mainViewModel,
                roleplayViewModel = roleplayViewModel,
                voiceController = voiceController
            )
        }
    }

    override fun onResume() {
        super.onResume()
        mainViewModelRef?.refreshEnergyState(showGainBanner = true)
    }

    override fun onStop() {
        super.onStop()
        if (::voiceController.isInitialized) {
            voiceController.stopSpeaking()
            voiceController.cancelListening()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainViewModelRef = null
        if (::voiceController.isInitialized) {
            voiceController.release()
        }
    }
}

@Composable
private fun buildNavItems(universe: AppUniverse): List<FluidNavItem> {
    val (homeSelected, homeUnselected) = when (universe) {
        AppUniverse.HEROES -> Icons.Rounded.AutoStories to Icons.Outlined.AutoStories
        AppUniverse.RPG -> Icons.Rounded.Map to Icons.Outlined.Map
        AppUniverse.SPACE -> Icons.Rounded.LiveTv to Icons.Outlined.LiveTv
    }
    return listOf(
        FluidNavItem(MainTab.HOME, universe.homeTabLabelPt, homeSelected, homeUnselected, "nav_home"),
        FluidNavItem(MainTab.SCENARIOS, stringResource(R.string.nav_scenarios), Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_scenarios"),
        FluidNavItem(MainTab.NOTEBOOK, universe.notebookLabelPt, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_notebook"),
        FluidNavItem(MainTab.PROFILE, stringResource(R.string.nav_profile), Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_profile")
    )
}

@Composable
private fun FalaUpAppRoot(
    mainViewModel: MainViewModel,
    roleplayViewModel: RoleplayViewModel,
    voiceController: VoiceController
) {
    val profile by mainViewModel.profile.collectAsStateWithLifecycle()
    val sessions by mainViewModel.sessions.collectAsStateWithLifecycle()
    val bestScores by mainViewModel.bestScoreByScenario.collectAsStateWithLifecycle()
    val savedPhrases by mainViewModel.savedPhrases.collectAsStateWithLifecycle()
    val filterState by mainViewModel.filterState.collectAsStateWithLifecycle()
    val toastMessage by mainViewModel.toastMessage.collectAsStateWithLifecycle()
    val energyWallet by mainViewModel.energyWallet.collectAsStateWithLifecycle()
    val rewardedAdState by mainViewModel.rewardedAdState.collectAsStateWithLifecycle()
    val energyFeedback by mainViewModel.energyFeedback.collectAsStateWithLifecycle()
    val pendingLevelUp by mainViewModel.pendingLevelUp.collectAsStateWithLifecycle()
    val missionCost by mainViewModel.missionCostDisplay.collectAsStateWithLifecycle()
    val roleplayState by roleplayViewModel.uiState.collectAsStateWithLifecycle()
    val activeDraft by roleplayViewModel.activeDraft.collectAsStateWithLifecycle()
    val voiceState by voiceController.state.collectAsStateWithLifecycle()

    val savedLowerSet = remember(savedPhrases) {
        savedPhrases.map { it.englishText.trim().lowercase() }.toSet()
    }

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var destination by remember { mutableStateOf<AppDestination>(AppDestination.Shell) }
    var showUniversePicker by remember { mutableStateOf(false) }
    var showEnergySheet by remember { mutableStateOf(false) }
    var insufficientCostToShow by remember { mutableStateOf<Int?>(null) }
    var nowWallMs by remember { mutableStateOf(System.currentTimeMillis()) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Lightweight UI countdown tick ONLY when wallet is actively recharging
    LaunchedEffect(energyWallet.isFull, energyWallet.nextRechargeAtMs) {
        nowWallMs = System.currentTimeMillis()
        val targetNext = energyWallet.nextRechargeAtMs
        if (!energyWallet.isFull && targetNext != null) {
            while (true) {
                delay(1_000L)
                val current = System.currentTimeMillis()
                nowWallMs = current
                if (current >= targetNext) {
                    mainViewModel.refreshEnergyState(showGainBanner = destination !is AppDestination.Roleplay)
                    break
                }
            }
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.consumeToast()
        }
    }

    LaunchedEffect(energyFeedback) {
        if (energyFeedback != null) {
            delay(3_500L)
            mainViewModel.consumeEnergyFeedback()
        }
    }

    FalaUpTheme(
        universe = profile.universe,
        themePreference = profile.themePreference
    ) {
        val isFirstTimePicker = !profile.hasChosenUniverse && destination is AppDestination.Shell

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = destination,
                contentKey = { it::class },
                transitionSpec = {
                    val enteringSubScreen = targetState !is AppDestination.Shell
                    val anim = tween<Float>(durationMillis = 320, easing = FastOutSlowInEasing)
                    if (enteringSubScreen) {
                        (fadeIn(anim) +
                            scaleIn(initialScale = 0.94f, animationSpec = anim) +
                            slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                            (fadeOut(tween(220)) + scaleOut(targetScale = 0.96f, animationSpec = tween(260)))
                    } else {
                        (fadeIn(anim) + scaleIn(initialScale = 0.96f, animationSpec = anim)) togetherWith
                            (fadeOut(tween(220)) +
                                scaleOut(targetScale = 0.94f, animationSpec = tween(240)) +
                                slideOutVertically(tween(240)) { it / 18 })
                    }
                },
                label = "dest_fluid_3d"
            ) { dest ->
                when (dest) {
                    is AppDestination.Shell -> {
                        AdaptiveMainShell(
                            universe = profile.universe,
                            activeTab = activeTab,
                            onSelectTab = { tab ->
                                voiceController.stopSpeaking()
                                activeTab = tab
                            },
                            snackbarHostState = snackbarHostState
                        ) { innerPadding ->
                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    val dir = if (forward) 1 else -1
                                    (fadeIn(tween(250, easing = FastOutSlowInEasing)) +
                                        scaleIn(initialScale = 0.972f, animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { dir * it / 16 }) togetherWith
                                        (fadeOut(tween(170)) +
                                            scaleOut(targetScale = 0.982f, animationSpec = tween(180)) +
                                            slideOutHorizontally(tween(190)) { -dir * it / 20 })
                                },
                                label = "tab_fluid_3d"
                            ) { tab ->
                                when (tab) {
                            MainTab.HOME -> HomeScreen(
                                profile = profile,
                                dailyChallenge = mainViewModel.dailyChallenge,
                                bestScores = bestScores,
                                lastSession = sessions.firstOrNull(),
                                energyWallet = energyWallet,
                                nowWallMs = nowWallMs,
                                onOpenEnergySheet = {
                                    mainViewModel.prepareRewardedAd()
                                    showEnergySheet = true
                                },
                                onOpenScenario = { scenario, isDaily ->
                                    destination = AppDestination.Briefing(scenario, isDaily)
                                },
                                onSelectCategory = { cat ->
                                    mainViewModel.selectCategoryFilter(cat)
                                    activeTab = MainTab.SCENARIOS
                                },
                                onOpenUniversePicker = { showUniversePicker = true },
                                onOpenSessionRecord = { record ->
                                    destination = AppDestination.Summary(record, xpBreakdown = null)
                                },
                                contentPadding = innerPadding
                            )

                            MainTab.SCENARIOS -> ScenariosScreen(
                                scenarios = mainViewModel.scenarios,
                                filterState = filterState,
                                dailyChallengeId = mainViewModel.dailyChallenge.id,
                                bestScores = bestScores,
                                universe = profile.universe,
                                energyWallet = energyWallet,
                                nowWallMs = nowWallMs,
                                onOpenEnergySheet = {
                                    mainViewModel.prepareRewardedAd()
                                    showEnergySheet = true
                                },
                                onSelectCategory = mainViewModel::selectCategoryFilter,
                                onSelectLevel = mainViewModel::selectLevelFilter,
                                onSearchChange = mainViewModel::updateSearchQuery,
                                onClearFilters = mainViewModel::clearFilters,
                                onOpenScenario = { scenario, isDaily ->
                                    destination = AppDestination.Briefing(scenario, isDaily)
                                },
                                contentPadding = innerPadding
                            )

                            MainTab.NOTEBOOK -> NotebookScreen(
                                universe = profile.universe,
                                phrases = savedPhrases,
                                sessions = sessions,
                                accent = profile.accent,
                                speakingId = voiceState.speakingId,
                                onSpeak = voiceController::speak,
                                onToggleMastered = { phrase -> mainViewModel.togglePhraseMastered(phrase) },
                                onDeletePhrase = mainViewModel::deletePhrase,
                                onOpenSession = { record ->
                                    destination = AppDestination.Summary(record, xpBreakdown = null)
                                },
                                onExploreScenarios = {
                                    mainViewModel.clearFilters()
                                    activeTab = MainTab.SCENARIOS
                                },
                                contentPadding = innerPadding
                            )

                            MainTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                savedPhrasesCount = savedPhrases.size,
                                energyWallet = energyWallet,
                                nowWallMs = nowWallMs,
                                onOpenEnergySheet = {
                                    mainViewModel.prepareRewardedAd()
                                    showEnergySheet = true
                                },
                                onUpdateName = mainViewModel::updateDisplayName,
                                onUpdateUniverse = { chosen -> mainViewModel.updateUniverse(chosen) },
                                onUpdateDailyGoal = mainViewModel::updateDailyGoal,
                                onUpdatePreferredLevel = mainViewModel::updatePreferredLevel,
                                onUpdateVoice = mainViewModel::updateVoicePreferences,
                                onUpdateTheme = mainViewModel::updateTheme,
                                contentPadding = innerPadding
                            )
                        }
                            }
                    }
                }

                is AppDestination.Briefing -> {
                    val draftForScenario = activeDraft?.takeIf {
                        it.scenarioId == dest.scenario.id && it.userTurnsCount > 0
                    }
                    LaunchedEffect(dest.scenario.id) {
                        roleplayViewModel.checkActiveDraft(dest.scenario.id)
                    }
                    LaunchedEffect(dest.scenario.id, dest.isDailyChallenge, draftForScenario) {
                        mainViewModel.refreshMissionCost(
                            isDailyChallenge = dest.isDailyChallenge,
                            hasResumableDraft = draftForScenario != null
                        )
                    }
                    BriefingScreen(
                        scenario = dest.scenario,
                        isDailyChallenge = dest.isDailyChallenge,
                        defaultAccent = profile.accent,
                        defaultSpeechRate = profile.speechRate,
                        speakingId = voiceState.speakingId,
                        activeDraft = draftForScenario,
                        universe = profile.universe,
                        energyWallet = energyWallet,
                        missionCost = missionCost,
                        nowWallMs = nowWallMs,
                        isStartingSession = roleplayState.isSending,
                        onOpenEnergySheet = {
                            mainViewModel.prepareRewardedAd()
                            showEnergySheet = true
                        },
                        onSpeak = voiceController::speak,
                        onBack = {
                            voiceController.stopSpeaking()
                            destination = AppDestination.Shell
                        },
                        onResumeConversation = { draftSessionId ->
                            voiceController.stopSpeaking()
                            roleplayViewModel.resumeSession(
                                sessionId = draftSessionId,
                                scenario = dest.scenario,
                                autoPlayAudio = profile.autoPlayAudio,
                                initialSavedPhrasesLower = savedLowerSet,
                                fallbackAccent = profile.accent,
                                fallbackSpeechRate = profile.speechRate,
                                isDailyChallenge = dest.isDailyChallenge,
                                onResumed = {
                                    destination = AppDestination.Roleplay
                                },
                                onResumeUnavailable = { msg ->
                                    mainViewModel.showTransientMessage(msg)
                                    mainViewModel.refreshMissionCost(dest.isDailyChallenge, false)
                                }
                            )
                        },
                        onStartConversation = { chosenAccent, chosenRate ->
                            voiceController.stopSpeaking()
                            roleplayViewModel.startSession(
                                scenario = dest.scenario,
                                accent = chosenAccent,
                                speechRate = chosenRate,
                                autoPlayAudio = profile.autoPlayAudio,
                                isDailyChallenge = dest.isDailyChallenge,
                                initialSavedPhrasesLower = savedLowerSet,
                                onStarted = {
                                    destination = AppDestination.Roleplay
                                },
                                onInsufficientEnergy = { insufficient ->
                                    mainViewModel.prepareRewardedAd()
                                    insufficientCostToShow = insufficient.requiredCost
                                },
                                onPreCreationError = { msg ->
                                    mainViewModel.showTransientMessage(msg)
                                }
                            )
                        }
                    )
                }

                is AppDestination.Roleplay -> {
                    RoleplayScreen(
                        uiState = roleplayState,
                        voiceState = voiceState,
                        onSendTypedMessage = roleplayViewModel::sendTypedAccessibilityMessage,
                        onConfirmVoiceDraft = { _, matchResult ->
                            val confirmed = voiceController.prepareSend()
                            if (confirmed != null) {
                                roleplayViewModel.confirmAndSendVoiceDraft(
                                    draft = confirmed,
                                    matchResult = matchResult,
                                    onApplied = { voiceController.markSendSucceeded() },
                                    onFailed = { errMsg -> voiceController.markSendFailed(errMsg) }
                                )
                            }
                        },
                        onEvaluateVoiceDraftMatch = roleplayViewModel::evaluateVoiceDraftMatch,
                        onRetryPendingTurn = roleplayViewModel::retryPendingTurn,
                        onInputTextChange = roleplayViewModel::setInputText,
                        onToggleInputMode = roleplayViewModel::toggleInputMode,
                        onSetInputMode = roleplayViewModel::setInputMode,
                        onSwitchConversationMode = roleplayViewModel::switchConversationMode,
                        onSelectGuidedPhrase = { phrase ->
                            roleplayViewModel.selectGuidedPhrase(phrase)
                            voiceController.selectGuidedReference(
                                phraseEn = phrase?.english,
                                translationPt = phrase?.portuguese,
                                sessionId = roleplayState.sessionId,
                                turnRevision = roleplayState.userTurnCount
                            )
                        },
                        onToggleAssistedExamples = roleplayViewModel::toggleFullExamplesInAssisted,
                        onToggleSpeed = roleplayViewModel::toggleSpeechRate,
                        onToggleSuggestions = roleplayViewModel::toggleSuggestions,
                        onToggleTip = roleplayViewModel::toggleTipExpanded,
                        onToggleTranslation = roleplayViewModel::toggleTranslation,
                        onDismissCelebration = roleplayViewModel::dismissMissionCelebration,
                        onSpeak = voiceController::speak,
                        onStopSpeaking = voiceController::stopSpeaking,
                        onSyncVoiceContext = voiceController::syncSessionTurnContext,
                        onStartListening = { accent, sessionId, turnRev, exp, expPt, biasing ->
                            voiceController.startListening(
                                accent = accent,
                                sessionId = sessionId,
                                turnRevision = turnRev,
                                expectedPhrase = exp,
                                expectedTranslationPt = expPt,
                                biasingPhrases = biasing
                            )
                        },
                        onFinishListeningAndWaitForFinal = {
                            voiceController.finishListeningAndWaitForFinal()
                        },
                        onCancelListening = { voiceController.cancelListening() },
                        onDraftTextChange = voiceController::updateDraftText,
                        onSelectAlternative = voiceController::selectAlternativeHypothesis,
                        onDiscardVoiceDraft = { voiceController.discardDraft() },
                        onClearVoiceError = voiceController::clearError,
                        onSavePhrase = { en, pt, note, cat, src ->
                            mainViewModel.savePhrase(en, pt, note, cat, src)
                            roleplayViewModel.markPhraseSavedLocally(en)
                        },
                        onConsumeAutoSpeak = roleplayViewModel::consumePendingAutoSpeak,
                        onFinishAndEvaluate = {
                            voiceController.stopSpeaking()
                            voiceController.cancelListening(keepGuidedSelection = false)
                            roleplayViewModel.finishAndEvaluate { record, breakdown, levelUpOutcome ->
                                mainViewModel.onConfirmedLevelUp(levelUpOutcome)
                                destination = AppDestination.Summary(record, breakdown)
                            }
                        },
                        onDiscardAndExit = {
                            voiceController.stopSpeaking()
                            voiceController.cancelListening(keepGuidedSelection = false)
                            roleplayViewModel.discardAndAbandonCurrentSession()
                            destination = AppDestination.Shell
                        }
                    )
                }

                is AppDestination.Summary -> {
                    SessionSummaryScreen(
                        record = dest.record,
                        universe = profile.universe,
                        xpBreakdown = dest.xpBreakdown,
                        currentStreak = GamificationRules.effectiveStreak(profile),
                        savedEnglishLower = savedLowerSet,
                        accent = profile.accent,
                        onSpeak = voiceController::speak,
                        onSavePhrase = { en, pt, note, cat, src ->
                            mainViewModel.savePhrase(en, pt, note, cat, src)
                        },
                        onPracticeAgain = {
                            voiceController.stopSpeaking()
                            val scenario = ScenarioCatalog.findById(dest.record.scenarioId)
                            if (scenario != null) {
                                destination = AppDestination.Briefing(
                                    scenario = scenario,
                                    isDailyChallenge = scenario.id == mainViewModel.dailyChallenge.id
                                )
                            } else {
                                destination = AppDestination.Shell
                            }
                        },
                        onDone = {
                            voiceController.stopSpeaking()
                            activeTab = MainTab.HOME
                            destination = AppDestination.Shell
                        }
                    )
                }
            }
            }

            if (destination !is AppDestination.Roleplay) {
                EnergyRewardFeedback(
                    event = energyFeedback,
                    universe = profile.universe,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 40.dp)
                )
            }

            if (destination !is AppDestination.Shell) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 88.dp)
                )
            }

            if (isFirstTimePicker || showUniversePicker) {
                UniversePickerDialog(
                    currentUniverse = profile.universe,
                    isFirstTime = isFirstTimePicker && !showUniversePicker,
                    onConfirm = { chosen ->
                        mainViewModel.updateUniverse(
                            universe = chosen,
                            showToast = showUniversePicker
                        )
                        showUniversePicker = false
                    },
                    onDismiss = { showUniversePicker = false }
                )
            }

            // Never display energy sheets or ads mid-conversation!
            if (showEnergySheet && destination !is AppDestination.Roleplay) {
                EnergyRechargeSheet(
                    wallet = energyWallet,
                    universe = profile.universe,
                    nowWallMs = nowWallMs,
                    adState = rewardedAdState,
                    isDebugAdSimulation = mainViewModel.isDebugAdSimulation,
                    onWatchRewardedAd = { mainViewModel.watchRewardedAd() },
                    onPracticeVocabulary = {
                        showEnergySheet = false
                        mainViewModel.resetAdIfSafe()
                        destination = AppDestination.Shell
                        activeTab = MainTab.NOTEBOOK
                    },
                    onDismiss = {
                        showEnergySheet = false
                        mainViewModel.resetAdIfSafe()
                    }
                )
            }

            val insufficientCost = insufficientCostToShow
            if (insufficientCost != null && destination !is AppDestination.Roleplay) {
                InsufficientEnergySheet(
                    wallet = energyWallet,
                    universe = profile.universe,
                    nowWallMs = nowWallMs,
                    requiredCost = insufficientCost,
                    adState = rewardedAdState,
                    isDebugAdSimulation = mainViewModel.isDebugAdSimulation,
                    onWatchRewardedAd = { mainViewModel.watchRewardedAd() },
                    onPracticeVocabulary = {
                        insufficientCostToShow = null
                        mainViewModel.resetAdIfSafe()
                        destination = AppDestination.Shell
                        activeTab = MainTab.NOTEBOOK
                    },
                    onDismiss = {
                        insufficientCostToShow = null
                        mainViewModel.resetAdIfSafe()
                    }
                )
            }

            val levelUp = pendingLevelUp
            if (levelUp != null && destination !is AppDestination.Roleplay) {
                LevelUpEnergyCelebration(
                    outcome = levelUp,
                    universe = profile.universe,
                    onDismiss = { mainViewModel.dismissLevelUpCelebration() }
                )
            }
        }
    }
}

@Composable
private fun AdaptiveMainShell(
    universe: AppUniverse,
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable (PaddingValues) -> Unit
) {
    val navItems = buildNavItems(universe)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        if (useRail) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    UniverseBackdrop(
                        universe = universe,
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            navItems.forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { onSelectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp)
                            ) {
                                content(PaddingValues(0.dp))
                            }
                        }
                    }
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = 80.dp)
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    // Single continuous 3D fluid animated backdrop across all 4 tabs
                    UniverseBackdrop(
                        universe = universe,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                    ) {
                        content(
                            PaddingValues(
                                bottom = innerPadding.calculateBottomPadding() + 88.dp
                            )
                        )
                    }
                    FloatingFluidNavDock(
                        universe = universe,
                        items = navItems,
                        activeTab = activeTab,
                        onSelectTab = onSelectTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}
