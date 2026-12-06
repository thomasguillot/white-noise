package io.github.thomasguillot.whitenoise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.ui.plastc.LcdReadout
import io.github.thomasguillot.whitenoise.ui.plastc.LocalPlastc
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcKey
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcType
import io.github.thomasguillot.whitenoise.ui.plastc.QuietIconButton

data class NoiseUiState(val playing: Boolean, val settings: Settings, val countdown: String?)

private val AppTitle = TextStyle(
    fontFamily = PlastcType.Geist,
    fontWeight = FontWeight.Bold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.01).em,
)

/**
 * The player: the key in the middle of the housing, the sleep timer's LCD under it while a timer
 * runs, and the settings sheet behind the sliders button. The LCD's row is reserved even when empty
 * so the key does not move when a timer starts or ends; as on the web, that leaves the key a little
 * above the middle.
 */
@Composable
fun NoiseScreen(
    state: NoiseUiState,
    onToggle: () -> Unit,
    onSound: (Sound) -> Unit,
    onTimer: (SleepTimer) -> Unit,
    onAppearance: (Appearance) -> Unit,
) {
    val colors = LocalPlastc.current
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.housing)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 13.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("White Noise", style = AppTitle, color = colors.ink, modifier = Modifier.semantics { heading() })
            QuietIconButton(icon = Sliders, contentDescription = "Settings", onClick = { settingsOpen = true })
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PlastcKey(playing = state.playing, onClick = onToggle)
            Box(
                Modifier
                    .padding(top = 32.dp)
                    .heightIn(min = LcdRow),
                contentAlignment = Alignment.TopCenter,
            ) {
                state.countdown?.let { LcdReadout(text = it, label = "Sleep timer") }
            }
        }
    }

    if (settingsOpen) {
        SettingsSheet(
            settings = state.settings,
            onSound = onSound,
            onTimer = onTimer,
            onAppearance = onAppearance,
            onDismiss = { settingsOpen = false },
        )
    }
}

private val LcdRow = 48.dp

internal val Sliders: ImageVector = ImageVector.Builder("Sliders", 24.dp, 24.dp, 24f, 24f).path(
    fill = null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 1.8f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
) {
    moveTo(4f, 7f)
    lineTo(13f, 7f)
    moveTo(17f, 7f)
    lineTo(20f, 7f)
    moveTo(4f, 17f)
    lineTo(7f, 17f)
    moveTo(11f, 17f)
    lineTo(20f, 17f)
    moveTo(17f, 7f)
    arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13f, 7f)
    arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17f, 7f)
    moveTo(11f, 17f)
    arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7f, 17f)
    arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11f, 17f)
}.build()
