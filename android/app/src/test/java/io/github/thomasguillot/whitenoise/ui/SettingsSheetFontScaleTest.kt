package io.github.thomasguillot.whitenoise.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsSheetFontScaleTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun fontScaleIsTwo() {
        rule.setContent {}
        assertEquals(2f, rule.density.fontScale)
    }

    @Test
    fun timerLabelsFitWithoutOverlapAtFontScaleTwo() {
        openSheet()
        assertLabelsFit(listOf("Off", "30 min", "1 h", "2 h", "4 h", "8 h", "12 h"))
    }

    @Test
    fun soundAndAppearanceLabelsFitAtFontScaleTwo() {
        openSheet()
        assertLabelsFit(Sound.entries.map { it.label })
        assertLabelsFit(listOf("System", "Light", "Dark"))
    }

    private fun openSheet() {
        rule.setContent {
            PlastcTheme(Appearance.LIGHT) {
                NoiseScreen(
                    state = NoiseUiState(false, Settings(timer = SleepTimer.MIN_30), null),
                    onToggle = {},
                    onSound = {},
                    onTimer = {},
                    onAppearance = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.waitForIdle()
    }

    private fun assertLabelsFit(labels: List<String>) {
        val texts = labels.map { rule.onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode() }
        val segments = labels.map { rule.onNodeWithText(it).fetchSemanticsNode() }
        labels.forEachIndexed { i, label ->
            val natural = ceil(layoutOf(texts[i]).multiParagraph.intrinsics.maxIntrinsicWidth).toInt()
            assertTrue("\"$label\" is cut to ${texts[i].size.width}px of $natural", texts[i].size.width >= natural)
            val text = unclippedBounds(texts[i])
            val segment = unclippedBounds(segments[i])
            assertTrue("\"$label\" $text spills out of its segment $segment", segment.contains(text))
        }
        val bounds = segments.map(::unclippedBounds)
        for (i in bounds.indices) {
            for (j in i + 1 until bounds.size) {
                assertFalse(
                    "\"${labels[i]}\" ${bounds[i]} overlaps \"${labels[j]}\" ${bounds[j]}",
                    bounds[i].overlaps(bounds[j]),
                )
            }
        }
    }

    private fun Rect.contains(other: Rect) =
        other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!(results)
        return results.single()
    }

    private fun unclippedBounds(node: SemanticsNode): Rect {
        val origin = node.positionInRoot
        return Rect(origin.x, origin.y, origin.x + node.size.width, origin.y + node.size.height)
    }
}
