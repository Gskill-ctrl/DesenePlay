# Network profile — every request the app makes

Measured on the debug bridge device: **Chromecast (Google TV), Android 14 / SDK 34, 1920×1080**.

Method:

- `NetTraffic` (debug-only `okhttp3.EventListener`, `app/src/main/java/com/deseneplay/data/remote/NetworkTrafficMonitor.kt`)
  logs one line per call with status, bytes received and wall time. It is installed only when
  `BuildConfig.DEBUG` is true, and it covers page fetches **and** poster images, because Coil now
  shares the app's `OkHttpClient` (`DesenePlayApp.newImageLoader()`).
- Uncompressed sizes were measured with `curl --compressed` against the same URLs, so the
  "on the wire" and "after decode" numbers below are both real, not estimates.
- Re-measure with: `adb logcat -c && adb logcat -s NetTraffic` while driving the TV UI.

There is no telemetry, no crash-reporting SDK and no WebView in the app: the eight request types
below are the complete inventory.

---

## Inventory and grades

Grade scale — how much load the request puts on deseneplay.com per user:

| Grade | Meaning |
| --- | --- |
| **A** | Negligible, or strictly necessary (bytes ≈ value, tiny payload, long TTL) |
| **B** | Reasonable: some avoidable bytes but bounded and infrequent |
| **C** | Costly: payload is much larger than the data the screen needs, or fetched too often |
| **D** | Wasteful: >100 KB for a few hundred bytes of useful data, or fetched per interaction |
| **F** | Pathological: multi-megabyte origin render for a single screen |

| # | Request | Fired when | On the wire | Uncompressed | Frequency | Grade as found | Grade now |
| --- | --- | --- | --- | --- | --- | --- | --- |
| N1 | `GET /robots.txt` | before the first page fetch of each process | 1,163 B · 0.3–1.5 s | 3,326 B | ≤ 1/process/day (cached 24 h) | **A** | A |
| N2 | `GET /` (catalog bootstrap) | cold start, 24 h staleness, pull-to-refresh | 105,945 B (brotli) · 108,663 B (gzip before) · ~0.9 s | 591,857 B | was **every cold start**; now 1/24 h | **C** | **B** |
| N3 | `GET /program/` (TV guide) | Program screen | **291,552 B** (brotli) · was **907,480 B** (gzip) · 1.1 s (was 3.2 s) | **6,413,835 B** | was 15 min TTL → 30 min | **F** | **C** |
| N4 | `GET /lobby/` | Lobby screen | 104,414 B · 1.3 s | 554,173 B | 30 min → 60 min TTL | **D** | **C** |
| N5 | `GET /cinema/` | Cinema screen | 103,810 B · 1.0 s | 553,749 B | 30 min → 60 min TTL | **D** | **C** |
| N6 | `GET /desene/{slug}/sezon-{s}/episod-{n}/` | first play of an episode, or signed URL near expiry (6 h) | 106,044 B · 2.2 s | 561,025 B | per episode | **D** | **C** |
| N7 | `GET https://media.deseneplay.com/movies/…/{hash}.mp4?e=&s=` | playback (ExoPlayer) | range stream; one episode ≈ 23 min video | — | per play | **A** | A |
| N8 | `GET /assets/images/*.webp` | every poster/hero | 33 calls · **4,378,958 B** first launch (avg 132,695 B); later 304/disk-hit | — | per cold image cache | **C** | **B** |

Typical first-launch session (home → program → one episode, images included):
**≈ 5.6 MB before, ≈ 3.0 MB after**; a relaunch within 24 h is now **0 requests** (see N2).

---

## Why each request costs what it costs

### N2 — `GET /` · C → B

The home page embeds the whole catalog as JSON: 85 titles and **3,542 episodes**, 533 KB of the
591 KB page. All episodes ship with `"media_url": ""`, so ~90 % of the JSON is episode metadata
that the Home screen never reads (it needs 85 titles + poster paths).

Three client problems, all fixed:

1. **The 24 h TTL only applied within a process.** `getCatalog()` returned early only when the
   *in-memory* copy was fresh, so every cold start re-downloaded the page even though Room held a
   minutes-old copy. It now hydrates shows + episodes from Room and skips the network while fresh.
2. **Concurrent refreshes downloaded it twice or more** (Home pull-to-refresh + Catalog
   pull-to-refresh + a screen that collects the catalog). `refreshCatalog()` is now single-flight:
   callers share one in-flight download.
3. **gzip only.** OkHttp never asked for brotli; with `BrotliInterceptor` the page drops from
   108,663 B to 105,945 B (the payload is mostly JSON, so the gain is small here — it is large on N3).

Also fixed locally: the refresh used to `deleteAll()` shows, cascade-deleting every resolved
media URL, and re-inserted episodes with one `insertAll` per show (85 transactions, O(n²) lookup).
It now preserves signed URLs, maps once, and writes 3,542 rows in a single insert.

### N3 — `GET /program/` · F → C (worst offender)

The guide page renders **6.42 MB of JSON** for a screen that shows four channels and ~309 slots:

