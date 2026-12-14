package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.toEntity
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollectionsRepositoryTest {
    private val showDao = mockk<ShowDao>()
    private lateinit var repository: CollectionsRepository

    @Before
    fun setup() {
        repository = CollectionsRepository(showDao)
    }

    @Test
    fun `getCollections returns all collection types`() = runTest {
        val shows = listOf(
            Show(id = "s1", title = "Old", year = 1985, channel = Channel.Boomerang,
                ageRating = AgeRating.R6, genre = "", description = "", imagePath = "",
                slug = "old", type = ShowType.Series, published = true, episodeCount = 10),
            Show(id = "s2", title = "New", year = 2020, channel = Channel.Jetix,
                ageRating = AgeRating.R9, genre = "", description = "", imagePath = "",
                slug = "new", type = ShowType.Series, published = true, episodeCount = 10),
            Show(id = "s3", title = "Kids", year = 2000, channel = Channel.Minimax,
                ageRating = AgeRating.R3, genre = "", description = "", imagePath = "",
                slug = "kids", type = ShowType.Series, published = true, episodeCount = 10),
        )
        coEvery { showDao.getAll() } returns shows.map { it.toEntity() }

        val collections = repository.getCollections()

        assertEquals(6, collections.size)
        assertTrue(collections["pre-1990"]?.any { it.year == 1985 } == true)
        assertTrue(collections["1990s"] == null || collections["1990s"]!!.isEmpty())
        assertTrue(collections["2000s"]?.any { it.year == 2000 } == true)
        assertTrue(collections["ages-3+"]?.any { it.ageRating == AgeRating.R3 } == true)
    }
}