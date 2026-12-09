package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GamificationRules
import com.example.model.AppUniverse
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.UserLevelInfo
import com.example.model.UserProfile
import com.example.ui.theme.FalaUpThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SciFiCinemaAlt
import com.example.ui.theme.SciFiCinemaBg
import com.example.ui.theme.SciFiCinemaBorder
import com.example.ui.theme.SciFiCoral
import com.example.ui.theme.SciFiTealDark
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Prestige streaming sci-fi series spotlight banner ("Órbita do Inglês • Série Original").
 * Features starfield, glowing curved planetary horizon, subtle scanlines, Astro mascot,
 * and a quick "Continuar" play CTA for the next episode.
 */
@Composable
fun SciFiSpotlightHero(
    profile: UserProfile,
    levelInfo: UserLevelInfo,
    nextScenario: Scenario,
    nextEpisodeCode: String,
    onContinueNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "live_dot")
    val dotAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(SciFiCinemaBg, Color(0xFF0E2240), Color(0xFF0A1426))
                )
            )
            .border(1.2.dp, SciFiCinemaBorder, shape)
    ) {
        // Starfield + curved luminous planet horizon + subtle CRT scanlines
        Canvas(modifier = Modifier.matchParentSize()) {
            val stars = listOf(
                0.08f to 0.16f, 0.19f to 0.32f, 0.29f to 0.12f, 0.44f to 0.22f,
                0.56f to 0.14f, 0.67f to 0.28f, 0.84f to 0.15f, 0.92f to 0.38f,
                0.14f to 0.62f, 0.39f to 0.54f, 0.74f to 0.66f, 0.90f to 0.72f
            )
            stars.forEachIndexed { idx, (fx, fy) ->
                drawCircle(
                    color = Color.White.copy(alpha = if (idx % 3 == 0) 0.75f else 0.38f),
                    radius = (if (idx % 4 == 0) 1.8f else 1.1f).dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
            // Glowing planet horizon arc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SciFiTealDark.copy(alpha = 0.28f),
                        Color(0xFF4F46E5).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.42f),
                    radius = size.width * 0.52f
                ),
                radius = size.width * 0.52f,
                center = Offset(size.width * 0.82f, size.height * 0.42f)
            )
            // Ultra-subtle cinema scanlines
            val lineGap = 5.dp.toPx()
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = Color.White.copy(alpha = 0.025f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += lineGap
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top streaming eyebrow tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(SciFiCoral.copy(alpha = dotAlpha))
                    )
                    Text(
                        text = "SÉRIE ORIGINAL • 4 TEMPORADAS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 0.9.sp
                        ),
                        color = SciFiTealDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "NV.${levelInfo.level}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = AppUniverse.SPACE.worldNamePt.uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = "Cmdt. ${profile.displayName} • ${levelInfo.titlePt}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB4C6E7)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "A seguir ($nextEpisodeCode): ${nextScenario.titlePt}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                UniverseMascot(
                    universe = AppUniverse.SPACE,
                    size = 84.dp,
                    showVoiceAura = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onContinueNext,
                    shape = RoundedCornerShape(8.dp),
                    color = SciFiCoral,
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Continuar $nextEpisodeCode",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "SYNC",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = Color(0xFF93A8CE),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${profile.xpTotal}/${levelInfo.nextLevelXp}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = SciFiTealDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(levelInfo.progress.coerceAtLeast(0.05f))
                                .clip(RoundedCornerShape(50))
                                .background(SciFiTealDark)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact streaming binge-goal & "Episódio Especial" telemetry card.
 */
@Composable
fun SciFiMissionBriefBar(
    todayCount: Int,
    dailyGoal: Int,
    dailyChallenge: Scenario,
    onStartDaily: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val remaining = (dailyGoal - todayCount).coerceAtLeast(0)

    TactileCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_goal_card"),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DailyGoalRing(completed = todayCount, goal = dailyGoal, size = 56.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "META DE MARATONA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (remaining == 0) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = when (remaining) {
                        0 -> "Meta de hoje alcançada! Sinal em 100%."
                        1 -> "Falta 1 episódio hoje para manter sua sequência."
                        else -> "Faltam $remaining episódios hoje na programação."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (ext.isDark) SciFiCinemaAlt else Color(0xFF0E1B31))
                .border(1.dp, SciFiCoral.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "● ESPECIAL • +${GamificationRules.DAILY_CHALLENGE_BONUS_XP} XP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = SciFiCoral,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dailyChallenge.titlePt,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onStartDaily,
                shape = RoundedCornerShape(8.dp),
                color = SciFiCoral,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("daily_challenge_start_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Play",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Interactive Season selector bar allowing binge-browsing one season or seeing the full guide.
 */
@Composable
fun SciFiSeasonSelector(
    selectedSeason: ScenarioCategory?,
    onSelectSeason: (ScenarioCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SeasonPillChip(
            label = "Todas (T1–T4)",
            selected = selectedSeason == null,
            accent = MaterialTheme.colorScheme.primary,
            onClick = { onSelectSeason(null) }
        )
        ScenarioCategory.entries.forEachIndexed { idx, cat ->
            SeasonPillChip(
                label = "T${idx + 1} • ${cat.shortLabelPt}",
                selected = selectedSeason == cat,
                accent = categoryAccentColor(cat),
                onClick = { onSelectSeason(if (selectedSeason == cat) null else cat) }
            )
        }
    }
}

@Composable
private fun SeasonPillChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

/**
 * Streaming Season header with episode count and thin watched progress track.
 */
@Composable
fun SciFiSeasonHeader(
    seasonNumber: Int,
    title: String,
    categoryLabel: String,
    doneCount: Int,
    totalCount: Int,
    category: ScenarioCategory,
    onClickCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(category)
    val fraction = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClickCatalog)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "TEMPORADA 0$seasonNumber • ${categoryLabel.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 0.8.sp
                    ),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$doneCount/$totalCount EP.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = accent,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ListAlt,
                    contentDescription = "Ver catálogo da temporada",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Thin streaming completion rail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
            }
        }
    }
}

