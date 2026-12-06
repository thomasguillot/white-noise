package io.github.thomasguillot.whitenoise.ui

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import io.github.thomasguillot.whitenoise.settings.Appearance

fun Appearance.nightMode(): Int = when (this) {
    Appearance.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
    Appearance.LIGHT -> UiModeManager.MODE_NIGHT_NO
    Appearance.DARK -> UiModeManager.MODE_NIGHT_YES
}

/** The system picks the starting window from the app's night mode, so it has to follow the in-app Appearance. */
fun applyApplicationNightMode(context: Context, appearance: Appearance) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(appearance.nightMode())
}
