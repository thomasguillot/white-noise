package io.github.thomasguillot.whitenoise.timer

import io.github.thomasguillot.whitenoise.settings.SleepTimer

object TimerPolicy {
    const val FADE_MS = 60_000L

    fun endAt(nowElapsed: Long, timer: SleepTimer): Long? =
        timer.minutes?.let { nowElapsed + it * 60_000L }

    fun fadeStartAt(endElapsed: Long): Long = endElapsed - FADE_MS

    fun volumeAt(nowElapsed: Long, endElapsed: Long?): Float {
        if (endElapsed == null) return 1f
        val remaining = endElapsed - nowElapsed
        return when {
            remaining <= 0L -> 0f
            remaining >= FADE_MS -> 1f
            else -> remaining.toFloat() / FADE_MS
        }
    }
}
