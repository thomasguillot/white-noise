package io.github.thomasguillot.whitenoise.ui.plastc

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

object PlastcMotion {
    val EaseOut: Easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    const val PRESS_DOWN_MILLIS = 80
    const val PRESS_UP_MILLIS = 160
    const val LATCH_MILLIS = 160
    const val PRESS_SCALE = 0.985f
    val PressDrop: Dp = 1.dp
    const val TICK_IN_MILLIS = 180
    const val TICK_OUT_MILLIS = 120
    val TickBlur: Dp = 2.dp
    val TickRise: Dp = 4.dp
}

/**
 * True when the system's animator duration scale is 0 ("Remove animations"). Parts then skip the
 * press drop and shrink but keep their colour and shadow changes.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var reduced by remember(resolver) { mutableStateOf(resolver.animationsRemoved()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = resolver.animationsRemoved()
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        reduced = resolver.animationsRemoved()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

private fun ContentResolver.animationsRemoved(): Boolean =
    Settings.Global.getFloat(this, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** 0 up, 1 held down: down in 80 ms, back up in 160 ms. */
@Composable
internal fun animatePress(pressed: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (pressed) 1f else 0f,
    animationSpec = tween(if (pressed) PlastcMotion.PRESS_DOWN_MILLIS else PlastcMotion.PRESS_UP_MILLIS, easing = PlastcMotion.EaseOut),
    label = "press",
)

/** The 1px drop and 0.985 shrink of a press, read at draw time. Reduced motion keeps the part still. */
internal fun Modifier.travel(reduced: Boolean, drop: () -> Float, press: () -> Float): Modifier =
    if (reduced) {
        this
    } else {
        graphicsLayer {
            translationY = drop() * PlastcMotion.PressDrop.toPx()
            val scale = 1f - (1f - PlastcMotion.PRESS_SCALE) * press()
            scaleX = scale
            scaleY = scale
        }
    }

/** Plastc's focus token: a 2dp ring in [color] drawn [offset] outside [shape] (inside when negative). */
internal fun Modifier.focusRing(shape: Shape, color: Color, focused: Boolean, offset: Dp = 3.dp): Modifier =
    drawWithCache {
        val width = 2.dp.toPx()
        val grow = offset.toPx() + width / 2f
        val outline = shape.createOutline(Size(size.width + grow * 2f, size.height + grow * 2f), layoutDirection, this)
        onDrawWithContent {
            drawContent()
            if (focused) translate(-grow, -grow) { drawOutline(outline, color, style = Stroke(width)) }
        }
    }

/** One frame of Plastc's tick-in: the layer's opacity, its CSS `blur()` and how far below its rest it sits. */
internal data class TickFrame(val alpha: Float, val blur: Dp, val drop: Dp)

/**
 * [alpha] is the layer's opacity; [settle] runs 0 to 1 as it arrives, taking the 2dp blur and the [rise]
 * drop away with it. Reduced motion keeps the fade alone.
 */
internal fun tickFrame(alpha: Float, settle: Float, reduced: Boolean, rise: Dp = 0.dp): TickFrame {
    val away = 1f - settle.coerceIn(0f, 1f)
    return if (reduced) {
        TickFrame(alpha.coerceIn(0f, 1f), 0.dp, 0.dp)
    } else {
        TickFrame(alpha.coerceIn(0f, 1f), PlastcMotion.TickBlur * away, rise * away)
    }
}

/**
 * [tickFrame] on a layer, read at draw time. The blur needs API 31; below it the layer only fades and drops.
 * A fading or blurred layer draws into a buffer its own size, so [bleed] widens the layer that far past the
 * content on every side, without moving the layout, to keep outer shadows, lips and the blur's halo.
 */
internal fun Modifier.tick(
    reduced: Boolean,
    rise: Dp = 0.dp,
    bleed: Dp = 0.dp,
    alpha: () -> Float,
    settle: () -> Float = alpha,
): Modifier = outset(bleed)
    .graphicsLayer {
        val frame = tickFrame(alpha(), settle(), reduced, rise)
        this.alpha = frame.alpha
        translationY = frame.drop.toPx()
        // A filter blur's sigma is its length; a box-shadow blur's is half of it, which is what cssBlurToRadius takes.
        val radius = cssBlurToRadius(frame.blur.value * 2f, density).toPx()
        renderEffect = if (Build.VERSION.SDK_INT >= 31 && frame.alpha > 0f && radius > 0f) {
            BlurEffect(radius, radius, TileMode.Decal)
        } else {
            null
        }
    }
    .padding(bleed)

/** Grows what follows by [x] on every side while reporting the original size, so the layout does not move. */
private fun Modifier.outset(x: Dp): Modifier = if (x == 0.dp) {
    this
} else {
    layout { measurable, constraints ->
        val edge = x.roundToPx()
        val placeable = measurable.measure(constraints.offset(edge * 2, edge * 2))
        layout(placeable.width - edge * 2, placeable.height - edge * 2) { placeable.place(-edge, -edge) }
    }
}
