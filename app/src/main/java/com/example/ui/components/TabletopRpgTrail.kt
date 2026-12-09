package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Casino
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.FalaUpThemeTokens
import com.example.ui.theme.RpgAmberGold
import com.example.ui.theme.RpgWaxCrimson
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val romanNumerals = listOf("I", "II", "III", "IV", "V")

/**
 * Tabletop RPG Character Sheet header ("Ficha de Aventureiro") with octagonal Bardo portrait,
 * classic serif class title, stat squares, and segmented brass XP track.
 */
@Composable
fun RpgCharacterSheetHero(
    profile: UserProfile,
    levelInfo: UserLevelInfo,
    effectiveStreak: Int,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    TactileCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        // Sheet ribbon header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "✦ FICHA DE CAMPANHA ✦",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CinzelFontFamily,
                    letterSpacing = 1.2.sp
                ),
                color = ext.goldLedge
            )
            Text(
                text = AppUniverse.RPG.worldNamePt,
                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Octagonal portrait medallion
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CutCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(listOf(ext.bannerStart, ext.bannerEnd))
                    )
                    .border(2.2.dp, ext.goldStar, CutCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                UniverseMascot(
                    universe = AppUniverse.RPG,
                    size = 72.dp,
                    showVoiceAura = true
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${levelInfo.titlePt} • Nv. ${levelInfo.level}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "“${AppUniverse.RPG.mascotGreetingPt}”",
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // 3 Tabletop stat tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RpgStatTile(
                label = "NÍVEL",
                value = "${levelInfo.level}",
                modifier = Modifier.weight(1f)
            )
            RpgStatTile(
                label = "SELOS",
                value = "${profile.completedScenarioIds.size}/16",
                modifier = Modifier.weight(1f)
            )
            RpgStatTile(
                label = "CHAMA",
                value = "${effectiveStreak}d",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(16.dp))

        // Segmented antique brass XP bar
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "EXPERIÊNCIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CinzelFontFamily,
                        letterSpacing = 0.8.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${profile.xpTotal} / ${levelInfo.nextLevelXp} XP",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ext.goldLedge
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            ) {
                val h = size.height
                drawRect(color = ext.boardBg)
                val fillW = (size.width * levelInfo.progress).coerceAtLeast(size.width * 0.04f)
                drawRect(
                    brush = Brush.horizontalGradient(listOf(ext.travel, ext.goldStar)),
                    size = androidx.compose.ui.geometry.Size(fillW, h)
                )
                // Engraved segment notches
                for (i in 1..7) {
                    val nx = size.width * (i / 8f)
                    drawLine(
                        color = ext.inkBorder.copy(alpha = 0.55f),
                        start = Offset(nx, 0f),
                        end = Offset(nx, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                drawRect(color = ext.inkBorder, style = Stroke(width = 1.4.dp.toPx()))
            }
        }
    }
}

@Composable
private fun RpgStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val shape = CutCornerShape(6.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(ext.boardBg.copy(alpha = 0.72f))
            .border(1.dp, ext.inkBorder.copy(alpha = 0.6f), shape)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = CinzelFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tavern notice board for the daily ritual & crimson-wax-sealed contract of the day.
 */
@Composable
fun RpgTavernQuestBoard(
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
                        text = "Ritual Diário da Guilda",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CinzelFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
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
                        0 -> "Juramento de hoje cumprido! Volte amanhã."
                        1 -> "Complete mais 1 encontro para manter a chama."
                        else -> "Complete $remaining encontros hoje para manter a chama."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Pinned tavern contract with crimson wax seal
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CutCornerShape(8.dp))
                .background(ext.boardBg)
                .border(1.2.dp, RpgWaxCrimson.copy(alpha = 0.55f), CutCornerShape(8.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WaxSealEmblem(
                size = 40.dp,
                color = RpgWaxCrimson,
                icon = Icons.Rounded.Casino
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTRATO • +${GamificationRules.DAILY_CHALLENGE_BONUS_XP} XP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.5.sp
                    ),
                    color = RpgWaxCrimson,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dailyChallenge.titlePt,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TactileButton(
                text = "Rolar",
                onClick = onStartDaily,
                containerColor = RpgWaxCrimson,
                ledgeColor = ext.secondaryLedge,
                contentColor = Color.White,
                height = 44.dp,
                modifier = Modifier
                    .width(88.dp)
                    .testTag("daily_challenge_start_button")
            )
        }
    }
}

