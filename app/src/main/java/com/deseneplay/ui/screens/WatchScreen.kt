@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.deseneplay.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.navigation.NavHostController
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.components.DsLoadingState
import com.deseneplay.ui.design.components.DsButton
import com.deseneplay.ui.components.PhoneCta
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetaPill
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.playback.PlaybackSourceState
import com.deseneplay.ui.playback.SOURCE_STALL_TIMEOUT_MS
import com.deseneplay.ui.playback.SourceStallTimer
import com.deseneplay.ui.playback.desenePlayPlayer
import com.deseneplay.ui.playback.playbackSourceState
import com.deseneplay.ui.viewmodel.WatchViewModel
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/** Tag used by instrumentation tests to locate the live [PlayerView]. */
const val WATCH_PLAYER_VIEW_TAG = "deseneplay-watch-player"

/** How often the phone checks whether its source has run out of time. */
private const val SOURCE_WATCH_MS = 500L

/** Transport chrome: progress poll and the idle hide delay. */
private const val PROGRESS_WATCH_MS = 300L
private const val CONTROLS_AUTOHIDE_MS = 4_000L

/**
 * The speeds the phone offers: the same range Profil's "Viteză de redare" slider
 * covers. The old platform controller opened its settings sheet for this; the phone
 * shows the steps in an inline panel over the picture instead.
 */
