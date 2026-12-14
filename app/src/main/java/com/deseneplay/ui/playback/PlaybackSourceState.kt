package com.deseneplay.ui.playback

/**
 * What a player can know about its source before there is a picture.
 *
 * The phone and TV players used to answer this separately, and disagreed: the
 * TV explained an unpublished source and gave up on an unresolved one, while
 * the phone spun on a null URL forever. One policy, two renderings.
 *
 * - [Loading] — no answer yet; the fetch is still in flight.
 * - [Stalled] — still no answer after the stall timeout: offer a retry.
 * - [Missing] — the catalog knows the episode but has published no source.
 * - [Ready] — a playable URL.
 * - [Failed] — the player itself refused the stream, after the silent retry.
 */
enum class PlaybackSourceState { Loading, Stalled, Missing, Ready, Failed }

/** How long a source may stay unresolved before [PlaybackSourceState.Stalled]. */
const val SOURCE_STALL_TIMEOUT_MS = 15_000L

/** Resolves the state both players render from. */
fun playbackSourceState(
    mediaUrl: String?,
    stalled: Boolean = false,
    failed: Boolean = false,
): PlaybackSourceState = when {
    failed -> PlaybackSourceState.Failed
    mediaUrl == null -> if (stalled) PlaybackSourceState.Stalled else PlaybackSourceState.Loading
    mediaUrl.isBlank() -> PlaybackSourceState.Missing
    else -> PlaybackSourceState.Ready
}

/**
 * The one owner of "how long has this source been unresolved".
 *
 * Callers drive it with their own clock — the TV player's tick loop, the
 * phone's watcher — and read the single answer: has the wait run out?
 */
class SourceStallTimer(private val timeoutMs: Long = SOURCE_STALL_TIMEOUT_MS) {
    private var elapsedMs = 0L

    /** @return true once a null [mediaUrl] has been unresolved for the timeout. */
    fun advanceBy(deltaMs: Long, mediaUrl: String?): Boolean {
        if (mediaUrl != null) {
            elapsedMs = 0L
            return false
        }
        elapsedMs += deltaMs
        return elapsedMs >= timeoutMs
    }

    /** Clears the accumulated wait, e.g. when the viewer asks for a retry. */
    fun reset() {
        elapsedMs = 0L
    }
}
