package io.github.thomasguillot.whitenoise

import android.app.Application
import android.content.ComponentName
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.playback.PlaybackService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @get:Rule(order = 0)
    val noSession = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app).declareComponentUnbindable(ComponentName(app, PlaybackService::class.java))
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsTheKeyAndTheSettingsButton() {
        rule.onNodeWithContentDescription("Play").assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
    }

    @Test
    fun theNavigationBarShowsTheHousingWithDarkButtons() {
        val window = rule.activity.window
        assertFalse(window.isNavigationBarContrastEnforced)
        assertTrue(WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars)
    }

    @Test
    fun theSettingsSheetKeepsTheNavigationBarOnItsHousing() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.waitForIdle()

        assertFalse(ShadowDialog.getLatestDialog().window!!.isNavigationBarContrastEnforced)
    }
}