private val SPEED_STEPS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
fun WatchScreen(
    showId: String,
    season: Int,
    episode: Int,
    seekPosMs: Long = 0L,
    channelContext: String? = null,
    navController: NavHostController,
    viewModel: WatchViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mediaUrl by viewModel.mediaUrl.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val speed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val episodeInfo by viewModel.currentEpisode.collectAsStateWithLifecycle()
    val show by viewModel.show.collectAsStateWithLifecycle()

    val nextEpisode = remember(show, season, episode) {
        show?.episodes?.find { it.season == season && it.number == episode + 1 }
            ?: show?.episodes?.find { it.season == season + 1 && it.number == 1 }
    }

    val player = remember { desenePlayPlayer(context) }

    // Transport chrome state. Display only: playback stays owned by [player] and
    // the listeners below; these values exist so the phone can draw the chrome.
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    // The speed pill's inline panel, and whether the picture owns the whole page.
    // Chrome stays up while the panel is open, the way the platform controller
    // kept its settings sheet from fading away.
    var speedPanelOpen by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }

    // The old controller read the player's own seek increments, so the phone
    // shows whatever the app configured instead of a hardcoded skip window.
    val seekBackMs = remember(player) { player.seekBackIncrement }
    val seekForwardMs = remember(player) { player.seekForwardIncrement }

    // The transport values are display only, so the poll follows the chrome: a
    // hidden chrome has nothing to draw, and a 300 ms tick over it recomposed the
    // whole player screen three times a second while the viewer watched.
    LaunchedEffect(player, controlsVisible) {
        while (controlsVisible) {
            isPlaying = player.isPlaying
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            delay(PROGRESS_WATCH_MS)
        }
    }

    // Same habit as the platform controller: fade out while playing, stay put
    // while paused, and stay up while the speed menu is open.
    LaunchedEffect(controlsVisible, isPlaying, speedPanelOpen) {
        if (controlsVisible && isPlaying && !speedPanelOpen) {
            delay(CONTROLS_AUTOHIDE_MS)
            controlsVisible = false
        }
    }

    // Fullscreen: the picture owns the whole page and the system bars step aside,
    // returning with a swipe or when the viewer leaves fullscreen.
    val view = LocalView.current
    DisposableEffect(isFullscreen) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (isFullscreen) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    var hasError by remember { mutableStateOf(false) }
    var errorRetryCount by remember { mutableStateOf(0) }

    // The same source policy the TV player uses: a null URL means "still
    // resolving" only until the stall timeout says otherwise, instead of a
    // spinner that never ends when the catalog simply has no source.
    var stalled by remember(mediaUrl) { mutableStateOf(false) }
    LaunchedEffect(mediaUrl) {
        stalled = false
        if (mediaUrl != null) return@LaunchedEffect
        val timer = SourceStallTimer(SOURCE_STALL_TIMEOUT_MS)
        while (!timer.advanceBy(SOURCE_WATCH_MS, mediaUrl)) delay(SOURCE_WATCH_MS)
        stalled = true
    }
    val source = playbackSourceState(mediaUrl, stalled, hasError)

    // One owner for "try this source again", shared by the stall and error cards.
    fun retrySource() {
        hasError = false
        errorRetryCount = 0
        stalled = false
        viewModel.refreshMediaUrl()
        player.prepare()
    }

    // Seed the ViewModel with navigation args.
    LaunchedEffect(showId, season, episode) {
        viewModel.load(showId, season, episode)
    }

    // Prepare / re-seek whenever a fresh URL arrives or a deep-link seek arg is supplied.
    LaunchedEffect(mediaUrl, seekPosMs) {
        mediaUrl?.takeIf { it.isNotBlank() }?.let { url ->
            player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            player.prepare()
            val resumePos = if (seekPosMs > 0) seekPosMs else progress?.positionMs ?: 0L
            if (resumePos > 0) runCatching { player.seekTo(resumePos) }
            player.playWhenReady = true
            hasError = false
        }
    }

    // Save position every 5 s while playing; save final position on screen tear-down.
    // A main-thread Handler keeps this independent of composition scheduling and
    // guarantees ExoPlayer is only touched on its application thread.
    val saveHandler = remember { Handler(Looper.getMainLooper()) }
    DisposableEffect(player) {
        val saveTask = object : Runnable {
            override fun run() {
                if (player.isPlaying) {
                    viewModel.markPosition(player.currentPosition, false)
                }
                saveHandler.postDelayed(this, 5000L)
            }
        }
        saveHandler.postDelayed(saveTask, 5000L)
        onDispose {
            saveHandler.removeCallbacks(saveTask)
            viewModel.markPosition(
                player.currentPosition,
                player.playbackState == Player.STATE_ENDED,
            )
            player.release()
        }
    }

    // Error listener: silent retry on first failure, user-facing error on second.
    // When playback reaches the end, persist completion and move to the next
    // episode automatically (same target as the "Următorul episod" button).
    val latestNextEpisode by rememberUpdatedState(nextEpisode)
    val autoAdvanced = remember(showId, season, episode) { AtomicBoolean(false) }
    val errorListener = remember(player) {
        object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (errorRetryCount < 1) {
                    errorRetryCount++
                    viewModel.refreshMediaUrl()
                    player.prepare()
                } else {
                    hasError = true
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_ENDED) return
                viewModel.markPosition(player.duration.coerceAtLeast(0L), true)
                val next = latestNextEpisode ?: return
                if (autoAdvanced.compareAndSet(false, true)) {
                    navController.popBackStack()
                    navController.navigate(Screen.Watch(showId, next.season, next.number).route)
                }
            }
        }
    }
    DisposableEffect(player) {
        player.addListener(errorListener)
        onDispose { player.removeListener(errorListener) }
    }

    // Apply playback-speed preference from DataStore.
    LaunchedEffect(speed) {
        player.setPlaybackSpeed(speed)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Keep the player letterboxed instead of letting a full-width 16:9
        // surface push the episode metadata and next-episode action off-screen
        // on a 16:9 television.
        val videoHeight = if (isFullscreen) {
            maxHeight
        } else {
            minOf(maxWidth * 9f / 16f, maxHeight * 0.62f)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // ── Video area ──────────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(videoHeight)
                    .background(Ds.colors.ink),
                contentAlignment = Alignment.Center,
            ) {
            when (source) {
                PlaybackSourceState.Ready ->
                    ExoPlayerView(
                        player = player,
                        // The phone draws its own chrome on the site tokens.
                        useController = false,
                        modifier = Modifier.fillMaxSize(),
                    )

                PlaybackSourceState.Loading -> DsLoadingState()

                // The catalog can carry episodes whose media URL has not been
                // published yet. The website shows a "source in preparation"
                // notice in that case; do the same instead of a retry loop.
                PlaybackSourceState.Missing -> WatchNotice(
                    title = "Sursa video este în pregătire",
                    message = "Episodul este în bibliotecă, dar nu are încă o sursă de redare.",
                )

                PlaybackSourceState.Stalled -> WatchNotice(
                    title = "Sursa video nu răspunde",
                    message = "Verifică conexiunea la internet, apoi reîncearcă.",
                    actionLabel = "Reîncearcă",
                    onAction = { retrySource() },
                )

                // User-facing error overlay after the silent retry also failed.
                PlaybackSourceState.Failed -> WatchNotice(
                    title = "Redarea s-a întrerupt",
                    message = "Sursa video nu a răspuns.",
                    actionLabel = "Reîncearcă",
                    onAction = { retrySource() },
                )
            }

            if (source == PlaybackSourceState.Ready) {
                // Tap the picture to toggle the chrome, exactly as before.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            controlsVisible = !controlsVisible
                            // A hidden chrome cannot hold an open panel.
                            if (!controlsVisible) speedPanelOpen = false
                        },
                )

                if (controlsVisible) {
                    PlayerChrome(
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        speed = speed,
                        speedPanelOpen = speedPanelOpen,
                        onSpeedPanelChange = { open ->
                            speedPanelOpen = open
                            controlsVisible = true
                        },
                        onSpeedSelected = { chosen ->
                            viewModel.setPlaybackSpeed(chosen)
                            speedPanelOpen = false
                            controlsVisible = true
                        },
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = {
                            isFullscreen = !isFullscreen
                            speedPanelOpen = false
                            controlsVisible = true
                        },
                        seekBackMs = seekBackMs,
                        seekForwardMs = seekForwardMs,
                        onPlayPause = {
                            if (player.isPlaying) player.pause() else player.play()
                            controlsVisible = true
                        },
                        onSkip = { delta ->
                            val end = player.duration.coerceAtLeast(0L)
                            player.seekTo((player.currentPosition + delta).coerceIn(0L, end))
                            controlsVisible = true
                        },
                        onSeek = { fraction ->
                            val end = player.duration.coerceAtLeast(0L)
                            if (end > 0L) player.seekTo((end * fraction).toLong())
                            controlsVisible = true
                        },
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }

            // Fullscreen hands the page to the picture: the episode block and the
            // next-episode action step aside until the viewer leaves it.
            if (!isFullscreen) {
                // ── Episode metadata ────────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "S${"%d".format(season)} E${"%d".format(episode)}",
                        style = Ds.type.eyebrow,
                        color = Ds.colors.accent,
                    )
                    Spacer(Modifier.height(4.dp))
                    show?.let { currentShow ->
                        Text(
                            text = currentShow.title,
                            style = Ds.type.meta,
                            color = Ds.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = episodeInfo?.name ?: "Episodul ${episode}",
                        style = Ds.type.h3,
                        color = Ds.colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        show?.let { currentShow ->
                            PhoneMetaPill(text = currentShow.ageRating.label, tint = Ds.colors.green)
                            PhoneMetaPill(
                                text = currentShow.channel.name.replace("CartoonNetwork", "Cartoon Network"),
                            )
                        }
                        channelContext?.let { ctx ->
                            PhoneMetaPill(text = "Canal: $ctx")
                        }
                    }
                }

                // ── Next-episode action ────────────────────────────────────────
                nextEpisode?.let { ep ->
                    PhoneCta(
                        label = "Următorul episod",
                        icon = AppIcons.Forward,
                        onClick = {
                            navController.popBackStack()
                            navController.navigate(Screen.Watch(showId, ep.season, ep.number).route)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }
        }

        IconButton(
            onClick = { navController.popBackStack() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Ds.colors.ink.copy(alpha = 0.62f))
                .border(1.dp, Ds.colors.glassLine, CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Înapoi",
                tint = Ds.colors.text,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * The phone's transport chrome: a scrim over the picture, the skip / play / skip
 * trio on pills and the seek bar with its mono timecode. Same controls the
 * platform controller showed — play-pause, ±seek at the player's own increments,
 * position/duration, scrubbing, the speed step panel and the fullscreen toggle —
 * drawn on the site tokens instead of the white Material overlay.
 */
@Composable
private fun PlayerChrome(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    speedPanelOpen: Boolean,
    onSpeedPanelChange: (Boolean) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    seekBackMs: Long,
    seekForwardMs: Long,
    onPlayPause: () -> Unit,
    onSkip: (Long) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Ds.colors.ink.copy(alpha = 0.72f),
                        0.38f to Ds.colors.ink.copy(alpha = 0.20f),
                        0.72f to Ds.colors.ink.copy(alpha = 0.60f),
                        1f to Ds.colors.ink.copy(alpha = 0.94f),
                    ),
                ),
        )

        // Three bands: the top bar, the band that holds either the transport or
        // the speed panel, and the seek bar. Keeping them in a Column is what
        // stops an open panel from sitting on the pills or the slider.
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: the controls the platform controller kept outside the
            // picture. The back pill lives outside the chrome, on the left.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeedControl(
                    speed = speed,
                    expanded = speedPanelOpen,
                    onExpandedChange = onSpeedPanelChange,
                )
                Spacer(Modifier.width(8.dp))
                FullscreenButton(isFullscreen = isFullscreen, onToggle = onToggleFullscreen)
            }

            // The middle band holds the trio, or the speed panel while it is
            // open — never both, so nothing is covered or squeezed.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (speedPanelOpen) {
                    SpeedPanel(
                        speed = speed,
                        onSelect = onSpeedSelected,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TransportButton(
                            icon = AppIcons.Forward,
                            mirrored = true,
                            description = "Înapoi ${formatSkipSeconds(seekBackMs)} secunde",
                            label = formatSkipAmount(seekBackMs),
                            onClick = { onSkip(-seekBackMs) },
                        )
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Ds.colors.cta)
                                .clickable(onClick = onPlayPause),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) AppIcons.Pause else AppIcons.Play,
                                contentDescription = if (isPlaying) "Pauză" else "Redare",
                                tint = Ds.colors.ink,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        TransportButton(
                            icon = AppIcons.Forward,
                            mirrored = false,
                            description = "Înainte ${formatSkipSeconds(seekForwardMs)} secunde",
                            label = formatSkipAmount(seekForwardMs),
                            onClick = { onSkip(seekForwardMs) },
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Slider(
                    value = if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    onValueChange = onSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = Ds.colors.cta,
                        activeTrackColor = Ds.colors.cta,
                        inactiveTrackColor = Ds.colors.glassLine,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatPlaybackTime(positionMs),
                        style = Ds.type.eyebrow.copy(letterSpacing = 0.8.sp),
                        color = Ds.colors.text,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatPlaybackTime(durationMs),
                        style = Ds.type.eyebrow.copy(letterSpacing = 0.8.sp),
                        color = Ds.colors.muted,
                    )
                }
            }
        }
    }
}

