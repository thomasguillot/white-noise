package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * A `.btn-quiet .btn-icon`: no body at rest, `ink-2` glyph, and a `housing-down` press under
 * `--k-pressed` while held. The target is 48dp; the pressed disc is the web's 42.
 */
@Composable
fun QuietIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalPlastc.current
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val press: State<Float> = animatePress(pressed)
    val faces = remember(colors) { listOf(Face(Recipe.Pressed, SolidColor(colors.housingDown))) }

    Box(
        modifier
            .size(48.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .focusRing(CircleShape, colors.ink, focused)
                .travel(reduced, drop = { press.value }, press = { press.value })
                .blend(CircleShape, 1f, faces) { press.value },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = colors.ink2, modifier = Modifier.size(20.dp))
        }
    }
}
