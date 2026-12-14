package com.deseneplay.ui.tvx.player

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.deseneplay.domain.models.Episode
import com.deseneplay.ui.playback.PlaybackSourceState
import com.deseneplay.ui.playback.SOURCE_STALL_TIMEOUT_MS
import com.deseneplay.ui.playback.SourceStallTimer
import com.deseneplay.ui.playback.playbackSourceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The TV player's tunables. Production values are the defaults; the timings are
 * parameters so the state machine can be driven end to end in a test without a
 * quarter-minute of waiting per case.
 */
@Immutable
data class TvxPlayerConfig(
    val seekStepMs: Long = 10_000L,
    val seekDebounceMs: Long = 200L,
    val osdTimeoutMs: Long = 4_500L,
    val sourceTimeoutMs: Long = SOURCE_STALL_TIMEOUT_MS,
    val nextUpSeconds: Int = 10,
    val progressSaveMs: Long = 5_000L,
    val tickMs: Long = 500L,
) {
    companion object {
        val Default = TvxPlayerConfig()
    }
}

/**
 * Everything the TV player decides, in one place; the screen renders it and
 * forwards input.
 *
 * The state this owns, and who reads it:
 * - [source] — the one policy in `ui/playback`; the screen renders one card per state.
 * - [osdVisible] / [isPlaying] / [positionMs] / [durationMs] — the transport row.
 *
 * The end-of-episode offer is its own small owner, [countdown]: the clock ticks it
 * and the screen renders it, but how the offer behaves never reaches into prepare,
 * transport or the clock.
 *
 * Time comes from exactly one place: the clock this state starts. Transport
 * polling, the OSD idle timer, the progress save and the countdown all tick in
 * that one loop, so there is no second timer to keep in step.
 *
 * A created state is live — it listens to the player and ticks on its own, and
 * [close] is the only way out.
 *
 * @param scope the composition's scope; the clock and the state die with it.
 * @param nextEpisode the queued episode, or null when the show has none left.
 * @param onPlayNext advances to [nextEpisode]; the single owner of that jump.
 */
