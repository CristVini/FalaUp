package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppUniverse
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original FalaUp 3D fluid voice-spirit companions — zero birds/owls!
 * Each mascot uses continuous organic morphing curves, 3-point volumetric radial lighting,
 * Fresnel rim highlights, softbox specular reflections, grounded hover shadows,
 * eye blinking + subtle gaze drift, and true front/back 3D orbital occlusion:
 *
 * - HEROES ("Zap"): glossy cobalt-and-gold liquid energy spirit with crimson glass visor,
 *   flowing cape ribbon, electric crown crest & orbiting spark spheres.
 * - RPG ("Runa"): luminous jade-glass & warm amber crystal-wisp familiar with inner core,
 *   tilted brass arcane halo, plum floating mantle & rising firefly motes.
 * - SPACE ("Nova"): iridescent pearl-titanium & holo-cyan AI orb with dual 3D gyroscope
 *   rings, liquid-sapphire dome visor, stereo audio fins & coral micro-satellite.
 */
@Composable
fun UniverseMascot(
    universe: AppUniverse,
    size: Dp = 84.dp,
    animate: Boolean = true,
    showVoiceAura: Boolean = false,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "fluid_mascot_${universe.name}")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fluid_phase"
    )

    val bob by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fluid_bob"
    )

    val blinkCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fluid_blink"
    )

    val auraPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_aura"
    )

    val activePhase = if (animate) phase else 0.7f
    val activeBob = if (animate) bob else 0f
    val isBlinking = animate && blinkCycle > 0.945f
    val gazeX = if (animate) sin(activePhase * 0.5f) * 0.018f else 0f

    Canvas(modifier = modifier.size(size)) {
        val hoverOffsetY = activeBob * this.size.height * 0.036f
        val shadowScale = 1f - (activeBob * 0.12f) // shrinks naturally as spirit rises

        // Grounded soft 3D floating contact shadow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.28f * shadowScale),
                    Color.Transparent
                ),
                center = Offset(this.size.width * 0.5f, this.size.height * 0.91f),
                radius = this.size.width * 0.30f * shadowScale
            ),
            topLeft = Offset(
                this.size.width * (0.5f - 0.28f * shadowScale),
                this.size.height * 0.855f
            ),
            size = Size(
                this.size.width * 0.56f * shadowScale,
                this.size.height * 0.11f
            )
        )

        // Optional expanding 3D translucent voice-wave halo
        if (showVoiceAura && animate) {
            val auraColor = when (universe) {
                AppUniverse.HEROES -> Color(0xFFFFD426)
                AppUniverse.RPG -> Color(0xFFFBBF24)
                AppUniverse.SPACE -> Color(0xFF2CE3FF)
            }
            val r1 = this.size.minDimension * (0.31f + auraPulse * 0.19f)
            val a1 = (1f - auraPulse) * 0.38f
            drawCircle(
                color = auraColor.copy(alpha = a1),
                radius = r1,
                center = Offset(this.size.width * 0.5f, this.size.height * 0.48f + hoverOffsetY),
                style = Stroke(width = this.size.minDimension * 0.024f)
            )
            val p2 = (auraPulse + 0.5f) % 1f
            val r2 = this.size.minDimension * (0.31f + p2 * 0.19f)
            val a2 = (1f - p2) * 0.30f
            drawCircle(
                color = auraColor.copy(alpha = a2),
                radius = r2,
                center = Offset(this.size.width * 0.5f, this.size.height * 0.48f + hoverOffsetY),
                style = Stroke(width = this.size.minDimension * 0.018f)
            )
        }

        when (universe) {
            AppUniverse.HEROES -> drawZapHeroSpirit(activePhase, hoverOffsetY, gazeX, isBlinking)
            AppUniverse.RPG -> drawRunaRpgSpirit(activePhase, hoverOffsetY, gazeX, isBlinking)
            AppUniverse.SPACE -> drawNovaSpaceSpirit(activePhase, hoverOffsetY, gazeX, isBlinking)
        }
    }
}

