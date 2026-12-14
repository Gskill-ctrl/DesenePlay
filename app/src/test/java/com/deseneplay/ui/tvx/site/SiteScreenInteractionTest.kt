package com.deseneplay.ui.tvx.site

import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.player.ClarityPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Device-free proof for the rules behind the TV site routes added in this pass.
 *
 * The composables consume these exact production objects. The tests prove Back
 * targets, which recovery actions exist, and where entry focus is requested;
 * actual focus landing, rendering and key delivery still need the TV.
 */
class SiteScreenInteractionTest {

    // ── Back ───────────────────────────────────────────────────────────────

    @Test
    fun `home and immersive routes keep their own back behaviour`() {
        assertNull(SiteBackPolicy.fallbackFor(Screen.Home.route))

        assertNull(SiteBackPolicy.fallbackFor("watch/{showId}/{season}/{episode}?seek={seek}&canal={canal}"))

        // Channel owns a controller with the more specific Canale fallback.
        assertNull(SiteBackPolicy.fallbackFor("channel/{channel}"))
    }

    @Test
    fun `detail deep link falls back to the catalog`() {
        assertEquals(Screen.Catalog.route, SiteBackPolicy.fallbackFor("show_detail/{slug}"))
    }

    @Test
    fun `every other non-root route falls back to home`() {
        listOf(
            Screen.Catalog.route,
            Screen.Program.route,
            Screen.Channels.route,
            Screen.Search.route,
            Screen.MyList.route,
            Screen.Collections.route,
            Screen.Cinema.route,
            Screen.Lobby.route,
            Screen.Settings.route,
        ).forEach { route ->
            assertEquals("fallback for $route", Screen.Home.route, SiteBackPolicy.fallbackFor(route))
        }
    }

    // ── Desene filters ─────────────────────────────────────────────────────

    private fun filters(
        channel: String? = null,
        genre: String? = null,
        age: String? = null,
        sort: String = "newest",
        genres: List<String> = listOf("Acțiune", "Comedie"),
    ) = SiteCatalogFilterState(
        selectedChannel = channel,
        selectedGenre = genre,
        selectedAge = age,
        selectedSort = sort,
        genres = genres,
    )

    @Test
    fun `desene selected filters and chips expose one selected treatment`() {
        val state = SiteCatalogViewState(
            filters = filters(
                channel = Channel.Jetix.name,
                genre = "Acțiune",
                age = "6+",
                sort = "year",
            ),
            isLoading = false,
            resultCount = 7,
        )

        assertEquals("Jetix", state.filters.channelLabel)
        assertEquals("Acțiune", state.filters.genreLabel)
        assertEquals("6+", state.filters.ageLabel)
        assertEquals("După an", state.filters.sortLabel)
        assertEquals(
            listOf(
                Channel.Boomerang,
                Channel.CartoonNetwork,
                Channel.Jetix,
                Channel.Minimax,
            ),
            state.filters.channelChips.map { it.channel },
        )
        assertEquals(
            listOf(Channel.Jetix),
            state.filters.channelChips.filter { it.selected }.map { it.channel },
        )
        assertEquals(SiteCatalogFocusTarget.FirstPoster, state.entryFocusTarget)
        assertFalse(state.showsResetFilters)
        assertEquals(Screen.Home.route, SiteBackPolicy.fallbackFor(Screen.Catalog.route))
    }

    @Test
    fun `desene cycles cover every filter and return to all`() {
        val initial = filters()

        assertEquals("Toate canalele", initial.channelLabel)
        assertEquals("Jetix", initial.nextChannel())
        assertEquals(null, initial.copy(selectedChannel = Channel.Boomerang.name).nextChannel())

        assertEquals("Toate genurile", initial.genreLabel)
        assertEquals("Acțiune", initial.nextGenre())
        assertEquals(null, initial.copy(selectedGenre = "Comedie").nextGenre())

        assertEquals("3+", initial.nextAge())
        assertEquals(null, initial.copy(selectedAge = "12+").nextAge())

        assertEquals("year", initial.nextSort())
        assertEquals("alpha", initial.copy(selectedSort = "year").nextSort())
        assertEquals("newest", initial.copy(selectedSort = "alpha").nextSort())
        assertFalse(initial.hasActiveFilters)
        assertTrue(initial.copy(selectedChannel = Channel.Jetix.name).hasActiveFilters)
        assertTrue(initial.copy(selectedSort = "alpha").hasActiveFilters)
    }

    @Test
    fun `desene empty state only offers reset when it changes the result`() {
        val noFilters = SiteCatalogViewState(filters(), isLoading = false, resultCount = 0)
        val loading = SiteCatalogViewState(filters(), isLoading = true, resultCount = 0)
        val filtered = SiteCatalogViewState(
            filters = filters(channel = Channel.Jetix.name),
            isLoading = false,
            resultCount = 0,
        )

        assertEquals(SiteCatalogFocusTarget.EmptyReload, noFilters.entryFocusTarget)
        assertFalse(noFilters.showsResetFilters)
        assertEquals(SiteCatalogFocusTarget.LoadingEscape, loading.entryFocusTarget)
        assertFalse(loading.showsResetFilters)
        assertEquals(SiteCatalogFocusTarget.EmptyReload, filtered.entryFocusTarget)
        assertTrue(filtered.showsResetFilters)
    }

