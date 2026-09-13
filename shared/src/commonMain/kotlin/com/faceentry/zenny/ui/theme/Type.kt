package com.faceentry.zenny.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.manrope_variable
import zenny.shared.generated.resources.noto_sans_jp_variable

object ZennyTypography {

    @Composable
    fun getFontFamily(): FontFamily {
        val zennyWeights = listOf(
            FontWeight.Normal,
            FontWeight.SemiBold,
            FontWeight.Bold,
            FontWeight.ExtraBold
        )

        return FontFamily(
            zennyWeights.map { weight ->
                Font(
                    resource = Res.font.manrope_variable,
                    weight = weight,
                    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
                )
            } + zennyWeights.map { weight ->
                Font(
                    resource = Res.font.noto_sans_jp_variable,
                    weight = weight,
                    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
                )
            }
        )
    }

    @Composable
    fun build(family: FontFamily = getFontFamily()): Typography = Typography(
        // Hero money amount — Home / Stats
        displayLarge = TextStyle(fontFamily = family, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.4).sp),
        displayMedium = TextStyle(fontFamily = family, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
        // Screen titles ("Welcome back")
        headlineLarge = TextStyle(fontFamily = family, fontSize = 31.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
        headlineMedium = TextStyle(fontFamily = family, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
        headlineSmall = TextStyle(fontFamily = family, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold),
        // List row titles
        titleMedium = TextStyle(fontFamily = family, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
        titleSmall = TextStyle(fontFamily = family, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold),
        bodyLarge = TextStyle(fontFamily = family, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontFamily = family, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
        bodySmall = TextStyle(fontFamily = family, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
        // Buttons & chips
        labelLarge = TextStyle(fontFamily = family, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold),
        labelMedium = TextStyle(fontFamily = family, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold),
        // Section captions: "YOUR DATA", "EMAIL"
        labelSmall = TextStyle(fontFamily = family, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
    )
}