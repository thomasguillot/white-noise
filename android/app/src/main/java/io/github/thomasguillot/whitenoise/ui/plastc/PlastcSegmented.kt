package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val Pill = RoundedCornerShape(percent = 50)
private val CastFace = listOf(Face(Recipe.Cast))
private val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * Plastc's `.seg`: a latched channel in the well where the chosen option is the one raised part.
 * Choosing latches without travel. [label] sits above the channel, as the web settings do.
 */
@Composable
fun <T> PlastcSegmented(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPlastc.current
    Column(modifier) {
        Text(label, style = PlastcType.label, color = colors.ink, modifier = Modifier.padding(bottom = 8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .latched(Pill)
                .padding(horizontal = 3.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { option ->
                Segment(
                    text = optionLabel(option),
                    chosen = option == selected,
                    onClick = { if (option != selected) onSelect(option) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Segment(text: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalPlastc.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val cast by animateFloatAsState(
        targetValue = if (chosen) 1f else 0f,
        animationSpec = tween(PlastcMotion.LATCH_MILLIS, easing = PlastcMotion.EaseOut),
        label = "chosen",
    )
    val ink by animateColorAsState(
        targetValue = if (chosen) colors.ink else colors.ink2,
        animationSpec = tween(120, easing = CssEase),
        label = "ink",
    )
    Box(
        modifier
            .fillMaxHeight()
            .selectable(chosen, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 3.dp)
            .focusRing(Pill, colors.ink, focused, offset = (-2).dp)
            .blend(Pill, 1f, CastFace) { cast }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = PlastcType.label, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
    }
}
