# TV shell — the shipped 10-foot UI

> **2026-12-14 — variants removed.** The A (rail) and C (broadcast) variants, the
> `-PuiVariant` build flag and the TV `lobby`/`cinema` routes are no longer in the tree. One TV
> shell ships. The A/B comparison that this file used to record is history; the code below is what
> runs today, and `android/docs/ui-map/UI_MAP.md` is the full map.
>
> **2026-11-26 cleanup:** the `verification/ab/` captures linked by older revisions of this file
> were removed from the working tree. Restore them with
> `git checkout pre-cleanup-2026-11-26 -- verification`.

- **Device reference:** Android TV AVD `Television_4K`, 3840×2160 px at 640 dpi (960×540 dp)
- **Build flag:** none. There is no variant switch, at build time or at runtime.
- **Method:** source reading for every claim below; no capture was retaken after the removal.

## What ships

`TvxApp` (`ui/tvx/TvxNav.kt:39`) runs the profile gate (`:53-56`), then mounts `TvxShell`
(`:57`, `ui/tvx/TvxSiteShell.kt:41`). `TvxShell` mounts one `NavHost` over
`tvxRoutes(navController)` (`TvxNav.kt:72`), with all four transitions set to `None`
(`TvxSiteShell.kt:62-65`) and one `BackHandler` driven by `SiteBackPolicy.fallbackFor(route)`
(`TvxSiteShell.kt:47`, `:78-82`).

| Part | Today | Cite |
| --- | --- | --- |
| Canvas | every route draws at a fixed 1920×1080 dp design canvas, scaled to the window and never above 1:1 | `TvxSiteShell.kt:114-118`, `:126-151` |
| Chrome | `SiteHeader` is re-mounted inside every route; there is no rail, sidebar, top bar or ticker | `SiteKit.kt:580`, §5.1 of the map |
| Navigation | five header tabs plus search, my_list and settings tiles; `navigateSiteRoute` pops to Home and keeps a single copy | `SiteKit.kt:622-628`, `:735-740` |
| Focus | one travelling amber ring for the whole screen, hosted above the stage and released when a focused node is disposed | `SiteFocusFlow.kt`, `SiteKit.kt:302-304` |
| Type | sentence-case Nunito for labels (`TvxKicker`); mono only for broadcast data such as EPG times | `TvxComponents.kt:44`, map §5.2 |
| Filters | cycle pills and channel chips; no dropdowns anywhere on TV | `SiteCatalogScreen.kt:214-239` |
| Text entry | app-drawn keyboards only: the site search grid and the gate's `TvxOnScreenKeyboard`; no system IME | map §9.2 |
| Back | shell policy; channel and player opt out because they own their fallback | `TvxSiteShell.kt:47`, map §5.6 |

## Design decisions kept from the pass

- One accent language: amber focus plus amber call to action. The previous second accent (violet
  focus ring beside an amber CTA) is gone with the rail.
- Flat background. The three radial orbs of the earlier skin are not mounted.
- Navigation is readable before it is focused: the header labels every tab and tile.
- Broadcast data keeps the mono face; prose stays in Nunito.

## Removed in the cleanup

| Removed | Was |
| --- | --- |
| `-PuiVariant` / `BuildConfig.UI_VARIANT` | build-time selection of `"A"`, `"B"` or `"C"` |
| `TvxVariant` + `@Volatile override` | test hook that pinned a variant |
| `LegacyTvxApp` + `TvxRail` | 76 dp icon-only rail |
| `TvxBroadcastApp` + `TvxBroadcastShell.kt` | sidebar, top bar and ticker |
| Ten files under `ui/tvx/screens/` | Discovery, Catalog, Guide, Search, Library, Collections, Community, Profile, Detail, Channel |
| `SiteLobbyScreen` / `SiteCinemaScreen` | TV lobby and cinema; both routes are now phone-only |

`ui/tvx/screens/` now holds `TvxPlayerScreen.kt` and `TvxProfileGateScreens.kt`. The full inventory
and the per-screen interaction tables are in `android/docs/ui-map/UI_MAP.md` §5, §8 and §10.

## Evidence gaps

- No TV-device run or screenshot exists for the single shell after the removal. Every statement
  above is from source.
- Only 960×540 dp at 4K was exercised by the old captures, and those files are no longer in the
  working tree.
