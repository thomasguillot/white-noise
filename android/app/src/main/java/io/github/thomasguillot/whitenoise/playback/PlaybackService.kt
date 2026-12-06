package io.github.thomasguillot.whitenoise.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.github.thomasguillot.whitenoise.MainActivity
import io.github.thomasguillot.whitenoise.R
import io.github.thomasguillot.whitenoise.settings.Settings
import io.github.thomasguillot.whitenoise.settings.SettingsRepository
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.settings.settingsDataStore
import io.github.thomasguillot.whitenoise.timer.SleepTimerScheduler
import io.github.thomasguillot.whitenoise.timer.TimerChain
import io.github.thomasguillot.whitenoise.timer.TimerFadeGate
import io.github.thomasguillot.whitenoise.timer.TimerPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var player: ExoPlayer
    private lateinit var session: MediaSession
    private lateinit var scheduler: SleepTimerScheduler
    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var fader: Fader
    private lateinit var timerFader: Fader

    @VisibleForTesting
    internal lateinit var fadeWakeLock: PowerManager.WakeLock
        private set

    private var settings = Settings()
    private var settingsLoaded = false
    private var loadedSound: Sound? = null
    private var pausing = false
    private var fadeGain = 1f
    private var timerGain = 1f
    private var timerEnd: Long? = null
    private var runningTimer = SleepTimer.OFF
    private var fadeBegunFor: Long? = null
    private var timerStartJob: Job? = null
    private var timerFadeJob: Job? = null

    private val timerAlarmHandler: (Long) -> Unit = { end -> advanceTimer(end) }

    @VisibleForTesting
    internal val loadedSettings: Settings?
        get() = settings.takeIf { settingsLoaded }

    private val isOn: Boolean
        get() = player.playWhenReady && !pausing

    override fun onCreate() {
        super.onCreate()
        player = PlayerFactory.create(this, playerBuilder(this))
        player.addListener(PlayerEvents())
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        fadeWakeLock = powerManager
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, FADE_WAKE_LOCK_TAG)
            .apply { setReferenceCounted(false) }
        fader = Fader(
            {
                fadeGain = it
                applyVolume()
            },
            scope,
            object : Fader.Lock {
                override fun acquire(timeoutMs: Long) = fadeWakeLock.acquire(timeoutMs)

                override fun release() {
                    if (fadeWakeLock.isHeld) fadeWakeLock.release()
                }
            },
        )
        timerFader = Fader({
            timerGain = it
            applyVolume()
        }, scope)
        scheduler = SleepTimerScheduler(this)
        wakeLock = powerManager
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            .apply { setReferenceCounted(false) }
        loadSound()

        session = MediaSession.Builder(this, SessionPlayer(player))
            .setCallback(SessionCallback())
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .setShowPlayButtonIfPlaybackIsSuppressed(false)
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_notification) },
        )
        setShowNotificationForIdlePlayer(SHOW_NOTIFICATION_FOR_IDLE_PLAYER_NEVER)

        TimerFadeRequests.register(timerAlarmHandler)
        scope.launch {
            SettingsRepository(settingsDataStore).settings.collect(::onSettings)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onDestroy() {
        TimerFadeRequests.unregister(timerAlarmHandler)
        cancelTimer()
        fader.cancel()
        scope.cancel()
        PlaybackStatus.update(false, null)
        player.release()
        session.release()
        super.onDestroy()
    }

    private fun startPlayback() {
        val resuming = !player.playWhenReady
        if (!resuming && !pausing) return
        pausing = false
        if (loadedSound != settings.sound) loadSound()
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        } else if (player.playbackState == Player.STATE_ENDED) {
            player.seekToDefaultPosition()
        }
        if (resuming) fader.snapTo(0f)
        fader.fadeTo(1f, FADE_IN_MS)
        startTimer()
        player.play()
        publish()
    }

    private fun pausePlayback() {
        if (!isOn) return
        pausing = true
        holdTimerVolume()
        cancelTimer()
        publish()
        fader.fadeTo(0f, PAUSE_FADE_MS) {
            pausing = false
            player.pause()
            if (loadedSound != settings.sound) loadSound()
        }
    }

    private fun stopPlayback() {
        fader.cancel()
        pausing = false
        player.pause()
        player.stop()
    }

    private fun onSettings(new: Settings) {
        val old = settings
        settings = new
        val firstLoad = !settingsLoaded
        settingsLoaded = true

        if (new.sound != loadedSound) {
            if (isOn && !firstLoad) {
                fader.fadeTo(0f, DIP_MS) {
                    loadSound()
                    fader.fadeTo(1f, DIP_MS)
                }
            } else if (!pausing) {
                loadSound()
            }
        }
        if (new.timer != old.timer && isOn) {
            startTimer(easeBack = true)
            publish()
        }
    }

    private fun loadSound() {
        player.setMediaItem(PlayerFactory.mediaItemFor(this, settings.sound))
        loadedSound = settings.sound
    }

    private fun startTimer(easeBack: Boolean = false) {
        cancelTimer(easeBack)
        val now = SystemClock.elapsedRealtime()
        val end = TimerPolicy.endAt(now, settings.timer) ?: return
        timerEnd = end
        runningTimer = settings.timer
        advanceTimer(end)
    }

    private fun advanceTimer(end: Long) {
        if (!TimerFadeGate.shouldBegin(end, timerEnd, fadeBegunFor)) return
        val now = SystemClock.elapsedRealtime()
        val fadeStart = TimerPolicy.fadeStartAt(end, runningTimer)
        when (val next = TimerChain.next(now, fadeStart)) {
            is TimerChain.Next.Alarm -> scheduler.schedule(end, next.at)
            is TimerChain.Next.Hold -> {
                wakeLock.acquire(next.wakeLockMs)
                if (now >= fadeStart) {
                    beginTimerFade(end)
                } else {
                    scheduler.schedule(end, fadeStart)
                    timerStartJob?.cancel()
                    timerStartJob = scope.launch {
                        delay(fadeStart - SystemClock.elapsedRealtime())
                        timerStartJob = null
                        beginTimerFade(end)
                    }
                }
            }
        }
    }

    private fun beginTimerFade(end: Long) {
        if (!TimerFadeGate.shouldBegin(end, timerEnd, fadeBegunFor)) return
        fadeBegunFor = end
        timerStartJob?.cancel()
        timerStartJob = null
        scheduler.cancel()
        val timer = runningTimer
        timerFadeJob = scope.launch {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                timerFader.snapTo(TimerPolicy.volumeAt(now, end, timer))
                if (now >= end) break
                delay(minOf(TIMER_STEP_MS, end - now))
            }
            timerFadeJob = null
            finishTimer()
        }
    }

    private fun finishTimer() {
        fader.snapTo(0f)
        cancelTimer()
        pausing = false
        player.pause()
        endSession()
    }

    private fun cancelTimer(easeBack: Boolean = false) {
        timerStartJob?.cancel()
        timerStartJob = null
        timerFadeJob?.cancel()
        timerFadeJob = null
        scheduler.cancel()
        timerEnd = null
        fadeBegunFor = null
        if (wakeLock.isHeld) wakeLock.release()
        if (easeBack && timerFader.volume < 1f) timerFader.fadeTo(1f, TIMER_RELEASE_MS) else timerFader.snapTo(1f)
    }

    private fun holdTimerVolume() {
        if (timerGain < 1f) fader.snapTo(fader.volume * timerGain)
    }

    private fun endSession() {
        player.stop()
        pauseAllPlayersAndStopSelf()
    }

    private fun applyVolume() {
        player.volume = (fadeGain * timerGain).coerceIn(0f, 1f)
    }

    private fun publish() {
        PlaybackStatus.update(isOn, timerEnd)
    }

    private inner class SessionPlayer(player: Player) : ForwardingPlayer(player) {
        override fun play() = startPlayback()

        override fun pause() = pausePlayback()

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) startPlayback() else pausePlayback()
        }

        override fun stop() = stopPlayback()
    }

    private inner class PlayerEvents : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) return
            fader.cancel()
            pausing = false
            cancelTimer()
            publish()
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) endSession()
        }

        override fun onPlayerError(error: PlaybackException) {
            player.pause()
            endSession()
        }
    }

    private class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailablePlayerCommands(
                    MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .removeAll(*UNSUPPORTED_COMMANDS)
                        .build(),
                )
                .build()
    }

    companion object {
        @VisibleForTesting
        internal var playerBuilder: (Context) -> ExoPlayer.Builder = { ExoPlayer.Builder(it) }

        private const val WAKE_LOCK_TAG = "WhiteNoise:timer"
        private const val FADE_WAKE_LOCK_TAG = "WhiteNoise:fade"
        private const val FADE_IN_MS = 2_000L
        private const val PAUSE_FADE_MS = 400L
        private const val DIP_MS = 400L
        private const val TIMER_STEP_MS = 100L
        private const val TIMER_RELEASE_MS = 100L

        private val UNSUPPORTED_COMMANDS = intArrayOf(
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_MEDIA_ITEM,
            Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_CHANGE_MEDIA_ITEMS,
            Player.COMMAND_SET_REPEAT_MODE,
            Player.COMMAND_SET_SHUFFLE_MODE,
            Player.COMMAND_SET_SPEED_AND_PITCH,
            Player.COMMAND_SET_VOLUME,
        )
    }
}
