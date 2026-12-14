# DesenePlay Android — Full Interaction Audit

**Device:** Chromecast 4K (Amlogic, 1920×1080, dpad/touch, Android 13 TV)  
**Build:** a757bb6 + playback guard fix + app icon  
**App:** com.deseneplay (debug)  
**Date:** 2026-10-25

---

## Navigation Map

```
Home ─┬── FilmCard ───────► ShowDetail ─┬── "Vizionează acum" ──► Watch
      │                                 ├── EpisodeRow ─────────► Watch (S/E)
      │                                 ├── Favorite toggle ────► (local state)
      │                                 ├── Related show ───────► ShowDetail
      │
      ├── QuickCard "Biblioteca copilăriei" ──► Catalog
      ├── QuickCard "Program TV" ─────────────► Program
      ├── QuickCard "Mai păstrează…" ─────────► MyList
      ├── QuickCard "Continuă…" ──────────────► Watch (or MyList if empty)
      │
      ├── Channel shelf link ─────────────────► Channel(channel)
      │
      ├── Bottom nav: Catalog ────────────────► Catalog
      ├── Bottom nav: Program ────────────────► Program
      ├── Bottom nav: Colecții ───────────────► Collections
      ├── Bottom nav: Lobby ─────────────────► Lobby
      ├── Bottom nav: Cinema ─────────────────► Cinema
      ├── Bottom nav: Lista mea ─────────────► MyList
      ├── Bottom nav: Setări ─────────────────► Settings
      │
      └── Deep link /desene/{slug}/ ────────► ShowDetail(slug)
             /desene/{slug}/sezon-{n}/episod-{m}/?t={ms}&canal={c} ─► Watch
```

**Secondary screens** (hide bottom nav + top bar): `ShowDetail`, `Watch`, `Channel`  
**Primary screens** (show bottom nav): Home, Catalog, Program, Collections, Lobby, Cinema, MyList, Settings

---

## Screen-by-Screen Interaction Catalog

### 1. Home (`home`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| H1 | CatalogHero "Vizionează" button | `onClick` | → `ShowDetail(featured.slug)` |
| H2 | CatalogHero poster area | `clickable` | → `ShowDetail(featured.slug)` |
| H3 | Discovery rail card (3x) | `onClick` | → `ShowDetail(show.slug)` |
| H4 | QuickCard "Biblioteca copilăriei" | `onClick` | → `Catalog` |
| H5 | QuickCard "Program TV" | `onClick` | → `Program` |
| H6 | QuickCard "Mai păstrează un episod" | `onClick` | → `MyList` |
| H7 | QuickCard "Continuă de unde ai rămas" | `onClick` | → `Watch(showId, season, episode)` if episodes exist; else → `MyList` |
| H8 | Per-channel shelf link ("Toate desenele") | `onClick` | → `Channel(channel.name)` |
| H9 | FilmCard in shelf (≤8 per channel) | `onClick` | → `ShowDetail(show.slug)` |
| H10 | Bottom nav tab (tap) | `clickable` | Navigate to tab; re-tap pops back stack |

**Known issues:** None on phone. On TV (dpad), animated visibility stagger (`delay(index*110ms)`) may cause focus issues but no crash risk.

---

### 2. Catalog (`catalog`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| C1 | Pull-to-refresh (swipe down) | `onRefresh = viewModel::refresh` | Re-fetches catalog from remote |
| C2 | Search text field | `onValueChange` | Debounced search in ViewModel |
| C3 | Channel dropdown pill | `clickable → expanded` | Shows channel list menu |
| C4 | Channel menu item | `onClick` | Sets channel filter, dismisses menu |
| C5 | Genre dropdown pill | `clickable → expanded` | Shows genre list menu |
| C6 | Genre menu item | `onClick` | Sets genre filter |
| C7 | Age rating dropdown pill | `clickable → expanded` | Shows age rating menu |
| C8 | Age rating menu item | `onClick` | Sets age rating filter |
| C9 | Sort dropdown pill | `clickable → expanded` | Shows sort options |
| C10 | Sort menu item | `onClick` | Sets sort order |
| C11 | Channel filter chip | `onClick` | Toggle channel selection (clears if already selected) |
| C12 | FilmCard in grid | `onClick` | → `ShowDetail(show.slug)` |
| C13 | Empty state "Caută altceva" button | `onClick` | `viewModel.clearFilters()` |

**TV concern:** Dropdown menus (`DropdownPill`) use touch `clickable`. On dpad focus, these need explicit focus handling. No dpad handler exists — **potential accessibility gap**.

