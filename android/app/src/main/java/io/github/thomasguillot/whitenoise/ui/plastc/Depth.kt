package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** A part you press: the cast body under `--k-raised`. */
fun Modifier.raised(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Raised, shape, depth)

/** A raised part held down mid-press: `housing` under `--k-pressed`. */
fun Modifier.pressed(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Pressed, shape, depth)

/** A part latched down, or a selector channel: `well` under `--k-latched`. */
fun Modifier.latched(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Latched, shape, depth)

/** A part that holds input or output: `housing-down` under `--k-recessed`. */
fun Modifier.recessed(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Recessed, shape, depth)

/** The chosen item inside a latched channel: a `--k-cast` body with the light `.seg` shadow. */
fun Modifier.cast(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Cast, shape, depth)

/** An overlay (sheet, dialog, menu): `housing-up` under `--k-float`. */
fun Modifier.float(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Float, shape, depth)

/** A recessed readout window: the `.lcd` glass and its inner shadow. */
fun Modifier.lcd(shape: Shape, depth: Float = 1f): Modifier = this then DepthElement(Recipe.Lcd, shape, depth)

internal enum class Recipe { Raised, Pressed, Latched, Recessed, Cast, Float, Lcd }

/** One CSS `box-shadow` layer, in CSS px (1px = 1dp). */
internal data class Layer(
    val inset: Boolean,
    val x: Float,
    val y: Float,
    val blur: Float,
    val spread: Float,
    val color: Color,
)

private fun outer(x: Float, y: Float, blur: Float, spread: Float, color: Color) = Layer(false, x, y, blur, spread, color)

private fun inset(x: Float, y: Float, blur: Float, spread: Float, color: Color) = Layer(true, x, y, blur, spread, color)

/** The recipe's layers in CSS order, first on top. `d` is `--k-depth`. */
internal fun Recipe.layers(c: PlastcColors, d: Float = 1f): List<Layer> = when (this) {
    Recipe.Raised -> listOf(
        inset(0f, 1f, 0f, 0f, c.highlight(0.85f)),
        inset(0f, -1f, 0f, 0f, c.shadow(0.07f)),
        outer(0f, 1f, 1f, 0f, c.shadow(0.16f)),
        outer(0f, 2f * d, 4f * d, -1f * d, c.shadow(0.12f)),
        outer(2f * d, 7f * d, 16f * d, -4f * d, c.shadow(0.2f)),
        outer(-3f * d, -3f * d, 8f * d, 0f, c.highlight(0.55f)),
    )
    Recipe.Pressed -> listOf(
        inset(0f, 2f * d, 6f * d, 0f, c.shadow(0.38f)),
        inset(0f, 1f, 1f, 0f, c.shadow(0.26f)),
        outer(0f, 1f, 0f, 0f, c.highlight(0.7f)),
    )
    Recipe.Latched -> listOf(
        inset(0f, 3f * d, 8f * d, 0f, c.shadow(0.42f)),
        inset(0f, 1f, 2f, 0f, c.shadow(0.3f)),
        outer(0f, 1f, 0f, 0f, c.highlight(0.9f)),
    )
    Recipe.Recessed -> listOf(
        inset(0f, 0f, 0f, 1f, c.edge),
        inset(0f, 1f, 2f, 0f, c.shadow(0.14f)),
        inset(1f * d, 3f * d, 7f * d, -2f * d, c.shadow(0.16f)),
        outer(0f, 1f, 0f, 0f, c.highlight(0.8f)),
    )
    Recipe.Cast -> listOf(
        inset(0f, 1f, 0f, 0f, c.highlight(0.85f)),
        outer(0f, 1f, 1f, 0f, c.shadow(0.14f)),
        outer(0f, 2f, 5f, -1f, c.shadow(0.16f)),
    )
    Recipe.Float -> listOf(
        inset(0f, 1f, 0f, 0f, c.highlight(0.8f)),
        outer(0f, 0f, 0f, 1f, c.shadow(0.08f)),
        outer(0f, 2f, 4f, 0f, c.shadow(0.08f)),
        outer(0f, 12f, 28f, -6f, c.shadow(0.22f)),
        outer(0f, 32f, 64f, -24f, c.shadow(0.28f)),
    )
    Recipe.Lcd -> listOf(
        inset(0f, 0f, 0f, 1f, Color.Black.copy(alpha = 0.14f)),
        inset(0f, 2f, 3f, 0f, Color.Black.copy(alpha = 0.22f)),
        inset(0f, 6f, 14f, -6f, Color.Black.copy(alpha = 0.25f)),
        outer(0f, 1f, 0f, 0f, c.highlight(0.8f)),
    )
}