| Part | Size | Needed by the app? |
| --- | --- | --- |
| `extra.grid` | 6,115,159 B | yes — but only `start`, `end`, `title.id`, `title.title`, `title.slug` |
| `titles` (full catalog, embedded again) | 605,237 B | no |

Each slot repeats the *entire* title object (description + all its episodes): **19.8 KB per slot**
against the ~80 B of data the screen actually uses — 309 slots, only 46 distinct titles.

Client fixes:

- **brotli**: 907,480 B → **291,552 B** (−68 %) and 3.2 s → 1.1 s on the Chromecast.
- **TTL 15 → 30 min** once the "what's on now" state is derived from the device clock instead of
  the payload's frozen `now` field (the badge used to stop advancing as soon as the screen opened).

Remaining (server-side, see below): the payload is still ~290 KB compressed for ~40 KB of
useful data, and `Cache-Control: no-store` prevents any CDN help.

### N4 / N5 — `GET /lobby/`, `GET /cinema/` · D → C

Both pages are the catalog page plus a tiny `extra` object: 533,898 B (lobby) / 533,266 B
(cinema) of embedded catalog for two announcements (lobby) and an empty screenings list (cinema).
Client fix: TTL 30 → 60 min (these change rarely) plus brotli. The 100 KB-per-open floor remains
until the server exposes them as JSON.

### N6 — episode page · D → C

Used for one thing: the signed `media_url`, which exists **only** on the episode page (the catalog
always ships it empty). Cost per episode: 561 KB page for a ~300 B URL.

Bug found and fixed: `EpisodeRepository.refreshMediaUrl()` re-downloaded the *catalog page* to
re-sign an expiring URL. That could never work (no `media_url` in the catalog) and cost 591 KB
per expiry — after 6 h of playback the app failed instead of re-signing. It now re-reads the
episode page through `MediaUrlFetcher`, which also gained:

- the `RobotsPolicy` gate (it previously fetched without any conduct check),
- a 2 s minimum gap and no concurrent fetches,
- in-memory memoisation until 5 min before `?e=` expiry,
- the shared `OkHttpClient` (it used to create its own, a second connection pool),
- `response.use { }` so failed/partial responses close their sockets.

### N7 — media stream · A

ExoPlayer streams the signed MP4 over its own HTTP stack (not counted in `NetTraffic`). Verified
playing on the device: 23:48 episode, seekable player UI. Nothing to trim — this *is* the product.

### N8 — poster images · C → B

Cold launch of Home used to pull **33 full-size posters** (4.38 MB, avg 133 KB each) because every
shelf was a `Row(horizontalScroll)`, which composes all 8 cards eagerly. The shelves are now
`LazyRow`s, so only posters on screen compose: **17 calls / 2.48 MB** on the same down-the-page
pass (−43 %). Coil also shares the app's HTTP client (warm connections, same cookie jar) and
respects `Cache-Control: max-age=86400` from the origin, so a relaunch inside 24 h downloads
nothing (observed: 0 image calls, later 304s with 0 B).

A later measurement on the phone emulator (1080×2340, Android 14) showed the opposite of the note
above: **every** poster was fetched again on **every** cold start, although Coil's disk cache held
3 MB of them. Coil logged `Successful (NETWORK)` right after a warm run. Two client faults:

1. The origin sends `Cache-Control: max-age=86400, must-revalidate`, and Coil's default
   `respectCacheHeaders(true)` treats that as "check with the server first". Every start therefore
   re-downloaded 7 posters (~1.1 MB). Image URLs are content-hashed (immutable), so
   `DesenePlayApp` now sets `respectCacheHeaders(false)`; the same cold start now logs
   `Successful (DISK)` for all 7 and makes no image request at all.
2. The Home billboard called `published.shuffled()` without a seed, so each process picked a
   different hero and downloaded a new full-size poster each time. The order is now seeded by the
   calendar day (`heroSeed()`), so the hero comes from the disk cache and the billboard still turns
   on "Surprinde-mă".

Evidence tools (debug builds only): `adb logcat -s RealImageLoader` (cache source per image) and
`adb logcat -s ImageTrace` (target size, bitmap size, total time per image).

There is no smaller image variant to ask for: the catalog's `thumb` field points at the same
full-size file. `-w480` variants exist for some artwork (63 KB vs 84.5 KB) but are not exposed on
the home payload.

---

## What the server could do (recommended, in impact order)

1. **Stop embedding the full catalog in every page.** `/program/`, `/lobby/` and `/cinema/` each
   re-ship 533–605 KB of JSON the client already has. At 1,000 daily users that is ~0.5 GB/day of
   avoidable origin render + egress per page view.
2. **`/api/program.json`** returning `{ day_label, now, grid: { channel: [{start, end, titleId, slug}] } }`
   and no `titles`: 6.4 MB → ~30 KB (≈200× less), ~290 KB → ~5 KB compressed.
3. **Media URL endpoint**: `/api/media/{slug}/{season}/{episode}.json` with the signed URL and its
   expiry. 561 KB → ~300 B per episode (N6). Signing for 24 h instead of 6 h would also cut the
   re-sign requests for paused sessions.
