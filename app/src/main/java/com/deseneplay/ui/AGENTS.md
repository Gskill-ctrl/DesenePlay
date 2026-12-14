# com.deseneplay.ui — UI layer

Jetpack Compose + ViewModels. Dependency direction: `ui → domain` (never
`ui → data` directly; repositories are injected). **Compose only — no XML
layouts, no View-based widgets.** The two activities are hosts; everything the
user sees is drawn by the design system.

## Layer map

| Package | Role |
| --- | --- |
| `ui/design/` | The design system: tokens, theme, primitives. See [design/AGENTS.md](design/AGENTS.md). Screens may not invent colours, type or spacing. |
| `ui/components/` | Feature compositions over the design system: `FilmCard`, `CatalogHero`, `DesenePlayTopBar`, `LoadingStates`, `PageSections` (home-only `QuickCard` / `RailIndexCard`). |
| `ui/screens/` | One Composable per route. |
| `ui/viewmodel/` | One `@HiltViewModel` per screen; `StateFlow`s only. |
| `ui/navigation/` | `Screen` routes, `AppNavHost`, and `DesenePlayShell` — the shared root. |
| `ui/tvx/` | The 10-foot (Android TV) shell: `TvMainActivity`, `TvxNav`, `TvxComponents` (10-foot kit), `TvxFocus` (D-pad focus/scale/sound/entry focus), `tvx/player` (GL clarity presets). |
| `ui/playback/` | `desenePlayPlayer(context)` — the one ExoPlayer factory, holding the audio-focus, becoming-noisy and wake-lock policy both players share. |
| `ui/icons/` | `AppIcons` — the 24×24 stroke icon set. |

## Entry points

`MainActivity` (phone launcher, App-Links) and `TvMainActivity`
(`LEANBACK_LAUNCHER`) are thin: edge-to-edge setup plus the incoming intent.
Both call `DesenePlayShell(catalogRepository = …)`, which owns the seasonal
theme, the `NavController` and deep-link dispatch. `AppNavHost` picks the form
factor from the device's UI mode and mounts either the phone scaffold
(`DesenePlayTopBar` + `BottomNavBar` + routes) or `TvxApp`.

## Theme

`DesenePlayTheme(seasonalTheme, channel) { … }` for phones,
`DesenePlayTvTheme { … }` for the 10-foot shell; `TvxApp` applies the latter
itself. Read tokens through `Ds.colors` / `Ds.type`, never from `ui.design`'s
raw palette. The scheme is dark-only; light theme is not supported.

## Anti-patterns

- No `@Composable` in ViewModels or repositories.
- No `ExoPlayer.Builder` in a screen: build players with `ui/playback`'s `desenePlayPlayer`, or the player loses its wake lock and audio focus.
- No ad-hoc `delay()` before `requestFocus()` on a TV route: `TvxEntryFocus(requester, key)` focuses on the destination's first drawn frame and re-runs when the content changes.
- No DAO/RemoteDataSource calls from composables — read the ViewModel's `StateFlow`.
- No XML layouts, `Fragment`s or Leanback: TV is Compose (`ui/tvx`).
- No raw Material `TopAppBar` on a route: `DesenePlayTopBar(onBack = …)` is the
  app's header (the shell hides its own chrome on secondary routes).
- No second phone `MainActivity`; deep links route through `Screen.deepLink` and `DesenePlayShell`.
- Don't enable light theme — the theme hardcodes the dark scheme.
- Don't hardcode hex colours or dp values a token already covers.
- Don't reach for stock Material buttons, text actions, search fields or
  progress/loading indicators: `ui/design/components` owns those. Icon buttons,
  menus, dialogs and switches are the exceptions the system does not cover yet.
- `DesenePlayShell` applies the seasonal theme from `DataStorePrefs`; a screen
  that changes it writes the preference through its ViewModel (see
  `SeasonalThemeSelector`) instead of holding a local selection.