    // ── Canale shelves ─────────────────────────────────────────────────────

    private fun show(id: String, channel: Channel) = Show(
        id = id,
        title = "Show $id",
        year = 2000,
        channel = channel,
        ageRating = AgeRating.R6,
        genre = "Comedie",
        description = "",
        imagePath = "",
        slug = id,
        type = ShowType.Series,
        published = true,
        episodeCount = 10,
    )

    @Test
    fun `canale shelves expose six-up numbering routes and entry focus`() {
        val shows = (1..7).map { show("jetix-$it", Channel.Jetix) } +
            (1..2).map { show("cn-$it", Channel.CartoonNetwork) }
        val state = SiteChannelsViewState.from(shows)

        assertEquals(SiteChannelsPhase.Content, state.phase)
        assertEquals(
            listOf(Channel.Jetix, Channel.CartoonNetwork),
            state.shelves.map { it.channel },
        )

        val jetix = state.shelves[0]
        assertEquals("01", jetix.numberLabel)
        assertEquals(7, jetix.totalCount)
        assertEquals(6, jetix.visibleShows.size)
        assertEquals(0, jetix.spacerCount)
        assertEquals("Toate desenele  7  →", jetix.allLabel)
        assertEquals("channel/Jetix", jetix.allRoute)
        assertEquals("show_detail/jetix-1", jetix.showRoute(jetix.visibleShows.first()))

        val cartoonNetwork = state.shelves[1]
        assertEquals("02", cartoonNetwork.numberLabel)
        assertEquals(2, cartoonNetwork.visibleShows.size)
        assertEquals(4, cartoonNetwork.spacerCount)
        assertEquals("channel/CartoonNetwork", cartoonNetwork.allRoute)

        assertEquals(jetix, state.entryShelf)
        assertEquals(
            SiteChannelsFocusTarget.FirstShelfFirstPoster,
            state.entryFocusTarget,
        )
        assertTrue(state.actions.isEmpty())
    }

    @Test
    fun `canale states keep one real exit and a logical back`() {
        val loading = SiteChannelsViewState.from(
            shows = emptyList(),
            isLoading = true,
        )
        val error = SiteChannelsViewState.from(
            shows = emptyList(),
            refreshFailed = true,
        )
        val empty = SiteChannelsViewState.from(emptyList())

        assertEquals(SiteChannelsPhase.Loading, loading.phase)
        assertEquals(setOf(SiteChannelsAction.Catalog), loading.actions)
        assertEquals(SiteChannelsFocusTarget.Catalog, loading.entryFocusTarget)

        assertEquals(SiteChannelsPhase.Error, error.phase)
        assertEquals(
            setOf(SiteChannelsAction.Retry, SiteChannelsAction.Catalog),
            error.actions,
        )
        assertEquals(SiteChannelsFocusTarget.Retry, error.entryFocusTarget)

        assertEquals(SiteChannelsPhase.Empty, empty.phase)
        assertEquals(
            setOf(SiteChannelsAction.Retry, SiteChannelsAction.Catalog),
            empty.actions,
        )
        assertEquals(SiteChannelsFocusTarget.Retry, empty.entryFocusTarget)
        assertNull(empty.entryShelf)
        assertEquals(Screen.Home.route, SiteBackPolicy.fallbackFor(Screen.Channels.route))
    }

    // ── Profil preferences ─────────────────────────────────────────────────

    @Test
    fun `profile toggles expose checked treatments and the next action`() {
        val profile = SiteProfileViewState(
            kidsMode = false,
            reducedMotion = true,
            readableFont = false,
            clarity = ClarityPreset.OFF,
        )

        assertEquals(
            listOf(
                SiteProfileToggle.KidsMode,
                SiteProfileToggle.ReducedMotion,
                SiteProfileToggle.ReadableFont,
                SiteProfileToggle.LightweightGraphics,
            ),
            profile.toggles.map { it.toggle },
        )
        assertEquals(listOf(false, true, false, false), profile.toggles.map { it.checked })
        assertEquals("Mod pentru copii", profile.toggles[0].title)
        assertEquals("Mișcare redusă", profile.toggles[1].title)
        assertEquals(SiteProfileToggle.KidsMode, profile.entryToggle)
        assertTrue(profile.toggled(SiteProfileToggle.KidsMode).kidsMode)
        assertFalse(profile.toggled(SiteProfileToggle.ReducedMotion).reducedMotion)
        assertTrue(profile.toggled(SiteProfileToggle.ReadableFont).readableFont)
        assertTrue(profile.toggled(SiteProfileToggle.LightweightGraphics).lightweightGraphics)
    }

