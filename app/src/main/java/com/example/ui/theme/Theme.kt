package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppUniverse
import com.example.model.ThemePreference

@Immutable
data class FalaUpExtendedColors(
    val universe: AppUniverse,
    val primaryLedge: Color,
    val secondaryLedge: Color,
    val tertiaryLedge: Color,
    val cardLedge: Color,
    val inkBorder: Color,
    val bannerStart: Color,
    val bannerEnd: Color,
    val bannerLedge: Color,
    val captionBg: Color,
    val captionFg: Color,
    val boardBg: Color,
    val textureTint: Color,
    val pathLine: Color,
    val streakFlame: Color,
    val streakContainer: Color,
    val goldStar: Color,
    val goldLedge: Color,
    val travel: Color,
    val travelLedge: Color,
    val travelSoft: Color,
    val work: Color,
    val workLedge: Color,
    val workSoft: Color,
    val daily: Color,
    val dailyLedge: Color,
    val dailySoft: Color,
    val social: Color,
    val socialLedge: Color,
    val socialSoft: Color,
    val demoBannerBg: Color,
    val demoBannerBorder: Color,
    val isDark: Boolean
)

fun buildColorScheme(universe: AppUniverse, isDark: Boolean): ColorScheme = when (universe) {
    AppUniverse.HEROES -> if (isDark) {
        darkColorScheme(
            primary = ComicCobaltDark,
            onPrimary = Color(0xFF061B3D),
            primaryContainer = ComicCobaltDarkSoft,
            onPrimaryContainer = ComicCobaltSoft,
            secondary = ComicYellow,
            onSecondary = ComicInk,
            secondaryContainer = ComicYellowDarkSoft,
            onSecondaryContainer = ComicYellowSoft,
            tertiary = ComicCrimsonDark,
            onTertiary = Color(0xFF3E050B),
            tertiaryContainer = ComicCrimsonDarkSoft,
            onTertiaryContainer = ComicCrimsonSoft,
            background = ComicCanvasDark,
            onBackground = InkDarkPrimary,
            surface = ComicSurfaceDark,
            onSurface = InkDarkPrimary,
            surfaceVariant = ComicVariantDark,
            onSurfaceVariant = InkDarkSecondary,
            surfaceContainerHigh = Color(0xFF2D3754),
            outline = ComicOutlineDark,
            outlineVariant = Color(0xFF2C3554),
            error = ErrorDark,
            onError = Color(0xFF450A0A),
            errorContainer = ErrorContainerDark,
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        lightColorScheme(
            primary = ComicCobalt,
            onPrimary = Color.White,
            primaryContainer = ComicCobaltSoft,
            onPrimaryContainer = ComicCobaltOnSoft,
            secondary = ComicCrimson,
            onSecondary = Color.White,
            secondaryContainer = ComicYellowSoft,
            onSecondaryContainer = ComicYellowOnSoft,
            tertiary = ComicSignalGreen,
            onTertiary = Color.White,
            tertiaryContainer = ComicSignalGreenSoft,
            onTertiaryContainer = Color(0xFF064228),
            background = ComicNewsprintLight,
            onBackground = ComicInk,
            surface = ComicPaperLight,
            onSurface = ComicInk,
            surfaceVariant = ComicPaperWarmLight,
            onSurfaceVariant = Color(0xFF4B5263),
            surfaceContainerHigh = Color(0xFFF4E6C1),
            outline = ComicInk,
            outlineVariant = Color(0xFFE5D4AA),
            error = ErrorLight,
            onError = Color.White,
            errorContainer = ErrorContainerLight,
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }

    AppUniverse.RPG -> if (isDark) {
        darkColorScheme(
            primary = RpgForestDark,
            onPrimary = Color(0xFF082414),
            primaryContainer = RpgForestDarkSoft,
            onPrimaryContainer = RpgForestSoft,
            secondary = RpgAmberGoldDark,
            onSecondary = Color(0xFF362202),
            secondaryContainer = RpgAmberGoldDarkSoft,
            onSecondaryContainer = RpgAmberGoldSoft,
            tertiary = RpgWaxCrimsonDark,
            onTertiary = Color(0xFF3D0A12),
            tertiaryContainer = RpgWaxCrimsonDarkSoft,
            onTertiaryContainer = RpgWaxCrimsonSoft,
            background = RpgWalnutDark,
            onBackground = Color(0xFFF3E8D2),
            surface = RpgSheetDark,
            onSurface = Color(0xFFF3E8D2),
            surfaceVariant = RpgBoardDark,
            onSurfaceVariant = Color(0xFFC4B39A),
            surfaceContainerHigh = Color(0xFF3A2F25),
            outline = RpgBrassDark,
            outlineVariant = Color(0xFF403326),
            error = ErrorDark,
            onError = Color(0xFF450A0A),
            errorContainer = ErrorContainerDark,
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        lightColorScheme(
            primary = RpgForest,
            onPrimary = Color(0xFFFFFBF2),
            primaryContainer = RpgForestSoft,
            onPrimaryContainer = RpgForestOnSoft,
            secondary = RpgWaxCrimson,
            onSecondary = Color(0xFFFFFBF2),
            secondaryContainer = RpgAmberGoldSoft,
            onSecondaryContainer = RpgAmberGoldOnSoft,
            tertiary = RpgAmberGold,
            onTertiary = Color(0xFFFFFBF2),
            tertiaryContainer = RpgPlumSoft,
            onTertiaryContainer = Color(0xFF341857),
            background = RpgParchmentLight,
            onBackground = RpgSepiaInk,
            surface = RpgSheetLight,
            onSurface = RpgSepiaInk,
            surfaceVariant = RpgBoardLight,
            onSurfaceVariant = RpgSepiaMuted,
            surfaceContainerHigh = Color(0xFFE3D4B3),
            outline = RpgBrassLight,
            outlineVariant = Color(0xFFDFCEAB),
            error = ErrorLight,
            onError = Color.White,
            errorContainer = ErrorContainerLight,
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }

    AppUniverse.SPACE -> if (isDark) {
        darkColorScheme(
            primary = SciFiTealDark,
            onPrimary = Color(0xFF00242B),
            primaryContainer = SciFiTealDarkSoft,
            onPrimaryContainer = SciFiTealSoft,
            secondary = SciFiCoralDark,
            onSecondary = Color(0xFF3B0E02),
            secondaryContainer = SciFiCoralDarkSoft,
            onSecondaryContainer = SciFiCoralSoft,
            tertiary = SciFiIndigoDark,
            onTertiary = Color(0xFF12134A),
            tertiaryContainer = SciFiIndigoDarkSoft,
            onTertiaryContainer = SciFiIndigoSoft,
            background = SciFiObsidianDark,
            onBackground = InkDarkPrimary,
            surface = SciFiCardDark,
            onSurface = InkDarkPrimary,
            surfaceVariant = SciFiVariantDark,
            onSurfaceVariant = InkDarkSecondary,
            surfaceContainerHigh = Color(0xFF213154),
            outline = SciFiBorderDark,
            outlineVariant = Color(0xFF1D2C4D),
            error = ErrorDark,
            onError = Color(0xFF450A0A),
            errorContainer = ErrorContainerDark,
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        lightColorScheme(
            primary = SciFiTeal,
            onPrimary = Color.White,
            primaryContainer = SciFiTealSoft,
            onPrimaryContainer = SciFiTealOnSoft,
            secondary = SciFiCoral,
            onSecondary = Color.White,
            secondaryContainer = SciFiCoralSoft,
            onSecondaryContainer = SciFiCoralOnSoft,
            tertiary = SciFiIndigo,
            onTertiary = Color.White,
            tertiaryContainer = SciFiIndigoSoft,
            onTertiaryContainer = SciFiIndigoOnSoft,
            background = SciFiDeckLight,
            onBackground = InkLightPrimary,
            surface = SciFiCardLight,
            onSurface = InkLightPrimary,
            surfaceVariant = SciFiVariantLight,
            onSurfaceVariant = InkLightSecondary,
            surfaceContainerHigh = Color(0xFFD6E0F0),
            outline = SciFiBorderLight,
            outlineVariant = Color(0xFFDAE3F2),
            error = ErrorLight,
            onError = Color.White,
            errorContainer = ErrorContainerLight,
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }
}

fun buildExtendedColors(universe: AppUniverse, isDark: Boolean): FalaUpExtendedColors =
    when (universe) {
        AppUniverse.HEROES -> FalaUpExtendedColors(
            universe = universe,
            primaryLedge = if (isDark) ComicInkDarkBorder else ComicInk,
            secondaryLedge = if (isDark) ComicInkDarkBorder else ComicInk,
            tertiaryLedge = if (isDark) ComicInkDarkBorder else ComicInk,
            cardLedge = if (isDark) ComicInkDarkBorder else ComicInk,
            inkBorder = if (isDark) ComicYellow.copy(alpha = 0.55f) else ComicInk,
            bannerStart = ComicCobalt,
            bannerEnd = ComicCrimson,
            bannerLedge = ComicInk,
            captionBg = ComicCaptionYellow,
            captionFg = ComicInk,
            boardBg = if (isDark) Color(0xFF161B2E) else Color(0xFFFFF3CC),
            textureTint = if (isDark) Color(0xFF4A66A8).copy(alpha = 0.14f) else ComicCobalt.copy(alpha = 0.08f),
            pathLine = ComicInk,
            streakFlame = StreakFlame,
            streakContainer = if (isDark) StreakFlameDarkSoft else StreakFlameSoft,
            goldStar = ComicYellow,
            goldLedge = ComicYellowDeep,
            travel = ComicCobalt,
            travelLedge = ComicCobaltDeep,
            travelSoft = if (isDark) ComicCobaltDarkSoft else ComicCobaltSoft,
            work = ComicSignalGreen,
            workLedge = ComicSignalGreenDeep,
            workSoft = if (isDark) ComicSignalGreenDarkSoft else ComicSignalGreenSoft,
            daily = ComicCrimson,
            dailyLedge = ComicCrimsonDeep,
            dailySoft = if (isDark) ComicCrimsonDarkSoft else ComicCrimsonSoft,
            social = ComicZapOrange,
            socialLedge = ComicZapOrangeDeep,
            socialSoft = if (isDark) ComicZapOrangeDarkSoft else ComicZapOrangeSoft,
            demoBannerBg = if (isDark) DemoBannerDark else ComicYellowSoft,
            demoBannerBorder = if (isDark) DemoBannerBorderDark else ComicInk,
            isDark = isDark
        )

        AppUniverse.RPG -> FalaUpExtendedColors(
            universe = universe,
            primaryLedge = RpgForestDeep,
            secondaryLedge = RpgWaxCrimsonDeep,
            tertiaryLedge = RpgAmberGoldDeep,
            cardLedge = if (isDark) Color(0xFF0E0A07) else Color(0xFFCBB58C),
            inkBorder = if (isDark) RpgBrassDark else RpgBrassLight,
            bannerStart = Color(0xFF2D5E40),
            bannerEnd = Color(0xFF6B3FA0),
            bannerLedge = Color(0xFF1C3B28),
            captionBg = if (isDark) Color(0xFF3B2D1F) else Color(0xFFE9D8B4),
            captionFg = if (isDark) Color(0xFFF3E2BE) else RpgSepiaInk,
            boardBg = if (isDark) Color(0xFF211A14) else Color(0xFFECE0C4),
            textureTint = if (isDark) RpgAmberGoldDark.copy(alpha = 0.09f) else RpgSepiaInk.copy(alpha = 0.07f),
            pathLine = if (isDark) RpgAmberGoldDark.copy(alpha = 0.55f) else RpgSepiaInk.copy(alpha = 0.42f),
            streakFlame = RpgWaxCrimson,
            streakContainer = if (isDark) RpgWaxCrimsonDarkSoft else RpgWaxCrimsonSoft,
            goldStar = RpgAmberGold,
            goldLedge = RpgAmberGoldDeep,
            travel = RpgForest,
            travelLedge = RpgForestDeep,
            travelSoft = if (isDark) RpgForestDarkSoft else RpgForestSoft,
            work = RpgPlum,
            workLedge = RpgPlumDeep,
            workSoft = if (isDark) RpgPlumDarkSoft else RpgPlumSoft,
            daily = RpgRust,
            dailyLedge = RpgRustDeep,
            dailySoft = if (isDark) RpgRustDarkSoft else RpgRustSoft,
            social = RpgAmberGold,
            socialLedge = RpgAmberGoldDeep,
            socialSoft = if (isDark) RpgAmberGoldDarkSoft else RpgAmberGoldSoft,
            demoBannerBg = if (isDark) DemoBannerDark else RpgAmberGoldSoft,
            demoBannerBorder = if (isDark) RpgBrassDark else RpgBrassLight,
            isDark = isDark
        )

        AppUniverse.SPACE -> FalaUpExtendedColors(
            universe = universe,
            primaryLedge = SciFiTealDeep,
            secondaryLedge = SciFiCoralDeep,
            tertiaryLedge = SciFiIndigoDeep,
            cardLedge = if (isDark) SciFiLedgeDark else SciFiLedgeLight,
            inkBorder = if (isDark) SciFiBorderDark else SciFiBorderLight,
            bannerStart = SciFiCinemaBg,
            bannerEnd = Color(0xFF10375C),
            bannerLedge = Color(0xFF040812),
            captionBg = SciFiCinemaAlt,
            captionFg = SciFiTealDark,
            boardBg = SciFiCinemaBg,
            textureTint = if (isDark) SciFiTealDark.copy(alpha = 0.08f) else SciFiIndigo.copy(alpha = 0.06f),
            pathLine = if (isDark) SciFiTealDark.copy(alpha = 0.45f) else SciFiTeal.copy(alpha = 0.45f),
            streakFlame = SciFiCoral,
            streakContainer = if (isDark) SciFiCoralDarkSoft else SciFiCoralSoft,
            goldStar = GoldStar,
            goldLedge = GoldStarDeep,
            travel = SciFiTeal,
            travelLedge = SciFiTealDeep,
            travelSoft = if (isDark) SciFiTealDarkSoft else SciFiTealSoft,
            work = SciFiIndigo,
            workLedge = SciFiIndigoDeep,
            workSoft = if (isDark) SciFiIndigoDarkSoft else SciFiIndigoSoft,
            daily = SciFiMagenta,
            dailyLedge = SciFiMagentaDeep,
            dailySoft = if (isDark) SciFiMagentaDarkSoft else SciFiMagentaSoft,
            social = SciFiCoral,
            socialLedge = SciFiCoralDeep,
            socialSoft = if (isDark) SciFiCoralDarkSoft else SciFiCoralSoft,
            demoBannerBg = if (isDark) Color(0xFF132238) else Color(0xFFE6F4FA),
            demoBannerBorder = if (isDark) SciFiTealDeep else SciFiTeal.copy(alpha = 0.45f),
            isDark = isDark
        )
    }

val LocalFalaUpColors = staticCompositionLocalOf {
    buildExtendedColors(AppUniverse.HEROES, isDark = false)
}

fun buildShapes(universe: AppUniverse): Shapes = when (universe) {
    AppUniverse.HEROES -> Shapes(
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp)
    )
    AppUniverse.RPG -> Shapes(
        small = CutCornerShape(4.dp),
        medium = CutCornerShape(8.dp),
        large = CutCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp)
    )
    AppUniverse.SPACE -> Shapes(
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )
}

/**
 * Single 8dp layout spacing scale (Snap to 8 / Group close / Pad big text).
 * Use [micro] (4.dp) only for tight inline badge/pill padding where 8.dp would bloat compact chrome.
 */
object FalaUpSpacing {
    val none = 0.dp
    val micro = 4.dp
    val sm = 8.dp       // tightly grouped items (title + subtitle, icon + label, chip gap)
    val md = 16.dp      // screen edges, card internal padding, list item spacing
    val lg = 24.dp      // separation between distinct sections & breathing room around big headings
    val xl = 32.dp      // hero block spacing
    val touch = 48.dp   // minimum accessible touch target
}

@Composable
fun FalaUpTheme(
    universe: AppUniverse = AppUniverse.HEROES,
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val targetScheme = buildColorScheme(universe, isDark)
    val spec = androidx.compose.animation.core.tween<Color>(durationMillis = 420)
    val animPrimary by androidx.compose.animation.animateColorAsState(targetScheme.primary, spec, label = "c_pri")
    val animPrimaryCont by androidx.compose.animation.animateColorAsState(targetScheme.primaryContainer, spec, label = "c_pric")
    val animSecondary by androidx.compose.animation.animateColorAsState(targetScheme.secondary, spec, label = "c_sec")
    val animTertiary by androidx.compose.animation.animateColorAsState(targetScheme.tertiary, spec, label = "c_ter")
    val animBackground by androidx.compose.animation.animateColorAsState(targetScheme.background, spec, label = "c_bg")
    val animSurface by androidx.compose.animation.animateColorAsState(targetScheme.surface, spec, label = "c_surf")
    val animOutline by androidx.compose.animation.animateColorAsState(targetScheme.outline, spec, label = "c_out")

    val colorScheme = targetScheme.copy(
        primary = animPrimary,
        primaryContainer = animPrimaryCont,
        secondary = animSecondary,
        tertiary = animTertiary,
        background = animBackground,
        surface = animSurface,
        outline = animOutline
    )
    val extendedColors = buildExtendedColors(universe, isDark)

    CompositionLocalProvider(LocalFalaUpColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(universe),
            shapes = buildShapes(universe),
            content = content
        )
    }
}

object FalaUpThemeTokens {
    val colors: FalaUpExtendedColors
        @Composable get() = LocalFalaUpColors.current
    val spacing = FalaUpSpacing
}
