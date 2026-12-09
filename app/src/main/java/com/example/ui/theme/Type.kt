package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppUniverse

val FredokaFontFamily = FontFamily(
    Font(R.font.fredoka, FontWeight.Normal),
    Font(R.font.fredoka, FontWeight.Medium),
    Font(R.font.fredoka, FontWeight.SemiBold),
    Font(R.font.fredoka, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val BangersFontFamily = FontFamily(
    Font(R.font.bangers, FontWeight.Normal),
    Font(R.font.bangers, FontWeight.Medium),
    Font(R.font.bangers, FontWeight.SemiBold),
    Font(R.font.bangers, FontWeight.Bold)
)

val CinzelFontFamily = FontFamily(
    Font(R.font.cinzel, FontWeight.Normal),
    Font(R.font.cinzel, FontWeight.Medium),
    Font(R.font.cinzel, FontWeight.SemiBold),
    Font(R.font.cinzel, FontWeight.Bold)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

/**
 * Single modular typography scale shared across all three universes (1. One scale / 3. 3 sizes max).
 * Every line-height snaps cleanly to the 8dp baseline grid (16 / 24 / 32 / 40sp):
 * - Meta / labels / captions: 12.sp (lineHeight 16.sp)
 * - Body / controls / card titles: 16.sp (lineHeight 24.sp) — differentiated by weight and color
 * - Screen & section headings: 24.sp (lineHeight 32.sp)
 * - Single hero metric (displaySmall, never paired with 24.sp on the same screen): 32.sp (40.sp)
 */
object FalaUpTypeScale {
    val MetaSize = 12.sp
    val MetaLineHeight = 16.sp

    val BodySize = 16.sp
    val BodyLineHeight = 24.sp

    val HeadingSize = 24.sp
    val HeadingLineHeight = 32.sp

    val HeroMetricSize = 32.sp
    val HeroMetricLineHeight = 40.sp
}

private val BaseBodyTypography = Typography(
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = FalaUpTypeScale.BodySize,
        lineHeight = FalaUpTypeScale.BodyLineHeight
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = FalaUpTypeScale.BodySize,
        lineHeight = FalaUpTypeScale.BodyLineHeight
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = FalaUpTypeScale.BodySize,
        lineHeight = FalaUpTypeScale.BodyLineHeight
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = FalaUpTypeScale.BodySize,
        lineHeight = FalaUpTypeScale.BodyLineHeight
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = FalaUpTypeScale.MetaSize,
        lineHeight = FalaUpTypeScale.MetaLineHeight
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = FalaUpTypeScale.BodySize,
        lineHeight = FalaUpTypeScale.BodyLineHeight,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = FalaUpTypeScale.MetaSize,
        lineHeight = FalaUpTypeScale.MetaLineHeight,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = FalaUpTypeScale.MetaSize,
        lineHeight = FalaUpTypeScale.MetaLineHeight,
        letterSpacing = 0.4.sp
    )
)

fun buildTypography(universe: AppUniverse): Typography = when (universe) {
    AppUniverse.HEROES -> {
        val displayHeading = TextStyle(
            fontFamily = BangersFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = FalaUpTypeScale.HeadingSize,
            lineHeight = FalaUpTypeScale.HeadingLineHeight,
            letterSpacing = 1.0.sp
        )
        BaseBodyTypography.copy(
            displaySmall = TextStyle(
                fontFamily = BangersFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = FalaUpTypeScale.HeroMetricSize,
                lineHeight = FalaUpTypeScale.HeroMetricLineHeight,
                letterSpacing = 1.2.sp
            ),
            headlineLarge = displayHeading,
            headlineMedium = displayHeading,
            headlineSmall = displayHeading,
            titleLarge = displayHeading
        )
    }

    AppUniverse.RPG -> {
        val displayHeading = TextStyle(
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = FalaUpTypeScale.HeadingSize,
            lineHeight = FalaUpTypeScale.HeadingLineHeight,
            letterSpacing = 0.5.sp
        )
        BaseBodyTypography.copy(
            displaySmall = TextStyle(
                fontFamily = CinzelFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = FalaUpTypeScale.HeroMetricSize,
                lineHeight = FalaUpTypeScale.HeroMetricLineHeight,
                letterSpacing = 0.6.sp
            ),
            headlineLarge = displayHeading,
            headlineMedium = displayHeading,
            headlineSmall = displayHeading.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = displayHeading
        )
    }

    AppUniverse.SPACE -> {
        val displayHeading = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = FalaUpTypeScale.HeadingSize,
            lineHeight = FalaUpTypeScale.HeadingLineHeight,
            letterSpacing = (-0.2).sp
        )
        BaseBodyTypography.copy(
            displaySmall = TextStyle(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = FalaUpTypeScale.HeroMetricSize,
                lineHeight = FalaUpTypeScale.HeroMetricLineHeight,
                letterSpacing = (-0.4).sp
            ),
            headlineLarge = displayHeading,
            headlineMedium = displayHeading,
            headlineSmall = displayHeading.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = displayHeading,
            labelSmall = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = FalaUpTypeScale.MetaSize,
                lineHeight = FalaUpTypeScale.MetaLineHeight,
                letterSpacing = 0.4.sp
            )
        )
    }
}

val FalaUpTypography = buildTypography(AppUniverse.HEROES)
