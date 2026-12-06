package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlin.math.hypot
import kotlin.math.max

private const val KEY_DEPTH = 1.7f
private val MaxKeySize = 280.dp

/**
 * The round Plastc `.key` that plays and pauses. Stopped, it stands raised on its cap; playing, it
 * latches 1dp down into the well. Pressing it drops and shrinks it either way.
 */
@Composable
fun PlastcKey(playing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalPlastc.current
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val press by animatePress(pressed)
    val latch by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(PlastcMotion.LATCH_MILLIS, easing = PlastcMotion.EaseOut),
        label = "latch",
    )
    val drop by animateFloatAsState(
        targetValue = if (pressed || playing) 1f else 0f,
        animationSpec = tween(if (pressed) PlastcMotion.PRESS_DOWN_MILLIS else PlastcMotion.PRESS_UP_MILLIS, easing = PlastcMotion.EaseOut),
        label = "drop",
    )

    val faces = remember(colors) {
        listOf(
            Face(Recipe.Raised, KeyCap(colors.housingUp, colors.housing, colors.housingDown)),
            Face(Recipe.Pressed),
            Face(Recipe.Latched),
        )
    }
    val window = LocalWindowInfo.current.containerDpSize
    val size = min(min(window.width, window.height) * 0.6f, MaxKeySize)

    Box(
        modifier
            .size(size)
            .focusRing(CircleShape, colors.ink, focused)
            .travel(reduced, drop = { drop }, press = { press })
            .blend(CircleShape, KEY_DEPTH, faces) { i ->
                when (i) {
                    0 -> (1f - latch) * (1f - press)
                    1 -> (1f - latch) * press
                    else -> latch
                }
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (playing) "Pause" else "Play"
                stateDescription = if (playing) "Playing" else "Stopped"
            },
    ) {
        Glyph(playing, colors.ink, Modifier.fillMaxSize())
    }
}

/** `.key`'s cap: `radial-gradient(circle at 50% 30%, housing-up, housing 55%, housing-down)`, sized to the farthest corner. */
private data class KeyCap(val up: Color, val mid: Color, val down: Color) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val centre = Offset(size.width / 2f, size.height * 0.3f)
        val radius = hypot(max(centre.x, size.width - centre.x), max(centre.y, size.height - centre.y))
        return RadialGradientShader(centre, radius, listOf(up, mid, down), listOf(0f, 0.55f, 1f))
    }
}

private val PlayPath = PathParser()
    .parsePathString("M7 5.2v13.6a1.2 1.2 0 0 0 1.82 1.03l11.1-6.8a1.2 1.2 0 0 0 0-2.06L8.82 4.17A1.2 1.2 0 0 0 7 5.2z")
    .toPath()

private val PausePath = Path().apply {
    addRoundRect(RoundRect(5.5f, 4.5f, 10.1f, 19.5f, CornerRadius(1.3f)))
    addRoundRect(RoundRect(13.9f, 4.5f, 18.5f, 19.5f, CornerRadius(1.3f)))
}

/** The web key's 24-unit glyphs at 30% of the key; the play triangle sits 5% of its box right to look centred. */
@Composable
private fun Glyph(playing: Boolean, color: Color, modifier: Modifier) {
    Box(
        modifier.drawWithCache {
            val box = size.width * 0.3f
            val unit = box / 24f
            val nudge = if (playing) 0f else box * 0.05f
            val left = (size.width - box) / 2f + nudge
            val top = (size.height - box) / 2f
            val path = if (playing) PausePath else PlayPath
            onDrawBehind {
                translate(left, top) {
                    scale(unit, pivot = Offset.Zero) { drawPath(path, color) }
                }
            }
        },
    )
}
