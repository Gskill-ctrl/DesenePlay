package com.deseneplay.ui.tvx.player

import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.playback.PlaybackSourceState
import com.deseneplay.ui.tvx.TvxButton
import com.deseneplay.ui.tvx.TvxButtonVariant
import com.deseneplay.ui.tvx.TvxEmptyState
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxKicker
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.tvx.TvxNextUpCard
import com.deseneplay.ui.tvx.TvxProgressBar

/**
 * The video surface.
 *
 * A SurfaceView lives in its own window layer and paints over Compose, which
 * would hide the OSD entirely; and Media3 only applies video effects to a
 * SurfaceTexture. A TextureView is part of the view hierarchy, so both the OSD
 * and the clarity presets draw on top of the picture.
 *
 * The player is only handed a surface once the SurfaceTexture exists, and
 * [onSurfaceReady] tells the state machine it may prepare: preparing first is
 * what made the sink throw on every cold entry.
 */
@Composable
fun TvxVideoSurface(
    player: ExoPlayer,
    onSurfaceReady: () -> Unit,
    onSurfaceLost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready by rememberUpdatedState(onSurfaceReady)
    val lost by rememberUpdatedState(onSurfaceLost)
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        texture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        player.setVideoTextureView(this@apply)
                        ready()
                    }

                    override fun onSurfaceTextureSizeChanged(
                        texture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        player.clearVideoSurface()
                        lost()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }
        },
    )
}

/** The transport row: metadata, progress, and one button per remote action. */
@Composable
fun TvxControlsOverlay(
    title: String,
    episodeLabel: String,
    channel: String,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    hasNext: Boolean,
    onTogglePlay: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    playFocus: FocusRequester,
    accent: Color = Ds.colors.accent,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Stops are explicit: the metadata sits over bright picture, so the
            // scrim has to be at ~45% black already under the title.
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.22f to Color.Black.copy(alpha = 0.45f),
                    1f to Color.Black.copy(alpha = 0.92f),
                ),
            )
            .padding(horizontal = 40.dp, vertical = 26.dp),
    ) {
        TvxKicker(channel)
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = Ds.type.sectionTitle,
            fontWeight = FontWeight.Bold,
        )
        if (episodeLabel.isNotBlank()) {
            Text(text = episodeLabel, style = Ds.type.meta)
        }
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = mmss(positionMs), style = Ds.type.meta)
            Spacer(Modifier.width(12.dp))
            TvxProgressBar(
                fraction = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                color = accent,
                height = 4.dp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Text(text = mmss(durationMs), style = Ds.type.meta)
        }
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvxButton(
                label = if (isPlaying) "Pauză" else "Redă",
                onClick = onTogglePlay,
                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                modifier = Modifier.focusRequester(playFocus),
                accent = accent,
            )
            TvxButton(
                label = "−10s",
                onClick = onSeekBack,
                variant = TvxButtonVariant.Secondary,
                icon = Icons.Filled.FastRewind,
            )
            TvxButton(
                label = "+10s",
                onClick = onSeekForward,
                variant = TvxButtonVariant.Secondary,
                icon = Icons.Filled.FastForward,
            )
            if (hasNext) {
                TvxButton(
                    label = "Următorul episod",
                    onClick = onNext,
                    variant = TvxButtonVariant.Secondary,
                    icon = AppIcons.Play,
                )
            }
            TvxButton(
                label = "Înapoi",
                onClick = onBack,
                variant = TvxButtonVariant.Secondary,
                icon = AppIcons.Back,
            )
        }
    }
}

private fun mmss(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val minutes = total / 60
    val seconds = total % 60
    return "%d:%02d".format(minutes, seconds)
}

/**
 * What the player knows about the episode on screen, beyond its own state.
 *
 * [accent] is the playing channel's accent, so the OSD belongs to the channel
 * the viewer is watching instead of the app-wide accent. Null falls back to
 * the app accent, which is what a caller that has no channel gets.
 */
@Immutable
data class TvxPlayerMeta(
    val entryKey: Any?,
    val title: String,
    val episodeLabel: String = "",
    val channel: String = "",
    val hasNext: Boolean = false,
    val accent: Color? = null,
)

/** The player's four focus hand-offs: entry, retry, next-up, transport. */
@Stable
class TvxPlayerFocus {
    val root = FocusRequester()
    val retry = FocusRequester()
    val nextUp = FocusRequester()
    val play = FocusRequester()
}

