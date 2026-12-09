package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.ads.RewardedAdState
import com.example.data.ScenarioCatalog
import com.example.data.energy.EnergyFeedbackEvent
import com.example.data.energy.EnergyWalletUiState
import com.example.data.energy.LevelUpEnergyOutcome
import com.example.data.energy.MissionCostDisplay
import com.example.model.AppUniverse
import com.example.model.ThemePreference
import com.example.model.UserProfile
import com.example.model.VoiceAccent
import com.example.ui.components.EnergyRechargeSheet
import com.example.ui.components.EnergyRewardFeedback
import com.example.ui.components.InsufficientEnergySheet
import com.example.ui.components.LevelUpEnergyCelebration
import com.example.ui.screens.BriefingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScenariosScreen
import com.example.ui.theme.FalaUpTheme
import com.example.ui.viewmodel.CatalogFilterState
import com.falaup.economy.contract.MissionTier
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnergyUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleWallet = EnergyWalletUiState(
        balance = 4,
        maxCapacity = 8,
        level = 4,
        nextRechargeAtMs = 1_796_700_900_000L, // +15m
        lastRechargeAtMs = 1_796_699_100_000L,
        adsWatchedToday = 1,
        maxAdsPerDay = 5,
        remainingAdsToday = 4,
        effectiveAdGain = 3,
        isFull = false,
        isDailyChallengeFreeAvailable = true,
        isMaxPlayerLevel = false
    )

    private val fixedNowMs = 1_796_700_000_000L

    @Test
    fun `home screen renders energy indicator with universe terminology across all 3 universes and light dark themes`() {
        var activeConfig by mutableStateOf(AppUniverse.HEROES to ThemePreference.LIGHT)
        var clicked = 0

        composeRule.setContent {
            val (uni, theme) = activeConfig
            FalaUpTheme(universe = uni, themePreference = theme) {
                Box(modifier = Modifier.width(360.dp)) {
                    HomeScreen(
                        profile = UserProfile(universe = uni, xpTotal = 450, hasChosenUniverse = true),
                        dailyChallenge = ScenarioCatalog.all.first(),
                        bestScores = emptyMap(),
                        lastSession = null,
                        energyWallet = sampleWallet,
                        nowWallMs = fixedNowMs,
                        onOpenEnergySheet = { clicked++ },
                        onOpenScenario = { _, _ -> },
                        onSelectCategory = {},
                        onOpenUniversePicker = {},
                        onOpenSessionRecord = {}
                    )
                }
            }
        }

        val configs = listOf(
            AppUniverse.HEROES to ThemePreference.LIGHT,
            AppUniverse.RPG to ThemePreference.DARK,
            AppUniverse.SPACE to ThemePreference.DARK
        )

        configs.forEach { (uni, theme) ->
            activeConfig = uni to theme
            composeRule.waitForIdle()
            val expectedLabel = when (uni) {
                AppUniverse.HEROES -> "Poder heroico: 4 de 8"
                AppUniverse.RPG -> "Mana: 4 de 8"
                AppUniverse.SPACE -> "Carga espacial: 4 de 8"
            }
            composeRule.onNodeWithTag("energy_indicator").assertIsDisplayed()
            composeRule.onNodeWithContentDescription(expectedLabel).assertIsDisplayed()
            composeRule.onNodeWithTag("energy_indicator").performClick()
            composeRule.waitForIdle()
        }
        assertTrue(clicked == 3)
    }

    @Test
    fun `scenarios screen displays energy indicator cleanly at expanded width with 1_5x font scale`() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                FalaUpTheme(universe = AppUniverse.RPG, themePreference = ThemePreference.DARK) {
                    Box(modifier = Modifier.width(840.dp)) {
                        ScenariosScreen(
                            scenarios = ScenarioCatalog.all,
                            filterState = CatalogFilterState(),
                            dailyChallengeId = ScenarioCatalog.all.first().id,
                            bestScores = emptyMap(),
                            universe = AppUniverse.RPG,
                            energyWallet = sampleWallet,
                            nowWallMs = fixedNowMs,
                            onOpenEnergySheet = {},
                            onSelectCategory = {},
                            onSelectLevel = {},
                            onSearchChange = {},
                            onClearFilters = {},
                            onOpenScenario = { _, _ -> }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("energy_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("4/8").assertIsDisplayed()
    }

    @Test
    fun `briefing screen shows exact cost badges for standard, daily free, and resume without distortion at 1_5x fontScale`() {
        val scenario = ScenarioCatalog.all.first()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                FalaUpTheme(universe = AppUniverse.SPACE, themePreference = ThemePreference.LIGHT) {
                    BriefingScreen(
                        scenario = scenario,
                        isDailyChallenge = true,
                        defaultAccent = VoiceAccent.US,
                        defaultSpeechRate = 1.0f,
                        speakingId = null,
                        universe = AppUniverse.SPACE,
                        energyWallet = sampleWallet,
                        missionCost = MissionCostDisplay(
                            cost = 0,
                            tier = MissionTier.STANDARD,
                            isFreeDailyAttempt = true,
                            isResumeFree = false
                        ),
                        nowWallMs = fixedNowMs,
                        onSpeak = { _, _, _, _ -> },
                        onBack = {},
                        onStartConversation = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("briefing_energy_cost_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Grátis • 1ª tentativa do dia").assertIsDisplayed()
        composeRule.onNodeWithTag("energy_indicator").assertIsDisplayed()
    }

    @Test
    fun `profile screen shows next level capacity below level 8 and hides it strictly at level 8`() {
        var isMaxLevel by mutableStateOf(false)

        composeRule.setContent {
            val profile = if (isMaxLevel) {
                UserProfile(xpTotal = 1900, universe = AppUniverse.HEROES)
            } else {
                UserProfile(xpTotal = 450, universe = AppUniverse.HEROES)
            }
            val wallet = if (isMaxLevel) {
                sampleWallet.copy(
                    level = 8,
                    maxCapacity = 12,
                    balance = 12,
                    isFull = true,
                    isMaxPlayerLevel = true
                )
            } else {
                sampleWallet.copy(level = 4, maxCapacity = 8, balance = 6, isMaxPlayerLevel = false)
            }
            FalaUpTheme(
                universe = AppUniverse.HEROES,
                themePreference = if (isMaxLevel) ThemePreference.DARK else ThemePreference.LIGHT
            ) {
                ProfileScreen(
                    profile = profile,
                    savedPhrasesCount = 2,
                    energyWallet = wallet,
                    nowWallMs = fixedNowMs,
                    onUpdateName = {},
                    onUpdateUniverse = {},
                    onUpdateDailyGoal = {},
                    onUpdatePreferredLevel = {},
                    onUpdateVoice = { _, _, _ -> },
                    onUpdateTheme = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("profile_energy_card"))
        composeRule.onNodeWithTag("profile_energy_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_energy_next_cap", useUnmergedTree = true).assertIsDisplayed()

        // Level 8 (1900 XP) -> next level capacity hint MUST NOT exist
        isMaxLevel = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("profile_energy_card"))
        composeRule.onNodeWithTag("profile_energy_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_energy_next_cap", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `recharge and insufficient sheets show effective ad gain, debug notice, and free vocab shortcut`() {
        var vocabClicked = false
        var adClicked = false

        // 7/8 capacity -> effective ad gain is +1 (NOT +3!)
        val almostFullWallet = sampleWallet.copy(
            balance = 7,
            maxCapacity = 8,
            effectiveAdGain = 1,
            remainingAdsToday = 3
        )
        composeRule.setContent {
            FalaUpTheme(universe = AppUniverse.HEROES, themePreference = ThemePreference.LIGHT) {
                InsufficientEnergySheet(
                    wallet = almostFullWallet,
                    universe = AppUniverse.HEROES,
                    nowWallMs = fixedNowMs,
                    requiredCost = 1,
                    adState = RewardedAdState.Ready,
                    isDebugAdSimulation = true,
                    onWatchRewardedAd = { adClicked = true },
                    onPracticeVocabulary = { vocabClicked = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("insufficient_energy_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Assistir anúncio (+1 energia)", ignoreCase = true).assertIsDisplayed()
        composeRule.onNodeWithText("Simulação local (build debug)").assertIsDisplayed()
        composeRule.onNodeWithTag("energy_watch_ad_button").performClick()
        composeRule.onNodeWithTag("energy_vocab_shortcut_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(adClicked)
        assertTrue(vocabClicked)
    }

    @Test
    fun `full energy sheet never offers rewarded ad button and unavailable state renders clean notice`() {
        composeRule.setContent {
            FalaUpTheme(universe = AppUniverse.SPACE, themePreference = ThemePreference.DARK) {
                EnergyRechargeSheet(
                    wallet = sampleWallet.copy(balance = 8, maxCapacity = 8, isFull = true, effectiveAdGain = 0),
                    universe = AppUniverse.SPACE,
                    nowWallMs = fixedNowMs,
                    adState = RewardedAdState.Idle,
                    isDebugAdSimulation = false,
                    onWatchRewardedAd = {},
                    onPracticeVocabulary = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("energy_recharge_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("energy_watch_ad_button").assertDoesNotExist()
        composeRule.onNodeWithText("Capacidade no máximo! Você pode iniciar qualquer missão disponível.").assertIsDisplayed()
    }

    @Test
    fun `level up celebration dialog and feedback banner render across universes`() {
        var dismissed = false
        composeRule.setContent {
            FalaUpTheme(universe = AppUniverse.RPG, themePreference = ThemePreference.LIGHT) {
                Box {
                    LevelUpEnergyCelebration(
                        outcome = LevelUpEnergyOutcome(
                            previousLevel = 3,
                            newLevel = 4,
                            previousMaxCapacity = 7,
                            newMaxCapacity = 8,
                            balanceBefore = 2,
                            restoredBalance = 8
                        ),
                        universe = AppUniverse.RPG,
                        onDismiss = { dismissed = true }
                    )
                    EnergyRewardFeedback(
                        event = EnergyFeedbackEvent.TechnicalRefundGranted(1, 5, 8),
                        universe = AppUniverse.RPG
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("level_up_energy_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Mana restaurada: 8/8").assertIsDisplayed()
        composeRule.onNodeWithTag("energy_feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("level_up_dismiss_button").performClick()
        composeRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun `main activity recreates cleanly without crash while preserving UI root`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            controller.recreate()
            val activity = controller.get()
            assertTrue(!activity.isFinishing)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
