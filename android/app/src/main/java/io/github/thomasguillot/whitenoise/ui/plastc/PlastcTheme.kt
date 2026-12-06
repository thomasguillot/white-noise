package io.github.thomasguillot.whitenoise.ui.plastc

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.core.view.WindowCompat
import io.github.thomasguillot.whitenoise.settings.Appearance

@Composable
fun PlastcTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val dark = when (appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    val colors = if (dark) PlastcColors.Dark else PlastcColors.Light
    SystemBarIcons(dark)
    MaterialTheme(colorScheme = colors.toColorScheme(), typography = GeistTypography) {
        CompositionLocalProvider(
            LocalPlastc provides colors,
            LocalContentColor provides colors.ink,
            content = content,
        )
    }
}

@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun PlastcColors.toColorScheme(): ColorScheme {
    val scheme = if (isDark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = ink,
        onPrimary = housing,
        secondary = ink2,
        onSecondary = housing,
        background = housing,
        onBackground = ink,
        surface = housing,
        onSurface = ink,
        surfaceVariant = housingDown,
        onSurfaceVariant = ink2,
        surfaceContainer = housingUp,
        surfaceContainerLow = housing,
        surfaceContainerHigh = housingUp,
        surfaceContainerHighest = housingUp,
        outline = ink3,
        outlineVariant = edge,
        scrim = shadow,
    )
}

private val GeistTypography = Typography().run {
    fun TextStyle.geist() = copy(fontFamily = PlastcType.Geist)
    Typography(
        displayLarge = displayLarge.geist(),
        displayMedium = displayMedium.geist(),
        displaySmall = displaySmall.geist(),
        headlineLarge = headlineLarge.geist(),
        headlineMedium = headlineMedium.geist(),
        headlineSmall = headlineSmall.geist(),
        titleLarge = titleLarge.geist(),
        titleMedium = titleMedium.geist(),
        titleSmall = titleSmall.geist(),
        bodyLarge = bodyLarge.geist(),
        bodyMedium = bodyMedium.geist(),
        bodySmall = bodySmall.geist(),
        labelLarge = labelLarge.geist(),
        labelMedium = labelMedium.geist(),
        labelSmall = labelSmall.geist(),
    )
}