@Stable
class TvxPlayerState(
    private val player: Player,
    private val config: TvxPlayerConfig = TvxPlayerConfig.Default,
    private val scope: CoroutineScope,
    nextEpisode: () -> Episode?,
    onPlayNext: (Episode) -> Unit,
    private val onRefreshSource: () -> Unit,
    private val onSavePosition: (positionMs: Long, completed: Boolean) -> Unit,
    private val onRequestTransportFocus: () -> Unit,
) {

    var osdVisible by mutableStateOf(true)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var sourceFailed by mutableStateOf(false)
        private set

    private var mediaUrl by mutableStateOf<String?>(null)
    private var stalled by mutableStateOf(false)
    private var rootFocused by mutableStateOf(false)
    private var retries = 0

    // The renderer's surface is a precondition for preparing anything: the video
    // sink throws when it starts against no surface.
    private var surfaceReady = false
    private var resumeAtMs = 0L
    private var loadPending = false

    // Compose state, not plain fields: cancelling or consuming the offer is what
    // makes the card leave the screen, so both must invalidate the composition.
    private val stallTimer = SourceStallTimer(config.sourceTimeoutMs)
    private var seekJob: Job? = null
    private var seekDeltaMs = 0L

    /** What the screen renders in the video area. */
    val source: PlaybackSourceState
        get() = playbackSourceState(mediaUrl, stalled, sourceFailed)

    /** The remote's seek step, which the OSD buttons share. */
    val seekStepMs: Long
        get() = config.seekStepMs

    /** Whether the stream reached its end; also what marks the episode watched. */
    val isEnded: Boolean
        get() = countdown.ended

    /**
     * The end-of-episode offer. Advancing ends this state first, so the next
     * episode's player is built against a freed GL context instead of a dying one.
     */
    val countdown = NextUpCountdown(
        lengthSeconds = config.nextUpSeconds,
        nextEpisode = nextEpisode,
        onAdvance = { next ->
            close()
            onPlayNext(next)
        },
    )

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
        }

        // One silent retry: an expired signed URL is the usual failure and a
        // freshly signed one plays. A failure the retry cannot act on — no surface
        // to render into, or a second refusal — is the viewer's to see instead of
        // a black screen.
        override fun onPlayerError(error: PlaybackException) {
            if (retries >= 1 || !surfaceReady) {
                sourceFailed = true
                return
            }
            retries++
            onRefreshSource()
            player.prepare()
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY) durationMs = player.duration.coerceAtLeast(0L)
            countdown.streamEnded(state == Player.STATE_ENDED)
        }
    }

    // Live from construction: the state listens for its own events and starts its
    // own clock.
    private val clockJob: Job = scope.launch { clock() }

    init {
        player.addListener(listener)
    }

    private var closed = false

    /**
     * The end of the state's life: stops ticking, saves the position and frees the
     * player. Idempotent, because the hand-over ends the state before it navigates
     * and the screen's disposal ends it again.
     */
    fun close() {
        if (closed) return
        closed = true
        clockJob.cancel()
        player.removeListener(listener)
        seekJob?.cancel()
        onSavePosition(player.currentPosition, isEnded)
        player.release()
    }

    /**
     * A new answer from the catalog — a URL, or null while nothing is unresolved —
     * and where in it to start. A URL clears whatever the previous attempt left
     * behind.
     *
     * The item is only loaded once the renderer has a surface; [surfaceAvailable]
     * finishes the job. Preparing into no surface is what threw `VideoSinkException`
     * on every cold entry.
     */
    fun mediaUrlChanged(url: String?, resumeAtMs: Long = 0L) {
        mediaUrl = url
        if (url != null) clearSourceFailure()
        this.resumeAtMs = resumeAtMs
        loadPending = !url.isNullOrBlank()
        prepareIfPossible()
    }

    /** The video sink's surface exists; a queued item can be loaded now. */
    fun surfaceAvailable() {
        surfaceReady = true
        prepareIfPossible()
    }

    /** The surface is gone: nothing may be prepared until it comes back. */
    fun surfaceLost() {
        surfaceReady = false
    }

    /**
     * Loads the requested item once both halves of playback exist: a source and a
     * surface to render it into. Every path that starts playback goes through
     * here, so prepare cannot precede a valid surface.
     */
    private fun prepareIfPossible() {
        if (!loadPending || !surfaceReady) return
        val url = mediaUrl?.takeIf { it.isNotBlank() } ?: return
        loadPending = false
        sourceFailed = false
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        val resume = resumeAtMs
        resumeAtMs = 0L
        if (resume > 0L) safeSeekTo(resume)
        player.playWhenReady = true
    }

    fun focusChanged(focused: Boolean) {
        rootFocused = focused
    }

    /**
     * One loop, four timers: transport polling, OSD idle, progress saving, and the
     * countdown [countdown] owns. Anything that needs a duration is derived here
     * rather than kept in a second place.
     */
    private suspend fun clock() {
        var savedMs = 0L
        var osdIdleMs = 0L
        while (true) {
            delay(config.tickMs)
            positionMs = player.currentPosition
            durationMs = player.duration.coerceAtLeast(0L)
            isPlaying = player.isPlaying
            stalled = stallTimer.advanceBy(config.tickMs, mediaUrl)

            if (isPlaying) {
                savedMs += config.tickMs
                if (savedMs >= config.progressSaveMs) {
                    savedMs = 0L
                    onSavePosition(positionMs, false)
                }
            }

            // The OSD only times out while something is playing: on a paused or
            // finished frame it is the only thing to look at.
            if (osdVisible && isPlaying) {
                osdIdleMs += config.tickMs
                if (osdIdleMs >= config.osdTimeoutMs) {
                    osdIdleMs = 0L
                    osdVisible = false
                }
            } else {
                osdIdleMs = 0L
            }

            countdown.tick(config.tickMs)
        }
    }

    /**
     * Routes a remote key. @return true when the player consumed it.
     *
     * Media keys are absolute: they drive playback whether or not the OSD is up
     * and no matter who owns focus. D-pad keys belong to the focused control once
     * the transport row has focus, so they are only claimed from the root.
     */
    fun onKey(key: Key): Boolean = when (key) {
        // Back always leaves the player — never swallow it to wake the OSD.
        Key.Back -> false
        Key.MediaPlayPause -> { togglePlay(); true }
        Key.MediaPlay -> { player.play(); wake(); true }
        Key.MediaPause, Key.MediaStop -> { player.pause(); wake(); true }
        Key.MediaRewind -> { seekBy(-config.seekStepMs); true }
        Key.MediaFastForward -> { seekBy(config.seekStepMs); true }
        Key.MediaNext -> { countdown.advanceNow(); true }
        else -> if (!osdVisible) {
            wake()
            true
        } else if (!rootFocused) {
            false
        } else {
            when (key) {
                Key.DirectionCenter, Key.Enter -> { togglePlay(); true }
                Key.DirectionLeft -> { seekBy(-config.seekStepMs); true }
                Key.DirectionRight -> { seekBy(config.seekStepMs); true }
                // Enter the transport row at its first control instead of letting
                // focus search pick the nearest button.
                Key.DirectionDown -> { onRequestTransportFocus(); true }
                else -> false
            }
        }
    }

    fun wake() {
        osdVisible = true
    }

    /**
     * At the end of a stream ExoPlayer parks in STATE_ENDED, where play() is a
     * no-op — the button looked dead on the last frame. Rewind first.
     */
    fun togglePlay() {
        val atEnd = player.playbackState == Player.STATE_ENDED ||
            (player.duration > 0 && player.currentPosition >= player.duration - 500)
        when {
            atEnd -> {
                runCatching { player.seekTo(0L) }
                player.play()
            }
            player.isPlaying -> player.pause()
            else -> player.play()
        }
        wake()
    }

    /** Debounced seek: a burst of D-pad presses lands as one jump. */
    fun seekBy(deltaMs: Long) {
        wake()
        seekDeltaMs += deltaMs
        seekJob?.cancel()
        seekJob = scope.launch {
            delay(config.seekDebounceMs)
            val target = (player.currentPosition + seekDeltaMs).coerceAtLeast(0L)
            seekDeltaMs = 0L
            safeSeekTo(target)
        }
    }

    /** A URL, a retry or a replay starts the source's failure budget over. */
    private fun clearSourceFailure() {
        sourceFailed = false
        stalled = false
        retries = 0
        stallTimer.reset()
    }

    /** Re-attempts a source the player or the catalog failed to deliver. */
    fun retry() {
        clearSourceFailure()
        wake()
        onRefreshSource()
        // The card clears and the surface remounts; if it never left, start over
        // here. Without a surface the reload waits for [surfaceAvailable].
        loadPending = !mediaUrl.isNullOrBlank()
        prepareIfPossible()
    }

    /**
     * Guard every seekTo against STATE_IDLE / STATE_BUFFERING, where the GL
     * pipeline (active once video effects are attached) can touch a surface that
     * is released or reconfiguring — that is the root cause of the playback
     * crash. A seek is applied at once when the renderer is ready, and queued
     * briefly otherwise: a key-press during buffering still means the viewer
     * expects to land there.
     */
    private fun safeSeekTo(targetMs: Long) {
        if (player.playbackState == Player.STATE_READY || player.isPlaying) {
            runCatching { player.seekTo(targetMs) }
            return
        }
        scope.launch {
            var waited = 0L
            while (waited < 5_000L &&
                player.playbackState != Player.STATE_READY &&
                !player.isPlaying
            ) {
                delay(50L)
                waited += 50L
            }
            runCatching { player.seekTo(targetMs) }
        }
    }
}
