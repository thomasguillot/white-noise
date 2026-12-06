package io.github.thomasguillot.whitenoise.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object PlaybackStatus {
    private val _isPlaying = MutableStateFlow(false)
    private val _timerEnd = MutableStateFlow<Long?>(null)

    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    val timerEnd: StateFlow<Long?> = _timerEnd.asStateFlow()

    internal fun update(playing: Boolean, timerEnd: Long?) {
        _isPlaying.value = playing
        _timerEnd.value = timerEnd
    }
}