/**
 * The player screen's rendering half: the video surface and its three overlays.
 *
 * It decides nothing. Every state comes from [TvxPlayerState] and every action
 * goes back to it, which is what lets it be mounted on its own — the device test
 * drives the missing-source notice, the stall card and the next-up countdown
 * through this composable against a real player.
 */
@Composable
fun TvxPlayerContent(
    state: TvxPlayerState,
    player: ExoPlayer,
    meta: TvxPlayerMeta,
    focus: TvxPlayerFocus,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Entry focus goes to the root: with the OSD hidden it is the only focusable
    // surface, and any key press wakes the transport controls from there. The
    // retry card is the only way out of a broken source and the countdown is the
    // only thing a viewer wants at the end of an episode, so those take focus the
    // moment they appear.
    TvxEntryFocus(focus.root, meta.entryKey)
    TvxEntryFocus(
        focus.retry,
        state.source == PlaybackSourceState.Stalled || state.source == PlaybackSourceState.Failed,
    )
    val nextUp = state.countdown.offer
    TvxEntryFocus(focus.nextUp, nextUp != null)
    val accent = meta.accent ?: Ds.colors.accent

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onFocusChanged { state.focusChanged(it.isFocused) }
            .focusRequester(focus.root)
            .focusable()
            .onKeyEvent { event -> event.type == KeyEventType.KeyDown && state.onKey(event.key) },
    ) {
        when (state.source) {
            PlaybackSourceState.Ready -> TvxVideoSurface(
                player = player,
                onSurfaceReady = state::surfaceAvailable,
                onSurfaceLost = state::surfaceLost,
            )

            PlaybackSourceState.Loading -> TvxLoading(
                "Se pregătește episodul…",
                modifier = Modifier.align(Alignment.Center),
            )

            // The catalog can carry episodes whose media URL is not published yet.
            // The website shows a "source in preparation" notice; so do we, instead
            // of a spinner that would never resolve.
            PlaybackSourceState.Missing -> TvxEmptyState(
                title = "Sursa video este în pregătire",
                message = "Episodul este în bibliotecă, dar nu are încă o sursă de redare.",
                modifier = Modifier.align(Alignment.Center),
            )

            PlaybackSourceState.Stalled -> SourceProblem(
                title = "Sursa video nu răspunde",
                message = "Verifică conexiunea la internet, apoi reîncearcă.",
                onRetry = { state.retry() },
                focus = focus.retry,
                accent = accent,
            )

            PlaybackSourceState.Failed -> SourceProblem(
                title = "Nu putem reda episodul",
                message = "Sursa video nu a răspuns. Reîncearcă sau alege alt episod.",
                onRetry = { state.retry() },
                focus = focus.retry,
                accent = accent,
            )
        }

        AnimatedVisibility(
            visible = nextUp != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            nextUp?.let { next ->
                TvxNextUpCard(
                    nextEpisodeLabel = "S${next.season} E${next.number} · ${next.name}",
                    secondsLeft = state.countdown.secondsLeft,
                    totalSeconds = state.countdown.length,
                    onPlayNow = { state.countdown.advanceNow() },
                    onDismiss = { state.countdown.cancel() },
                    primaryFocus = focus.nextUp,
                    accent = accent,
                )
            }
        }

        AnimatedVisibility(
            visible = state.osdVisible && nextUp == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            TvxControlsOverlay(
                title = meta.title,
                episodeLabel = meta.episodeLabel,
                channel = meta.channel,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                hasNext = meta.hasNext,
                onTogglePlay = { state.togglePlay() },
                onSeekBack = { state.seekBy(-state.seekStepMs) },
                onSeekForward = { state.seekBy(state.seekStepMs) },
                onNext = { state.countdown.advanceNow() },
                onBack = onBack,
                playFocus = focus.play,
                accent = accent,
            )
        }
    }
}

/** A source that never arrived or was refused, with its one action: try again. */
@Composable
private fun BoxScope.SourceProblem(
    title: String,
    message: String,
    onRetry: () -> Unit,
    focus: FocusRequester,
    accent: Color,
) {
    TvxEmptyState(
        title = title,
        message = message,
        modifier = Modifier.align(Alignment.Center),
        action = {
            TvxButton(
                label = "Reîncearcă",
                onClick = onRetry,
                modifier = Modifier.focusRequester(focus),
                accent = accent,
            )
        },
    )
}