4. **`/api/lobby.json`, `/api/cinema.json`** — a few hundred bytes instead of 554 KB.
5. **HTTP caching**: everything ships `Cache-Control: no-store, no-cache, must-revalidate` with
   `cf-cache-status: DYNAMIC`, so Cloudflare never helps even though the payload is identical for
   every anonymous visitor. `public, max-age=30, stale-while-revalidate=300` on the guide and
   `max-age=300` on the catalog would collapse origin load to one render per window; an `ETag` +
   `304` would make the 24 h revalidation free.
6. **Image width variants** (`-w240`, `-w360`; `-w480` already exists for some artwork) exposed via
   `thumb` and `srcset`: a 180 dp card needs 360 px, not the 1,280+ px file it fetches today.
7. **Anonymous session churn**: each response sets `XSRF-TOKEN`, `deseneplay_session` and
   `deseneplay_visitor` (~1.5 KB of headers) and creates server-side session state, even for a
   read-only request with no cookies. The client now keeps and replays its cookies for the life of
   the process, so repeat requests reuse one session; skipping session creation entirely for pages
   the app can request with a `?readonly=1` style flag would remove the write path altogether.
8. **Brotli/zstd for all clients**: the origin already serves `br`/`zstd`; any client that only
   offers gzip pays 3× on the guide. Publishing `Accept-Encoding` expectations in the API docs
   (or preferring zstd, which the app can opt into later) keeps that from being a silent tax.

---

## Client changes in this pass

| File | Change |
| --- | --- |
| `di/NetworkModule.kt` | one `OkHttpClient` (was two), `BrotliInterceptor`, `SiteCookieJar`, debug `NetworkTrafficMonitor`; `MediaUrlFetcher` now built from it |
| `data/remote/SiteCookieJar.kt` (new) | process-lifetime cookie store so repeat fetches reuse the server session |
| `data/remote/NetworkTrafficMonitor.kt` (new) | debug-only per-request log (`adb logcat -s NetTraffic`) |
| `data/remote/MediaUrlFetcher.kt` | robots gate, 2 s throttle + mutex, URL memoisation, shared client, `use {}` |
| `data/remote/HtmlBootstrapFetcher.kt` | check status before reading the body, `use {}` |
| `data/repository/CatalogRepository.kt` | Room-backed fresh start (no refetch), single-flight refresh, preserved media URLs, one bulk episode insert, O(n) mapping |
| `data/repository/EpisodeRepository.kt` | re-sign via the episode page instead of the catalog (drops a dead 591 KB fetch) |
| `data/repository/ProgramRepository.kt` | TTL 15 → 30 min |
| `data/repository/CommunityRepository.kt` | TTL 30 → 60 min |
| `data/local/dao/EpisodeDao.kt` | `getAll()`, `getAllWithMediaUrl()` |
| `ui/screens/ProgramScreen.kt` | "now/next" derived from the grid + device clock (ticking every 30 s) |
| `ui/screens/HomeScreen.kt` | shelves `Row(horizontalScroll)` → `LazyRow` |
| `DesenePlayApp.kt` | Coil uses the app's `OkHttpClient` (shared pool, cached images) |
| `app/build.gradle.kts` | `okhttp-brotli` + `org.brotli:dec` |

## Live sanity check (Chromecast, debug bridge)

After a fresh install (`pm clear`), the app was driven with `adb shell input keyevent`:

| Step | Requests observed | Result |
| --- | --- | --- |
| Cold launch | robots.txt 1,163 B + `/` 105,945 B | Home renders hero, rail, four shelves |
| Scroll home | 17 posters / 2,478,290 B | Shelves and cards render, focus moves correctly |
| Guide | robots.txt + `/program/` 291,552 B | “ACUM” cards show *început acum N min* from the device clock |
| Lobby | `/lobby/` 104,414 B | Announcements render |
| Cinema | `/cinema/` 103,810 B | Empty-state renders |
| Episode 1 & 2 | episode page 106,044 B / 103,395 B | Playback starts (23:48 duration, seek bar, OSD) |
| Warm relaunch | 0 page requests; posters revalidated `304`, 0 B | Home renders from Room immediately |

Evidenta: [home](live-qa/home.png) · [program](live-qa/program.png) · [watch](live-qa/watch.png).

## Not changed, and why

- **The 85-title catalog itself** — episode-level detail is only needed on ShowDetail/Watch, but
  splitting it needs a server endpoint; client-side slicing of a payload it already downloaded
  saves nothing.
- **Program schedule persistence in Room** — would remove the one 291 KB fetch per cold start of
  the Program screen. Worth doing if the guide becomes a launcher destination; today it is at most
  one fetch per 30 min per user and the extra schema change was not justified by this pass.
- **A media cache for ExoPlayer (`SimpleCache`)** — repeatedly watching one episode re-downloads
  it. That is bandwidth on `media.deseneplay.com`, not origin render, and it needs storage
  management; out of scope here.
