package com.deseneplay.ui.tvx.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.deseneplay.domain.models.Episode

/**
 * The end-of-episode offer: raised when the stream ends, counted down by the
 * player's clock, cancellable, and handed over at most once.
 *
 * Its only knowledge of the player is [onAdvance]. The state wires that to
 * "end this state, then navigate", so the countdown never touches prepare,
 * transport or the player's lifetime.
 *
 * @param lengthSeconds how long the card counts before advancing.
 * @param nextEpisode the queued episode, read each time rather than captured, so
 *   a catalog that arrives after construction is still seen.
 * @param onAdvance hands the viewer over; called at most once.
 */
@Stable
class NextUpCountdown(
    private val lengthSeconds: Int,
    private val nextEpisode: () -> Episode?,
    private val onAdvance: (Episode) -> Unit,
) {
    /** How long the card counts, for its progress bar. */
    val length: Int get() = lengthSeconds

    /** The episode on offer, or null when there is nothing to offer. */
    val offer: Episode?
        get() = if (ended && !cancelled && !consumed) nextEpisode() else null

    /** Seconds left on the card. */
    var secondsLeft by mutableIntStateOf(lengthSeconds)
        private set

    // Compose state, not plain fields: raising, cancelling or consuming the offer
    // is what makes the card appear or leave, so all three must invalidate the
    // composition that reads [offer] and [ended].
    var ended by mutableStateOf(false)
        private set
    private var cancelled by mutableStateOf(false)
    private var consumed by mutableStateOf(false)
    private var elapsedMs = 0L

    /** The player reached (or left) the end of the stream. */
    fun streamEnded(atEnd: Boolean) {
        ended = atEnd
        if (!atEnd) reset()
    }

    /** One tick of the player's clock. Advances the viewer when it runs out. */
    fun tick(deltaMs: Long) {
        val queued = offer
        if (queued == null) {
            reset()
            return
        }
        elapsedMs += deltaMs
        secondsLeft = (lengthSeconds - (elapsedMs / 1_000L).toInt()).coerceAtLeast(0)
        if (secondsLeft == 0) advance(queued)
    }

    /** Hands over now: the card's button, the remote's next key, or the countdown. */
    fun advanceNow() {
        nextEpisode()?.let(::advance)
    }

    private fun advance(queued: Episode) {
        if (consumed) return
        consumed = true
        onAdvance(queued)
    }

    /** The viewer declined the card; it stays declined for this episode. */
    fun cancel() {
        cancelled = true
    }

    private fun reset() {
        elapsedMs = 0L
        secondsLeft = lengthSeconds
    }
}
