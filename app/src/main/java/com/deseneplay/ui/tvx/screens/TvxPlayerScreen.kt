@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.deseneplay.ui.tvx.screens

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.navigation.NavHostController
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.playback.desenePlayPlayer
import com.deseneplay.ui.tvx.player.TvxPlayerConfig
import com.deseneplay.ui.tvx.player.TvxPlayerContent
import com.deseneplay.ui.tvx.player.TvxPlayerFocus
import com.deseneplay.ui.tvx.player.TvxPlayerMeta
import com.deseneplay.ui.tvx.player.TvxPlayerState
import com.deseneplay.ui.tvx.player.clarityEffects
import com.deseneplay.ui.viewmodel.WatchViewModel

/**
 * Screen 4 — Player & OSD.
 *
 * This file wires; [TvxPlayerState] decides and [TvxPlayerContent] renders. What
 * is left here is the plumbing the state cannot own: the catalog feeding it a
 * source, the player's clarity and speed preferences, and the player's lifetime.
 *
 * Remote: centre toggles playback, left/right seek ±10 s, any key wakes the OSD,
 * back leaves. Media keys work regardless of focus.
 *
 * @param config timings; production uses [TvxPlayerConfig.Default].
 */
@Composable
fun TvxPlayerScreen(
    showId: String,
    season: Int,
    episode: Int,
    seekPosMs: Long,
    navController: NavHostController,
    viewModel: WatchViewModel = hiltViewModel(),
    config: TvxPlayerConfig = TvxPlayerConfig.Default,
) {
    val context = LocalContext.current
    val mediaUrl by viewModel.mediaUrl.collectAsStateWithLifecycle()
    val show by viewModel.show.collectAsStateWithLifecycle()
    val currentEpisode by viewModel.currentEpisode.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val clarity by viewModel.clarity.collectAsStateWithLifecycle()
    val speed by viewModel.playbackSpeed.collectAsStateWithLifecycle()

    val player = remember { desenePlayPlayer(context) }
    val scope = rememberCoroutineScope()
    val focus = remember { TvxPlayerFocus() }

    val nextEpisode = remember(show, season, episode) {
        show?.episodes?.firstOrNull { it.season == season && it.number == episode + 1 }
    }
    // The catalog arrives after the first composition, so the queue has to be
    // read when the episode ends, not captured when the state was built.
    val queued = rememberUpdatedState(nextEpisode)

    val state = remember(player, showId, season, episode) {
        TvxPlayerState(
            player = player,
            config = config,
            scope = scope,
            nextEpisode = { queued.value },
            onPlayNext = { next ->
                navController.popBackStack()
                navController.navigate(Screen.Watch(showId, next.season, next.number).route)
            },
            onRefreshSource = { viewModel.refreshMediaUrl() },
            onSavePosition = { positionMs, completed -> viewModel.markPosition(positionMs, completed) },
            onRequestTransportFocus = { runCatching { focus.play.requestFocus() } },
        )
    }

    LaunchedEffect(showId, season, episode) {
        viewModel.load(showId, season, episode)
    }

    // A fresh URL is a fresh attempt: it also clears whatever the silent retry,
    // the stall timer or the viewer left behind. The state loads it only when the
    // surface exists, so this cannot prepare into nothing.
    LaunchedEffect(mediaUrl, seekPosMs) {
        state.mediaUrlChanged(
            url = mediaUrl,
            // A finished episode must start over: honouring its saved position
            // would seek straight to the last frame and end playback instantly.
            resumeAtMs = when {
                seekPosMs > 0 -> seekPosMs
                progress?.completed == true -> 0L
                else -> progress?.positionMs ?: 0L
            },
        )
    }

    // Empty list leaves the decoder on its cheapest path; otherwise Media3 runs
    // the frames through the GL pipeline it already owns for the TextureView.
    // setVideoEffects reconfigures the GL pipeline, so wrap it in runCatching to
    // avoid an IllegalStateException if it races with a surface reconfigure.
    LaunchedEffect(player, clarity) {
        runCatching { player.setVideoEffects(clarityEffects(clarity)) }
    }

    // The playback-speed preference is app-wide (Settings), so the TV honours it
    // too instead of always running at 1x.
    LaunchedEffect(speed) {
        player.setPlaybackSpeed(speed)
    }

    // The state owns the player's life: it starts the clock on construction and
    // releases it on close, including the close that precedes a hand-over.
    DisposableEffect(state) {
        onDispose { state.close() }
    }

    // Dropped-frame evidence for the clarity presets (debug builds only reach
    // logcat meaningfully). Tag: TvxPerf.
    DisposableEffect(player, clarity) {
        var dropped = 0L
        var elapsedMs = 0L
        val analytics = object : AnalyticsListener {
            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMsSinceLastEvent: Long,
            ) {
                dropped += droppedFrames
                elapsedMs += elapsedMsSinceLastEvent
                if (elapsedMs >= 10_000) {
                    Log.i("TvxPerf", "clarity=$clarity dropped=${dropped}/${elapsedMs}ms")
                    dropped = 0L
                    elapsedMs = 0L
                }
            }
        }
        player.addAnalyticsListener(analytics)
        onDispose { player.removeAnalyticsListener(analytics) }
    }

    TvxPlayerContent(
        state = state,
        player = player,
        meta = TvxPlayerMeta(
            entryKey = "$showId/$season/$episode",
            title = show?.title ?: "Se încarcă…",
            episodeLabel = currentEpisode
                ?.let { "S${it.season} E${it.number} · ${it.name}" }
                .orEmpty(),
            channel = show?.channel?.name.orEmpty(),
            hasNext = nextEpisode != null,
            // The OSD takes the playing channel's accent, so the transport bar
            // and its primary action belong to the channel on screen.
            accent = show?.channel?.let { DsChannelTint.of(it).accent } ?: Ds.colors.accent,
        ),
        focus = focus,
        onBack = { navController.popBackStack() },
    )
}