/**
 * Generates a silky-smooth organic morphing 3D fluid contour using harmonic waves
 * joined by quadratic mid-point Bezier splines.
 */
private fun buildFluidBlobPath(
    center: Offset,
    baseRadiusX: Float,
    baseRadiusY: Float,
    phase: Float,
    wobbleAmp: Float,
    topPeakBoost: Float = 0f,
    segments: Int = 28
): Path {
    val pts = Array(segments) { i ->
        val theta = (2.0 * PI * i / segments).toFloat()
        val wave = sin(theta * 3f + phase) * wobbleAmp +
            cos(theta * 2f - phase * 1.3f) * (wobbleAmp * 0.65f)
        // Optional subtle flame/droplet lift at the very top (-PI/2)
        val topFactor = ((-sin(theta)).coerceAtLeast(0f))
        val topLift = topFactor * topFactor * topPeakBoost
        val rx = baseRadiusX * (1f + wave)
        val ry = baseRadiusY * (1f + wave + topLift)
        Offset(center.x + cos(theta) * rx, center.y + sin(theta) * ry)
    }

    return Path().apply {
        val firstMid = Offset(
            (pts[segments - 1].x + pts[0].x) * 0.5f,
            (pts[segments - 1].y + pts[0].y) * 0.5f
        )
        moveTo(firstMid.x, firstMid.y)
        for (i in 0 until segments) {
            val curr = pts[i]
            val next = pts[(i + 1) % segments]
            val mid = Offset((curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
            quadraticTo(curr.x, curr.y, mid.x, mid.y)
        }
        close()
    }
}

/**
 * 1. ZAP (Heróis • HQ): 3D glossy cobalt-and-gold liquid energy spirit.
 */
private fun DrawScope.drawZapHeroSpirit(
    phase: Float,
    hoverY: Float,
    gazeX: Float,
    isBlinking: Boolean
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.51f + hoverY
    val r = w * 0.305f

    // Orbiting spark satellite behind check
    val satAngle = phase
    val satBehind = sin(satAngle) < 0f
    val satPos = Offset(
        cx + cos(satAngle) * w * 0.39f,
        cy + sin(satAngle) * h * 0.13f - cos(satAngle) * h * 0.08f
    )
    val satScale = 0.72f + 0.38f * ((sin(satAngle) + 1f) * 0.5f)

    // Soft ambient hero aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3B82F6).copy(alpha = 0.32f), Color.Transparent),
            center = Offset(cx, cy),
            radius = w * 0.48f
        ),
        radius = w * 0.48f,
        center = Offset(cx, cy)
    )

    if (satBehind) {
        draw3DSparkOrb(satPos, w * 0.056f * satScale, Color(0xFFFFEA70), Color(0xFFFF8800))
    }

    // Flowing 3D translucent crimson-coral cape ribbon arcing behind
    val waveTail = sin(phase * 1.5f) * w * 0.045f
    val cape = Path().apply {
        moveTo(cx - r * 0.72f, cy + r * 0.18f)
        quadraticTo(w * 0.05f, cy + r * 0.58f + waveTail, w * 0.13f, cy + r * 1.05f)
        quadraticTo(cx, cy + r * 0.82f - waveTail * 0.5f, w * 0.87f, cy + r * 1.02f)
        quadraticTo(w * 0.94f, cy + r * 0.55f - waveTail, cx + r * 0.72f, cy + r * 0.18f)
        close()
    }
    drawPath(
        path = cape,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF5E6C), Color(0xFFE6323E), Color(0xFF8C101C)),
            start = Offset(w * 0.2f, cy),
            end = Offset(w * 0.85f, cy + r * 1.1f)
        )
    )

    // Back tilted energy ring arc
    rotate(-16f, pivot = Offset(cx, cy)) {
        drawArc(
            color = Color(0xFFFFD426).copy(alpha = 0.42f),
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.40f, cy - h * 0.12f),
            size = Size(w * 0.80f, h * 0.24f),
            style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
        )
    }

    // Main morphing 3D liquid-cobalt droplet body
    val body = buildFluidBlobPath(
        center = Offset(cx, cy),
        baseRadiusX = r * 1.02f,
        baseRadiusY = r * 0.98f,
        phase = phase,
        wobbleAmp = 0.032f,
        topPeakBoost = 0.12f
    )
    drawPath(
        path = body,
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF9ED4FF),
                0.28f to Color(0xFF338DFF),
                0.68f to Color(0xFF1254C4),
                1.0f to Color(0xFF0A2463)
            ),
            center = Offset(cx - r * 0.34f, cy - r * 0.38f),
            radius = r * 1.65f
        )
    )

    // Warm lower-right subsurface bounce glow
    drawPath(
        path = body,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF6B6B).copy(alpha = 0.28f), Color.Transparent),
            center = Offset(cx + r * 0.48f, cy + r * 0.62f),
            radius = r * 0.85f
        )
    )

    // Crisp Fresnel rim light
    drawPath(
        path = body,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f),
                Color.Transparent,
                Color(0xFF70D6FF).copy(alpha = 0.55f)
            ),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        ),
        style = Stroke(width = w * 0.022f)
    )

    // Hovering 3D golden lightning crest above crown
    val crestY = cy - r * 1.18f + sin(phase * 2f) * h * 0.015f
    val bolt = Path().apply {
        moveTo(cx + w * 0.025f, crestY - h * 0.09f)
        lineTo(cx - w * 0.055f, crestY + h * 0.01f)
        lineTo(cx + w * 0.005f, crestY + h * 0.01f)
        lineTo(cx - w * 0.025f, crestY + h * 0.09f)
        lineTo(cx + w * 0.065f, crestY - h * 0.015f)
        lineTo(cx + w * 0.005f, crestY - h * 0.015f)
        close()
    }
    drawPath(
        path = bolt,
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF8B8), Color(0xFFFFD426), Color(0xFFFF8C00)),
            start = Offset(cx, crestY - h * 0.09f),
            end = Offset(cx, crestY + h * 0.09f)
        )
    )

    // Sculpted 3D glossy crimson-glass hero visor mask
    val visorW = r * 1.56f
    val visorH = r * 0.62f
    val visorLeft = cx - visorW * 0.5f + gazeX * w * 0.35f
    val visorTop = cy - visorH * 0.58f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF280814), Color(0xFF7A1228), Color(0xFF2E0B18)),
            start = Offset(visorLeft, visorTop),
            end = Offset(visorLeft + visorW, visorTop + visorH)
        ),
        topLeft = Offset(visorLeft, visorTop),
        size = Size(visorW, visorH),
        cornerRadius = CornerRadius(visorH * 0.5f, visorH * 0.5f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0xFFFF7A85), Color(0xFFFFD426), Color(0xFFFF4D5A)),
            start = Offset(visorLeft, visorTop),
            end = Offset(visorLeft + visorW, visorTop + visorH)
        ),
        topLeft = Offset(visorLeft, visorTop),
        size = Size(visorW, visorH),
        cornerRadius = CornerRadius(visorH * 0.5f, visorH * 0.5f),
        style = Stroke(width = w * 0.020f)
    )

    // Glossy visor lens reflection strip
    drawOval(
        color = Color.White.copy(alpha = 0.24f),
        topLeft = Offset(visorLeft + visorW * 0.12f, visorTop + visorH * 0.12f),
        size = Size(visorW * 0.34f, visorH * 0.24f)
    )

    // Expressive glowing amber-white eyes inside visor
    val eyeY = visorTop + visorH * 0.52f
    val leftEyeX = cx - r * 0.34f + gazeX * w
    val rightEyeX = cx + r * 0.34f + gazeX * w
    drawLuminousCapsuleEyes(
        left = Offset(leftEyeX, eyeY),
        right = Offset(rightEyeX, eyeY),
        eyeW = w * 0.072f,
        eyeH = w * 0.095f,
        coreColor = Color(0xFFFFF7D6),
        glowColor = Color(0xFFFFD426),
        isBlinking = isBlinking
    )

    // Animated playful voice-wave smile on chin
    val smileW = r * 0.42f
    drawArc(
        color = Color(0xFFFFEA70),
        startAngle = 14f,
        sweepAngle = 152f,
        useCenter = false,
        topLeft = Offset(cx - smileW * 0.5f + gazeX * w * 0.5f, cy + r * 0.14f),
        size = Size(smileW, r * 0.26f),
        style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
    )

    // Studio softbox top-left glossy specular crescent
    rotate(-28f, pivot = Offset(cx - r * 0.38f, cy - r * 0.52f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.48f),
            topLeft = Offset(cx - r * 0.58f, cy - r * 0.62f),
            size = Size(r * 0.42f, r * 0.19f)
        )
    }

    // Front tilted energy ring arc (3D occlusion!)
    rotate(-16f, pivot = Offset(cx, cy)) {
        drawArc(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFFFFD426).copy(alpha = 0.2f), Color(0xFFFFEA70), Color(0xFFFF8C00).copy(alpha = 0.35f))
            ),
            startAngle = 10f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.40f, cy - h * 0.12f),
            size = Size(w * 0.80f, h * 0.24f),
            style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
        )
    }

    if (!satBehind) {
        draw3DSparkOrb(satPos, w * 0.058f * satScale, Color(0xFFFFF5B8), Color(0xFFFF8800))
    }
}

