package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.ProgramRepository
import com.deseneplay.data.repository.ProgramRepository.ProgramUiState
import com.deseneplay.domain.models.Show
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * ViewModel for the Program TV screen.
 *
 * The repository revalidates on its own TTL; [retry] forces a fresh collection
 * after a failed or stale load. [showsBySlug] lets guide slots draw posters.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgramViewModel @Inject constructor(
    private val programRepository: ProgramRepository,
    catalogRepo: CatalogRepository,
) : ViewModel() {

    private val retries = MutableStateFlow(0)

    val state: StateFlow<ProgramUiState> = retries
        .flatMapLatest { programRepository.getSchedule() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProgramUiState.Loading,
        )

    /** Catalogue shows keyed by slug, for the guide's poster cells. */
    val showsBySlug: StateFlow<Map<String, Show>> = catalogRepo.getCatalog()
        .map { catalog -> catalog.shows.associateBy { it.slug } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap(),
        )

    fun retry() {
        retries.value += 1
    }
}
