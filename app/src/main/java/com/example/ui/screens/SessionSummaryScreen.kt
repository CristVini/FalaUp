package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScenarioCatalog
import com.example.model.AppUniverse
import com.example.model.ScenarioCategory
import com.example.model.SessionSummaryRecord
import com.example.model.VoiceAccent
import com.example.model.XpBreakdown
import com.example.ui.components.FirebaseAiNoticeBanner
import com.example.ui.components.StarRatingRow
import com.example.ui.components.TactileButton
import com.example.ui.components.TactileCard
import com.example.ui.components.UniverseBannerDecoration
import com.example.ui.components.UniverseMascot
import com.example.ui.theme.FalaUpThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionSummaryScreen(
    record: SessionSummaryRecord,
    universe: AppUniverse,
    xpBreakdown: XpBreakdown?,
    currentStreak: Int,
    savedEnglishLower: Set<String>,
    accent: VoiceAccent,
    onSpeak: (id: String, text: String, accent: VoiceAccent, rate: Float) -> Unit,
    onSavePhrase: (english: String, portuguese: String, notePt: String, category: ScenarioCategory, sourceTitle: String) -> Unit,
    onPracticeAgain: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler(onBack = onDone)
    val ext = FalaUpThemeTokens.colors
    val scenario = remember(record.scenarioId) { ScenarioCatalog.findById(record.scenarioId) }

    var animateMetrics by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateMetrics = true }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (scenario != null) {
                        OutlinedButton(
                            onClick = onPracticeAgain,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("summary_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Repetir")
                        }
                    }
                    TactileButton(
                        text = stringResource(R.string.summary_back_home),
                        onClick = onDone,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("summary_done_button")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("summary_screen"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Top Bar
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDone) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                        Text(
                            text = stringResource(R.string.summary_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                // Celebration Hero Card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(ext.bannerLedge)
                            .padding(bottom = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(ext.bannerStart, ext.bannerEnd)
                                    )
                                )
                        ) {
                            UniverseBannerDecoration(
                                universe = universe,
                                modifier = Modifier.matchParentSize()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                UniverseMascot(
                                    universe = universe,
                                    size = 96.dp,
                                    showVoiceAura = true
                                )
                                Text(
                                    text = record.scenarioTitlePt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                                StarRatingRow(stars = record.stars, starSize = 32.dp)
                                Text(
                                    text = "${record.overallScore}%",
                                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                                Text(
                                    text = if (record.overallScore >= 75) universe.mascotCheerPt else record.encouragementPt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.96f),
                                    textAlign = TextAlign.Center
                                )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.secondary)
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.summary_xp_earned, record.xpEarned),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                                if (xpBreakdown != null && currentStreak > 0) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.2f))
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = ext.goldStar,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "$currentStreak ${if (currentStreak == 1) "dia" else "dias"}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                // XP Breakdown (only shown on freshly completed sessions)
                if (xpBreakdown != null) {
                    item {
                        TactileCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Detalhamento de XP",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            XpLine("Conclusão do cenário", xpBreakdown.baseXp)
                            if (xpBreakdown.missionsBonusXp > 0) {
                                XpLine("Bônus de missões (${record.missionsCompletedCount})", xpBreakdown.missionsBonusXp)
                            }
                            if (xpBreakdown.dailyChallengeBonusXp > 0) {
                                XpLine("Desafio do Dia", xpBreakdown.dailyChallengeBonusXp)
                            }
                            if (xpBreakdown.streakBonusXp > 0) {
                                XpLine("Bônus de ofensiva", xpBreakdown.streakBonusXp)
                            }
                        }
                    }
                }

                // Legacy simulated notice (for pre-v3 sessions migrated via MIGRATION_2_3)
                if (record.isLegacySimulated || record.isSampleAi) {
                    item {
                        FirebaseAiNoticeBanner(
                            text = stringResource(R.string.ai_demo_notice_summary)
                        )
                    }
                }

                // Incomplete session warning badge
                if (record.isIncomplete) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = stringResource(R.string.summary_incomplete_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Honest Deterministic Metrics OR preserved Legacy Sub-scores
                item {
                    TactileCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.summary_metrics_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = record.summaryPt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        if (record.isDeterministicRecord) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                MetricBar(
                                    label = stringResource(R.string.summary_metric_mission),
                                    score = record.overallScore,
                                    color = MaterialTheme.colorScheme.primary,
                                    animate = animateMetrics
                                )
                                if (record.autonomyPercent != null) {
                                    MetricBar(
                                        label = stringResource(R.string.summary_metric_autonomy),
                                        score = record.autonomyPercent,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        animate = animateMetrics
                                    )
                                } else {
                                    UnavailableMetricRow(
                                        label = stringResource(R.string.summary_metric_autonomy),
                                        valueText = stringResource(R.string.summary_metric_unavailable)
                                    )
                                }
                                if (record.comprehensionPercent != null) {
                                    MetricBar(
                                        label = stringResource(R.string.summary_metric_comprehension),
                                        score = record.comprehensionPercent,
                                        color = MaterialTheme.colorScheme.secondary,
                                        animate = animateMetrics
                                    )
                                } else {
                                    UnavailableMetricRow(
                                        label = stringResource(R.string.summary_metric_comprehension),
                                        valueText = stringResource(R.string.summary_metric_unavailable)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.summary_not_evaluated_notice),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                        .padding(16.dp)
                                        .testTag("summary_not_evaluated_notice")
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                MetricBar(
                                    label = stringResource(R.string.summary_metric_fluency),
                                    score = record.fluencyScore,
                                    color = MaterialTheme.colorScheme.primary,
                                    animate = animateMetrics
                                )
                                MetricBar(
                                    label = stringResource(R.string.summary_metric_grammar),
                                    score = record.grammarScore,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    animate = animateMetrics
                                )
                                MetricBar(
                                    label = stringResource(R.string.summary_metric_vocabulary),
                                    score = record.vocabularyScore,
                                    color = MaterialTheme.colorScheme.secondary,
                                    animate = animateMetrics
                                )
                                MetricBar(
                                    label = stringResource(R.string.summary_metric_naturalness),
                                    score = record.naturalnessScore,
                                    color = ext.daily,
                                    animate = animateMetrics
                                )
                            }
                        }
                    }
                }

                // Practiced Vocabulary Chips (deterministic sessions)
                if (record.practicedVocabulary.isNotEmpty()) {
                    item {
                        TactileCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.summary_vocab_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                record.practicedVocabulary.forEach { term ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Mission Checklist
                if (record.completedMissionTitles.isNotEmpty() || scenario != null) {
                    item {
                        TactileCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${stringResource(R.string.summary_missions_title)} (${record.missionsCompletedCount}/${record.totalMissions})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(16.dp))
                            val titlesToShow = if (record.isDeterministicRecord && record.completedMissionTitles.isNotEmpty()) {
                                record.completedMissionTitles
                            } else {
                                scenario?.missionsPt.orEmpty()
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                titlesToShow.forEach { title ->
                                    val done = title in record.completedMissionTitles
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Before & After Corrections
                if (record.corrections.isNotEmpty()) {
                    item {
                        TactileCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = stringResource(R.string.summary_corrections_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(16.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                record.corrections.forEachIndexed { idx, corr ->
                                    val saved = corr.betterVersion.trim().lowercase() in savedEnglishLower
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val isStyle = corr.kind == "style"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = stringResource(R.string.summary_user_said),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (isStyle) MaterialTheme.colorScheme.secondaryContainer
                                                        else MaterialTheme.colorScheme.tertiaryContainer
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = if (isStyle) {
                                                        stringResource(R.string.summary_correction_style_tag)
                                                    } else {
                                                        stringResource(R.string.summary_correction_grammar_tag)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isStyle) MaterialTheme.colorScheme.onSecondaryContainer
                                                    else MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = "\"${corr.userSaid}\"",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = stringResource(R.string.summary_better_way),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = corr.betterVersion,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { onSpeak("corr_$idx", corr.betterVersion, accent, 0.95f) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                    contentDescription = stringResource(R.string.cd_play_audio),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onSavePhrase(
                                                        corr.betterVersion,
                                                        "",
                                                        corr.explanationPt,
                                                        record.category,
                                                        record.scenarioTitlePt
                                                    )
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                    contentDescription = stringResource(R.string.roleplay_save_phrase),
                                                    tint = if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = corr.explanationPt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Useful Phrases
                if (record.usefulPhrases.isNotEmpty()) {
                    item {
                        TactileCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.summary_useful_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(16.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                record.usefulPhrases.forEachIndexed { idx, phrase ->
                                    val saved = phrase.english.trim().lowercase() in savedEnglishLower
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = phrase.english,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = phrase.portuguese,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (phrase.contextPt.isNotBlank()) {
                                                Text(
                                                    text = phrase.contextPt,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onSpeak("useful_$idx", phrase.english, accent, 0.95f) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = stringResource(R.string.cd_play_audio),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onSavePhrase(
                                                    phrase.english,
                                                    phrase.portuguese,
                                                    phrase.contextPt,
                                                    record.category,
                                                    record.scenarioTitlePt
                                                )
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                contentDescription = stringResource(R.string.roleplay_save_phrase),
                                                tint = if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun XpLine(label: String, xp: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "+$xp XP",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun MetricBar(
    label: String,
    score: Int,
    color: Color,
    animate: Boolean
) {
    val progress by animateFloatAsState(
        targetValue = if (animate) (score / 100f).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "metric_$label"
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "$score%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = color.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

@Composable
private fun UnavailableMetricRow(
    label: String,
    valueText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
