package io.github.thomasguillot.whitenoise.timer

import java.util.Locale

fun formatCountdown(remainingMs: Long): String {
    val totalSeconds = if (remainingMs <= 0L) 0L else (remainingMs + 999L) / 1000L
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}