    /**
     * The graphics row is the escape hatch for the device-tier default: a stick
     * that starts with heavy effects off has to show that, and let the viewer
     * turn them back on.
     */
    @Test
    fun `the graphics row carries the value resolved for the device`() {
        val resolved = SiteProfileViewState(
            kidsMode = false,
            reducedMotion = false,
            readableFont = false,
            clarity = ClarityPreset.OFF,
            lightweightGraphics = true,
        )

        val row = resolved.toggles.single { it.toggle == SiteProfileToggle.LightweightGraphics }
        assertTrue(row.checked)
        assertEquals("Grafică ușoară", row.title)
    }

    @Test
    fun `profile clarity choices select exactly one preset and keep real exits`() {
        ClarityPreset.entries.forEach { preset ->
            val profile = SiteProfileViewState(
                kidsMode = false,
                reducedMotion = false,
                readableFont = false,
                clarity = preset,
            )

            assertEquals(
                ClarityPreset.entries.map { it.label },
                profile.clarityChoices.map { it.label },
            )
            assertEquals(
                listOf(preset),
                profile.clarityChoices.filter { it.selected }.map { it.preset },
            )
        }
        assertEquals(
            Screen.Catalog.route,
            SiteProfileViewState(
                kidsMode = false,
                reducedMotion = false,
                readableFont = false,
                clarity = ClarityPreset.OFF,
            ).catalogRoute,
        )
        assertEquals(Screen.Home.route, SiteBackPolicy.fallbackFor(Screen.Settings.route))
    }

    // ── Program modes ─────────────────────────────────────────────────────

    @Test
    fun `program now mode focuses the first live card`() {
        val state = SiteProgramViewState(
            mode = SiteProgramMode.Now,
            hasLiveNow = true,
            hasGrid = true,
        )

        assertEquals(
            SiteProgramFocusTarget.FirstNowCard,
            state.entryFocusTarget,
        )
    }

    @Test
    fun `program grid mode focuses the first slot`() {
        val state = SiteProgramViewState(
            mode = SiteProgramMode.Grid,
            hasLiveNow = true,
            hasGrid = true,
        )

        assertEquals(
            SiteProgramFocusTarget.FirstGridSlot,
            state.entryFocusTarget,
        )
    }

    @Test
    fun `program mode without its content focuses a recovery action`() {
        assertEquals(
            SiteProgramFocusTarget.RecoveryAction,
            SiteProgramViewState(
                mode = SiteProgramMode.Now,
                hasLiveNow = false,
                hasGrid = true,
            ).entryFocusTarget,
        )
        assertEquals(
            SiteProgramFocusTarget.RecoveryAction,
            SiteProgramViewState(
                mode = SiteProgramMode.Grid,
                hasLiveNow = true,
                hasGrid = false,
            ).entryFocusTarget,
        )
    }

    // ── Collections ────────────────────────────────────────────────────────

    @Test
    fun `collections loading is its own phase`() {
        val state = SiteCollectionViewState(isLoading = true, hasContent = false)

        assertEquals(SiteCollectionPhase.Loading, state.phase)
    }

    @Test
    fun `collections without content are empty`() {
        val state = SiteCollectionViewState(isLoading = false, hasContent = false)

        assertEquals(SiteCollectionPhase.Empty, state.phase)
    }

    @Test
    fun `collections content is the ready phase`() {
        val state = SiteCollectionViewState(isLoading = false, hasContent = true)

        assertEquals(SiteCollectionPhase.Content, state.phase)
    }

    // ── My List / Search ───────────────────────────────────────────────────

    @Test
    fun `empty list is empty`() {
        val state = SiteLibraryViewState(
            hasContinueWatching = false,
            savedCount = 0,
        )

        assertTrue(state.isEmpty)
    }

    @Test
    fun `saved or continue-watching list does not show the empty escape`() {
        assertFalse(
            SiteLibraryViewState(hasContinueWatching = true, savedCount = 0).isEmpty,
        )
        assertFalse(
            SiteLibraryViewState(hasContinueWatching = false, savedCount = 2).isEmpty,
        )
    }

    @Test
    fun `blank search empty state offers catalog`() {
        val state = SiteSearchViewState(query = "", resultCount = 0)

        assertTrue(state.isEmpty)
        assertEquals(setOf(SiteSearchAction.Catalog), state.actions)
    }

    @Test
    fun `failed text search offers clear and catalog`() {
        val state = SiteSearchViewState(query = "nu există", resultCount = 0)

        assertTrue(state.isEmpty)
        assertEquals(
            setOf(SiteSearchAction.ClearQuery, SiteSearchAction.Catalog),
            state.actions,
        )
    }

    @Test
    fun `non-empty search has no recovery panel`() {
        val state = SiteSearchViewState(query = "Dexter", resultCount = 3)

        assertFalse(state.isEmpty)
        assertTrue(state.actions.isEmpty())
    }
}
