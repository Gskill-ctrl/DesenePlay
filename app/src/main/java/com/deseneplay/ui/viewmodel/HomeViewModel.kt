package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.EpisodeRepository
import com.deseneplay.data.repository.FavoritesRepository
import com.deseneplay.data.repository.ProgramRepository
import com.deseneplay.data.repository.ProgramRepository.ProgramUiState
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.ProgramLive
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Home screen.
 *
 * Exposes the catalog (hero/rail/shelves), the continue-watching strip, My List
 * membership, the live guide strip and a refresh indicator that keeps the last
 * failure, so the TV site shell can offer a real retry.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepo: CatalogRepository,
    episodeRepo: EpisodeRepository,
    private val favoritesRepo: FavoritesRepository,
    private val programRepo: ProgramRepository,
) : ViewModel() {

    val catalog: StateFlow<Catalog> = catalogRepo.getCatalog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Catalog(emptyList()))

    val continueWatching: StateFlow<List<Episode>> = episodeRepo.getContinueWatching()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Ids in My List; the site cards draw their saved check from this. */
    val favoriteIds: StateFlow<Set<String>> = favoritesRepo.getFavorites()
        .map { shows -> shows.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /**
     * "ACUM ÎN EMISIE": one entry per channel, from the guide's live map.
     *
     * The guide page is ~6.4 MB of JSON and parsing it put about 4.5 s of CPU
     * next to Home's first frames, for one ticker line. The strip already falls
     * back to a catalog show, so the request now waits until the catalog is in
     * memory and the first frames are drawn.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val liveNow: StateFlow<List<ProgramLive>> = catalog
        .filter { it.shows.isNotEmpty() }
        .take(1)
        .flatMapLatest {
            flow {
                delay(GUIDE_START_DELAY_MS)
                emitAll(programRepo.getSchedule())
            }
        }
        .map { state ->
            if (state is ProgramUiState.Ready) {
                state.schedule.live.values.toList()
            } else {
                emptyList()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _refreshFailed = MutableStateFlow(false)
    val refreshFailed: StateFlow<Boolean> = _refreshFailed

    fun refresh() {
        // The loading panels deliberately omit Retry because this guard makes a
        // second press a no-op; concurrent callers also share one download.
        if (_isLoading.value) return
        viewModelScope.launch {
            _isLoading.value = true
            _refreshFailed.value = false
            catalogRepo.refreshCatalog()
            _refreshFailed.value = catalogRepo.lastRefreshFailed
            _isLoading.value = false
        }
    }

    fun toggleFavorite(showId: String) {
        viewModelScope.launch { favoritesRepo.toggleFavorite(showId) }
    }

    private companion object {
        /** Long enough for the first frame and the hero image to get the CPU. */
        const val GUIDE_START_DELAY_MS = 1_500L
    }
}