/**
 * 2. RUNA (RPG de Mesa): 3D luminous jade-glass & warm-amber crystal-wisp familiar.
 */
private fun DrawScope.drawRunaRpgSpirit(
    phase: Float,
    hoverY: Float,
    gazeX: Float,
    isBlinking: Boolean
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.53f + hoverY
    val r = w * 0.295f

    // Warm lantern aura glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF59E0B).copy(alpha = 0.26f), Color(0xFF10B981).copy(alpha = 0.12f), Color.Transparent),
            center = Offset(cx, cy),
            radius = w * 0.49f
        ),
        radius = w * 0.49f,
        center = Offset(cx, cy)
    )

    // Back tilted antique-brass arcane crown halo
    val haloCenter = Offset(cx, cy - r * 0.84f)
    rotate(-10f, pivot = haloCenter) {
        drawArc(
            color = Color(0xFF9A6B16),
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(haloCenter.x - r * 0.92f, haloCenter.y - r * 0.26f),
            size = Size(r * 1.84f, r * 0.52f),
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
        )
    }

    // Orbiting golden rune pip (back check)
    val runeAngle = phase + 1.1f
    val runeBehind = sin(runeAngle) < 0f
    val runePos = Offset(
        cx + cos(runeAngle) * w * 0.37f,
        cy - h * 0.04f + sin(runeAngle) * h * 0.14f
    )
    if (runeBehind) {
        draw3DSparkOrb(runePos, w * 0.042f, Color(0xFFFFF2B2), Color(0xFFC48F2A))
    }

    // Soft floating plum-velvet mantle skirt around base
    val sway = sin(phase) * w * 0.03f
    val mantle = Path().apply {
        moveTo(cx - r * 0.82f, cy + r * 0.35f)
        quadraticTo(cx - r * 0.95f + sway, cy + r * 0.92f, cx - r * 0.42f, cy + r * 0.88f)
        quadraticTo(cx, cy + r * 1.05f, cx + r * 0.42f, cy + r * 0.88f)
        quadraticTo(cx + r * 0.95f - sway, cy + r * 0.92f, cx + r * 0.82f, cy + r * 0.35f)
        close()
    }
    drawPath(
        path = mantle,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF8E5AD1), Color(0xFF562B87), Color(0xFF341657))
        )
    )

    // Main morphing 3D iridescent emerald-jade glass droplet body
    val body = buildFluidBlobPath(
        center = Offset(cx, cy),
        baseRadiusX = r * 1.02f,
        baseRadiusY = r * 1.04f,
        phase = phase * 0.9f,
        wobbleAmp = 0.028f,
        topPeakBoost = 0.18f
    )
    drawPath(
        path = body,
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFC2FFE1),
                0.28f to Color(0xFF47C98A),
                0.68f to Color(0xFF1F7A4D),
                1.0f to Color(0xFF0D3824)
            ),
            center = Offset(cx - r * 0.30f, cy - r * 0.36f),
            radius = r * 1.65f
        )
    )

    // Pulsing warm inner candlelit golden heart core visible through translucent jade!
    val corePulse = 0.85f + 0.15f * sin(phase * 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF0A8).copy(alpha = 0.52f * corePulse),
                Color(0xFFF59E0B).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, cy + r * 0.25f),
            radius = r * 0.62f * corePulse
        ),
        radius = r * 0.62f * corePulse,
        center = Offset(cx, cy + r * 0.25f)
    )

    // Gilded specular Fresnel rim
    drawPath(
        path = body,
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF4CC).copy(alpha = 0.72f), Color.Transparent, Color(0xFF80F5BE).copy(alpha = 0.55f)),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        ),
        style = Stroke(width = w * 0.022f)
    )

    // Crimson wax-gem brooch resting on plum mantle collar
    draw3DSparkOrb(
        center = Offset(cx, cy + r * 0.66f),
        radius = w * 0.052f,
        highlight = Color(0xFFFF8FA0),
        deep = Color(0xFF8A1628)
    )

    // Soft rosy subsurface blush
    drawCircle(Color(0xFFFF9FB2).copy(alpha = 0.38f), w * 0.055f, Offset(cx - r * 0.56f + gazeX * w * 0.4f, cy + r * 0.08f))
    drawCircle(Color(0xFFFF9FB2).copy(alpha = 0.38f), w * 0.055f, Offset(cx + r * 0.56f + gazeX * w * 0.4f, cy + r * 0.08f))

    // Gentle glowing golden familiar eyes
    drawLuminousCapsuleEyes(
        left = Offset(cx - r * 0.33f + gazeX * w, cy - r * 0.08f),
        right = Offset(cx + r * 0.33f + gazeX * w, cy - r * 0.08f),
        eyeW = w * 0.068f,
        eyeH = w * 0.092f,
        coreColor = Color(0xFFFFFAE0),
        glowColor = Color(0xFFFBBF24),
        isBlinking = isBlinking
    )

    // Warm friendly smile arc
    drawArc(
        color = Color(0xFFFFF2B8),
        startAngle = 18f,
        sweepAngle = 144f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.21f + gazeX * w * 0.4f, cy + r * 0.06f),
        size = Size(r * 0.42f, r * 0.24f),
        style = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
    )

    // Glossy softbox reflection on jade glass forehead
    rotate(-26f, pivot = Offset(cx - r * 0.34f, cy - r * 0.48f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.52f),
            topLeft = Offset(cx - r * 0.52f, cy - r * 0.58f),
            size = Size(r * 0.38f, r * 0.17f)
        )
    }

    // Front tilted antique-brass halo arc + floating diamond star gem
    rotate(-10f, pivot = haloCenter) {
        drawArc(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFFC48F2A), Color(0xFFFFF0A8), Color(0xFFC48F2A))
            ),
            startAngle = 5f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(haloCenter.x - r * 0.92f, haloCenter.y - r * 0.26f),
            size = Size(r * 1.84f, r * 0.52f),
            style = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
        )
    }
    // Floating golden diamond crest inside crown
    val dY = haloCenter.y - r * 0.12f + cos(phase * 2f) * h * 0.012f
    val dr = w * 0.048f
    val diamond = Path().apply {
        moveTo(cx, dY - dr * 1.2f)
        lineTo(cx + dr, dY)
        lineTo(cx, dY + dr * 1.2f)
        lineTo(cx - dr, dY)
        close()
    }
    drawPath(diamond, color = Color(0xFFFFF3B0))
    drawPath(diamond, color = Color(0xFFC48F2A), style = Stroke(w * 0.012f))

    // Rising gentle firefly motes
    val mote1Y = h * (0.28f - ((phase / (2f * PI.toFloat())) * 0.14f))
    drawCircle(Color(0xFFFFE57F).copy(alpha = 0.85f), w * 0.022f, Offset(w * 0.16f, mote1Y))
    val mote2Y = h * (0.34f - (((phase + 2f) % (2f * PI.toFloat())) / (2f * PI.toFloat()) * 0.16f))
    drawCircle(Color(0xFF80F5BE).copy(alpha = 0.80f), w * 0.018f, Offset(w * 0.84f, mote2Y))

    if (!runeBehind) {
        draw3DSparkOrb(runePos, w * 0.046f, Color(0xFFFFF5C2), Color(0xFFC48F2A))
    }
}

