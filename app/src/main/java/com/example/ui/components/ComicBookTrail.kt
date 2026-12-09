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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GamificationRules
import com.example.model.AppUniverse
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.UserLevelInfo
import com.example.model.UserProfile
import com.example.ui.theme.BangersFontFamily
import com.example.ui.theme.ComicCaptionYellow
import com.example.ui.theme.ComicCrimson
import com.example.ui.theme.ComicInk
import com.example.ui.theme.ComicYellow
import com.example.ui.theme.FalaUpThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Comic-book splash cover banner with radial action speed-rays, Spark mascot,
 * pointed comic speech bubble, and yellow narrator caption strip.
 */
@Composable
fun ComicHeroSplash(
    profile: UserProfile,
    levelInfo: UserLevelInfo,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val shape = RoundedCornerShape(8.dp)

    Box(modifier = modifier.fillMaxWidth().padding(end = 4.dp, bottom = 4.dp)) {
        // Solid comic ink offset drop shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .clip(shape)
                .background(ext.cardLedge)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(ext.bannerStart, Color(0xFF1F45A8), ext.bannerEnd)
                    )
                )
                .border(2.8.dp, ext.inkBorder, shape)
        ) {
            // Radial comic starburst rays behind Spark
            Canvas(modifier = Modifier.matchParentSize()) {
                val origin = Offset(size.width * 0.16f, size.height * 0.52f)
                val rayCount = 16
                val maxR = size.maxDimension * 1.2f
                for (i in 0 until rayCount) {
                    val a1 = (i * (360f / rayCount)) * PI.toFloat() / 180f
                    val a2 = (i * (360f / rayCount) + (180f / rayCount) * 0.65f) * PI.toFloat() / 180f
                    val p = Path().apply {
                        moveTo(origin.x, origin.y)
                        lineTo(origin.x + cos(a1) * maxR, origin.y + sin(a1) * maxR)
                        lineTo(origin.x + cos(a2) * maxR, origin.y + sin(a2) * maxR)
                        close()
                    }
                    drawPath(p, color = Color.White.copy(alpha = 0.11f))
                }
                // Halftone corner dots bottom-right
                val step = 11.dp.toPx()
                for (row in 0..4) {
                    for (col in 0..6) {
                        val cx = size.width - col * step - 6.dp.toPx()
                        val cy = size.height - row * step - 6.dp.toPx()
                        val r = ((5 - row) * 0.45f).coerceAtLeast(0.8f).dp.toPx()
                        drawCircle(ComicYellow.copy(alpha = 0.22f), r, Offset(cx, cy))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Yellow narrator caption box pinned top-left + Issue tag top-right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(ComicCaptionYellow, RoundedCornerShape(2.dp))
                            .border(1.8.dp, ComicInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ED. ATUAL • ${AppUniverse.HEROES.worldNamePt.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp
                            ),
                            color = ComicInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .rotate(-3f)
                            .background(ComicCrimson, RoundedCornerShape(4.dp))
                            .border(1.8.dp, ComicInk, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "NV. ${levelInfo.level}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = BangersFontFamily,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 1.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Mascot + pointed comic speech bubble
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniverseMascot(
                        universe = AppUniverse.HEROES,
                        size = 84.dp,
                        showVoiceAura = true
                    )
                    // Speech bubble with triangular comic tail on the left
                    Box(modifier = Modifier.weight(1f)) {
                        Canvas(
                            modifier = Modifier
                                .size(14.dp, 18.dp)
                                .align(Alignment.CenterStart)
                                .offset(x = (-8).dp, y = 2.dp)
                        ) {
                            val tail = Path().apply {
                                moveTo(size.width, 0f)
                                lineTo(0f, size.height * 0.55f)
                                lineTo(size.width, size.height)
                                close()
                            }
                            drawPath(tail, color = Color.White)
                            drawLine(ComicInk, Offset(size.width, 0f), Offset(0f, size.height * 0.55f), 2.2.dp.toPx())
                            drawLine(ComicInk, Offset(0f, size.height * 0.55f), Offset(size.width, size.height), 2.2.dp.toPx())
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(2.2.dp, ComicInk)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "EI, ${profile.displayName.uppercase()}!",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = BangersFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.9.sp
                                    ),
                                    color = ext.bannerStart
                                )
                                Text(
                                    text = AppUniverse.HEROES.mascotGreetingPt,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ComicInk
                                )
                            }
                        }
                    }
                }

                // Inked XP Power Meter
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = levelInfo.titlePt.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                            color = ComicYellow
                        )
                        Text(
                            text = "${profile.xpTotal} / ${levelInfo.nextLevelXp} XP",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ComicInk.copy(alpha = 0.55f))
                            .border(1.8.dp, ComicInk, RoundedCornerShape(3.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(levelInfo.progress.coerceAtLeast(0.05f))
                                .background(
                                    Brush.horizontalGradient(listOf(ComicYellow, Color(0xFFFFA800)))
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dual-panel comic strip for the daily goal & bonus "Edição Extra" challenge.
 */
@Composable
fun ComicDailyStrip(
    todayCount: Int,
    dailyGoal: Int,
    dailyChallenge: Scenario,
    onStartDaily: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val remaining = (dailyGoal - todayCount).coerceAtLeast(0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("daily_goal_card"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left strip panel: Daily Goal counter
        TactileCard(
            modifier = Modifier
                .weight(0.39f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 16.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .background(ComicCaptionYellow, RoundedCornerShape(2.dp))
                        .border(1.3.dp, ComicInk, RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "META HOJE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ComicInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                DailyGoalRing(completed = todayCount, goal = dailyGoal, size = 56.dp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (remaining == 0) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ext.work,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = if (remaining == 0) "Concluída!" else "Falta $remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right strip panel: Edição Extra bonus
        TactileCard(
            modifier = Modifier
                .weight(0.61f)
                .fillMaxHeight(),
            containerColor = if (ext.isDark) Color(0xFF33270B) else ComicCaptionYellow,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(ComicCrimson, RoundedCornerShape(2.dp))
                            .border(1.3.dp, ComicInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "EDIÇÃO EXTRA",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "+${GamificationRules.DAILY_CHALLENGE_BONUS_XP} XP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                        color = if (ext.isDark) ComicYellow else ComicCrimson,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = dailyChallenge.titlePt,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (ext.isDark) Color.White else ComicInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                TactileButton(
                    text = "Entrar em cena!",
                    onClick = onStartDaily,
                    containerColor = ComicCrimson,
                    contentColor = Color.White,
                    leadingIcon = Icons.Rounded.Bolt,
                    height = 44.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_challenge_start_button")
                )
            }
        }
    }
}

/**
 * Comic-book cover masthead marking each issue (category).
 */
@Composable
fun ComicIssueHeader(
    issueNumber: Int,
    title: String,
    categoryLabel: String,
    doneCount: Int,
    totalCount: Int,
    category: ScenarioCategory,
    onClickCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val accent = categoryAccentColor(category)
    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, end = 4.dp, bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .clip(shape)
                .background(ext.cardLedge)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(shape)
                .background(accent)
                .border(2.5.dp, ext.inkBorder, shape)
                .clickable(onClick = onClickCatalog),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Classic comic corner issue stamp box (#01)
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
                    .background(ComicCaptionYellow)
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "ED.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black
                    ),
                    color = ComicInk
                )
                Text(
                    text = "#0$issueNumber",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = BangersFontFamily,
                        fontWeight = FontWeight.Normal
                    ),
                    color = ComicInk
                )
            }
            // Thick vertical ink divider
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(ext.inkBorder)
            )
            // Masthead title
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${categoryLabel.uppercase()} • $doneCount/$totalCount QUADROS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                    color = ComicYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(36.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.2f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = "Ver cenários da edição",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/**
 * Asymmetric 4-panel comic book page layout inside thick black gutters!
 * Panel 1: wide establishing panel
 * Panels 2 & 3: asymmetric side-by-side action panels (1.08 : 0.92)
 * Panel 4: climactic splash finale panel with speed-lines
 */
@Composable
fun ComicBookPageTrail(
    scenarios: List<Scenario>,
    category: ScenarioCategory,
    completedIds: Set<String>,
    nextScenarioId: String,
    dailyChallengeId: String,
    bestScores: Map<String, Int>,
    unitIdx: Int,
    onOpenScenario: (Scenario, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val accent = categoryAccentColor(category)
    val soft = categorySoftColor(category)
    val pageShape = RoundedCornerShape(6.dp)

    // White/dark comic paper page with thick outer border & crisp panel gutters
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 4.dp, bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .clip(pageShape)
                .background(ext.cardLedge.copy(alpha = 0.85f))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pageShape)
                .background(if (ext.isDark) Color(0xFF0E111D) else Color.White)
                .border(2.5.dp, ext.inkBorder, pageShape)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (scenarios.isNotEmpty()) {
                val s0 = scenarios[0]
                ComicWidePanel(
                    panelNumber = 1,
                    scenario = s0,
                    category = category,
                    accent = accent,
                    softBg = soft,
                    isCompleted = s0.id in completedIds,
                    isNextUp = s0.id == nextScenarioId,
                    isDaily = s0.id == dailyChallengeId,
                    bestScore = bestScores[s0.id],
                    isFinale = false,
                    showMascot = false,
                    onClick = { onOpenScenario(s0, s0.id == dailyChallengeId) }
                )
            }

            if (scenarios.size >= 3) {
                val leftWeight = if (unitIdx % 2 == 0) 1.07f else 0.93f
                val rightWeight = if (unitIdx % 2 == 0) 0.93f else 1.07f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val s1 = scenarios[1]
                    val s2 = scenarios[2]
                    ComicCompactPanel(
                        panelNumber = 2,
                        scenario = s1,
                        accent = accent,
                        softBg = soft,
                        isCompleted = s1.id in completedIds,
                        isNextUp = s1.id == nextScenarioId,
                        isDaily = s1.id == dailyChallengeId,
                        bestScore = bestScores[s1.id],
                        onClick = { onOpenScenario(s1, s1.id == dailyChallengeId) },
                        modifier = Modifier
                            .weight(leftWeight)
                            .fillMaxHeight()
                    )
                    ComicCompactPanel(
                        panelNumber = 3,
                        scenario = s2,
                        accent = accent,
                        softBg = soft,
                        isCompleted = s2.id in completedIds,
                        isNextUp = s2.id == nextScenarioId,
                        isDaily = s2.id == dailyChallengeId,
                        bestScore = bestScores[s2.id],
                        onClick = { onOpenScenario(s2, s2.id == dailyChallengeId) },
                        modifier = Modifier
                            .weight(rightWeight)
                            .fillMaxHeight()
                    )
                }
            }

            if (scenarios.size >= 4) {
                val s3 = scenarios[3]
                ComicWidePanel(
                    panelNumber = 4,
                    scenario = s3,
                    category = category,
                    accent = accent,
                    softBg = soft,
                    isCompleted = s3.id in completedIds,
                    isNextUp = s3.id == nextScenarioId,
                    isDaily = s3.id == dailyChallengeId,
                    bestScore = bestScores[s3.id],
                    isFinale = true,
                    showMascot = unitIdx == 0,
                    onClick = { onOpenScenario(s3, s3.id == dailyChallengeId) }
                )
            }

            // Classic bottom-right comic page number footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (unitIdx < 3) "CONTINUA NA PRÓXIMA EDIÇÃO ▸" else "★ GRANDE FINAL DA TEMPORADA ★",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "PÁG. 0${unitIdx + 1}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BangersFontFamily,
                        fontWeight = FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ComicWidePanel(
    panelNumber: Int,
    scenario: Scenario,
    category: ScenarioCategory,
    accent: Color,
    softBg: Color,
    isCompleted: Boolean,
    isNextUp: Boolean,
    isDaily: Boolean,
    bestScore: Int?,
    isFinale: Boolean,
    showMascot: Boolean,
    onClick: () -> Unit
) {
    val ext = FalaUpThemeTokens.colors
    val borderColor = if (isNextUp) ComicCrimson else ext.inkBorder
    val borderWidth = if (isNextUp) 2.8.dp else 2.2.dp
    val panelBg = when {
        isFinale -> accent.copy(alpha = if (ext.isDark) 0.34f else 0.16f)
        isCompleted -> ComicYellow.copy(alpha = if (ext.isDark) 0.16f else 0.24f)
        else -> softBg
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(panelBg)
            .border(borderWidth, borderColor, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .testTag("trail_node_${scenario.id}")
    ) {
        // Subtle blended comic-tinted background art on the right edge for establishing panel 1
        if (panelNumber == 1) {
            Image(
                painter = painterResource(category.bannerRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.75f) }),
                alpha = if (ext.isDark) 0.22f else 0.20f,
                modifier = Modifier
                    .matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(panelBg.copy(alpha = 0.96f), panelBg.copy(alpha = 0.45f))
                        )
                    )
            )
        }

        // Speed lines / comic burst backdrop on Canvas
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 10.dp.toPx()
            for (r in 0..3) {
                for (c in 0..5) {
                    drawCircle(
                        color = accent.copy(alpha = 0.14f),
                        radius = (1.6f - r * 0.25f).coerceAtLeast(0.7f).dp.toPx(),
                        center = Offset(size.width - c * step - 6.dp.toPx(), r * step + 6.dp.toPx())
                    )
                }
            }
            if (isFinale) {
                for (i in 0..9) {
                    val y = size.height * (i / 9f)
                    drawLine(
                        color = accent.copy(alpha = 0.12f),
                        start = Offset(size.width * 0.65f, y),
                        end = Offset(size.width, y - 14.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(ComicCaptionYellow, RoundedCornerShape(2.dp))
                            .border(1.4.dp, ComicInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isFinale) "CLÍMAX • Q$panelNumber" else "QUADRO $panelNumber",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black
                            ),
                            color = ComicInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LevelBadgePill(level = scenario.level)
                    Text(
                        text = "+${scenario.baseXp} XP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                        color = accent,
                        maxLines = 1
                    )
                }

                Text(
                    text = scenario.titlePt,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "${scenario.subtitlePt} • ${scenario.estimatedMinutes} min",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right side: Starburst action stamp or mascot + icon
            Box(contentAlignment = Alignment.Center) {
                when {
                    isNextUp -> ComicStarburstBadge(
                        label = "AÇÃO!",
                        bgColor = ComicCrimson,
                        textColor = Color.White,
                        size = 66.dp,
                        pulse = true
                    )
                    isDaily && !isCompleted -> ComicStarburstBadge(
                        label = "+25!",
                        bgColor = ComicYellow,
                        textColor = ComicInk,
                        size = 64.dp,
                        pulse = true
                    )
                    isCompleted -> ComicCompletedStamp(score = bestScore)
                    showMascot -> UniverseMascot(
                        universe = AppUniverse.HEROES,
                        size = 58.dp,
                        animate = true
                    )
                    else -> {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent)
                                .border(2.dp, ComicInk, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = scenarioIcon(scenario.id),
                                contentDescription = scenario.titlePt,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicCompactPanel(
    panelNumber: Int,
    scenario: Scenario,
    accent: Color,
    softBg: Color,
    isCompleted: Boolean,
    isNextUp: Boolean,
    isDaily: Boolean,
    bestScore: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val panelBg = when {
        isCompleted -> ComicYellow.copy(alpha = if (ext.isDark) 0.14f else 0.22f)
        panelNumber % 2 == 0 -> MaterialTheme.colorScheme.surface
        else -> softBg.copy(alpha = 0.72f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(panelBg)
            .border(
                width = if (isNextUp) 2.6.dp else 2.2.dp,
                color = if (isNextUp) ComicCrimson else ext.inkBorder,
                shape = RoundedCornerShape(3.dp)
            )
            .clickable(onClick = onClick)
            .testTag("trail_node_${scenario.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .background(ComicCaptionYellow, RoundedCornerShape(2.dp))
                        .border(1.3.dp, ComicInk, RoundedCornerShape(2.dp))
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Q$panelNumber",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black
                        ),
                        color = ComicInk,
                        maxLines = 1
                    )
                }

                when {
                    isNextUp -> Box(
                        modifier = Modifier
                            .rotate(4f)
                            .background(ComicCrimson, RoundedCornerShape(2.dp))
                            .border(1.3.dp, ComicInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "AÇÃO!",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = BangersFontFamily,
                                fontWeight = FontWeight.Normal
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    isDaily && !isCompleted -> Box(
                        modifier = Modifier
                            .rotate(-4f)
                            .background(ComicYellow, RoundedCornerShape(2.dp))
                            .border(1.3.dp, ComicInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "BÔNUS!",
                            style = MaterialTheme.typography.labelSmall,
                            color = ComicInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    isCompleted -> Box(
                        modifier = Modifier
                            .background(ext.work, RoundedCornerShape(2.dp))
                            .border(1.3.dp, ComicInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${bestScore ?: 100}% ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    else -> Text(
                        text = scenario.level.code,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isCompleted) ComicYellow else accent)
                    .border(1.8.dp, ComicInk, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Rounded.Star else scenarioIcon(scenario.id),
                    contentDescription = scenario.titlePt,
                    tint = if (isCompleted) ComicInk else Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = scenario.titlePt,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = BangersFontFamily,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "+${scenario.baseXp} XP",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                    color = accent
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ComicStarburstBadge(
    label: String,
    bgColor: Color,
    textColor: Color,
    size: Dp,
    pulse: Boolean
) {
    val infinite = rememberInfiniteTransition(label = "burst")
    val wiggle by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "burst_wiggle"
    )
    Box(
        modifier = Modifier
            .size(size)
            .rotate(if (pulse) wiggle else -4f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spikes = 12
            val outerR = this.size.minDimension / 2f
            val innerR = outerR * 0.70f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val path = Path()
            for (i in 0 until spikes * 2) {
                val r = if (i % 2 == 0) outerR else innerR
                val angle = (PI * i / spikes).toFloat()
                val px = cx + r * cos(angle)
                val py = cy + r * sin(angle)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = bgColor)
            drawPath(path, color = ComicInk, style = Stroke(width = 2.dp.toPx()))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = BangersFontFamily,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.8.sp
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun ComicCompletedStamp(score: Int?) {
    Box(
        modifier = Modifier
            .rotate(-6f)
            .background(ComicYellow, RoundedCornerShape(4.dp))
            .border(2.dp, ComicInk, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = ComicInk,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "OK!",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = BangersFontFamily,
                        fontWeight = FontWeight.Normal
                    ),
                    color = ComicInk
                )
            }
            if (score != null) {
                Text(
                    text = "$score%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black
                    ),
                    color = ComicInk
                )
            }
        }
    }
}