/**
 * Campaign Act scroll banner with Roman numeral crest.
 */
@Composable
fun RpgActScrollHeader(
    actIndex: Int,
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
    val roman = romanNumerals.getOrElse(actIndex) { "${actIndex + 1}" }
    val shape = CutCornerShape(10.dp)

    Surface(
        onClick = onClickCatalog,
        shape = shape,
        color = accent,
        border = BorderStroke(1.8.dp, ext.goldStar),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Roman numeral diamond crest
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CutCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.24f))
                    .border(1.5.dp, ext.goldStar, CutCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = roman,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = CinzelFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFFFFF2CC)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ATO $roman • ${categoryLabel.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CinzelFontFamily,
                        letterSpacing = 0.9.sp
                    ),
                    color = Color(0xFFFFEAB5),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$doneCount de $totalCount selos conquistados",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = "Abrir bestiário de cenários",
                tint = Color(0xFFFFF2CC),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Hand-drawn Tabletop RPG Campaign Map Board!
 * Displays a faint tactical hex-grid, inked compass rose, subtle mountain/pine landmarks,
 * and alternating D20 polyhedral encounter medallions paired with pinned quest note cards.
 */
@Composable
fun TabletopMapTrail(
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
    val boardShape = CutCornerShape(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(boardShape)
            .background(ext.boardBg)
            .border(1.6.dp, ext.inkBorder, boardShape)
    ) {
        // Map cartography backdrop: hex grid + compass rose + hand-inked peaks/trees
        Canvas(modifier = Modifier.matchParentSize()) {
            // Subtle inner dashed border
            val pad = 7.dp.toPx()
            drawRect(
                color = ext.inkBorder.copy(alpha = 0.45f),
                topLeft = Offset(pad, pad),
                size = androidx.compose.ui.geometry.Size(size.width - pad * 2, size.height - pad * 2),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )

            // Delicate hex tiles inside board
            val r = 20.dp.toPx()
            val h = (sqrt(3.0) * r).toFloat()
            val stepX = r * 1.5f
            val hexPath = Path()
            val cols = (size.width / stepX).toInt() + 1
            val rows = (size.height / h).toInt() + 1
            for (c in 0..cols) {
                val cx = c * stepX
                val yOff = if (c % 2 == 1) h * 0.5f else 0f
                for (row in 0..rows) {
                    val cy = row * h + yOff
                    hexPath.reset()
                    for (i in 0 until 6) {
                        val a = (PI / 3.0 * i).toFloat()
                        val px = cx + r * cos(a)
                        val py = cy + r * sin(a)
                        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                    }
                    hexPath.close()
                    drawPath(
                        hexPath,
                        color = ext.textureTint.copy(alpha = ext.textureTint.alpha * 1.15f),
                        style = Stroke(0.7.dp.toPx())
                    )
                }
            }

            // Inked Compass Rose (top-right watermark)
            val compCenter = Offset(size.width - 34.dp.toPx(), 32.dp.toPx())
            val compR = 16.dp.toPx()
            val inkSoft = ext.pathLine.copy(alpha = 0.35f)
            drawCircle(inkSoft, compR, compCenter, style = Stroke(1.dp.toPx()))
            for (i in 0 until 4) {
                val a = (i * PI / 2.0).toFloat()
                drawLine(
                    inkSoft,
                    Offset(compCenter.x + cos(a) * (compR + 4.dp.toPx()), compCenter.y + sin(a) * (compR + 4.dp.toPx())),
                    Offset(compCenter.x - cos(a) * (compR + 4.dp.toPx()), compCenter.y - sin(a) * (compR + 4.dp.toPx())),
                    1.2.dp.toPx()
                )
            }

            // Tiny hand-drawn mountain silhouettes bottom-left
            val mx = 22.dp.toPx()
            val my = size.height - 16.dp.toPx()
            val mtn = Path().apply {
                moveTo(mx, my)
                lineTo(mx + 12.dp.toPx(), my - 15.dp.toPx())
                lineTo(mx + 22.dp.toPx(), my)
                moveTo(mx + 16.dp.toPx(), my)
                lineTo(mx + 27.dp.toPx(), my - 11.dp.toPx())
                lineTo(mx + 36.dp.toPx(), my)
            }
            drawPath(mtn, color = inkSoft, style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            scenarios.forEachIndexed { idx, scenario ->
                val tokenOnLeft = (idx + unitIdx) % 2 == 0
                val isCompleted = scenario.id in completedIds
                val isNext = scenario.id == nextScenarioId
                val isDaily = scenario.id == dailyChallengeId
                val score = bestScores[scenario.id]

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenScenario(scenario, isDaily) }
                        .testTag("trail_node_${scenario.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tokenOnLeft) {
                        D20EncounterToken(
                            icon = scenarioIcon(scenario.id),
                            accentColor = accent,
                            isCompleted = isCompleted,
                            isNextUp = isNext,
                            isDailyBonus = isDaily && !isCompleted,
                            encounterNumber = idx + 1,
                            contentDescription = scenario.titlePt
                        )
                        PinnedQuestNote(
                            scenario = scenario,
                            accent = accent,
                            isCompleted = isCompleted,
                            isNextUp = isNext,
                            isDaily = isDaily && !isCompleted,
                            bestScore = score,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        PinnedQuestNote(
                            scenario = scenario,
                            accent = accent,
                            isCompleted = isCompleted,
                            isNextUp = isNext,
                            isDaily = isDaily && !isCompleted,
                            bestScore = score,
                            modifier = Modifier.weight(1f)
                        )
                        D20EncounterToken(
                            icon = scenarioIcon(scenario.id),
                            accentColor = accent,
                            isCompleted = isCompleted,
                            isNextUp = isNext,
                            isDailyBonus = isDaily && !isCompleted,
                            encounterNumber = idx + 1,
                            contentDescription = scenario.titlePt
                        )
                    }
                }

                // Hand-inked curved treasure trail connector to the next encounter token
                if (idx < scenarios.lastIndex) {
                    val nextOnLeft = (idx + 1 + unitIdx) % 2 == 0
                    val trailInk = ext.pathLine
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        val startX = if (tokenOnLeft) 36.dp.toPx() else size.width - 36.dp.toPx()
                        val endX = if (nextOnLeft) 36.dp.toPx() else size.width - 36.dp.toPx()
                        val curve = Path().apply {
                            moveTo(startX, 2.dp.toPx())
                            cubicTo(
                                startX, size.height * 0.65f,
                                endX, size.height * 0.35f,
                                endX, size.height - 2.dp.toPx()
                            )
                        }
                        drawPath(
                            path = curve,
                            color = trailInk,
                            style = Stroke(
                                width = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f), 0f)
                            )
                        )
                        // Small inked midpoint waypoint diamond
                        val mx = (startX + endX) / 2f
                        val my = size.height / 2f
                        val d = 3.2.dp.toPx()
                        val dot = Path().apply {
                            moveTo(mx, my - d)
                            lineTo(mx + d, my)
                            lineTo(mx, my + d)
                            lineTo(mx - d, my)
                            close()
                        }
                        drawPath(dot, color = trailInk)
                    }
                }
            }

            if (unitIdx == 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "“Fale alto e role com confiança!” — Runa",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    UniverseMascot(universe = AppUniverse.RPG, size = 34.dp, animate = false)
                }
            }
        }
    }
}

