package io.github.thomasguillot.whitenoise.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.thomasguillot.whitenoise.R
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.ui.plastc.LcdReadout
import io.github.thomasguillot.whitenoise.ui.plastc.LocalPlastc
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcKey
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcMotion
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcType
import io.github.thomasguillot.whitenoise.ui.plastc.QuietIconButton
import io.github.thomasguillot.whitenoise.ui.plastc.lcd
import io.github.thomasguillot.whitenoise.ui.plastc.rememberReducedMotion
import io.github.thomasguillot.whitenoise.ui.plastc.tick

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderMark()
                Spacer(Modifier.width(10.dp))
                Text("White Noise", style = AppTitle, color = colors.ink, modifier = Modifier.semantics { heading() })
            }
            QuietIconButton(icon = ImageVector.vectorResource(R.drawable.ic_tune), contentDescription = "Settings", onClick = { settingsOpen = true })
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
                TimerLcd(state.countdown)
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

private val LcdBleed = 6.dp

/**
 * The sleep timer's LCD while [countdown] runs. It ticks in (180ms, from a 2dp blur and a 4dp drop)
 * and fades out faster (120ms), holding its last reading as it goes but no longer announcing it.
 */
@Composable
private fun TimerLcd(countdown: String?) {
    val reduced = rememberReducedMotion()
    var held by remember { mutableStateOf("") }
    if (countdown != null && countdown != held) held = countdown
    AnimatedVisibility(
        visible = countdown != null,
        enter = EnterTransition.None,
        exit = ExitTransition.None,
        label = "timer",
    ) {
        val alpha by transition.animateFloat(
            transitionSpec = {
                val millis = if (targetState == EnterExitState.Visible) PlastcMotion.TICK_IN_MILLIS else PlastcMotion.TICK_OUT_MILLIS
                tween(millis, easing = PlastcMotion.EaseOut)
            },
            label = "alpha",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        // Leaving only fades, so the settle stays put once it has arrived.
        val settle by transition.animateFloat(
            transitionSpec = { tween(PlastcMotion.TICK_IN_MILLIS, easing = PlastcMotion.EaseOut) },
            label = "settle",
        ) { if (it == EnterExitState.PreEnter) 0f else 1f }
        LcdReadout(
            text = countdown ?: held,
            label = "Sleep timer",
            modifier = Modifier
                .tick(reduced, rise = PlastcMotion.TickRise, bleed = LcdBleed, alpha = { alpha }, settle = { settle })
                .testTag(TIMER_LCD_TAG)
                .then(if (countdown == null) Modifier.clearAndSetSemantics {} else Modifier),
        )
    }
}

private val MarkShape = RoundedCornerShape(10.dp)

/** The app's mark as a small `.lcd` window set into the housing. Decorative: the title names the app. */
@Composable
private fun HeaderMark() {
    Box(
        Modifier
            .size(32.dp)
            .lcd(MarkShape)
            .testTag(HEADER_MARK_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            ImageVector.vectorResource(R.drawable.ic_audio_lines),
            contentDescription = null,
            tint = LocalPlastc.current.lcdInk,
            modifier = Modifier.size(20.dp),
        )
    }
}

internal const val HEADER_MARK_TAG = "header-mark"
internal const val TIMER_LCD_TAG = "timer-lcd"
