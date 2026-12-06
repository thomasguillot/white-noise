package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class PlastcColors(
    val housing: Color,
    val housingUp: Color,
    val housingDown: Color,
    val well: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val inkOff: Color,
    val lcd: Color,
    val lcdInk: Color,
    val lcdDim: Color,
    val edge: Color,
    val shadow: Color,
    val highlight: Color,
    val shadowAlpha: Float,
    val highlightAlpha: Float,
    val isDark: Boolean,
) {
    /** The shadow colour at a recipe alpha, scaled for the theme as `rgb(var(--k-sh) / calc(a * var(--k-sh-a)))`. */
    fun shadow(alpha: Float): Color = shadow.copy(alpha = (alpha * shadowAlpha).coerceIn(0f, 1f))

    /** The highlight colour at a recipe alpha, scaled for the theme as `rgb(var(--k-hl) / calc(a * var(--k-hl-a)))`. */
    fun highlight(alpha: Float): Color = highlight.copy(alpha = (alpha * highlightAlpha).coerceIn(0f, 1f))

    companion object {
        val Light = PlastcColors(
            housing = Color(0xFFDCD8CF),
            housingUp = Color(0xFFE7E4DC),
            housingDown = Color(0xFFD1CCC2),
            well = Color(0xFFC1BBAF),
            ink = Color(0xFF1F1D1A),
            ink2 = Color(0xFF36332E),
            ink3 = Color(0xFF56514A),
            inkOff = Color(0xFF827C73),
            lcd = Color(0xFFBCC4AB),
            lcdInk = Color(0xFF1B2416),
            lcdDim = Color(0xFF2E3727),
            edge = Color(red = 48, green = 38, blue = 24).copy(alpha = 0.3f),
            shadow = Color(red = 48, green = 38, blue = 24),
            highlight = Color(red = 255, green = 253, blue = 248),
            shadowAlpha = 1f,
            highlightAlpha = 1f,
            isDark = false,
        )

        val Dark = PlastcColors(
            housing = Color(0xFF2B2A27),
            housingUp = Color(0xFF343330),
            housingDown = Color(0xFF21201C),
            well = Color(0xFF171613),
            ink = Color(0xFFF0EDE6),
            ink2 = Color(0xFFDBD7CF),
            ink3 = Color(0xFFA9A398),
            inkOff = Color(0xFF7A746C),
            lcd = Color(0xFF1F281A),
            lcdInk = Color(0xFFC8E2A4),
            lcdDim = Color(0xFFB3CA97),
            edge = Color.Black.copy(alpha = 0.55f),
            shadow = Color.Black,
            highlight = Color(red = 255, green = 248, blue = 235),
            shadowAlpha = 2.6f,
            highlightAlpha = 0.16f,
            isDark = true,
        )
    }
}

val LocalPlastc: ProvidableCompositionLocal<PlastcColors> = staticCompositionLocalOf { PlastcColors.Light }
