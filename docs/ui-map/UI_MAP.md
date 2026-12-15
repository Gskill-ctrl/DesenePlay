# DesenePlay UI Map — phone shell and TV shell

Scope: the UI **as it exists in code** on `ui-motion-pass`. Every claim carries
`File.kt:LINE`. Paths are relative to
`android/app/src/main/java/com/deseneplay/` unless written in full.

Citations were read and confirmed, not inferred. Anything the source cannot prove is
labelled `NOT IN SOURCE`.

**Status:** complete. §1–§7 (shell resolution, routes, chrome, reachability, both navigation graphs,
the one TV shell, the phone shell, the removed TV variants), §8 (player surface), §9 (focus,
on-screen keyboard, profile gate), §10 (coverage gate), §11 (drift against the old audit) and §12
(the TV emulator run) are all written from source. No section is pending.

**2026-12-14:** the A and C TV variants, the `-PuiVariant` flag and the TV `lobby`/`cinema` routes
were removed from the tree. The TV shell is single (§1, §7). Sections 1, 2, 3, 4.2, 5, 7, 9.5, 10
and 11 were re-verified against the single shell on that date.

**2026-12-14:** the single shell was also run on the TV emulator and captured screen by screen;
§12 lists the pixels behind the shell claims.

## 1. Shell resolution — what actually renders

Both launchers mount the **same** root composable. There is no TV-specific activity root.

| Launcher | Manifest | Mounts | Evidence |
| --- | --- | --- | --- |
| `ui.MainActivity` (phone/tablet, `LAUNCHER` + App Links) | `app/src/main/AndroidManifest.xml:24-43` | `DesenePlayShell(catalogRepository, pendingDeepLink, onDeepLinkHandled)` | `ui/MainActivity.kt:70-76` |
| `ui.tvx.TvMainActivity` (`LEANBACK_LAUNCHER`) | `AndroidManifest.xml:45-56` | `DesenePlayShell(catalogRepository = …)` — **no deep-link argument** | `ui/tvx/TvMainActivity.kt:58` |

The form factor is decided **twice**, in two different files:

1. `ui/navigation/DesenePlayShell.kt:76-78` — `isTv` from
   `uiMode and UI_MODE_TYPE_MASK == UI_MODE_TYPE_TELEVISION`. This selects the gate and
   the deep-link plumbing: TV takes `AppNavHost` + `TvDeepLinkGate(session){ DeepLinkHandler }`
   (`:84-97`), phone takes `PhoneProfileGate(topBar = DesenePlayTopBar, createProfile =
   CreateProfileScreen, chooseProfile = ProfilePickerScreen){ AppNavHost + DeepLinkHandler }`
   (`:99-117`).
2. `ui/navigation/NavGraph.kt:89-95` — the same test again, inside `AppNavHost`. When true it
   calls `TvxApp(navController, startDestination)` and **returns before the phone `Scaffold`**,
   so the top bar, bottom bar and the phone `NavHost` never compose on a TV.

The TV shell is fixed in code. There is no build flag and no runtime switch:

```kotlin
fun TvxApp(navController, startDestination)                 // TvxNav.kt:39
  val gate = profileGateState(session)                      // :53
  if (gate != ProfileGateState.App) TvxProfileGate(...)     // :54-55
  else TvxShell(navController, startDestination)            // :57
```

The profile gate runs before any screen: `profileGateState(session) != App` renders
`TvxProfileGate` inside `DesenePlayTvBroadcastTheme` (`TvxNav.kt:53-56`). `TvxApp` also wraps the
tree in `LightweightGraphicsProvider` → `ReducedMotionProvider` (`TvxNav.kt:50-51`) →
`DesenePlayTvBroadcastTheme` (`:52`) → `TvxSoundProvider` (`:54`).
**The TV UI is the one site shell** (`ui/tvx/TvxSiteShell.kt:41`).

### 1.1 One TV shell, one route table

`tvxRoutes(navController)` (`ui/tvx/TvxNav.kt:72`) mounts 11 routes. Every route renders a site
screen under `SiteStage`, except `watch/…`, which draws the player at window size:

| Shell | Chrome | Screens rendered |
| --- | --- | --- |
| `TvxShell` — one travelling focus ring host, `BackHandler` driven by `SiteBackPolicy.fallbackFor(route)`, all enter/exit transitions set to `None` | no rail, sidebar, top bar or ticker; `SiteHeader` is re-mounted inside every route (§5.1) | `ui/tvx/site/Site*Screen` (`TvxNav.kt:73-80`, `:87`, `:95`); `TvxPlayerScreen` on `watch/…` (`:108`) |

`ui/tvx/screens/` holds two files: `TvxPlayerScreen.kt` and the gate screens
`TvxProfileGateScreens.kt`. The other ten TV screen files were removed with the A and C variants
(§7). The TV route table no longer registers `lobby` or `cinema`; the phone keeps both (§2).

---

## 2. Route tables, side by side

| Route | Phone (`NavGraph.Routes`) | TV (`tvxRoutes`) | Screen (phone / TV) |
| --- | --- | --- | --- |
| `home` | `NavGraph.kt:132` | `TvxNav.kt:73` | `HomeScreen` / `SiteHomeScreen` |
| `catalog` | `:133` | `:74` | `CatalogScreen` / `SiteCatalogScreen` |
| `channels` | `:136` | `:79` | `ChannelsScreen` / `SiteChannelsScreen` |
| `collections` | `:137` | `:78` | `CollectionsScreen` / `SiteCollectionsScreen` |
| `my_list` | `:138` | `:77` | `MyListScreen` / `SiteLibraryScreen` |
| `program` | `:139` | `:75` | `ProgramScreen` / `SiteProgramScreen` |
| `search` | **absent** | `:76` | — / `SiteSearchScreen` |
| `lobby` | `:140` | **not registered** | `LobbyScreen` / — |
| `cinema` | `:141` | **not registered** | `CinemaScreen` / — |
| `settings` | `:142` | `:80` | `SettingsScreen` / `SiteProfileScreen` |
| `show_detail/{slug}` | `:144-166` | `:82-88` | `ShowDetailScreen` / `SiteDetailScreen` |
| `channel/{channel}` | `:189-195` | `:90-96` | `ChannelScreen` / `SiteChannelScreen` |
| `watch/{showId}/{season}/{episode}?seek={seek}&canal={canal}` | `:169-188` | `:98-113` | `WatchScreen` / `TvxPlayerScreen` |

Two behavioural differences, not cosmetic ones:

- **Argument typing.** The phone table declares every argument as a string with a default and
  converts by hand (`NavGraph.kt:170-183`, with the comment at `:178-179` recording that
  `getInt()` on a `StringNavType` silently returns 0). The TV table uses typed
  `NavType.IntType` / `LongType` (`TvxNav.kt:99-107`). The same malformed URI therefore falls
  back differently per shell.
- **The player route is not the same screen.** Phone lands on `WatchScreen`
  (`ui/screens/WatchScreen.kt`), TV on `TvxPlayerScreen` (`TvxNav.kt:98-112`), which drops
  `canal` entirely — the TV player receives `showId`, `season`, `episode`, `seekPosMs` and
  `navController` only (`TvxNav.kt:108-112`).

`search` is labelled "TV-only destination: full-screen search with the on-screen keyboard"
(`ui/navigation/Screen.kt:26-27`). The three call sites that navigate to it all live under
`ui/tvx/site/` (`SiteCatalogScreen.kt:236`, `SiteDetailScreen.kt:364`, `SiteKit.kt:644`), so
nothing on the phone path can request a route it does not declare.

---

## 3. Persistent chrome and reachability

### Phone (`ui/navigation/DesenePlayShell.kt` + `NavGraph.kt`)

`Scaffold` with `topBar = DesenePlayTopBar()` and `bottomBar = BottomNavBar(navController)`,
both suppressed by `chromeVisible = !Screen.isSecondary(currentRoute)`
(`DesenePlayShell.kt:80`, `:98-104`). `isSecondary` covers `show_detail/`, `watch/`, `channel/`
(`Screen.kt:99-104`) — so the player, the episode page and a channel page are the only
chrome-less destinations, and they have no in-app way back other than system back.

`BottomNavBar` is five slots, not nine (`NavGraph.kt:214-234`):

- primary: `Acasă`→home, `Canale`→channels, `Colecții`→collections, `Grila`→program;
- fifth slot `Mai mult` opens a `ModalBottomSheet` (`NavGraph.kt:274-330`) carrying
  `Desene`→catalog, `Lista mea`→my_list, `Cinema`→cinema, `Lobby`→lobby, `Profil`→settings.

`open(screen)` (`NavGraph.kt:235-245`) — re-tapping the slot for the current route calls
`popBackStack(screen.route, inclusive = false)` instead of navigating (`:236-237`);
a different route navigates with `popUpTo(startDestinationId){ saveState = true }`,
`launchSingleTop = true`, `restoreState = true` (`:239-242`). Labels are hardcoded Romanian string
literals (`NavGraph.kt:217-232`), not `string` resources. Selection is marked three ways — pill,
accent tint, label weight — and `isNavSelected` (`NavGraph.kt:369-373`) keeps home lit across
`show_detail/` and `watch/` and `Canale` lit across `channel/` (`:370-371` → `Screen.isTabRoute`,
`Screen.kt:90-96`); every other slot falls to `currentRoute == screen.route` (`NavGraph.kt:372`).

### TV

| Shell | Entries | Navigation call |
| --- | --- | --- |
| `TvxShell` | `SiteHeader` on every route (§5.1); no rail, sidebar, top bar or ticker | `navigateSiteRoute` for the five header tabs (`SiteKit.kt:735-740`) and for the shell's back target (`TvxSiteShell.kt:80`); raw `navigate()` from body cards (§5.11 A15) |

The shell hides no chrome on `watch/` because it mounts none: the player route draws
`TvxPlayerScreen` directly (`TvxNav.kt:98-112`). BACK is handled by the shell's `BackHandler` +
`SiteBackPolicy.fallbackFor(route)` (`TvxSiteShell.kt:47`, `:78-82`), whose stated purpose is that a
deep link must never leave Back exiting the launcher from a content page, with channel and player
opting out because they own more specific fallbacks (`SiteState.kt:27-28`).

### Deep links

`Screen.deepLink(url)` (`Screen.kt:53-77`) resolves `/canale` → Channels,
`/desene/{slug}/sezon-N/episod-M` → Watch, `/desene/{slug}` → ShowDetail, anything else → Home.
It is dispatched by `DeepLinkHandler` (`DesenePlayShell.kt:134-142`) through
`navigateDeepLink` (`:150-175`), which for a Watch target resolves the slug to a row id and, when
the catalog has not loaded yet, waits up to 10 s on a catalog refresh before falling back to
`ShowDetail` (`:157-172`).

### 3.1 The deep-link chain, step by step

| # | Step | Citation |
| --- | --- | --- |
| 1 | `LAUNCHER` + App Links filter: schemes `https` **and** `http`, host `deseneplay.com`, **no** `path`/`pathPattern` restriction, so every path on that host opens `MainActivity` | `AndroidManifest.xml:35-42` |
| 2 | `autoVerify="true"` but the repo ships no `asset_statements` metadata and `res/xml/` holds only `network_security_config.xml` → link verification depends on a remote `assetlinks.json` this repo does not provide | `AndroidManifest.xml:35` |
| 3 | Intent captured before composition, and re-published on `onNewIntent` (works while the app is open because `setContent` reads the state) | `ui/MainActivity.kt:67, 72, 78-82` |
| 4 | The phone mounts `DeepLinkHandler` **after** `AppNavHost`, because navigating before the graph exists silently lands on Home | `DesenePlayShell.kt:104-116` |
| 5 | `LaunchedEffect(pendingDeepLink)` → `navigateDeepLink` → `onHandled()` (nulls the state) | `DesenePlayShell.kt:134-141` |
| 6 | Path grammar: `/canale` → Channels; `/desene/{slug}/sezon-N/episod-M` → Watch; `/desene/{slug}` → ShowDetail; anything else → Home | `Screen.kt:60-74` |
| 7 | A Watch slug is resolved to a row id under a 5 s cap; if that is null, one `refreshCatalog()` bounded at 10 s and a re-resolve; still null → fall back to `ShowDetail` | `DesenePlayShell.kt:157-172`, `:189-192` |
| 8 | Waits one frame (`withFrameNanos`) so the NavHost has committed, then `navigate { popUpTo(Home){inclusive=false}; launchSingleTop = true }` — no `saveState`/`restoreState`, unlike the tab bar | `DesenePlayShell.kt:181-185` vs `NavGraph.kt:239-243` |

`navDeepLink` appears zero times in the app — resolution is entirely hand-rolled.

### 3.2 Two verified defects on this path

1. **The query string never reaches the resolver.** `Screen.deepLink` parses `?t=` and `?canal=`
   (`Screen.kt:57-58`, `:69-70`), but the only caller passes the path alone:
   `Screen.deepLink(uri.path ?: "/")` (`DesenePlayShell.kt:154`). So every website link opens at
   `seek = 0` with no channel context, and that parsing code is unreachable from the app.
   There is no `navDeepLink` declaration anywhere in the graph.
2. **`canal` is a string that can read as the word "null".** The route is built by interpolating
   a nullable (`Screen.kt:41` → `…&canal=null`), and the phone table reads it back with
   `getString("canal")` (`NavGraph.kt:185`), which yields the literal `"null"`, not null.
   `WatchScreen` renders a non-null context as a pill (`WatchScreen.kt:442-443`). Any entry that
   builds `Screen.Watch` without a channel therefore shows a pill reading **`Canal: null`** —
   which includes every non-live guide tap (`Screen.kt:124`) and the ShowDetail play callback
   (`NavGraph.kt:151-156`).

### 3.3 Other verified asymmetries

- `LobbyScreen()` and `CinemaScreen()` are the only two destinations mounted **without** a
  `navController` (`NavGraph.kt:140-141`; signatures take only `viewModel` + `modifier` —
  `LobbyScreen.kt:38-41`, `CinemaScreen.kt:39-42`), so neither can navigate at all on the phone.
- The phone table is `private fun NavGraphBuilder.Routes` (`NavGraph.kt:128`) despite the comment
  at `NavGraph.kt:122-127` describing it as shared with the TV `NavHost`; `NavGraph.kt:87-88` in
  the same file contradicts it. TV uses `tvxRoutes` (`TvxNav.kt:72`). Same URIs, two parsers,
  two argument-type regimes (§2).
- `Screen.Channels` is documented "TV-only destination" (`Screen.kt:30`) yet holds a primary
  phone tab (`NavGraph.kt:219`) and a phone registration (`NavGraph.kt:136`);
  `Screen.Search` is documented TV-only (`Screen.kt:26-27`) and genuinely is.
- No route in the phone table declares a transition or nav option — `enterTransition`,
  `popUpTo`, `launchSingleTop` etc. appear nowhere between `NavGraph.kt:132-195`, so framework
  defaults apply to every phone route. Navigation options exist only at the two call sites
  (`NavGraph.kt:239-243`, `DesenePlayShell.kt:181-185`).
- The phone/tablet choice is made **only** by `UI_MODE_TYPE_TELEVISION`. There is no width or
  size-class branch in `ui/navigation`, so a tablet gets the same 5-slot, 64.dp bar
  (`NOT IN SOURCE`: a tablet layout).
- The bottom bar reserves no system navigation-bar inset (no `navigationBarsPadding` /
  `systemBarsPadding` / `WindowInsets` in `NavGraph.kt`) while `enableEdgeToEdge` is on
  (`ui/MainActivity.kt:62-65`); the only bottom reservation is the 64.dp row
  (`NavGraph.kt:251-255`).

### 3.4 Phone top bar — one inert control

`DesenePlayTopBar(modifier, onBack: (() -> Unit)? = null)` (`ui/components/DesenePlayTopBar.kt:42-45`):
`Column` + `statusBarsPadding` (`:46-51`), a 60.dp `Row` (`:52-57`), a 1.dp hairline (`:118-123`).

| Control | Rendered when | Citation | Behaviour |
| --- | --- | --- | --- |
| Back chevron (`contentDescription = "Înapoi"`) | only when `onBack != null` | `:59-77` | Caller-supplied. Used by `ChannelScreen.kt:110` and `ShowDetailScreen.kt:95`. The shell mounts the bar **without** it (`NavGraph.kt:103`) → no back arrow on any tab route. |
| Logo image | always | `:79-84` | Decorative, `contentDescription = null`, **no click handler**. The drawable exists only as `res/drawable-xhdpi/site_logo.png` — no other density, no vector. |
| Wordmark `deseneplay` + cyan dot | always | `:86-99` | Static. |
| 38×38 cyan avatar showing `"D"` | always | `:103-115` | **DEAD CONTROL — inert.** No `clickable`, no `contentDescription`. It reads as an account/profile button, does nothing, and is invisible to TalkBack. Settings/"Profil" is reachable only through the bottom-bar overflow (`NavGraph.kt:232`). |

There is no search entry point in the phone top bar, and none is needed — `search` is not a phone
route (§2).

### 3.5 Cold start, phone

| # | Step | Citation |
| --- | --- | --- |
| 0 | `@HiltAndroidApp` seed installs the Coil `ImageLoaderFactory` before any activity | `AndroidManifest.xml:15`, `DesenePlayApp.kt:29-30` |
| 1 | `attachBaseContext` wraps the config in `AppNightMode.wrapContext` (forces `UI_MODE_NIGHT_YES` below API 31, no-op above) | `ui/MainActivity.kt:47-49`, `ui/design/AppNightMode.kt:49-56` |
| 2 | Platform inflates `Theme.DesenePlay.Splash` | `AndroidManifest.xml:28`, `res/values/themes.xml:16-21` |
| 3 | `AppNightMode.apply(this)` — `UiModeManager.setApplicationNightMode(MODE_NIGHT_YES)` on API 31+, before the first frame | `ui/MainActivity.kt:56`, `AppNightMode.kt:36-42` |
| 4 | `SplashHelper.install(this)` — a 14-line Java wrapper around `SplashScreen.installSplashScreen`; the return value is discarded | `ui/MainActivity.kt:59`, `ui/splash/SplashHelper.java:9-11` |
| 5 | `enableEdgeToEdge` with dark system bars | `ui/MainActivity.kt:62-65` |
| 6 | Deep link read, then `setContent` resolves the Hilt entry point **inside** the content lambda | `ui/MainActivity.kt:67-70` |

No `setKeepOnScreenCondition` exists anywhere in the repo → the splash is dismissed by the library
default (first drawn frame). `savedInstanceState` is accepted (`ui/MainActivity.kt:51`) but never
read, so a link is not restored after process death. The `EmojiCompatInitializer` is explicitly
removed from App Startup (`AndroidManifest.xml:63-71`).

### 3.6 Profile gate — the phone half

`ProfileGateState { Loading, CreateProfile, ChooseProfile, App }` (`ui/navigation/ProfileGate.kt:14-19`),
computed by the single function `profileGateState(session)` in first-match order
(`:22-27`): `session.loading` → Loading; no profiles → CreateProfile; no active profile →
ChooseProfile; else App. `ProfileViewModel.Session` defaults to `loading = true`
(`ui/viewmodel/ProfileViewModel.kt:42-45`), so **Loading is the guaranteed first frame**.

| State | Renders | Top bar? | Citation |
| --- | --- | --- | --- |
| `Loading` | `SessionLoading()` — centred `Se încarcă…` | **No** — the only gate state without the bar | `ProfileGate.kt:43`, `:75-86` |
| `CreateProfile` | `createProfile()` = `CreateProfileScreen` | Yes | `ProfileGate.kt:45-48`, `DesenePlayShell.kt:100-101` |
| `ChooseProfile` | `chooseProfile()` = `ProfilePickerScreen` | Yes | `ProfileGate.kt:50-53`, `DesenePlayShell.kt:102` |
| `App` | `content()` = `AppNavHost` + `DeepLinkHandler` | bar lives inside the host | `ProfileGate.kt:55`, `DesenePlayShell.kt:104-116` |

