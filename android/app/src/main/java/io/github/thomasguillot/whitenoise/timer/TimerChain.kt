package io.github.thomasguillot.whitenoise.timer

object TimerChain {
    const val HOLD_MS = 20 * 60_000L
    private const val WAKE_LOCK_GRACE_MS = 3 * 60_000L

    sealed interface Next {
        data class Alarm(val at: Long) : Next

        data class Hold(val wakeLockMs: Long) : Next
    }

    fun next(nowElapsed: Long, fadeStart: Long): Next {
        val remaining = fadeStart - nowElapsed
        return if (remaining <= HOLD_MS) {
            Next.Hold(remaining.coerceAtLeast(0L) + WAKE_LOCK_GRACE_MS)
        } else {
            Next.Alarm(nowElapsed + remaining / 2)
        }
    }
}
