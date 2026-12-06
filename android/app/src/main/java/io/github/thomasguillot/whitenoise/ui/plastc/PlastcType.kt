package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.annotation.FontRes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.thomasguillot.whitenoise.R

object PlastcType {
    private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

    private fun family(@FontRes res: Int) = FontFamily(
        weights.map { weight ->
            Font(
                resId = res,
                weight = weight,
                style = FontStyle.Normal,
                variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
            )
        },
    )

    val Geist: FontFamily = family(R.font.geist)
    val GeistMono: FontFamily = family(R.font.geist_mono)

    val title = TextStyle(fontFamily = Geist, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.015).em)
    val body = TextStyle(fontFamily = Geist, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
    val label = TextStyle(fontFamily = Geist, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp)
    val engraved = TextStyle(fontFamily = Geist, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.09.em)
    val readout = TextStyle(fontFamily = GeistMono, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 32.sp, fontFeatureSettings = "tnum")
    val readoutUnit = TextStyle(fontFamily = GeistMono, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.12.em, fontFeatureSettings = "tnum")
}
