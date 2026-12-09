package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppUniverse
import com.example.model.CefrLevel
import com.example.model.ScenarioCategory
import com.example.ui.theme.BangersFontFamily
import com.example.ui.theme.FalaUpThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.sin

fun universeIcon(universe: AppUniverse): ImageVector = when (universe) {
    AppUniverse.HEROES -> Icons.Rounded.AutoStories
    AppUniverse.RPG -> Icons.Rounded.Casino
    AppUniverse.SPACE -> Icons.Rounded.LiveTv
}

@Composable
fun categoryAccentColor(category: ScenarioCategory): Color {
    val ext = FalaUpThemeTokens.colors
    return when (category) {
        ScenarioCategory.TRAVEL -> ext.travel
        ScenarioCategory.WORK -> ext.work
        ScenarioCategory.DAILY -> ext.daily
        ScenarioCategory.SOCIAL -> ext.social
    }
}

@Composable
fun categoryLedgeColor(category: ScenarioCategory): Color {
    val ext = FalaUpThemeTokens.colors
    return when (category) {
        ScenarioCategory.TRAVEL -> ext.travelLedge
        ScenarioCategory.WORK -> ext.workLedge
        ScenarioCategory.DAILY -> ext.dailyLedge
        ScenarioCategory.SOCIAL -> ext.socialLedge
    }
}

@Composable
fun categorySoftColor(category: ScenarioCategory): Color {
    val ext = FalaUpThemeTokens.colors
    return when (category) {
        ScenarioCategory.TRAVEL -> ext.travelSoft
        ScenarioCategory.WORK -> ext.workSoft
        ScenarioCategory.DAILY -> ext.dailySoft
        ScenarioCategory.SOCIAL -> ext.socialSoft
    }
}

/**
 * Resolves a signature container shape for the currently active universe aesthetic.
 */
fun universeCardShape(universe: AppUniverse, fallbackRadius: Dp = 14.dp): Shape = when (universe) {
    AppUniverse.HEROES -> RoundedCornerShape(6.dp)
    AppUniverse.RPG -> CutCornerShape(9.dp)
    AppUniverse.SPACE -> RoundedCornerShape(fallbackRadius.coerceAtMost(12.dp))
}

/**
 * Medium-aware tactile button:
 * - HEROES (HQ): crisp black-inked panel button with diagonal hard offset comic drop shadow
 * - RPG (Mesa): beveled cut-corner seal button with antique inner brass hairline
 * - SPACE (Sci-Fi): sleek streaming play button with luminous bottom signal bar
 */
