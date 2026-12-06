package io.github.thomasguillot.whitenoise.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcColors
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcMotion
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcTheme
import io.github.thomasguillot.whitenoise.ui.plastc.ink
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class NoiseScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val toggles = mutableListOf<Unit>()
    private val sounds = mutableListOf<Sound>()
    private val timers = mutableListOf<SleepTimer>()
    private val appearances = mutableListOf<Appearance>()

    private fun show(state: NoiseUiState) {
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                NoiseScreen(
                    state = state,
                    onToggle = { toggles += Unit },
                    onSound = { sounds += it },
                    onTimer = { timers += it },
                    onAppearance = { appearances += it },
                )
            }
        }
    }

    private fun openSettings() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.waitForIdle()
    }

    @Test
    fun noCountdownWithoutATimer() {
        show(NoiseUiState(playing = true, settings = Settings(), countdown = null))

        rule.onAllNodes(hasTextMatching(Regex("""\d+:\d\d"""))).assertCountEquals(0)
        rule.onAllNodes(hasTextMatching(Regex("(?i)sleep timer"))).assertCountEquals(0)
    }

    @Test
    fun countdownShowsUnderTheKeyWhileATimerRuns() {
        show(NoiseUiState(playing = true, settings = Settings(timer = SleepTimer.MIN_30), countdown = "29:41"))

        rule.onNodeWithText("29:41", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun theTimerLcdTicksInAndStopsAnnouncingAsItFades() {
        var state by mutableStateOf(NoiseUiState(playing = false, settings = Settings(timer = SleepTimer.MIN_30), countdown = null))
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                NoiseScreen(state = state, onToggle = {}, onSound = {}, onTimer = {}, onAppearance = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag(TIMER_LCD_TAG).assertDoesNotExist()

        rule.mainClock.autoAdvance = false
        state = state.copy(playing = true, countdown = "30:00")
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(TIMER_LCD_TAG).assertExists()
        rule.mainClock.advanceTimeBy(PlastcMotion.TICK_IN_MILLIS.toLong() + 32)
        rule.onNodeWithText("30:00").assertIsDisplayed()

        state = state.copy(playing = false, countdown = null)
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(PlastcMotion.TICK_OUT_MILLIS.toLong() / 2)
        rule.onNodeWithTag(TIMER_LCD_TAG).assertExists()
        rule.onAllNodesWithText("30:00").assertCountEquals(0)
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(TIMER_LCD_TAG).assertDoesNotExist()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun readoutLabelSitsOnTheValuesCentre() {
        show(NoiseUiState(playing = true, settings = Settings(timer = SleepTimer.HOUR_2), countdown = "1:59:56"))

        val label = rule.onNodeWithContentDescription("Sleep timer", useUnmergedTree = true).fetchSemanticsNode()
        val value = rule.onNodeWithText("1:59:56", useUnmergedTree = true).fetchSemanticsNode()
        val tolerance = with(rule.density) { 1.dp.toPx() }
        val boxes = abs(label.boundsInRoot.center.y - value.boundsInRoot.center.y)
        assertTrue("box centres $boxes px apart", boxes <= tolerance)
        val glyphs = abs(capCentre(label) - capCentre(value))
        assertTrue("cap centres $glyphs px apart", glyphs <= tolerance)
    }

    private fun capCentre(node: SemanticsNode, capHeight: Float = GEIST_MONO_CAP_HEIGHT): Float {
        val results = mutableListOf<TextLayoutResult>()
        assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action!!(results))
        val layout = results.single()
        val fontSize = with(rule.density) { layout.layoutInput.style.fontSize.toPx() }
        return node.positionInRoot.y + layout.firstBaseline - capHeight * fontSize / 2f
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "xxhdpi")
    fun settingsShowsTheMaterialTuneIcon() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))
        val dp = with(rule.density) { 1.dp.toPx() }

        val button = rule.onNodeWithContentDescription("Settings").captureToImage()
        val tune = button.ink(PlastcColors.Light.ink2, paper = PlastcColors.Light.housing).box

        assertTrue("tune is ${tune.width / dp}dp wide", abs(tune.width / dp - 18f) <= 1f)
        assertTrue("tune is ${tune.height / dp}dp tall", abs(tune.height / dp - 18f) <= 1f)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun headerMarkIsASmallLcdOnTheTitlesCaps() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))
        val dp = with(rule.density) { 1.dp.toPx() }

        val mark = rule.onNodeWithTag(HEADER_MARK_TAG, useUnmergedTree = true).fetchSemanticsNode()
        val title = rule.onNodeWithText("White Noise", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(32f, mark.size.width / dp, 0.5f)
        assertEquals(32f, mark.size.height / dp, 0.5f)
        assertEquals(10f, (title.boundsInRoot.left - mark.boundsInRoot.right) / dp, 0.5f)
        val offset = abs(mark.boundsInRoot.center.y - capCentre(title, GEIST_CAP_HEIGHT))
        assertTrue("mark centre is $offset px off the title's caps", offset <= dp)
        assertFalse(mark.config.contains(SemanticsProperties.ContentDescription))
        rule.onNodeWithText("White Noise").assert(isHeading())
    }

    @Test
    fun theKeyToggles() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))

        rule.onNodeWithContentDescription("Play").performClick()

        assertEquals(1, toggles.size)
    }

    @Test
    fun settingsOpensTheThreeGroups() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))
        rule.onAllNodesWithText("Sound").assertCountEquals(0)

        openSettings()

        listOf("Sound", "Timer", "Appearance").forEach {
            rule.onNodeWithText(it).assertIsDisplayed().assert(isHeading())
        }
        rule.onNodeWithText("White Noise 1.0.0").assertExists()
        rule.onNodeWithText("Source code").assertExists()
    }

    @Test
    fun choosingBrownAsksForBrown() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))
        openSettings()

        rule.onNodeWithText("White").assertIsSelected()
        rule.onNodeWithText("Brown").performClick()

        assertEquals(listOf(Sound.BROWN), sounds)
    }

    @Test
    fun timerAndAppearanceChoicesAreForwarded() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))
        openSettings()

        rule.onNodeWithContentDescription("Longer timer").performClick()
        rule.onNodeWithText("Dark").performClick()

        assertEquals(listOf(SleepTimer.MIN_30), timers)
        assertEquals(listOf(Appearance.DARK), appearances)
    }

    @Test
    fun theTimerIsAStepper() {
        show(NoiseUiState(playing = false, settings = Settings(timer = SleepTimer.HOUR_2), countdown = null))
        openSettings()

        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "2 h")).assertIsDisplayed()
        rule.onNodeWithContentDescription("Shorter timer").assertIsEnabled().performClick()
        rule.onNodeWithContentDescription("Longer timer").assertIsEnabled().performClick()
        rule.onAllNodesWithText("1 h").assertCountEquals(0)

        assertEquals(listOf(SleepTimer.HOUR_1, SleepTimer.HOUR_4), timers)
    }

    @Test
    fun theTimerStopsAtOff() {
        show(NoiseUiState(playing = false, settings = Settings(), countdown = null))
        openSettings()

        rule.onNodeWithContentDescription("Shorter timer").assertIsNotEnabled().performClick()

        assertEquals(emptyList<SleepTimer>(), timers)
    }

    @Test
    fun everyTimerOptionHasItsLabel() {
        assertEquals(
            listOf("Off", "30 min", "1 h", "2 h", "4 h", "8 h", "12 h"),
            SleepTimer.entries.map { it.label() },
        )
    }

    private fun hasTextMatching(regex: Regex) = SemanticsMatcher("text matches $regex") { node ->
        val texts = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text } +
            node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
        texts.any { regex.containsMatchIn(it) }
    }
}

private const val GEIST_MONO_CAP_HEIGHT = 0.71f
private const val GEIST_CAP_HEIGHT = 0.71f
