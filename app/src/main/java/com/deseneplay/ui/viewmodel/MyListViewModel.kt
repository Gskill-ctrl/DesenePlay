package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.EpisodeRepository
import com.deseneplay.data.repository.FavoritesRepository
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the My List (favorites) screen.
 * Also exposes continue-watching row.
 */
@HiltViewModel
class MyListViewModel @Inject constructor(
    private val favoritesRepo: FavoritesRepository,
    private val episodeRepo: EpisodeRepository,
    catalogRepo: CatalogRepository,
) : ViewModel() {

    val favorites: StateFlow<List<Show>> = favoritesRepo.getFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<Episode>> = episodeRepo.getContinueWatching()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Poster art for the continue-watching rows, keyed by show id.
     *
     * An [Episode] carries no artwork of its own, so the row has to resolve the
     * show's image; passing the id to Coil asked for a URL that never exists.
     */
    val showImages: StateFlow<Map<String, String>> = catalogRepo.getCatalog()
        .map { catalog -> catalog.shows.associate { it.id to it.imagePath } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun toggleFavorite(showId: String) {
        viewModelScope.launch {
            favoritesRepo.toggleFavorite(showId)
        }
    }
}
