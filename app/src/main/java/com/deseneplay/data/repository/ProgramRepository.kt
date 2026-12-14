package com.deseneplay.data.repository

import android.util.Log
import com.deseneplay.data.local.dao.ProgramDao
import com.deseneplay.data.local.entities.ProgramCacheEntity
import com.deseneplay.data.local.entities.ProgramSlotEntity
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ProgramEpisode
import com.deseneplay.domain.models.ProgramLive
import com.deseneplay.domain.models.ProgramSchedule
import com.deseneplay.domain.models.ProgramSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Program TV guide repository.
 *
 * The `/program/` page carries ~6.4 MB of JSON (~320 KB compressed), so the
 * decoded grid is stored in Room with the time it was fetched. A cold start
 * inside the 30-minute window reads the rows instead of downloading and parsing
 * the page, which used to cost about 4.5 s of CPU next to Home's first frames.
 *
 * Slots are absolute epoch windows, so the "what is on now" state is derived
 * from the device clock in the UI; only schedule *edits* need a refetch. On
 * fetch failure we serve the last known schedule with an [isStale] marker
 * rather than an error.
 */
@Singleton
class ProgramRepository @Inject constructor(
    private val remoteDataSource: RemoteDataSource,
    private val programDao: ProgramDao,
) {
    private var cached: ProgramSchedule? = null

    fun getSchedule(): Flow<ProgramUiState> = flow {
        val stored = runCatching { programDao.load() }.getOrNull()
        val nowSec = System.currentTimeMillis() / 1000
        val storedSchedule = stored?.toSchedule(nowSec)
        val fresh = stored != null &&
            System.currentTimeMillis() - stored.meta.fetchedAt < THIRTY_MINUTES

        val known = cached ?: storedSchedule
        if (known != null) {
            cached = known
            emit(ProgramUiState.Ready(known, isStale = !fresh))
            if (fresh) return@flow
        } else {
            emit(ProgramUiState.Loading)
        }

        try {
            val latest = remoteDataSource.fetchProgramSchedule()
            cached = latest
            runCatching { store(latest) }
            emit(ProgramUiState.Ready(latest, isStale = false))
        } catch (e: Exception) {
            Log.w(TAG, "Program fetch failed", e)
            if (known == null) emit(ProgramUiState.Error(e.message ?: "Program fetch failed"))
            // else: the stale emission above already covers this session.
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun store(schedule: ProgramSchedule) {
        programDao.save(
            meta = ProgramCacheEntity(
                dayLabel = schedule.dayLabel,
                nowEpochSec = schedule.nowEpochSec,
                fetchedAt = System.currentTimeMillis(),
            ),
            slots = schedule.grid.values.flatten().map { it.toEntity() },
        )
    }

    private fun ProgramSlot.toEntity(): ProgramSlotEntity = ProgramSlotEntity(
        channel = channel.name,
        startEpochSec = startEpochSec,
        endEpochSec = endEpochSec,
        showId = showId,
        showTitle = showTitle,
        showSlug = showSlug,
        season = episode?.season,
        number = episode?.number,
        available = episode?.available,
    )

    private fun ProgramDao.StoredGuide.toSchedule(nowSec: Long): ProgramSchedule {
        val grid = slots
            .mapNotNull { row ->
                val channel = row.channel.toChannelOrNull() ?: return@mapNotNull null
                channel to row.toSlot(channel)
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, rows) -> rows.sortedBy { it.startEpochSec } }

        // `now`/`next` are derived, not stored: they follow the device clock.
        val live = grid.mapValues { (channel, rows) ->
            ProgramLive(
                channel = channel,
                now = rows.firstOrNull { nowSec in it.startEpochSec..it.endEpochSec },
                next = rows.firstOrNull { it.startEpochSec > nowSec },
            )
        }
        return ProgramSchedule(
            dayLabel = meta.dayLabel,
            nowEpochSec = nowSec,
            live = live,
            grid = grid,
        )
    }

    private fun ProgramSlotEntity.toSlot(channel: Channel): ProgramSlot = ProgramSlot(
        channel = channel,
        startEpochSec = startEpochSec,
        endEpochSec = endEpochSec,
        showId = showId,
        showTitle = showTitle,
        showSlug = showSlug,
        episode = season?.let { s ->
            number?.let { n -> ProgramEpisode(s, n, available == true) }
        },
    )

    private fun String.toChannelOrNull(): Channel? =
        Channel.entries.firstOrNull { it.name == this && it != Channel.Unknown }

    /** Slots of [channel] overlapping the current hour (±30 min) for timeline view. */
    fun ProgramSchedule.visibleWindow(
        channel: Channel,
        epochSec: Long = nowEpochSec,
        beforeSec: Long = 30 * 60,
        afterSec: Long = 90 * 60,
    ): List<ProgramSlot> =
        (grid[channel] ?: emptyList()).filter {
            it.endEpochSec > epochSec - beforeSec && it.startEpochSec < epochSec + afterSec
        }

    sealed interface ProgramUiState {
        data object Loading : ProgramUiState
        data class Ready(val schedule: ProgramSchedule, val isStale: Boolean) : ProgramUiState
        data class Error(val message: String) : ProgramUiState
    }

    companion object {
        private const val TAG = "ProgramRepository"
        const val THIRTY_MINUTES = 30 * 60 * 1000L
    }
}
