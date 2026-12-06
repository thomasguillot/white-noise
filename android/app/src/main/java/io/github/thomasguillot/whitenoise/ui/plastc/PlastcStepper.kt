package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.thomasguillot.whitenoise.R
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt

private val LcdShape = RoundedCornerShape(10.dp)
private val KeyBody = 42.dp
private val KeyTarget = 48.dp
private val Bleed = (KeyTarget - KeyBody) / 2
private val Gap = 12.dp - Bleed

private val StepValue = TextStyle(
    fontFamily = PlastcType.GeistMono,
    fontWeight = FontWeight.SemiBold,
    fontSize = 17.sp,
    lineHeight = 17.sp,
    fontFeatureSettings = "tnum",
    textAlign = TextAlign.Center,
    lineHeightStyle = CenteredLeading,
)

/**
 * A stepper on an LCD: a raised round minus key, a recessed `.lcd` showing the chosen option, and a
 * raised round plus key, the web's `.btn .btn-icon` either side of a 40dp window. [label] sits above,
 * as the web settings do.
 *
 * At either end the key that can go no further takes Plastc's disabled grammar (no body, a dashed
 * outline, `ink-off` glyph) and stops answering presses, but stays in the focus order so focus is not
 * lost when the last step disables the key under the finger or D-pad. The LCD is a range for
 * accessibility services, so TalkBack's swipe up and down steps through [options].
 *
 * A value chosen by tapping a key ticks in (Plastc's 180ms fade from a 2dp blur and a 4dp drop); one
 * chosen from a keyboard, D-pad or accessibility service shows at once.
 */
@Composable
fun <T> PlastcStepper(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPlastc.current
    val index = options.indexOf(selected)
    val last = options.lastIndex
    val text = optionLabel(selected)
    val reduced = rememberReducedMotion()
    val inputMode = LocalInputModeManager.current
    val tick = remember { Animatable(1f) }
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (!tapped) return@LaunchedEffect
        tapped = false
        if (tick.isRunning) return@LaunchedEffect
        tick.snapTo(0f)
        tick.animateTo(1f, tween(PlastcMotion.TICK_IN_MILLIS, easing = PlastcMotion.EaseOut))
    }
    val step = { to: Int ->
        tapped = inputMode.inputMode == InputMode.Touch
        onSelect(options[to])
    }
    Column(modifier) {
        Text(
            label,
            style = PlastcType.label,
            color = colors.ink,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .semantics { heading() },
        )
        Row(
            Modifier
                .bleed(Bleed)
                .fillMaxWidth()
                .heightIn(min = KeyTarget),
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepKey(ImageVector.vectorResource(R.drawable.ic_remove), decreaseDescription, enabled = index > 0) { step(index - 1) }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .lcd(LcdShape)
                    .semantics(mergeDescendants = true) {
                        contentDescription = label
                        stateDescription = text
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = index.toFloat(),
                            range = 0f..last.toFloat(),
                            steps = max(options.size - 2, 0),
                        )
                        setProgress { target ->
                            val next = target.roundToInt().coerceIn(0, last)
                            if (next != index) onSelect(options[next])
                            true
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tightSpaces(text),
                    style = StepValue,
                    color = colors.lcdInk,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.tick(reduced, rise = PlastcMotion.TickRise, alpha = { tick.value }),
                )
            }
            StepKey(ImageVector.vectorResource(R.drawable.ic_add), increaseDescription, enabled = index < last) { step(index + 1) }
        }
    }
}

/** Geist Mono's full-width space splits "2 h" into two words; the web's `word-spacing: -0.3em`, as a span. */
private fun tightSpaces(text: String): AnnotatedString = buildAnnotatedString {
    text.forEach { c ->
        if (c == ' ') withStyle(SpanStyle(letterSpacing = (-0.3).em)) { append(c) } else append(c)
    }
}

/** Widens the content by [x] each side, so 48dp targets keep their 42dp discs flush with the column. */
private fun Modifier.bleed(x: Dp): Modifier = layout { measurable, constraints ->
    val edge = x.roundToPx()
    val wide = constraints.copy(
        minWidth = constraints.minWidth + edge * 2,
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + edge * 2 else Constraints.Infinity,
    )
    val placeable = measurable.measure(wide)
    layout(placeable.width - edge * 2, placeable.height) { placeable.place(-edge, 0) }
}

@Composable
private fun StepKey(glyph: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalPlastc.current
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val press by animatePress(pressed && enabled)
    val body by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = tween(PlastcMotion.PRESS_UP_MILLIS, easing = PlastcMotion.EaseOut),
        label = "body",
    )
    val ink = lerp(colors.inkOff, colors.ink, body)
    val faces = remember { listOf(Face(Recipe.Raised), Face(Recipe.Pressed)) }

    Box(
        Modifier
            .size(KeyTarget)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                if (enabled) onClick()
            }
            .semantics {
                contentDescription = description
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(KeyBody)
                .focusRing(CircleShape, colors.ink, focused)
                .travel(reduced, drop = { press }, press = { press })
                .blend(CircleShape, 1f, faces) { i -> body * if (i == 0) 1f - press else press }
                .dashedRing(colors.inkOff.copy(alpha = 0.6f)) { 1f - body },
            contentAlignment = Alignment.Center,
        ) {
            Icon(glyph, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        }
    }
}

/** Plastc's disabled outline: a 1dp dashed circle inside the bounds, its dashes spaced evenly round it. */
private fun Modifier.dashedRing(color: Color, alpha: () -> Float): Modifier = drawWithCache {
    val width = 1.dp.toPx()
    val diameter = size.minDimension - width
    val circumference = (PI * diameter).toFloat()
    val cycle = circumference / max((circumference / (6.dp.toPx())).roundToInt(), 1)
    val stroke = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(cycle / 2f, cycle / 2f)))
    val outline = CircleShape.createOutline(Size(diameter, diameter), layoutDirection, this)
    onDrawWithContent {
        val a = alpha()
        if (a > 0f) translate(width / 2f, width / 2f) { drawOutline(outline, color, alpha = a, style = stroke) }
        drawContent()
    }
}