/**
 * The playback-speed pill: a mono `1×` in a 48dp glass pill that opens the step
 * panel. This is the phone's version of the platform controller's settings
 * button; the pick is persisted through the ViewModel so Profil's slider and the
 * TV player read the same preference.
 */
@Composable
private fun SpeedControl(
    speed: Float,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                if (expanded) {
                    Ds.colors.cta.copy(alpha = 0.18f)
                } else {
                    Ds.colors.ink.copy(alpha = 0.62f)
                },
            )
            .border(1.dp, if (expanded) Ds.colors.cta else Ds.colors.glassLine, shape)
            .clickable(onClickLabel = "Viteză de redare") { onExpandedChange(!expanded) }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = formatPlaybackSpeed(speed),
            style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
            color = Ds.colors.text,
        )
    }
}

/**
 * The speed steps as chrome, not as a popup: a glass panel holding one row of
 * 48dp pills in the picture's middle band. One row is what the band can hold at
 * full touch height, so no step is ever squeezed or clipped by a slider.
 */
@Composable
private fun SpeedPanel(
    speed: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    PhonePanel(
        modifier = modifier.padding(horizontal = 12.dp),
        shape = RoundedCornerShape(PhoneMetrics.PanelRadius),
        background = Ds.colors.ink.copy(alpha = 0.86f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SPEED_STEPS.forEach { step ->
                SpeedOption(
                    label = formatPlaybackSpeed(step),
                    selected = kotlin.math.abs(step - speed) < 0.001f,
                    onClick = { onSelect(step) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One 48dp speed step: periwinkle fill when it is the active one. */
@Composable
private fun SpeedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (selected) Ds.colors.cta else Ds.colors.glass)
            .border(1.dp, if (selected) Ds.colors.cta else Ds.colors.glassLine, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = Ds.type.eyebrow.copy(letterSpacing = 0.3.sp),
            color = if (selected) Ds.colors.ink else Ds.colors.text,
            maxLines = 1,
        )
    }
}

/** 48dp glass circle: the platform controller's fullscreen toggle. */
@Composable
private fun FullscreenButton(
    isFullscreen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Ds.colors.ink.copy(alpha = 0.62f))
            .border(1.dp, Ds.colors.glassLine, CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isFullscreen) AppIcons.Collapse else AppIcons.Expand,
            contentDescription = if (isFullscreen) "Ieși din ecran complet" else "Ecran complet",
            tint = Ds.colors.text,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * A 48dp glass transport pill: the site's meta pill at control size, with the
 * direction glyph and the player's own skip amount printed beside it.
 */
@Composable
private fun TransportButton(
    icon: ImageVector,
    mirrored: Boolean,
    description: String,
    label: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(shape)
            // Ink at 62% keeps the control readable on a bright frame; the glass
            // fill alone disappears over light scenes.
            .background(Ds.colors.ink.copy(alpha = 0.62f))
            .border(1.dp, Ds.colors.glassLine, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Ds.colors.text,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { scaleX = if (mirrored) -1f else 1f },
        )
        Text(
            text = label,
            style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
            color = Ds.colors.text,
        )
    }
}

/** `mm:ss`, or `h:mm:ss` once an episode runs past the hour. */
private fun formatPlaybackTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

/**
 * `1×` / `1,5×` / `0,75×` without rounding a step to a value it is not:
 * the menu lists discrete choices, so 0.75 must not be printed as `0,8`.
 */
private fun formatPlaybackSpeed(value: Float): String {
    val rounded = Math.round(value * 100f) / 100f
    val text = if (rounded == rounded.toLong().toFloat()) {
        rounded.toLong().toString()
    } else {
        "%.2f".format(rounded).trimEnd('0').trimEnd('.')
    }
    return "$text×"
}

/** `5s` / `15s`, whatever the player's own seek increment is. */
private fun formatSkipAmount(ms: Long): String {
    val seconds = ms / 1000.0
    return if (seconds == seconds.toLong().toDouble()) "${seconds.toLong()}s" else "%.1fs".format(seconds)
}

/** Whole seconds for the control's spoken label. */
private fun formatSkipSeconds(ms: Long): Long = (ms / 1000).coerceAtLeast(1L)

/** The host activity behind a (possibly wrapped) Compose context. */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** A centred glass notice over the video area, with an optional retry action. */
@Composable
private fun WatchNotice(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    PhonePanel(modifier = Modifier.padding(24.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhoneKicker("Redare", color = Ds.colors.gold)
            Text(text = title, style = Ds.type.titleMd, color = Ds.colors.text)
            Text(
                text = message,
                style = Ds.type.bodySm,
                color = Ds.colors.muted,
            )
            if (actionLabel != null) {
                Spacer(Modifier.height(8.dp))
                DsButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

/**
 * Compose-friendly wrapper around Media3's [PlayerView].
 *
 * Media3 ships [PlayerView] as a legacy Android View; this composable hosts it
 * via [AndroidView] and exposes the most commonly used properties.
 *
 * The buffering indicator is a Boolean rather than Media3's `@ShowBuffering`
 * int: the annotation does not apply to a Kotlin value parameter, so an `Int`
 * here could carry any value and lint could only complain about it. Naming the
 * two states callers actually want keeps the constants at the one place that
 * uses them.
 */
@Composable
private fun ExoPlayerView(
    player: Player,
    showBufferingIndicator: Boolean = true,
    useController: Boolean = true,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { ctx ->
            androidx.media3.ui.PlayerView(ctx).apply {
                tag = WATCH_PLAYER_VIEW_TAG
                setPlayer(player)
                setUseController(useController)
                setShowBuffering(
                    if (showBufferingIndicator) {
                        PlayerView.SHOW_BUFFERING_WHEN_PLAYING
                    } else {
                        PlayerView.SHOW_BUFFERING_NEVER
                    },
                )
            }
        },
        modifier = modifier,
    )
}