---

### 3. Program (`program`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| P1 | Now card (live show) | `clickable(enabled = live.now != null)` | → `ShowDetail(slot.showSlug)` |
| P2 | Schedule slot row | `clickable` | → `ShowDetail(slot.showSlug)` |

**No navigation to Watch** from Program — only to ShowDetail. User must navigate from ShowDetail to start playback.

---

### 4. Channel (`channel/{channel}`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| Ch1 | Back arrow (top bar) | `onClick = onBack` | `navController.popBackStack()` |
| Ch2 | FilmCard in channel grid (4-col) | `onClick` | → `ShowDetail(show.slug)` |

---

### 5. Show Detail (`show_detail/{slug}`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| SD1 | Back arrow (top bar) | `onClick = onBack` | `navController.popBackStack()` |
| SD2 | "Vizionează acum" button | `onClick` (enabled when first episode exists) | → `Watch(s.id, firstEp.season, firstEp.number)` |
| SD3 | "Adaugă în listă" / "În lista mea" toggle | `onClick = onToggleFavorite` | Toggles favorite in ViewModel |
| SD4 | "Citește tot" / "Vezi mai puțin" | `onClick` | Toggles description expand/collapse |
| SD5 | Season filter dropdown | `onClick → expanded` | Shows season options |
| SD6 | Season option | `onClick = onSelect` | Filters episode list |
| SD7 | Status filter dropdown | `onClick → expanded` | Shows All/Unseen/Watched |
| SD8 | Status option | `onClick = onSelect` | Filters episode list |
| SD9 | Episode search field | `onValueChange` | Live-search episode names |
| SD10 | Search clear button | `onClick` | Clears search query |
| SD11 | EpisodeRow (playable) | `clickable(enabled = available && mediaUrl.isNotBlank)` | → `Watch(s.id, ep.season, ep.number)` |
| SD12 | EpisodeRow (unavailable) | `clickable(enabled = false)` | Disabled — no navigation |
| SD13 | Related show card | `onClick` | → `ShowDetail(relatedShow.slug)` |

**Fix applied:** EpisodeRow now blocks navigation for `available=false` or blank `mediaUrl` episodes. Previously these navigated to Watch and showed the "Sursa video este în pregătire" error state.

---

### 6. Watch (`watch/{showId}/{season}/{episode}?seek={t}&canal={canal}`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| W1 | Back button | `onClick = navController.popBackStack()` | Returns to previous screen |
| W2 | Video surface (PlayerView) | Media3 controller | Play/pause, seek, volume, speed |
| W3 | "Următorul episod" button | `onClick` | Pops back stack, navigates to next episode in same show |
| W4 | Auto-advance on playback end | `onPlaybackStateChanged STATE_ENDED` | Auto-navigates to next episode |
| W5 | Error retry button | `onClick` | `hasError=false`, `refreshMediaUrl()`, `player.prepare()` |
| W6 | Player error (silent retry) | `onPlayerError` (count < 1) | `refreshMediaUrl()`, `player.prepare()` |

**State flow:**
- `mediaUrl == null` → CircularProgressIndicator
- `mediaUrl.isNullOrBlank()` → "Sursa video este în pregătire" (only for truly unavailable episodes now blocked upstream)
- `!mediaUrl.isNullOrBlank() && !hasError` → ExoPlayer

**Guard applied in `EpisodeRepository.getMediaUrl`:**
- Throws `EpisodeNotAvailableException` when `episode.available == false` or `mediaUrl.isBlank()`
- This prevents navigation from reaching Watch for unpublished episodes

---

### 7. Collections (`collections`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| Col1 | Collection shelf item (FilmCard) | `onClick` | → `ShowDetail(show.slug)` |

Collections are client-generated groupings (decade, age, duration). No network call from this screen.

---

### 8. Lobby (`lobby`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| L1 | None interactive | — | Read-only: presence counters + announcements |

Lobby is a read-only community hub. No navigation targets.

---

### 9. Cinema (`cinema`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| Cin1 | Hall cards (decorative) | — | No click handler — informational only |
| Cin2 | Screening card | — | No click handler in current impl |

Cinema shows watch-party info. Site returns empty screenings today. No actionable navigation.

---

### 10. My List (`my_list`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| ML1 | Continue Watching row | `onClick = onPlay` | → `Watch(episode.showId, episode.season, episode.number)` |
| ML2 | Favorite card (body) | `onClick = onPlay` | → `ShowDetail(show.slug)` |
| ML3 | Favorite card × button | `onClick = onRemove` | `viewModel.toggleFavorite(show.id)` |
| ML4 | Empty state "Explorează catalogul" | `onClick` | → `Catalog` |

