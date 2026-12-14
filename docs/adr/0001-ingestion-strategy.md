# Ingestion strategy: HTML-parsed bootstrap JSON via `RemoteDataSource`

## Status
accepted

## Decision

The app ingests catalog and episode data by fetching a DesenePlay.com page HTML, extracting the embedded `<script type="application/json" id="deseneplay-bootstrap">` blob, and parsing it into domain models. A `RemoteDataSource` interface hides this concretely so that when a real API is built or made available, only the implementation swaps — not the domain or UI.

Catalog data is cached in Room for 24 hours. Episode `media_url` values (signed, time-limited MP4 URLs) are cached for ~5 h 55 min and re-fetched 5 minutes before expiry. On a playback error the app silently re-fetches the episode page once before surfacing a user-facing error screen.

## Context

DesenePlay.com has no public API. Every page embeds the full catalog (~560 KB) as JSON. The site uses SSR + a client-side router; the HTML is the contract. Reverse-engineering an undocumented endpoint would be fragile and potentially break on the next deploy. Parsing the published HTML is the only stable path and is the pattern the site itself already follows.

`e` (expiry) = server render-time + 6 hours, shared across all episodes on a single page. `s` (signature) = per-episode HMAC over `(path, e)`. There is no dedicated refresh endpoint — every tested alternative (`?format=json`, `/api/*`, alternate subdomains) returned 404 or a full HTML re-render. Range requests are supported on the CDN so seeking does not require downloading the full ~430 MB episode.

## Considered options

- **Reverse-engineer a hidden API**: rejected — no evidence of a stable contract; breaking changes would be silent and costly.
- **Scrape the video pages directly**: rejected — each episode page is 584 KB HTML serving 85 episode URLs; parsing the bootstrap JSON from the show detail page is cheaper and gives us everything the video page gives us.
- **Hard-code the catalog**: rejected — the catalog grows; a hard-coded copy would stale immediately and would need a release to update.

## Consequences

- The ingestion layer is the single most fragile part of the build. If the site changes its HTML structure or the bootstrap key, parsing breaks. Mitigated by: a committed integration test fixture, explicit versioning of the parser, and the `RemoteDataSource` seam that lets us swap the fetcher without touching anything else.
- No offline video playback. Partial offline works (catalog + my list).
- Signed URL expiry is a runtime dependency, not a one-time fetch. The app must re-fetch before each play unless the cache is still valid.
- The `RemoteDataSource` seam means a future real API can be dropped in with zero domain/UI changes.

## Amendment 2026-10-24: conduct gate (`RobotsPolicy`)

Every fetch through `HtmlBootstrapFetcher` now passes `RobotsPolicy.ensureAllowed()`:

- robots.txt + `Content-Signal` are re-read at most once per 24 h per process.
- Standard bot semantics: 404/410 → allowed (no rules); unreachable/401/403/5xx → fail closed until the next 24 h window.
- A root `Disallow: /` for our UA token, or a Content-Signal that withdraws `search`/reference use, blocks fetching entirely (`FetchException`).
- The request carries an honest UA identifying the community app and linking attribution to deseneplay.com.
- Catalog fetches are spaced at least 5 s apart (suspend-based throttle) so UI churn cannot hammer the site.

Rationale: the site publishes `Content-Signal: search=yes, ai-train=no, use=reference`. This app's use — in-app browsing of the published catalog with visible attribution (see Settings → About) — sits inside `use=reference`. The gate exists so that if the published signals ever change, the app stops fetching automatically rather than continuing in breach.
