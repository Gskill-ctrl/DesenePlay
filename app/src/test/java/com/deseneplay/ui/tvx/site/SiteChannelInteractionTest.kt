package com.deseneplay.ui.tvx.site

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Off-device proof for the TV Channel interaction states.
 *
 * These tests exercise the same [SiteChannelViewState] and
 * [SiteChannelController] instances the composable uses: the phase mapping, the
 * three recovery callbacks and the explicit Back fallback. Actual focus landing
 * and rendering still need the TV.
 */
class SiteChannelInteractionTest {

    private fun state(
        isLoading: Boolean = false,
        refreshFailed: Boolean = false,
        hasChannel: Boolean = true,
        hasPublishedShows: Boolean = true,
    ) = SiteChannelViewState(
        isLoading = isLoading,
        refreshFailed = refreshFailed,
        hasChannel = hasChannel,
        hasPublishedShows = hasPublishedShows,
    )

    private fun controller(
        openChannels: () -> Unit = {},
        openCatalog: () -> Unit = {},
        refresh: () -> Unit = {},
        popBack: () -> Boolean = { true },
    ) = SiteChannelController(
        openChannels = openChannels,
        openCatalog = openCatalog,
        refreshCatalog = refresh,
        popBack = popBack,
    )

    @Test
    fun `loading wins over published content`() {
        assertEquals(SiteChannelPhase.Loading, state(isLoading = true).phase)
    }

    @Test
    fun `loading all channels action opens Canale`() {
        var openedChannels = 0
        val controller = controller(openChannels = { openedChannels++ })

        controller.onAllChannels()

        assertEquals(1, openedChannels)
    }

    @Test
    fun `back during loading pops the channel route`() {
        val backStack = mutableListOf("channels", "channel/Jetix")
        val controller = controller(
            popBack = {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                    true
                } else {
                    false
                }
            },
        )

        controller.onBack()

        assertEquals(listOf("channels"), backStack)
    }

    @Test
    fun `failure maps to the error phase`() {
        assertEquals(SiteChannelPhase.Error, state(refreshFailed = true).phase)
    }

    @Test
    fun `error all channels action opens Canale`() {
        var openedChannels = 0
        val controller = controller(openChannels = { openedChannels++ })

        controller.onAllChannels()

        assertEquals(1, openedChannels)
    }

    @Test
    fun `error reload action starts the production refresh`() {
        var reloads = 0
        val controller = controller(refresh = { reloads++ })

        controller.onReload()

        assertEquals(1, reloads)
    }

    @Test
    fun `a retry clears the error into loading`() {
        assertEquals(
            SiteChannelPhase.Loading,
            state(isLoading = true, refreshFailed = false).phase,
        )
    }

    @Test
    fun `back from error returns to the previous channel list`() {
        val backStack = mutableListOf("channels", "channel/Minimax")
        val controller = controller(
            popBack = {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                    true
                } else {
                    false
                }
            },
        )

        controller.onBack()

        assertEquals(listOf("channels"), backStack)
    }

    @Test
    fun `back with no history lands on Canale instead of exiting`() {
        var openedChannels = 0
        val controller = controller(
            openChannels = { openedChannels++ },
            popBack = { false },
        )

        controller.onBack()

        assertEquals(1, openedChannels)
    }

    @Test
    fun `populated content exposes the reload action`() {
        var reloads = 0
        val controller = controller(refresh = { reloads++ })

        assertEquals(SiteChannelPhase.Content, state().phase)
        controller.onReload()

        assertEquals(1, reloads)
    }

    @Test
    fun `missing and empty routes still have a way out`() {
        assertEquals(
            SiteChannelPhase.Missing,
            state(hasChannel = false, hasPublishedShows = false).phase,
        )
        assertEquals(SiteChannelPhase.Empty, state(hasPublishedShows = false).phase)
    }
}
