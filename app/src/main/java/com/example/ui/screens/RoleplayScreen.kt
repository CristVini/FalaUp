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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.InputMode
import com.example.model.ScenarioCategory
import com.example.model.VoiceAccent
import com.example.ui.components.FirebaseAiNoticeBanner
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.TactileButton
import com.example.ui.components.TactileCard
import com.example.ui.components.VoiceWaveform
import com.example.ui.components.categoryAccentColor
import com.example.ui.viewmodel.RoleplayUiState
import com.example.voice.VoiceUiState
import com.falaup.dialogue.contract.InputSource
import kotlinx.coroutines.delay

@Composable
fun RoleplayScreen(
    uiState: RoleplayUiState,
    voiceState: VoiceUiState,
    onSendText: (String, InputSource) -> Unit,
    onRetryPendingTurn: () -> Unit = {},
    onInputTextChange: (String) -> Unit,
    onToggleInputMode: () -> Unit,
    onSetInputMode: (InputMode) -> Unit,
    onToggleSpeed: () -> Unit,
    onToggleSuggestions: () -> Unit,
    onToggleTip: (String) -> Unit,
    onToggleTranslation: (String) -> Unit,
    onDismissCelebration: () -> Unit,
    onSpeak: (id: String, text: String, accent: VoiceAccent, rate: Float) -> Unit,
    onStartListening: (VoiceAccent, (String) -> Unit) -> Unit,
    onStopListeningAndCommit: () -> Unit,
    onCancelListening: () -> Unit,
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

    val requestExit = {
        onCancelListening()
        if (uiState.userTurnCount > 0) {
            showExitDialog = true
        } else {
            onDiscardAndExit()
        }
    }
    BackHandler(onBack = requestExit)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDeniedBanner = false
            onStartListening(uiState.accent) { spoken -> onSendText(spoken, InputSource.TRANSCRIBED) }
        } else {
            micPermissionDeniedBanner = true
            onSetInputMode(InputMode.TEXT)
        }
    }

    // Auto-speak opening / AI reply
    LaunchedEffect(uiState.pendingAutoSpeakMessage?.id, voiceState.ttsReady) {
        val pending = uiState.pendingAutoSpeakMessage
        if (pending != null && voiceState.ttsReady) {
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
                                modifier = Modifier.testTag("roleplay_speed_button")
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
                                    .height(40.dp)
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
                    onToggleSuggestions = onToggleSuggestions,
                    onSpeakSuggestion = { id, text ->
                        onSpeak(id, text, uiState.accent, uiState.speechRate)
                    },
                    onUseSuggestion = { text -> onSendText(text, InputSource.SUGGESTED) },
                    onInputTextChange = onInputTextChange,
                    onSendText = { onSendText(uiState.inputText, InputSource.TYPED) },
                    onToggleInputMode = {
                        onCancelListening()
                        onClearVoiceError()
                        onToggleInputMode()
                    },
                    onMicClick = {
                        onClearVoiceError()
                        if (voiceState.isListening) {
                            onStopListeningAndCommit()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                onStartListening(uiState.accent) { spoken ->
                                    onSendText(spoken, InputSource.TRANSCRIBED)
                                }
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onCancelListening = onCancelListening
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
                                        text = "Diálogo concluído! 🎉",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Você pode continuar conversando ou encerrar agora para receber sua nota, dicas e XP.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    TactileButton(
                                        text = stringResource(R.string.roleplay_exit_evaluate),
                                        onClick = onFinishAndEvaluate,
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        ledgeColor = com.example.ui.theme.FalaUpThemeTokens.colors.secondaryLedge,
                                        height = 48.dp,
                                        modifier = Modifier.testTag("roleplay_wrapup_evaluate_btn")
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.guidedModeRecommended && !uiState.isSessionFinished) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.roleplay_guided_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onFinishAndEvaluate) {
                                Text("Encerrar")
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
                                    modifier = Modifier.testTag("roleplay_retry_turn_button")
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

@Composable
private fun RoleplayBottomComposer(
    uiState: RoleplayUiState,
    voiceState: VoiceUiState,
    micDenied: Boolean,
    onToggleSuggestions: () -> Unit,
    onSpeakSuggestion: (String, String) -> Unit,
    onUseSuggestion: (String) -> Unit,
    onInputTextChange: (String) -> Unit,
    onSendText: () -> Unit,
    onToggleInputMode: () -> Unit,
    onMicClick: () -> Unit,
    onCancelListening: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Collapsible "Ideias do que falar" tray
            AnimatedVisibility(
                visible = uiState.showSuggestions && uiState.currentSuggestions.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.roleplay_ideas_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    uiState.currentSuggestions.forEachIndexed { idx, idea ->
                        val ideaId = "idea_${uiState.messages.size}_$idx"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .clickable { onUseSuggestion(idea.english) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .testTag("suggestion_item_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { onSpeakSuggestion(ideaId, idea.english) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_play_audio),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = idea.english,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = idea.portuguese,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.roleplay_use_idea),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Ideas chip + optional voice status alert
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (uiState.showSuggestions) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable(onClick = onToggleSuggestions)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("roleplay_ideas_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.roleplay_ideas_btn),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = if (uiState.inputMode == InputMode.VOICE) "Modo voz" else "Modo texto",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val voiceNotice = when {
                micDenied -> stringResource(R.string.roleplay_mic_denied)
                voiceState.statusError != null -> voiceState.statusError
                else -> null
            }
            if (voiceNotice != null) {
                Text(
                    text = voiceNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (uiState.inputMode == InputMode.VOICE) {
                if (voiceState.isListening) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VoiceWaveform(
                            rmsLevel = voiceState.rmsLevel,
                            isListening = true,
                            barColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(28.dp)
                        )
                        Text(
                            text = voiceState.partialTranscript.ifBlank {
                                stringResource(R.string.roleplay_mic_listening)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (voiceState.isListening) {
                        IconButton(
                            onClick = onCancelListening,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(
                                    if (voiceState.isListening) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary
                                )
                                .clickable(enabled = !uiState.isSending, onClick = onMicClick)
                                .testTag("roleplay_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_mic),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (voiceState.isListening) "Toque para enviar"
                            else stringResource(R.string.roleplay_mic_tap),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onToggleInputMode,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("roleplay_switch_to_keyboard_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = stringResource(R.string.cd_keyboard),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onToggleInputMode,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("roleplay_switch_to_mic_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_mic),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = uiState.inputText,
                        onValueChange = onInputTextChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.roleplay_type_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSendText() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("roleplay_text_input")
                    )
                    val canSend = uiState.inputText.isNotBlank() && !uiState.isSending
                    IconButton(
                        onClick = onSendText,
                        enabled = canSend,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .testTag("roleplay_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send),
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
