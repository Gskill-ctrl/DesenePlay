package com.deseneplay.data.repository

import android.util.Log
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.domain.models.CinemaInfo
import com.deseneplay.domain.models.LobbyInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Community hubs (lobby + cinema). These pages change rarely compared to the
 * live guide, so the in-memory cache lives for [SIXTY_MINUTES]; on failure we
 * serve the last known value marked stale. Each of these pages re-ships the
 * whole ~533 KB catalog bootstrap for a payload of a few hundred bytes, so
 * fetching them less often is the cheapest lever this app has.
 */
@Singleton
class CommunityRepository @Inject constructor(
    private val remoteDataSource: RemoteDataSource,
) {
    private var lobby: LobbyInfo? = null
    private var lobbyAt = 0L
    private var cinema: CinemaInfo? = null
    private var cinemaAt = 0L

    sealed interface CommunityUiState<out T> {
        data object Loading : CommunityUiState<Nothing>
        data class Ready<T>(val data: T, val isStale: Boolean) : CommunityUiState<T>
        data class Error(val message: String) : CommunityUiState<Nothing>
    }

    fun getLobby(): Flow<CommunityUiState<LobbyInfo>> = flow {
        val cached = lobby
        if (cached != null && isFresh(lobbyAt)) {
            emit(CommunityUiState.Ready(cached, isStale = false))
            return@flow
        }
        if (cached != null) emit(CommunityUiState.Ready(cached, isStale = true))
        else emit(CommunityUiState.Loading)
        runCatching { remoteDataSource.fetchLobby() }
            .onSuccess {
                lobby = it
                lobbyAt = System.currentTimeMillis()
                emit(CommunityUiState.Ready(it, isStale = false))
            }
            .onFailure {
                Log.w(TAG, "Lobby fetch failed", it)
                if (cached == null) {
                    emit(CommunityUiState.Error(it.message ?: "Lobby fetch failed"))
                }
            }
    }.flowOn(Dispatchers.IO)

    fun getCinema(): Flow<CommunityUiState<CinemaInfo>> = flow {
        val cached = cinema
        if (cached != null && isFresh(cinemaAt)) {
            emit(CommunityUiState.Ready(cached, isStale = false))
            return@flow
        }
        if (cached != null) emit(CommunityUiState.Ready(cached, isStale = true))
        else emit(CommunityUiState.Loading)
        runCatching { remoteDataSource.fetchCinema() }
            .onSuccess {
                cinema = it
                cinemaAt = System.currentTimeMillis()
                emit(CommunityUiState.Ready(it, isStale = false))
            }
            .onFailure {
                Log.w(TAG, "Cinema fetch failed", it)
                if (cached == null) {
                    emit(CommunityUiState.Error(it.message ?: "Cinema fetch failed"))
                }
            }
    }.flowOn(Dispatchers.IO)

    private fun isFresh(at: Long) = System.currentTimeMillis() - at < SIXTY_MINUTES

    companion object {
        private const val TAG = "CommunityRepository"
        private const val SIXTY_MINUTES = 60 * 60 * 1000L
    }
}