/**
 * 3. NOVA (Sci-Fi • Série Original): 3D iridescent pearl-titanium & holo-cyan AI orb.
 */
private fun DrawScope.drawNovaSpaceSpirit(
    phase: Float,
    hoverY: Float,
    gazeX: Float,
    isBlinking: Boolean
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.50f + hoverY
    val r = w * 0.295f

    // Orbiting signal-coral micro-satellite coordinates
    val satAngle = phase * 1.2f
    val satBehind = sin(satAngle) < 0f
    val satPos = Offset(
        cx + cos(satAngle) * w * 0.41f,
        cy + sin(satAngle) * h * 0.15f + cos(satAngle) * h * 0.09f
    )
    val satScale = 0.70f + 0.42f * ((sin(satAngle) + 1f) * 0.5f)

    // Soft cyan plasma halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF2CE3FF).copy(alpha = 0.30f), Color(0xFF4F46E5).copy(alpha = 0.12f), Color.Transparent),
            center = Offset(cx, cy),
            radius = w * 0.49f
        ),
        radius = w * 0.49f,
        center = Offset(cx, cy)
    )

    if (satBehind) {
        draw3DSparkOrb(satPos, w * 0.052f * satScale, Color(0xFFFFB29E), Color(0xFFFF5E36))
    }

    // Back tilted dual gyroscope ring arcs
    rotate(18f, pivot = Offset(cx, cy)) {
        drawArc(
            color = Color(0xFF2CE3FF).copy(alpha = 0.36f),
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.42f, cy - h * 0.14f),
            size = Size(w * 0.84f, h * 0.28f),
            style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
        )
    }
    rotate(-26f, pivot = Offset(cx, cy)) {
        drawArc(
            color = Color(0xFF818CF8).copy(alpha = 0.30f),
            startAngle = 185f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.38f, cy - h * 0.10f),
            size = Size(w * 0.76f, h * 0.20f),
            style = Stroke(width = w * 0.016f, cap = StrokeCap.Round)
        )
    }

    // Pulsing floating stereo audio ear fins
    val finH = r * (0.56f + 0.12f * sin(phase * 3f))
    val finW = w * 0.062f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF88F5FF), Color(0xFF009DB8))),
        topLeft = Offset(cx - r * 1.18f, cy - finH * 0.5f),
        size = Size(finW, finH),
        cornerRadius = CornerRadius(finW * 0.5f, finW * 0.5f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF88F5FF), Color(0xFF009DB8))),
        topLeft = Offset(cx + r * 1.18f - finW, cy - finH * 0.5f),
        size = Size(finW, finH),
        cornerRadius = CornerRadius(finW * 0.5f, finW * 0.5f)
    )

    // Main 3D iridescent pearl-titanium morphing sphere
    val body = buildFluidBlobPath(
        center = Offset(cx, cy),
        baseRadiusX = r,
        baseRadiusY = r,
        phase = phase * 1.1f,
        wobbleAmp = 0.018f
    )
    drawPath(
        path = body,
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFFFFFFF),
                0.35f to Color(0xFFE4F2FF),
                0.72f to Color(0xFF9DBBE0),
                1.0f to Color(0xFF3E5A8A)
            ),
            center = Offset(cx - r * 0.35f, cy - r * 0.38f),
            radius = r * 1.65f
        )
    )
    // Cyan bounce light under chin
    drawPath(
        path = body,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF2CE3FF).copy(alpha = 0.36f), Color.Transparent),
            center = Offset(cx + r * 0.32f, cy + r * 0.72f),
            radius = r * 0.85f
        )
    )

    // Curved deep liquid-sapphire face dome visor
    val domeW = r * 1.54f
    val domeH = r * 1.06f
    val domeLeft = cx - domeW * 0.5f + gazeX * w * 0.4f
    val domeTop = cy - domeH * 0.46f
    val domeRect = Rect(Offset(domeLeft, domeTop), Size(domeW, domeH))
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1A2F5C), Color(0xFF0A1429), Color(0xFF050A14)),
            center = Offset(domeRect.center.x - domeW * 0.18f, domeRect.center.y - domeH * 0.2f),
            radius = domeW * 0.8f
        ),
        topLeft = domeRect.topLeft,
        size = domeRect.size,
        cornerRadius = CornerRadius(domeH * 0.48f, domeH * 0.48f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF2CE3FF), Color(0xFF6366F1))),
        topLeft = domeRect.topLeft,
        size = domeRect.size,
        cornerRadius = CornerRadius(domeH * 0.48f, domeH * 0.48f),
        style = Stroke(width = w * 0.018f)
    )

    // Diagonal curved glass reflection on visor dome
    rotate(-18f, pivot = Offset(domeLeft + domeW * 0.28f, domeTop + domeH * 0.22f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.25f),
            topLeft = Offset(domeLeft + domeW * 0.14f, domeTop + domeH * 0.14f),
            size = Size(domeW * 0.34f, domeH * 0.17f)
        )
    }

    // Glowing holo-cyan expressive eyes
    drawLuminousCapsuleEyes(
        left = Offset(cx - r * 0.32f + gazeX * w, cy - r * 0.03f),
        right = Offset(cx + r * 0.32f + gazeX * w, cy - r * 0.03f),
        eyeW = w * 0.070f,
        eyeH = w * 0.088f,
        coreColor = Color(0xFFE0FCFF),
        glowColor = Color(0xFF2CE3FF),
        isBlinking = isBlinking
    )

    // Tiny animated 3-bar coral voice-equalizer smile!
    val eqY = cy + r * 0.26f
    val barGap = w * 0.038f
    for (i in -1..1) {
        val barFactor = if (i == 0) {
            0.75f + 0.25f * sin(phase * 4f)
        } else {
            0.48f + 0.22f * cos(phase * 4f + i)
        }
        val bh = w * 0.058f * barFactor
        val bx = cx + i * barGap + gazeX * w * 0.5f
        drawLine(
            color = Color(0xFFFF7D5C),
            start = Offset(bx, eqY - bh * 0.5f),
            end = Offset(bx, eqY + bh * 0.5f),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round
        )
    }

    // Top studio softbox specular glint on titanium crown
    rotate(-22f, pivot = Offset(cx - r * 0.26f, cy - r * 0.68f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.78f),
            topLeft = Offset(cx - r * 0.44f, cy - r * 0.77f),
            size = Size(r * 0.36f, r * 0.14f)
        )
    }

    // Front gyroscope ring arcs (true 3D occlusion!)
    rotate(18f, pivot = Offset(cx, cy)) {
        drawArc(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF2CE3FF).copy(alpha = 0.25f), Color(0xFF9EF8FF), Color(0xFF2CE3FF).copy(alpha = 0.35f))
            ),
            startAngle = 8f,
            sweepAngle = 164f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.42f, cy - h * 0.14f),
            size = Size(w * 0.84f, h * 0.28f),
            style = Stroke(width = w * 0.026f, cap = StrokeCap.Round)
        )
    }

    if (!satBehind) {
        draw3DSparkOrb(satPos, w * 0.056f * satScale, Color(0xFFFFC5B5), Color(0xFFFF5E36))
    }
}

