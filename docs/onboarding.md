# DesenePlay Android — Codebase Onboarding Report

## Repository Overview

| Property | Value |
|----------|-------|
| Root | `D:\DesenePlay\android` |
| Module | `app` (single-module, no multi-project) |
| SDK | compileSdk 34 / minSdk 24 / targetSdk 34 |
| Stack | Kotlin + Jetpack Compose + Media3 + Room + Hilt + OkHttp |
| Architecture | `ui → domain → data → di` (4-layer, Hilt-wired) |
| Entry points | `MainActivity` (phone), `TvMainActivity` (TV Leanback) |
| Build | Gradle 8.5, AGP 8.2.2, KSP, R8 full mode release |
| Git baseline | `a757bb6` (wireframes), `1424a72` (app port) |

---

## Wireframe-to-UI Gap Analysis

### Web Screens (1440px) vs Current Phone UI

| Wireframe Screen | App Screen | Gap Severity | Notes |
|-----------------|------------|--------------|-------|
| `web-home` | `HomeScreen` | **HIGH** | Wireframe has editorial hero + 4 entry cards + per-channel shelf. Current is basic grid. Missing: "Ce redescoperim azi?" rail, channel-specific color accents, floating chat pill. |
| `web-browse` | `CatalogScreen` | **MEDIUM** | Wireframe: 5-field filter bar + channel chips + 7-col poster grid. Current: basic search + list. Missing: filter bar, channel chips, poster grid layout. |
| `web-series` | `ShowDetailScreen` | **MEDIUM** | Wireframe: poster + metadata hero + progress + episode browser + fact sheet. Current: functional but layout differs. Needs: metadata chips, fact sheet rail, episode search toolbar. |
| `web-channel` | `ChannelScreen` | **LOW** | Wireframe: "now" card + 4-up title grid. Current: exists but needs "now" card with live badge. |
| `web-program` | None | **HIGH** | No Program TV screen in app. Wireframe: 4-channel now cards + day grid. **MISSING FEATURE** |
| `web-colectii` | `CollectionsScreen` | **LOW** | Layout matches. Minor: wide tile cards with art on right. |
| `web-lista-mea` | `MyListScreen` | **LOW** | Empty state illustration needed. Current uses placeholder. |
| `web-lobby` | None | **HIGH** | Community hub missing. Wireframe: welcome banner + presence + 6 destinations. |
| `web-cinema` | None | **MEDIUM** | Watch party missing. Wireframe: cinematic banner + 2 halls + screenings list. |

### TV Screens (1920×1080) vs Current TV UI

| Wireframe Screen | App Screen | Gap Severity | Notes |
|-----------------|------------|--------------|-------|
| `tv-home` | `TvMainActivity` + `TvBrowseFragment` | **HIGH** | Wireframe: rail nav + billboard + shelves. Current: basic BrowseFragment. Missing: navigation rail, billboard hero, shelf rails. |
| `tv-home-focus` | Same | **MEDIUM** | Focus state spec (3px ring, scale 1.05, info panel). Needs focus ring composable. |
| `tv-browse` | Same | **HIGH** | 5×2 poster grid, chip filters, page indicator. Current: basic list. |
| `tv-series` | N/A (no TV detail) | **HIGH** | **MISSING SCREEN**. Need TV variant of ShowDetail with horizontal episode rail. |
| `tv-episodes` | N/A | **HIGH** | **MISSING SCREEN**. Season tabs + vertical episode list + detail panel. |
| `tv-program` | N/A | **HIGH** | **MISSING SCREEN**. Channel tab + horizontal timeline. |
| `tv-search` | N/A | **HIGH** | **MISSING SCREEN**. Voice-first + 6×4 keyboard + live results. |
| `tv-player` | `WatchScreen` (phone) | **MEDIUM** | TV-only OSD (auto-hide 4s, thumb-friendly timeline). Phone player exists but needs TV OSD variant. |
| `tv-cinema` | N/A | **MEDIUM** | **MISSING SCREEN**. Watch party for TV. |
| `tv-system` | N/A | **INFO** | Spec sheet (safe area 96/54, rail 120, type scale). Reference for all TV screens. |

---

## Reading Path (Ordered)

1. **`app/src/main/java/com/deseneplay/domain/models/`** — Pure Kotlin models (Show, Episode, Channel)
2. **`app/src/main/java/com/deseneplay/data/remote/RobotsPolicy.kt`** — Conduct gate (new)
3. **`app/src/main/java/com/deseneplay/data/remote/HtmlBootstrapFetcher.kt`** — Catalog ingestion
4. **`app/src/main/java/com/deseneplay/data/local/`** — Room entities, DAOs, converters
5. **`app/src/main/java/com/deseneplay/data/repository/`** — Repository pattern + cache
6. **`app/src/main/java/com/deseneplay/ui/theme/`** — Design tokens (Color, Typography)
7. **`app/src/main/java/com/deseneplay/ui/components/`** — Reusable composables
8. **`app/src/main/java/com/deseneplay/ui/screens/`** — Screen implementations
9. **`app/src/main/java/com/deseneplay/ui/tv/`** — TV-specific components
10. **`app/src/main/java/com/deseneplay/ui/navigation/`** — Navigation graph

---

## Domain Glossary

| Term | Meaning |
|------|---------|
| **Show** | Serialized cartoon series (title, year, channel, episodes, slug) |
| **Episode** | Single installment (season, number, mediaUrl, completed flag) |
| **Signed URL** | Time-limited MP4 from `media.deseneplay.com` (`?e={expires}&s={signature}`) |
| **Bootstrap JSON** | `<script id="deseneplay-bootstrap">` blob with full catalog data |
| **RemoteDataSource** | Ingestion seam — allows swapping HTML parser for future API |
| **RobotsPolicy** | Conduct gate: validates robots.txt + Content-Signal before fetch |
| **My List** | Local Room copy of saved shows (distinct from site favorites) |
| **Watch History** | Position + completion tracking in Room |

---

## Risk Map

| Risk | Severity | Mitigation |
|------|----------|------------|
| 7 pre-existing test failures | Low | Documented; not blocking |
| Wireframe screens not yet implemented | Medium | New work required (Program TV, Lobby, Cinema, TV detail) |
| TV focus management complex | Medium | Use Leanback's built-in focus model |
| Signed URL expiry at runtime | Low | Already handled (refresh 5min before expiry) |
| Missing fonts on some devices | Low | bundled in assets/ |

---

## First-Task Runway

**Priority 1**: Implement missing Program TV screen (mobile)
- Matches `web-program` wireframe
- Uses existing CatalogRepository
- Adds tabbed channel + timeline UI

**Priority 2**: Enhance HomeScreen to match wireframe
- Add editorial hero
- Add per-channel shelves with color accents
- Add "Ce redescoperim azi?" rail

**Priority 3**: Fix 7 unit test failures
- BootstrapParserTest: fix resource loading (relative path issue)
- EpisodeRepositoryTest: fix StateFlow collection in mocks

---

## Verification Commands

```bash
# Compile
ANDROID_HOME=/c/Users/George/AppData/Local/Android/Sdk ./gradlew compileDebugKotlin

# Tests
ANDROID_HOME=/c/Users/George/AppData/Local/Android/Sdk ./gradlew testDebugUnitTest

# APK
ANDROID_HOME=/c/Users/George/AppData/Local/Android/Sdk ./gradlew assembleDebug
```

---

## Not Evidence Yet

- Wireframe implementations (not done)
- TV screen implementations (not done)
- Visual QA of implemented screens (not done)
- CI pass with all tests green (blocked by pre-existing failures)
