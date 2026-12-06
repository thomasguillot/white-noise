package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val LcdShape = RoundedCornerShape(10.dp)

/** Splits the leading evenly, as CSS does, so Geist Mono's caps and digits center in their line box. */
internal val CenteredLeading = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private val LcdLabel = TextStyle(
    fontFamily = PlastcType.GeistMono,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.12.em,
    lineHeightStyle = CenteredLeading,
)

private val LcdValue = TextStyle(
    fontFamily = PlastcType.GeistMono,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 22.sp,
    fontFeatureSettings = "tnum",
    lineHeightStyle = CenteredLeading,
)

/**
 * The sage `.lcd` window: an 11sp caps label in `lcdDim` beside a Geist Mono value in `lcdInk`, the
 * label centered on the digits. Read as one.
 */
@Composable
fun LcdReadout(text: String, label: String, modifier: Modifier = Modifier) {
    val colors = LocalPlastc.current
    Row(
        modifier
            .lcd(LcdShape)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(LocalConfiguration.current.locales[0]),
            style = LcdLabel,
            color = colors.lcdDim,
            modifier = Modifier.semantics { contentDescription = label },
        )
        Text(text, style = LcdValue, color = colors.lcdInk)
    }
}
