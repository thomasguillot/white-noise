package io.github.thomasguillot.whitenoise.ui.plastc

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.ui.label
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ComponentsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun keyNamesItsActionAndState() {
        var playing by mutableStateOf(false)
        var clicks = 0
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) { PlastcKey(playing = playing, onClick = { clicks++ }) }
        }

        rule.onNodeWithContentDescription("Play")
            .assert(role(Role.Button))
            .assert(stateDescription("Stopped"))
            .performClick()
        assertEquals(1, clicks)

        playing = true
        rule.onNodeWithContentDescription("Pause")
            .assert(role(Role.Button))
            .assert(stateDescription("Playing"))
        rule.onNodeWithContentDescription("Play").assertDoesNotExist()
    }

    @Test
    fun segmentedSelectsOneOption() {
        val chosen = mutableListOf<String>()
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                PlastcSegmented(
                    label = "Timer",
                    options = listOf("Off", "15 min", "30 min"),
                    selected = "15 min",
                    optionLabel = { it },
                    onSelect = { chosen += it },
                )
            }
        }

        rule.onNodeWithText("Timer").assertIsDisplayed()
        rule.onNodeWithText("15 min").assertIsSelected().assert(role(Role.RadioButton))
        rule.onNodeWithText("Off").assertIsNotSelected().assert(role(Role.RadioButton))
        rule.onNodeWithText("30 min").assertIsNotSelected().performClick()
        assertEquals(listOf("30 min"), chosen)
    }

    @Test
    fun segmentedItemsAreAtLeastATouchTargetTall() {
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                PlastcSegmented("Sound", listOf("Brown", "Pink"), "Brown", { it }, {})
            }
        }
        val bounds = rule.onNodeWithText("Pink").fetchSemanticsNode().boundsInRoot
        val minimum = with(rule.density) { 48.dp.toPx() }
        assertTrue("${bounds.height} < $minimum", bounds.height >= minimum)
    }

    @Test
    fun lcdShowsItsText() {
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) { LcdReadout(text = "29:41", label = "Sleep timer") }
        }
        rule.onNodeWithText("29:41", substring = true).assertIsDisplayed()
    }

    @Test
    fun stepperShowsTheChosenOption() {
        stepper(SleepTimer.HOUR_8)

        rule.onNodeWithText("Timer").assertIsDisplayed()
        rule.onNode(stateDescription("8 h"))
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(5f, 0f..6f, 5)))
    }

    @Test
    fun longerStepsUpOne() {
        val chosen = stepper(SleepTimer.HOUR_8)

        rule.onNodeWithContentDescription("Longer timer").assert(role(Role.Button)).assertIsEnabled().performClick()
        rule.onNodeWithContentDescription("Shorter timer").performClick()

        assertEquals(listOf(SleepTimer.HOUR_12, SleepTimer.HOUR_4), chosen)
    }

    @Test
    fun longerIsDisabledButFocusableAtTheLongestTimer() {
        val chosen = stepper(SleepTimer.HOUR_12)

        rule.onNodeWithContentDescription("Longer timer").assertIsNotEnabled().assert(isFocusable()).performClick()
        rule.onNodeWithContentDescription("Shorter timer").assertIsEnabled()

        assertEquals(emptyList<SleepTimer>(), chosen)
    }

    @Test
    fun shorterIsDisabledButFocusableAtOff() {
        val chosen = stepper(SleepTimer.OFF)

        rule.onNodeWithContentDescription("Shorter timer").assertIsNotEnabled().assert(isFocusable()).performClick()
        rule.onNodeWithContentDescription("Longer timer").assertIsEnabled()

        assertEquals(emptyList<SleepTimer>(), chosen)
    }

    @Test
    fun stepperTakesAnAccessibilityAdjustment() {
        val chosen = stepper(SleepTimer.HOUR_2)

        rule.onNode(stateDescription("2 h")).performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }

        assertEquals(listOf(SleepTimer.HOUR_4), chosen)
    }

    private fun stepper(selected: SleepTimer): MutableList<SleepTimer> {
        val chosen = mutableListOf<SleepTimer>()
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                PlastcStepper(
                    label = "Timer",
                    options = SleepTimer.entries,
                    selected = selected,
                    optionLabel = { it.label() },
                    onSelect = { chosen += it },
                    decreaseDescription = "Shorter timer",
                    increaseDescription = "Longer timer",
                )
            }
        }
        return chosen
    }

    @Test
    fun quietIconButtonIsANamedButton() {
        var clicks = 0
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                QuietIconButton(icon = Square, contentDescription = "Settings", onClick = { clicks++ })
            }
        }
        rule.onNodeWithContentDescription("Settings").assert(role(Role.Button)).performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun reducedMotionFollowsTheAnimatorScale() {
        val resolver = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var reduced by mutableStateOf<Boolean?>(null)
        rule.setContent {
            reduced = rememberReducedMotion()
            Text("")
        }
        rule.waitForIdle()
        assertEquals(true, reduced)

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        rule.waitForIdle()
        assertFalse(reduced!!)
    }

    private fun role(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun stateDescription(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private val Square = ImageVector.Builder("square", 24.dp, 24.dp, 24f, 24f).path {
        moveTo(4f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 20f)
        lineTo(4f, 20f)
        close()
    }.build()
}