private fun DrawScope.drawLuminousCapsuleEyes(
    left: Offset,
    right: Offset,
    eyeW: Float,
    eyeH: Float,
    coreColor: Color,
    glowColor: Color,
    isBlinking: Boolean
) {
    listOf(left, right).forEach { c ->
        if (isBlinking) {
            drawArc(
                color = coreColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(c.x - eyeW * 0.6f, c.y - eyeH * 0.22f),
                size = Size(eyeW * 1.2f, eyeH * 0.55f),
                style = Stroke(width = eyeW * 0.34f, cap = StrokeCap.Round)
            )
        } else {
            // Soft outer glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.55f), Color.Transparent),
                    center = c,
                    radius = eyeH * 0.95f
                ),
                radius = eyeH * 0.95f,
                center = c
            )
            // Smooth glossy rounded capsule eye
            drawRoundRect(
                color = coreColor,
                topLeft = Offset(c.x - eyeW * 0.5f, c.y - eyeH * 0.5f),
                size = Size(eyeW, eyeH),
                cornerRadius = CornerRadius(eyeW * 0.5f, eyeW * 0.5f)
            )
            // Crisp upper specular pinpoint catchlight
            drawCircle(
                color = Color.White,
                radius = eyeW * 0.24f,
                center = Offset(c.x - eyeW * 0.15f, c.y - eyeH * 0.20f)
            )
        }
    }
}

