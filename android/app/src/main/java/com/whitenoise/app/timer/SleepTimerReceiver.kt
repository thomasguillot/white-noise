package com.whitenoise.app.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.whitenoise.app.playback.TimerFadeRequests

class SleepTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SleepTimerScheduler.ACTION_TIMER_ALARM) return
        val end = intent.getLongExtra(SleepTimerScheduler.EXTRA_END, NO_END)
        if (end == NO_END) return
        TimerFadeRequests.deliver(end)
    }

    private companion object {
        const val NO_END = -1L
    }
}
