package io.github.thomasguillot.whitenoise.ui.plastc

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object PlastcMotion {
    val EaseOut: Easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    const val PRESS_DOWN_MILLIS = 80
    const val PRESS_UP_MILLIS = 160
    const val LATCH_MILLIS = 160
    const val PRESS_SCALE = 0.985f
    val PressDrop: Dp = 1.dp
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
