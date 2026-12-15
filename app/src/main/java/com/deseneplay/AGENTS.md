# com.deseneplay — source map

Root package of the DesenePlay app. Four layers, dependency direction `ui → domain → data → di`; Hilt wires them.

## ui/

Compose UI + ViewModels. `ui/screens/` has one Composable per route (Home, Catalog, Channels, Channel, Program, ShowDetail, Watch, MyList, Collections, Lobby, Cinema, Settings, ProfilePicker, CreateProfile). `ui/viewmodel/` mirrors it — each screen has a `@HiltViewModel` exposing `StateFlow`s and calling repository methods from `viewModelScope`. `ui/components/` holds shared composables (`FilmCard`, `CatalogHero`, `DesenePlayTopBar`, `ChannelWorlds`, `LoadingStates`, `PageSections`, `PhoneKit`, `ProfileAvatar`, `TextFit`). `ui/navigation/` defines the sealed `Screen` routes, `AppNavHost` and `DesenePlayShell`; deep links build a route via `Screen.deepLink(path)` and navigate with `popUpTo(0)` + `launchSingleTop`. `ui/tvx/` is the 10-foot TV shell (`TvMainActivity`, `TvxNav`, `TvxComponents`, `TvxFocus`, `TvxKeyboard`, `TvxProfileGate`, `TvxSiteShell`), with `tvx/site/` screens, `tvx/player/` (overlays, clarity effects) and `tvx/screens/`. `ui/playback/` owns the one ExoPlayer factory (`DesenePlayPlayer`). `ui/design/` — `DsColors`, `DsTypography`, `DsDimens`, `DsMotion`, `DsTheme` are the canonical tokens; `DsTheme.kt` exposes `DesenePlayTheme(seasonalTheme, channel, content)` wrapping `SeasonalTheme`/`ChannelTheme` overlays on a fixed dark scheme. `ui/icons/` is the stroke icon set.

## domain/

No Android imports. `Show`, `Episode`, `Channel`, `Catalog`, `Community`, `Profile`, `Program`, `AgeRating`, `WatchHistory`, under `domain/models/`. These are what repositories return and ViewModels hold.

## data/

- `data/remote/`: `RemoteDataSource` interface + `HtmlBootstrapFetcher`, which parses the `deseneplay-bootstrap` JSON blob out of HTML; `MediaUrlFetcher`/`MediaUrlSource` resolve stream URLs; `RobotsPolicy` gates ingestion, `SiteCookieJar` keeps the site session.
- `data/parser/`: `BootstrapParser`, `ProgramParser`, `CommunityParser`; wire DTOs (`BootstrapRawDto`, `ProgramRawDto`) under `data/parser/dto/`.
- `data/repository/`: `CatalogRepository` (in-memory + Room cache, 24h freshness, background refresh on `SupervisorJob() + Dispatchers.IO`), `EpisodeRepository`, `FavoritesRepository`, `CollectionsRepository`, `CommunityRepository`, `ProfileRepository`, `ProgramRepository`. All `@Singleton`, constructor-injecting the DAOs they need plus `RemoteDataSource` and `DataStorePrefs`.
- `data/local/`: `DesenePlayDatabase` (Room), `Converters`, DAOs under `data/local/dao/`, entities under `data/local/entities/`, `DataStorePrefs` under `data/local/prefs/`. Entity↔domain conversion is via top-level extension functions (`toDomain()`, `toEntity()`, `toEpisode()`).
- `data/image/`: `ImageTrace`, the Coil logging hook.

## di/

Hilt modules (`AppModule`, `NetworkModule`) binding repositories, DAOs, and the `RemoteDataSource`.

## Conventions

- State flows down (`StateFlow` from ViewModels), suspend up (`refreshCatalog()` is `suspend`).
- DAO calls wrapped in `runCatching` → `null`/empty, never thrown into the UI.
- Shared Flows use `stateIn(scope, SharingStarted.WhileSubscribed(5000), initialValue)`.
- Domain objects are immutable data classes; entities are the Room mirror and live only in `data/local/`.
- DTOs deserialize the bootstrap blob; they never leak into `domain/` or `ui/`.
