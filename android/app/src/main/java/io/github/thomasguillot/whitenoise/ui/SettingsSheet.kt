package io.github.thomasguillot.whitenoise.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.net.toUri
import io.github.thomasguillot.whitenoise.BuildConfig
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.ui.plastc.Face
import io.github.thomasguillot.whitenoise.ui.plastc.LocalPlastc
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcColors
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcSegmented
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcStepper
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcType
import io.github.thomasguillot.whitenoise.ui.plastc.Recipe
import io.github.thomasguillot.whitenoise.ui.plastc.blend
import io.github.thomasguillot.whitenoise.ui.plastc.focusRing
import io.github.thomasguillot.whitenoise.ui.plastc.latched
import kotlinx.coroutines.launch

const val SOURCE_URL = "https://github.com/thomasguillot/white-noise"

private val SheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private val Pill = RoundedCornerShape(percent = 50)

/** Room above the sheet's body for the `--k-float` shadow, which the bottom sheet's container would clip. */
private val ShadowRoom = 24.dp

private val SheetTitle = TextStyle(
    fontFamily = PlastcType.Geist,
    fontWeight = FontWeight.Bold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.01).em,
)

private val Hint = TextStyle(fontFamily = PlastcType.Geist, fontSize = 13.sp, lineHeight = 18.sp)

private val Timers = SleepTimer.entries

internal fun SleepTimer.label(): String = when (this) {
    SleepTimer.OFF -> "Off"
    SleepTimer.MIN_30 -> "30 min"
    SleepTimer.HOUR_1 -> "1 h"
    SleepTimer.HOUR_2 -> "2 h"
    SleepTimer.HOUR_4 -> "4 h"
    SleepTimer.HOUR_8 -> "8 h"
    SleepTimer.HOUR_12 -> "12 h"
}

private fun Appearance.label(): String = when (this) {
    Appearance.SYSTEM -> "System"
    Appearance.LIGHT -> "Light"
    Appearance.DARK -> "Dark"
}

/** Plastc's `--k-scrim`. */
private val PlastcColors.scrim: Color
    get() = if (isDark) Color.Black.copy(alpha = 0.5f) else shadow.copy(alpha = 0.28f)

/**
 * The settings sheet: Plastc's `.sheet`, a housing-colored body under `--k-float`, rising from the
 * bottom edge with a molded groove for a handle. Grown to full height, it keeps clear of the status bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(
    settings: Settings,
    onSound: (Sound) -> Unit,
    onTimer: (SleepTimer) -> Unit,
    onAppearance: (Appearance) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPlastc.current
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RectangleShape,
        containerColor = Color.Transparent,
        contentColor = colors.ink,
        tonalElevation = 0.dp,
        scrimColor = colors.scrim,
        dragHandle = null,
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal) },
    ) {
        val sheetWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            // The sheet has its own window; without this the system lays its contrast scrim over the sheet's housing.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) sheetWindow?.isNavigationBarContrastEnforced = false
        }
        SheetBody(sheetState, close) {
            Text(
                "Settings",
                style = SheetTitle,
                color = colors.ink,
                modifier = Modifier
                    .padding(bottom = 20.dp)
                    .semantics { heading() },
            )
            Group(hint = "Brown is deep, pink is soft, white is bright.") {
                PlastcSegmented("Sound", Sound.entries, settings.sound, { it.label }, onSound)
            }
            Group(hint = "The noise fades out over the last minute, then stops.") {
                PlastcStepper(
                    label = "Timer",
                    options = Timers,
                    selected = settings.timer,
                    optionLabel = { it.label() },
                    onSelect = onTimer,
                    decreaseDescription = "Shorter timer",
                    increaseDescription = "Longer timer",
                )
            }
            Group(hint = null) {
                PlastcSegmented("Appearance", Appearance.entries, settings.appearance, { it.label() }, onAppearance)
            }
            Footer()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetBody(sheetState: SheetState, close: () -> Unit, content: @Composable () -> Unit) {
    val colors = LocalPlastc.current
    val body = remember(colors) { listOf(Face(Recipe.Float, SolidColor(colors.housing))) }
    Column(
        Modifier
            .padding(top = ShadowRoom)
            .fillMaxWidth()
            .blend(SheetShape, 1f, body) { 1f }
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Drag handle"
                    if (sheetState.isVisible) {
                        onClick(label = "Close settings") {
                            close()
                            true
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(width = 36.dp, height = 5.dp).latched(Pill))
        }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun Group(hint: String?, content: @Composable () -> Unit) {
    val colors = LocalPlastc.current
    Column(Modifier.padding(bottom = 24.dp)) {
        content()
        if (hint != null) {
            Text(hint, style = Hint, color = colors.ink2, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun Footer() {
    val colors = LocalPlastc.current
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "White Noise ${BuildConfig.VERSION_NAME}",
            style = Hint,
            color = colors.ink3,
            modifier = Modifier.padding(end = 16.dp),
        )
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .focusRing(RoundedCornerShape(4.dp), colors.ink, focused, offset = 2.dp)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClickLabel = "Open in browser",
                    role = Role.Button,
                ) {
                    context.openSource()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Source code",
                style = Hint.copy(fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline),
                color = if (pressed) colors.ink3 else colors.ink,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun Context.openSource() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, SOURCE_URL.toUri()))
    } catch (_: ActivityNotFoundException) {
    }
}
