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

/**
 * A glyph pressed into a part: `ink` with the web key's deboss filter (a shaded inner edge, a soft dark
 * rim outside the top left, a hard highlight lip outside the bottom right). [depth] is the size in dp of
 * one of the glyph's viewport units, so the edges scale with the glyph as the web's filter does.
 */
fun Modifier.debossed(shape: Shape, depth: Float): Modifier = this then DepthElement(Recipe.Deboss, shape, depth)

/**
 * A glyph standing proud of a part, the opposite of [debossed] under Plastc's top-left light: `ink` with a
 * hard specular edge inside its top left, a faint shade inside its bottom right (which carries the effect in
 * the dark theme, where the highlight is lost on light ink) and a soft shadow outside its bottom right.
 * [depth] as for [debossed].
 */
fun Modifier.embossed(shape: Shape, depth: Float): Modifier = this then DepthElement(Recipe.Emboss, shape, depth)

internal enum class Recipe { Raised, Pressed, Latched, Recessed, Cast, Float, Lcd, Deboss, Emboss }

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
    Recipe.Deboss -> listOf(
        inset(4f * d, 4.5f * d, 6f * d, 0f, c.shadow(0.16f)),
        outer(-4f * d, -4.5f * d, 6f * d, 0f, c.shadow(0.18f)),
        outer(4f * d, 4.5f * d, 0f, 0f, c.highlight(0.8f)),
    )
    Recipe.Emboss -> listOf(
        inset(5f * d, 5f * d, 0f, 0f, c.highlight(0.85f)),
        inset(-5f * d, -5f * d, 3f * d, 0f, c.shadow(0.08f)),
        outer(5f * d, 5f * d, 5f * d, 0f, c.shadow(0.22f)),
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
    Recipe.Deboss, Recipe.Emboss -> listOf(SolidColor(c.ink))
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

/** A recipe on one shape, with its body swapped for [body] when given (the `.key` cap, a quiet button's `housing-down`). */
internal data class Face(val recipe: Recipe, val body: Brush? = null)

/**
 * Stacks [faces] on one shape, each at the opacity [weight] returns for its index. [weight] is read at
 * draw time, so animating it only redraws. Weights should sum to at most 1: bodies blend as a weighted
 * average drawn at the total, so a full set of weights crossfades without the background showing through.
 */
internal fun Modifier.blend(shape: Shape, depth: Float, faces: List<Face>, weight: (Int) -> Float): Modifier =
    this then DepthElement(faces, shape, depth, weight)

private data class DepthElement(
    val faces: List<Face>,
    val shape: Shape,
    val depth: Float,
    val weight: ((Int) -> Float)?,
) : ModifierNodeElement<DepthNode>() {
    constructor(recipe: Recipe, shape: Shape, depth: Float) : this(listOf(Face(recipe)), shape, depth, null)

    override fun create() = DepthNode(faces, shape, depth, weight)

    override fun update(node: DepthNode) = node.update(faces, shape, depth, weight)

    override fun InspectorInfo.inspectableProperties() {
        name = faces.joinToString("+") { it.recipe.name.lowercase() }
        properties["shape"] = shape
        properties["depth"] = depth
    }
}

private data class PaintKey(
    val faces: List<Face>,
    val shape: Shape,
    val depth: Float,
    val colors: PlastcColors,
    val density: Float,
)

private class FacePaint(val below: List<Painter>, val bodies: List<Brush>, val above: List<Painter>)

private class DepthNode(
    private var faces: List<Face>,
    private var shape: Shape,
    private var depth: Float,
    private var weight: ((Int) -> Float)?,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var key: PaintKey? = null
    private var paints: List<FacePaint> = emptyList()
    private var weights = FloatArray(faces.size)
    private var outline: Outline? = null
    private var outlineSize = Size.Unspecified
    private var outlineDirection: LayoutDirection? = null

    fun update(faces: List<Face>, shape: Shape, depth: Float, weight: ((Int) -> Float)?) {
        this.weight = weight
        if (faces == this.faces && shape == this.shape && depth == this.depth) {
            invalidateDraw()
            return
        }
        if (shape != this.shape) outline = null
        if (faces.size != this.faces.size) weights = FloatArray(faces.size)
        this.faces = faces
        this.shape = shape
        this.depth = depth
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        prepare(currentValueOf(LocalPlastc), density)
        var total = 0f
        for (i in weights.indices) {
            weights[i] = weight?.invoke(i)?.coerceIn(0f, 1f) ?: 1f
            total += weights[i]
        }
        paints.forEachIndexed { i, paint ->
            if (weights[i] > 0f) paint.below.forEach { with(it) { draw(size, weights[i]) } }
        }
        val outline = outlineFor(size, layoutDirection, this)
        var seen = 0f
        paints.forEachIndexed { i, paint ->
            val w = weights[i]
            if (w > 0f) {
                val alpha = if (seen == 0f) total.coerceAtMost(1f) else w / (seen + w)
                seen += w
                paint.bodies.forEach { drawOutline(outline, it, alpha) }
            }
        }
        paints.forEachIndexed { i, paint ->
            if (weights[i] > 0f) paint.above.forEach { with(it) { draw(size, weights[i]) } }
        }
        drawContent()
    }

    private fun prepare(colors: PlastcColors, density: Float) {
        val next = PaintKey(faces, shape, depth, colors, density)
        if (next == key) return
        key = next
        val shadows = requireGraphicsContext().shadowContext
        paints = faces.map { face ->
            // CSS paints the first shadow on top, so each group draws back to front.
            val layers = face.recipe.layers(colors, depth).asReversed()
            FacePaint(
                below = layers.filterNot { it.inset }.map { shadows.createDropShadowPainter(shape, it.toShadow(density)) },
                bodies = face.body?.let(::listOf) ?: face.recipe.body(colors),
                above = layers.filter { it.inset }.map { shadows.createInnerShadowPainter(shape, it.toShadow(density)) },
            )
        }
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
