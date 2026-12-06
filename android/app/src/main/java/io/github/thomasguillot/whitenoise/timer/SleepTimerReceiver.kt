package io.github.thomasguillot.whitenoise.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.thomasguillot.whitenoise.playback.PlaybackService
import io.github.thomasguillot.whitenoise.playback.TimerFadeRequests

class SleepTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PlaybackService.ACTION_BEGIN_TIMER_FADE) return
        val end = intent.getLongExtra(SleepTimerScheduler.EXTRA_END, NO_END)
        if (end == NO_END) return
        TimerFadeRequests.deliver(end)
    }

    private companion object {
        const val NO_END = -1L
    }
}
