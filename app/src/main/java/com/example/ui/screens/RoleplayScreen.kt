package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.ConversationMode
import com.example.model.InputMode
import com.example.model.ScenarioCategory
import com.example.model.SuggestedReply
import com.example.model.VoiceAccent
import com.example.ui.components.FirebaseAiNoticeBanner
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.TactileButton
import com.example.ui.components.TactileCard
import com.example.ui.components.categoryAccentColor
import com.example.ui.theme.FalaUpThemeTokens
import com.example.ui.viewmodel.RoleplayUiState
import com.example.voice.VoiceCaptureState
import com.example.voice.VoiceDraftState
import com.example.voice.VoiceUiState
import com.falaup.dialogue.language.GuidedPhraseMatchResult
import kotlinx.coroutines.delay

@Composable
fun RoleplayScreen(
    uiState: RoleplayUiState,
    voiceState: VoiceUiState,
    onSendTypedMessage: (String) -> Unit,
    onConfirmVoiceDraft: (VoiceDraftState, GuidedPhraseMatchResult?) -> Unit,
    onEvaluateVoiceDraftMatch: (VoiceDraftState) -> GuidedPhraseMatchResult?,
    onRetryPendingTurn: () -> Unit = {},
    onInputTextChange: (String) -> Unit,
    onToggleInputMode: () -> Unit,
    onSetInputMode: (InputMode) -> Unit,
    onSwitchConversationMode: (ConversationMode) -> Unit,
    onSelectGuidedPhrase: (SuggestedReply?) -> Unit,
    onToggleAssistedExamples: () -> Unit,
    onToggleSpeed: () -> Unit,
    onToggleSuggestions: () -> Unit,
    onToggleTip: (String) -> Unit,
    onToggleTranslation: (String) -> Unit,
    onDismissCelebration: () -> Unit,
    onSpeak: (id: String, text: String, accent: VoiceAccent, rate: Float) -> Unit,
    onStopSpeaking: () -> Unit,
    onSyncVoiceContext: (sessionId: String, turnRevision: Int) -> Unit,
    onStartListening: (
        accent: VoiceAccent,
        sessionId: String,
        turnRevision: Int,
        expectedPhrase: String?,
        expectedTranslationPt: String?,
        biasingPhrases: List<String>
    ) -> Unit,
    onFinishListeningAndWaitForFinal: () -> Unit,
    onCancelListening: () -> Unit,
    onDraftTextChange: (String) -> Unit,
    onSelectAlternative: (String) -> Unit,
    onDiscardVoiceDraft: () -> Unit,
    onClearVoiceError: () -> Unit,
    onSavePhrase: (english: String, portuguese: String, notePt: String, category: ScenarioCategory, sourceTitle: String) -> Unit,
    onConsumeAutoSpeak: () -> Unit,
    onFinishAndEvaluate: () -> Unit,
    onDiscardAndExit: () -> Unit
) {
    val scenario = uiState.scenario ?: return
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showMissionsPanel by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var micPermissionDeniedBanner by remember { mutableStateOf(false) }

    val startVoiceCapture = {
        onStopSpeaking()
        onClearVoiceError()
        val ref = uiState.selectedGuidedPhrase
        val biasing = buildList {
            if (ref != null) add(ref.english)
            uiState.currentSuggestions.forEach { add(it.english) }
        }
        onStartListening(
            uiState.accent,
            uiState.sessionId,
            uiState.userTurnCount,
            ref?.english,
            ref?.portuguese,
            biasing
        )
    }

    val requestStartCaptureWithPermission = {
        onClearVoiceError()
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            micPermissionDeniedBanner = false
            startVoiceCapture()
        } else {
            // Will launch runtime permission dialog; handled below cleanly
            true
        }
        hasPerm
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDeniedBanner = false
            startVoiceCapture()
        } else {
            micPermissionDeniedBanner = true
            onSetInputMode(InputMode.TEXT)
        }
    }

    val triggerMicCapture = {
        if (!requestStartCaptureWithPermission()) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val requestExit = {
        onCancelListening()
        if (uiState.userTurnCount > 0) {
            showExitDialog = true
        } else {
            onDiscardAndExit()
        }
    }
    BackHandler(onBack = requestExit)

    // Bind VoiceController strictly to active session and turn revision
    LaunchedEffect(uiState.sessionId, uiState.userTurnCount) {
        if (uiState.sessionId.isNotBlank()) {
            onSyncVoiceContext(uiState.sessionId, uiState.userTurnCount)
        }
    }

    // Auto-speak opening / AI reply ONLY when microphone is not capturing or processing
    LaunchedEffect(uiState.pendingAutoSpeakMessage?.id, voiceState.ttsReady, voiceState.captureState) {
        val pending = uiState.pendingAutoSpeakMessage
        val canSpeak = voiceState.captureState != VoiceCaptureState.LISTENING &&
            voiceState.captureState != VoiceCaptureState.PROCESSING
        if (pending != null && voiceState.ttsReady && canSpeak) {
            onSpeak(pending.id, pending.textEn, uiState.accent, uiState.speechRate)
            onConsumeAutoSpeak()
        }
    }

    // Auto-scroll to latest turn
    LaunchedEffect(uiState.messages.size, uiState.isSending, uiState.shouldSuggestWrapUp) {
        val total = uiState.messages.size + if (uiState.isSending) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total)
        }
    }

    // Auto-dismiss mission completed banner
    LaunchedEffect(uiState.missionCelebrationText) {
        if (uiState.missionCelebrationText != null) {
            delay(2800L)
            onDismissCelebration()
        }
    }

    val reviewMatchResult = remember(
        voiceState.captureState,
        voiceState.draft.editedText,
        voiceState.draft.expectedPhrase,
        voiceState.draft.isPartialFallback,
        uiState.currentNodeId
    ) {
        if (voiceState.captureState == VoiceCaptureState.REVIEWING ||
            voiceState.captureState == VoiceCaptureState.SENDING
        ) {
            onEvaluateVoiceDraftMatch(voiceState.draft)
        } else {
            null
        }
    }

    val accentColor = categoryAccentColor(scenario.category)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = requestExit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("roleplay_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                            PersonaAvatar(
                                initials = scenario.personaInitials,
                                category = scenario.category,
                                size = 40.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scenario.personaName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${scenario.titlePt} • ${uiState.accent.shortLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onToggleSpeed,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("roleplay_speed_button")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = stringResource(R.string.briefing_speed_label),
                                        tint = if (uiState.speechRate < 0.9f) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (uiState.speechRate < 0.9f) "0.75x" else "1.0x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            Button(
                                onClick = onFinishAndEvaluate,
                                enabled = !uiState.isEvaluating && !uiState.isSending,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("roleplay_finish_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.roleplay_finish_btn),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        // Tappable Mission Progress Strip
                        Spacer(Modifier.height(8.dp))
                        val totalReq = uiState.requiredMissionCount
                        val progress = if (totalReq > 0) {
                            uiState.completedMissionCount.toFloat() / totalReq.toFloat()
                        } else 0f
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .clickable { showMissionsPanel = !showMissionsPanel }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("roleplay_missions_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.roleplay_missions_progress,
                                    uiState.completedMissionCount,
                                    totalReq
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                color = accentColor,
                                trackColor = MaterialTheme.colorScheme.surface,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Icon(
                                imageVector = if (showMissionsPanel) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = showMissionsPanel,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.missions.forEach { mission ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (mission.completed) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (mission.completed) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (mission.revoked) "${mission.titlePt} (revogado)" else mission.titlePt,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (mission.completed) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = when {
                                                mission.completed -> MaterialTheme.colorScheme.primary
                                                mission.revoked -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                RoleplayBottomComposer(
                    uiState = uiState,
                    voiceState = voiceState,
                    micDenied = micPermissionDeniedBanner,
                    matchResult = reviewMatchResult,
                    onSwitchConversationMode = onSwitchConversationMode,
                    onSelectGuidedPhrase = onSelectGuidedPhrase,
                    onToggleAssistedExamples = onToggleAssistedExamples,
                    onToggleSuggestions = onToggleSuggestions,
                    onSpeakText = onSpeak,
                    onInputTextChange = onInputTextChange,
                    onSendTypedText = { onSendTypedMessage(uiState.inputText) },
                    onToggleInputMode = {
                        onCancelListening()
                        onClearVoiceError()
                        onToggleInputMode()
                    },
                    onOpenKeyboardForGuided = { ref ->
                        onCancelListening()
                        onClearVoiceError()
                        if (ref != null) {
                            onSelectGuidedPhrase(ref)
                            onInputTextChange(ref.english)
                        }
                        onSetInputMode(InputMode.TEXT)
                    },
                    onStartRecording = triggerMicCapture,
                    onStopCaptureAndProcess = onFinishListeningAndWaitForFinal,
                    onCancelListening = onCancelListening,
                    onDraftTextChange = onDraftTextChange,
                    onSelectAlternative = onSelectAlternative,
                    onConfirmVoiceDraft = onConfirmVoiceDraft,
                    onRetryRecording = triggerMicCapture,
                    onDiscardVoiceDraft = onDiscardVoiceDraft
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                ) {
                    if (uiState.isPlaceholderAi) {
                        FirebaseAiNoticeBanner(
                            text = stringResource(R.string.ai_demo_notice_short),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.missionCelebrationText != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val bannerBg = if (uiState.missionBannerIsRevocation) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                        val bannerFg = if (uiState.missionBannerIsRevocation) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bannerBg)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = bannerFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = uiState.missionCelebrationText.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = bannerFg
                            )
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("roleplay_messages_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(uiState.messages, key = { it.id }) { msg ->
                            if (msg.isUser) {
                                val betterLower = msg.tip?.naturalVersionEn?.trim()?.lowercase().orEmpty()
                                UserMessageBubble(
                                    message = msg,
                                    isTipExpanded = msg.id in uiState.expandedTipIds,
                                    isBetterVersionSaved = betterLower.isNotEmpty() && betterLower in uiState.savedEnglishLower,
                                    speakingId = voiceState.speakingId,
                                    onToggleTip = { onToggleTip(msg.id) },
                                    onSpeakBetterVersion = { tipId ->
                                        msg.tip?.naturalVersionEn?.let { text ->
                                            onSpeak(tipId, text, uiState.accent, uiState.speechRate)
                                        }
                                    },
                                    onSaveBetterVersion = { en, notePt ->
                                        onSavePhrase(
                                            en,
                                            "",
                                            notePt,
                                            scenario.category,
                                            scenario.titlePt
                                        )
                                    }
                                )
                            } else {
                                AiMessageBubble(
                                    message = msg,
                                    scenario = scenario,
                                    isTranslated = msg.id in uiState.translatedMessageIds,
                                    isSaved = msg.textEn.trim().lowercase() in uiState.savedEnglishLower,
                                    speakingId = voiceState.speakingId,
                                    onSpeakNormal = {
                                        onSpeak(msg.id, msg.textEn, uiState.accent, uiState.speechRate)
                                    },
                                    onSpeakSlow = {
                                        onSpeak("${msg.id}_slow", msg.textEn, uiState.accent, 0.72f)
                                    },
                                    onToggleTranslate = { onToggleTranslation(msg.id) },
                                    onSave = {
                                        onSavePhrase(
                                            msg.textEn,
                                            msg.translationPt.orEmpty(),
                                            "Fala do cenário ${scenario.titlePt}",
                                            scenario.category,
                                            scenario.titlePt
                                        )
                                    }
                                )
                            }
                        }

                        if (uiState.isSending) {
                            item(key = "thinking") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(start = 40.dp, top = 4.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = stringResource(R.string.roleplay_thinking),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (uiState.shouldSuggestWrapUp && !uiState.isSending) {
                            item(key = "wrapup_card") {
                                TactileCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "Diálogo concluído!",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Você pode continuar conversando ou encerrar agora para receber seu resumo e XP.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    TactileButton(
                                        text = stringResource(R.string.roleplay_exit_evaluate),
                                        onClick = onFinishAndEvaluate,
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        ledgeColor = FalaUpThemeTokens.colors.secondaryLedge,
                                        height = 48.dp,
                                        modifier = Modifier.testTag("roleplay_wrapup_evaluate_btn")
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.guidedModeRecommended &&
                        !uiState.isSessionFinished &&
                        uiState.conversationMode != ConversationMode.GUIDED
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.roleplay_guided_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = { onSwitchConversationMode(ConversationMode.GUIDED) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Ativar Guiado")
                                }
                                TextButton(
                                    onClick = onFinishAndEvaluate,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Encerrar")
                                }
                            }
                        }
                    }

                    if (uiState.errorMessage != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.pendingRetryTurn != null) {
                                TextButton(
                                    onClick = onRetryPendingTurn,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("roleplay_retry_turn_button")
                                ) {
                                    Text(stringResource(R.string.roleplay_retry_send))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isEvaluating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                TactileCard(
                    modifier = Modifier.padding(32.dp),
                    contentPadding = PaddingValues(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.roleplay_evaluating),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.roleplay_exit_title)) },
            text = { Text(stringResource(R.string.roleplay_exit_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitDialog = false
                        onFinishAndEvaluate()
                    }
                ) {
                    Text(stringResource(R.string.roleplay_exit_evaluate))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showExitDialog = false
                            onDiscardAndExit()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.roleplay_exit_discard),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(onClick = { showExitDialog = false }) {
                        Text(stringResource(R.string.roleplay_exit_stay))
                    }
                }
            }
        )
    }
}
