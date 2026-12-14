# com.deseneplay — source map

Root package of the DesenePlay app. Four layers, dependency direction `ui → domain → data → di`; Hilt wires them.

## ui/

Composable UI + ViewModels. `ui/screens/` has one Composable per screen (Home, Catalog, Watch, Settings, MyList, Collections, Channel). `ui/viewmodel/` mirrors it — each screen has a `@HiltViewModel` exposing `StateFlow`s and calling repository methods from `viewModelScope`. `ui/components/` holds shared composables (`FilmCard`, `CatalogHero`, `ChannelTile`, `GlassButton`, `LoadingStates`, `MetadataChip`, `ChromaText`). `ui/navigation/` defines the sealed `Screen` routes and `AppNavHost`; deep links build a route via `Screen.deepLink(path)` and navigate with `popUpTo(0)` + `launchSingleTop`. `ui/tv/` is the leanback TV entry (`TvMainActivity`, `TvBrowseFragment`, `TvCardsPresenter`). `ui/theme/` — `Color.kt` is the canonical token source; `Theme.kt` exposes `DesenePlayTheme(seasonalTheme, channel, content)` wrapping `SeasonalTheme`/`ChannelTheme` overlays on a fixed dark scheme.

## domain/

No Android imports. `Show`, `Episode`, `Channel`, `Catalog`, `AgeRating`, `WatchHistory`. These are what repositories return and ViewModels hold.

## data/

- `data/remote/`: `RemoteDataSource` interface + `HtmlBootstrapFetcher`, which parses the `deseneplay-bootstrap` JSON blob out of HTML.
- `data/repository/`: `CatalogRepository` (in-memory + Room cache, 24h freshness, background refresh on `SupervisorJob() + Dispatchers.IO`), `EpisodeRepository`, `FavoritesRepository`, `CollectionsRepository`. All `@Singleton`, constructor-injecting the DAOs they need plus `RemoteDataSource` and `DataStorePrefs`.
- `data/local/`: `DesenePlayDatabase` (Room), `Converters`, `ShowDao`/`EpisodeDao`/`FavoriteDao`/`WatchHistoryDao`, entities under `data/local/entities/`, `DataStorePrefs` under `data/local/prefs/`. Entity↔domain conversion is via top-level extension functions (`toDomain()`, `toEntity()`, `toEpisode()`).
- `data/dto/`: wire DTOs (`BootstrapRawDto`, `EpisodeRawDto`, `TitleRawDto`, `UserRawDto`).

## di/

Hilt modules (`AppModule`, `RepositoryModule`, `DatabaseModule`) binding repositories, DAOs, and the `RemoteDataSource`.

## Conventions

- State flows down (`StateFlow` from ViewModels), suspend up (`refreshCatalog()` is `suspend`).
- DAO calls wrapped in `runCatching` → `null`/empty, never thrown into the UI.
- Shared Flows use `stateIn(scope, SharingStarted.WhileSubscribed(5000), initialValue)`.
- Domain objects are immutable data classes; entities are the Room mirror and live only in `data/local/`.
- DTOs deserialize the bootstrap blob; they never leak into `domain/` or `ui/`.