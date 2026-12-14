package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.EpisodeDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.dao.WatchHistoryDao
import com.deseneplay.data.local.entities.EpisodeEntity
import com.deseneplay.data.local.entities.ShowEntity
import com.deseneplay.data.local.entities.WatchHistoryEntity
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.remote.MediaUrlSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EpisodeRepositoryTest {
    private val mediaUrlSource = mockk<MediaUrlSource>()
    private val showDao = mockk<ShowDao>()
    private val episodeDao = mockk<EpisodeDao>()
    private val watchHistoryDao = mockk<WatchHistoryDao>()
    private val dataStorePrefs = mockk<DataStorePrefs>(relaxed = true)
    private lateinit var repository: EpisodeRepository

    @Before
    fun setup() {
        // The tests use ids that do not need slug mapping unless they say so;
        // an unstubbed relaxed DAO would return a mock show with a blank id.
        coEvery { showDao.getById(any()) } returns null
        coEvery { showDao.getBySlug(any()) } returns null
        repository = EpisodeRepository(
            mediaUrlSource,
            showDao,
            episodeDao,
            watchHistoryDao,
            dataStorePrefs,
        )
    }

    @Test
    fun `getMediaUrl returns cached URL when not expired`() = runTest {
        val url = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/test.mp4?e=${System.currentTimeMillis() / 1000 + 7200}&s=sig"
        val episode = EpisodeEntity("cx-test", 1, 1, "Ep 1", url, 1360, false, true)
        coEvery { episodeDao.getEpisode("cx-test", 1, 1) } returns episode

        val result = repository.getMediaUrl("cx-test", 1, 1)

        assertEquals(url, result)
    }

    @Test
    fun `getMediaUrl refreshes when within 5min of expiry`() = runTest {
        val soonExpiring = System.currentTimeMillis() / 1000 + 290 // 4min 50sec left
        val url = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/test.mp4?e=$soonExpiring&s=sig"
        val episode = EpisodeEntity("cx-test", 1, 1, "Ep 1", url, 1360, false, true)
        coEvery { episodeDao.getEpisode("cx-test", 1, 1) } returns episode

        val freshUrl = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/test.mp4?e=${System.currentTimeMillis() / 1000 + 7200}&s=newsig"
        coEvery { mediaUrlSource.fetch("cx-test", 1, 1, false) } returns freshUrl
        coEvery { episodeDao.updateMediaUrl("cx-test", 1, 1, freshUrl) } returns Unit

        val result = repository.getMediaUrl("cx-test", 1, 1)

        assertEquals(freshUrl, result)
    }

    @Test
    fun `getMediaUrl resolves a blank catalog URL from the episode page`() = runTest {
        val show = ShowEntity(
            id = "cx-test",
            title = "Test",
            year = 2020,
            channel = "Jetix",
            ageRating = "6+",
            genre = "",
            description = "",
            imagePath = "",
            slug = "test",
            type = "series",
            published = true,
            episodeCount = 1,
        )
        val episode = EpisodeEntity("cx-test", 1, 1, "Ep 1", "", 1360, false, true)
        val freshUrl = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/test.mp4?e=${System.currentTimeMillis() / 1000 + 7200}&s=newsig"

        coEvery { showDao.getById("cx-test") } returns show
        coEvery { episodeDao.getEpisode("cx-test", 1, 1) } returns episode
        coEvery { mediaUrlSource.fetch("test", 1, 1, false) } returns freshUrl
        coEvery { episodeDao.updateMediaUrl("cx-test", 1, 1, freshUrl) } returns Unit

        val result = repository.getMediaUrl("cx-test", 1, 1)

        assertEquals(freshUrl, result)
        coVerify { episodeDao.updateMediaUrl("cx-test", 1, 1, freshUrl) }
    }

    @Test
    fun `retry forces a fresh signature instead of the cached URL`() = runTest {
        val today = System.currentTimeMillis() / 1000
        val cached = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/test.mp4?e=${today + 7200}&s=old"
        val resigned = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/test.mp4?e=${today + 7200}&s=new"
        coEvery { episodeDao.getEpisode("cx-test", 1, 1) } returns
            EpisodeEntity("cx-test", 1, 1, "Ep 1", cached, 1360, false, true)
        coEvery { mediaUrlSource.fetch("cx-test", 1, 1, true) } returns resigned
        coEvery { episodeDao.updateMediaUrl("cx-test", 1, 1, resigned) } returns Unit

        val result = repository.getMediaUrl("cx-test", 1, 1, forceRefresh = true)

        assertEquals(resigned, result)
        coVerify { mediaUrlSource.fetch("cx-test", 1, 1, true) }
    }

    @Test
    fun `markWatched upserts watch history and marks episode completed`() = runTest {
        val history = WatchHistoryEntity(
            episodeId = "cx-test-1-1",
            positionMs = 5000L,
            completed = true,
            lastPlayedAt = 1000L,
        )
        coEvery { watchHistoryDao.upsert(any()) } returns Unit
        coEvery { episodeDao.markCompleted("cx-test", 1, 1, true) } returns Unit

        repository.markWatched("cx-test-1-1", 5000L, true)

        coVerify { watchHistoryDao.upsert(any()) }
        coVerify { episodeDao.markCompleted("cx-test", 1, 1, true) }
    }

    @Test
    fun `markWatched handles showId with dashes`() = runTest {
        coEvery { watchHistoryDao.upsert(any()) } returns Unit
        coEvery { episodeDao.markCompleted("cx-test-extra", 2, 3, false) } returns Unit

        repository.markWatched("cx-test-extra-2-3", 1000L, false)

        coVerify { episodeDao.markCompleted("cx-test-extra", 2, 3, false) }
    }

    @Test
    fun `getProgress returns correct position from watch history`() = runTest {
        val history = WatchHistoryEntity(
            episodeId = "cx-test-1-1",
            positionMs = 42000L,
            completed = false,
            lastPlayedAt = 5000L,
        )
        coEvery { watchHistoryDao.get("cx-test-1-1") } returns history

        val result = repository.getProgress("cx-test-1-1")
        // stateIn(WhileSubscribed) starts with initialValue; wait for the real
        // emission from the upstream flow instead of reading .value directly.
        // (Smart cast doesn't propagate through first{}, so !! is justified here.)
        val value = result.first { it != null }!!
        assertEquals(42000L, value.positionMs)
    }

    @Test
    fun `getContinueWatching orders by lastPlayedAt desc`() = runTest {
        val histories = listOf(
            WatchHistoryEntity("cx-test-1-1", 1000L, false, 3000L),
            WatchHistoryEntity("cx-test-1-2", 2000L, false, 4000L),
            WatchHistoryEntity("cx-test-1-3", 3000L, false, 2000L),
        )
        val episodes = listOf(
            EpisodeEntity("cx-test", 1, 1, "Ep 1", "url1", 100, false, true),
            EpisodeEntity("cx-test", 1, 2, "Ep 2", "url2", 100, false, true),
            EpisodeEntity("cx-test", 1, 3, "Ep 3", "url3", 100, false, true),
        )
        coEvery { watchHistoryDao.getContinueWatching(10) } returns histories
        coEvery { episodeDao.getEpisode("cx-test", 1, 1) } returns episodes[0]
        coEvery { episodeDao.getEpisode("cx-test", 1, 2) } returns episodes[1]
        coEvery { episodeDao.getEpisode("cx-test", 1, 3) } returns episodes[2]

        val result = repository.getContinueWatching()
        // Wait for the real list emission (initialValue is emptyList()).
        val list = result.first { it.isNotEmpty() }
        assertEquals(3, list.size)
        // Episodes should be ordered by lastPlayedAt desc: 4000, 3000, 2000
        assertEquals("cx-test-1-2", list[0].id)
        assertEquals("cx-test-1-1", list[1].id)
        assertEquals("cx-test-1-3", list[2].id)
    }
}