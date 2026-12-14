package com.deseneplay.data.remote

import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.CinemaInfo
import com.deseneplay.domain.models.LobbyInfo
import com.deseneplay.domain.models.ProgramSchedule

/**
 * Interface for fetching catalog data from DesenePlay.
 *
 * The concrete `HtmlBootstrapFetcher` implements this by parsing the bootstrap
 * JSON from the site's HTML.
 */
interface RemoteDataSource {
    suspend fun fetchCatalog(): Catalog

    /** Daily broadcast guide from `/program/` (time-sensitive: cache ≤ 15 min). */
    suspend fun fetchProgramSchedule(): ProgramSchedule

    /** Community lobby from `/lobby/` (announcements + presence). */
    suspend fun fetchLobby(): LobbyInfo

    /** Watch-party cinema hub from `/cinema/` (upcoming screenings). */
    suspend fun fetchCinema(): CinemaInfo
}