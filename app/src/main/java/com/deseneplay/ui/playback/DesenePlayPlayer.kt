package com.deseneplay.ui.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import com.deseneplay.ui.playback.AudioTracks

/**
 * The one place the app builds its [ExoPlayer].
 *
 * Both players (`ui/screens/WatchScreen` on the phone, `ui/tvx/screens/TvxPlayerScreen`
 * on TV) read the same policy from here, and it has to be set on the builder —
 * these are the settings that cannot be turned on after the instance exists:
 *
 * - **wake mode** `WAKE_MODE_LOCAL`: holds a partial wake lock while playing, so
 *   the device neither dozes nor drops its network mid-episode. Needs
 *   `android.permission.WAKE_LOCK` in the manifest.
 * - **audio focus**: a `USAGE_MEDIA` / `CONTENT_TYPE_MOVIE` stream that starts
 *   playing only when it owns focus, and pauses for calls and other apps.
 * - **becoming noisy**: pauses when headphones are unplugged instead of blasting
 *   the speakers.
 * - **audio track**: Romanian first. The catalogue is Romanian, and a stream
 *   that also carries an English dub must not start in it. When there is no
 *   Romanian track the selector keeps the stream's own default; a viewer's pick
 *   on the player overrides this.
 */
fun desenePlayPlayer(context: Context): ExoPlayer {
    val player = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()
    // Media3 1.4 has no builder setter for the track selector's parameters, so
    // this is applied before anything is prepared. Both players get it: a Romanian
    // dub is the default everywhere, and the TV picker overrides it with a
    // per-episode selection.
    player.trackSelectionParameters = player.trackSelectionParameters
        .buildUpon()
        .setPreferredAudioLanguage(AudioTracks.PREFERRED_LANGUAGE)
        .build()
    return player
}