/**
 * Vertical streaming episode timeline: left luminous transmission rail +
 * widescreen cinematic 16:10 Episode Cards with category artwork, mono timecodes, and watched bars.
 */
@Composable
fun SciFiEpisodeTimeline(
    seasonNumber: Int,
    scenarios: List<Scenario>,
    category: ScenarioCategory,
    completedIds: Set<String>,
    nextScenarioId: String,
    dailyChallengeId: String,
    bestScores: Map<String, Int>,
    onOpenScenario: (Scenario, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(category)
    val railTrack = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        scenarios.forEachIndexed { idx, scenario ->
            val epNum = idx + 1
            val epCode = "S0${seasonNumber}E0$epNum"
            val isCompleted = scenario.id in completedIds
            val isNext = scenario.id == nextScenarioId
            val isDaily = scenario.id == dailyChallengeId
            val score = bestScores[scenario.id]

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left vertical timeline transmission rail
                Column(
                    modifier = Modifier
                        .width(18.dp)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .weight(0.45f)
                            .background(if (idx == 0) Color.Transparent else railTrack)
                    )
                    Box(
                        modifier = Modifier
                            .size(if (isNext) 14.dp else 11.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCompleted -> accent
                                    isNext -> SciFiCoral
                                    else -> MaterialTheme.colorScheme.background
                                }
                            )
                            .border(
                                width = 2.dp,
                                color = when {
                                    isCompleted -> accent
                                    isNext -> SciFiCoral
                                    else -> railTrack
                                },
                                shape = CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .weight(0.55f)
                            .background(if (idx == scenarios.lastIndex) Color.Transparent else railTrack)
                    )
                }

                // Cinematic Episode Card
                Surface(
                    onClick = { onOpenScenario(scenario, isDaily) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isNext) 1.6.dp else 1.dp,
                        color = when {
                            isNext -> SciFiCoral
                            isCompleted -> accent.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.outline
                        }
                    ),
                    shadowElevation = if (FalaUpThemeTokens.colors.isDark) 0.dp else 2.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("trail_node_${scenario.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Widescreen episode poster thumbnail
                        Box(
                            modifier = Modifier
                                .width(96.dp)
                                .height(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SciFiCinemaBg)
                        ) {
                            Image(
                                painter = painterResource(category.bannerRes),
                                contentDescription = scenario.titlePt,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                SciFiCinemaBg.copy(alpha = 0.65f),
                                                accent.copy(alpha = 0.35f)
                                            )
                                        )
                                    )
                            )
                            // Mono episode number top-left
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.68f))
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "E0$epNum",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            // Centered play / watched button overlay
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCompleted -> accent.copy(alpha = 0.92f)
                                            isNext -> SciFiCoral.copy(alpha = 0.95f)
                                            else -> Color.Black.copy(alpha = 0.58f)
                                        }
                                    )
                                    .border(1.2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // Bottom streaming watched progress bar
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(3.5.dp)
                                    .background(Color.White.copy(alpha = 0.25f))
                            ) {
                                val watchedFrac = when {
                                    isCompleted -> 1f
                                    isNext -> 0.32f
                                    else -> 0f
                                }
                                if (watchedFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(watchedFrac)
                                            .background(if (isCompleted) accent else SciFiCoral)
                                    )
                                }
                            }
                        }

                        // Right side metadata & synopsis
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$epCode • ${scenario.estimatedMinutes}m",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = when {
                                        isNext -> SciFiCoral
                                        isCompleted -> accent
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                when {
                                    isNext -> Text(
                                        text = "PRÓXIMO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = SciFiCoral,
                                        maxLines = 1
                                    )
                                    isDaily && !isCompleted -> Text(
                                        text = "BÔNUS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = SciFiCoral,
                                        maxLines = 1
                                    )
                                    isCompleted && score != null -> Text(
                                        text = "$score%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = accent,
                                        maxLines = 1
                                    )
                                }
                            }

                            Text(
                                text = scenario.titlePt,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = scenario.subtitlePt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LevelBadgePill(level = scenario.level)
                                Text(
                                    text = "+${scenario.baseXp} XP",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = accent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
