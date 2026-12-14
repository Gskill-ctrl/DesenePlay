package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CollectionsRepository
import com.deseneplay.domain.models.Show
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Collections screen.
 *
 * Derives collections from the catalog (decades, age groups, duration).
 * [retry] re-runs the derivation for the empty/error CTA.
 */
@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val collectionsRepo: CollectionsRepository,
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _collections = MutableStateFlow<Map<String, List<Show>>>(emptyMap())
    val collections: StateFlow<Map<String, List<Show>>> = _collections

    init {
        load()
    }

    fun retry() {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            _collections.value = collectionsRepo.getCollections()
            _isLoading.value = false
        }
    }
}
