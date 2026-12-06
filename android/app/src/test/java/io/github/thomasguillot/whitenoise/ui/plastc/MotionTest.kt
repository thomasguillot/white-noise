package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.ui.label
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class MotionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun aSettledTickIsPlain() {
        assertEquals(TickFrame(1f, 0.dp, 0.dp), tickFrame(alpha = 1f, settle = 1f, reduced = false, rise = PlastcMotion.TickRise))
    }

    @Test
    fun anArrivingTickCarriesWhatIsLeftOfTheBlurAndDrop() {
        val frame = tickFrame(alpha = 0.5f, settle = 0.5f, reduced = false, rise = PlastcMotion.TickRise)

        assertEquals(0.5f, frame.alpha)
        assertEquals(1f, frame.blur.value, 0.001f)
        assertEquals(2f, frame.drop.value, 0.001f)
        assertEquals(TickFrame(0f, 2.dp, 4.dp), tickFrame(alpha = 0f, settle = 0f, reduced = false, rise = PlastcMotion.TickRise))
    }

    @Test
    fun reducedMotionKeepsOnlyTheFade() {
        assertEquals(TickFrame(0.3f, 0.dp, 0.dp), tickFrame(alpha = 0.3f, settle = 0.3f, reduced = true, rise = PlastcMotion.TickRise))
    }

    @Test
    fun aCrossfadeWithoutARiseNeverMoves() {
        assertEquals(0.dp, tickFrame(alpha = 0.2f, settle = 0.2f, reduced = false).drop)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w480dp-h900dp-xxhdpi")
    fun theGlyphsCrossfadeOnTheLatch() {
        var playing by mutableStateOf(false)
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) { PlastcKey(playing = playing, onClick = {}) }
        }
        rule.waitForIdle()
        val play = rule.onNodeWithContentDescription("Play").captureToImage().toPixelMap()
        playing = true
        rule.waitForIdle()
        val pause = rule.onNodeWithContentDescription("Pause").captureToImage().toPixelMap()
        val playOnly = mask(play) and !mask(pause)
        val pauseOnly = mask(pause) and !mask(play)

        rule.mainClock.autoAdvance = false
        playing = false
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(32)
        val between = rule.onNodeWithContentDescription("Play").captureToImage().toPixelMap()

        val playInk = cover(between, playOnly)
        val pauseInk = cover(between, pauseOnly)
        assertTrue("play is $playInk inked mid-swap", playInk in 0.05f..0.9f)
        assertTrue("pause is $pauseInk inked mid-swap", pauseInk in 0.05f..0.9f)

        rule.mainClock.advanceTimeBy(PlastcMotion.LATCH_MILLIS.toLong())
        val settled = rule.onNodeWithContentDescription("Play").captureToImage().toPixelMap()
        assertTrue("pause still shows once play has settled", cover(settled, pauseOnly) < 0.05f)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "xxhdpi")
    fun aTappedStepTicksInAndAnAccessibilityStepShowsAtOnce() {
        var timer by mutableStateOf(SleepTimer.MIN_30)
        stepper({ timer }, { timer = it })
        rule.waitForIdle()
        val before = digits()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Longer timer").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        val tapped = digits()
        rule.mainClock.advanceTimeBy(PlastcMotion.TICK_IN_MILLIS.toLong() + 32)
        val arrived = digits()
        assertEquals(SleepTimer.HOUR_1, timer)
        assertTrue("a tapped value shows $tapped of its $arrived ink on its first frame", tapped < arrived / 4)

        rule.onNodeWithContentDescription("Timer").performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(SleepTimer.MIN_30, timer)
        val stepped = digits()
        assertTrue("an accessibility step shows $stepped of its $before ink on its first frame", stepped > before * 0.95f)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "xxhdpi")
    fun anAccessibilityStepDuringATickShowsTheValueInFull() {
        var timer by mutableStateOf(SleepTimer.MIN_30)
        stepper({ timer }, { timer = it })
        rule.waitForIdle()
        val full = digits()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Longer timer").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(16)
        rule.onNodeWithContentDescription("Timer").performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(300)

        assertEquals(SleepTimer.MIN_30, timer)
        val shown = digits()
        assertTrue("the value settled at $shown of its $full ink", shown > full * 0.95f)
    }

    private fun stepper(timer: () -> SleepTimer, onSelect: (SleepTimer) -> Unit) {
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                PlastcStepper(
                    label = "Timer",
                    options = SleepTimer.entries,
                    selected = timer(),
                    optionLabel = { it.label() },
                    onSelect = onSelect,
                    decreaseDescription = "Shorter timer",
                    increaseDescription = "Longer timer",
                )
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "xxhdpi")
    fun aThemeSwitchRepaintsTheLabelsInOneFrame() {
        var appearance by mutableStateOf(Appearance.LIGHT)
        rule.setContent {
            PlastcTheme(appearance) {
                PlastcSegmented(
                    label = "Appearance",
                    options = Appearance.entries,
                    selected = Appearance.DARK,
                    optionLabel = { it.name },
                    onSelect = {},
                )
            }
        }
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        appearance = Appearance.DARK
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()

        val chosen = rule.onNodeWithText("DARK").captureToImage().toPixelMap()
        val body = chosen[chosen.width / 2, chosen.height / 5].luminance()
        assertTrue("the body is still light at $body", body < 0.1f)
        var brightest = 0f
        for (y in chosen.height * 3 / 10 until chosen.height * 7 / 10) for (x in chosen.width / 5 until chosen.width * 4 / 5) {
            brightest = maxOf(brightest, chosen[x, y].luminance())
        }
        assertTrue("the chosen label peaks at $brightest, short of dark ink", brightest > PlastcColors.Dark.ink.luminance() * 0.8f)
    }

    /** Pixels at least half ink inside the LCD that shows the timer value, clear of its shaded rim. */
    private fun digits(): Int {
        val pixels = rule.onNodeWithContentDescription("Timer").captureToImage().toPixelMap()
        return count(pixels, PlastcColors.Light.lcdInk, PlastcColors.Light.lcd)
    }

    private fun count(pixels: PixelMap, ink: Color, paper: Color): Int {
        val from = paper.luminance()
        val span = ink.luminance() - from
        var n = 0
        for (y in pixels.height / 5 until pixels.height * 4 / 5) for (x in pixels.width / 10 until pixels.width * 9 / 10) {
            if ((pixels[x, y].luminance() - from) / span >= 0.5f) n++
        }
        return n
    }

    /** Where the key's ink covers at least half a pixel, against the body at the key's top. */
    private fun mask(pixels: PixelMap): BooleanArray {
        val paper = pixels[pixels.width / 2, pixels.height / 8].luminance()
        val span = PlastcColors.Light.ink.luminance() - paper
        return BooleanArray(pixels.width * pixels.height) { i ->
            (pixels[i % pixels.width, i / pixels.width].luminance() - paper) / span >= 0.5f
        }
    }

    /** Mean ink coverage over [where], against the body at the key's top. */
    private fun cover(pixels: PixelMap, where: BooleanArray): Float {
        val paper = pixels[pixels.width / 2, pixels.height / 8].luminance()
        val span = PlastcColors.Light.ink.luminance() - paper
        var sum = 0f
        var n = 0
        where.forEachIndexed { i, inside ->
            if (inside) {
                sum += ((pixels[i % pixels.width, i / pixels.width].luminance() - paper) / span).coerceIn(0f, 1f)
                n++
            }
        }
        check(n > 0) { "empty region" }
        return sum / n
    }

    private infix fun BooleanArray.and(other: BooleanArray) = BooleanArray(size) { this[it] && other[it] }

    private operator fun BooleanArray.not() = BooleanArray(size) { !this[it] }
}
