# com.deseneplay.data — data layer

Ingests DesenePlay.com, persists to Room, and serves domain objects. Dependency direction: `data → domain`; `data` never depends on `ui`.

## Ingestion

`data/remote/` — `RemoteDataSource` is the ingestion interface; `HtmlBootstrapFetcher` is the HTML implementation that extracts the `<script id="deseneplay-bootstrap">` JSON blob (85 shows with full episode lists). `MediaUrlFetcher`/`MediaUrlSource` resolve stream URLs, `RobotsPolicy` gates what may be fetched, `SiteCookieJar` keeps the site session. Wire DTOs (`BootstrapRawDto`, `ProgramRawDto`) under `data/parser/dto/` deserialize the blob.

## Repositories

`data/repository/` — seven `@Singleton` repositories, each constructor-injecting the DAOs it needs plus `RemoteDataSource` and `DataStorePrefs`:

- `CatalogRepository` — the core. `getCatalog()` returns a `Flow<Catalog>` serving the in-memory cache when fresh (< 24h, `TWENTY_FOUR_HOURS`), falling back to Room for partial offline, and refreshing in the background on `SupervisorJob() + Dispatchers.IO`. `refreshCatalog()` is `suspend`; on failure it returns the cached/local catalog rather than throwing. Also `getShow(identifier)`, `search(query)`, `filterByChannel(channel)`.
- `EpisodeRepository`, `FavoritesRepository`, `CollectionsRepository`, `CommunityRepository`, `ProfileRepository`, `ProgramRepository` — per-feature persistence.

## Persistence

`data/local/` — `DesenePlayDatabase` (Room 2.6.1) with DAOs under `data/local/dao/` (`ShowDao`, `EpisodeDao`, `FavoriteDao`, `WatchHistoryDao`, `ProfileDao`, `ProgramDao`); entities under `data/local/entities/`; `Converters` for type mapping; `DataStorePrefs` (DataStore 1.1.0) under `data/local/prefs/` for non-ORM state (e.g. `lastCatalogRefresh`).

Entity↔domain conversion uses top-level extension functions in `data/local/`: `toDomain()`, `toEntity()`, `toEpisode()`. Never construct entities directly outside this layer.

## Conventions

- DAO calls wrapped in `runCatching` → `null`/empty, never thrown into the UI.
- Shared Flows use `stateIn(scope, SharingStarted.WhileSubscribed(5000), initialValue)`.
- Repository scope is `Dispatchers.IO`; never `Dispatchers.Main`.
- Tests live in `app/src/test/java/com/deseneplay/data/` (JUnit 4 + Mockk + coroutines-test) with fixtures in `test/resources/`.
- The 24h freshness clock is stored via `DataStorePrefs.setLastCatalogRefresh(...)`; never reset it on a failed refresh.
- `CatalogRepository.refreshCatalog()` returns the local fallback on failure instead of throwing — callers must not assume success.
- `HtmlBootstrapFetcher` is the only live `RemoteDataSource`; a future API would swap in a second implementation without touching domain or UI.