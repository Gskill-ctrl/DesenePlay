package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.FavoritesRepository
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.Show
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Catalog screen.
 *
 * Provides filtered/sorted/searched shows, channel/age/sort filters persisted
 * via DataStore, kids-mode filtering, and pull-to-refresh.
 */
@HiltViewModel
class CatalogViewModel @Inject constructor(
    private val catalogRepo: CatalogRepository,
    private val dataStorePrefs: DataStorePrefs,
    favoritesRepo: FavoritesRepository,
) : ViewModel() {

    private val _selectedChannel = MutableStateFlow<String?>(null)
    val selectedChannel: StateFlow<String?> = _selectedChannel

    private val _selectedAgeRating = MutableStateFlow<String?>(null)
    val selectedAgeRating: StateFlow<String?> = _selectedAgeRating

    private val _selectedGenre = MutableStateFlow<String?>(null)
    val selectedGenre: StateFlow<String?> = _selectedGenre

    private val _selectedSort = MutableStateFlow("newest")
    val selectedSort: StateFlow<String> = _selectedSort

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    /** Ids in My List, so catalogue cards can draw their saved check. */
    val favoriteIds: StateFlow<Set<String>> = favoritesRepo.getFavorites()
        .map { shows -> shows.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _kidsMode = dataStorePrefs.kidsMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val catalog: StateFlow<Catalog> = catalogRepo.getCatalog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Catalog(emptyList()))

    /** Distinct non-empty genres, for the "Toate genurile" filter. */
    val genres: StateFlow<List<String>> = catalog
        .map { c ->
            c.shows.map { it.genre.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shows: StateFlow<List<Show>> = combine(
        catalog,
        _kidsMode,
        combine(
            _selectedChannel,
            _selectedAgeRating,
            _selectedGenre,
            _selectedSort,
            _searchQuery,
        ) { channel, age, genre, sort, query ->
            FilterState(channel, age, genre, sort, query)
        }
    ) { catalog, kidsMode, filterState ->
        var result = if (kidsMode) {
            catalog.shows.filter { it.ageRating == AgeRating.R3 || it.ageRating == AgeRating.R6 }
        } else {
            catalog.shows
        }
        filterState.channel?.let { ch ->
            result = result.filter { it.channel.name == ch }
        }
        filterState.ageRating?.let { ar ->
            result = result.filter { it.ageRating.label == ar }
        }
        filterState.genre?.let { genre ->
            result = result.filter { it.genre.trim().equals(genre, ignoreCase = true) }
        }
        result = when (filterState.sort) {
            "year" -> result.sortedBy { it.year }
            "newest" -> result.sortedByDescending { it.year }
            else -> result.sortedBy { it.title }
        }
        if (filterState.query.isNotBlank()) {
            val q = filterState.query.lowercase()
            result = result.filter { show ->
                show.title.lowercase().contains(q) || show.description.lowercase().contains(q)
            }
        }
        result
    }
        // Filtering and sorting 85 shows ran on the main thread on every
        // keystroke, because stateIn collects on viewModelScope (Main). The
        // whole list transform is CPU work, so it belongs on Default.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setChannel(channel: String?) {
        _selectedChannel.value = channel
        viewModelScope.launch { dataStorePrefs.setSelectedChannel(channel) }
    }

    fun setAgeRating(age: String?) {
        _selectedAgeRating.value = age
        viewModelScope.launch { dataStorePrefs.setSelectedAgeRating(age) }
    }

    fun setGenre(genre: String?) {
        _selectedGenre.value = genre
    }

    fun setSort(sort: String) {
        _selectedSort.value = sort
        viewModelScope.launch { dataStorePrefs.setSelectedSort(sort) }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /** Reset every filter so the empty-state CTA returns to the full catalog. */
    fun clearFilters() {
        _selectedChannel.value = null
        _selectedAgeRating.value = null
        _selectedGenre.value = null
        _selectedSort.value = "newest"
        _searchQuery.value = ""
        viewModelScope.launch {
            dataStorePrefs.setSelectedChannel(null)
            dataStorePrefs.setSelectedAgeRating(null)
            dataStorePrefs.setSelectedSort("newest")
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            catalogRepo.refreshCatalog()
            _isLoading.value = false
        }
    }

    private data class FilterState(
        val channel: String?,
        val ageRating: String?,
        val genre: String?,
        val sort: String,
        val query: String,
    )
}
