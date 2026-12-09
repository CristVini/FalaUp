package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.GamificationRules
import com.example.model.AppUniverse
import com.example.model.SavedPhrase
import com.example.model.SessionSummaryRecord
import com.example.model.VoiceAccent
import com.example.ui.components.StarRatingRow
import com.example.ui.components.TactileButton
import com.example.ui.components.TactileCard
import com.example.ui.components.UniverseMascot
import com.example.ui.components.categoryAccentColor
import com.example.ui.theme.FalaUpThemeTokens

private enum class NotebookSubTab { PHRASES, HISTORY }

@Composable
fun NotebookScreen(
    universe: AppUniverse,
    phrases: List<SavedPhrase>,
    sessions: List<SessionSummaryRecord>,
    accent: VoiceAccent,
    speakingId: String?,
    onSpeak: (id: String, text: String, accent: VoiceAccent, rate: Float) -> Unit,
    onToggleMastered: (SavedPhrase) -> Unit,
    onDeletePhrase: (Long) -> Unit,
    onOpenSession: (SessionSummaryRecord) -> Unit,
    onExploreScenarios: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 24.dp),
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(NotebookSubTab.PHRASES) }
    var showMastered by remember { mutableStateOf(false) }
    var drillActive by remember { mutableStateOf(false) }

    val reviewPhrases = remember(phrases) { phrases.filter { !it.mastered } }
    val masteredPhrases = remember(phrases) { phrases.filter { it.mastered } }
    val displayedPhrases = if (showMastered) masteredPhrases else reviewPhrases

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("notebook_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${universe.notebookLabelPt} de frases",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = universe.worldNamePt,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Segmented toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SegmentTab(
                    label = "${stringResource(R.string.notebook_tab_phrases)} (${phrases.size})",
                    selected = activeTab == NotebookSubTab.PHRASES,
                    onClick = { activeTab = NotebookSubTab.PHRASES },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("notebook_tab_phrases")
                )
                SegmentTab(
                    label = "${stringResource(R.string.notebook_tab_history)} (${sessions.size})",
                    selected = activeTab == NotebookSubTab.HISTORY,
                    onClick = { activeTab = NotebookSubTab.HISTORY },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("notebook_tab_history")
                )
            }
        }

        if (activeTab == NotebookSubTab.PHRASES) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !showMastered,
                        onClick = { showMastered = false },
                        label = {
                            Text("${stringResource(R.string.notebook_filter_review)} (${reviewPhrases.size})")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("notebook_filter_review")
                    )
                    FilterChip(
                        selected = showMastered,
                        onClick = { showMastered = true },
                        label = {
                            Text("${stringResource(R.string.notebook_filter_mastered)} (${masteredPhrases.size})")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("notebook_filter_mastered")
                    )
                }
            }

            if (reviewPhrases.isNotEmpty() && !showMastered) {
                item {
                    TactileButton(
                        text = stringResource(R.string.notebook_start_drill),
                        leadingIcon = Icons.Rounded.PlayArrow,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        ledgeColor = FalaUpThemeTokens.colors.secondaryLedge,
                        height = 48.dp,
                        onClick = { drillActive = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notebook_start_drill_button")
                    )
                }
            }

            if (displayedPhrases.isEmpty()) {
                item {
                    TactileCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UniverseMascot(
                                universe = universe,
                                size = 72.dp
                            )
                            Text(
                                text = if (showMastered) "Nenhuma frase dominada ainda"
                                else stringResource(R.string.notebook_empty_phrases_title),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (showMastered) "Revise suas frases salvas e marque como dominadas para ganhar +5 XP."
                                else stringResource(R.string.notebook_empty_phrases_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (phrases.isEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                TactileButton(
                                    text = stringResource(R.string.home_empty_session_cta),
                                    onClick = onExploreScenarios,
                                    height = 48.dp
                                )
                            }
                        }
                    }
                }
            } else {
                items(displayedPhrases, key = { it.id }) { phrase ->
                    val normalId = "phrase_${phrase.id}"
                    val slowId = "phrase_slow_${phrase.id}"
                    TactileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phrase_card_${phrase.id}"),
                        borderColor = if (phrase.mastered) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else MaterialTheme.colorScheme.outline
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${phrase.category.labelPt.uppercase()} • ${phrase.sourceScenarioTitlePt}",
                                style = MaterialTheme.typography.labelSmall,
                                color = categoryAccentColor(phrase.category),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeletePhrase(phrase.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = phrase.englishText,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (phrase.portugueseText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = phrase.portugueseText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (phrase.notePt.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = phrase.notePt,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { onSpeak(normalId, phrase.englishText, accent, 1.0f) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    imageVector = if (speakingId == normalId) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_play_audio),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onSpeak(slowId, phrase.englishText, accent, 0.72f) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SlowMotionVideo,
                                    contentDescription = stringResource(R.string.roleplay_listen_slow),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (phrase.mastered) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { onToggleMastered(phrase) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (phrase.mastered) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (phrase.mastered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (phrase.mastered) "Dominada" else "Marcar dominada",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (phrase.mastered) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // History tab
            if (sessions.isEmpty()) {
                item {
                    TactileCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UniverseMascot(
                                universe = universe,
                                size = 72.dp
                            )
                            Text(
                                text = stringResource(R.string.notebook_empty_history_title),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.notebook_empty_history_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            TactileButton(
                                text = stringResource(R.string.home_empty_session_cta),
                                onClick = onExploreScenarios,
                                height = 48.dp
                            )
                        }
                    }
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    TactileCard(
                        onClick = { onOpenSession(session) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_card_${session.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${session.category.labelPt.uppercase()} • ${GamificationRules.formatShortDatePt(session.createdAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = categoryAccentColor(session.category)
                                )
                                Text(
                                    text = session.scenarioTitlePt,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${session.missionsCompletedCount}/${session.totalMissions} missões • ${session.turnCount} turnos • +${session.xpEarned} XP",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${session.overallScore}%",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                StarRatingRow(stars = session.stars, starSize = 15.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (drillActive && reviewPhrases.isNotEmpty()) {
        PhraseDrillDialog(
            phrases = reviewPhrases,
            accent = accent,
            onSpeak = onSpeak,
            onMarkMastered = { phrase -> onToggleMastered(phrase) },
            onDismiss = { drillActive = false }
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .then(
                if (selected) Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(14.dp)
                ) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun PhraseDrillDialog(
    phrases: List<SavedPhrase>,
    accent: VoiceAccent,
    onSpeak: (id: String, text: String, accent: VoiceAccent, rate: Float) -> Unit,
    onMarkMastered: (SavedPhrase) -> Unit,
    onDismiss: () -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, (phrases.size - 1).coerceAtLeast(0))
    val current = phrases.getOrNull(safeIndex) ?: run {
        onDismiss()
        return
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.notebook_drill_title)} (${safeIndex + 1}/${phrases.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.notebook_drill_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = current.englishText,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        if (current.portugueseText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = current.portugueseText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSpeak("drill_norm_${current.id}", current.englishText, accent, 1.0f) }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Normal")
                    }
                    OutlinedButton(
                        onClick = { onSpeak("drill_slow_${current.id}", current.englishText, accent, 0.72f) }
                    ) {
                        Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lento")
                    }
                }
                TactileButton(
                    text = stringResource(R.string.notebook_drill_master),
                    onClick = {
                        onMarkMastered(current)
                        if (phrases.size <= 1) onDismiss()
                    },
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                if (phrases.size > 1) {
                    OutlinedButton(
                        onClick = { index = (safeIndex + 1) % phrases.size },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(stringResource(R.string.notebook_drill_next))
                    }
                }
            }
        }
    }
}
