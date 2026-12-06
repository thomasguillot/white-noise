package io.github.thomasguillot.whitenoise.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.thomasguillot.whitenoise.playback.PlaybackStatus
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SettingsRepository
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.settings.settingsDataStore
import io.github.thomasguillot.whitenoise.timer.formatCountdown
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings from DataStore, play state and the timer end from [PlaybackStatus]. The countdown ticks
 * only while [state] has a subscriber, which the screen holds only while it is started.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: SettingsRepository,
    playing: StateFlow<Boolean> = PlaybackStatus.isPlaying,
    timerEnd: Flow<Long?> = PlaybackStatus.timerEnd,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    private var loaded = false

    /** False until the stored settings have been read once, so the first frame can wait for the right appearance. */
    val settingsLoaded: Boolean
        get() = loaded

    private val settings: StateFlow<Settings> = repository.settings
        .onEach { loaded = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    /** Stored appearance values only; never the default held before DataStore has answered. */
    val appearance: Flow<Appearance> = repository.settings.map { it.appearance }.distinctUntilChanged()

    private val countdown: Flow<String?> = timerEnd.flatMapLatest { end ->
        if (end == null) flowOf(null) else ticks(end)
    }

    val state: StateFlow<NoiseUiState> = combine(playing, settings, countdown) { isPlaying, settings, countdown ->
        NoiseUiState(isPlaying, settings, countdown)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), NoiseUiState(playing.value, Settings(), null))

    private fun ticks(end: Long): Flow<String> = flow {
        while (true) {
            val remaining = end - clock()
            emit(formatCountdown(remaining))
            if (remaining <= 0L) break
            delay((remaining - 1L) % 1_000L + 1L)
        }
    }

    fun setSound(sound: Sound) = write { repository.setSound(sound) }

    fun setTimer(timer: SleepTimer) = write { repository.setTimer(timer) }

    fun setAppearance(appearance: Appearance) = write { repository.setAppearance(appearance) }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY]!!
                MainViewModel(SettingsRepository(application.settingsDataStore))
            }
        }
    }
}