/**
 * Polyhedral D20 / Hexagonal Tabletop Encounter Token with inner icosahedron facet lines
 * and crimson wax seal badge when mastered.
 */
@Composable
private fun D20EncounterToken(
    icon: ImageVector,
    accentColor: Color,
    isCompleted: Boolean,
    isNextUp: Boolean,
    isDailyBonus: Boolean,
    encounterNumber: Int,
    contentDescription: String
) {
    val ext = FalaUpThemeTokens.colors
    val infinite = rememberInfiniteTransition(label = "d20_pulse")
    val haloAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d20_halo"
    )

    val faceColor = when {
        isCompleted -> ext.goldStar
        isDailyBonus -> RpgWaxCrimson
        else -> accentColor
    }

    Box(
        modifier = Modifier.size(72.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.43f

            if (isNextUp) {
                drawCircle(
                    color = RpgAmberGold.copy(alpha = haloAlpha),
                    radius = outerR + 5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                )
            }

            // Outer hexagon (D20 silhouette)
            val verts = List(6) { i ->
                val a = (PI / 3.0 * i - PI / 2.0).toFloat()
                Offset(cx + outerR * cos(a), cy + outerR * sin(a))
            }
            val shadowHex = Path().apply {
                verts.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y + 3.dp.toPx())
                    else lineTo(pt.x, pt.y + 3.dp.toPx())
                }
                close()
            }
            drawPath(shadowHex, color = Color.Black.copy(alpha = 0.26f))

            val mainHex = Path().apply {
                verts.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
                close()
            }
            drawPath(mainHex, color = faceColor)

            // Inner triangle + facet struts resembling a classic tabletop D20 die
            val innerR = outerR * 0.62f
            val innerTri = List(3) { i ->
                val a = (2 * PI / 3.0 * i - PI / 2.0).toFloat()
                Offset(cx + innerR * cos(a), cy + innerR * sin(a))
            }
            val triPath = Path().apply {
                moveTo(innerTri[0].x, innerTri[0].y)
                lineTo(innerTri[1].x, innerTri[1].y)
                lineTo(innerTri[2].x, innerTri[2].y)
                close()
            }
            val facetColor = Color.White.copy(alpha = 0.24f)
            drawPath(triPath, color = facetColor, style = Stroke(1.2.dp.toPx()))
            for (i in 0 until 3) {
                drawLine(facetColor, innerTri[i], verts[i * 2], 1.dp.toPx())
                drawLine(facetColor, innerTri[i], verts[(i * 2 + 1) % 6], 1.dp.toPx())
                drawLine(facetColor, innerTri[i], verts[(i * 2 + 5) % 6], 1.dp.toPx())
            }

            // Brass outer rim
            drawPath(mainHex, color = Color(0xFFFFF0C2).copy(alpha = 0.8f), style = Stroke(2.dp.toPx()))
        }

        Icon(
            imageVector = if (isCompleted) Icons.Rounded.Star else icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )

        // Small encounter Roman/number pin or crimson wax seal
        if (isCompleted) {
            WaxSealEmblem(
                size = 24.dp,
                color = RpgWaxCrimson,
                icon = Icons.Rounded.Check,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.2.dp, ext.inkBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$encounterNumber",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CinzelFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PinnedQuestNote(
    scenario: Scenario,
    accent: Color,
    isCompleted: Boolean,
    isNextUp: Boolean,
    isDaily: Boolean,
    bestScore: Int?,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val shape = CutCornerShape(7.dp)

    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isNextUp) 1.8.dp else 1.2.dp,
            color = if (isNextUp) accent else ext.inkBorder
        ),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Brass pin dot + status label
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isNextUp -> accent
                                    isDaily -> RpgWaxCrimson
                                    isCompleted -> ext.goldStar
                                    else -> ext.inkBorder
                                }
                            )
                    )
                    Text(
                        text = when {
                            isNextUp -> "PRÓXIMO ENCONTRO"
                            isDaily -> "CONTRATO +25 XP"
                            isCompleted -> "SELADO • ${bestScore ?: 100}%"
                            else -> "CD ${scenario.level.code}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.5.sp
                        ),
                        color = when {
                            isNextUp -> accent
                            isDaily -> RpgWaxCrimson
                            isCompleted -> ext.goldLedge
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "+${scenario.baseXp} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1
                )
            }

            Text(
                text = scenario.titlePt,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${scenario.personaName} • ${scenario.estimatedMinutes} min",
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WaxSealEmblem(
    size: Dp,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lobes = 10
            val outer = this.size.minDimension / 2f
            val inner = outer * 0.87f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val p = Path()
            for (i in 0 until lobes * 2) {
                val r = if (i % 2 == 0) outer else inner
                val a = (PI * i / lobes).toFloat()
                val px = cx + r * cos(a)
                val py = cy + r * sin(a)
                if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
            }
            p.close()
            drawPath(p, color = color)
            drawCircle(
                color = Color.White.copy(alpha = 0.3f),
                radius = outer * 0.68f,
                center = Offset(cx, cy),
                style = Stroke(1.dp.toPx())
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFFFF2DE),
            modifier = Modifier.size(size * 0.50f)
        )
    }
}
