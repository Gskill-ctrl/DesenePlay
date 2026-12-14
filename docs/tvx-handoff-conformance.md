# TV handoff spec — conformance record

Maps the external "DesenePlay Android TV — Compose Specification" handoff onto
what this repo actually ships. The handoff assumes a green-field
`androidx.tv.material3` build; this app is a port of the live site, so the useful
question is not "build this" but "where does the running app differ, and why".

Statuses: **shipped** — matches the spec as written. **adjusted** — same intent,
different value or implementation, for a reason stated. **absent** — not built;
either the data does not exist or the feature is a product decision.

## 1. Design tokens

| Spec | Status | Where |
|------|--------|-------|
| `BackgroundBase #0D0E15`, `BackgroundAlt #0B0D17`, `SurfaceContainer #171821`, `SurfacePanel #14141E` | shipped | `DsPalette.Web` in `ui/design/DsColors.kt` |
| `SurfaceGlass #0FFFFFFF`, `GlassLine #1FFFFFFF` | shipped | same, as `glass` / `glassLine` |
| `AccentPurple #B49AFF`, `Pink #F295CF`, `Gold #F4CC80`, `Cyan #80CBEA`, `Green #85DCC3`, `Text #F4F2F8`, `Muted #92939F` | shipped | same. The phone ramp keeps its own cyan (`#72E5FF`), which is the site's `mobile/future` token |
| Channel themes: Jetix `#EE9387`, Cartoon Network `#E9D484`, Minimax `#91D0B4`, Boomerang `#8CBDE9` | shipped | `DsColors` + `DsChannelTint`, each with its glow pair |

Nothing to change: the TV shell already reads the web palette through
`DesenePlayTvTheme`, not a copy of it.

## 2. Typography

| Spec | Status | Where |
|------|--------|-------|
| Outfit display, Nunito reading, JetBrains Mono kickers | shipped | `DsRamp.TenFoot` in `ui/design/DsTypography.kt` |
| Display 44 sp, weight 700, tracking −2 | adjusted | 46 sp — the TV frames' billboard size (`wireframe/tv.mjs`), same 700/−2.0 |
| Section title 24 sp/600, body 14 sp/400, kicker 11 sp/700/2.0 uppercase | shipped | `displayMd`, `bodySm`, `eyebrow`; `TvxKicker` uppercases |

## 3. Focus and motion

| Spec | Status | Where |
|------|--------|-------|
| Circular/rect focus border: 1 dp glass default, 2.5 dp accent focused | shipped | `TvxFocusCard` |
| Card scale 1.08, 0.22 s | shipped | `TvxFilmCard`; the tween is 220 ms |
| Channel tile scale 1.06 with a channel-coloured ring | shipped | `TvxChannelTile` |
| Hero "scale 1.02 + brightness" | adjusted | the home billboard is not a focus target on the site — its buttons are, at 1.05. Nothing to brighten |
| Focus/select sounds from the system FX mixer | shipped | `TvxSound` (`FX_FOCUS_NAVIGATION_UP`, `FX_KEY_CLICK`), provided by `TvxSoundProvider` |
| `TvLazyRow`/`TvLazyColumn` + explicit focus chains | adjusted | Compose Foundation lists + `TvxEntryFocus`, which retries the request across frames instead of a fixed delay |

## 4. Components

| Spec | Status | Where |
|------|--------|-------|
| `AmbientGlowBackground` radial wash | shipped | `TvxAmbientBackground` (accent wash + channel wash), applied once in `TvxNav` |
| `TvFilmCard` — 1.66/2.3 artwork, badge top-end, gold badge | shipped | `TvxFilmCard` |
| `TvChannelTile` — tinted glass, channel ring | shipped | `TvxChannelTile` |

## 5. Screens

Nine of the ten screens in the matrix exist as routes: Home/Discovery, Channel
hub, Show detail, Player, Catalog, EPG (Guide), Profile, Search, Library. Two
deliberate omissions and one buildable gap:

| Spec screen / feature | Status | Why |
|-----------------------|--------|-----|
| Shorts Reel (`VerticalPager`) | absent | the catalog and domain carry no clips — `Show`/`Episode` only. Building it means inventing a content type, not porting one |
| Profile: PIN pad + watch limits | absent | `DataStorePrefs` has a kids-mode toggle and a content filter, nothing more. A PIN needs product decisions (what it locks, storage, reset) that the site does not answer |
| Search: mic trigger | absent | the Chromecast remote has no microphone and the app holds no `RECORD_AUDIO`; the trigger would be dead UI. Noted in `TvxSearchScreen` |
| EPG "live indicator line" | adjusted | the live slot itself is the indicator: `TvxGuideSlot` marks it `ACUM · start–end` and fills it with the channel accent |

## 6. Player

