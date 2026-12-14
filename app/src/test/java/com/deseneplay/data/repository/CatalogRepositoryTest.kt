package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.EpisodeDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.entities.EpisodeEntity
import com.deseneplay.data.local.entities.ShowEntity
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.remote.FetchException
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals

class CatalogRepositoryTest {
    private val remoteDataSource = mockk<RemoteDataSource>()
    private val showDao = mockk<ShowDao>()
    private val episodeDao = mockk<EpisodeDao>()
    private val dataStorePrefs = mockk<DataStorePrefs>(relaxed = true)
    private lateinit var repository: CatalogRepository

    @Before
    fun setup() {
        repository = CatalogRepository(remoteDataSource, showDao, episodeDao, dataStorePrefs)
    }

    @Test
    fun `refreshCatalog calls remote and saves to room`() = runTest {
        val catalog = Catalog(listOf(
            Show(
                id = "cx-test",
                title = "Test Show",
                year = 2020,
                channel = Channel.Jetix,
                ageRating = AgeRating.R6,
                genre = "",
                description = "Desc",
                imagePath = "https://example.com/img.webp",
                slug = "test-show",
                type = ShowType.Series,
                published = true,
                episodeCount = 10,
            )
        ))

        coEvery { remoteDataSource.fetchCatalog() } returns catalog
        coEvery { showDao.deleteAll() } returns Unit
        coEvery { showDao.upsertAll(any()) } returns Unit
        coEvery { episodeDao.getAllWithMediaUrl() } returns emptyList()
        coEvery { episodeDao.insertAll(any()) } returns Unit

        val result = repository.refreshCatalog()

        assertEquals(1, result.shows.size)
        assertEquals("Test Show", result.shows[0].title)
        coVerify { showDao.deleteAll() }
        coVerify { showDao.upsertAll(any()) }
    }

    @Test
    fun `refreshCatalog keeps previously resolved media urls`() = runTest {
        val show = Show(
            id = "cx-test",
            title = "Test Show",
            year = 2020,
            channel = Channel.Jetix,
            ageRating = AgeRating.R6,
            genre = "",
            description = "Desc",
            imagePath = "",
            slug = "test-show",
            type = ShowType.Series,
            published = true,
            episodeCount = 1,
            episodes = listOf(
                com.deseneplay.domain.models.Episode(
                    id = "cx-test-1-1",
                    showId = "cx-test",
                    season = 1,
                    number = 1,
                    name = "Pilot",
                    mediaUrl = "",
                    runtimeSeconds = 300,
                    completed = false,
                    available = true,
                ),
            ),
        )
        val signed = "https://media.deseneplay.com/movies/cx-test/season-1/episode-1/a.mp4?e=9999999999&s=sig"
        val inserted = slot<List<EpisodeEntity>>()

        coEvery { remoteDataSource.fetchCatalog() } returns Catalog(listOf(show))
        coEvery { showDao.deleteAll() } returns Unit
        coEvery { showDao.upsertAll(any()) } returns Unit
        coEvery { episodeDao.getAllWithMediaUrl() } returns listOf(
            EpisodeEntity("cx-test", 1, 1, "Pilot", signed, 300, false, true),
        )
        coEvery { episodeDao.insertAll(capture(inserted)) } returns Unit

        repository.refreshCatalog()

        assertEquals(signed, inserted.captured.single().mediaUrl)
        // One bulk insert for the whole catalog, not one per show.
        coVerify(exactly = 1) { episodeDao.insertAll(any()) }
    }

    @Test
    fun `getShow attaches episodes stored in Room`() = runBlocking {
        coEvery { showDao.getBySlug("test-show") } returns ShowEntity(
            id = "cx-test",
            title = "Test Show",
            year = 2020,
            channel = "Jetix",
            ageRating = "R6",
            genre = "",
            description = "Desc",
            imagePath = "",
            slug = "test-show",
            type = "series",
            published = true,
            episodeCount = 2,
        )
        coEvery { episodeDao.getEpisodesByShow("cx-test") } returns listOf(
            EpisodeEntity("cx-test", 1, 1, "Pilot", "", 300, false, true),
            EpisodeEntity("cx-test", 1, 2, "Second", "", 300, false, true),
        )

        val show = withTimeout(5_000) {
            repository.getShow("test-show").filterNotNull().first()
        }


        assertEquals(2, show.episodes.size)
        assertEquals("Pilot", show.episodes.first().name)
    }

    @Test
    fun `refreshCatalog returns local cache on network failure`() = runTest {
        coEvery { remoteDataSource.fetchCatalog() } throws FetchException("Network error")
        coEvery { showDao.getAll() } returns emptyList()

        val result = repository.refreshCatalog()

        assertEquals(Catalog(emptyList()), result)
    }
}