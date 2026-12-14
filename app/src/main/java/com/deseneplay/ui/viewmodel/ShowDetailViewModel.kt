package com.deseneplay.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.EpisodeRepository
import com.deseneplay.data.repository.FavoritesRepository
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Everything the detail screen draws, in one immutable object.
 *
 * The screen used to collect three separate flows (show, favourite, related),
 * so one open re-entered composition five times: skeleton, show, favourite and
 * related each arrived on their own. One state object emitted once per load
 * fixes that; only a real favourite change (from elsewhere in the app) adds a
 * second emission, and it changes one field. The favourite is read from the
 * table, not from the shared flow, so the first emission already carries the
 * stored value.
 */
@Immutable
data class ShowDetailUiState(
    val show: Show? = null,
    val isFavorite: Boolean = false,
    val related: List<Show> = emptyList(),
) {
    val isLoading: Boolean get() = show == null
}

/**
 * ViewModel for the ShowDetail screen.
 *
 * Loads a single show by slug, tracks favorite status, and provides
 * episode-related helpers (progress lookup, related shows).
 *
 * The slug is set via [loadShow] from the UI layer — this avoids
 * Hilt AssistedInjection boilerplate for v1.
 *
 * @param catalogRepo repository for catalog data.
 * @param favoritesRepo repository for my-list management.
 * @param episodeRepo repository for episode progress and media URLs.
 */
@HiltViewModel
class ShowDetailViewModel @Inject constructor(
    private val catalogRepo: CatalogRepository,
    private val favoritesRepo: FavoritesRepository,
    private val episodeRepo: EpisodeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ShowDetailUiState())
    val state: StateFlow<ShowDetailUiState> = _state.asStateFlow()

    /** Split views of [state], kept for the 10-foot screens. */
    val show: StateFlow<Show?> = _state
        .map { it.show }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isFavorite: StateFlow<Boolean> = _state
        .map { it.isFavorite }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val relatedShows: StateFlow<List<Show>> = _state
        .map { it.related }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var loadedSlug: String? = null
    private var favoriteJob: Job? = null

    fun loadShow(slug: String) {
        if (loadedSlug == slug) return
        loadedSlug = slug
        viewModelScope.launch {
            favoriteJob?.cancel()
            // Both repository flows are `stateIn(...)` views: their first value is
            // a placeholder (a null show, an empty catalog). Wait for the real one
            // instead of taking the placeholder, or the screen never fills in.
            val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                catalogRepo.getShow(slug).first { it != null }
            }
            if (loaded == null) {
                _state.value = ShowDetailUiState()
                return@launch
            }
            val favorite = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                favoritesRepo.isFavoriteOnce(loaded.id)
            } ?: false
            val related = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                catalogRepo.getCatalog().first { it.shows.isNotEmpty() }
            }?.shows.orEmpty()
                .filter { it.channel == loaded.channel }
                .filter { it.slug != loaded.slug }
                .take(RELATED_LIMIT)
            // One emission for one open: skeleton -> full screen.
            _state.value = ShowDetailUiState(
                show = loaded,
                isFavorite = favorite,
                related = related,
            )
            // Keep following the stored value, so a change made on another
            // screen still reaches this one. Cold flow: its first emission is
            // the value just read, so the state object stays equal and this
            // costs no extra recomposition.
            favoriteJob = launch {
                favoritesRepo.observeFavorite(loaded.id).collect { favoriteNow ->
                    _state.update { if (it.show?.id == loaded.id) it.copy(isFavorite = favoriteNow) else it }
                }
            }
        }
    }

    /**
     * Toggle favorite status for the current show.
     */
    fun toggleFavorite() {
        viewModelScope.launch {
            _state.value.show?.id?.let { favoritesRepo.toggleFavorite(it) }
        }
    }

    /**
     * Get watch progress for an episode.
     */
    fun getEpisodeProgress(episode: Episode) =
        episodeRepo.getProgress(episode.id)

    /**
     * Mark an episode as watched / update position.
     */
    fun markWatched(episode: Episode, positionMs: Long, completed: Boolean) {
        viewModelScope.launch {
            episodeRepo.markWatched(episode.id, positionMs, completed)
        }
    }

    companion object {
        private const val RELATED_LIMIT = 5

        /** A local Room read; five seconds means "something is wrong", not "slow". */
        private const val LOAD_TIMEOUT_MS = 5_000L
    }
}
