package io.github.thomasguillot.whitenoise.timer

object TimerFadeGate {
    fun shouldBegin(requestedEnd: Long, currentEnd: Long?, alreadyBegunFor: Long?): Boolean =
        currentEnd != null && requestedEnd == currentEnd && alreadyBegunFor != requestedEnd
}
