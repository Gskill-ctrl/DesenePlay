package com.deseneplay.ui.tvx.site

import androidx.compose.runtime.Immutable
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.catalogOrder
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.orderedChannels
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.player.ClarityPreset

/**
 * Back rules for the TV site shell.
 *
 * Routes with their own BackHandler (the player and the channel page) are
 * excluded: they own a more specific fallback than "go Home". Every other
 * non-root route pops normally; a deep link with nothing below it lands on a
 * real parent instead of closing the launcher.
 */
internal object SiteBackPolicy {

    fun fallbackFor(route: String?): String? {
        if (route == null) return null
        return when {
            route == Screen.Home.route -> null
            route.startsWith("watch/") -> null
            route.startsWith("channel/") -> null
            route.startsWith("show_detail/") -> Screen.Catalog.route
            else -> Screen.Home.route
        }
    }
}

internal enum class SiteCollectionPhase { Loading, Empty, Content }

/** Loading/empty rules for Colecții; content is a rail of real poster links. */
@Immutable
internal data class SiteCollectionViewState(
    val isLoading: Boolean,
    val hasContent: Boolean,
) {
    val phase: SiteCollectionPhase = when {
        isLoading -> SiteCollectionPhase.Loading
        !hasContent -> SiteCollectionPhase.Empty
        else -> SiteCollectionPhase.Content
    }

}

/** My List's only empty-state escape: the catalog is where titles are saved. */
@Immutable
internal data class SiteLibraryViewState(
    val hasContinueWatching: Boolean,
    val savedCount: Int,
) {
    val isEmpty: Boolean = !hasContinueWatching && savedCount == 0
}

internal enum class SiteProgramMode { Now, Grid }

internal enum class SiteProgramFocusTarget { FirstNowCard, FirstGridSlot, RecoveryAction }

/**
 * The two compositions in `04 Program TV.png` are modes of one route.
 *
 * Each mode has one entry target: the first live card, the first grid slot, or
 * the recovery action when that mode has no content.
 */
@Immutable
internal data class SiteProgramViewState(
    val mode: SiteProgramMode,
    val hasLiveNow: Boolean,
    val hasGrid: Boolean,
) {
    val entryFocusTarget: SiteProgramFocusTarget = when {
        mode == SiteProgramMode.Now && hasLiveNow -> SiteProgramFocusTarget.FirstNowCard
        mode == SiteProgramMode.Grid && hasGrid -> SiteProgramFocusTarget.FirstGridSlot
        else -> SiteProgramFocusTarget.RecoveryAction
    }
}

internal enum class SiteSearchAction { ClearQuery, Catalog }

/** Search is keyboard-first; the empty panel still exposes two working actions. */
@Immutable
internal data class SiteSearchViewState(
    val query: String,
    val resultCount: Int,
) {
    val isEmpty: Boolean = resultCount == 0
    val actions: Set<SiteSearchAction> = when {
        !isEmpty -> emptySet()
        query.isBlank() -> setOf(SiteSearchAction.Catalog)
        else -> setOf(SiteSearchAction.ClearQuery, SiteSearchAction.Catalog)
    }
}

// ── Desene filters ──────────────────────────────────────────────────────────

/** Site order of the channel chips under the filter bar. */
private val siteCatalogChipOrder = listOf(
    Channel.Boomerang,
    Channel.CartoonNetwork,
    Channel.Jetix,
    Channel.Minimax,
)

internal enum class SiteCatalogFocusTarget { FirstPoster, LoadingEscape, EmptyReload }

@Immutable
internal data class SiteCatalogChannelChip(
    val channel: Channel,
    val selected: Boolean,
)

/**
 * The four cycle filters plus the channel chips on Desene.
 *
 * The screen reads the labels, the next value for each press and the selected
 * chip from this object, so the remote-visible selection is testable without
 * rendering. Unknown persisted values degrade to the "all" label; the catalog
 * still offers the reset escape when the result set is empty.
 */
