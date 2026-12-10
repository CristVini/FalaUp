package com.example.ui.screens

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConversationMode
import com.example.model.InputMode
import com.example.model.SuggestedReply
import com.example.model.VoiceAccent
import com.example.ui.components.AssistedHintCard
import com.example.ui.components.GuidedOrientationPanel
import com.example.ui.components.ModeSelectorBanner
import com.example.ui.components.SelectedPhraseCard
import com.example.ui.components.TactileButton
import com.example.ui.components.TranscriptReviewPanel
import com.example.ui.components.VoiceRecordingPanel
import com.example.ui.viewmodel.RoleplayUiState
import com.example.voice.VoiceCaptureState
import com.example.voice.VoiceDraftState
import com.example.voice.VoiceUiState
import com.falaup.dialogue.language.GuidedPhraseMatchResult

@Composable
fun RoleplayBottomComposer(
    uiState: RoleplayUiState,
    voiceState: VoiceUiState,
    micDenied: Boolean,
    matchResult: GuidedPhraseMatchResult?,
    onSwitchConversationMode: (ConversationMode) -> Unit,
    onSelectGuidedPhrase: (SuggestedReply?) -> Unit,
    onToggleAssistedExamples: () -> Unit,
    onToggleSuggestions: () -> Unit,
    onSpeakText: (String, String, VoiceAccent, Float) -> Unit,
    onInputTextChange: (String) -> Unit,
    onSendTypedText: () -> Unit,
    onToggleInputMode: () -> Unit,
    onOpenKeyboardForGuided: (SuggestedReply?) -> Unit,
    onStartRecording: () -> Unit,
    onStopCaptureAndProcess: () -> Unit,
    onCancelListening: () -> Unit,
    onDraftTextChange: (String) -> Unit,
    onSelectAlternative: (String) -> Unit,
    onConfirmVoiceDraft: (VoiceDraftState, GuidedPhraseMatchResult?) -> Unit,
    onRetryRecording: () -> Unit,
    onDiscardVoiceDraft: () -> Unit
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (voiceState.captureState) {
                VoiceCaptureState.LISTENING,
                VoiceCaptureState.PROCESSING -> {
                    VoiceRecordingPanel(
                        voiceState = voiceState,
                        onStopCaptureAndProcess = onStopCaptureAndProcess,
                        onCancelListening = onCancelListening
                    )
                }

                VoiceCaptureState.REVIEWING,
                VoiceCaptureState.SENDING -> {
                    TranscriptReviewPanel(
                        draft = voiceState.draft,
                        captureState = voiceState.captureState,
                        matchResult = matchResult,
                        speakingId = voiceState.speakingId,
                        onDraftTextChange = onDraftTextChange,
                        onSelectAlternative = onSelectAlternative,
                        onSpeakExpected = { expectedText ->
                            onSpeakText(
                                "review_expected",
                                expectedText,
                                uiState.accent,
                                uiState.speechRate
                            )
                        },
                        onConfirmSend = { onConfirmVoiceDraft(voiceState.draft, matchResult) },
                        onRetryRecording = onRetryRecording,
                        onDiscardDraft = onDiscardVoiceDraft
                    )
                }

                VoiceCaptureState.IDLE,
                VoiceCaptureState.FAILED -> {
                    IdleOrFailedComposerBody(
                        uiState = uiState,
                        voiceState = voiceState,
                        micDenied = micDenied,
                        onSwitchConversationMode = onSwitchConversationMode,
                        onSelectGuidedPhrase = onSelectGuidedPhrase,
                        onToggleAssistedExamples = onToggleAssistedExamples,
                        onToggleSuggestions = onToggleSuggestions,
                        onSpeakText = onSpeakText,
                        onInputTextChange = onInputTextChange,
                        onSendTypedText = onSendTypedText,
                        onToggleInputMode = onToggleInputMode,
                        onOpenKeyboardForGuided = onOpenKeyboardForGuided,
                        onStartRecording = onStartRecording
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleOrFailedComposerBody(
    uiState: RoleplayUiState,
    voiceState: VoiceUiState,
    micDenied: Boolean,
    onSwitchConversationMode: (ConversationMode) -> Unit,
    onSelectGuidedPhrase: (SuggestedReply?) -> Unit,
    onToggleAssistedExamples: () -> Unit,
    onToggleSuggestions: () -> Unit,
    onSpeakText: (String, String, VoiceAccent, Float) -> Unit,
    onInputTextChange: (String) -> Unit,
    onSendTypedText: () -> Unit,
    onToggleInputMode: () -> Unit,
    onOpenKeyboardForGuided: (SuggestedReply?) -> Unit,
    onStartRecording: () -> Unit
) {
    val activeScroll = rememberScrollState()
    var showMoreExamplesInGuided by remember(
        uiState.sessionId,
        uiState.userTurnCount,
        uiState.currentNodeId
    ) {
        mutableStateOf(false)
    }

    val recommendedGuided = uiState.selectedGuidedPhrase ?: uiState.currentSuggestions.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .verticalScroll(activeScroll),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!uiState.isSessionFinished) {
            ModeSelectorBanner(
                currentMode = uiState.conversationMode,
                onSwitchMode = onSwitchConversationMode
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
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("voice_status_error_text")
            )
        }

        if (!uiState.isSessionFinished) {
            when (uiState.conversationMode) {
                ConversationMode.GUIDED -> {
                    if (recommendedGuided != null && uiState.inputMode == InputMode.VOICE) {
                        GuidedOrientationPanel(
                            recommendedPhrase = recommendedGuided,
                            suggestions = uiState.currentSuggestions,
                            showMoreExamples = showMoreExamplesInGuided,
                            speakingId = voiceState.speakingId,
                            onToggleMoreExamples = { showMoreExamplesInGuided = !showMoreExamplesInGuided },
                            onCloseMoreExamples = { showMoreExamplesInGuided = false },
                            onSelectPhrase = { idea ->
                                showMoreExamplesInGuided = false
                                onSelectGuidedPhrase(idea)
                            },
                            onSpeakPhrase = { id, text, customRate ->
                                onSpeakText(id, text, uiState.accent, customRate ?: uiState.speechRate)
                            },
                            onStartRecording = onStartRecording,
                            onOpenKeyboardFallback = { onOpenKeyboardForGuided(recommendedGuided) }
                        )
                    } else if (recommendedGuided != null && uiState.inputMode == InputMode.TEXT) {
                        SelectedPhraseCard(
                            phrase = recommendedGuided,
                            isListening = false,
                            speakingId = voiceState.speakingId,
                            onSpeakNormal = {
                                onSpeakText("sel_norm", recommendedGuided.english, uiState.accent, uiState.speechRate)
                            },
                            onSpeakSlow = {
                                onSpeakText("sel_slow", recommendedGuided.english, uiState.accent, 0.72f)
                            }
                        )
                    }
                }

                ConversationMode.ASSISTED -> {
                    val selected = uiState.selectedGuidedPhrase
                    if (selected != null) {
                        SelectedPhraseCard(
                            phrase = selected,
                            isListening = false,
                            speakingId = voiceState.speakingId,
                            onSpeakNormal = {
                                onSpeakText("sel_norm", selected.english, uiState.accent, uiState.speechRate)
                            },
                            onSpeakSlow = {
                                onSpeakText("sel_slow", selected.english, uiState.accent, 0.72f)
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { onSelectGuidedPhrase(null) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Limpar frase de referência")
                            }
                        }
                    }
                    uiState.assistedHints?.let { hints ->
                        AssistedHintCard(
                            hints = hints,
                            suggestions = uiState.currentSuggestions,
                            showExamples = uiState.showFullExamplesInAssisted,
                            speakingId = voiceState.speakingId,
                            onToggleExamples = onToggleAssistedExamples,
                            onSpeakSuggestion = { id, text ->
                                onSpeakText(id, text, uiState.accent, uiState.speechRate)
                            },
                            onSelectExampleToPractice = { idea ->
                                onSelectGuidedPhrase(idea)
                            }
                        )
                    }
                }

                ConversationMode.FREE -> {
                    val selected = uiState.selectedGuidedPhrase
                    if (selected != null) {
                        SelectedPhraseCard(
                            phrase = selected,
                            isListening = false,
                            speakingId = voiceState.speakingId,
                            onSpeakNormal = {
                                onSpeakText("sel_norm", selected.english, uiState.accent, uiState.speechRate)
                            },
                            onSpeakSlow = {
                                onSpeakText("sel_slow", selected.english, uiState.accent, 0.72f)
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { onSelectGuidedPhrase(null) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Limpar")
                            }
                        }
                    }

                    if (uiState.currentSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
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
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.showSuggestions && uiState.currentSuggestions.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.currentSuggestions.forEachIndexed { idx, idea ->
                                val ideaId = "idea_${uiState.messages.size}_$idx"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                        .clickable { onSelectGuidedPhrase(idea) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                        .testTag("suggestion_item_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSpeakText(ideaId, idea.english, uiState.accent, uiState.speechRate) },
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
                                        Text(text = idea.english, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = idea.portuguese,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Usar",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom input bar: keyboard fallback when InputMode.TEXT, or clean primary voice CTA for ASSISTED/FREE (and GUIDED if no suggestions)
        val showKeyboardBar = uiState.inputMode == InputMode.TEXT
        val showVoicePrimaryBar = uiState.inputMode == InputMode.VOICE &&
            (uiState.conversationMode != ConversationMode.GUIDED || recommendedGuided == null)

        if (showKeyboardBar) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSendTypedText() }),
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
                        onClick = onSendTypedText,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    TextButton(
                        onClick = onToggleInputMode,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("roleplay_switch_to_mic_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.guided_back_to_voice_cta),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        } else if (showVoicePrimaryBar) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    TactileButton(
                        text = stringResource(R.string.roleplay_mic_tap),
                        onClick = onStartRecording,
                        enabled = !uiState.isSending,
                        leadingIcon = Icons.Rounded.Mic,
                        height = 48.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("roleplay_mic_button")
                    )
                }

                OutlinedButton(
                    onClick = onToggleInputMode,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("roleplay_switch_to_keyboard_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = stringResource(R.string.cd_keyboard),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.guided_keyboard_fallback_cta),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
