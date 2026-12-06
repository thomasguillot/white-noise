package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val Pill = RoundedCornerShape(percent = 50)
private val CastFace = listOf(Face(Recipe.Cast))
private val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * Plastc's `.seg`: a latched channel in the well where the chosen option is the one raised part.
 * Choosing latches without travel. [label] sits above the channel, as the web settings do.
 *
 * Options share the channel equally while the longest label fits its share, then take their natural
 * widths, and only when even those overflow (large font scales) does the channel scroll sideways.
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
        Text(
            label,
            style = PlastcType.label,
            color = colors.ink,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .semantics { heading() },
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val labels = options.map(optionLabel)
            val padding = with(density) { SegmentPadding.roundToPx() * 2 }
            val gap = with(density) { Gap.roundToPx() }
            val natural = labels.map { text ->
                measurer.measure(text, PlastcType.label, maxLines = 1, softWrap = false).size.width + padding
            }
            val inner = constraints.maxWidth - with(density) { ChannelPadding.roundToPx() * 2 }
            val gaps = gap * (options.size - 1).coerceAtLeast(0)
            val fit = when {
                (natural.maxOrNull() ?: 0) * options.size + gaps <= inner -> Fit.Equal
                natural.sum() + gaps <= inner -> Fit.Natural
                else -> Fit.Scroll
            }
            val scroll = rememberScrollState()
            if (fit == Fit.Scroll) {
                val index = options.indexOf(selected)
                LaunchedEffect(index, inner) {
                    if (index < 0) return@LaunchedEffect
                    val start = natural.take(index).sum() + gap * index
                    scroll.scrollTo((start - (inner - natural[index]) / 2).coerceAtLeast(0))
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .latched(Pill)
                    .padding(horizontal = ChannelPadding)
                    .then(if (fit == Fit.Scroll) Modifier.horizontalScroll(scroll) else Modifier)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(Gap),
            ) {
                options.forEachIndexed { i, option ->
                    Segment(
                        text = labels[i],
                        chosen = option == selected,
                        onClick = { if (option != selected) onSelect(option) },
                        modifier = when (fit) {
                            Fit.Equal -> Modifier.weight(1f)
                            Fit.Natural -> Modifier.weight(natural[i].toFloat())
                            Fit.Scroll -> Modifier.widthIn(min = 48.dp)
                        },
                    )
                }
            }
        }
    }
}

private enum class Fit { Equal, Natural, Scroll }

private val ChannelPadding = 3.dp
private val SegmentPadding = 6.dp
private val Gap = 2.dp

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
    val inked by animateFloatAsState(
        targetValue = if (chosen) 1f else 0f,
        animationSpec = tween(120, easing = CssEase),
        label = "ink",
    )
    // Blending the endpoints rather than animating the colour lets a theme switch land in one frame.
    val ink = lerp(colors.ink2, colors.ink, inked)
    Box(
        modifier
            .fillMaxHeight()
            .selectable(chosen, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 3.dp)
            .focusRing(Pill, colors.ink, focused, offset = (-2).dp)
            .blend(Pill, 1f, CastFace) { cast }
            .padding(horizontal = SegmentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = PlastcType.label, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
    }
}
