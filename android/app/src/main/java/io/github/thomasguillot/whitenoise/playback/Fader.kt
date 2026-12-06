package io.github.thomasguillot.whitenoise.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class Fader(
    private val setVolume: (Float) -> Unit,
    private val scope: CoroutineScope,
    private val lock: Lock? = null,
) {
    /** Keeps the CPU awake while a fade runs, so a fade started with the screen off cannot stall partway. */
    interface Lock {
        fun acquire(timeoutMs: Long)
        fun release()
    }

    var volume: Float = 1f
        private set

    private var job: Job? = null

    fun fadeTo(target: Float, durationMs: Long, onDone: () -> Unit = {}) {
        cancel()
        if (durationMs <= 0L) {
            apply(target)
            onDone()
            return
        }
        val start = volume
        lock?.acquire(durationMs + LOCK_MARGIN_MS)
        job = scope.launch {
            var elapsed = 0L
            while (elapsed < durationMs) {
                val step = minOf(STEP_MS, durationMs - elapsed)
                delay(step)
                elapsed += step
                apply(if (elapsed >= durationMs) target else start + (target - start) * elapsed / durationMs)
            }
            job = null
            lock?.release()
            onDone()
        }
    }

    fun snapTo(value: Float) {
        cancel()
        apply(value)
    }

    fun cancel() {
        val running = job ?: return
        running.cancel()
        job = null
        lock?.release()
    }

    private fun apply(value: Float) {
        volume = value
        setVolume(value)
    }

    private companion object {
        const val STEP_MS = 50L
        const val LOCK_MARGIN_MS = 600L
    }
}
