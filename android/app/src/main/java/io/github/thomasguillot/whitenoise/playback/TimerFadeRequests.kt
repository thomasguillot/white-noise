package io.github.thomasguillot.whitenoise.playback

internal object TimerFadeRequests {
    private var handler: ((Long) -> Unit)? = null

    fun register(handler: (Long) -> Unit) {
        this.handler = handler
    }

    fun unregister(handler: (Long) -> Unit) {
        if (this.handler === handler) this.handler = null
    }

    fun deliver(end: Long): Boolean {
        val current = handler ?: return false
        current(end)
        return true
    }
}
