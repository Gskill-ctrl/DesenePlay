package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.ProgramDao
import com.deseneplay.data.local.entities.ProgramCacheEntity
import com.deseneplay.data.local.entities.ProgramSlotEntity
import com.deseneplay.data.remote.FetchException
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ProgramEpisode
import com.deseneplay.domain.models.ProgramLive
import com.deseneplay.domain.models.ProgramSchedule
import com.deseneplay.domain.models.ProgramSlot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ProgramRepositoryTest {

    /** In-memory stand-in for the Room rows, using the DAO's own transaction helpers. */
    private class FakeProgramDao : ProgramDao {
        var meta: ProgramCacheEntity? = null
        var rows: List<ProgramSlotEntity> = emptyList()

        override suspend fun meta(): ProgramCacheEntity? = meta

        override suspend fun slots(): List<ProgramSlotEntity> = rows

        override suspend fun putMeta(meta: ProgramCacheEntity) {
            this.meta = meta
        }

        override suspend fun insertSlots(slots: List<ProgramSlotEntity>) {
            rows = rows + slots
        }

        override suspend fun clearSlots() {
            rows = emptyList()
        }
    }

    private val remote = mockk<RemoteDataSource>()
    private lateinit var dao: FakeProgramDao
    private lateinit var repository: ProgramRepository

    private val schedule = ProgramSchedule(
        dayLabel = "Grila de 24.10.2026",
        nowEpochSec = 1792868901L,
        live = mapOf(
            Channel.Jetix to ProgramLive(
                channel = Channel.Jetix,
                now = ProgramSlot(Channel.Jetix, 1792868000, 1792869000, "id", "Now Show", "now-show"),
                next = ProgramSlot(Channel.Jetix, 1792869000, 1792870000, "id", "Next Show", "next-show"),
            ),
        ),
        grid = mapOf(
            Channel.Jetix to listOf(
                ProgramSlot(
                    channel = Channel.Jetix,
                    startEpochSec = 1792868000,
                    endEpochSec = 1792869000,
                    showId = "id",
                    showTitle = "Now Show",
                    showSlug = "now-show",
                    episode = ProgramEpisode(season = 3, number = 7, available = true),
                ),
                ProgramSlot(Channel.Jetix, 1792869000, 1792870000, "id", "Next Show", "next-show"),
                // Outside the +90min window:
                ProgramSlot(Channel.Jetix, 1792880000, 1792881000, "id", "Late Show", "late-show"),
            ),
        ),
    )

    @Before
    fun setup() {
        dao = FakeProgramDao()
        repository = ProgramRepository(remote, dao)
    }

    @Test
    fun `first fetch emits loading then ready and stores the grid`() = runTest {
        coEvery { remote.fetchProgramSchedule() } returns schedule

        val states = repository.getSchedule().toList()

        assertIs<ProgramRepository.ProgramUiState.Loading>(states.first())
        val ready = states.last()
        assertIs<ProgramRepository.ProgramUiState.Ready>(ready)
        assertEquals(false, ready.isStale)
        assertEquals(schedule.dayLabel, ready.schedule.dayLabel)
        assertEquals(schedule.grid.values.flatten().size, dao.rows.size)
        assertNotNull(dao.meta)
    }

    @Test
    fun `a stored guide inside the window is served without a fetch`() = runTest {
        dao.meta = ProgramCacheEntity(
            dayLabel = schedule.dayLabel,
            nowEpochSec = schedule.nowEpochSec,
            fetchedAt = System.currentTimeMillis(),
        )
        dao.rows = listOf(
            ProgramSlotEntity(
                channel = "Jetix",
                startEpochSec = 1792868000,
                endEpochSec = 1792869000,
                showId = "id",
                showTitle = "Now Show",
                showSlug = "now-show",
                season = 3,
                number = 7,
                available = true,
            ),
        )

        val states = repository.getSchedule().toList()

        val ready = assertIs<ProgramRepository.ProgramUiState.Ready>(states.single())
        assertEquals(false, ready.isStale)
        assertEquals("Grila de 24.10.2026", ready.schedule.dayLabel)
        assertEquals("Now Show", ready.schedule.grid[Channel.Jetix]?.single()?.showTitle)
        assertEquals(3, ready.schedule.grid[Channel.Jetix]?.single()?.episode?.season)
        coVerify(exactly = 0) { remote.fetchProgramSchedule() }
    }

    @Test
    fun `a stored guide outside the window is served stale and then refreshed`() = runTest {
        dao.meta = ProgramCacheEntity(
            dayLabel = "Grila veche",
            nowEpochSec = 1792868901L,
            fetchedAt = System.currentTimeMillis() - ProgramRepository.THIRTY_MINUTES - 1,
        )
        coEvery { remote.fetchProgramSchedule() } returns schedule

        val states = repository.getSchedule().toList()

        val stale = assertIs<ProgramRepository.ProgramUiState.Ready>(states.first())
        assertTrue(stale.isStale)
        val fresh = assertIs<ProgramRepository.ProgramUiState.Ready>(states.last())
        assertEquals(false, fresh.isStale)
        coVerify(exactly = 1) { remote.fetchProgramSchedule() }
    }

    @Test
    fun `error without cache and without rows emits an error state`() = runTest {
        coEvery { remote.fetchProgramSchedule() } throws FetchException("HTTP 503")

        val states = repository.getSchedule().toList()

        assertIs<ProgramRepository.ProgramUiState.Error>(states.last())
    }

    @Test
    fun `visibleWindow keeps slots overlapping now plus lookahead`() {
        val window = with(repository) { schedule.visibleWindow(Channel.Jetix) }
        assertEquals(listOf("Now Show", "Next Show"), window.map { it.showTitle })
        assertTrue(window.none { it.showTitle == "Late Show" })
    }
}