@Composable
fun TactileButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    ledgeColor: Color = FalaUpThemeTokens.colors.primaryLedge,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    leadingIcon: ImageVector? = null,
    height: Dp = 50.dp,
    cornerRadius: Dp = 12.dp
) {
    val ext = FalaUpThemeTokens.colors
    val universe = ext.universe
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val activeBg = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh
    val activeLedge = if (enabled) ledgeColor else MaterialTheme.colorScheme.outline
    val activeContent = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.968f else 1f,
        animationSpec = spring(stiffness = 750f, dampingRatio = 0.68f),
        label = "btn_3d_scale"
    )
    val tiltX by animateFloatAsState(
        targetValue = if (pressed && enabled) 5.5f else 0f,
        animationSpec = spring(stiffness = 750f, dampingRatio = 0.72f),
        label = "btn_3d_tilt"
    )

    when (universe) {
        AppUniverse.HEROES -> {
            val shape = RoundedCornerShape(8.dp)
            val shift by animateFloatAsState(
                targetValue = if (pressed && enabled) 3.5f else 0f,
                animationSpec = spring(stiffness = 950f, dampingRatio = 0.72f),
                label = "comic_btn_press"
            )
            val ink = ext.inkBorder
            Box(
                modifier = modifier
                    .defaultMinSize(minHeight = height + 4.dp)
                    .height(height + 4.dp)
                    .padding(end = 3.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationX = tiltX
                        cameraDistance = 14f * density
                    }
            ) {
                // Hard comic ink offset shadow (+3.5dp x, +4dp y)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .offset(x = 3.5.dp, y = 4.dp)
                        .clip(shape)
                        .background(if (enabled) ext.cardLedge else MaterialTheme.colorScheme.outlineVariant)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .offset(x = shift.dp, y = shift.dp)
                        .clip(shape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    activeBg,
                                    activeBg.copy(
                                        red = (activeBg.red * 0.88f),
                                        green = (activeBg.green * 0.88f),
                                        blue = (activeBg.blue * 0.90f)
                                    )
                                )
                            )
                        )
                        .border(2.2.dp, ink, shape)
                        .clickable(
                            enabled = enabled,
                            interactionSource = interactionSource,
                            indication = ripple(color = Color.White.copy(alpha = 0.25f)),
                            onClick = onClick
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (enabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(height * 0.42f)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)
                                    )
                                )
                        )
                    }
                    ButtonInnerRow(
                        text = text.uppercase(),
                        leadingIcon = leadingIcon,
                        contentColor = activeContent,
                        isComic = true
                    )
                }
            }
        }

        AppUniverse.RPG -> {
            val shape = CutCornerShape(9.dp)
            val shift by animateFloatAsState(
                targetValue = if (pressed && enabled) 2.5f else 0f,
                animationSpec = spring(stiffness = 850f, dampingRatio = 0.74f),
                label = "rpg_btn_press"
            )
            Box(
                modifier = modifier
                    .defaultMinSize(minHeight = height + 3.dp)
                    .height(height + 3.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationX = tiltX
                        cameraDistance = 14f * density
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .align(Alignment.BottomCenter)
                        .clip(shape)
                        .background(activeLedge)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .offset(y = shift.dp)
                        .clip(shape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    activeBg,
                                    activeBg.copy(
                                        red = activeBg.red * 0.84f,
                                        green = activeBg.green * 0.84f,
                                        blue = activeBg.blue * 0.84f
                                    )
                                )
                            )
                        )
                        .border(1.5.dp, ext.goldStar.copy(alpha = if (enabled) 0.82f else 0.25f), shape)
                        .clickable(
                            enabled = enabled,
                            interactionSource = interactionSource,
                            indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                            onClick = onClick
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (enabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(height * 0.44f)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFFFF4D2).copy(alpha = 0.20f), Color.Transparent)
                                    )
                                )
                        )
                    }
                    ButtonInnerRow(
                        text = text,
                        leadingIcon = leadingIcon,
                        contentColor = activeContent,
                        isComic = false
                    )
                }
            }
        }

        AppUniverse.SPACE -> {
            val shape = RoundedCornerShape(cornerRadius.coerceAtMost(12.dp))
            Box(
                modifier = modifier
                    .defaultMinSize(minHeight = height)
                    .height(height)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationX = tiltX
                        cameraDistance = 14f * density
                    }
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                activeBg,
                                activeBg.copy(
                                    red = activeBg.red * 0.80f,
                                    green = activeBg.green * 0.84f,
                                    blue = (activeBg.blue * 1.04f).coerceAtMost(1f)
                                )
                            )
                        )
                    )
                    .border(
                        width = 1.1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (enabled) 0.45f else 0.14f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = shape
                    )
                    .clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = ripple(color = Color.White.copy(alpha = 0.28f)),
                        onClick = onClick
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (enabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(height * 0.46f)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(0.64f)
                            .height(2.5.dp)
                            .background(Color.White.copy(alpha = 0.55f))
                    )
                }
                ButtonInnerRow(
                    text = text,
                    leadingIcon = leadingIcon,
                    contentColor = activeContent,
                    isComic = false
                )
            }
        }
    }
}

