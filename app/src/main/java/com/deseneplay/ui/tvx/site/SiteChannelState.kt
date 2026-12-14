package com.deseneplay.ui.tvx.site

/**
 * The TV Channel route's interaction states.
 *
 * Kept as plain Kotlin so the state machine can be tested on the JVM;
 * [SiteChannelScreen] renders directly from this result.
 */
internal enum class SiteChannelPhase {
    Loading,
    Error,
    Missing,
    Empty,
    Content,
}

/**
 * A snapshot of the Channel screen's inputs.
 *
 * [Loading] wins over an older failure: a retry must show the loader before a
 * second failure. [Error] keeps the channel page in place instead of replacing
 * it with a blank or a dead-end retry.
 */
internal data class SiteChannelViewState(
    val isLoading: Boolean,
    val refreshFailed: Boolean,
    val hasChannel: Boolean,
    val hasPublishedShows: Boolean,
) {
    val phase: SiteChannelPhase = when {
        isLoading -> SiteChannelPhase.Loading
        refreshFailed -> SiteChannelPhase.Error
        !hasChannel -> SiteChannelPhase.Missing
        !hasPublishedShows -> SiteChannelPhase.Empty
        else -> SiteChannelPhase.Content
    }
}

/**
 * Wires Channel actions to the real navigator and refresh callbacks.
 *
 * Back explicitly pops the Channel route. If there is no route below it, the
 * user is sent to Canale rather than out of the app.
 */
internal class SiteChannelController(
    private val openChannels: () -> Unit,
    private val openCatalog: () -> Unit,
    private val refreshCatalog: () -> Unit,
    private val popBack: () -> Boolean,
) {
    fun onAllChannels() = openChannels()

    fun onCatalog() = openCatalog()

    fun onReload() = refreshCatalog()

    fun onBack() {
        if (!popBack()) openChannels()
    }
}
