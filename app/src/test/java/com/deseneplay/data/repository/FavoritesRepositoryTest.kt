package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.FavoriteDao
import com.deseneplay.data.local.dao.ShowDao
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FavoritesRepositoryTest {
    private val favoriteDao = mockk<FavoriteDao>()
    private val showDao = mockk<ShowDao>()
    private lateinit var repository: FavoritesRepository

    @Before
    fun setup() {
        repository = FavoritesRepository(favoriteDao, showDao)
    }

    @Test
    fun `toggleFavorite adds when not present`() = runTest {
        coEvery { favoriteDao.countFavorites("cx-test") } returns 0
        coEvery { favoriteDao.upsert(any()) } returns Unit

        repository.toggleFavorite("cx-test")

        coVerify { favoriteDao.upsert(any()) }
        coVerify(exactly = 0) { favoriteDao.delete(any()) }
    }

    @Test
    fun `toggleFavorite removes when already present`() = runTest {
        coEvery { favoriteDao.countFavorites("cx-test") } returns 1
        coEvery { favoriteDao.delete("cx-test") } returns Unit

        repository.toggleFavorite("cx-test")

        coVerify { favoriteDao.delete("cx-test") }
        coVerify(exactly = 0) { favoriteDao.upsert(any()) }
    }

    @Test
    fun `isFavoriteOnce reports the stored row instead of a placeholder`() = runTest {
        coEvery { favoriteDao.countFavorites("in-list") } returns 1
        coEvery { favoriteDao.countFavorites("not-list") } returns 0

        assertTrue(repository.isFavoriteOnce("in-list"))
        assertFalse(repository.isFavoriteOnce("not-list"))
    }

    /**
     * The detail screen used to call `isFavorite(id).first()`, which is the
     * `stateIn` view: it answers `false` from `initialValue` before the table
     * has been read, so an already-saved show opened showing "Adaugă" and
     * flipped a beat later. `observeFavorite` has no placeholder.
     */
    @Test
    fun `observeFavorite first emission is the table value`() = runTest {
        every { favoriteDao.observeCount("cx-test") } returns flowOf(3)

        assertTrue(repository.observeFavorite("cx-test").first())
    }

    @Test
    fun `observeFavorite follows writes`() = runTest {
        every { favoriteDao.observeCount("cx-test") } returns flowOf(1, 0)

        assertEquals(listOf(true, false), repository.observeFavorite("cx-test").toList())
    }
}