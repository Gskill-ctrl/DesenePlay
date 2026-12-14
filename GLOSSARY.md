# DesenePlay Android — Glossary

## Catalog terms

**Show**:
A serialized cartoon series (e.g. "Timon & Pumbaa", "Ben 10 Echipa extraterestra") listed in the DesenePlay catalog. Each show has a title, year, channel, age rating, description, cover image, slug, and a list of episodes.
_Avoid_: series, cartoon, title, program

**Episode**:
A single installment of a show, with a season number, episode number, name, and a signed `media_url` pointing to its MP4 stream. Episodes may carry multi-feature titles joined by " / ".
_Avoid_: segment, clip, video file

**Channel**:
A Romanian children's TV broadcaster that originally aired the shows — Jetix, Cartoon Network, Minimax, or Boomerang. The app surfaces channels as catalog filters and as the `channel` field on each show.
_Avoid_: network, station, broadcaster

**Age rating**:
The site's maturity filter: `3+`, `6+`, `9+`, or `12+`. Applied per show; drives the "kids mode" gate in the app.
_Avoid_: content rating, maturity label, rating badge

**Slug**:
The URL-safe identifier derived from the show's Romanian title (e.g. `timon-pumbaa`, `ben-10-echipa-extraterestra`). Used as the primary route parameter and join key between show and episode.
_Avoid_: id, code, key, permalink

## Player terms

**Signed URL**:
A time-limited, HMAC-signed MP4 URL (`?e={expires}&s={signature}`) served from `media.deseneplay.com`. `e` is set at render time and shared across episodes on a single page; `s` is unique per episode.
_Avoid_: token, link, stream URL

**Watch history**:
A local Room table tracking which episodes the user has watched (`completed` flag), their current playback position (`position_ms`), and last-played timestamp. Drives "continue watching" and progress bars.
_Avoid_: watchlist, history, progress log

**My List**:
User-saved shows, persisted locally in Room. Distinct from the site's server-side "favorite" flag — the app owns its own copy.
_Avoid_: favorites, bookmarks, saved shows

## App terms

**Bootstrap JSON**:
The large embedded `<script type="application/json" id="deseneplay-bootstrap">` blob present in every DesenePlay.com page. Contains the full catalog (all 85 shows with full episode lists) in a single parseable JSON structure.
_Avoid_: data blob, payload, catalog JSON

**RemoteDataSource**:
The interface that abstracts catalog ingestion. The concrete `HtmlBootstrapFetcher` implements it by parsing the bootstrap JSON from HTML. A future real API would swap in a second implementation without touching domain or UI code.
_Avoid_: data source, API client, repository interface

## Source fidelity rule

**Ingested text is reproduced exactly.** Show titles, Episode names, descriptions
and studio credits are shown as the Bootstrap JSON supplies them, including
missing Romanian diacritics ("Phineas si Ferb", "Dincolo de hotarul gradinii")
and unedited machine translation. The app does not correct upstream spelling,
add diacritics, or rewrite synopses.

This is a deliberate decision (2026-12-13 design-audit split, ticket 09), a
consequence of the ingestion model in `docs/adr/`: the catalog is a faithful
rendering of the source page, so an app-side "correction" would hide a real data
problem and drift from the site. Fix the upstream page, not the app.

**App-authored text is not covered by that rule** and must be correct Romanian:
singular and plural agreement (see `seasonCountLabel`, `showCountLabel`,
`worldCountLabel`), the "ș" and "ț" comma-below forms, and the ellipsis
character. Ticket 09 closes the diacritics finding as a non-fix for ingested
text only.
