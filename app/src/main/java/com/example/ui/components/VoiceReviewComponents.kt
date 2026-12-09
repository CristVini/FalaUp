package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FalaUpThemeTokens
import com.example.voice.VoiceCaptureState
import com.example.voice.VoiceDraftState
import com.example.voice.VoiceUiState
import com.falaup.dialogue.language.GuidedPhraseMatchResult
import com.falaup.dialogue.language.PhraseMatchClassification

@Composable
fun VoiceRecordingPanel(
    voiceState: VoiceUiState,
    onStopCaptureAndProcess: () -> Unit,
    onCancelListening: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val isProcessing = voiceState.captureState == VoiceCaptureState.PROCESSING
    val expected = voiceState.draft.expectedPhrase
    val expectedPt = voiceState.draft.expectedTranslationPt

    TactileCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_recording_panel"),
        contentPadding = PaddingValues(16.dp),
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        borderColor = MaterialTheme.colorScheme.primary
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!expected.isNullOrBlank()) {
                Surface(
                    shape = universeCardShape(ext.universe, 10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.guided_selected_reference_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = expected,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!expectedPt.isNullOrBlank()) {
                            Text(
                                text = expectedPt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                }
                Text(
                    text = if (isProcessing) {
                        stringResource(R.string.voice_processing_title)
                    } else {
                        stringResource(R.string.voice_recording_title)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            VoiceWaveform(
                rmsLevel = voiceState.rmsLevel,
                isListening = !isProcessing,
                barColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )

            // Fixed-height bounded preview container avoids layout jumps while streaming partials
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp, max = 128.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = voiceState.partialTranscript.ifBlank {
                        "Fale em inglês no seu ritmo…"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (voiceState.partialTranscript.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (voiceState.partialTranscript.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("voice_partial_transcript_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCancelListening,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .testTag("voice_cancel_recording_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    TactileButton(
                        text = stringResource(R.string.voice_stop_capture_cta),
                        onClick = onStopCaptureAndProcess,
                        enabled = !isProcessing,
                        leadingIcon = Icons.Rounded.Stop,
                        containerColor = MaterialTheme.colorScheme.error,
                        ledgeColor = MaterialTheme.colorScheme.error,
                        height = 48.dp,
                        modifier = Modifier.testTag("voice_finish_capture_btn")
                    )
                }
            }
        }
    }
}

@Composable
fun TranscriptReviewPanel(
    draft: VoiceDraftState,
    captureState: VoiceCaptureState,
    matchResult: GuidedPhraseMatchResult?,
    speakingId: String?,
    onDraftTextChange: (String) -> Unit,
    onSelectAlternative: (String) -> Unit,
    onSpeakExpected: (String) -> Unit,
    onConfirmSend: () -> Unit,
    onRetryRecording: () -> Unit,
    onDiscardDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val isSending = captureState == VoiceCaptureState.SENDING
    val scrollState = rememberScrollState()

    TactileCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .testTag("transcript_review_panel"),
        contentPadding = PaddingValues(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.primary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.voice_review_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = onDiscardDraft,
                    enabled = !isSending,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("discard_transcript_button")
                ) {
                    Text(
                        text = stringResource(R.string.voice_review_discard_cta),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (draft.isPartialFallback) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = draft.errorMessage ?: stringResource(R.string.voice_review_partial_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            } else if (!draft.errorMessage.isNullOrBlank()) {
                Text(
                    text = draft.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // 1. Reference phrase (when practicing a selected or expected phrase)
            val expected = draft.expectedPhrase
            if (!expected.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.voice_review_reference_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = universeCardShape(ext.universe, 10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = expected,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!draft.expectedTranslationPt.isNullOrBlank()) {
                                    Text(
                                        text = draft.expectedTranslationPt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onSpeakExpected(expected) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_play_audio),
                                    tint = if (speakingId == "review_expected") {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. What was heard (editable TranscriptEditor)
            TranscriptEditor(
                text = draft.editedText,
                originalTranscript = draft.finalTranscriptOriginal,
                enabled = !isSending,
                onTextChange = onDraftTextChange
            )

            // 3. Possible semantic differences (deterministic GuidedPhraseMatcher)
            if (matchResult != null) {
                SemanticMatchFeedbackBlock(matchResult = matchResult)
            }

            // 4. Alternative recognizer hypotheses (when available)
            if (draft.alternatives.size > 1) {
                RecognitionAlternatives(
                    alternatives = draft.alternatives,
                    selectedText = draft.editedText,
                    enabled = !isSending,
                    onSelect = onSelectAlternative
                )
            }

            // 5. Confirm & Send (explicit action)
            ConfirmTranscriptButton(
                enabled = draft.editedText.isNotBlank() && !isSending,
                isSending = isSending,
                onClick = onConfirmSend
            )

            // 6. Retry Recording
            RetryRecordingButton(
                enabled = !isSending,
                onClick = onRetryRecording
            )
        }
    }
}

@Composable
fun TranscriptEditor(
    text: String,
    originalTranscript: String,
    enabled: Boolean,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.voice_review_heard_label),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            enabled = enabled,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("transcript_review_editor")
        )
        if (originalTranscript.isNotBlank() && text.trim() != originalTranscript.trim()) {
            Text(
                text = "Transcrição original: \"$originalTranscript\"",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SemanticMatchFeedbackBlock(
    matchResult: GuidedPhraseMatchResult
) {
    val (badgeLabel, bg, fg) = when (matchResult.classification) {
        PhraseMatchClassification.EXACT_MATCH -> Triple(
            "Correspondência exata",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        PhraseMatchClassification.EQUIVALENT -> Triple(
            "Frase equivalente",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        PhraseMatchClassification.REVIEW_REQUIRED -> Triple(
            "Revisar diferença",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        PhraseMatchClassification.MEANING_MISMATCH -> Triple(
            "Significado diferente",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        PhraseMatchClassification.UNSUPPORTED -> Triple(
            "Fora da cobertura",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("semantic_match_feedback"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.voice_review_diff_label),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = bg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (
                            matchResult.classification == PhraseMatchClassification.EXACT_MATCH ||
                            matchResult.classification == PhraseMatchClassification.EQUIVALENT
                        ) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Warning
                        },
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = fg
                    )
                }
                Text(
                    text = matchResult.explanationPt,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg
                )
                matchResult.differencesPt.forEach { diff ->
                    Text(
                        text = "• $diff",
                        style = MaterialTheme.typography.labelSmall,
                        color = fg
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecognitionAlternatives(
    alternatives: List<String>,
    selectedText: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.voice_review_alternatives_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            alternatives.forEachIndexed { idx, option ->
                val isCurrent = option.trim() == selectedText.trim()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) { onSelect(option) }
                        .testTag("voice_alternative_chip_$idx")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmTranscriptButton(
    enabled: Boolean,
    isSending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TactileButton(
        text = if (isSending) "Enviando…" else stringResource(R.string.voice_review_confirm_cta),
        onClick = onClick,
        enabled = enabled,
        leadingIcon = Icons.AutoMirrored.Rounded.Send,
        height = 50.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("confirm_transcript_button")
    )
}

@Composable
fun RetryRecordingButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("retry_recording_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.voice_review_retry_cta),
            style = MaterialTheme.typography.labelLarge
        )
    }
}
