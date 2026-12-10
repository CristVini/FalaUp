package com.example

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProgressRepository
import com.example.data.ScenarioCatalog
import com.example.data.dialogue.AssetScenarioPackLoader
import com.example.data.dialogue.AssistedTurnHintsBuilder
import com.example.data.dialogue.DialogueSessionRepository
import com.example.data.dialogue.PersistedTurnOutcome
import com.example.data.energy.EnergyRepository
import com.example.data.local.FalaUpDatabase
import com.example.model.AppUniverse
import com.example.model.CefrLevel
import com.example.model.ChatMessage
import com.example.model.ConversationMode
import com.example.model.InputMode
import com.example.model.MissionState
import com.example.model.SuggestedReply
import com.example.model.ThemePreference
import com.example.model.VoiceAccent
import com.example.ui.screens.RoleplayBottomComposer
import com.example.ui.screens.RoleplayScreen
import com.example.ui.theme.FalaUpTheme
import com.example.ui.viewmodel.RoleplayUiState
import com.example.voice.SpeechRecognitionCallbacks
import com.example.voice.SpeechRecognizerGateway
import com.example.voice.VoiceCaptureState
import com.example.voice.VoiceController
import com.example.voice.VoiceDraftState
import com.example.voice.VoiceResponseOrigin
import com.example.voice.VoiceUiState
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.language.GuidedPhraseMatchResult
import com.falaup.dialogue.language.GuidedPhraseMatcher
import com.falaup.dialogue.language.PhraseMatchClassification
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import com.falaup.economy.energy.EnergyEngine
import com.falaup.economy.policies.PolicyDefaults
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuidedConversationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeUiSpeechGateway : SpeechRecognizerGateway {
        var latestCallbacks: SpeechRecognitionCallbacks? = null
        override fun isAvailable(): Boolean = true
        override fun startListening(
            accent: VoiceAccent,
            biasingPhrases: List<String>,
            callbacks: SpeechRecognitionCallbacks
        ) {
            latestCallbacks = callbacks
        }
        override fun stopListening() = Unit
        override fun cancel() = Unit
        override fun destroy() = Unit
    }

    private lateinit var context: Context
    private lateinit var db: FalaUpDatabase
    private lateinit var packLoader: AssetScenarioPackLoader
    private lateinit var engine: RuleBasedDialogueEngine
    private lateinit var energyRepo: EnergyRepository
    private lateinit var progressRepo: ProgressRepository
    private lateinit var sessionRepo: DialogueSessionRepository

    private val fixedNow = 1_796_700_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FalaUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fixedClock = object : com.falaup.economy.contract.EconomyClock {
            override fun wallTimeMs(): Long = fixedNow
            override fun monotonicMs(): Long? = 10_000L
        }
        energyRepo = EnergyRepository(db, EnergyEngine(PolicyDefaults.V1), fixedClock)
        progressRepo = ProgressRepository(db, energyRepo)
        packLoader = AssetScenarioPackLoader(context.assets)
        engine = RuleBasedDialogueEngine(packLoader.loadFeedbackRegistry())
        sessionRepo = DialogueSessionRepository(db, engine, energyRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `default conversation modes map A1-A2 to GUIDED, B1-B2 to ASSISTED, and C1 to FREE`() {
        assertEquals(ConversationMode.GUIDED, ConversationMode.defaultFor(CefrLevel.A1_A2))
        assertEquals(ConversationMode.ASSISTED, ConversationMode.defaultFor(CefrLevel.B1_B2))
        assertEquals(ConversationMode.FREE, ConversationMode.defaultFor(CefrLevel.C1))
    }

    @Test
    fun `mode switching persists across resume without losing turns and guided turns enforce zero autonomy and zero voice retry energy cost`() = runTest {
        progressRepo.ensureProfileInitialized()
        val coffee = packLoader.loadScenario("daily_coffee_shop")
        val catalogCoffee = ScenarioCatalog.all.first { it.id == "daily_coffee_shop" }

        val started = sessionRepo.startNewSession(
            compiled = coffee,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = false,
            seed = 42L,
            sessionId = "guided-sess",
            nowMs = fixedNow
        )
        assertEquals(ConversationMode.GUIDED, started.conversationMode)
        val balanceAfterStart = db.dao().getEnergyWalletOnce()!!.balance
        assertEquals(4, balanceAfterStart)

        // Simulate multiple voice capture retries via VoiceController before confirming
        val gateway = FakeUiSpeechGateway()
        val voiceCtrl = VoiceController(context, gateway, this.backgroundScope, enableTts = false)
        repeat(4) { retryIdx ->
            voiceCtrl.startListening(
                VoiceAccent.US,
                sessionId = "guided-sess",
                turnRevision = 1,
                expectedPhrase = "I'd like a large latte with oat milk."
            )
            gateway.latestCallbacks?.onPartialResults(listOf("I'd like"))
            gateway.latestCallbacks?.onResults(listOf("I'd like a large latte"), listOf(0.8f))
            if (retryIdx < 3) voiceCtrl.discardDraft()
        }
        assertEquals(balanceAfterStart, db.dao().getEnergyWalletOnce()!!.balance)
        assertEquals(0, db.dao().countDialogueTurns("guided-sess"))

        voiceCtrl.updateDraftText("I'd like a large latte with oat milk.")
        val prepared = voiceCtrl.prepareSend()!!
        val match = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like a large latte with oat milk.",
            transcript = prepared.editedText,
            currentNodeId = started.engineState.nodeId
        )
        val t1 = sessionRepo.executeTurnAtomically(
            sessionId = "guided-sess",
            compiled = coffee,
            input = TurnInput(
                turnId = "gt-1",
                text = prepared.editedText,
                source = InputSource.TRANSCRIBED_EDITED,
                expectedPhrase = prepared.expectedPhrase,
                usedGuidedReference = true
            ),
            nowMs = fixedNow + 1000,
            originalTranscript = prepared.finalTranscriptOriginal,
            alternatives = prepared.alternatives,
            phraseMatchClassification = match.classification.name
        ) as PersistedTurnOutcome.Applied
        voiceCtrl.markSendSucceeded()

        assertEquals(1, db.dao().countDialogueTurns("guided-sess"))
        val turnRow = db.dao().findDialogueTurn("guided-sess", "gt-1")!!
        assertEquals(InputSource.TRANSCRIBED_EDITED.name, turnRow.inputSource)
        val provenanceJson = JSONObject(turnRow.resultJson)
        assertEquals("I'd like a large latte", provenanceJson.getString("originalTranscript"))
        assertEquals("I'd like a large latte with oat milk.", provenanceJson.getString("expectedPhrase"))
        assertTrue(provenanceJson.getBoolean("usedGuidedReference"))
        assertEquals(PhraseMatchClassification.EXACT_MATCH.name, provenanceJson.getString("phraseMatchClassification"))

        sessionRepo.updateSessionConversationMode("guided-sess", ConversationMode.ASSISTED, fixedNow + 1500)
        val resumed = sessionRepo.resumeSession("guided-sess", coffee)
        assertNotNull(resumed)
        assertEquals(ConversationMode.ASSISTED, resumed!!.conversationMode)
        assertEquals(t1.session.messages.size, resumed.messages.size)
        assertEquals(t1.session.engineState.nodeId, resumed.engineState.nodeId)

        sessionRepo.executeTurnAtomically("guided-sess", coffee, TurnInput("gt-2", "To go, please.", InputSource.GUIDED_SPOKEN, "To go, please.", true), fixedNow + 2000)
        sessionRepo.executeTurnAtomically("guided-sess", coffee, TurnInput("gt-3", "By card.", InputSource.GUIDED_SPOKEN, "By card.", true), fixedNow + 3000)
        sessionRepo.executeTurnAtomically("guided-sess", coffee, TurnInput("gt-4", "Yes, thank you.", InputSource.GUIDED_SPOKEN, "Yes, thank you.", true), fixedNow + 4000)

        val evidence = db.dao().getLearningEvidenceForSession("guided-sess")
        assertTrue(evidence.isNotEmpty())
        assertTrue("Guided turns must never mark learning_evidence.autonomous=true", evidence.none { it.autonomous })

        val summary = sessionRepo.completeSessionIdempotently("guided-sess", catalogCoffee, coffee, fixedNow + 5000)
        assertFalse(summary.record.isIncomplete)
        assertEquals(0, summary.record.autonomyPercent)
    }

    @Test
    fun `guided orientation hides extra examples until requested and transcript review handles numeric equivalence and explicit confirmation`() {
        val suggestions = listOf(
            SuggestedReply("I'd like two coffees, please.", "Eu gostaria de dois cafés, por favor."),
            SuggestedReply("Can I get a black coffee?", "Pode me ver um café preto?")
        )
        var sentTurns = 0
        var lastConfirmedText = ""
        var discarded = false

        var uiState by mutableStateOf(
            RoleplayUiState(
                sessionId = "ui-sess",
                scenario = ScenarioCatalog.all.first(),
                conversationMode = ConversationMode.GUIDED,
                selectedGuidedPhrase = suggestions.first(),
                currentSuggestions = suggestions,
                inputMode = InputMode.VOICE
            )
        )
        var voiceState by mutableStateOf(VoiceUiState(sttAvailable = true))
        val compiledCoffee = packLoader.loadScenario("daily_coffee_shop")

        composeRule.setContent {
            FalaUpTheme(universe = AppUniverse.HEROES, themePreference = ThemePreference.LIGHT) {
                RoleplayComposerTestWrapper(
                    uiState = uiState,
                    voiceState = voiceState,
                    matchResult = if (voiceState.captureState == VoiceCaptureState.REVIEWING) {
                        GuidedPhraseMatcher.compare(
                            scenario = compiledCoffee,
                            expectedPhrase = voiceState.draft.expectedPhrase ?: suggestions.first().english,
                            transcript = voiceState.draft.editedText,
                            currentNodeId = compiledCoffee.initialNode
                        )
                    } else null,
                    onSelectGuidedPhrase = { phrase ->
                        uiState = uiState.copy(selectedGuidedPhrase = phrase)
                    },
                    onSwitchMode = { mode ->
                        uiState = uiState.copy(conversationMode = mode)
                    },
                    onDraftTextChange = { text ->
                        voiceState = voiceState.copy(draft = voiceState.draft.copy(editedText = text))
                    },
                    onConfirmVoiceDraft = { draft, _ ->
                        sentTurns++
                        lastConfirmedText = draft.editedText
                    },
                    onDiscardVoiceDraft = {
                        discarded = true
                        voiceState = voiceState.copy(captureState = VoiceCaptureState.IDLE)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        // 1. Single recommendation shown; extra examples sheet collapsed by default
        composeRule.onNodeWithTag("guided_orientation_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("guided_speak_selected_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("guided_examples_sheet").assertDoesNotExist()

        // 2. Opening "Outros exemplos" reveals list; selecting 2nd phrase swaps recommended card & closes sheet without sending
        composeRule.onNodeWithTag("guided_more_examples_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guided_examples_sheet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("guided_phrase_card_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, sentTurns)
        assertEquals(suggestions[1].english, uiState.selectedGuidedPhrase?.english)
        composeRule.onNodeWithTag("guided_examples_sheet").assertDoesNotExist()
        composeRule.onNodeWithTag("selected_phrase_card").performScrollTo().assertIsDisplayed()

        // 3. Numeric-equivalent REVIEWING state ("2 coffees" vs "two coffees"):
        //    shows compatible badge, spelled-out display, original transcript, and hides duplicate reference card until Compare clicked
        voiceState = VoiceUiState(
            sttAvailable = true,
            captureState = VoiceCaptureState.REVIEWING,
            draft = VoiceDraftState(
                recordingId = 1L,
                sessionId = "ui-sess",
                turnRevision = 1,
                finalTranscriptOriginal = "I'd like 2 coffees, please.",
                editedText = "I'd like 2 coffees, please.",
                expectedPhrase = suggestions.first().english,
                expectedTranslationPt = suggestions.first().portuguese,
                origin = VoiceResponseOrigin.SPOKEN_WITH_GUIDED_REFERENCE
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transcript_review_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_review_title_text").assertTextContains("Confira sua resposta")
        composeRule.onNodeWithTag("transcript_recognized_text").assertTextContains("I'd like 2 coffees, please.")
        composeRule.onNodeWithTag("transcript_spelled_out_text").performScrollTo().assertTextContains("two", substring = true)
        composeRule.onNodeWithTag("transcript_original_text").performScrollTo().assertTextContains("I'd like 2 coffees, please.", substring = true)
        composeRule.onNodeWithTag("semantic_match_badge").performScrollTo().assertTextContains("Resposta compatível")
        composeRule.onNodeWithTag("review_reference_card").assertDoesNotExist()

        // Tapping "Comparar com referência" reveals reference card on demand
        composeRule.onNodeWithTag("toggle_compare_reference_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("review_reference_card").performScrollTo().assertIsDisplayed()

        // 4. Divergent REVIEWING state ("large tea" vs "two coffees"): displays reference card immediately;
        //    tapping outside never sends; tapping Editar reveals editor; Confirm sends strictly once
        voiceState = VoiceUiState(
            sttAvailable = true,
            captureState = VoiceCaptureState.REVIEWING,
            draft = VoiceDraftState(
                recordingId = 2L,
                sessionId = "ui-sess",
                turnRevision = 1,
                finalTranscriptOriginal = "I'd like a large tea",
                editedText = "I'd like a large tea",
                alternatives = listOf("I'd like a large tea", "I'd like two coffees, please."),
                expectedPhrase = suggestions.first().english,
                expectedTranslationPt = suggestions.first().portuguese,
                origin = VoiceResponseOrigin.SPOKEN_WITH_GUIDED_REFERENCE
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("review_reference_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("outside_header_area").performClick()
        composeRule.waitForIdle()
        assertEquals(0, sentTurns)
        assertFalse(discarded)

        composeRule.onNodeWithTag("edit_transcript_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transcript_review_editor").performScrollTo().performTextReplacement("I'd like a large latte please")
        composeRule.waitForIdle()
        assertEquals(0, sentTurns)

        composeRule.onNodeWithTag("confirm_transcript_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, sentTurns)
        assertEquals("I'd like a large latte please", lastConfirmedText)
        assertFalse(discarded)

        // Failed persistence leaves review panel open
        voiceState = voiceState.copy(
            captureState = VoiceCaptureState.REVIEWING,
            draft = voiceState.draft.copy(errorMessage = "Falha de disco")
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transcript_review_panel").assertIsDisplayed()
    }

    @Test
    fun `guided, assisted, free, and review panels render cleanly across 320-412dp widths, all 3 universes, light-dark themes, and 1_6x fontScale`() {
        val suggestions = listOf(
            SuggestedReply("I'd like two large lattes, please.", "Eu gostaria de dois lattes grandes, por favor."),
            SuggestedReply("Do you have oat milk?", "Vocês têm leite de aveia?")
        )
        val compiledCoffee = packLoader.loadScenario("daily_coffee_shop")
        val assistedHints = AssistedTurnHintsBuilder.build(
            scenario = compiledCoffee,
            nodeId = compiledCoffee.initialNode,
            facts = emptyMap(),
            missions = emptyList()
        )

        data class MatrixCfg(
            val width: Dp,
            val universe: AppUniverse,
            val theme: ThemePreference,
            val mode: ConversationMode
        )

        var cfgState by mutableStateOf(MatrixCfg(320.dp, AppUniverse.HEROES, ThemePreference.LIGHT, ConversationMode.GUIDED))
        var captureState by mutableStateOf(VoiceCaptureState.IDLE)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.6f)
            ) {
                FalaUpTheme(universe = cfgState.universe, themePreference = cfgState.theme) {
                    Box(modifier = Modifier.width(cfgState.width)) {
                        RoleplayComposerTestWrapper(
                            uiState = RoleplayUiState(
                                sessionId = "theme-sess",
                                scenario = ScenarioCatalog.all.first(),
                                conversationMode = cfgState.mode,
                                selectedGuidedPhrase = suggestions.first(),
                                currentSuggestions = suggestions,
                                assistedHints = assistedHints,
                                showFullExamplesInAssisted = false
                            ),
                            voiceState = VoiceUiState(
                                sttAvailable = true,
                                captureState = captureState,
                                draft = VoiceDraftState(
                                    recordingId = 10L,
                                    finalTranscriptOriginal = "I'd like 2 large lattes please",
                                    editedText = "I'd like 2 large lattes please",
                                    expectedPhrase = suggestions.first().english
                                )
                            ),
                            matchResult = GuidedPhraseMatcher.compare(
                                scenario = compiledCoffee,
                                expectedPhrase = suggestions.first().english,
                                transcript = "I'd like 2 large lattes please",
                                currentNodeId = compiledCoffee.initialNode
                            )
                        )
                    }
                }
            }
        }

        val matrix = listOf(
            MatrixCfg(320.dp, AppUniverse.HEROES, ThemePreference.LIGHT, ConversationMode.GUIDED),
            MatrixCfg(360.dp, AppUniverse.RPG, ThemePreference.DARK, ConversationMode.ASSISTED),
            MatrixCfg(390.dp, AppUniverse.SPACE, ThemePreference.DARK, ConversationMode.FREE),
            MatrixCfg(412.dp, AppUniverse.HEROES, ThemePreference.DARK, ConversationMode.GUIDED)
        )
        matrix.forEach { cfg ->
            cfgState = cfg
            captureState = VoiceCaptureState.IDLE
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("mode_selector_banner").performScrollTo().assertIsDisplayed()
            when (cfg.mode) {
                ConversationMode.GUIDED -> {
                    composeRule.onNodeWithTag("guided_orientation_panel").performScrollTo().assertIsDisplayed()
                    composeRule.onNodeWithTag("guided_speak_selected_btn").performScrollTo().assertIsDisplayed()
                }
                ConversationMode.ASSISTED -> {
                    composeRule.onNodeWithTag("assisted_hint_card").performScrollTo().assertIsDisplayed()
                    composeRule.onNodeWithTag("roleplay_mic_button").performScrollTo().assertIsDisplayed()
                }
                ConversationMode.FREE -> {
                    composeRule.onNodeWithTag("roleplay_mic_button").performScrollTo().assertIsDisplayed()
                    composeRule.onNodeWithTag("roleplay_ideas_button").performScrollTo().assertIsDisplayed()
                }
            }
            captureState = VoiceCaptureState.REVIEWING
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("transcript_review_panel").assertIsDisplayed()
            composeRule.onNodeWithTag("confirm_transcript_button").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp", sdk = [36])
    fun `roleplay screen keeps chat history visible alongside bottom panel and isolates recording state`() {
        val scenario = ScenarioCatalog.all.first()
        val suggestions = listOf(
            SuggestedReply("I'd like a large latte, please.", "Eu gostaria de um latte grande, por favor.")
        )
        val initialMessages = listOf(
            ChatMessage(
                id = "ai-1",
                isUser = false,
                textEn = "Welcome to Bean Street! What can I get for you today?",
                translationPt = "Bem-vindo à Bean Street! O que posso servir para você hoje?"
            )
        )
        var voiceState by mutableStateOf(VoiceUiState(sttAvailable = true))

        composeRule.setContent {
            FalaUpTheme(universe = AppUniverse.SPACE, themePreference = ThemePreference.LIGHT) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RoleplayScreen(
                        uiState = RoleplayUiState(
                            sessionId = "screen-sess",
                            scenario = scenario,
                            messages = initialMessages,
                            missions = listOf(MissionState(index = 0, titlePt = "Pedir uma bebida", completed = false, id = "m1", required = true)),
                            conversationMode = ConversationMode.GUIDED,
                            selectedGuidedPhrase = suggestions.first(),
                            currentSuggestions = suggestions,
                            currentNodeId = "ask_order"
                        ),
                        voiceState = voiceState,
                        onSendTypedMessage = {},
                        onConfirmVoiceDraft = { _, _ -> },
                        onEvaluateVoiceDraftMatch = { null },
                        onInputTextChange = {},
                        onToggleInputMode = {},
                        onSetInputMode = {},
                        onSwitchConversationMode = {},
                        onSelectGuidedPhrase = {},
                        onToggleAssistedExamples = {},
                        onToggleSpeed = {},
                        onToggleSuggestions = {},
                        onToggleTip = {},
                        onToggleTranslation = {},
                        onDismissCelebration = {},
                        onSpeak = { _, _, _, _ -> },
                        onStopSpeaking = {},
                        onSyncVoiceContext = { _, _ -> },
                        onStartListening = { _, _, _, _, _, _ -> },
                        onFinishListeningAndWaitForFinal = {},
                        onCancelListening = {},
                        onDraftTextChange = {},
                        onSelectAlternative = {},
                        onDiscardVoiceDraft = {},
                        onClearVoiceError = {},
                        onSavePhrase = { _, _, _, _, _ -> },
                        onConsumeAutoSpeak = {},
                        onFinishAndEvaluate = {},
                        onDiscardAndExit = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roleplay_messages_list").assertIsDisplayed()
        composeRule.onNodeWithTag("guided_orientation_panel").assertIsDisplayed()

        // While LISTENING, chat stays visible and only VoiceRecordingPanel appears in bottom composer
        voiceState = VoiceUiState(
            sttAvailable = true,
            captureState = VoiceCaptureState.LISTENING,
            draft = VoiceDraftState(
                recordingId = 1L,
                partialTranscript = "I'd like a",
                expectedPhrase = suggestions.first().english,
                expectedTranslationPt = suggestions.first().portuguese
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roleplay_messages_list").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_recording_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("recording_reference_phrase").assertIsDisplayed()
        composeRule.onNodeWithTag("mode_selector_banner").assertDoesNotExist()
    }

    @Composable
    private fun RoleplayComposerTestWrapper(
        uiState: RoleplayUiState,
        voiceState: VoiceUiState,
        matchResult: GuidedPhraseMatchResult?,
        onSelectGuidedPhrase: (SuggestedReply?) -> Unit = {},
        onSwitchMode: (ConversationMode) -> Unit = {},
        onDraftTextChange: (String) -> Unit = {},
        onConfirmVoiceDraft: (VoiceDraftState, GuidedPhraseMatchResult?) -> Unit = { _, _ -> },
        onDiscardVoiceDraft: () -> Unit = {}
    ) {
        Column {
            Box(
                modifier = Modifier
                    .clickable { }
                    .testTag("outside_header_area")
            ) {
                Text("Chat area")
            }
            RoleplayBottomComposer(
                uiState = uiState,
                voiceState = voiceState,
                micDenied = false,
                matchResult = matchResult,
                onSwitchConversationMode = onSwitchMode,
                onSelectGuidedPhrase = onSelectGuidedPhrase,
                onToggleAssistedExamples = {},
                onToggleSuggestions = {},
                onSpeakText = { _, _, _, _ -> },
                onInputTextChange = {},
                onSendTypedText = {},
                onToggleInputMode = {},
                onOpenKeyboardForGuided = {},
                onStartRecording = {},
                onStopCaptureAndProcess = {},
                onCancelListening = {},
                onDraftTextChange = onDraftTextChange,
                onSelectAlternative = {},
                onConfirmVoiceDraft = onConfirmVoiceDraft,
                onRetryRecording = {},
                onDiscardVoiceDraft = onDiscardVoiceDraft
            )
        }
    }
}