private fun DrawScope.draw3DSparkOrb(
    center: Offset,
    radius: Float,
    highlight: Color,
    deep: Color
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(highlight.copy(alpha = 0.45f), Color.Transparent),
            center = center,
            radius = radius * 1.9f
        ),
        radius = radius * 1.9f,
        center = center
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, highlight, deep),
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.34f),
            radius = radius * 1.45f
        ),
        radius = radius,
        center = center
    )
}

/**
 * Volumetric 3D liquid-bokeh & orbital sheen overlaid delicately on banners and celebration headers.
 */
@Composable
fun UniverseBannerDecoration(
    universe: AppUniverse,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val glow = when (universe) {
            AppUniverse.HEROES -> Color(0xFFFFD426)
            AppUniverse.RPG -> Color(0xFFFBBF24)
            AppUniverse.SPACE -> Color(0xFF2CE3FF)
        }
        val secondary = when (universe) {
            AppUniverse.HEROES -> Color(0xFFFF6B6B)
            AppUniverse.RPG -> Color(0xFF8B5CF6)
            AppUniverse.SPACE -> Color(0xFFFF5E36)
        }

        // Large soft volumetric 3D highlight pools
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(w * 0.86f, h * 0.16f),
                radius = h * 0.88f
            ),
            radius = h * 0.88f,
            center = Offset(w * 0.86f, h * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.90f),
                radius = h * 0.72f
            ),
            radius = h * 0.72f,
            center = Offset(w * 0.12f, h * 0.90f)
        )
        // Subtle floating 3D glass pearls
        draw3DSparkOrb(Offset(w * 0.76f, h * 0.78f), h * 0.055f, Color.White.copy(alpha = 0.45f), glow.copy(alpha = 0.22f))
        draw3DSparkOrb(Offset(w * 0.24f, h * 0.20f), h * 0.036f, Color.White.copy(alpha = 0.42f), secondary.copy(alpha = 0.20f))
    }
}