| Spec | Status | Where |
|------|--------|-------|
| Custom Compose OSD, no platform controller | shipped | `TvxPlayerScreen` |
| Next-episode countdown | shipped | `TvxNextUpCard` + the ended state in `TvxPlayerScreen`: 10 s countdown, `Redă acum`, `Anulează` |
| `PlayerView` + `useController = false` | adjusted | the picture renders into a `TextureView`: a `SurfaceView` lives in its own window layer and would paint over the Compose OSD |
| Subtitle track selector | absent | the wire DTO, `Episode`, and the signed-URL flow carry no track list. Media3 can only offer tracks the stream ships, and the site's bootstrap has none |
| Media session / remote transport keys | shipped | `Key.MediaPlayPause` / `MediaPlay` / `MediaPause` / `MediaStop` / `MediaRewind` / `MediaFastForward` / `MediaNext`, whole-screen key handler |

## 7. Video quality and upscaling

A second handoff covered 480p upscaling on low-end TV hardware. Its
recommendations split into what this pipeline can use and what it contradicts.

### Shipped

| Item | State |
|------|-------|
| Three presets: `Fără` / `Claritate` / `Claritate maximă` | `ClarityPreset`, chosen in Profile, persisted in `DataStorePrefs.tvClarity` |
| CAS (handoff §1C) | `CasEffect` — a hand-written `BaseGlShaderProgram` running FidelityFX CAS's non-scaling five-tap kernel from `app/src/main/assets/shaders/cas_fragment_es2.glsl`. Media3 has no CAS effect, so the GLSL is ours |
| Cheap tier for weak GPUs (handoff §4.3) | `SHARP` = Media3's separable three-tap kernel, `amount 0.22` |
| Tier selection | `ClarityPreset.defaultForDevice()` fingerprints `Build.HARDWARE` + `Build.SOC_MODEL` (amlogic, s905, s805, rk3328, sun50, allwinner → `SHARP`), instead of guessing from the device name |
| Off switch for the weakest sticks | `Fără` attaches an empty effect list, leaving the decoder on its cheapest path |
| Frame-cost evidence | the player logs dropped frames per 10 s under tag `TvxPerf`, per preset |

Strength: the handoff's `0.4` is its recommendation for weak Mali-class GPUs,
which this project steers to `SHARP`; the adaptive pass therefore runs at `0.5`.
That is a judgement, not a measurement — the emulator renders GL in software, so
no frame-cost number from here would mean anything on a real stick.

### Corrected in the handoff

| Handoff says | Why it cannot be used as written |
|--------------|----------------------------------|
| `EffectVideoFrameProcessor.Factory.Builder().setFinalShaderExtraEffects(...)` | no such API in Media3 1.4.1; effects are attached with `player.setVideoEffects(List<Effect>)`, which is what the TV player does |
| `ExoPlayer.Builder.setVideoFrameProcessorFactory(...)` | also not in 1.4.1 — same reason |
| `BaseGlShaderProgram(context, useHdr, 1)` | the constructor is `(useHdr, texturePoolCapacity)`; `CasShaderProgram` already extends it correctly |
| §4.1 enable tunneled playback | tunneling hands the frame straight to the display and bypasses the GL path, so every clarity preset would silently stop applying. It is not enabled. `setEnableAudioTrackPlaybackParams` is not a real API either |
| §4.2 use `SurfaceView` instead of `TextureView` | Media3 applies video effects to a `SurfaceTexture`, i.e. a `TextureView`; with a `SurfaceView` the presets do nothing. A `SurfaceView` also paints over the Compose OSD. The trade is deliberate: bands of memory saved against losing both the OSD and every preset |
| §1A bicubic Catmull-Rom / §1B sharp-bilinear with `uSourceResolution`/`uOutputResolution` | this pipeline never resamples: Media3 hands the effect the frame at source size and the TV's display stage does the scaling. A resampling shader here would either be a no-op or fight the display scaler. CAS and the separable kernel sharpen at 1:1, which is the cheap place to do it |
| §1D Anime4K (any tier) | a multi-pass ES3 CNN chain. Not shipped: it needs on-device frame-cost evidence on the Tier 1 sticks first, and the tier that would run it is also the tier that thermally throttles |

### Verified here

`TvxClarityPipelineTest` plays the bundled fixture through a `TextureView` +
`ExoPlayer` pair for every preset and asserts no player error, advancing
playback, and a frame with actual picture (a blank frame catches a bad vertex
attribute stride or wrong sampling). Passed for `OFF`, `SHARP` and `CAS` on the
TV AVD. What it cannot show: how much the sharpening helps on real 480p cartoon
content, and what it costs on real hardware.

## 8. Library choice

`androidx.tv.material3` is **not** adopted. The app is pinned to Compose 1.6 /
compiler 1.5.8; the TV artifacts would pull the runtime to 1.7 and break the
compiler. The three behaviours TV cards need — focus scale, focus ring, FX
sounds — are implemented directly in `TvxFocus`, and the repo's own guardrail
(no Leanback, no TV artifact, no XML/Fragments) keeps the TV path Compose-only.