@Immutable
internal data class SiteCatalogFilterState(
    val selectedChannel: String?,
    val selectedGenre: String?,
    val selectedAge: String?,
    val selectedSort: String,
    val genres: List<String>,
) {
    private val knownChannels: List<Channel>
        get() = Channel.entries.filter { it != Channel.Unknown }

    val channelLabel: String
        get() = selectedChannel
            ?.let { name -> knownChannels.firstOrNull { it.name == name }?.displayLabel() }
            ?: "Toate canalele"

    val genreLabel: String get() = selectedGenre ?: "Toate genurile"

    val ageLabel: String get() = selectedAge ?: "Orice vârstă"

    val sortLabel: String
        get() = when (selectedSort) {
            "year" -> "După an"
            "alpha" -> "Alfabetic"
            else -> "Recent adăugate"
        }

    val channelChips: List<SiteCatalogChannelChip> = siteCatalogChipOrder.map { channel ->
        SiteCatalogChannelChip(channel = channel, selected = channel.name == selectedChannel)
    }

    val hasActiveFilters: Boolean = selectedChannel != null ||
        selectedGenre != null ||
        selectedAge != null ||
        selectedSort != "newest"

    fun nextChannel(): String? = channelOptions().nextValue(selectedChannel)

    fun nextGenre(): String? = genreOptions().nextValue(selectedGenre)

    fun nextAge(): String? = ageOptions().nextValue(selectedAge)

    fun nextSort(): String = when (selectedSort) {
        "newest" -> "year"
        "year" -> "alpha"
        else -> "newest"
    }

    private fun channelOptions(): List<String?> =
        listOf<String?>(null) + knownChannels.map { it.name }

    private fun genreOptions(): List<String?> = listOf<String?>(null) + genres

    private fun ageOptions(): List<String?> =
        listOf<String?>(null) + AgeRating.entries
            .filter { it != AgeRating.Unknown }
            .map { it.label }
}

/** Entry focus and the reset escape for the Desene canvas. */
@Immutable
internal data class SiteCatalogViewState(
    val filters: SiteCatalogFilterState,
    val isLoading: Boolean,
    val resultCount: Int,
) {
    val isEmpty: Boolean = resultCount == 0

    val entryFocusTarget: SiteCatalogFocusTarget = when {
        !isEmpty -> SiteCatalogFocusTarget.FirstPoster
        isLoading -> SiteCatalogFocusTarget.LoadingEscape
        else -> SiteCatalogFocusTarget.EmptyReload
    }

    /** A reset action is only rendered when it can actually change the result. */
    val showsResetFilters: Boolean = isEmpty && filters.hasActiveFilters
}

private fun <T> List<T?>.nextValue(current: T?): T? {
    if (isEmpty()) return null
    val index = indexOf(current)
    return this[(index + 1) % size]
}

// ── Canale shelves ──────────────────────────────────────────────────────────

internal enum class SiteChannelsAction { Retry, Catalog }

internal enum class SiteChannelsPhase { Loading, Error, Empty, Content }

internal enum class SiteChannelsFocusTarget { FirstShelfFirstPoster, Retry, Catalog }

/** One numbered channel shelf with its six-up poster window. */
@Immutable
internal data class SiteChannelShelf(
    val channel: Channel,
    val shows: List<Show>,
) {
    private val number: Int = channel.catalogOrder()
    val numberLabel: String = "%02d".format(number)
    val totalCount: Int = shows.size
    val visibleShows: List<Show> = shows.take(6)
    val spacerCount: Int = (6 - visibleShows.size).coerceAtLeast(0)
    val allLabel: String = "Toate desenele  $totalCount  →"
    val allRoute: String = Screen.Channel(channel.name).route

    fun showRoute(show: Show): String = Screen.ShowDetail(show.slug).route
}

/**
 * The Canale page derives one shelf per published world.
 *
 * The first shelf owns entry focus; every shelf has a real channel destination
 * and every visible poster has a real detail destination. The loading phase
 * deliberately has no Retry action: `HomeViewModel.refresh()` returns early
 * while loading, so a Retry rendered then would be a dead press.
 */