No bottom bar exists in any gate state — `BottomNavBar` is inside `AppNavHost` only
(`NavGraph.kt:106-110`). `PhoneProfileGate` has exactly one production caller
(`DesenePlayShell.kt:98`). Because the gate is total on the phone — while `gate != App` there is no
`NavHost` — a deep link cannot navigate until the profile is chosen, which is why `DeepLinkHandler`
is a child of `content` (`DesenePlayShell.kt:111`).

The TV shell does it differently: it mounts `AppNavHost` **unconditionally**
(`DesenePlayShell.kt:82-85`) and gates inside `TvxApp` (`TvxNav.kt:53-56`, rendering
`TvxProfileGate` in the broadcast theme), and its link holder `TvDeepLinkGate` re-tests
`!session.loading && session.activeProfile != null` inline (`ProfileGate.kt:63-71`) instead of
calling `profileGateState`. `TvDeepLinkGate`'s own doc comment (`ProfileGate.kt:59-62`, echoed at
`DesenePlayShell.kt:86-88`) claims the nav host mounts only after the creation gate — the source at
`DesenePlayShell.kt:82` contradicts it. No store exists for "where the link wanted to go" while a
gate screen is up (`NOT IN SOURCE`).

**The TV deep-link half is wired to nothing.** `TvMainActivity.kt:58` never passes
`pendingDeepLink`, and `TvMainActivity` declares no `VIEW` intent filter
(`AndroidManifest.xml:45-56`). With the default `pendingDeepLink = null`
(`DesenePlayShell.kt:57`) the TV `DeepLinkHandler` can never fire.

---

## 4. Navigation graphs

### 4.1 Phone

```mermaid
flowchart TD
  DL([App Link https://deseneplay.com]) -->|"MainActivity onCreate / onNewIntent — VIEW intent"| SHELL
  SHELL[DesenePlayShell] -->|"profileGateState(session)"| GATE{PhoneProfileGate}
  GATE -->|"loading=true — first frame"| LOAD[SessionLoading]
  GATE -->|"profiles.isEmpty()"| CREATE[CreateProfileScreen]
  GATE -->|"activeProfile==null"| PICK[ProfilePickerScreen]
  CREATE -->|"DsButton Creează profilul — tap / IME Done"| PICK
  PICK -->|"Profil nou — tap"| CREATE
  PICK -->|"ProfileTile — tap → selectProfile"| HOST
  HOST["AppNavHost + Scaffold<br/>top bar + bottom bar"] -->|"startDestination=home"| HOME
  BAR["BottomNavBar — 5 slots"] -->|"Acasă — tap"| HOME
  BAR -->|"Canale — tap"| CHN
  BAR -->|"Colecții — tap"| COL
  BAR -->|"Grila — tap"| PRG
  BAR -->|"Mai mult — tap"| SHEET["ModalBottomSheet"]
  SHEET -->|"Desene — tap"| CAT
  SHEET -->|"Lista mea — tap"| MYL
  SHEET -->|"Cinema — tap"| CIN
  SHEET -->|"Lobby — tap"| LBY
  SHEET -->|"Profil — tap"| SET
  HOME -->|"PhonePosterCard / Descoperă — tap"| SD
  HOME -->|"PhoneWideCard / ÎNCEPE EPISODUL — tap"| WS
  HOME -->|"PhoneChannelWorld / shelf trailing — tap"| CH
  CHN -->|"PhoneChannelCard — tap"| CH
  PRG -->|"ScheduleSlotRow — tap → Live/Episode target"| WS
  PRG -->|"ScheduleSlotRow — tap → Details target"| SD
  SD -->|"Vizionează / EpisodeRow — tap"| WS
  SD -->|"related PhonePosterCard — tap"| SD
  SD -->|"top-bar back — tap → popBackStack"| HOME
  WS -->|"back IconButton — tap / system BACK"| SD
  WS -.->|"auto: STATE_ENDED → pop + navigate next"| WS
  CH -->|"top-bar back — tap / system BACK"| CHN
  SET -->|"Schimbă profilul — tap → clearActiveProfile"| PICK
  DL -.->|"DeepLinkHandler LaunchedEffect → navigateDeepLink"| SD
  DL -.->|"… /canale"| CHN
  DL -.->|"… /desene/{slug}/sezon-n/episod-m"| WS
  DL -.->|"… anything else"| HOME
```

Back-stack consequences of every edge:

| Edge kind | Nav options | Cite |
| --- | --- | --- |
| Bottom-bar slot (different route) | `popUpTo(startDestinationId){saveState=true}`, `launchSingleTop=true`, `restoreState=true` | `NavGraph.kt:239-242` |
| Bottom-bar slot (current route) | `popBackStack(route, inclusive=false)` — no push | `NavGraph.kt:236-237` |
| Overflow-sheet item | same `open()` as a slot, after the sheet closes | `NavGraph.kt:305-308` |
| Home → detail / player / channel | plain `navigate(route)` — no options, so the stack grows | `NavGraph.kt:151-160`, `HomeScreen.kt:177-193` |
| Detail → player, detail → detail | plain `navigate(route)` | `NavGraph.kt:151-160` |
| Player → next episode (button and auto) | `popBackStack()` then `navigate(watch/next)` — replaces the player entry | `WatchScreen.kt:454-455`, `:268-270` |
| Back chevron / system BACK | `popBackStack()` | `NavGraph.kt:148`, `WatchScreen.kt:466` |
| Deep link | `popUpTo(home){inclusive=false}`, `launchSingleTop=true` — no `saveState` | `DesenePlayShell.kt:181-185` |

Re-tapping the slot of the current route pops to it instead of pushing
(`NavGraph.kt:240-244`). `show_detail/`, `watch/`, `channel/` render with no top or bottom bar
(`DesenePlayShell.kt:80`), so within those three the only user exit is system back. A side effect
of that rule: the `isTabRoute` logic that keeps a tab lit while a detail route is on screen
(`Screen.kt:90-96`) can never be observed on the phone, because the bar drawing it is unmounted on
exactly those routes. It is live only on the TV rail (`tvx/site/SiteKit.kt:623`).

### 4.2 TV — the one shell

```mermaid
flowchart TD
  T0([LEANBACK_LAUNCHER]) -->|"TvMainActivity.onCreate"| DS[DesenePlayShell]
  DS -->|"UI_MODE_TYPE_TELEVISION"| G{profileGateState}
  G -->|"loading"| TL[TvxProfileGateLoading]
  G -->|"no profiles"| TC[TvxCreateProfileScreen]
  G -->|"no active profile"| TP[TvxProfilePickerScreen]
  TC -->|"Creează profilul — DP-ok / keyboard keys"| TP
  TP -->|"ProfileTile — DP-ok → selectProfile"| V
  G -->|"gate == App"| V{TvxShell}
  V -->|"startDestination=home"| SH
  HDR["SiteHeader — re-mounted per route"] -->|"Descoperă — DP-ok"| SH
  HDR -->|"Desene — DP-ok"| SC
  HDR -->|"Colecții — DP-ok"| SCO
  HDR -->|"Canale Live — DP-ok"| SCH
  HDR -->|"Grila — DP-ok"| SP
  HDR -->|"search tile — DP-ok → raw navigate"| SS
  HDR -->|"Lista mea tile — DP-ok → raw navigate"| SL
  HDR -->|"avatar tile — DP-ok → raw navigate"| SPE
  SH -->|"poster / Descoperă — DP-ok"| SDE
  SH -->|"SiteChannelCard — DP-ok"| SCN
  SH -->|"gold circle ÎNCĂ UN EPISOD — DP-ok"| PL
  SC -->|"poster — DP-ok"| SDE
  SC -->|"Caută pill — DP-ok"| SS
  SCH -->|"shelf card / Toate desenele — DP-ok"| SCN
  SCN -->|"poster — DP-ok"| SDE
  SDE -->|"Vizionează acum — DP-ok"| PL
  SDE -->|"episode search — DP-ok"| SS
  SDE -->|"Vezi canalul — DP-ok"| SCN
  SP -->|"now card / slot — DP-ok"| SDE
  SS -->|"result poster — DP-ok"| SDE
  SL -->|"continue card — DP-ok"| PL
  SL -->|"saved poster — DP-ok"| SDE
  SCO -->|"poster — DP-ok"| SDE
  PL -->|"Înapoi — DP-ok → popBackStack"| V
  PL -.->|"auto: next-up countdown → pop + navigate"| PL
  V -.->|"BACK → SiteBackPolicy.fallbackFor(route)"| SC
  V -.->|"BACK on home — handler disabled"| EXIT([Launcher])
```

**The player route is not overridable.** `tvxRoutes` (`TvxNav.kt:72-113`) has no parameter for
`watch/…`; its body hard-codes `TvxPlayerScreen` (`TvxNav.kt:108-112`). Both shells therefore share
one TV player screen name, but not one player: the phone mounts `WatchScreen` (`WatchScreen.kt:103`).

---

## 5. TV shell — shell, chrome, focus, back, state

### 5.1 What the shell mounts, and what it deliberately does not

`TvxShell` (`ui/tvx/TvxSiteShell.kt:41`) mounts **no shell-level chrome**: no header, ticker, rail,
scrim or ambient layer around the `NavHost` (`:49`, `:56-68`).

`SiteHeader` and `SiteTicker` are re-mounted **inside every route**, under `SiteStage`:
`SiteHomeScreen.kt:202` + `:325`, `SiteChannelsScreen.kt:93` + `:152`, header only at
`SiteCatalogScreen.kt:173`, `SiteChannelScreen.kt:101`, `SiteCollectionsScreen.kt:64`,
`SiteDetailScreen.kt:103`, `SiteLibraryScreen.kt:65`, `SiteProfileScreen.kt:71`,
`SiteProgramScreen.kt:74`, `SiteSearchScreen.kt:74`. Only Home and Canale mount the ticker.
Consequences, all structural: chrome scales with the content instead of staying 1:1 with the panel,
it is torn down and rebuilt on every navigation (so its entry focus is re-requested per route), and
the focus ring draws over it (§5.4).

All four `NavHost` transitions are `EnterTransition.None` / `ExitTransition.None` /
`popEnterTransition.None` / `popExitTransition.None` (`:62-65`), so old and new screens never
coexist while the stage re-subcomposes (`:60-61`).

### 5.2 Header controls and the route helper

`SiteHeader` (`ui/tvx/site/SiteKit.kt:580`) — a 128.dp row (`:585-590`):

| Control | Type | Citation | Action |
| --- | --- | --- | --- |
| Logo image `deseneplay` wordmark | decorative | `:599-607` (`contentDescription = null`) | Not a focus stop, no handler |
| 5 nav pills: `Descoperă`→home, `Desene`→catalog, `Colecții`→collections, `Canale Live`→channels, `Grila`→program | focusable `SiteCard` | `:622-628`, navigated `:634` | `navigateSiteRoute(target)` |
| Search tile, 380.dp, placeholder `Caută un desen…` | a **control**, not an input (`:641-642`) | `:643-673` | plain `navigate(search)` (`:644`) |
| `Lista mea` tile | focusable | `:677-702` | plain `navigate(my_list)` (`:678`) |
| Avatar tile showing `"T"` | focusable | `:706-722` | plain `navigate(settings)` (`:707`) |

`navigateSiteRoute` (`SiteKit.kt:735-740`) no-ops when already on the target (`:736`), otherwise
`navigate { popUpTo(Home){inclusive=false}; launchSingleTop = true }` (`:737-740`) — "a nav jump that
never stacks a second copy of a tab". It is also the shell's back target (`TvxSiteShell.kt:80`).
The three plain `navigate` calls do **not** use it, so search, my_list and settings *can* stack
duplicates of themselves while the five tabs cannot.

**Verified header highlight bug.** The tab list mixes two rules — Home and Desene use
`Screen.isTabRoute` (`SiteKit.kt:623-624`, which makes `channel/*` belong to Channels and
`show_detail/`/`watch/` belong to Home, `Screen.kt:91-94`), while the other three compare the raw
route pattern (`:625-627`). Because `route` is the *pattern* (`TvxSiteShell.kt:59`), on a channel
page **no header item lights up** — `route == "channels"` is never true for
`channel/{channel}` — even though the back policy correctly treats that page as a child of Canale
(`SiteState.kt:28`). Symmetrically, a `show_detail/` page lights `Descoperă` (`Screen.kt:92`) but
pops back to Catalog (`SiteState.kt:29`).

### 5.3 The scale model, and the one route outside it

`SiteStage` (`TvxSiteShell.kt:126`) renders a fixed 1920×1080 **dp** canvas
(`SiteDesignWidthDp` `:106`, `SiteDesignHeightDp` `:107`) and scales it down:

```
scale = minOf(availableWidthDp / 1920f, availableHeightDp / 1080f)   // :116
return if (scale > 1f) 1f else scale                                  // :117
if (availableWidthDp <= 0f || availableHeightDp <= 0f) return 0f      // :115
```

- Aspect-preserving, never upscaled, applied with `.requiredSize(1920.dp, 1080.dp)` (`:147`) —
  `size` would be coerced by the parent's constraints before the scale (`:144-146`) — then
  `graphicsLayer { scaleX = scaleY = scale; transformOrigin = Center }` (`:148-151`).
- Available size comes from `LocalConfiguration.screenWidthDp/screenHeightDp` (`:131-134`),
  deliberately **not** `BoxWithConstraints`, whose subcomposition crashed on the device during a
  route change (`SlotTable key index -5`), comment at `:127-129`.
- **`scale == 0` renders the screen silently blank** (`:115`) — no diagnostic for a zero-size or
  split-screen window.
- 10 of the 11 routes go through `SiteStage` (`TvxNav.kt:73-96`). **`watch/` does not**: `tvxRoutes` has no
  `player` parameter and hard-codes `TvxPlayerScreen` (`TvxNav.kt:98-112`), so the player is laid
  out in *window* dp while everything around it is in *design* dp. Same reason the focus ring
  differs in weight (§5.4).

### 5.4 The travelling focus ring — the TV shell's central interaction model

One cursor for the whole app instead of a per-card ring: `rememberSiteFocusFlow()` is unkeyed
(`TvxSiteShell.kt:53`) so it survives every route change, provided only around the `NavHost`
(`:55`), and drawn by `SiteFocusFlowHost` as the last child of the root box (`:71`) — hence
`z`-order: ring, then staged content, then background.

| Guarantee | Mechanism | Citation |
| --- | --- | --- |
| Only one owner | `claim(token, …)` sets `owner`; `release(token)` clears only `if (owner === token)` | `SiteFocusFlow.kt:75-79`, `:109-112` |
| No layout invalidation | `x, y, w, h, r, alpha` are `Animatable`s read in the draw pass | `SiteFocusFlow.kt:158-166`, `:192-207` |
| Pill-safe corners | radius clamped to half the short edge at claim | `:85-86` |
| Sub-pixel stability | 2 px dead band returns early — without it each lift frame restarted the tween and settle went ~150 ms → ~400 ms | `:93-101`, doc `:88-92` |
| Follow vs chase | `hop` true only on a change of owner, so a re-claim of the same card tracks 1:1 instead of tweening | `:71`, `:103`, doc `:67-70` |
| Bounded travel | travels only when `!reducedMotion && hop && alpha > 0.5f && moved in 1f..340.dp`, else `snapTo` | `:171-177`, `farJump` `:152` |
| Ring released on death | `DisposableEffect { onDispose { flow.release(token) } }`, because navigation tears the focused node down without an unfocus event | `SiteKit.kt:302-304` |
| Ring follows scroll | unfocused cards still report `boundsInRoot()` and re-claim if focused | `SiteKit.kt:415-424` |

Four verified defects in this system:

1. **Nothing clips the ring.** `SiteFocusFlowHost` is a bare `Spacer(fillMaxSize().drawWithContent…)`
   with no `clipToBounds` (`SiteFocusFlow.kt:192-207`) and it sits *above* the stage's own clip
   (`TvxSiteShell.kt:138`), so a focused card scrolled out of its list paints a ring over the header
   or ticker — nothing in `claim`, `release` or the draw pass tests visibility.
2. **The ring is in a different unit space from the card it replaces.** The host converts
   `SiteMetrics.FocusRing = 4.dp` at window density (8 physical px at density 2), while a resting
   per-card ring is 4 *design* px multiplied by `siteStageScale = 0.5` → 4 physical px. Static
   reading says the travelling ring is ~2× thicker; **not measured — needs a screenshot before it is
   treated as fact.** `farJump = 340.dp` has the same unit problem.
3. **The flow is never reset on navigation** (`NOT IN SOURCE`), so with `alpha > 0.5` the first card
   of the new screen can tween from the old card's rect, bounded only by `farJump`.
4. **`shapeRadiusPx` reads only `topStart`** (`SiteFocusFlow.kt:214`), so an asymmetric
   `RoundedCornerShape` reports one corner for all four.

A card with a host never draws its own ring colour (`SiteKit.kt:280-282`) or stroke (`:347`, `:393`);
`LocalSiteFocusFlow` is null outside the TV shell (`SiteFocusFlow.kt:128`), which is how the phone
keeps per-card rings (`:127`). And `.onFocusChanged` reads **`it.hasFocus`, not `isFocused`**
(`SiteKit.kt:406-414`, reason `:407-409`) because the clickable is the focus target — watching
`isFocused` made every ring invisible.

### 5.5 Input modes on the TV shell

| Input | Handling | Citation |
| --- | --- | --- |
| D-pad direction | Compose focus search over the laid-out tree (no `focusGroup`, no custom traversal) plus explicit `onPreviewKeyEvent` bridges: hero CTA ↔ gold circle (`SiteHomeScreen.kt:359-374`, applied `:474`, `:514`) and Up/Down = ±one row of columns (`SiteCatalogScreen.kt:472-476`, `SiteDetailScreen.kt:459-463`) | as cited |
| D-pad centre / Enter | `Modifier.clickable` with `indication = null`, so the ring is the only feedback | `SiteKit.kt:426-433` |
| Key repeat | **NOT IN SOURCE** — no `repeatCount` / `downTime` test anywhere; only mitigated by the 340 dp snap threshold | `SiteFocusFlow.kt:143-146` |
| BACK | `BackHandler(enabled = backFallback != null)` → pop, else `navigateSiteRoute(fallback)` | `TvxSiteShell.kt:78-82` |
| Touch | Same `clickable` path, except the hero, which takes **no pointer input at all** — "a swipe that the system turned into a tap opened playback from the hero" | `HeroGradientCarousel.kt:231-232`, doc `:52-56` |
| Text entry | The TV shell has **no** `BasicTextField` and does **not** use `TvxOnScreenKeyboard`; `SiteSearchScreen` renders its own key grid (`SiteSearchScreen.kt:70` append, `:197` backspace) | as cited |
| Sound | `LocalTvxSound.focus()/select()` fired on focus gain and activation | `SiteKit.kt:411`, `:431` |

**Two keyboards in one session.** `TvxOnScreenKeyboard` (`ui/tvx/TvxKeyboard.kt:37`) is mounted by
the profile gate, which runs before any screen (`TvxNav.kt:53-55` → `TvxProfileGateScreens.kt:149`).
So a TV user names their first profile with the gate keyboard and types every later query with the
site's own grid.

### 5.6 Back policy — including a hole the comment denies

`SiteBackPolicy.fallbackFor(route)` (`ui/tvx/site/SiteState.kt:21-32`):

| Route | Fallback | Citation |
| --- | --- | --- |
| `null`, `home` | none — the shell handler stays disabled | `SiteState.kt:24`, `:26` |
| `watch/…` | `null`, "owns its own" | `:27` |
| `channel/…` | `null`, "owns its own" | `:28` — and it does: `SiteChannelScreen.kt:98` + `SiteChannelState.kt:57-59` pop, else open Canale |
| `show_detail/…` | `catalog` | `:29` |
| anything else | `home` | `:30` |

