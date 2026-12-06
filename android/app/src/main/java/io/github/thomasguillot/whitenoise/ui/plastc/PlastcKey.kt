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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.thomasguillot.whitenoise.R
import kotlin.math.hypot
import kotlin.math.max

private const val KEY_DEPTH = 1.7f
private val MaxKeySize = 280.dp

/**
 * The round Plastc `.key` that plays and pauses. Stopped, it stands raised on its cap; playing, it
 * latches 1dp down into the well. Pressing it drops and shrinks it either way. The play glyph is pressed
 * into the raised cap; the pause glyph stands proud of the latched well.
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
        Glyph(latch = { latch }, reduced = reduced, side = size)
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

private const val INK = 0.4f

/** The play triangle's area centroid in its viewport, so the ink, not the box, sits on the key's centre. */
private val PlayInkCentre = Offset(466.8f, 477f)

/** A Material Symbol's path, its ink [INK] of the box tall, with [anchor] (viewport units) on the box's centre. */
private data class GlyphShape(val glyph: Path, val anchor: Offset) : Shape {
    private val ink = glyph.getBounds().height

    /**
     * The dp size of one viewport unit on a key [side] across. [side] must be the size the shape is drawn at:
     * the edge depth is fixed at composition while the outline scales with the measured size, which match
     * because the glyph fills the key's fixed-size box.
     */
    fun unit(side: Dp): Float = INK * side.value / ink

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val scale = INK * size.minDimension / ink
        val path = Path().apply {
            addPath(glyph, -anchor)
            transform(Matrix().apply { scale(scale, scale) })
            translate(size.center)
        }
        return Outline.Generic(path)
    }
}

/** The vector's paths in viewport units, following group translations (the Material Symbols' -960 y origin). */
private fun ImageVector.glyphPath(): Path = Path().also { root.addTo(it, Offset.Zero) }

private fun VectorGroup.addTo(out: Path, offset: Offset) {
    forEach { node ->
        when (node) {
            is VectorGroup -> node.addTo(out, offset + Offset(node.translationX, node.translationY))
            is VectorPath -> out.addPath(node.pathData.toPath(), offset)
        }
    }
}

/**
 * Both glyphs, crossfaded on the latch through a 2dp blur so one reads as turning into the other.
 * [latch] is read at draw time, so the crossfade only redraws.
 */
@Composable
private fun Glyph(latch: () -> Float, reduced: Boolean, side: Dp) {
    val play = ImageVector.vectorResource(R.drawable.ic_play_arrow)
    val pause = ImageVector.vectorResource(R.drawable.ic_pause)
    val shapes = remember(play, pause) {
        val bars = pause.glyphPath()
        GlyphShape(play.glyphPath(), PlayInkCentre) to GlyphShape(bars, bars.getBounds().center)
    }
    Box(Modifier.fillMaxSize().tick(reduced, alpha = { 1f - latch() }).debossed(shapes.first, shapes.first.unit(side)))
    Box(Modifier.fillMaxSize().tick(reduced, alpha = latch).embossed(shapes.second, shapes.second.unit(side)))
}
