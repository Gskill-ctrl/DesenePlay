package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.EpisodeRepository
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.WatchHistory
import com.deseneplay.ui.tvx.player.ClarityPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Watch screen.
 *
 * Drives media URL resolution, watch-history progress, and the current show/episode
 * context. The active show ID, season, and episode number are set via [load] so that
 * Hilt does not need assisted injection for navigation arguments.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WatchViewModel @Inject constructor(
    private val episodeRepo: EpisodeRepository,
    private val catalogRepo: CatalogRepository,
    private val dataStorePrefs: DataStorePrefs,
) : ViewModel() {

    private val _showId = MutableStateFlow<String?>(null)
    private val _season = MutableStateFlow(1)
    private val _episodeNum = MutableStateFlow(1)
    private val _refreshTrigger = MutableStateFlow(0)

    /**
     * Full show entity (used to find next episode and display metadata).
     */
    val show: StateFlow<Show?> = _showId
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest { id -> catalogRepo.getShow(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Fresh signed media URL for the current episode.
     * Changes are triggered by [load] or by calling [refreshMediaUrl].
     * Returns null if the episode has no published source (available=false or blank mediaUrl).
     */
    val mediaUrl: StateFlow<String?> = combine(
        _showId, _season, _episodeNum, _refreshTrigger
    ) { showId, season, ep, refresh ->
        MediaRequest(showId, season, ep, refresh)
    }.flatMapLatest { request ->
        if (request.showId == null) flowOf(null as String?)
        else flow {
            try {
                emit(
                    episodeRepo.getMediaUrl(
                        showId = request.showId,
                        season = request.season,
                        number = request.episode,
                        // A retry must bypass the memoised signature, otherwise
                        // the player is handed the URL that just failed.
                        forceRefresh = request.refresh > 0,
                    )
                )
            } catch (e: EpisodeRepository.EpisodeNotFoundException) {
                // The episode page published no source — emit null so the player
                // shows the "Sursa video este în pregătire" state.
                emit(null)
            }
        }.flowOn(Dispatchers.IO) // MediaUrlFetcher uses synchronous OkHttp; keep it off the main thread.
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private data class MediaRequest(
        val showId: String?,
        val season: Int,
        val episode: Int,
        val refresh: Int,
    )

    /**
     * Watch-history for the current episode (position, completed flag).
     */
    val progress: StateFlow<WatchHistory?> = combine(
        _showId, _season, _episodeNum
    ) { showId, season, ep ->
        if (showId == null) null else "${showId}-$season-$ep"
    }.flatMapLatest { episodeId ->
        if (episodeId == null) flowOf(null as WatchHistory?)
        else episodeRepo.getProgress(episodeId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * The [Episode] entity for the currently loaded season/episode.
     */
    val currentEpisode: StateFlow<Episode?> = combine(show, _season, _episodeNum) { show, season, ep ->
        show?.episodes?.find { it.season == season && it.number == ep }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Called from the UI when the screen is composed to load the target episode.
     */
    fun load(showId: String, season: Int, episode: Int) {
        _showId.value = showId
        _season.value = season
        _episodeNum.value = episode
    }

    /**
     * Persist current playback position and completion status.
     */
    fun markPosition(positionMs: Long, completed: Boolean) {
        viewModelScope.launch {
            val ep = _episodeNum.value
            val season = _season.value
            val id = _showId.value ?: return@launch
            episodeRepo.markWatched("$id-$season-$ep", positionMs, completed)
        }
    }

    /**
     * Force a fresh media URL fetch (e.g. on playback error retry).
     */
    fun refreshMediaUrl() {
        _refreshTrigger.value++
    }

    /**
     * Playback speed preference persisted in DataStore.
     */
    val playbackSpeed: StateFlow<Float> = dataStorePrefs.playerSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    /**
     * Persist a speed picked in the phone's speed pill. Profil's slider and the
     * TV player read the same preference, so one setting drives all surfaces.
     */
    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch { dataStorePrefs.setPlayerSpeed(speed) }
    }

    /**
     * TV clarity preset (sharpen pass). Falls back to the device-appropriate
     * default until the viewer picks one in Profil.
     */
    val clarity: StateFlow<ClarityPreset> = dataStorePrefs.tvClarity
        .map { ClarityPreset.fromKey(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ClarityPreset.defaultForCurrentDevice(),
        )
}