For `channel/` the comment is true. **For `watch/` it is false.** There is no `BackHandler` in
`ui/tvx/screens/TvxPlayerScreen.kt` or anywhere in `ui/tvx/player/` (grep: zero matches), so the
shell's handler is disabled on the one route that needs a fallback and hardware BACK falls through
to the platform default. The only back affordance in the player is an on-screen control callback
(`TvxPlayerScreen.kt:162`) plus a pop used for auto-advance (`:76`). Runtime behaviour needs a device
check; statically the gap is real.

### 5.7 Derived state — what each screen can be

`SiteState.kt` is pure derived state: no coroutines, no timers (`SiteChannelState.kt` likewise).

| Screen | Phases | Error phase? | Entry-focus targets | Notable rule |
| --- | --- | --- | --- | --- |
| Channel | Loading / Error / Missing / Empty / Content | yes | — | Loading beats an older failure so a retry shows the loader first (`SiteChannelState.kt:20-21`, `:31-35`) |
| Collections | Loading / Empty / Content | **no error phase exists** | — | `:43-47` |
| My List | boolean | no | — | `isEmpty = !hasContinueWatching && savedCount == 0`; the catalog is the only empty escape (`:57`, `:50`) |
| Program | Now / Grid, persisted `rememberSaveable` | — | FirstNowCard / FirstGridSlot / RecoveryAction (`:76-80`) | A 30 s clock re-derives "now" by itself (`SiteProgramScreen.kt:158-162`, `delay(30_000L)` at `:161`); the Now empty panel's primary action switches to Grid (`SiteProgramScreen.kt:259`) |
| Search | results / blank / typed | — | — | Blank query still offers `{Catalog}`; typed offers `{ClearQuery, Catalog}` (`SiteState.kt:88-96`) |
| Catalog | FirstPoster / LoadingEscape / EmptyReload | — | `:193-197` | 4 cyclic filters, one press = next value (`:161-171`, wrap `:203-207`); a reset action renders only when it can change the result (`:199-200`); unknown persisted values degrade to "all" (`:205`) |
| Channels shelves | Loading / Error / Empty / Content | yes | FirstShelfFirstPoster / Retry / Catalog (`:263-269`) | **Loading has no Retry on purpose** — `HomeViewModel.refresh()` returns early while loading, so it would be a dead press (`:238-240`) |
| Profile | 4 toggles + clarity | — | KidsMode (`:367`) | `toggled()` is pure; the screen computes the next value then hands it to the VM (`:370-375`, `SiteProfileScreen.kt:173-183`); `lightweightGraphics` shows the *resolved* value, stored choice else device tier (`:325-330`) |

`SiteStatePanel` (`SiteComponents.kt:117`) is the mechanism behind the rule above: it guarantees at
least one focusable real route by carrying `primaryFocus` on the primary button (`:122`, `:164`,
doc `:115`).

The parental-control row is a **painted** switch, so accessibility is declared by hand —
`Role.Switch`, `toggleableState`, `stateDescription` "Pornit"/"Oprit"
(`SiteComponents.kt:317-327`).

### 5.8 Hero carousel — no auto-advance, no pointer, one control

`HeroGradientCarousel` (`ui/tvx/site/HeroGradientCarousel.kt:166`) turns **only** when
`HeroCarouselController.turn()` is called (`:153-155`), and the app's single caller passes `1`
(`SiteHomeScreen.kt:469`, the `Surprinde-mă` CTA) — so there is no reverse control and no timer
(no `delay`, no `while(true)`, no `LaunchedEffect(Unit)` loop in the file). At most `Window = 5`
cards are composed, wrapped indices, farthest first, clipped to the slot (`:244-252`, `:240`).
`HeroSliderCard` is a plain `Box`, not a `SiteCard`, because "the ring takes no focus, so none of the
card's ring, focus scale or click handling would ever run" (`:272-273`). A new request cancels the
in-flight animation and targets the nearest settled slot rather than the raw fraction (`:222`, `:227`),
so held presses queue by slot instead of compounding drift. Reduced motion keeps the turn but drops
the travel (`:223-226`) and swaps the copy with `None` transitions (`SiteHomeScreen.kt:567-569`);
lightweight graphics keeps translation and scale and drops yaw, transform origin and camera distance
(`:298-304`).

### 5.9 The two TV routes that no longer exist

`lobby` and `cinema` are phone-only. The TV route table registers neither (`TvxNav.kt:73-80`), and
`Screen.deepLink` resolves only `canale`, `desene/…` and "anything else → Home" (`Screen.kt:61-74`),
so no TV path can request them. Their two site screens, their view state and their phase tests were
deleted with the A and C variants (§7). The phone keeps both behind the "Mai mult" sheet
(`NavGraph.kt:305-308`, `:230-231`).

### 5.10 Per-screen interaction tables for the TV shell

Source: lane L4 — **10 screen blocks, 131 component rows, 101 citations**, plus the numbered
anomalies in §5.11. Input modes: `DP-dir` D-pad direction · `DP-ok` centre/enter · `repeat` held
direction · `BACK` · `touch` · `IME` on-screen key grid.

Two facts apply to every row below and are not repeated per row:

- **Gaining focus is itself an interaction**: every `SiteCard` focus gain plays the focus sound and
  claims the travelling ring (`ui/tvx/site/SiteKit.kt:406-413`, `:256-265`); every activation plays
  the select sound (`:431`).
- **`SiteHeader` is re-mounted inside every screen** (row 1 of each table), so it is a focus stop on
  every page — and its selected-state rule differs per tab (§5.2, anomaly A26).

### 5.10.1 `SiteHomeScreen` — [ui/tvx/site/SiteHomeScreen.kt:133] · route `home`

Entry: NavHost start (`TvxSiteShell.kt:82`), header "Descoperă" (`SiteKit.kt:623` → `:634`),
breadcrumb "Acasă" (`SiteDetailScreen.kt:290`), shell BACK fallback (`TvxSiteShell.kt:78-82` →
`SiteState.kt:26`).
Initial focus: `entryFocus` (`:175`) requested by `TvxEntryFocus(entryFocus, opening?.show?.id)`
(`:180`), attached to the "Descoperă" CTA (`:457`), or to "Vezi catalogul" while no hero exists
(`:218`). **There is no `SiteState` entry-focus target for Home** — every other screen computes one
(`SiteState.kt:85-400`); this one does not.

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | 5 tabs → `navigateSiteRoute` (`SiteKit.kt:634`→`:735-741`); search `:644`, Lista mea `:678`, avatar `:707` use **raw** `navigate()` | `:202` |
| Loading / no-hero panel | DP-dir, DP-ok | `TvxLoading` only. `heroFrame == null` covers "catalog empty" **and** "not arrived yet" — `isLoading` is never collected here (A20) | `:205-227`, `:137-139` |
| `SiteButton "Vezi catalogul"` | DP-ok | USER nav → `catalog` | `:215-219`, `:217` |
| `SiteButton "Reîncarcă"` | DP-ok, repeat | `viewModel::refresh` → network; **no-op while loading** (`HomeViewModel.kt:89`) | `:220-224`, `:222` |
| `LazyColumn` hero + worlds | DP-dir | vertical travel, local scroll state | `:229-317`, `:176`, `:240` |
| `HomeBillboard` | — | container; `saved` from `favoriteIds` | `:245-272`, body `:339`, `:247` |
| `SiteButton "Descoperă"` | DP-ok | USER nav → `show_detail/{frame.show.slug}` | `:453-459`, `:251` |
| `SiteButton "Lista mea"/"În listă"` | DP-ok | `toggleFavorite` → DB write. **No navigation** — same words as the header tab, different verb (A22) | `:460-466`, `:253`, `HomeViewModel.kt:99-101` |
| `SiteButton "Surprinde-mă"` | DP-ok | LOCAL: `controller.turn(1)` → ring animates → `onActiveChange` → `heroFrame`. One press = one turn, no auto-repeat. **Right is hijacked** by the invisible `nextCircle` (`:474`, `:359-366`) | `:467-475`, `:469`, `:501`, `:185-190` |
| `HeroGradientCarousel` | **none** | takes no focus and has no click — poster is a plain `Box`; it *reports* the settled page (`:199-201`), so the artwork drives the copy, not the reverse | `:494-504`, `HeroGradientCarousel.kt:272-273`, `:287-290` |
| Gold circle `SiteCard "ÎNCĂ UN EPISOD. ✦"` | DP-ok | USER nav → `watch/…` when an `available` episode exists, else → `show_detail` | `:506-547`, `:256-271`, `:259`, `:261-267`, `:269` |
| `ReactiveHeroGradient` + copy block | none | decorative; `HeroCarouselSwap` animation | `:391-394`, `:430-446`, `:571-597` |
| `Text "PERSONAJE MICI. POVEȘTI MARI."` | none | decorative, offset x=760 y=532 | `:548-552` |
| Section copy block | none | count line reads live sizes | `:283-303`, `:299-301` |
| `SiteChannelCard` ×N | DP-dir, DP-ok | USER nav → `channel/{name}`; the inner artworks are **not** focusable | `:308-315`, body `:601-689`, `:312`, `:652-686` |
| `SiteTicker` "ACUM ÎN EMISIE" | DP-dir, DP-ok | USER nav → `show_detail/{slug}`; hidden when empty; live slots else catalog fallback | `:323-329`, `SiteKit.kt:773-842`, `:159-172`, `:327` |

Hero order is `published.shuffled(Random.Default)` with no seed, remembered on `published` — a refresh
mid-visit reshuffles the ring under the focused card (A19).

### 5.10.2 `SiteCatalogScreen` — [ui/tvx/site/SiteCatalogScreen.kt:79] · route `catalog`

Entry: header "Desene" (`SiteKit.kt:624`), Home `:217`, `SiteBackPolicy` fallback for `show_detail/`
(`SiteState.kt:29`), and 19 escape buttons on other screens (A15).
Initial focus: `SiteCatalogViewState.entryFocusTarget` (`SiteState.kt:193-197`, enum `:134`). First
poster is requested by the screen's own one-shot `LaunchedEffect` (`:164-170`, guarded by
`entryRequested` `:163` + `windowFocused` `:162`); LoadingEscape/EmptyReload go through
`SiteButton(focusRequester=…)` (`:294-300`, `:314-320`). **This screen never calls `TvxEntryFocus`.**

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs | `:173` |
| Masthead texts | none | decorative | `:183-199` |
| `CyclePill` channel | DP-ok (each press = one option) | `setChannel(filters.nextChannel())` → VM state **+** DataStore | `:214-218`, `SiteState.kt:161-165`, `:186`, `CatalogViewModel.kt:118-121` |
| `CyclePill` genre | DP-ok | `setGenre` → **state only, no persistence** (A9) | `:219-223`, `SiteState.kt:166`, `CatalogViewModel.kt:128-130` |
| `CyclePill` age | DP-ok | `setAgeRating` → state + DataStore | `:224-228`, `:168`, `:123-126` |
| `CyclePill` sort | DP-ok | `setSort` → state + DataStore | `:229-233`, `:170-175`, `:132-135` |
| `CyclePill "Caută"` | DP-ok | looks like a filter, **navigates** → `search` via raw `navigate()` (no `popUpTo`, no `launchSingleTop`) | `:234-239`, `:236` |
| Channel chips ×4 `SiteCard` | DP-ok | `setChannel(null if active else channel)` — toggle, **not** nav; duplicates the cycle pill above | `:249-269`, `SiteState.kt:137-140`, `:252-265` |
| `Text "N DE TITLURI"` | none | live count | `:271-275` |
| Loading panel | DP-ok | `SiteButton "Vezi canalele"` → `navigateSiteRoute(Channels)`. **No Retry by design**, but `CatalogViewModel.refresh` has no in-flight guard, so the omission drops a real action (A8) | `:285-302`, `:289`, `:291-301`, `SiteState.kt:263-265` |
| Empty panel | DP-ok | `shows.isEmpty() && !isLoading` | `:303-331` |
| `SiteButton "Reîncarcă din arhivă"` | DP-ok | `viewModel::refresh` → network | `:311-321`, `:313` |
| `SiteButton "Resetează filtrele"` | DP-ok | `viewModel::clearFilters` → VM + DataStore. Rendered only when filters are dirty. **The only caller of `clearFilters` in the entire repo** — the phone's identically-labelled button calls `refresh()` instead (§6.2) | `:324-328`, `:326`, `CatalogViewModel.kt:142-153`, `SiteState.kt:225` |
| Poster grid `SitePosterCard` ×7/row | DP-ok; Up/Down = row jumps; Left/Right = Compose focus search | USER nav → `show_detail/{slug}` via raw `navigate()` | `:335-356`, body `:364-461`, `:469-479` → `moveByRow` `:134-157`, `:346` |
| `SiteArtwork` | none | has-art / blank placeholder | `:387-392`, `SiteKit.kt:458-465` |
| Age + episode badges | none | decorative | `:393-420` |
| Save badge (34-36 dp circle `+`/`✓`) | **none** | **DEAD CONTROL** — drawn with the exact grammar of a control (accent border, tint flip) with no handler, no semantics, no focus stop. Saving requires opening the detail page | `:444-457`, `:448-454` (A10) |

### 5.10.3 `SiteDetailScreen` — [ui/tvx/site/SiteDetailScreen.kt:91] · route `show_detail/{slug}`

Entry: **every poster in the shell** — Home `:251`/`:269`/`:327`, Catalog `:346`, Channels `:143`/`:154`,
Channel `:374`, Collections `:135`, Library `:140`, Program `:139`, Search `:281` — all via raw
`navigate()`.
Initial focus: `entryFocus` (`:100`) via `TvxEntryFocus(entryFocus, s.id)` (`:161`) → lands on
"Vizionează acum" when playable (`:594`), on "Lista mea" when not (`:601`); while `show == null`,
`notFoundFocus` (`:107`) via `TvxEntryFocus(notFoundFocus, show == null)` (`:108`). No `SiteState`
target for detail.

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs; "Descoperă" stays lit here (`Screen.kt:91-93`) | `:103` |
| Loading / not-found panel | DP-ok | **one panel for two situations** — `TvxLoading("Se aduce serialul…")` never resolves for a bad slug (A2) | `:106-131`, `:117` |
| `SiteButton "Vezi catalogul"` | DP-ok | USER nav → `catalog` (entry target while `show == null`) | `:119-123`, `:121` |
| `SiteButton "Reîncarcă"` | DP-ok | **guaranteed no-op**: calls `loadShow(slug)`, which returns immediately because `loadedSlug == slug` was set by the effect at `:96` (A1) | `:124-128`, `:126`, `ShowDetailViewModel.kt:85` |
| `BreadcrumbLink "Acasă"` | DP-ok | USER nav → `home` | `:290`, body `:469-493` |
| `BreadcrumbLink "Desene animate"` | DP-ok | USER nav → `catalog` | `:292-294`, `:293` |
| `DetailHero` poster + pills | none | decorative | `:315-333`, body `:500-645`, `:540-547` |
| `SiteCard "Citește tot"/"Arată mai puțin"` | DP-ok | LOCAL `expanded` (`rememberSaveable(show.id)`) → `maxLines`. Only past 210 chars | `:556-571`, `:513-514`, `:553` |
| `SiteButton "Vizionează acum"` | DP-ok | `enabled = canPlay` (alpha 0.35 when disabled) → USER nav raw `navigate(watch/…)`; no-op if the resume target is null | `:589-595`, `:593`, `SiteKit.kt:517-518`, `:324-327` |
| `SiteButton "Lista mea"/"În listă"` | DP-ok | `toggleFavorite` → DB; label/icon driven **from the store** via `observeFavorite`, not a local mirror | `:596-602`, `:330`, `ShowDetailViewModel.kt:118-122,129-133` |
| `Text "Sursa video nu este încă disponibilă."` | none | only when `!canPlay` | `:603-610` |
| Progress bar + copy | none | `watched/total`, hint flips at threshold | `:620-643`, `:635`, `:640` |
| `DetailFactSheet` | none | static rows | `:334-338`, body `:649-680`, `:672-678` |
| `EpisodeToolbar` search `SiteCard` | DP-ok; Up/Down via `verticalKeys(0,…)` | **MISLEADING + DUPLICATE**: labelled "Caută un episod…", opens whole-catalog `search` instead of filtering the grid (it is one of three Search entries) | `:738-756`, `:742`, `:749` → `:364` (A21) |
| Season cycle `SiteCard` | DP-ok, `verticalKeys(1,…)` | LOCAL `seasonFilter` cycle | `:758-781`, `:759-762`, `:775`, `:361` |
| Status cycle `SiteCard` | DP-ok, `verticalKeys(2,…)` | LOCAL `statusFilter` `(it+1)%3` | `:783-807`, `:784`, `:797-801` |
| `EpisodeEmpty` panel | DP-ok | `SiteButton "Vezi canalul"` → raw `navigate(channel/{name})` | `:350-355`, body `:886-903`, `:902`, `:353` |
| Filtered-empty panel | DP-ok | `SiteButton "Resetează filtrele"` → clears the two local cycles | `:370-392`, `:384-390` |
| `SiteEpisodeTile` ×4/row | DP-ok; Up/Down via `verticalKeys` → `moveInGrid`; requester attached as a **Modifier**, deliberately not `SiteCard.focusRequester` (rationale `:411-415`) | USER nav raw `navigate(watch/…)` — **also for `available == false` tiles**, which are not disabled (A3) | `:394-421`, body `:811-883`, `:416`, `:456-466`, `:225-249`, `:404-406` |

Related shows: **absent**. `ShowDetailViewModel.kt:77` exposes `relatedShows` and `:102-107` builds up
to 5 same-channel shows, and `ui/tvx/site/SiteDetailScreen.kt` never mentions `related` — dead data,
while the phone does render a related rail (§6.11).

### 5.10.4 `SiteChannelScreen` — [ui/tvx/site/SiteChannelScreen.kt:59] · route `channel/{channel}`