@Composable
private fun ButtonInnerRow(
    text: String,
    leadingIcon: ImageVector?,
    contentColor: Color,
    isComic: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            style = if (isComic) {
                MaterialTheme.typography.titleMedium.copy(
                    fontFamily = BangersFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 18.sp,
                    letterSpacing = 1.1.sp
                )
            } else {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            },
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Medium-aware card container automatically giving every screen in the app a cohesive look:
 * - HEROES (HQ): crisp comic panel with thick ink border + solid diagonal offset shadow
 * - RPG (Mesa): cut-corner parchment card with antique double-rule hairline & tiny brass rivets
 * - SPACE (Sci-Fi): precision slate/glass card with thin luminous hairline & top accent edge
 */
@Composable
fun TactileCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    ledgeColor: Color = FalaUpThemeTokens.colors.cardLedge,
    cornerRadius: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = FalaUpThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.980f else 1f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "card_3d_scale"
    )
    val pressModifier = if (onClick != null) {
        Modifier.graphicsLayer {
            scaleX = cardScale
            scaleY = cardScale
            cameraDistance = 16f * density
        }
    } else Modifier

    val sheenAlpha = if (ext.isDark) 0.08f else 0.42f

    when (ext.universe) {
        AppUniverse.HEROES -> {
            val shape = RoundedCornerShape(8.dp)
            Box(modifier = modifier.then(pressModifier).padding(end = 3.5.dp, bottom = 4.dp)) {
                // Hard diagonal ink shadow
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(x = 3.5.dp, y = 4.dp)
                        .clip(shape)
                        .background(ledgeColor)
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .then(
                            if (onClick != null) {
                                Modifier.clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(),
                                    onClick = onClick
                                )
                            } else Modifier
                        )
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = sheenAlpha * 0.55f), Color.Transparent),
                                    endY = size.height * 0.28f
                                )
                            )
                        },
                    shape = shape,
                    color = containerColor,
                    border = BorderStroke(2.2.dp, ext.inkBorder)
                ) {
                    Column(modifier = Modifier.padding(contentPadding), content = content)
                }
            }
        }

        AppUniverse.RPG -> {
            val shape = CutCornerShape(10.dp)
            val ruleColor = borderColor.copy(alpha = 0.45f)
            Box(
                modifier = modifier
                    .then(pressModifier)
                    .clip(shape)
                    .background(ledgeColor)
                    .padding(bottom = 3.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .then(
                            if (onClick != null) {
                                Modifier.clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(),
                                    onClick = onClick
                                )
                            } else Modifier
                        )
                        .drawWithContent {
                            drawContent()
                            // Warm 3D sunlit top bevel on parchment
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFFFFF8E5).copy(alpha = sheenAlpha * 0.45f), Color.Transparent),
                                    endY = size.height * 0.30f
                                )
                            )
                            val inset = 5.dp.toPx()
                            val w = size.width - inset * 2
                            val h = size.height - inset * 2
                            if (w > 16f && h > 16f) {
                                drawRect(
                                    color = ruleColor,
                                    topLeft = Offset(inset, inset),
                                    size = Size(w, h),
                                    style = Stroke(width = 0.85.dp.toPx())
                                )
                                val r = 2.2.dp.toPx()
                                listOf(
                                    Offset(inset, inset),
                                    Offset(size.width - inset, inset),
                                    Offset(inset, size.height - inset),
                                    Offset(size.width - inset, size.height - inset)
                                ).forEach { pt ->
                                    val diamond = Path().apply {
                                        moveTo(pt.x, pt.y - r)
                                        lineTo(pt.x + r, pt.y)
                                        lineTo(pt.x, pt.y + r)
                                        lineTo(pt.x - r, pt.y)
                                        close()
                                    }
                                    drawPath(diamond, color = borderColor.copy(alpha = 0.7f))
                                }
                            }
                        },
                    shape = shape,
                    color = containerColor,
                    border = BorderStroke(1.5.dp, borderColor)
                ) {
                    Column(modifier = Modifier.padding(contentPadding), content = content)
                }
            }
        }

        AppUniverse.SPACE -> {
            val shape = RoundedCornerShape(cornerRadius.coerceAtMost(14.dp))
            val tickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.62f)
            Surface(
                modifier = modifier
                    .then(pressModifier)
                    .clip(shape)
                    .then(
                        if (onClick != null) {
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = ripple(),
                                onClick = onClick
                            )
                        } else Modifier
                    )
                    .drawWithContent {
                        drawContent()
                        // Subtle 3D liquid-glass top specular reflection
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = if (ext.isDark) 0.09f else 0.45f), Color.Transparent),
                                endY = size.height * 0.34f
                            )
                        )
                        val tick = 12.dp.toPx()
                        val sw = 1.6.dp.toPx()
                        drawLine(tickColor, Offset(1.dp.toPx(), 1.dp.toPx()), Offset(tick, 1.dp.toPx()), sw)
                        drawLine(tickColor, Offset(size.width - tick, 1.dp.toPx()), Offset(size.width - 1.dp.toPx(), 1.dp.toPx()), sw)
                    },
                shape = shape,
                color = containerColor.copy(alpha = if (ext.isDark) 0.88f else 0.94f),
                border = BorderStroke(
                    width = 1.1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.24f else 0.85f),
                            borderColor
                        )
                    )
                ),
                shadowElevation = if (ext.isDark) 2.dp else 4.dp
            ) {
                Column(modifier = Modifier.padding(contentPadding), content = content)
            }
        }
    }
}

