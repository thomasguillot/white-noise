package com.whitenoise.app.timer

object TimerFadeGate {
    fun shouldBegin(requestedEnd: Long, currentEnd: Long?, alreadyBegunFor: Long?): Boolean =
        currentEnd != null && requestedEnd == currentEnd && alreadyBegunFor != requestedEnd
}