---

### 11. Settings (`settings`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| S1 | Seasonal theme dropdown | `clickable → expanded` | Shows 5 theme options (Default, Spring, Summer, Autumn, Winter) |
| S2 | Theme menu item | `onClick` | `viewModel.setSeasonalTheme(name)` — persists to DataStore |
| S3 | "Mod copii" switch | `onCheckedChange` | `viewModel.setKidsMode(value)` — filters catalog for ages 3+/6+ |
| S4 | "Mișcare redusă" switch | `onCheckedChange` | `viewModel.setReducedMotion(value)` — disables animations |
| S5 | "Font lizibil" switch | `onCheckedChange` | `viewModel.setReadableFont(value)` — uses system font |
| S6 | Volume slider | `onValueChange` | `viewModel.setPlayerVolume(value)` — stored 0..1 |
| S7 | Playback speed slider | `onValueChange` | `viewModel.setPlayerSpeed(value)` — stored 0.5..2.0 |
| S8 | "Control parental" switch | `onCheckedChange` | `viewModel.setParentalEnabled(value)` |

**Kids mode behavior:** When enabled, `HomeScreen` and `CatalogScreen` pass `kidsMode=true` to `FilmCard`, which renders a rainbow border. The catalog ViewModel's `filterByKidsMode` is called to restrict to ages 3+ and 6+.

---

### 12. TV Browse (`TvBrowseFragment`)

| # | Element | Interaction | Result |
|---|---------|------------|--------|
| TV1 | "Toate desenele" row → show card | `TvCardsPresenter.onShowClick` | → `Watch(show.id, firstEp.season, firstEp.number)` *(fixed)* |
| TV2 | "Canale" row → channel tile | `TvChannelPresenter.onChannelClick` | Loads channel's shows into "Toate desenele" row |
| TV3 | "Favoritate" row → show card | `TvCardsPresenter.onShowClick` | → `Watch(show.id, firstEp.season, firstEp.number)` *(fixed)* |

**Fix applied:** `onShowClick` was a `TODO` that did nothing. Now launches an Intent to `watch/{showId}/{season}/{episode}`.

---

## Known Issues & Gaps

### Critical (Playback)
- ✅ **Fixed:** Unavailable episodes could navigate to Watch screen showing error. Now blocked at source (EpisodeRow disabled + EpisodeRepository throws `EpisodeNotAvailableException`).

### TV / Chromecast Specific
- ⚠️ **Dropdown menus** (Catalog filters, ShowDetail episode filters, Settings theme picker) use `clickable` — not dpad-friendly. Focus will land on them but Enter key may not trigger them without additional `focusable` handling.
- ⚠️ **TV Browse `onShowClick`** was a TODO (no-op). Fixed in this session.
- ⚠️ **TV Browse fragment** is registered in manifest but `TvMainActivity` delegates to `MainActivity` — the Leanback browse shell is not the default entry point on this device. Users will hit the Compose `MainActivity` instead.
- ⚠️ **Settings sliders** (volume, speed) are touch-focused. Dpad step control is not implemented.

### Data / Network
- ⚠️ **Program screen** shows stale data indicator (`isStale`) but no manual refresh button.
- ⚠️ **Cinema** returns empty screenings — no data bug, expected per site.
- ⚠️ **Lobby** is read-only — community features live on the website.

### UI Polish
- ⚠️ **Catalog search** commits on every keystroke (no explicit search button). Functional but may trigger unnecessary filtering.
- ⚠️ **Home animated visibility** uses `delay()` for stagger — on slow devices this may feel sluggish.

---

## Build & Test Evidence

```
./gradlew assembleDebug --no-daemon     → BUILD SUCCESSFUL
./gradlew testDebugUnitTest --no-daemon → BUILD SUCCESSFUL (47 tests)
adb install                              → Success (Chromecast 4K)
adb shell dumpsys window                 → com.deseneplay/.ui.MainActivity running
```

---

## Icons

Generated from `https://deseneplay.com/assets/favicon.svg` (golden amber `#e7c77b` + dark character `#0b1019`):
- `res/drawable/ic_launcher_foreground.xml` — vector adaptive icon foreground
- `res/drawable/ic_launcher_48.xml` — 48dp legacy icon
- `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` — raster fallbacks
- `res/mipmap-anydpi-v26/ic_launcher.xml` — adaptive icon referencing vector