/** The `--k-cast` body: `linear-gradient(180deg, housing-up, housing 70%, housing-down)`. */
fun PlastcColors.castBrush(): Brush = Brush.verticalGradient(0f to housingUp, 0.7f to housing, 1f to housingDown)

internal fun Recipe.body(c: PlastcColors): List<Brush> = when (this) {
    Recipe.Raised, Recipe.Cast -> listOf(c.castBrush())
    Recipe.Pressed -> listOf(SolidColor(c.housing))
    Recipe.Latched -> listOf(SolidColor(c.well))
    Recipe.Recessed -> listOf(SolidColor(c.housingDown))
    Recipe.Float -> listOf(SolidColor(c.housingUp))
    Recipe.Lcd -> listOf(
        SolidColor(c.lcd),
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.06f), 0.4f to Color.Transparent),
    )
}

/**
 * CSS blurs with sigma = blur / 2; Android's BlurMaskFilter, which Compose shadows use,
 * turns a radius into sigma = 0.57735 * radius + 0.5 (device px), so convert to keep the CSS falloff.
 */
internal fun cssBlurToRadius(blur: Float, density: Float): Dp {
    val sigma = blur * density / 2f
    if (sigma <= 0.5f) return 0.dp
    return ((sigma - 0.5f) / 0.57735f / density).dp
}

private data class DepthElement(
    val recipe: Recipe,
    val shape: Shape,
    val depth: Float,
) : ModifierNodeElement<DepthNode>() {
    override fun create() = DepthNode(recipe, shape, depth)

    override fun update(node: DepthNode) = node.update(recipe, shape, depth)

    override fun InspectorInfo.inspectableProperties() {
        name = recipe.name.lowercase()
        properties["shape"] = shape
        properties["depth"] = depth
    }
}

private data class PaintKey(
    val recipe: Recipe,
    val shape: Shape,
    val depth: Float,
    val colors: PlastcColors,
    val density: Float,
)

private class DepthNode(
    private var recipe: Recipe,
    private var shape: Shape,
    private var depth: Float,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var key: PaintKey? = null
    private var below: List<Painter> = emptyList()
    private var above: List<Painter> = emptyList()
    private var bodies: List<Brush> = emptyList()
    private var outline: Outline? = null
    private var outlineSize = Size.Unspecified
    private var outlineDirection: LayoutDirection? = null

    fun update(recipe: Recipe, shape: Shape, depth: Float) {
        if (recipe == this.recipe && shape == this.shape && depth == this.depth) return
        if (shape != this.shape) outline = null
        this.recipe = recipe
        this.shape = shape
        this.depth = depth
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        prepare(currentValueOf(LocalPlastc), density)
        below.forEach { with(it) { draw(size) } }
        val outline = outlineFor(size, layoutDirection, this)
        bodies.forEach { drawOutline(outline, it) }
        above.forEach { with(it) { draw(size) } }
        drawContent()
    }

    private fun prepare(colors: PlastcColors, density: Float) {
        val next = PaintKey(recipe, shape, depth, colors, density)
        if (next == key) return
        key = next
        val shadows = requireGraphicsContext().shadowContext
        // CSS paints the first shadow on top, so each group draws back to front.
        val layers = recipe.layers(colors, depth).asReversed()
        below = layers.filterNot { it.inset }.map { shadows.createDropShadowPainter(shape, it.toShadow(density)) }
        above = layers.filter { it.inset }.map { shadows.createInnerShadowPainter(shape, it.toShadow(density)) }
        bodies = recipe.body(colors)
    }

    private fun outlineFor(size: Size, direction: LayoutDirection, scope: ContentDrawScope): Outline {
        val cached = outline
        if (cached != null && size == outlineSize && direction == outlineDirection) return cached
        return shape.createOutline(size, direction, scope).also {
            outline = it
            outlineSize = size
            outlineDirection = direction
        }
    }
}

private fun Layer.toShadow(density: Float) = Shadow(
    radius = cssBlurToRadius(blur, density),
    color = color,
    spread = spread.dp,
    offset = DpOffset(x.dp, y.dp),
)
