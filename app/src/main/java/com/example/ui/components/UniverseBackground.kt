package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Work
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.model.AppUniverse
import com.example.ui.theme.FalaUpThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full-bleed living 3D fluid atmospheric backdrop tailored to each universe.
 * Combines slow drifting volumetric radial aurora/light orbs with each universe's signature pattern:
 * - HEROES (HQ): drifting cobalt/sunburst/crimson liquid depth pools + Ben-Day halftone dots
 * - RPG (Mesa): warm drifting candlelight amber/emerald/plum glows + tabletop hex cartography grid
 * - SPACE (Sci-Fi): deep volumetric nebula aurora orbs + precision streaming telemetry grid
 */
@Composable
fun UniverseBackdrop(
    universe: AppUniverse,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val infinite = rememberInfiniteTransition(label = "fluid_backdrop")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_drift"
    )

    val (orb1Color, orb2Color, orb3Color) = when (universe) {
        AppUniverse.HEROES -> Triple(
            ext.travel.copy(alpha = if (ext.isDark) 0.22f else 0.13f),
            ext.goldStar.copy(alpha = if (ext.isDark) 0.14f else 0.18f),
            ext.daily.copy(alpha = if (ext.isDark) 0.16f else 0.09f)
        )
        AppUniverse.RPG -> Triple(
            ext.goldStar.copy(alpha = if (ext.isDark) 0.16f else 0.16f),
            ext.travel.copy(alpha = if (ext.isDark) 0.16f else 0.10f),
            ext.work.copy(alpha = if (ext.isDark) 0.18f else 0.08f)
        )
        AppUniverse.SPACE -> Triple(
            ext.travel.copy(alpha = if (ext.isDark) 0.22f else 0.14f),
            ext.work.copy(alpha = if (ext.isDark) 0.22f else 0.12f),
            ext.social.copy(alpha = if (ext.isDark) 0.14f else 0.09f)
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Layer 1: 3 slow-drifting volumetric 3D fluid mesh light orbs
        val c1 = Offset(
            x = w * (0.82f + 0.10f * cos(drift)),
            y = h * (0.12f + 0.05f * sin(drift))
        )
        val c2 = Offset(
            x = w * (0.16f + 0.10f * sin(drift * 0.8f + 1.2f)),
            y = h * (0.46f + 0.06f * cos(drift * 0.8f))
        )
        val c3 = Offset(
            x = w * (0.76f + 0.09f * cos(drift + 2.4f)),
            y = h * (0.84f + 0.05f * sin(drift + 2.4f))
        )

        drawCircle(
            brush = Brush.radialGradient(listOf(orb1Color, Color.Transparent), center = c1, radius = w * 0.68f),
            radius = w * 0.68f,
            center = c1
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(orb2Color, Color.Transparent), center = c2, radius = w * 0.64f),
            radius = w * 0.64f,
            center = c2
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(orb3Color, Color.Transparent), center = c3, radius = w * 0.60f),
            radius = w * 0.60f,
            center = c3
        )

        // Subtle floating 3D translucent glass pearl accents
        val pearl1 = Offset(w * (0.12f + 0.02f * sin(drift)), h * (0.19f + 0.015f * cos(drift)))
        val pearl2 = Offset(w * (0.89f + 0.02f * cos(drift)), h * (0.62f + 0.018f * sin(drift)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = if (ext.isDark) 0.12f else 0.35f), Color.Transparent),
                center = pearl1,
                radius = 18.dp.toPx()
            ),
            radius = 18.dp.toPx(),
            center = pearl1
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = if (ext.isDark) 0.10f else 0.28f), Color.Transparent),
                center = pearl2,
                radius = 14.dp.toPx()
            ),
            radius = 14.dp.toPx(),
            center = pearl2
        )

        // Layer 2: Crisp signature pattern for each medium
        when (universe) {
            AppUniverse.HEROES -> {
                val step = 19.dp.toPx()
                val baseRadius = 1.85.dp.toPx()
                val cols = (w / step).toInt() + 1
                val rows = (h / step).toInt() + 1
                for (r in 0..rows) {
                    val y = r * step
                    val fade = when {
                        y < h * 0.28f -> 1f - (y / (h * 0.28f)) * 0.55f
                        else -> 0.32f
                    }
                    val xOffset = if (r % 2 == 0) 0f else step * 0.5f
                    for (c in 0..cols) {
                        val x = c * step + xOffset
                        drawCircle(
                            color = ext.textureTint.copy(alpha = ext.textureTint.alpha * fade),
                            radius = baseRadius * (0.75f + 0.32f * fade),
                            center = Offset(x, y)
                        )
                    }
                }
            }

            AppUniverse.RPG -> {
                val hexR = 27.dp.toPx()
                val hexH = (sqrt(3.0) * hexR).toFloat()
                val horizStep = hexR * 1.5f
                val cols = (w / horizStep).toInt() + 2
                val rows = (h / hexH).toInt() + 2
                val path = Path()
                for (c in 0..cols) {
                    val cx = c * horizStep
                    val yOff = if (c % 2 == 1) hexH * 0.5f else 0f
                    for (r in 0..rows) {
                        val cy = r * hexH + yOff
                        path.reset()
                        for (i in 0 until 6) {
                            val angle = (PI / 3.0 * i).toFloat()
                            val px = cx + hexR * cos(angle)
                            val py = cy + hexR * sin(angle)
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        drawPath(
                            path = path,
                            color = ext.textureTint.copy(alpha = ext.textureTint.alpha * 0.65f),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                    }
                }
            }

            AppUniverse.SPACE -> {
                val grid = 36.dp.toPx()
                val stroke = 0.7.dp.toPx()
                var x = 0f
                while (x <= w) {
                    drawLine(ext.textureTint, Offset(x, 0f), Offset(x, h), stroke)
                    x += grid
                }
                var y = 0f
                while (y <= h) {
                    drawLine(ext.textureTint, Offset(0f, y), Offset(w, y), stroke)
                    y += grid
                }
            }
        }
    }
}

fun scenarioIcon(scenarioId: String): ImageVector = when (scenarioId) {
    "travel_airport_checkin" -> Icons.Rounded.FlightTakeoff
    "travel_hotel_issue" -> Icons.Rounded.Hotel
    "travel_restaurant_order" -> Icons.Rounded.Restaurant
    "travel_immigration" -> Icons.Rounded.Badge
    "work_job_interview" -> Icons.Rounded.Work
    "work_daily_standup" -> Icons.Rounded.Groups
    "work_deadline_negotiation" -> Icons.Rounded.Handshake
    "work_networking" -> Icons.Rounded.WavingHand
    "daily_coffee_shop" -> Icons.Rounded.Coffee
    "daily_store_return" -> Icons.Rounded.ShoppingBag
    "daily_doctor_visit" -> Icons.Rounded.LocalHospital
    "daily_apartment_viewing" -> Icons.Rounded.Apartment
    "social_party_icebreaker" -> Icons.Rounded.Celebration
    "social_weekend_plans" -> Icons.Rounded.Weekend
    "social_small_talk" -> Icons.Rounded.WavingHand
    "social_movies_hobbies" -> Icons.Rounded.Movie
    else -> Icons.Rounded.PlayArrow
}
