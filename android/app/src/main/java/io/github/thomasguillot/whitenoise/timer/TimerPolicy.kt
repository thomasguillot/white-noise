package io.github.thomasguillot.whitenoise.timer

import io.github.thomasguillot.whitenoise.settings.SleepTimer

object TimerPolicy {
    private const val MAX_FADE_MS = 30_000L

    fun fadeMs(timer: SleepTimer): Long =
        timer.minutes?.let { minOf(MAX_FADE_MS, it * 60_000L / 120) } ?: 0L

    fun endAt(nowElapsed: Long, timer: SleepTimer): Long? =
        timer.minutes?.let { nowElapsed + it * 60_000L }

    fun fadeStartAt(endElapsed: Long, timer: SleepTimer): Long = endElapsed - fadeMs(timer)

    fun volumeAt(nowElapsed: Long, endElapsed: Long?, timer: SleepTimer): Float {
        if (endElapsed == null) return 1f
        val fade = fadeMs(timer)
        val start = endElapsed - fade
        return when {
            nowElapsed >= endElapsed -> 0f
            nowElapsed <= start -> 1f
            else -> {
                val left = 1f - (nowElapsed - start).toFloat() / fade
                left * left * left
            }
        }
    }
}