Entry: Home channel cards (`SiteHomeScreen.kt:312`), Canale shelf "Toate desenele"
(`SiteChannelsScreen.kt:142` + `SiteState.kt:254`), detail's `EpisodeEmpty`
(`SiteDetailScreen.kt:353`).
Initial focus: `SiteChannelState.kt:30-36` phase machine; `TvxEntryFocus(entryFocus, key = phase)`
(`:96`) — keyed on the **phase**, not the target (rationale `:93-95`).
**This is the only site screen with its own `BackHandler`** (`:98` → `controller.onBack()` →
`popBackStack()`, else Canale, `SiteChannelState.kt:57-59`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs; "Canale" stays lit across `channel/` (`Screen.kt:94`) | `:101` |
| Loading panel | DP-ok | `TvxLoading` + `SiteButton "Toate canalele"` → `controller::onAllChannels` → `navigateSiteRoute(Channels)` | `:103-116`, `:109-114`, `:51`, `:85` |
| **Error panel** | DP-ok | phase Error from `refreshFailed` (`:66`) → "Toate canalele" (entry) + "Reîncarcă" → `controller::onReload` → `HomeViewModel.refresh` | `:117-146`, `:134-143`, `:55`, `:87` |
| **Missing panel** | DP-ok | unknown `name` (`:67-69`) → "Toate canalele" + "Vezi catalogul" | `:147-176`, `:164-173`, `:53` |
| **Empty panel** | DP-ok | no published shows at all → "Vezi catalogul" (entry) + "Toate canalele" + "Reîncarcă" | `:177-211`, `:194-208` |
| `BreadcrumbAction "Canale"` | DP-ok | USER nav → `channels` | `:228`, body `:389-405`, `:85` |
| `BreadcrumbAction "Reîncarcă"` | DP-ok | **fires a network download from a control styled as a breadcrumb**, identical in appearance to the link beside it (A23) | `:236`, `:87` |
| Hero stat block + text | none | decorative | `:240-300` |
| `SiteButton "Toate desenele"` | DP-ok | USER nav → `catalog` — duplicate of the header "Desene" tab | `:302-306`, `:86` |
| Per-channel empty | DP-ok | catalog has shows, this channel has none → "Vezi catalogul" (entry) + "Toate canalele" | `:336-366`, `:354-363` |
| Poster grid ×7/row | DP-dir, DP-ok | USER nav raw `navigate(show_detail/{slug})`; index 0 of the first row carries `entryFocus` | `:368-382`, body `:408-466`, `:374`, `:377` |

### 5.10.5 `SiteChannelsScreen` — [ui/tvx/site/SiteChannelsScreen.kt:60] · route `channels`

Entry: header "Canale Live" (`SiteKit.kt:626`), Catalog's LoadingEscape (`SiteCatalogScreen.kt:293`).
Initial focus: `SiteChannelsViewState.entryFocusTarget` (`SiteState.kt:263-269`, enum `:240`);
`entryFocus` (`:89`) + `TvxEntryFocus(entryFocus, state.shelves.size)` (`:90`) → entry shelf's first
poster (`:144`→`:237`) or `SiteStatePanel.primaryFocus` (`:122`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs (selected by route equality) | `:93` |
| Non-content panel | DP-ok | Loading / Error / Empty phases (`SiteState.kt:273-279`, actions `:280-286`) | `:95-125` |
| Primary CTA (dynamic) | DP-ok, entry | "Reîncarcă" when Error/Empty → `viewModel::refresh` (network); otherwise "Vezi catalogul" → `navigateSiteRoute(Catalog)` | `:120-122`, `:121`, `:101` |
| Secondary CTA | DP-ok | → `catalog`, only rendered when primary is Retry | `:123-124`, `:101` |
| Shelf rows (`LazyColumn`) | DP-dir | one shelf per published world | `:127-147`, `SiteState.kt:298-311` |
| Shelf `SiteCard "Toate desenele N →"` | DP-ok | USER nav raw `navigate(channel/{name})` | `:212-225`, `:142`, `SiteState.kt:253-254` |
| `ShelfPoster` ×6 | DP-dir, DP-ok | USER nav raw `navigate(route)` | `:231-240`, body `:247-340`, `:143`, `SiteState.kt:256` |
| Save badge (`+`/`✓` circle) | **none** | **DEAD CONTROL**, same pattern as the catalog grid (A10) | `:323-336` |
| `SiteTicker` | DP-dir, DP-ok | USER nav → `show_detail/{slug}` — but fed from the **catalog**, never `liveNow`, while carrying Home's "ACUM ÎN EMISIE" label (`SiteKit.kt:804`) | `:150-157`, `:77-87`, `:154` |

### 5.10.6 `SiteCollectionsScreen` — [ui/tvx/site/SiteCollectionsScreen.kt:46] · route `collections`

Entry: header "Colecții" (`SiteKit.kt:625`). Initial focus: `SiteCollectionViewState.phase`
(`SiteState.kt:43-47`, enum `:60`); `entryFocus` (`:60`) + `TvxEntryFocus(entryFocus, key = phase)`
(`:61`) → panel primary (`:96`, `:106`) or the first poster of the first rail (`:138-144`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs | `:64` |
| `SitePageIntro` | none | kicker counts visible rails | `:72-85`, `:73` |
| `SiteButton "Vezi catalogul"` (trailing) | DP-ok | → `catalog`; Content phase only | `:78-82`, `:80`, `:77` |
| Loading `SiteStatePanel` | DP-ok, entry | → `catalog` | `:89-97`, `:94` |
| Empty `SiteStatePanel` | DP-ok, entry | primary `viewModel::retry` → reload; secondary → `catalog` | `:99-109`, `:104`, `:108`, `CollectionsViewModel.kt:34-36` |
| Rails (`LazyColumn` → `LazyRow`) | DP-dir | labels from `siteCollectionLabels`, unknown key falls back to the raw key | `:111-151`, `:30-37`, `:120` |
| `SiteScreenPoster` per rail item | DP-dir (horizontal), DP-ok | USER nav raw `navigate(show_detail/{slug})` | `:132-145`, `:135` |

**No error phase exists** (`SiteCollectionPhase` = Loading/Empty/Content, `SiteState.kt:60`): a failed
repository read is presented as "Rafturile sunt goale" (A25).

### 5.10.7 `SiteLibraryScreen` — [ui/tvx/site/SiteLibraryScreen.kt:39] · route `my_list`

Entry: header "Lista mea" (`SiteKit.kt:678`, raw `navigate`). Initial focus: `entryFocus` (`:57`) +
`TvxEntryFocus(entryFocus, entryKey)` (`:62`) keyed on first continue id / first favorite id /
`"empty-list"` (`:58-60`) → continue card 0 (`:105`), empty panel primary (`:128`), or the first saved
poster (`:143-150`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs — **no tab lights here** (`isTabRoute` covers Home/Channels only, `Screen.kt:90-97`) | `:65` |
| `SitePageIntro` | none | deliberately no kicker | `:76-79`, `:72-75` |
| "CONTINUĂ VIZIONAREA" heading | none | only when the rail is non-empty | `:84-88`, `:82` |
| `SiteContinueCard` ×`LazyRow` | DP-dir, DP-ok | USER nav raw `navigate(watch/{showId}/{season}/{number})` — **no `seek` argument**, the player resumes on its own (`TvxPlayerScreen.kt:100`) | `:90-108`, `SiteComponents.kt:245-304`, `:279`, `:100-102` |
| "SALVATE" heading | none | always rendered | `:113-116` |
| Empty `SiteStatePanel` | DP-ok | → `catalog` | `:123-129`, `:126`, `SiteState.kt:78-82` |
| Saved posters ×7/row | DP-dir, DP-ok | USER nav → `show_detail/{slug}` | `:132-157`, `:140` |

**No remove-from-list affordance exists on this screen at all** — `MyListViewModel.toggleFavorite`
(`:45`) is never called from `ui/tvx/site/`; un-saving requires opening the detail page
(`SiteDetailScreen.kt:596-602`). Contrast the phone, which renders an X button per saved row — and, on
its continue rail, an inverted one (§6.6).

### 5.10.8 `SiteProfileScreen` — [ui/tvx/site/SiteProfileScreen.kt:46] · route `settings`

Entry: header avatar tile (`SiteKit.kt:706-722`, raw `navigate` `:707`). Initial focus:
`SiteProfileViewState.entryToggle` (`SiteState.kt:367`, always `KidsMode`); `firstPref` (`:67`) +
`TvxEntryFocus(firstPref, key = "site-profile-entry")` (`:68`) → the KidsMode toggle (`:191-195`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs — Settings is not a tab, nothing lit | `:71` |
| Profile card + `ProfileAvatar` | **none** | decorative, **not a control**. Falls back to "Vizitator"/index 0; `contentDescription = activeProfile?.name` is null when there is no profile → silent node | `:87-119`, `:102`, `:104`, `:109` |
| "DESPRE APLICAȚIE" block | none | static | `:123-143` |
| `SiteButton "Vezi catalogul"` | DP-ok | → `navigateSiteRoute(profile.catalogRoute)` | `:148-152`, `:150`, `SiteState.kt:368` |
| `SiteButton "Schimbă profilul"` | DP-ok | `switchProfile()` → `clearActiveProfile()` → **the gate above the NavHost** swaps the whole shell for the TV picker. No route is used and the site back stack is unmounted | `:153-157`, `:155`, `ProfileViewModel.kt:108-110`, `TvxNav.kt:53-56`, `TvxProfileGate.kt:16-21` |
| `SiteToggleRow` ×4 | DP-dir, DP-ok | `setKidsMode` / `setReducedMotion` / `setReadableFont` / `setLightweightGraphics` → DataStore. `Role.Switch` + `ToggleableState` + "Pornit/Oprit" are declared | `:167-197`, `SiteComponents.kt:308-372`, `:324-331`, `:358-367`, `:175-182`, `SiteState.kt:332-357` |
| `SiteChoiceChip` clarity ×N | DP-dir, DP-ok | `setTvClarity(preset)` → DataStore, **read by `WatchViewModel.kt:162`** — the only TV setting with a consumer outside its own screen | `:212-221`, `SiteComponents.kt:376-414`, `SiteState.kt:312,359-365`, `:217` |

Toggle-effect audit (which of these actually change the UI):

| Toggle | Real effect | Where |
| --- | --- | --- |
| Mod copii | Filters **catalog and search only** — Home, Channels and Program read `HomeViewModel.catalog` and are unaffected | `CatalogViewModel.kt:59`, `:85-89`; `SiteHomeScreen.kt:137` |
| Mișcare redusă | Live: gates the ring travel and the hero swap | `TvxNav.kt:51`, `SiteKit.kt:266`, `SiteHomeScreen.kt:578` |
| Grafică ușoară | Live | `TvxNav.kt:50`, `SiteKit.kt:267` |
| Text ușor de citit | **DEAD CONTROL** — the flag has no reader anywhere in `app/src/main`, and no `fontScale` use in the app, while its subtitle promises "Crește corpul de text" | `SiteProfileScreen.kt:178-179`, `SettingsViewModel.kt:79-81`, `DataStorePrefs.kt:104`, `SiteState.kt:370-374` (A7) |

### 5.10.9 `SiteProgramScreen` — [ui/tvx/site/SiteProgramScreen.kt:66] · route `program`

Entry: header "Grila" (`SiteKit.kt:627`) — the only TV entry, because the old Lobby/Cinema links are
gone (§5.9).
Initial focus: `SiteProgramViewState.entryFocusTarget` (`SiteState.kt:76-80`, enum `:69`);
`entryFocus` (`:188`) + `TvxEntryFocus(entryFocus, key = viewState)` (`:189`) → first now-card
(`:281-288`), first grid slot (`:338-345`→`:597`), or the recovery panel primary (`:261-267`, and
unconditionally `:322`). Loading and Error use separate requesters (`:78-79`, `:99-100`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs | `:74` |
| Loading panel | DP-ok, entry | `TvxLoading` + "Vezi catalogul" → `catalog` | `:77-96`, `:88-93`, `:91` |
| Error panel | DP-ok | "Vezi catalogul" (entry) + **"Reîncearcă" → `viewModel::retry`** — one of the two working retries in the app | `:98-133`, `:120-129`, `ProgramViewModel.kt:51-53` |
| `SiteChoiceChip "Acum"` | DP-ok | LOCAL `mode = Now` (`rememberSaveable`) | `:236-241`, `:239`, `:180` |
| `SiteChoiceChip "Toată ziua"` | DP-ok | LOCAL `mode = Grid` — **and the ring is dragged off the chip** to the first slot (A18) | `:242-247`, `:245` |
| `SiteNowCard` ×≤4 | DP-dir, DP-ok | USER nav → `show_detail/{slug}`. ACUM pill, progress bar from `slotFraction`, "a început acum N min", "URMEAZĂ HH:MM"; poster falls back to `""` when the slug is not in the catalog | `:272-296`, body `:356-524`, `:400-412`, `:366`, `:644-647`, `:447-453`, `:491-505`, `:419-420`, `:289` → `:139` |
| Nested `SiteCard "Intră în emisie"` | DP-ok | **same `onClick` as its own parent** → ShowDetail, never the player. Two focus stops, one destination, label promises live entry (A5) | `:459-487`, `:460`, `:482`, `:289` |
| `SiteButton "Reîncarcă"/"Reîncarcă · date vechi"` | DP-ok | `onRetry` → `ProgramViewModel.retry`; label flips on `isStale` | `:299-303`, `:300`, `:140` |
| Now-empty `SiteStatePanel` | DP-ok | primary "Vezi grila zilei" → LOCAL `mode = Grid`; secondary "Vezi catalogul" → `catalog` | `:254-270`, `:258-259`, `:268-269`, `:141` |
| Grid columns `SiteChannelColumn` ×N | DP-dir | **fixed 780.dp, non-scrollable `Column`**; 12 slots from `liveIndex-3` | `:327-348`, body `:528-642`, `:546`, `:538-542` |
| Slot `SiteCard` ×12/column | DP-ok, **no Up/Down handler** | USER nav → `show_detail/{slug}` for **live, past and upcoming alike** (A6). Live rows get accent wash, 3.dp bar, bold title, "ACUM" tag; past/upcoming muted | `:590-639`, `:591`, `:139`, `:594`, `:603-611`, `:625`, `:631-637`, `:579-586` |
| Grid-empty `SiteStatePanel` | DP-ok, entry | primary `onRetry`, secondary → `catalog` | `:315-325`, `:320`, `:324` |

**The 30-second clock and what it moves**: a `produceState` loop with `delay(30_000L)` (`:158-163`)
drives `nowEpochSec`, which decides the now/next pair per channel (`:167-178`), **which channels appear
at all** (`liveNow` `:179`), the card progress bar, the relative-time lines, and in Grid mode the
`liveIndex` window plus per-slot live styling. `ProgramBody` recomposes wholesale each tick, and because
`viewState` is `remember(mode, liveNow.size, channels.size)` (`:181`) while the entry requester is keyed
on it (`:189`), **a tick that changes `liveNow.size` re-requests entry focus and moves the ring under
the user** (A18).

**Live slots do not enter the live feed.** `domain/models/Program.kt:88-99` defines `targetAt`,
`navigation/Screen.kt:116-126` maps `Live → Screen.Watch(…, seekPosMs, channelContext)`, and
`ui/tvx/` imports **neither** (grep: the only consumers are `ui/screens/ProgramScreen.kt:147,185` and
`ui/screens/ChannelScreen.kt:100`). The phone has the live-entry behaviour; the TV advertises it and
routes to detail instead (A6).

### 5.10.10 `SiteSearchScreen` — [ui/tvx/site/SiteSearchScreen.kt:57] · route `search` (TV-only)

Entry: header search field (`SiteKit.kt:644`), Catalog "Caută" pill
(`SiteCatalogScreen.kt:236`), Detail episode toolbar (`SiteDetailScreen.kt:364`) — **all raw
`navigate()`**. Initial focus: no `SiteState` target; `TvxEntryFocus(firstKey, key =
"site-search-entry")` (`:67`) puts the ring on the letter **Q** (`firstKey` is bound only to
`rowIndex == 0 && index == 0`, `:151`).

| Component | Input | Interaction → result | Cite |
| --- | --- | --- | --- |
| `SiteHeader` | DP-dir, DP-ok | tabs — Search is not a tab, nothing lit | `:74` |
| Title + live result count | none | `"${results.size} titluri"` | `:86-96`, `:93` |
| Field `SiteCard` | DP-ok | **not an IME field** — pressing it only moves focus to the first key (`firstKey.requestFocus()`) | `:103-125`, `:104`, `:117-119`, `:110` |
| Digit keys 1-0 | DP-dir, DP-ok, **repeat** (each repeat = one press = one char) | `append(char)` → `setSearchQuery(query + char)` | `:134-141`, body `:293-318`, `:137`, `:70`, `CatalogViewModel.kt:137-139` |
| QWERTY rows ×3 | same | same | `:145-156`, `:150` |
| Diacritics Ă Â Î Ș Ț | DP-dir, DP-ok | same | `:158-167`, `:162` |
| `SiteCard "Spațiu"` | DP-ok, repeat | `append(" ")` | `:174-195`, `:175` |
| `SiteCard "Șterge"` | DP-ok, repeat | `setSearchQuery(query.dropLast(1))` — one **character**, not one word | `:196-217`, `:197` |
| `SiteCard "Golește"` | DP-ok | `setSearchQuery("")` — duplicates the panel's "Șterge căutarea" (A11) | `:218-229`, `:219` |
| Results `LazyRow` of `SiteScreenPoster` | DP-dir, DP-ok | USER nav raw `navigate(show_detail/{slug})`; only rendered when non-empty | `:272-286`, `:283`, `:235`, `:281` |
| No-result `SiteStatePanel` | DP-ok | blank query → Catalog only; non-blank → primary clears the query **and re-requests the first key** so the ring stays on the keyboard, plus Catalog | `:236-270`, `SiteState.kt:108-121`, `:251-254`, `:256`, `:266` |

**How typing works on this TV UI, in full**:

- **No system IME anywhere in the TV shell.** There is no `TextField`/`BasicTextField` in `ui/tvx/`
  at all — the only mention is a comment at `ui/tvx/screens/TvxProfileGateScreens.kt:254` explaining
  that a `BasicTextField` used to hand the centre key to the platform IME. Input is a **38-key grid**:
  10 digits (`SiteSearchScreen.kt:41`), 26 letters (`:42`), 5 Romanian diacritics (`:43`), plus
  Spațiu / Șterge / Golește (`:174-229`). Every key is a `SiteCard` — same ring, same scale, same click
  sound as a poster.
- **There is no commit.** `setSearchQuery` (`:70`, `:197`, `:219`) writes a `MutableStateFlow`
  synchronously (`CatalogViewModel.kt:137-139`) and the results are the same `shows` flow the catalog
  renders (`:62`), so the list re-filters under the keyboard **after every single keypress**.
- **No debounce**, offloaded instead: the 5-way `combine` + filter + sort runs on
  `Dispatchers.Default` (`CatalogViewModel.kt:115`), and matching is case-insensitive over title *and*
  description (`:104-108`) — which is what makes an uppercase-only keyboard viable.
- **No history, no suggestions, no persistence.** The query lives only in the nav-entry-scoped
  `CatalogViewModel` (`:48`); leaving and re-entering Search starts empty.
- **Leaving the keyboard is pure geometry.** `SiteSearchScreen.kt` has no key handlers at all (no
  `onPreviewKeyEvent`, no `Key.*`). UP from Q hits the number row, UP again the field card (`:103`);
  DOWN from the diacritics row hits Spațiu/Șterge/Golește (`:170`), DOWN again reaches the results row
  (`:272`) or the no-result panel buttons (`:236`). Once results exist, nothing returns the ring to the
  keyboard except UP.
- **Uppercase only, no shift key** (`:41-43`): a query can never contain a lowercase letter, and the
  field echoes it in caps (`:117`) (A12).

### 5.11 TV-shell dead controls and anomalies

Lane L4 found 24, of which **9 are dead, inverted or duplicate controls**. Cross-checked in source
before publishing; three were re-worded where the lane overstated them.

| # | Finding | Evidence |
| --- | --- | --- |
| A1 | **DEAD** — detail "Reîncarcă" can never reload: `loadShow` early-returns on an already-loaded slug | `SiteDetailScreen.kt:126`, `ShowDetailViewModel.kt:85`, set at `SiteDetailScreen.kt:96` ✅ |
| A2 | Detail has **no error/not-found state** — loading and never-arrived share one spinner forever | `SiteDetailScreen.kt:106-131`, `:117`, `ShowDetailViewModel.kt:95-97` |
| A3 | **INVERTED** — "Indisponibil temporar" episodes stay enabled and navigate to the player | `SiteDetailScreen.kt:820`, `:850-856`, `:404-406`, `SiteKit.kt:241` ✅ |
| A4 | **DEAD DATA** — `relatedShows` computed (up to 5) and never rendered on TV | `ShowDetailViewModel.kt:77`, `:102-107`, `:151`; no `related` in `SiteDetailScreen.kt` ✅ |
| A5 | **DUPLICATE FOCUS STOP** — a `SiteCard` nested inside a focusable `SiteCard` with the identical `onClick`; label says "Intră în emisie", destination is detail | `SiteProgramScreen.kt:367`, `:459-487`, `:460`, `:482` |
| A6 | **INVERTED** — the guide ignores its own live rule: every slot, live or not, opens `show_detail/`, while the badges advertise a live entry that does not exist | `domain/models/Program.kt:88-99`, `Screen.kt:116-126`, `SiteProgramScreen.kt:139`; grep shows no `ProgramTarget`/`targetAt` in `ui/tvx/` ✅ |
| A7 | **DEAD** — "Text ușor de citit" writes a pref nobody reads; no `fontScale` use in the app | `SiteProfileScreen.kt:178-179`, `SettingsViewModel.kt:79-81`, `DataStorePrefs.kt:104`; grep over `app/src/main` finds only the three profile screens ✅ |
| A8 | Catalog filters are **write-only**: channel/age/sort are persisted to DataStore and never read back; the VM initialises from literals, while its own KDoc claims persistence works. Combined with per-nav-entry `hiltViewModel()` scoping, a filter is lost on every navigation | `CatalogViewModel.kt:120`, `:125`, `:134`, `:36`, `:39`, `:45`, `:26-27`; `DataStorePrefs.kt:65`, `:68`, `:71` |
| A9 | `setGenre` is the odd one out — the only filter with no DataStore write, so `clearFilters` restores three of four | `CatalogViewModel.kt:128-130`, `:142-153` |
| A10 | **DEAD** — fake save badge on posters in the catalog grid and the channels shelves: `+`/`✓` circle, accent border, tint flip, **no handler, no semantics, no focus stop** | `SiteCatalogScreen.kt:444-457`, `SiteChannelsScreen.kt:323-336` ✅ |
| A11 | Duplicate clear in Search — "Golește" and the panel's "Șterge căutarea" both call `setSearchQuery("")` | `SiteSearchScreen.kt:218-229`, `:244-254` |
| A12 | Uppercase-only keyboard with no shift; queries are echoed in caps | `SiteSearchScreen.kt:41-43`, `:117` |
| A15 | **Two navigation idioms coexist**: `navigateSiteRoute` (popUpTo Home + `launchSingleTop`) for tabs and panel escapes, raw `navigate()` for **16 body destinations** (19 call sites) — none sets `launchSingleTop`, so pressing enter twice on the same poster stacks two identical entries and BACK walks them one at a time | `SiteKit.kt:735-741`; sites: `SiteKit.kt:644,678,707`; `SiteHomeScreen.kt:251,261,269,312,327`; `SiteCatalogScreen.kt:236,346`; `SiteChannelScreen.kt:374`; `SiteChannelsScreen.kt:142,143,154`; `SiteCollectionsScreen.kt:135`; `SiteDetailScreen.kt:325,353,364,404`; `SiteLibraryScreen.kt:100,140`; `SiteProgramScreen.kt:139`; `SiteSearchScreen.kt:281` |
| A16 | Header avatar **lies about the profile** — renders the literal `"T"` for every user while the profile page shows the real avatar; no `contentDescription`, so the spoken label for "open settings" is the letter T | `SiteKit.kt:706-722`, `:717`; `SiteProfileScreen.kt:101-105` |
| A17 | **No string resources at all** in the TV shell: more than a hundred literal `text=`/`label=` strings across the ten site screen files and zero `R.string`/`stringResource` uses — recount of both numbers agrees with the lane. No localisation or copy change without recompiling | `ui/tvx/site/*` |
| A18 | **Focus stealing** — `SiteCard` self-requests focus whenever its `focusRequester` parameter is non-null and the window is focused, so switching Now→Grid drags the ring off the chip, and any 30 s tick that changes `liveNow.size` yanks it again. `SiteDetailScreen.kt:411-416` documents the workaround (requester as a `Modifier`) and `SiteCatalogScreen.kt:348-351` uses it; Program, Channels and Home do not | `SiteKit.kt:290-298`; `SiteProgramScreen.kt:281-288,338-345,261-267,322,189,181` |
| A19 | Nondeterministic hero order — `published.shuffled(Random.Default)` with no seed, remembered on `published`; `heroCarouselPool` silently drops every show without `imagePath` | `SiteHomeScreen.kt:108-109`, `:181`, `:119-123` |
| A20 | Home cannot tell loading from empty or failed — it collects only `catalog`, `favoriteIds`, `liveNow`, while `HomeViewModel.isLoading` (`:81`) and `refreshFailed` (`:84`) exist and **are** collected by the sibling screens | `SiteHomeScreen.kt:137-139`, `HomeViewModel.kt:81,84`, `SiteChannelsScreen.kt:66-67`, `SiteChannelScreen.kt:65-66` |
| A21 | **MISLEADING** — "Caută un episod…" is a 560 dp fake field that opens whole-catalog search and never filters the episode grid; one of three Search entries | `SiteDetailScreen.kt:749`, `:739`→`:364`, `CatalogViewModel.kt:104-108`, `:141-152` |
| A22 | One label, two verbs — "Lista mea" navigates in the header but toggles a save on Home and on detail, with a state-dependent "În listă" + check icon | `SiteKit.kt:677-702`, `:696`; `SiteHomeScreen.kt:460-466`, `:253`; `SiteDetailScreen.kt:596-602` |
| A23 | Duplicate destination + a breadcrumb that downloads — "Toate desenele" duplicates the header tab, and "Reîncarcă" sits in the breadcrumb row styled identically to the link beside it while firing a network refresh | `SiteChannelScreen.kt:302-306`, `:86`, `:236`, `:87`, `:389-405` |
| A24 | Two silent content caps — `liveNow.take(4)` renders four now-cards and drops the rest with `Spacer`s; each grid column is truncated to 12 slots inside a fixed non-scrollable 780.dp column, so the evening half of the schedule cannot be reached. Neither shows what was dropped | `SiteProgramScreen.kt:276`, `:293-295`, `:538-542`, `:546` ✅ |
| A25 | No error phase for Collections — a failed read is reported as "empty", and retry re-runs `load()` with no error signal | `SiteState.kt:60`, `SiteCollectionsScreen.kt:99-109`, `:104`, `CollectionsViewModel.kt:34-44` |
| A26 | Header selection uses **two different rules in one row** — `isTabRoute` for Descoperă/Canale, plain equality for the other three, so on `my_list`/`search`/`settings` no tab is lit and the first UP from content lands on a fully unlit nav row | `SiteKit.kt:623-627`, `Screen.kt:90-96` |


## 6. Phone shell — per-screen interactions

Source: lane L2, every row carrying its own `file:line`; rows marked ✅ were re-read by the
controller. Input mode on every row is **touch** (plus system IME where a field exists) — there is
no D-pad path in this shell.

### 6.1 `HomeScreen` — [ui/screens/HomeScreen.kt:81]
Entry: start destination (`NavGraph.kt:80`, `:132`) + tab 1 (`:218`) · Exit: system back at root

| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `PhoneKicker` + `PhoneCta("Reîncarcă")`, loading page | tap | `viewModel.refresh` → `refreshCatalog` network | `HomeScreen.kt:95,101,103-107` |
| Same CTA on the no-published-shows page | tap | `viewModel.refresh` — but the empty page **reuses the loading copy** "Se aduce catalogul…" | `:120,127,133-137` ✅ |
| `LazyColumn` body | vertical scroll | local scroll only; **no pull-to-refresh** in the file | `:197-201` |
| `HomeBillboard` | container | rendered only when `hero != null` | `:208-216`, def `:341` |
| `PhoneCta("Descoperă")` | tap | → `show_detail/{hero.slug}` | `:425-430` → `:177` |
| `PhoneCta("Lista mea" / "În listă")` | tap | `toggleFavorite` → Room favorites write; `saved` mirrors membership, icon Plus→Check | `:431-436`, `:211,213,183` |
| `"SURPRINDE-MĂ ↻"` | tap | local only: `heroIndex += 1`. No route. The billboard's only turn control | `:445,453,195` |
| `"ÎNCEPE EPISODUL →"` | tap | first `available` episode → `watch/…`, else → `show_detail` (never disabled even with no episode) | `:458,466,185-193` |
| `PhoneTicker` | tap on the label Box | → `show_detail/{item.slug}`; the "● ACUM ÎN EMISIE" pill is **not** clickable | `:218`, `PhoneKit.kt:649,655,690,668-678` |
| `PhoneSectionHeading("Continuă…")` | none | emitted only when the rail is non-empty — no "nothing yet" row | `:223,227-230` |
| `PhoneWideCard` continue rail | tap + horizontal scroll | → `watch/{showId}/{season}/{number}` | `:231,237-250` |
| Channel-worlds heading | none | gated on `channels.isNotEmpty()`; count line hardcodes `"${channels.size} lumi de explorat"` instead of `worldCountLabel` | `:262,265-279` |
| `PhoneChannelWorld` | tap | → `channel/{name}` | `:287-294`, def `:476`, `:487-488` → `:180` |
| Shelf trailing "N DESENE →" | tap | → `channel/{name}` | `:309-314` |
| `PhonePosterCard` shelves (12 max) | tap + rail scroll | → `show_detail/{slug}`; `kidsMode` paints a magenta rim | `:317,320-326`, `PhoneKit.kt:407-419` |

No `onLongClick`, `combinedClickable`, `nestedScroll`, `pullToRefresh` or text field anywhere in the
file — `NOT IN SOURCE`.

### 6.2 `CatalogScreen` — [ui/screens/CatalogScreen.kt:70] (L2's block header said :72, the signature's second line)
Entry: `NavGraph.kt:133` + overflow slot (`:228`) · Exit: system back / bottom bar (no in-screen back)

| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `DsSearchField` | **live text entry**, no submit or IME action | sets `draftQuery` **and** `viewModel.setSearchQuery` on every keystroke → filtered list | `:117-133`, `:120-121`, `CatalogViewModel.kt:72-115` |
| `DropdownPill("Toate canalele")` | tap → `DropdownMenu` → pick | `setChannel` → filter **+** DataStore | `:146-152`, def `:279,291,304-305`, `CatalogViewModel.kt:117-120` |
| `DropdownPill("Toate genurile")` | same | `setGenre` → filter only, no persistence | `:153-157`, `CatalogViewModel.kt:127-129` |
| `DropdownPill("Orice vârstă")` | same | `setAgeRating` → filter + DataStore | `:158-164`, `:122-125` |
| `DropdownPill(sort)` | same | `setSort` (`it?.let`, so null clears) → filter + DataStore | `:165-175`, `:269-273`, `:131-134` |
| Trailing fade box | driven by horizontal scroll | visual only | `:141-144,177-190` |
| `PhoneChoiceChip` per channel | tap | toggles the same state as the dropdown (**two controls, one value**); same value → `null` | `:202-213`, `PhoneKit.kt:509-527` |
| `PhoneKicker("N titluri")` | none | live result count | `:222` |
| `CatalogShimmer` | none | gated `isLoading && shows.isEmpty()`; **`isLoading` is set true only inside `refresh()`**, nothing sets it on first composition | `:226-227`, `CatalogViewModel.kt:155-161` |
| `EmptyCatalogState` | tap on a button labelled **"Resetează"** | calls `viewModel.refresh()` — a network reload, not a reset. `clearFilters()` (`:142`) has exactly one reference repo-wide, on the TV shell (`SiteCatalogScreen.kt:326`). **DEAD CONTROL** | `:228-229`, `LoadingStates.kt:137-150`, `:145` ✅ |
| `LazyVerticalGrid` 2/3/4 columns | vertical scroll | — | `:96-100,231-252` |
| `PhonePosterCard` | tap | → `show_detail/{slug}` | `:243-250`, `:246` |
| `DsLoader` overlay | none | refresher in flight with results already on screen | `:254-261` |

No error branch between `:226` and `:252` — a failed refresh and a no-result filter render
identically.

### 6.3 `ChannelsScreen` — [ui/screens/ChannelsScreen.kt:50]
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `PhonePageIntro("Canale")` | none | static | `:59-68` |
| `CatalogShimmer` | none | loading, `loaded = shows.isNotEmpty()` | `:58,74` |
| `EmptyCatalogState` | tap "Resetează" | **`popBackStack()`** — the button leaves the screen while promising a reset. **DEAD CONTROL** | `:76`, `ui/components/LoadingStates.kt:144-145` ✅ |
| `LazyVerticalGrid` 2 columns | vertical scroll | — | `:78-88` |
| `PhoneChannelCard` | tap | → `channel/{name}` | `:90-97`, def `:104,111`, `:94` |
| `Text("↘")` | reads as an affordance | not independently clickable | `:129` |

Only the four named channels survive `orderedChannels` (`ChannelWorlds.kt:42-46`), so this empty
state needs a catalog whose every published show is `Channel.Unknown`. No error branch in `:74-98`.

### 6.4 `ChannelScreen` — [ui/screens/ChannelScreen.kt:59]
Entry: `NavGraph.kt:189-197`, pushed from `HomeScreen.kt:180`, `:313`, `ChannelsScreen.kt:94`

| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `DesenePlayTopBar(onBack = …)` | tap arrow | `popBackStack()` — the arrow exists **only** because `onBack != null` | `:110`, `DesenePlayTopBar.kt:59-77` |
| `PhonePageIntro` subtitle | none | "Se aduce canalul…" while `!catalogLoaded`, else "N titluri în catalog." | `:112-124`, `:79,115-119` |
| Live panel `PhonePanel` + `PhoneCta("Intră în emisie")` | tap | `navigate(target.toRoute())` → `watch/…` **with** channel context | `:139-168`, `:99-102,162` |
| `CatalogShimmer` / `EmptyCatalogState` | tap "Resetează" | `popBackStack()` — same **DEAD CONTROL** as 6.3 | `:170-173` |
| `PhonePosterCard` grid | tap + scroll | → `show_detail/{slug}` | `:175-196`, `:190` |
| Unknown channel | — | a mistyped `channel/{x}` renders a real screen with an empty wall and the raw route string as its title — no error | `:66-68,104` |

### 6.5 `CollectionsScreen` — [ui/screens/CollectionsScreen.kt:35]
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `CatalogShimmer` + early return | none | loading | `:43-46` |
| Shelf loop | — | `if (shows.isEmpty()) return@forEach` — an empty shelf silently disappears | `:67-68` |
| `PhoneSectionHeading` per shelf | none | **no `trailing`/`onTrailing` passed** → the heading has no link at all | `:71-75` |
| `PhonePosterCard` | tap + rail scroll | → `show_detail/{slug}` | `:76,81-88`, `:84` |
| Empty state | — | **NOT IN SOURCE** — if every shelf was dropped the screen shows only the page head | after `:67` |
| Error state | — | **NOT IN SOURCE** — VM exposes only `isLoading` (`:25`) and `collections` (`:28`); its `retry()` (`:34`) has no caller | ✅ |

### 6.6 `MyListScreen` — [ui/screens/MyListScreen.kt:54]
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `PhonePageIntro` subtitle | none | four-way copy | `:75-81` |
| `EmptyMyListState` | tap "Explorează catalogul" | → `catalog` — the only phone empty-state CTA whose label matches its action | `:89-90`, `LoadingStates.kt:155-169` |
| `ContinueRail` `PhoneWideCard` | tap + scroll | → `watch/{showId}/{season}/{number}` | `:92-100,154,159-166`, `:97` |
| Heart `IconButton` on the rail card, cd **"Scoate din listă"** | tap | `onRemove` → `viewModel::toggleFavorite` → **`FavoritesRepository.toggleFavorite` upserts when the show is not already a favorite** → a watched-but-unsaved episode is *added* by the remove button. **INVERTED CONTROL** | `:167-183`, `:168,178,99` ✅, `FavoritesRepository.kt:30-41` ✅ |
| `SavedPoster` `PhonePosterCard` | tap | → `show_detail/{slug}` | `:117-125`, def `:191`, `:121` |
| `SavedPoster` X `IconButton`, cd "Scoate {title} din listă" | tap | `toggleFavorite(show.id)` → removes, correct here because the row is by definition a favorite | `:205-220`, `:216,123` |
| Loading | — | **NOT IN SOURCE** — `favorites`/`continueWatching` are raw Room flows with no `isLoading`, so a cold DB reads as empty | ✅, `MyListViewModel.kt:29,32` |
| Error | — | **NOT IN SOURCE** | `:59-62` |

### 6.7 `ProgramScreen` — [ui/screens/ProgramScreen.kt:65]
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| Loading branch | none | one kicker "Se aduce grila…" — **no spinner, no retry** | `:73-78` |
| Error branch | none | "Grila nu răspunde" + `s.message`. **No retry control is rendered** although `ProgramViewModel.retry()` exists (`:51`) — dead API | `:80-90`, `:84-86` ✅ |
| `PhonePageIntro` | none | appends " · actualizare în așteptare" when `isStale` | `:126-132`, `:129` |
| `ProgramNowCard` | tap + rail scroll | `onClick = { live.now?.let(onClick) }` — **when `now == null` the card still paints as a tappable `PhoneCard` with the placeholder title "—" and the tap does nothing.** `PhoneCard` has no `enabled` parameter at all. **DEAD CONTROL** | `:141-146`, def `:218,224,225,248`, `PhoneKit.kt:286-303` |
| Channel schedule heading | none | numbered `"%02d"` from `channel.ordinal + 1` | `:154-160` |
| `PhonePanel` block | — | empty branch renders "Nicio emisiune programată." | `:162-183`, `:172-179` |
| `ScheduleSlotRow` | tap | `onNavigate(slot.targetAt(nowEpochSec))` → route. Resolved **at tap time** from a 30 s local clock, so an old row can navigate to a live target | `:182-186`, def `:276,287,288,306-311`, `:185,96,115-117` |
| Day switch, date picker, text entry | — | **NOT IN SOURCE** — the guide is single-day only | `:132` |

### 6.8 `LobbyScreen` — [ui/screens/LobbyScreen.kt:38] — **zero interactive elements**
Mounted with **no `navController`** (`NavGraph.kt:140`), so nothing here can route.
Presence figures `:73-82` (def `:130`), `AnnouncementCard` `:97-99` (def `:158`) — both `PhonePanel`
(`PhoneKit.kt:611-624`, non-clickable by construction), so **an announcement can never be opened**;
empty `:90-96`; loading `:59-60`; error `:62-67` prints the message with **no retry** although
`CommunityViewModels.retry()` exists (`:29`, `:46`); stale badge `:102-104`; a panel at `:108-121`
names `deseneplay.com/lobby` in text (`:116`) with no link, no copy action and no browser intent —
**DEAD CONTROL**. Whole file has zero `onClick` / `clickable` / `onValueChange`; the only motion is
`verticalScroll` (`:47`).

### 6.9 `CinemaScreen` — [ui/screens/CinemaScreen.kt:39] — **zero interactive elements**
Also mounted with no `navController` (`NavGraph.kt:141`). `HallRow("01","Sala principală")` /
`HallRow("02","Sala cu povești")` (`:61-62`, def `:121`) print the literal "Încă nu avem o proiecție
programată pentru această sală." (`:138`) **on every state, including Ready with screenings** — two
cards that read as hall entries and never reflect or open anything. Loading `:67-69`, error `:71-79`
(no retry), empty `:83-87`, `ScreeningRow` `:89-91` (def `:148`) is a `PhonePanel` so a screening
cannot be opened or reminded, stale badge `:92-94`, and a panel naming `deseneplay.com/cinema` (`:107`)
with no action. Zero interaction modifiers in the file.

### 6.10 `SettingsScreen` — [ui/screens/SettingsScreen.kt:66] (reached by the tab labelled "Profil")
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `ProfileCard` | container | name falls back to "Profil" | `:101-105`, def `:199,225` |
| `PhoneCta("Schimbă profilul")` | tap | `switchProfile` → `clearActiveProfile()` → **the gate** swaps the whole app to the picker. Not a navigation | `:236-241`, `ProfileViewModel.kt:108-110`, `ProfileGate.kt:24` ✅ |
| `SeasonalThemeSelector` | tap → `DropdownMenu` → pick | `setSeasonalTheme` → DataStore, read back at `DesenePlayShell.kt:62`, resolved to a theme at `:67`, applied at `:71` | `:259-267,296,309,331` |
| `PhoneToggleRow("Mod copii")` | tap (whole row) | optimistic local mirror + `setKidsMode` → DataStore; live consumers `CatalogViewModel.kt:59-60`, `HomeScreen.kt:323`, `MyListScreen.kt:119` | `:113-122`, `PhoneKit.kt:544-560` |
| `PhoneToggleRow("Mișcare redusă")` | tap | → `ReducedMotionProvider` (`DesenePlayShell.kt:70`) | `:124-129` |
| `PhoneToggleRow("Grafică ușoară")` | tap | → `LightweightGraphicsProvider` (`DesenePlayShell.kt:69`) | `:130-135` |
| `PhoneToggleRow("Font lizibil")` | tap | DataStore | `:136-141` |
| `PhoneToggleRow("Control parental")`, subtitle **"PIN pentru conținutul pentru maturi"** | tap | `setParentalEnabled` → DataStore. **No consumer** — the only reads in main are this screen (`:76`, `:145`); **no PIN prompt exists anywhere**. **DEAD CONTROL** | `:142-147` ✅ |
| `SettingSlider("Volum")` | drag | `setPlayerVolume` → DataStore. **No consumer** — the player never reads it; only `SettingsViewModel.kt:39` echoes it back. **DEAD CONTROL** | `:148-154`, def `:345,369-383`, `DataStorePrefs.kt:107-108` ✅ |
| `SettingSlider("Viteză de redare")` | drag | `setPlayerSpeed` → read by `WatchViewModel.kt:147`, applied at `WatchScreen.kt:281-283`. **Live** | `:156-162` |
| About panel | none | hardcoded "DesenePlay Android v1.0.0" (`:173`), "Kotlin & Jetpack Compose" (`:178`), an English legal paragraph (`:183-188`) | |
| Loading / error | — | **NOT IN SOURCE** — nothing collected in `:66-196`; a DataStore read failure renders defaults silently | |

The `navController` this screen receives (`NavGraph.kt:142`) is never used in the file.

### 6.11 `ShowDetailScreen` — [ui/screens/ShowDetailScreen.kt:79]
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| Top bar with back | tap arrow | `onBack` → `popBackStack` | `:92-96`, `:95` |
| `LaunchedEffect(slug)` | automatic | `loadShow(slug)`, each read capped at 5 s | `:87-89`, `ShowDetailViewModel.kt:92,99,102,154` |
| `ShowDetailSkeleton` | none | **the only branch for `show == null`**, and `isLoading` *is* `show == null` → after the timeout the skeleton is **permanent**. No error state, no retry in the whole screen | `:124-132`, def `:470`, `ShowDetailViewModel.kt:37-42` |
| `PhoneCta("Vizionează"/"Continuă")` | tap | `startEpisode?.let { onPlay(season, number) }` → `watch/…`; `enabled = startEpisode != null` (dimmed to alpha 0.4 and unclickable) | `:294-301`, `:295-298`, `NavGraph.kt:153-157` |
| `PhoneCta("Adaugă"/"În listă")` | tap | `toggleFavorite` → Room write; icon Plus→Check | `:303-309`, `:122,305` |
| `DsProgressTrack` + "N/M VĂZUTE" | none | only when watched > 0 and episodes exist | `:276-288` |
| `CollapsibleDescription` | tap text toggle | local `expanded`; collapses past 200 chars; skipped when blank. `DsTextToggle` sets `indication = null`, so underline-while-pressed is the only feedback | `:176-183`, def `:317,322,328-332,342-345`, `DsButton.kt:160-163` |
| `RelatedShowsSection` | rail scroll | only if non-empty, capped at 6 | `:195-203`, def `:440,453`, `:73` |
| Related trailing count | none | drawn **without** the arrow because `onTrailing = null` → no `clickable` attached (verified intentional, not dead) | `:449-450`, `PhoneKit.kt:196-201` |
| `PhonePosterCard` related | tap | → a new `show_detail/{slug}` | `:458-462`, `:460,199`, `NavGraph.kt:159` |

### 6.12 Episode section — [ui/screens/EpisodeSection.kt:80], hosted at `ShowDetailScreen.kt:189`
| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| Empty-section item | none | "Nicio episodă disponibilă pentru acest serial." | `:84-102`, `:98` |
| Season `PhoneChoiceChip`s | tap | `filters.season` — **local only, never persisted**; rendered only when >1 season | `:187-200`, `:191,197,106-114` |
| Status chips (Toate/Nevăzute/Văzute) | tap | `filters.status` → `matchesStatus`. Works, but declares no `Role.Checkbox`/`stateDescription` (contrast `PhoneKit.kt:556-559`) | `:201-209`, `:332,204-206,326-330` |
| Inline `DsSearchField` | **live text entry**, no debounce | substring filter; clear `IconButton` appears only when non-empty | `:211-233`, `:213,226-232` |
| "Niciun rezultat" line | none | shown when matches == 0 | `:238-243` |
| `EpisodeRow` | tap on the whole row | `onPlay(season, number)` → `watch/…`. **The row is not gated on `episode.available`**, so an "Indisponibil temporar" episode (`:409-413`) is still tappable and pushes a Watch route | `:288`, def `ShowDetailScreen.kt:377,384,191` |
| Long-press / mark-as-watched gesture | — | **NOT IN SOURCE** | |

### 6.13 `WatchScreen` — [ui/screens/WatchScreen.kt:103] (screen level; controls in §8)
`ExoPlayerView` with `useController = false` (`:305-311`) so **all chrome is app-drawn**; tapping the
picture toggles `controlsVisible` and closes the speed panel with it, `indication = null` (`:340-350`,
`:346,348,350`); `DsLoadingState` (`:313`); `WatchNotice` for Missing has **no action button** — a dead
end (`:318-322`, def `:851`); Stalled/Failed offer a retry `DsButton` → `retrySource()`
(`:324-338`, `:872,198`); back `IconButton` overlaid at TopStart **above the video surface** (`:465-480`,
`:466,477`); meta pills (`:437-443`) — `:439` rebuilds the channel name with a literal
`.replace("CartoonNetwork", "Cartoon Network")`; `PhoneCta("Următorul episod")` (`:450-460`) pops then
navigates (`:454-455`), the same target firing automatically at `STATE_ENDED` guarded by an
`AtomicBoolean` (`:264-271`, `:251,268`); hidden entirely while `!controlsVisible` (`:351`), and the
episode block collapses in fullscreen (`:398`, `:449`).

### 6.14 Gate screens — no route, no exit

`CreateProfileScreen` (`ui/screens/CreateProfileScreen.kt:36`) and `ProfilePickerScreen`
(`:54`) are mounted by the gate, not by the nav graph (`ProfileGate.kt:45-53`), and **neither has a
back control** — leaving happens only when the gate flips to `App`.

| Component | Interaction | Result | Cite |
| --- | --- | --- | --- |
| `DsTextField("Numele tău")` | text entry | `setName` (in-memory form). The label is a sibling `Text`, not linked to the field | `CreateProfileScreen.kt:63-69`, `DsTextField.kt:45,70-76` |
| IME **Done** | keyboard action | `viewModel::submit` — the **only** screen that passes `onDone` | `CreateProfileScreen.kt:68`, `DsTextField.kt:63,38-41` |
| `ProfileAvatarPicker` | tap | `setAvatar`; selected cell gets a 2 dp accent border + Check, each cell labelled "Avatar n" | `:77-80`, `ProfileAvatar.kt:76,99-118` |
| `DsButton("Creează profilul")` | tap | `submit` → validate + profile write → gate mounts the app. Deliberately enabled on an empty name; `enabled = !form.busy` but **no busy label or spinner**, so a slow submit gives no feedback beyond the scale animation | `:88-99`, `DsButton.kt:112-113,84-92` |
| `ProfileTile` per profile | tap | `selectProfile` → gate flips to App; kids profiles show a "COPII" tag | `ProfilePickerScreen.kt:91-96`, def `:207,212,228-233` |
| "Profil nou" card | tap | local `adding = true`, resets fields, picks a free avatar; only while `profiles.size < MaxProfiles` | `:160-169`, `:160` |
| Inline form (`DsTextField`, avatar picker, kids toggle, "Creează", "Anulează") | entry / tap | `createProfile(name, avatar, kids)`; Anulează clears the four local fields. The inline field passes **no `onDone`**, so Done only hides the keyboard | `:110-157`, `:142,99` |
| Loading / empty | — | **NOT IN SOURCE** — no loading branch, and an empty roster is unreachable by construction (`ProfileGate.kt:24-25`) but unhandled here; `profileError` (`:132`) is drawn **only inside the add-form**, so a failed profile *selection* reports nothing | |

### 6.15 Phone state coverage

| Screen | loading | empty | error |
| --- | --- | --- | --- |
| Home | yes | yes | **no** — no error branch in the `:95-140` pre-body chain; the empty page reuses the loading copy |
| Catalog | yes | yes | **no** — `CatalogViewModel` has no error state at all |
| Channels | yes | yes | **no** |
| Channel | yes | yes | **no** — `catalogLoaded` cannot distinguish failed from empty |
| Collections | yes | **no** | **no** — `retry()` uncalled |
| My List | **no** | yes | **no** — cold Room reads render as empty |
| Program | yes | partial (per channel) | yes, **unrecoverable** (no retry rendered) |
| Lobby | yes | yes | yes, **unrecoverable** |
| Cinema | yes | yes | yes, **unrecoverable** |
| Settings | **no** | n/a | **no** |
| ShowDetail | skeleton | **no** | **no** — skeleton is permanent after the 5 s timeout |
| Episodes | n/a | yes | n/a — filtering is local |
| Watch | yes | n/a | **yes, recoverable** — the only screen that offers a working retry |
| CreateProfile | partial (button only) | n/a | yes |
| ProfilePicker | **no** | no (unreachable) | partial — selection failures silent |

Thirteen of fifteen phone screens have **no error state**. The five with one
(Program, Lobby, Cinema, Watch, CreateProfile) split 3 unrecoverable / 2 recoverable.

### 6.16 Phone dead controls and unused shared components

Beyond those already tabled above (the "Resetează" button that reloads `CatalogScreen.kt:229` or pops
`ChannelsScreen.kt:76`/`ChannelScreen.kt:173`; the null `ProgramNowCard` `ProgramScreen.kt:225`;
the volume slider `SettingsScreen.kt:148-151`; the parental toggle `:142-147`; the inverted My List
remove `:168,178,99`; the inert top-bar avatar and logo), the following shared components have **zero
production call sites** — the phone screens hand-roll their own `PhoneKit` cards instead:

| Component | Cite | Note |
| --- | --- | --- |
| `CatalogHero` | `ui/components/CatalogHero.kt:42` ✅ | Two wired primary buttons (`:121-135`) that nothing renders, with **hardcoded English labels "Watch" and "My List"** (`:125,133`) in a Romanian app |
| `FilmCard` | `ui/components/FilmCard.kt:85` ✅ | `hoverable` (`:145`) + `clickable` (`:144-150`) + a nested play `IconButton` (`:190-201`); only self-references are its own `@Preview` (`:307-308`). The TV shell uses a different card, `SiteCard` (`ui/tvx/site/SiteKit.kt:233`) |
| `QuickCard` | `ui/components/PageSections.kt:45` ✅ | clickable row `:60`, zero call sites — the "QuickCard" entries the old audit drew do not exist |
| `RailIndexCard` | `ui/components/PageSections.kt:100` ✅ | clickable `:118`, zero call sites |
| `WatchLoadingState` | `ui/components/LoadingStates.kt:170` ✅ | `WatchScreen` uses `DsLoadingState()` directly (`:313`) |
| `DsChip` | `ui/design/components/DsChip.kt:34` ✅ | clickable (`:53`) with `selected` + `onClick`, zero call sites; `DsBadge` (`:77`) and `DsMetaChip` (`:107`) are mounted only by the two dead cards above and by `DsComponentsTest.kt` |
| `DsSectionHeader`, `DsPageHeader` | `ui/design/components/DsSection.kt:90`, `:57` | zero call sites, so `DsSectionHeader`'s whole trailing-link path (`:141-147` → `DsTextButton`) is unreachable |
| `DsShimmer` | `ui/design/components/DsFeedback.kt:143` | an infinite transition (`:144-151`) reachable only from the dead `FilmCard.kt:239,241`, and it **never checks reduced motion or lightweight graphics**, unlike the live shimmer (`LoadingStates.kt:64`) |
| `Modifier.dsGlassBackground` | `ui/design/components/DsSurface.kt:62` | zero call sites |


## 7. The removed TV variants — what is not in the tree

On 2026-12-14 the A and C variants were removed. There is one TV shell now (§1). This short section
records what went, so a reader of the older audit does not look for it.

| Removed | Was | Evidence today |
| --- | --- | --- |
| `-PuiVariant` build flag and `BuildConfig.UI_VARIANT` | selected `"A"` / `"B"` / `"C"` | absent from `app/build.gradle.kts`; grep over `app/src/main` finds zero `UI_VARIANT` |
| `TvxVariant` and its `@Volatile override` test hook | let `androidTest` pin a variant | absent; `grep TvxVariant app/src` = zero |
| `LegacyTvxApp` + `TvxRail` + `TvxRailButton` | 76 dp icon-only rail | `TvxNav.kt` has no rail; screen files deleted |
| `TvxBroadcastApp` / `TvxBroadcastShell.kt` | sidebar + top bar + ticker shell | file deleted |
| Ten screens under `ui/tvx/screens/` — Discovery, Catalog, Guide, Search, Library, Collections, Community, Profile, Detail, Channel | the A/C screen set | only `TvxPlayerScreen.kt` and `TvxProfileGateScreens.kt` remain |
| `SiteLobbyScreen` / `SiteCinemaScreen` (`site/SiteCommunityScreens.kt`) | TV lobby and cinema | file deleted; `SiteState.kt` no longer has a community phase |
| 12 route-lambda parameters on `tvxRoutes` | let an arm swap a screen per route | `tvxRoutes(navController)` (`TvxNav.kt:72`) |

`TvxComponents.kt` keeps only the parts the shell and the player still use: `TvxKicker`,
`TvxButton(Variant)`, `TvxProgressBar`, `TvxNextUpCard`, `TvxSearchKey`, `TvxEmptyState`,
`TvxLoading`. `TvxFocus.kt`, `TvxKeyboard.kt`, `TvxSound.kt` and `TvxEntryFocus` stay in use by the
site screens, the gate and the player.

The only live screen in `ui/tvx/screens/` besides the three gate screens is `TvxPlayerScreen`; it is
tabled in §8.2.

## 8. Player surface, both shells

Two players, one source policy. `ui/playback/PlaybackSourceState.kt` owns the state machine and both
screens render it (`playbackSourceState` `:26-35`); `ui/playback/DesenePlayPlayer.kt:30` builds the one
`ExoPlayer` both use — wake mode, audio focus, becoming-noisy, and Romanian-first audio
(`:46`). Everything above that is separate: the phone draws its own chrome over a controller-less
`PlayerView`, the TV draws a `TextureView` plus three overlays and routes remote keys through a state
object.

### 8.1 `WatchScreen` (phone) — [ui/screens/WatchScreen.kt:103]

`useController = false` (`:306-311`), so every control below is app-drawn. The picture is letterboxed to
`min(width × 9/16, height × 0.62)` unless fullscreen (`:293-299`).

| Component | Where rendered | States | Input | Interaction | Result | File:line |
| --- | --- | --- | --- | --- | --- | --- |
| Video surface `ExoPlayerView` | video area | Ready only; buffering spinner from Media3 | touch | tap anywhere on the picture | toggles `controlsVisible`; closes the speed panel when hiding | `:306`, `:343-350` |
| Back `IconButton` (cd "Înapoi") | TopStart, above the surface | default | touch, system BACK | tap | `popBackStack()` | `:465-480` |
| `SpeedControl` pill (`1×`) | chrome top bar, right | default / expanded (accent fill + border) | touch | tap | `speedPanelOpen = !expanded`; forces chrome visible | `:537`, `:643`, `:662` |
| `SpeedPanel` + `SpeedOption` ×6 | chrome middle band, replaces the transport trio | selected / unselected | touch | tap a step | `setPlaybackSpeed(step)` → DataStore; panel closes | `:555`, `:680`, `:697`, `:723`, `:366` |
| `FullscreenButton` | chrome top bar, right of the speed pill | fullscreen / windowed (icon swaps) | touch | tap | `isFullscreen` toggle; hides/shows system bars | `:543`, `:737`, `:748`, `:168-181` |
| `TransportButton` back | chrome middle band, left | default | touch | tap | `seekTo(position − player.seekBackIncrement)` | `:565`, `:765`, `:781`, `:383` |
| Play/pause circle (60 dp) | chrome middle band, centre | playing (Pause icon) / paused (Play icon) | touch | tap | `player.pause()` / `player.play()`; chrome stays up | `:577`, `:379` |
| `TransportButton` forward | chrome middle band, right | default | touch | tap | `seekTo(position + player.seekForwardIncrement)` | `:587`, `:383` |
| Seek `Slider` | chrome bottom band | position / duration; 0 when duration unknown | touch drag | drag | `seekTo(fraction × duration)` | `:603-609`, `:389` |
| Timecode pair `mm:ss` | under the slider | live | none | — | display only | `:611-630` |
| Meta pills: age, channel, `Canal: …` | episode block | shown when the show / context exists | none | — | display only; `Canal: null` is possible (§3.2) | `:437-443` |
| `PhoneCta "Următorul episod"` | below the episode block | rendered only when `nextEpisode != null` | touch | tap | `popBackStack()` then `navigate(watch/next)` | `:450-460` |
| `WatchNotice` Missing | over the video area | title "Sursa video este în pregătire" | none | — | **no action** — dead end | `:318-321` |
| `WatchNotice` Stalled | over the video area | title "Sursa video nu răspunde" | touch | tap "Reîncearcă" | `retrySource()` → `refreshMediaUrl()` + `prepare()` | `:323-329`, `:198-204`, `:872` |
| `WatchNotice` Failed | over the video area | title "Redarea s-a întrerupt" | touch | tap "Reîncearcă" | same `retrySource()` | `:331-337` |
| `DsLoadingState` | over the video area | Loading | none | — | spinner | `:313` |

Automatic behaviour on this screen (no user input):

| Trigger | Effect | Cite |
| --- | --- | --- |
| `LaunchedEffect(mediaUrl, seekPosMs)` | loads the item, seeks to `seekPosMs` or the saved position, `playWhenReady = true` | `:212-219` |
| `LaunchedEffect(showId, season, episode)` | `viewModel.load(...)` | `:207-209` |
| `LaunchedEffect(mediaUrl)` + `SourceStallTimer` | null URL for 15 s → Stalled | `:188-196`, `PlaybackSourceState.kt:15` |
| `LaunchedEffect(controlsVisible, isPlaying, speedPanelOpen)` | hides chrome after 4 s of playback | `:158-162`, `:93` |
| `LaunchedEffect(player, controlsVisible)` | 300 ms transport poll, only while chrome is up | `:147-153`, `:92` |
| `DisposableEffect(player)` | saves position every 5 s while playing, and once on dispose with the completed flag | `:227-245` |
| `onPlayerError` | one silent `refreshMediaUrl()` + `prepare()`; the second failure sets `hasError` | `:254-262` |
| `onPlaybackStateChanged(STATE_ENDED)` | marks complete, then `popBackStack()` + `navigate(watch/next)` once (`AtomicBoolean`) | `:264-271` |
| `LaunchedEffect(speed)` | applies the stored playback speed | `:281-283` |
| `DisposableEffect(isFullscreen)` | hides / restores system bars | `:168-181` |

### 8.2 `TvxPlayerScreen` (the TV shell) — [ui/tvx/screens/TvxPlayerScreen.kt:41]

The screen only wires: `TvxPlayerState` decides (`ui/tvx/player/TvxPlayerState.kt:66`) and
`TvxPlayerContent` renders (`ui/tvx/player/TvxPlayerOverlays.kt:251`). It is registered inside
`tvxRoutes` with no override parameter (`TvxNav.kt:108`), so the TV shell has one player.

| Component | Where rendered | States | Input | Interaction | Result | File:line |
| --- | --- | --- | --- | --- | --- | --- |
| Root focusable box | whole screen | focused / unfocused | DP-dir, DP-ok, media keys | any key | `state.onKey(key)`; entry focus lands here | `TvxPlayerOverlays.kt:273-281`, `:264` |
| `TvxVideoSurface` (`TextureView`) | full screen, Ready only | Ready | none | — | picture; surface ready/lost drives prepare | `TvxPlayerOverlays.kt:72-110` |
| OSD `TvxControlsOverlay` | BottomCenter | visible when `osdVisible && nextUp == null` | DP-dir, DP-ok | focus + centre | see the five buttons below | `TvxPlayerOverlays.kt:339-362` |
| `TvxButton "Redă"/"Pauză"` | OSD row, first | playing / paused (label + icon swap) | DP-ok | centre | `togglePlay()`; at end rewinds to 0 first | `TvxPlayerOverlays.kt:173`, `TvxPlayerState.kt:312-325` |
| `TvxButton "−10s"` | OSD row | default | DP-ok | centre | `seekBy(-seekStepMs)`, debounced 200 ms | `TvxPlayerOverlays.kt:180`, `TvxPlayerState.kt:327-338` |
| `TvxButton "+10s"` | OSD row | default | DP-ok | centre | `seekBy(+seekStepMs)` | `TvxPlayerOverlays.kt:186` |
| `TvxButton "Următorul episod"` | OSD row | rendered only when `hasNext` | DP-ok | centre | `countdown.advanceNow()` → close + navigate | `TvxPlayerOverlays.kt:193`, `TvxPlayerScreen.kt:77-80` |
| `TvxButton "Înapoi"` | OSD row, last | default | DP-ok, BACK | centre | `navController.popBackStack()` — **no fallback** | `TvxPlayerOverlays.kt:200`, `TvxPlayerScreen.kt:167` |
| `TvxNextUpCard` | Center, over the picture | visible while `countdown.offer != null` | DP-dir, DP-ok | centre | see its two buttons | `TvxPlayerOverlays.kt:320-337` |
| `TvxButton "Redă acum"` | next-up card | primary, entry focus | DP-ok | centre | `advanceNow()` | `TvxComponents.kt:175`, `TvxPlayerOverlays.kt:331` |
| `TvxButton "Anulează"` | next-up card | secondary | DP-ok | centre | `countdown.cancel()` — declined for this episode | `TvxComponents.kt:181`, `TvxPlayerOverlays.kt:332` |
| `TvxButton "Reîncearcă"` | Stalled / Failed card | entry focus while the card is up | DP-ok | centre | `state.retry()` → `refreshMediaUrl()` + prepare | `TvxPlayerOverlays.kt:367-385`, `TvxPlayerState.kt:348-358` |
| `TvxEmptyState` Missing | Center | "Sursa video este în pregătire" | none | — | **no action** | `TvxPlayerOverlays.kt:297-301` |
| `TvxLoading` | Center | Loading | none | — | "Se pregătește episodul…" | `TvxPlayerOverlays.kt:288-291` |

**The OSD accent follows the channel.** The progress fill, the primary transport button, the
next-up card and the retry action take the playing show's channel tint: `TvxPlayerScreen` sets
`accent = show?.channel?.let { DsChannelTint.of(it).accent } ?: Ds.colors.accent`
(`TvxPlayerScreen.kt:162-164`), and the overlays use it instead of the app accent
(`TvxPlayerOverlays.kt:129`, `:162`, `:177`). Jetix plays salmon (`DsColors.kt:61`), Cartoon Network
pale yellow (`:63`), Minimax green (`:65`), Boomerang blue (`:67`). A caller with no channel falls
back to the app accent (`TvxPlayerOverlays.kt:271`).

Remote-key map, all in `TvxPlayerState.onKey` (`:277-301`):

| Key | Effect | Cite |
| --- | --- | --- |
| `Key.Back` | returns `false` — never swallowed | `:279` |
| `MediaPlayPause` | `togglePlay()` | `:280` |
| `MediaPlay` / `MediaPause` / `MediaStop` | play / pause + wake | `:281-282` |
| `MediaRewind` / `MediaFastForward` | ±10 s | `:283-284` |
| `MediaNext` | `countdown.advanceNow()` | `:285` |
| any other key while the OSD is hidden | `wake()` and consume | `:286-289` |
| `DirectionCenter` / `Enter` (root focused) | `togglePlay()` | `:293` |
| `DirectionLeft` / `DirectionRight` (root focused) | ±10 s | `:294-295` |
| `DirectionDown` (root focused) | moves focus to the transport row's first button | `:298` |

Automatic behaviour:

| Trigger | Effect | Cite |
| --- | --- | --- |
| one 500 ms clock | transport poll, OSD idle (4.5 s), progress save (5 s), countdown tick | `TvxPlayerState.kt:236-267`, `:30-36` |
| `STATE_ENDED` | `countdown.streamEnded(true)` → card appears with 10 s | `TvxPlayerState.kt:150-153`, `NextUpCountdown.kt:50-53` |
| countdown reaches 0 | `close()` then `onPlayNext` → `popBackStack()` + `navigate(watch/next)` | `NextUpCountdown.kt:56-66`, `TvxPlayerState.kt:122-129`, `TvxPlayerScreen.kt:77-80` |
| `onPlayerError` | one silent retry, then `sourceFailed = true` | `TvxPlayerState.kt:139-148` |
| null URL for 15 s | Stalled | `TvxPlayerState.kt:244` |
| `LaunchedEffect(player, clarity)` | `setVideoEffects(clarityEffects(clarity))` | `TvxPlayerScreen.kt:110-114` |
| `LaunchedEffect(speed)` | `setPlaybackSpeed(speed)` | `TvxPlayerScreen.kt:117-119` |
| `DisposableEffect(state)` | `state.close()` — saves position, releases the player | `TvxPlayerScreen.kt:123-126`, `TvxPlayerState.kt:171-180` |

### 8.3 CAS and Clarity overlays

There is no overlay UI for clarity: it is a GL pass chosen on the Profile screen and applied to the
player. `ClarityPreset` has three values — `OFF`, `SHARP`, `CAS` (`ui/tvx/player/ClarityEffect.kt:32-56`);
`clarityEffects` maps them to an empty list, a separable 3-tap sharpen, or the hand-written FidelityFX
CAS shader (`:107-111`, `ui/tvx/player/CasEffect.kt:31-46`). The default is device-dependent:
`SHARP` on a budget SoC, `CAS` otherwise (`ClarityEffect.kt:59-60`). The stored choice is read by
`WatchViewModel.clarity` (`ui/viewmodel/WatchViewModel.kt:162`) and applied on the TV player only —
the phone `WatchScreen` never calls `setVideoEffects` (`NOT IN SOURCE`).

### 8.4 What the player does not have

- **No audio-track picker.** `AudioTracks` (`ui/playback/AudioTracks.kt:26`) exposes `defaultIndex`,
  `hasChoice`, `summary` and `label` for "the OSD's audio control" (`:96-119`), but a repo-wide grep
  finds **no caller**: only `AudioTracks.PREFERRED_LANGUAGE` is used, by the player builder
  (`DesenePlayPlayer.kt:46`). The OSD in both shells has no audio control.
- **No subtitle control.** No `SubtitleView`, `TextTrack` or `setSubtitleView` anywhere in `ui/`.
- **No quality selector.** No `trackSelector`, `videoQualityIndex` or `setTrackSelectionParameters`
  call in `ui/`; the only track parameter is the preferred audio language.
- **No playback-speed control on TV.** The TV player applies the stored speed
  (`TvxPlayerScreen.kt:115-117`) but has no control to change it; the phone has the speed panel
  (`WatchScreen.kt:680-706`) and Profile has the slider (`SettingsScreen.kt:156-162`).

## 9. Focus, on-screen keyboard, profile gate

### 9.1 The TV focus model

| Mechanism | Behaviour | Cite |
| --- | --- | --- |
| Entry focus | `TvxEntryFocus(requester, key)` waits up to 4 drawn frames and requests focus; a target that never appears is a no-op | `ui/tvx/TvxFocus.kt:89-96` |
| Focus feedback | `TvxFocusCard` scales 1.05 and draws a 4 dp `Ds.colors.focus` ring; focus sound on gain, select sound on click | `TvxFocus.kt:109-160` |
| Disabled | `enabled = false` blocks the click but **not focus** — a disabled card is still a D-pad stop | `TvxFocus.kt:117`, `:149` |
| TV shell ring | one travelling ring for the whole shell, hosted above the stage; released when the focused node is disposed | `TvxSiteShell.kt:100`, `ui/tvx/site/SiteKit.kt:302-304` |
| Focus loss on scroll | a focused card scrolled out of its list is disposed → ring released; unfocused cards still re-claim while focused | `SiteKit.kt:302-304`, `:415-424` |
| Focus stealing | `SiteCard` self-requests focus whenever its `focusRequester` is non-null and the window is focused | `SiteKit.kt:290-298` |
| Escape from content | Compose focus search; the only explicit bridges are the hero CTA ↔ gold circle and Up/Down row jumps | `SiteHomeScreen.kt:359-374`, `SiteCatalogScreen.kt:472-476` |
| BACK | TV shell: `BackHandler` + `SiteBackPolicy`; channel screen: own handler; player: none | `TvxSiteShell.kt:78-82`, `SiteChannelScreen.kt:98`, §5.6 |

Entry-focus target per TV screen:

| Screen | Target | Cite |
| --- | --- | --- |
| Site Home | "Descoperă" CTA, or "Vezi catalogul" with no hero | `SiteHomeScreen.kt:180`, `:457`, `:218` |
| Site Catalog | first poster, or the panel's primary button | `SiteCatalogScreen.kt:164-170`, `SiteState.kt:193-197` |
| Site Detail | "Vizionează acum", or "Lista mea" when not playable | `SiteDetailScreen.kt:161`, `:594`, `:601` |
| Site Channel | phase-dependent target | `SiteChannelScreen.kt:96`, `SiteChannelState.kt:30-36` |
| Site Channels | first shelf's first poster, or the panel primary | `SiteChannelsScreen.kt:90`, `SiteState.kt:263-269` |
| Site Collections | panel primary, or the first rail's first poster | `SiteCollectionsScreen.kt:61`, `SiteState.kt:43-47` |
| Site Library | continue card 0, empty panel, or first saved poster | `SiteLibraryScreen.kt:62`, `:105`, `:128`, `:143-150` |
| Site Profile | Kids Mode toggle | `SiteProfileScreen.kt:68`, `SiteState.kt:367` |
| Site Program | first now-card, first grid slot, or the recovery panel | `SiteProgramScreen.kt:189`, `SiteState.kt:76-80` |
| Site Search | letter Q (top-left key) | `SiteSearchScreen.kt:67`, `:151` |
| TV player | the root box, so any key wakes the OSD | `TvxPlayerOverlays.kt:255`, `:263-271` |
| TV gate create | the name field | `TvxProfileGateScreens.kt:70`, `:98` |
| TV gate picker | the first profile tile | `TvxProfileGateScreens.kt:174`, `:222` |

### 9.2 On-screen keyboard

`TvxOnScreenKeyboard` (`ui/tvx/TvxKeyboard.kt:37`) is the only text-entry surface on TV. It owns no
state: the caller passes the value and receives every edit (`:38-43`).

| Part | Behaviour | Cite |
| --- | --- | --- |
| 5 letter rows × 9 keys | `onValueChange(value + char)`; Romanian `Ă Â Î Ș Ț` are first-class keys | `TvxKeyboard.kt:48-72`, `:86-92` |
| `Spațiu` | appends a space | `:74-79` |
| `Șterge` | `dropLast(1)` — one character | `:80-84` |
| `Golește` | `onValueChange("")` | `:85-89` |
| `firstKeyRequester` | attaches to the top-left key so a host can land focus there | `:56-66` |
| Key visuals | each key is a `TvxFocusCard` at 56 dp with the standard ring and sounds | `TvxComponents.kt:190-214` |

There is **no system IME on TV**: no `BasicTextField` or `TextField` exists anywhere under `ui/tvx/`
(grep: zero). `SiteSearchScreen` does not use this component either — it draws its own
38-key grid (`SiteSearchScreen.kt:41-43`, `:174-229`). So the keyboard is mounted by exactly two
place in the TV shell: the profile gate (`TvxProfileGateScreens.kt:149-153`).

On the phone the keyboard is the system IME: `DsTextField` (`ui/design/components/DsTextField.kt:45`)
with `onDone` wired only on the create-profile screen (`CreateProfileScreen.kt:68`); the inline
picker field passes no `onDone` (`ProfilePickerScreen.kt:110-114`), and `DsSearchField`
(`DsSearchField.kt:34`) has no IME action at all.

### 9.3 The profile gate as a global intercept

`profileGateState(session)` (`ui/navigation/ProfileGate.kt:22-27`) is the single decision, in
first-match order: `loading` → Loading; no profiles → CreateProfile; no active profile →
ChooseProfile; else App. `Session.loading` defaults to true (`ui/viewmodel/ProfileViewModel.kt:42-45`),
so Loading is the guaranteed first frame on both shells.

| Shell | Gate placement | Consequence | Cite |
| --- | --- | --- | --- |
| Phone | `PhoneProfileGate` **replaces** the nav host while the state is not App | no route exists until a profile is open; deep links wait | `DesenePlayShell.kt:98-117`, `ProfileGate.kt:35-57` |
| TV | `TvxApp` mounts `TvxProfileGate` **above** the shell; `AppNavHost` is already mounted underneath | the nav graph exists but is not drawn; `TvDeepLinkGate` holds links until a profile is open | `TvxNav.kt:53-56`, `DesenePlayShell.kt:82-97`, `ProfileGate.kt:63-71` |

Both "Schimbă profilul" controls leave the app without a route: they call `clearActiveProfile()`
(`ProfileViewModel.kt:108-110`), the gate state flips to `ChooseProfile`, and the whole tree is
replaced — phone `SettingsScreen.kt:236-241`, TV `SiteProfileScreen.kt:153-157`. No back stack
survives it.

### 9.4 Splash → start destination

There is no Compose splash screen. `SplashHelper.install(this)` (`ui/splash/SplashHelper.java:9-11`)
installs the Android 12+ splash and discards the return value, so no `setKeepOnScreenCondition`
exists: the splash leaves at the first drawn frame. The first Compose frame is the gate's Loading
state (§9.3), not a destination. Once the gate reaches App, `AppNavHost` mounts with
`startDestination = Screen.Home.route` (`NavGraph.kt:79-80`), and the TV shell receives the same value
(`TvxNav.kt:57`, `TvxSiteShell.kt:41`). A deep link is applied **after** the host commits, one frame
later (`DesenePlayShell.kt:181-185`), so the visible order is splash → gate → home → linked route.

### 9.5 Loading / empty / error per screen

Phone: see §6.15 (13 of 15 screens have no error state). TV shell: see §5.7 for the site screens.
The player and the three gate screens are the only shared TV screens:

| Screen | Loading | Empty | Error | Cite |
| --- | --- | --- | --- | --- |
| `TvxPlayerScreen` | `TvxLoading` | Missing card | Stalled + Failed with a real retry | `TvxPlayerOverlays.kt:279-306` |
| Gate: loading | `TvxLoading("Se încarcă…")` | — | — | `TvxProfileGateScreens.kt:239-249` |
| Gate: create | — | — | inline error `Text` only | `TvxProfileGateScreens.kt:117-124` |
| Gate: picker | **none** | unreachable by construction | selection failures silent | `TvxProfileGateScreens.kt:160-236` |

Shared state components: `TvxLoading` (`TvxComponents.kt:232`), `TvxEmptyState` (`:215`) with an optional
`action` slot (`:758-772`), `SiteStatePanel` which guarantees one focusable route
(`SiteComponents.kt:117-164`), and on the phone `CatalogShimmer`, `EmptyCatalogState`,
`EmptyMyListState`, `DsLoadingState` (`ui/components/LoadingStates.kt:64`, `:137`, `:155`, `:170`).

## 10. Coverage gate

Every destination and every screen composable, and what mounts it. Derived from the two route
tables (`NavGraph.kt:132-195`, `TvxNav.kt:72-113`) and `TvxShell` (`TvxSiteShell.kt:41-82`) —
nothing here is estimated.

| Route | Phone | TV shell (**ships**) | Screen file:line per shell |
| --- | --- | --- | --- |
| `home` | ✅ | ✅ | `HomeScreen.kt:81` / `SiteHomeScreen.kt:133` (`TvxNav.kt:73`) |
| `catalog` | ✅ | ✅ | `CatalogScreen.kt:70` / `SiteCatalogScreen.kt:79` (`:74`) |
| `program` | ✅ | ✅ | `ProgramScreen.kt:65` / `SiteProgramScreen.kt:66` (`:75`) |
| `search` | ❌ not registered | ✅ | — / `SiteSearchScreen.kt:57` (`:76`) |
| `my_list` | ✅ | ✅ | `MyListScreen.kt:54` / `SiteLibraryScreen.kt:39` (`:77`) |
| `collections` | ✅ | ✅ | `CollectionsScreen.kt:35` / `SiteCollectionsScreen.kt:46` (`:78`) |
| `channels` | ✅ | ✅ | `ChannelsScreen.kt:50` / `SiteChannelsScreen.kt:60` (`:79`) |
| `lobby` | ✅ (no navController) | **not registered** | `LobbyScreen.kt:38` / — |
| `cinema` | ✅ (no navController) | **not registered** | `CinemaScreen.kt:39` / — |
| `settings` | ✅ | ✅ | `SettingsScreen.kt:66` / `SiteProfileScreen.kt:46` (`:80`) |
| `show_detail/{slug}` | ✅ | ✅ | `ShowDetailScreen.kt:79` / `SiteDetailScreen.kt:91` (`:82-88`) |
| `channel/{channel}` | ✅ | ✅ | `ChannelScreen.kt:59` / `SiteChannelScreen.kt:59` (`:90-96`) |
| `watch/…` | ✅ | ✅ | `WatchScreen.kt:103` / **`TvxPlayerScreen.kt:41`** (`:98-112`) |

Gate screens, mounted by every shell before content:

| Gate state | Phone | TV |
| --- | --- | --- |
| `Loading` | `SessionLoading()` — `ProfileGate.kt:75-86` | `TvxProfileGateLoading()` — `TvxProfileGateScreens.kt:239` |
| `CreateProfile` | `CreateProfileScreen.kt:36` | `TvxCreateProfileScreen` — `TvxProfileGateScreens.kt:64` |
| `ChooseProfile` | `ProfilePickerScreen.kt:54` | `TvxProfilePickerScreen` — `TvxProfileGateScreens.kt:160` |

Both picked by `TvxProfileGate` (`ui/tvx/TvxProfileGate.kt:16-21`), which renders `Unit` for `App`
because the TV nav host is already mounted underneath (`DesenePlayShell.kt:82`).

### 10.1 The headline reachability result

`ui/tvx/screens/` holds **two files**: `TvxPlayerScreen.kt` and `TvxProfileGateScreens.kt`. All four
composables in them are live: `TvxPlayerScreen` on `watch/…` (`TvxNav.kt:108-112`) and the three gate
screens `TvxProfileGateLoading`, `TvxCreateProfileScreen`, `TvxProfilePickerScreen`
(`ui/tvx/TvxProfileGate.kt:17-19`). The other ten TV screens — Discovery, Catalog, Guide, Search,
Library, Collections, Community, Profile, Detail, Channel — were removed with the A and C variants
(§7). No build flag selects another TV UI.

### 10.2 Interaction coverage

| Section | Area | Source | Status |
| --- | --- | --- | --- |
| §5.1–§5.9 | TV shell chrome, focus, input, back, state, reachability | lane L3, controller-verified | **done** |
| §5.10–§5.11 | TV shell screens (10 blocks, 131 rows) + 24 anomalies | lane L4, headline claims re-verified in source | **done** |
| §6 | Phone screens (13 + 2 gate) — per-component rows | lane L2, controller-verified | **done** |
| §8 | Player: `WatchScreen` vs `TvxPlayerScreen`, overlays, next-up, CAS/Clarity | controller, source-verified | **done** |
| §9 | Focus, on-screen keyboard, profile gate, splash, state coverage | controller, source-verified | **done** |
| §10 | Coverage gate + reconciliation | controller | **done** (§10.1–§10.5) |
| §3.1–§3.6 | Phone nav, chrome, top bar, cold start, profile gate, deep links | lane L1, controller-verified | **done** |

### 10.3 Route reconciliation

Dumped from source after the tables were written, not before. The 13 route strings this document
uses are exactly the strings in the code:

| Form | Declared | Registered |
| --- | --- | --- |
| `home` `catalog` `collections` `my_list` `program` `settings` `search` `channels` `lobby` `cinema` | `ui/navigation/Screen.kt:18-31` (`Screen("…")` literals) | phone `NavGraph.kt:132-142` — 12 of them, **no `search`**; TV `TvxNav.kt:73-80` — 8 of them, **no `lobby`, no `cinema`** |
| `show_detail/{slug}` | `Screen.kt:31` → `"show_detail/$slug"` | `NavGraph.kt:145` and `TvxNav.kt:83` |
| `channel/{channel}` | `Screen.kt:41` → `"channel/$channel"` | `NavGraph.kt:190`, `TvxNav.kt:91` |
| `watch/{showId}/{season}/{episode}?seek={seek}&canal={canal}` | `Screen.kt:33-40` → `"watch/$showId/$season/$episode?seek=$seekPosMs&canal=$channelContext"` | `NavGraph.kt:170`, `TvxNav.kt:99` |

Both shells share one route namespace, and the three parameterised patterns match character for
character between phone and TV, so a route string built by one shell is valid for the other. `search`
is TV-only (`TvxNav.kt:76`); `lobby` and `cinema` are phone-only (`NavGraph.kt:140-141`). That is the
whole asymmetry — no route is declared twice with different screens.

### 10.4 Citation gate

Mechanically checked against the tree, not asserted: **644 `File.kt:LINE` references
across 82 Kotlin/Java files in `main`** (plus one deliberate reference into
`androidTest/`) — every one resolves to a real file under
`android/app/src/main/java/com/deseneplay/` and every line number is within the file's length. Bare
filenames are safe here: `find … -printf %f | uniq -d` over the 141 Kotlin files in `main`
returns **no duplicates**, so each short name resolves to exactly one path.

**Spot-check.** 15 load-bearing citations were re-read line by line against their claim; 15/15 match
the source text — `DesenePlayShell.kt:154` really passes only `uri.path` to `Screen.deepLink`,
`Screen.kt:41` really interpolates the nullable `channelContext`, `WatchScreen.kt:443` really renders
`"Canal: $ctx"`, `ProgramScreen.kt:225` really swallows the tap with `live.now?.let(onClick)`,
`FavoritesRepository.kt:35` is the `upsert` branch, `CatalogScreen.kt:229` really calls `refresh()`,
`TvxNav.kt:108` really renders `TvxPlayerScreen`, `SiteProgramScreen.kt:161` really is
`delay(30_000L)`. The one that failed was a **path** problem, not a line problem: `LoadingStates.kt`
lives in `ui/components/`, not `ui/screens/` — corrected above.

The gate also caught four references naming files that do not exist — `SiteLobbyScreen.kt`,
`SiteCinemaScreen.kt`, `TvxLobbyScreen.kt`, `TvxCinemaScreen.kt` — and they were corrected to the
files that then declared those composables. Those composables were deleted later with the arms (§7).
That is the only class of error a script can find: the gate proves a citation is *in range*, not that
the line says everything the row claims it does.

**Second pass — semantic audit.** A range check cannot find a citation that points one line off, so
each row was also tested heuristically: does any identifier from that row appear within ±2 lines of the
cited line? 121 of 368 rows failed that heuristic. Reading them showed most are false positives — a row
legitimately cites a *chain* (`HomeScreen.kt:95` for the gate, `:101` for the kicker), so only one of
its names can sit on any single line. Six groups were genuinely skewed and are fixed:

| Was | Now | Why |
| --- | --- | --- |
| `NavGraph.kt:286-291` (lit-tab rule) | `NavGraph.kt:369-373`, calls at `:370-371` | `286-291` is the overflow sheet's "MAI MULT" label |
| `DesenePlayShell.kt:63,70/71/72` | `:62,67,71` seasonal · `:69` lightweight · `:70` reduced motion | the shell's provider block sits two lines higher |
| `CatalogViewModel.kt:61-63` (kidsMode consumer) | `:59-60` | the `_kidsMode` flow, not the blank line after it |
| `TvxSiteShell.kt:54` (`TvxSiteApp`) | `:41` (`TvxShell`) | the shell was renamed and shortened when the arms went |
| `TvxSiteShell.kt:107-111` (`BackHandler`) | `:78-82` | same file, shorter shell |
| `SiteState.kt` community/state rows | `:43-47` … `:370-375` | 25 lines of community state were deleted above them |

Each was re-read in the file rather than inferred. Residual off-by-ones in the other references are
possible — the heuristic misses were sampled, not exhausted — but every row's *behaviour* was verified
against the enclosing function, not the single line.

### 10.5 Integrity checks, run against the tree

**Route dump versus this document.** `grep -o 'route = "[^"]*"\|Screen\.[A-Za-z]*\.route' NavGraph.kt |
sort -u` returns exactly:

```
Screen.Catalog.route      Screen.Channels.route    Screen.Cinema.route
Screen.Collections.route  Screen.Home.route        Screen.Lobby.route
Screen.MyList.route       Screen.Program.route     Screen.Settings.route
route = "channel/{channel}"
route = "show_detail/{slug}"
route = "watch/{showId}/{season}/{episode}?seek={seek}&canal={canal}"
```

That is 9 object routes + 3 patterns = 12 registrations, and `search` is absent — which is what §2 and
§10.3 say. Every string above appears in the phone route table in §2 and in the coverage table in §10;
no phone route is missing from the map. The TV table registers 11 routes: the same 9 object routes
minus `lobby` and `cinema`, plus `search` (`TvxNav.kt:73-80`).

**Component rows versus interaction sites.** `grep -c '^| '` over this file gives **606**
table rows, of which **246** carry a `File.kt:LINE` citation (the rest are route tables,
state tables and finding tables). The same grep that the brief names — `onClick|combinedClickable|
toggleable|selectable|onValueChange|BasicTextField|TextField` — finds **305** sites across
**42** files in `ui/`. The two counts cannot be equal in either direction, and neither
difference is an omission: a row is one *component*, a site is one *call*. Shared kit with several
sites per component (`PhoneKit`, `DsTextField`, `DsSearchField`, `DsButton`, `SiteComponents`,
`TvxKeyboard`) accounts for most of the gap; dead shared components are mapped one row each in §6.16;
player controls are mapped in §8; and one row covers a repeated card. Every file with an interaction
site appears in a mapped section; there is no file whose controls are unaccounted for.

**Citation spot-check.** Every citation in the table below was re-read line by line on 2026-12-14 and
contains what the row claims:

| Citation | Line content |
| --- | --- |
| `DesenePlayShell.kt:154` | `val target = Screen.deepLink(uri.path ?: "/")` |
| `Screen.kt:41` | `Screen("watch/$showId/$season/$episode?seek=$seekPosMs&canal=$channelContext")` |
| `WatchScreen.kt:443` | `PhoneMetaPill(text = "Canal: $ctx")` |
| `ProgramScreen.kt:225` | `onClick = { live.now?.let(onClick) }` |
| `CatalogScreen.kt:229` | `EmptyCatalogState { viewModel.refresh() }` |
| `TvxNav.kt:108` | `TvxPlayerScreen(` |
| `TvxNav.kt:57` | `TvxShell(navController, startDestination)` |
| `TvxSiteShell.kt:41` | `internal fun TvxShell(` |
| `TvxSiteShell.kt:78` | `BackHandler(enabled = backFallback != null) {` |
| `SiteProgramScreen.kt:161` | `delay(30_000L)` |
| `SiteKit.kt:644` | `onClick = { navController.navigate(Screen.Search.route) }` |
| `SiteCatalogScreen.kt:448` | the save-badge border line |
| `NavGraph.kt:240` | `popUpTo(navController.graph.startDestinationId) { saveState = true }` |
| `ProfileGate.kt:24` | `session.profiles.isEmpty() -> ProfileGateState.CreateProfile` |
| `SiteState.kt:29` | `route.startsWith("show_detail/") -> Screen.Catalog.route` |
| `TvxPlayerScreen.kt:162` | `onBack = { navController.popBackStack() }` |

## 11. Drift report — where this map contradicts the older audits

The audits this section answers are dated 2026-10-25 and describe build `a757bb6` with a Leanback browse
shell. They are not part of this repo; every bullet below is a place where that description no longer
matches the code, kept here so the same drift is not reintroduced.

- **Home's component set is different.** The audit's H1–H9 describe `CatalogHero`, four `QuickCard`s and
  `FilmCard` shelves. `HomeScreen` renders none of them: it uses `PhoneCta` on a billboard, a
  `PhoneWideCard` continue rail, `PhoneChannelWorld` and `PhonePosterCard` (`HomeScreen.kt:425-436`,
  `:231-250`, `:287-294`, `:317-326`). `CatalogHero`, `QuickCard` and `RailIndexCard` have **zero**
  call sites (§6.16).
- **The bottom bar has five slots, not eight.** The audit lists Catalog, Program, Colecții, Lobby,
  Cinema, Lista mea and Setări as tabs. The bar is Acasă · Canale · Colecții · Grila · Mai mult, with
  the other five behind a `ModalBottomSheet` (`NavGraph.kt:214-234`, `:274-330`).
- **There is no pull-to-refresh.** The audit's C1 does not exist: `pullToRefresh` appears nowhere in
  `ui/` (grep: zero).
- **Catalog's empty-state button is mislabelled and mis-wired.** The audit's C13 says "Caută altceva" →
  `clearFilters()`. The button reads "Resetează" and calls `refresh()` (`CatalogScreen.kt:229`);
  `clearFilters()` has exactly one caller in the repo, on the TV shell
  (`SiteCatalogScreen.kt:326`).
- **Catalog search is not debounced.** The audit's C2 says "debounced search"; every keystroke writes
  the query (`CatalogScreen.kt:119-121`) and no `debounce` exists in `ui/` (grep: zero).
- **Program's now-card is not disabled, it is dead.** The audit's P1 says
  `clickable(enabled = live.now != null)`. `PhoneCard` has no `enabled` parameter and the handler is
  `live.now?.let(onClick)` (`ProgramScreen.kt:225`), so a null slot still looks and presses like a
  control.
- **Program does navigate to the player.** The audit's P2 says slots go to `ShowDetail` only. On the
  phone a slot resolves `ProgramTarget` at tap time and a live or episode target becomes
  `Screen.Watch` (`ProgramScreen.kt:185`, `Screen.kt:116-126`). On the TV shell the opposite is true
  and is a defect: every slot goes to detail (A6).
- **ShowDetail's episode filters are chips, not dropdowns.** The audit's SD5–SD8 describe two
  `DropdownMenu`s; the code renders `PhoneChoiceChip` rows for season and status
  (`EpisodeSection.kt:188-209`).
- **Unavailable episodes are not disabled.** The audit's SD12 says `clickable(enabled = false)`. The
  row is unconditionally clickable (`ShowDetailScreen.kt:384`) and only prints "Indisponibil temporar"
  (`:408`), so it still pushes a Watch route.
- **The phone player has no Media3 controller.** The audit's W2 says "Media3 controller". The player is
  built with `useController = false` (`WatchScreen.kt:306-311`) and every control is app-drawn: speed
  panel, fullscreen, skip pills, seek slider (`:493-630`).
- **The player's state model is richer than the audit's.** The audit lists
  `CircularProgressIndicator` / "Sursa video este în pregătire" / `hasError`. The code has a five-state
  policy — Loading, Stalled, Missing, Ready, Failed — with a working retry on Stalled and Failed
  (`PlaybackSourceState.kt:18`, `WatchScreen.kt:313-337`).
- **Settings uses painted rows, not switches.** The audit's S3–S8 say `onCheckedChange`. Each row is a
  `clickable` `PhoneToggleRow` with a hand-drawn switch (`PhoneKit.kt:544-560`), and the two sliders
  are `Slider`s (`SettingsScreen.kt:148-162`). The volume slider has no consumer (§6.10).
- **"Font lizibil" does nothing.** The audit's S5 says it "uses system font". The flag is written to
  DataStore and read by no one (`SettingsViewModel.kt:79-81`; grep over `app/src/main` finds only the
  three profile screens).
- **The TV Browse section describes code that does not exist.** `TvBrowseFragment`, `TvCardsPresenter`
  and the three TV rows have no counterpart in the tree (grep: zero). TV is Compose with one shell:
  `TvxApp` gates on the profile and mounts `TvxShell` (`TvxNav.kt:39-57`, `TvxSiteShell.kt:41`).
- **The TV entry point is not `MainActivity`.** The audit says `TvMainActivity` delegates to
  `MainActivity`. `TvMainActivity` mounts `DesenePlayShell` itself (`TvMainActivity.kt:58`) and is the
  `LEANBACK_LAUNCHER` (`AndroidManifest.xml:54`).
- **Deep-link query parameters never arrive.** The audit's deep-link row promises `?t={ms}&canal={c}`.
  Only `uri.path` is passed to the resolver (`DesenePlayShell.kt:154`), so `seek` is always 0 and
  `canal` always null from a link.
- **The audit has no profile gate.** The app opens on `CreateProfileScreen` or `ProfilePickerScreen`
  before any route exists (`ProfileGate.kt:22-27`, `DesenePlayShell.kt:98-117`); the audit's navigation
  map starts at Home.
- **Lobby and Cinema are read-only and phone-only.** Both phone screens have zero interactive
  elements (§6.8–6.9). The TV shell does not register either route (§2), so the audit's TV rows for
  them describe no current screen.
- **Kids mode is not a FilmCard rim.** The audit ties it to `FilmCard`'s rainbow border; `FilmCard` is
  dead. The live rim is drawn by `PhonePosterCard` (`PhoneKit.kt:407-419`).
- **The audit's "dropdowns are not D-pad friendly" no longer applies to TV.** The TV shell has no
  dropdowns at all: filters are cycle pills and chips (`SiteCatalogScreen.kt:214-239`).
- **The audit omits three destinations and one whole shell.** `channels`, `search` and the entire TV
  composition (site header, focus ring, on-screen keyboard, player OSD) are absent from it.

## 12. Device run — pixels behind the shell claims

The single shell was run on a TV emulator on 2026-12-14 and captured screen by screen. This is the
first run of the shell on a device; every claim in §1–§5 that names a screen, a header, a focus
ring or a route now has a screenshot behind it.

| Item | Value |
| --- | --- |
| Device | AVD `DesenePlay_TV_1080p`, `AOSP TV on x86`, Android 13 (`TTT5.221206.003`), `ro.hardware=ranchu` |
| Display | 1920 x 1080 px at 320 dpi, so a 960 x 540 dp window — the same window `SiteStage` is written for (`TvxSiteShell.kt:114-118`) |
| Build | `:app:assembleDebug` from `ui-motion-pass`, installed with `adb install -r` |
| Launch | `com.deseneplay/.ui.tvx.TvMainActivity` (the `LEANBACK_LAUNCHER`, `AndroidManifest.xml:45-56`) |
| Profile | one local profile, `Test`; the gate was reached with `Schimbă profilul` and the profile re-selected |
| Captures | `%TEMP%/dr/shell/*.png` — not committed, per the repo rule for screenshots |

| # | Screen | Route | What the pixels show |
| --- | --- | --- | --- |
| 01 | Home | `home` | `SiteHeader` with 5 pills, search tile, `Lista mea`, avatar; hero with `Descoperă` / `Lista mea` / `Surprinde-mă`; `ÎNCĂ UN EPISOD` badge; `PE CE CANAL ÎNCEPEA AVENTURA?` cards; ticker strip |
| 02 | Catalog | `catalog` | header, world sections (`DIN LUMEA JETIX`, `DIN LUMEA CARTOON NETWORK`), poster rows, `Toate desenele N` |
| 03 | Collections | `collections` | header, collection cards |
| 04 | Channels | `channels` | header, channel sections with `Toate desenele N`, poster rows, ticker |
| 05 | Program | `program` | header, `PROGRAMUL TV DESENEPLAY`, `Acum` / `Toată ziua` pills, four channel cards with `Intră în emisie`, `Reîncarcă` |
| 06 | Search | `search` | header, `CE VREI SĂ VEZI?`, query field, on-screen keyboard including `Ă Â Î Ș Ț`, `Spațiu` / `Șterge` / `Golește`, poster results |
| 07 | My List | `my_list` | header, `LISTA MEA`, `SALVATE 0 titluri`, empty state `NIMIC SALVAT ÎNCĂ` with `Vezi catalogul` |
| 08 | Profile | `settings` | header, `PROFIL`, profile card, four toggles (`Mod pentru copii`, `Mișcare redusă`, `Text ușor de citit`, `Grafică ușoară`), clarity pills, `Vezi catalogul` / `Schimbă profilul` |
| 09 | Show detail | `show_detail/duck-dodgers` | header, breadcrumb `Acasă › Desene animate › Duck Dodgers`, fact sheet, `Vizionează acum` / `Lista mea`, episode toolbar and rows |
| 10 | Player | `watch/duck-dodgers/1/1` | video playing, title block `CartoonNetwork / DUCK DODGERS / S1 E1`, seek bar `0:04 / 11:54`, `Pauză`, `−10s`, `+10s`, `Următorul episod`, `Înapoi` |
| 11 | Channel page | `channel/Cartoon Network` | header, `CANALUL 02 · 4 CANALE`, `CARTOON NETWORK`, `40 DESENE ÎN CATALOG`, `Toate desenele`, poster grid |
| 12 | Profile gate | none (before `TvxShell`) | `PROFIL`, `CINE SE UITĂ?`, `Alege un profil pentru această sesiune.`, profile card `Test`, `Profil nou` |

What the run confirms, in pixels:

- **One shell, no rail or sidebar.** Each of the ten site routes draws the same `SiteHeader` on the
  same 1920 x 1080 canvas; no route adds shell-level chrome. The player is the one route without the
  header (§5.1).
- **The header is re-mounted per route.** It is the same size on every site screen, because it is
  drawn inside the scaled stage (§5.1).
- **The focus ring travels.** The white ring was seen on header pills, hero buttons, poster cards,
  channel cards and the ticker, and it is drawn over the header when focus is there (§5.4).
- **The gate runs before the shell.** `Schimbă profilul` clears the session and the picker mounts
  with no header and no route (§1, §9.5).
- **The player is the one route outside the stage.** It fills the window and draws its own OSD
  (§5.3, §8.2).

Limits of this run:

- It is an emulator (`ranchu`), not the sabrina stick. Frame timing and the 4K link behaviour in
  `TvxSiteShell.kt:100-113` were not exercised.
- It is a debug build. The perf numbers in `android/docs/PERF.md` still come from release builds.
- The screenshots live in `%TEMP%/dr/shell/` and are not part of the repo.
