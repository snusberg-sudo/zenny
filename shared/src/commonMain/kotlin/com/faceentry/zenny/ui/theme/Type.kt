package com.faceentry.zenny.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.manrope_variable

object ZennyTypography {

    @Composable
    fun getFontFamily(): FontFamily {
        val zennyWeights = listOf(
            FontWeight.Normal,
            FontWeight.Medium,
            FontWeight.SemiBold,
            FontWeight(650),
            FontWeight.Bold,
            FontWeight.ExtraBold
        )

        // Manrope only. Japanese glyphs it lacks fall back to the platform's CJK system font,
        // which saves shipping a 9 MB Noto Sans JP file.
        return FontFamily(
            zennyWeights.map { weight ->
                Font(
                    resource = Res.font.manrope_variable,
                    weight = weight,
                    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
                )
            }
        )
    }

    /** Plain function so callers can `remember` the result; [getFontFamily] is the composable part. */
    fun build(family: FontFamily): Typography {
        fun style(size: Double, line: Double, weight: Int, tracking: Double = 0.0) = TextStyle(
            fontFamily = family,
            fontSize = size.sp,
            lineHeight = line.sp,
            fontWeight = FontWeight(weight),
            letterSpacing = tracking.em,
            // Digits of one width, so amounts line up and rolling ones don't wobble.
            fontFeatureSettings = "tnum"
        )
        return Typography(
            // The month's total, and any amount a screen is about
            displayLarge = style(46.0, 50.6, 700, -0.045),
            displayMedium = style(34.0, 38.0, 700, -0.04),
            // Sign-in
            headlineLarge = style(28.0, 34.0, 700, -0.025),
            // Titles of settings pages
            headlineMedium = style(26.0, 32.5, 700, -0.02),
            headlineSmall = style(18.0, 24.0, 700),
            // The month above the tabs
            titleLarge = style(17.0, 24.0, 700),
            // Rows
            titleMedium = style(15.0, 21.0, 600),
            titleSmall = style(14.0, 19.0, 600),
            bodyLarge = style(15.0, 21.0, 500),
            bodyMedium = style(14.0, 19.6, 500),
            bodySmall = style(13.0, 18.2, 500),
            // Main buttons
            labelLarge = style(16.0, 22.0, 700),
            // Chips and segments
            labelMedium = style(14.0, 19.0, 600),
            // Tabs
            labelSmall = style(12.0, 16.0, 600)
        )
    }
}
