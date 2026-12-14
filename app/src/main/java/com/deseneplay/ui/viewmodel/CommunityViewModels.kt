package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CommunityRepository
import com.deseneplay.domain.models.CinemaInfo
import com.deseneplay.domain.models.LobbyInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LobbyViewModel @Inject constructor(
    private val communityRepo: CommunityRepository,
) : ViewModel() {
    private val retries = MutableStateFlow(0)

    val state: StateFlow<CommunityRepository.CommunityUiState<LobbyInfo>> =
        retries.flatMapLatest { communityRepo.getLobby() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000),
                CommunityRepository.CommunityUiState.Loading)

    fun retry() {
        retries.value += 1
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CinemaViewModel @Inject constructor(
    private val communityRepo: CommunityRepository,
) : ViewModel() {
    private val retries = MutableStateFlow(0)

    val state: StateFlow<CommunityRepository.CommunityUiState<CinemaInfo>> =
        retries.flatMapLatest { communityRepo.getCinema() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000),
                CommunityRepository.CommunityUiState.Loading)

    fun retry() {
        retries.value += 1
    }
}