@Composable
fun UniverseSwitchPill(
    universe: AppUniverse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val shape: Shape = when (universe) {
        AppUniverse.HEROES -> RoundedCornerShape(4.dp)
        AppUniverse.RPG -> CutCornerShape(6.dp)
        AppUniverse.SPACE -> RoundedCornerShape(8.dp)
    }
    val bg = when (universe) {
        AppUniverse.HEROES -> ext.captionBg
        AppUniverse.RPG -> ext.captionBg
        AppUniverse.SPACE -> MaterialTheme.colorScheme.primaryContainer
    }
    val fg = when (universe) {
        AppUniverse.HEROES -> ext.captionFg
        AppUniverse.RPG -> ext.captionFg
        AppUniverse.SPACE -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val border = when (universe) {
        AppUniverse.HEROES -> ext.inkBorder
        AppUniverse.RPG -> ext.inkBorder
        AppUniverse.SPACE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .background(bg)
            .border(if (universe == AppUniverse.HEROES) 2.dp else 1.2.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = universeIcon(universe),
            contentDescription = null,
            tint = if (universe == AppUniverse.SPACE) MaterialTheme.colorScheme.primary else fg,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = when (universe) {
                AppUniverse.HEROES -> "HQ • ${universe.labelPt.uppercase()}"
                AppUniverse.RPG -> "MESA • ${universe.labelPt}"
                AppUniverse.SPACE -> "SÉRIE • ${universe.labelPt}"
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (universe == AppUniverse.SPACE) JetBrainsMonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily
            ),
            color = fg
        )
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = "Trocar temática",
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun StreakPill(streak: Int, modifier: Modifier = Modifier) {
    val ext = FalaUpThemeTokens.colors
    val active = streak > 0
    val shape: Shape = when (ext.universe) {
        AppUniverse.HEROES -> RoundedCornerShape(4.dp)
        AppUniverse.RPG -> CutCornerShape(6.dp)
        AppUniverse.SPACE -> RoundedCornerShape(8.dp)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (active) ext.streakContainer else MaterialTheme.colorScheme.surface)
            .border(
                width = if (ext.universe == AppUniverse.HEROES) 2.dp else 1.2.dp,
                color = if (ext.universe == AppUniverse.HEROES) ext.inkBorder
                else if (active) ext.streakFlame.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                shape = shape
            )
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = stringResource(R.string.cd_streak),
            tint = if (active) ext.streakFlame else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = "$streak",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (ext.universe == AppUniverse.SPACE) JetBrainsMonoFontFamily else MaterialTheme.typography.labelLarge.fontFamily
            ),
            color = if (active) ext.streakFlame else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun XpPill(xpTotal: Int, modifier: Modifier = Modifier) {
    val ext = FalaUpThemeTokens.colors
    val shape: Shape = when (ext.universe) {
        AppUniverse.HEROES -> RoundedCornerShape(4.dp)
        AppUniverse.RPG -> CutCornerShape(6.dp)
        AppUniverse.SPACE -> RoundedCornerShape(8.dp)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (ext.universe == AppUniverse.HEROES) 2.dp else 1.2.dp,
                color = if (ext.universe == AppUniverse.HEROES) ext.inkBorder else ext.goldStar.copy(alpha = 0.65f),
                shape = shape
            )
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = stringResource(R.string.cd_xp),
            tint = ext.goldLedge,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = "$xpTotal",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (ext.universe == AppUniverse.SPACE) JetBrainsMonoFontFamily else MaterialTheme.typography.labelLarge.fontFamily
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun LevelBadgePill(level: CefrLevel, modifier: Modifier = Modifier) {
    val ext = FalaUpThemeTokens.colors
    val (bg, fg) = when (level) {
        CefrLevel.A1_A2 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        CefrLevel.B1_B2 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        CefrLevel.C1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    val shape: Shape = when (ext.universe) {
        AppUniverse.HEROES -> RoundedCornerShape(3.dp)
        AppUniverse.RPG -> CutCornerShape(4.dp)
        AppUniverse.SPACE -> RoundedCornerShape(5.dp)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(
                if (ext.universe == AppUniverse.HEROES) {
                    Modifier.border(1.2.dp, ext.inkBorder, shape)
                } else Modifier
            )
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (ext.universe == AppUniverse.RPG) "CD ${level.code}" else level.code,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun DailyGoalRing(
    completed: Int,
    goal: Int,
    modifier: Modifier = Modifier,
    size: Dp = 66.dp
) {
    val safeGoal = goal.coerceAtLeast(1)
    val fraction by animateFloatAsState(
        targetValue = (completed.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "goal_ring"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val fillColor = if (completed >= safeGoal) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 7.5.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (fraction > 0f) {
                drawArc(
                    color = fillColor,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "$completed/$safeGoal",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun StarRatingRow(
    stars: Int,
    modifier: Modifier = Modifier,
    starSize: Dp = 22.dp
) {
    val gold = FalaUpThemeTokens.colors.goldStar
    val muted = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..3) {
            Icon(
                imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = null,
                tint = if (i <= stars) gold else muted,
                modifier = Modifier.size(starSize)
            )
        }
    }
}

/**
 * Live audio waveform Canvas driven by SpeechRecognizer RMS level.
 */
@Composable
fun VoiceWaveform(
    rmsLevel: Float,
    isListening: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (isListening) rmsLevel.coerceIn(0.18f, 1f) else 0.1f,
        animationSpec = tween(110),
        label = "wave_rms"
    )

    Canvas(modifier = modifier) {
        val barCount = 15
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3.dp.toPx())
        val centerIdx = barCount / 2f
        for (i in 0 until barCount) {
            val dist = kotlin.math.abs(i - centerIdx) / centerIdx
            val envelope = (1f - dist * 0.65f).coerceIn(0.25f, 1f)
            val rippleWave = if (isListening) {
                (0.55f + 0.45f * sin(phase + i * 0.7f))
            } else {
                0.2f
            }
            val heightRatio = (smoothRms * envelope * rippleWave).coerceIn(0.14f, 0.96f)
            val barHeight = size.height * heightRatio
            val left = i * (barWidth + gap)
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = barColor.copy(alpha = if (isListening) 0.75f + 0.25f * envelope else 0.35f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Visible in-app notice shown wherever placeholder AI output appears
 * because the user declined Firebase setup.
 */
@Composable
fun FirebaseAiNoticeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val shape = universeCardShape(ext.universe, fallbackRadius = 10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ext.demoBannerBg)
            .border(
                width = if (ext.universe == AppUniverse.HEROES) 2.dp else 1.2.dp,
                color = ext.demoBannerBorder,
                shape = shape
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PersonaAvatar(
    initials: String,
    category: ScenarioCategory,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val accent = categoryAccentColor(category)
    val border = if (ext.universe == AppUniverse.HEROES) ext.inkBorder else categoryLedgeColor(category)
    val shape: Shape = when (ext.universe) {
        AppUniverse.HEROES -> RoundedCornerShape(6.dp)
        AppUniverse.RPG -> CutCornerShape(10.dp)
        AppUniverse.SPACE -> CircleShape
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent)
            .border(2.dp, border, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White
        )
    }
}