@Immutable
internal data class SiteChannelsViewState(
    val shelves: List<SiteChannelShelf>,
    val isLoading: Boolean,
    val refreshFailed: Boolean,
) {
    val phase: SiteChannelsPhase = when {
        isLoading -> SiteChannelsPhase.Loading
        refreshFailed -> SiteChannelsPhase.Error
        shelves.isEmpty() -> SiteChannelsPhase.Empty
        else -> SiteChannelsPhase.Content
    }

    val actions: Set<SiteChannelsAction> = when (phase) {
        SiteChannelsPhase.Loading -> setOf(SiteChannelsAction.Catalog)
        SiteChannelsPhase.Error,
        SiteChannelsPhase.Empty,
        -> setOf(SiteChannelsAction.Retry, SiteChannelsAction.Catalog)
        SiteChannelsPhase.Content -> emptySet()
    }

    val entryFocusTarget: SiteChannelsFocusTarget = when (phase) {
        SiteChannelsPhase.Content -> SiteChannelsFocusTarget.FirstShelfFirstPoster
        SiteChannelsPhase.Loading -> SiteChannelsFocusTarget.Catalog
        SiteChannelsPhase.Error,
        SiteChannelsPhase.Empty,
        -> SiteChannelsFocusTarget.Retry
    }

    val entryShelf: SiteChannelShelf? = shelves.firstOrNull()

    companion object {
        fun from(
            shows: List<Show>,
            isLoading: Boolean = false,
            refreshFailed: Boolean = false,
        ): SiteChannelsViewState {
            val shelves = orderedChannels(shows).map { channel ->
                SiteChannelShelf(
                    channel = channel,
                    shows = shows.filter { it.channel == channel },
                )
            }
            return SiteChannelsViewState(
                shelves = shelves,
                isLoading = isLoading,
                refreshFailed = refreshFailed,
            )
        }
    }
}

// ── Profil preferences ─────────────────────────────────────────────────────

internal enum class SiteProfileToggle {
    KidsMode,
    ReducedMotion,
    ReadableFont,
    LightweightGraphics,
}

@Immutable
internal data class SiteProfileToggleState(
    val toggle: SiteProfileToggle,
    val title: String,
    val subtitle: String,
    val checked: Boolean,
)

@Immutable
internal data class SiteProfileClarityChoice(
    val preset: ClarityPreset,
    val label: String,
    val selected: Boolean,
)

/** Toggle and clarity selections shown by the TV Profil screen. */
@Immutable
internal data class SiteProfileViewState(
    val kidsMode: Boolean,
    val reducedMotion: Boolean,
    val readableFont: Boolean,
    val clarity: ClarityPreset,
    /**
     * Heavy effects off. The screen shows the resolved value: the stored choice
     * when there is one, the device tier when there is not, so a stick that
     * starts with this on can be switched back out of it here.
     */
    val lightweightGraphics: Boolean = false,
) {
    val toggles: List<SiteProfileToggleState> = listOf(
        SiteProfileToggleState(
            toggle = SiteProfileToggle.KidsMode,
            title = "Mod pentru copii",
            subtitle = "Doar titluri de 3+ și 6+ în tot catalogul",
            checked = kidsMode,
        ),
        SiteProfileToggleState(
            toggle = SiteProfileToggle.ReducedMotion,
            title = "Mișcare redusă",
            subtitle = "Fără animații de focus și tranziții de ecran",
            checked = reducedMotion,
        ),
        SiteProfileToggleState(
            toggle = SiteProfileToggle.ReadableFont,
            title = "Text ușor de citit",
            subtitle = "Crește corpul de text pentru distanțe mari",
            checked = readableFont,
        ),
        SiteProfileToggleState(
            toggle = SiteProfileToggle.LightweightGraphics,
            title = "Grafică ușoară",
            subtitle = "Fără wash animat în spatele posterului, umbre și inel 3D",
            checked = lightweightGraphics,
        ),
    )

    val clarityChoices: List<SiteProfileClarityChoice> = ClarityPreset.entries.map { preset ->
        SiteProfileClarityChoice(
            preset = preset,
            label = preset.label,
            selected = preset == clarity,
        )
    }

    val entryToggle: SiteProfileToggle = SiteProfileToggle.KidsMode
    val catalogRoute: String = Screen.Catalog.route

    fun toggled(toggle: SiteProfileToggle): SiteProfileViewState = when (toggle) {
        SiteProfileToggle.KidsMode -> copy(kidsMode = !kidsMode)
        SiteProfileToggle.ReducedMotion -> copy(reducedMotion = !reducedMotion)
        SiteProfileToggle.ReadableFont -> copy(readableFont = !readableFont)
        SiteProfileToggle.LightweightGraphics -> copy(lightweightGraphics = !lightweightGraphics)
    }
}
