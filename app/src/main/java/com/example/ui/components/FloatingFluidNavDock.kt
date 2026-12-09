package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppUniverse
import com.example.model.MainTab
import com.example.ui.theme.FalaUpThemeTokens

data class FluidNavItem(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Custom floating 3D liquid-depth bottom navigation dock that respects system navigation bar
 * insets and adapts its physical frame to the active universe:
 * - HEROES (HQ): inked comic frame with hard offset drop shadow & glossy foil sheen
 * - RPG (Mesa): beveled cut-corner dock with antique brass rim
 * - SPACE (Sci-Fi): translucent liquid-glass pill dock with luminous hairline rim
 */
@Composable
fun FloatingFluidNavDock(
    universe: AppUniverse,
    items: List<FluidNavItem>,
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val dockShape: Shape = when (universe) {
        AppUniverse.HEROES -> RoundedCornerShape(14.dp)
        AppUniverse.RPG -> CutCornerShape(14.dp)
        AppUniverse.SPACE -> RoundedCornerShape(24.dp)
    }

    val dockBg = when (universe) {
        AppUniverse.HEROES -> MaterialTheme.colorScheme.surface
        AppUniverse.RPG -> MaterialTheme.colorScheme.surface
        AppUniverse.SPACE -> MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.90f else 0.94f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (universe == AppUniverse.HEROES) {
            // Hard comic ink offset drop shadow beneath dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .offset(x = 3.5.dp, y = 4.dp)
                    .clip(dockShape)
                    .background(ext.cardLedge)
            )
        }

        Surface(
            shape = dockShape,
            color = dockBg,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (universe != AppUniverse.HEROES) {
                        Modifier.shadow(
                            elevation = if (ext.isDark) 12.dp else 10.dp,
                            shape = dockShape,
                            ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            spotColor = Color.Black.copy(alpha = 0.30f)
                        )
                    } else Modifier
                )
                .border(
                    width = when (universe) {
                        AppUniverse.HEROES -> 2.4.dp
                        AppUniverse.RPG -> 1.6.dp
                        AppUniverse.SPACE -> 1.2.dp
                    },
                    brush = when (universe) {
                        AppUniverse.HEROES -> Brush.verticalGradient(listOf(ext.inkBorder, ext.inkBorder))
                        AppUniverse.RPG -> Brush.verticalGradient(listOf(ext.goldStar, ext.inkBorder))
                        AppUniverse.SPACE -> Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (ext.isDark) 0.28f else 0.9f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            )
                        )
                    },
                    shape = dockShape
                )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Subtle glossy top specular lip across the floating dock
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (ext.isDark) 0.08f else 0.42f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val selected = item.tab == activeTab
                        FloatingNavTabButton(
                            item = item,
                            selected = selected,
                            universe = universe,
                            onClick = { onSelectTab(item.tab) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingNavTabButton(
    item: FluidNavItem,
    selected: Boolean,
    universe: AppUniverse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val pillShape: Shape = when (universe) {
        AppUniverse.HEROES -> RoundedCornerShape(9.dp)
        AppUniverse.RPG -> CutCornerShape(9.dp)
        AppUniverse.SPACE -> RoundedCornerShape(18.dp)
    }

    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.62f),
        label = "nav_icon_scale"
    )
    val liftY by animateDpAsState(
        targetValue = if (selected) (-1.5).dp else 0.dp,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.68f),
        label = "nav_icon_lift"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(240),
        label = "nav_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "nav_content_color"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 2.dp)
            .clip(pillShape)
            .background(pillColor)
            .then(
                if (selected && universe == AppUniverse.HEROES) {
                    Modifier.border(1.6.dp, ext.inkBorder, pillShape)
                } else if (selected && universe == AppUniverse.RPG) {
                    Modifier.border(1.dp, ext.goldStar.copy(alpha = 0.7f), pillShape)
                } else if (selected && universe == AppUniverse.SPACE) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), pillShape)
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                onClick = onClick
            )
            .testTag(item.testTag)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.offset(y = liftY)
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
