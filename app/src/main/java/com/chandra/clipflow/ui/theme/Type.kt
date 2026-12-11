package com.chandra.clipflow.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.chandra.clipflow.R
import com.chandra.clipflow.core.AppFont

/**
 * Variable fonts: one file covers every weight, so we declare the four weights the UI uses against the same resource.
 * (minSdk 29 supports font variation settings.) Glyphs a font lacks, such as Indian scripts, fall back to the system font.
 */
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int) = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

fun AppFont.family(): FontFamily = when (this) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.INTER -> variable(R.font.font_inter)
    AppFont.NUNITO -> variable(R.font.font_nunito)
    AppFont.MONTSERRAT -> variable(R.font.font_montserrat)
    AppFont.OPEN_SANS -> variable(R.font.font_opensans)
}

/** Material's default type scale with every style switched to [font]. */
fun typographyFor(font: AppFont): Typography {
    val d = Typography()
    if (font == AppFont.SYSTEM) return d
    val f = font.family()
    fun TextStyle.u() = copy(fontFamily = f)
    return Typography(
        displayLarge = d.displayLarge.u(), displayMedium = d.displayMedium.u(), displaySmall = d.displaySmall.u(),
        headlineLarge = d.headlineLarge.u(), headlineMedium = d.headlineMedium.u(), headlineSmall = d.headlineSmall.u(),
        titleLarge = d.titleLarge.u(), titleMedium = d.titleMedium.u(), titleSmall = d.titleSmall.u(),
        bodyLarge = d.bodyLarge.u(), bodyMedium = d.bodyMedium.u(), bodySmall = d.bodySmall.u(),
        labelLarge = d.labelLarge.u(), labelMedium = d.labelMedium.u(), labelSmall = d.labelSmall.u(),
    )
}
