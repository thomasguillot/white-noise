package io.github.thomasguillot.whitenoise.ui

import android.app.UiModeManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.settings.Appearance
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NightModeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uiMode = context.getSystemService(UiModeManager::class.java)

    @Test
    fun appearanceMapsToTheNightModes() {
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, Appearance.SYSTEM.nightMode())
        assertEquals(UiModeManager.MODE_NIGHT_NO, Appearance.LIGHT.nightMode())
        assertEquals(UiModeManager.MODE_NIGHT_YES, Appearance.DARK.nightMode())
    }

    @Test
    @Config(sdk = [34])
    fun applyingAnAppearanceSetsTheApplicationNightMode() {
        applyApplicationNightMode(context, Appearance.DARK)
        assertEquals(UiModeManager.MODE_NIGHT_YES, shadowOf(uiMode).applicationNightMode)
        applyApplicationNightMode(context, Appearance.LIGHT)
        assertEquals(UiModeManager.MODE_NIGHT_NO, shadowOf(uiMode).applicationNightMode)
        applyApplicationNightMode(context, Appearance.SYSTEM)
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, shadowOf(uiMode).applicationNightMode)
    }

    @Test
    @Config(sdk = [30])
    fun doesNothingBeforeAndroid12() {
        applyApplicationNightMode(context, Appearance.DARK)
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, shadowOf(uiMode).applicationNightMode)
    }
}
