package io.github.thomasguillot.whitenoise

import android.content.ComponentName
import android.graphics.Color
import androidx.core.graphics.drawable.toDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import io.github.thomasguillot.whitenoise.playback.PlaybackService
import io.github.thomasguillot.whitenoise.playback.PlaybackStatus
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.ui.MainViewModel
import io.github.thomasguillot.whitenoise.ui.NoiseScreen
import io.github.thomasguillot.whitenoise.ui.applyApplicationNightMode
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcColors
import io.github.thomasguillot.whitenoise.ui.plastc.PlastcTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingToggle = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        holdFirstFrameUntilSettingsLoad()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val dark = when (state.settings.appearance) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            LaunchedEffect(Unit) {
                viewModel.appearance.collect { applyApplicationNightMode(this@MainActivity, it) }
            }
            DisposableEffect(dark) {
                val housing = if (dark) PlastcColors.Dark.housing else PlastcColors.Light.housing
                window.setBackgroundDrawable(housing.toArgb().toDrawable())
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = if (dark) SystemBarStyle.dark(DarkScrim) else SystemBarStyle.light(LightScrim, DarkScrim),
                )
                onDispose {}
            }
            PlastcTheme(state.settings.appearance) {
                NoiseScreen(
                    state = state,
                    onToggle = ::toggle,
                    onSound = viewModel::setSound,
                    onTimer = viewModel::setTimer,
                    onAppearance = viewModel::setAppearance,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (controllerFuture !== future) return@addListener
            controller = runCatching { future.get() }.getOrNull()
            if (pendingToggle && controller != null) {
                pendingToggle = false
                toggle()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controller = null
        pendingToggle = false
        super.onStop()
    }

    /** Play and pause go through the session from the visible activity, which Android 17 requires to start audio. */
    private fun toggle() {
        val controller = controller ?: run {
            pendingToggle = !pendingToggle
            return
        }
        if (PlaybackStatus.isPlaying.value) controller.pause() else controller.play()
    }

    private fun holdFirstFrameUntilSettingsLoad() {
        val content = findViewById<View>(android.R.id.content)
        val giveUpAt = SystemClock.uptimeMillis() + FIRST_FRAME_HOLD_MS
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!viewModel.settingsLoaded && SystemClock.uptimeMillis() < giveUpAt) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }

    private companion object {
        const val FIRST_FRAME_HOLD_MS = 400L
        val LightScrim = PlastcColors.Light.housing.copy(alpha = 0.9f).toArgb()
        val DarkScrim = PlastcColors.Dark.housing.copy(alpha = 0.5f).toArgb()
    }
}
