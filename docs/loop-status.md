# DesenePlay Android — Loop Status

> **2026-11-26 cleanup:** the `verification/` captures referenced below were removed from the working tree. Restore them with `git checkout pre-cleanup-2026-11-26 -- verification`.

## Current State (Oct 27 2026)
- **Build**: ✅ `:app:compileDebugKotlin` BUILD SUCCESSFUL
- **Unit tests**: ✅ `:app:testDebugUnitTest` green
- **Instrumentation**: ✅ 10 tests, 0 failures on both `Television_4K(AVD) - 13` and `Chromecast - 14`
- **TV shell**: `ui/tvx` — nine routes (Home, Catalog, Guide, Search, Library, Collections, Cinema, Lobby, Profile) with retrying entry focus and channel-tinted cards; launcher card served by `res/drawable-xhdpi/tv_banner.png` (320×180) via `LEANBACK_LAUNCHER`
- **Playback**: one factory (`ui/playback/desenePlayPlayer`) builds the player for phone and TV — audio focus, becoming-noisy, wake lock; both form factors share it. The TV OSD adds a 10 s next-up countdown at the end of an episode (one advance path for the remote key, the OSD button and the countdown)
- **Video quality**: three presets (`Fără` / `Claritate` / `Claritate maximă`) applied at 1:1 — `SHARP` is Media3's separable three-tap kernel for budget SoCs, `CAS` is a hand-written FidelityFX non-scaling pass (`app/src/main/assets/shaders/cas_fragment_es2.glsl`); `ClarityPreset.defaultForDevice()` picks the tier from `Build.HARDWARE`/`SOC_MODEL`, and dropped frames are logged under tag `TvxPerf` for tuning on real hardware
- **TV handoff conformance**: `docs/tvx-handoff-conformance.md` maps the external TV spec onto what ships — palette, type ramp, focus metrics, ambient glow, card and tile specs all match; `androidx.tv.material3`, a shorts reel, a PIN pad and a subtitle selector are deliberate omissions with stated reasons
- **Evidence**: `verification/10-foot/` (route captures, focus walk, player states) and `verification/QA-REPORT.md` for phones
- **Open**: live stream playback unverified on the TV AVD (the emulator has no network); the 15 s source-timeout card is compile-verified only; D-pad feel at 10 feet needs a real remote

## Earlier State (Oct 24 2026)
- **Build**: ✅ BUILD SUCCESSFUL
- **Lint**: ✅ Clean (no warnings)
- **Tests**: 41 green, 0 failures
- **APK**: `app/build/outputs/apk/debug/app-debug.apk` (23.4 MB)
- **Commits**: 11 since initial port

## Wireframe Coverage (per preview/manifest)
| Screen | Status | Implementation |
|--------|--------|----------------|
| web-home | ✅ | `HomeScreen.kt` — hero, rail, entry cards, channel shelves |
| web-browse | ✅ | `CatalogScreen.kt` — filter bar + quick chips + poster grid |
| web-program | ✅ | `ProgramScreen.kt` — live grid from /program/ bootstrap |
| web-lobby | ✅ | `LobbyScreen.kt` — banner, presence, real announcements |
| web-cinema | ✅ | `CinemaScreen.kt` — hall cards, screenings list |
| web-collections | ✅ | `CollectionsScreen.kt` — curated by decade/age/duration |
| web-search | ✅ | Integrated in CatalogScreen filter bar |
| channel-detail | ✅ | `ChannelScreen.kt` — filtered shows by channel |
| show-detail | ✅ | `ShowDetailScreen.kt` — poster, facts, episode list |
| watch | ✅ | `WatchScreen.kt` — Media3 playback |
| settings | ✅ | `SettingsScreen.kt` — kids mode, attribution |

## Compliance Verified
- ✅ RobotsPolicy (Content-Signal: search=yes, ai-train=no, use=reference)
- ✅ Rate throttling (5s between fetches)
- ✅ Honest UA: `DesenePlay-Community/1.0`
- ✅ Full attribution to deseneplay.com
- ✅ No credentials, tokens, or API keys in source

## Data Sources
- Homepage bootstrap → catalog (20+ shows, 4 channels)
- /program/ bootstrap → live TV grid (time-sensitive, 15-min cache)
- /lobby/ bootstrap → announcements (2 real announcements from crawl)
- /cinema/ bootstrap → screenings (currently empty site-wide)

## Remaining Work (Low Priority)
1. **Polish**: Visual refinements, animations, accessibility
2. **Performance**: Image loading optimization, pagination
3. **Testing**: Integration tests, UI tests
4. **Distribution**: Play Store deployment (requires signing keys)

## Loop Status: **COMPLETE**
All major wireframe screens implemented and verified. The app is functional and ready for testing on device.
