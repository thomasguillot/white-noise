package io.github.thomasguillot.whitenoise.ui.plastc

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.ui.label
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One pause bar's width as a share of the key: 175 of the glyph's 560 viewport units of ink height, drawn at 40%. */
private const val PAUSE_BAR_SPAN = 175f / 560f * 0.4f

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
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w480dp-h900dp-xxhdpi")
    fun keyGlyphsAreFortyPercentOfTheKeyAndSitOnItsCentre() {
        var playing by mutableStateOf(false)
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) { PlastcKey(playing = playing, onClick = {}) }
        }

        listOf(false to "Play", true to "Pause").forEach { (state, name) ->
            playing = state
            rule.waitForIdle()
            val key = rule.onNodeWithContentDescription(name).captureToImage().toPixelMap()
            val ink = key.ink(PlastcColors.Light.ink, paper = key[key.width / 2, key.height / 8], key.middle(key.width * 0.6f))
            val height = ink.box.height / key.width
            assertTrue("$name glyph is ${height * 100}% of the key", abs(height - 0.4f) <= 0.02f)
            val dx = (ink.centroid.x - key.width / 2f) / key.width
            val dy = (ink.centroid.y - key.height / 2f) / key.height
            assertTrue("$name ink centre is off by ${dx * 100}%, ${dy * 100}%", abs(dx) <= 0.005f && abs(dy) <= 0.005f)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w480dp-h900dp-xxhdpi")
    fun pauseStandsProudOfTheLatchedKeyAndPlaySinksIntoTheRaisedOne() {
        var playing by mutableStateOf(true)
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) { PlastcKey(playing = playing, onClick = {}) }
        }
        val dp = with(rule.density) { 1.dp.toPx() }

        val latched = edges("Pause", dp, span = PAUSE_BAR_SPAN)
        assertTrue("pause's leading edge ${latched.lead} is not lit above the ink ${latched.ink}", latched.lead > latched.ink + 0.1f)
        assertTrue("pause casts no shadow: ${latched.trail} vs well ${latched.paper}", latched.trail < latched.paper - 0.02f)

        playing = false
        rule.waitForIdle()
        val raised = edges("Play", dp)
        assertTrue("play's leading edge ${raised.lead} is lit", raised.lead <= raised.ink + 0.02f)
        assertTrue("play has no lip: ${raised.trail} vs cap ${raised.paper}", raised.trail > raised.paper)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w480dp-h900dp-xxhdpi")
    fun darkPauseIsShadedAlongItsBottomRightEdges() {
        rule.setContent {
            PlastcTheme(Appearance.DARK) { PlastcKey(playing = true, onClick = {}) }
        }
        val dp = with(rule.density) { 1.dp.toPx() }

        val latched = edges("Pause", dp, PlastcColors.Dark)
        assertTrue("pause's trailing edge ${latched.shade} is not shaded below the ink ${latched.ink}", latched.shade < latched.ink - 0.05f)
    }

    private class Edges(val ink: Float, val paper: Float, val lead: Float, val shade: Float, val trail: Float)

    /**
     * Across the key's middle row: luminance just inside the glyph's first left edge, and just outside its first
     * right edge. A lit edge does not read as ink, so [span] (of the key's width) places the left edge from the right.
     */
    private fun edges(name: String, dp: Float, colors: PlastcColors = PlastcColors.Light, span: Float? = null): Edges {
        val pixels = rule.onNodeWithContentDescription(name).captureToImage().toPixelMap()
        val y = pixels.height / 2
        val ink = colors.ink.luminance()
        val paper = pixels[pixels.width / 2 - (pixels.width * 0.3f).toInt(), y].luminance()
        val isInk = { x: Int -> pixels[x, y].luminance().let { abs(it - ink) < abs(it - paper) } }
        val first = (0 until pixels.width).first(isInk)
        val end = (first until pixels.width).first { !isInk(it) }
        val start = span?.let { end - (it * pixels.width).roundToInt() } ?: first
        val step = (0.4f * dp).toInt()
        return Edges(
            ink,
            paper,
            lead = pixels[start + step, y].luminance(),
            shade = pixels[end - 1 - step, y].luminance(),
            trail = pixels[end + step, y].luminance(),
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "xxhdpi")
    fun stepperKeysDrawTheMaterialRemoveAndAddIcons() {
        stepper(SleepTimer.HOUR_8)
        val dp = with(rule.density) { 1.dp.toPx() }

        val minus = rule.onNodeWithContentDescription("Shorter timer").captureToImage().toPixelMap()
        val remove = minus.ink(PlastcColors.Light.ink, paper = minus[minus.width / 2, (8 * dp).toInt()], minus.middle(26 * dp)).box
        assertTrue("remove is ${remove.width / dp}dp wide", abs(remove.width / dp - 14f) <= 1f)
        assertTrue("remove is ${remove.height / dp}dp tall", abs(remove.height / dp - 1.5f) <= 0.75f)

        val plus = rule.onNodeWithContentDescription("Longer timer").captureToImage().toPixelMap()
        val add = plus.ink(PlastcColors.Light.ink, paper = plus[plus.width / 2, (8 * dp).toInt()], plus.middle(26 * dp)).box
        assertTrue("add is ${add.width / dp}dp wide", abs(add.width / dp - 14f) <= 1f)
        assertTrue("add is ${add.height / dp}dp tall", abs(add.height / dp - 14f) <= 1f)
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
