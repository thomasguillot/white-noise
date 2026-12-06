package io.github.thomasguillot.whitenoise.ui.plastc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.thomasguillot.whitenoise.settings.Appearance
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DepthThemeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun bodiesRepaintWhenTheAppearanceChanges() {
        var appearance by mutableStateOf(Appearance.LIGHT)
        rule.setContent {
            PlastcTheme(appearance) {
                Box(Modifier.padding(16.dp)) {
                    Box(Modifier.testTag("well").size(80.dp).latched(RoundedCornerShape(12.dp)))
                }
            }
        }
        assertEquals(PlastcColors.Light.well, centre("well"))

        appearance = Appearance.DARK
        rule.waitForIdle()
        assertEquals(PlastcColors.Dark.well, centre("well"))
    }

    private fun centre(tag: String): Color {
        val image = rule.onNodeWithTag(tag).captureToImage()
        val pixels = image.toPixelMap()
        return pixels[image.width / 2, image.height * 3 / 4]
    }
}
