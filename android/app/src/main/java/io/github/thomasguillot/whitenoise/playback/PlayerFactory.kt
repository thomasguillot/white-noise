package io.github.thomasguillot.whitenoise.playback

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.github.thomasguillot.whitenoise.R
import io.github.thomasguillot.whitenoise.settings.Sound

object PlayerFactory {
    fun audioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

    @OptIn(UnstableApi::class)
    fun offloadPreferences(): AudioOffloadPreferences =
        AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED)
            .setIsGaplessSupportRequired(true)
            .build()

    fun mediaItemFor(context: Context, sound: Sound): MediaItem =
        MediaItem.Builder()
            .setMediaId(sound.key)
            .setUri(
                Uri.Builder()
                    .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                    .authority(context.packageName)
                    .appendPath("raw")
                    .appendPath(sound.key)
                    .build(),
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(context.getString(R.string.app_name))
                    .setArtist(sound.label)
                    .build(),
            )
            .build()

    /** A repeating loop returns to the same position each lap, which Media3's stuck-playing checks read as a stalled player. */
    @OptIn(UnstableApi::class)
    fun create(context: Context, builder: ExoPlayer.Builder = ExoPlayer.Builder(context)): ExoPlayer {
        val player = builder
            .setAudioAttributes(audioAttributes(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setStuckPlayingDetectionTimeoutMs(Int.MAX_VALUE)
            .setStuckPlayingNotEndingTimeoutMs(Int.MAX_VALUE)
            .build()
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setAudioOffloadPreferences(offloadPreferences())
            .build()
        return player
    }
}
