# PERF — recomposition ledger

Measurements for the 10-foot and phone UIs. Every row was measured the same way
as the row above it; reverted attempts stay here so nobody runs them twice.

## Instruments

**1. Compose compiler metrics — which composables may skip at all.**

```
./gradlew :app:compileDebugKotlin -PcomposeMetrics=%TEMP%\cx
```

`app/build.gradle.kts` passes `metricsDestination`/`reportsDestination` only when
the property is set, so a normal build is unaffected. The CSV's `skippable`
column is the whole story: a composable that cannot skip re-runs its body every
time its parent's group runs, no matter how little changed.

The files (`app-composables.csv`, `app-composables.txt`, `app-classes.txt`) only
appear on a real compilation: add `--rerun-tasks`, or the task is up to date and
nothing is written. Empty output was also the symptom of a Kotlin execution
strategy that cannot load the Compose compiler plugin options, which is why
`gradle.properties` pins `kotlin.compiler.execution.strategy=in-process`.
`CalNonSkippable` and `CalSkippable` live in test sources, so they are not in this
report; the positive control below covers them.

**2. Headless recomposition counter — `SiteRecompositionCostTest`.**

```
./gradlew :app:testDebugUnitTest --tests '*SiteRecompositionCostTest*' -i
```

Renders a live component inside a body that reads an unrelated `tick`, flips
`tick` five times on Robolectric's virtual clock, and counts `Recomp` log lines
from ShadowLog. Exact integers, no wall clock, same result on every machine.

The test carries its own positive control (`CalNonSkippable` must read 5,
`CalSkippable` must read 0). Without it a broken counter reports 0 for every
component and every guard passes for free — which is exactly what happened on
the first version of this harness, see the rejected attempts below.

**Positive control under strong skipping.** Compiler metrics mark the old
list-based calibration composables `restartable skippable ... unstable items:
List<String>` under Kotlin 2.2.10, and both skipped: the control read 0 against
the expected 5. `CalNonSkippable` now takes a `CalPayload` class with no
`equals` override, so every flip passes a value that is unequal under both `==`
and `===` and strong skipping cannot skip it. Measured: `CalNonSkippable` reads
5 and `CalSkippable` reads 0, while the two real guards (`SiteTicker`,
`PhoneTicker`) stay at 0 and both are `restartable skippable` with only stable
parameters in the metrics, so those numbers are not vacuous.

**3. On-device frames — `dumpsys gfxinfo com.deseneplay`.** Not run to
completion this pass; see the blocked section.

## What was learned about the compiler

A composable is not skippable when it **reads** a parameter of a mutable
collection type. `List`/`Map`/`Set` are mutable, so an unchanged reference does
not prove unchanged content, and the compiler refuses to emit a skip check it
cannot justify.

This is about the *body*, not the signature — measured, not assumed:

| probe | body | skippable |
| --- | --- | --- |
| `P7(items: List<SiteTickerItem>, onShow, modifier)` | empty | 1 |
| `R5(items: List<SiteTickerItem>, onShow, modifier)` | reads `items` in a loop | **0** |
| `R1(box: SiteTickerStrip, onShow, modifier)` | identical body | **1** |

Two consequences worth remembering:

- An empty-bodied composable reports skippable and tells you nothing. The first
  probe round here produced "all 12 shapes skippable" and was wrong.
- `@Immutable`/`@Stable` cannot be applied to a value parameter — the compiler
  rejects the annotation target. The only source-level fix is a stable *type*,
  which is what `@Immutable data class Show` already does for its episode list.

## Kept — proven headless, **neutral on device**

| Change | Measurement | Verdict |
| --- | --- | --- |
| `SiteTicker` takes `@Immutable SiteTickerStrip` instead of `List<SiteTickerItem>` | body runs per 5 unrelated parent flips: **5 → 0**; compiler `skippable` **0 → 1**; app-wide non-skippable composables **76 → 75**. On sabrina release: **inside the run-to-run spread** | kept as hygiene, **not** a scroll win |
| `siteDisplay`/`siteBody`/`siteMono`/`siteCtaLabel` memoise the 10-foot type lift on the ramp's own style | 4 composition passes return the **same instance** (identity, not equality) where they previously built a new `TextStyle` each pass; 159 call sites, 32 of them inside lazy item scopes. On device: **inside the spread** | kept as hygiene, **not** a scroll win |

`SiteTicker` sits on Home and Canale, so every catalog emission, guide tick and
favourite toggle used to rebuild its row, its separators, four `SiteCard`s and
their text styles — for pixels nobody asked to move.

**Read these two rows as scope errors, not wins.** Both remove work from the
*composition* phase, and the profile says that phase is ~11% of scroll CPU
(`libhwui` 32.8% + `libGLES_mali` 16.2% vs 11.3% for app Kotlin). So ~11% is the
ceiling on anything compose-phase can buy, and neither change moved the
user-facing metric past noise. Under `performance-optimization` Step 4 a neutral
result is a revert; these survived because they were written and committed before
that rule was applied to them, which is the sunk-cost argument the step names.
They are retained as strictly-less-work with a regression test
(`SiteRecompositionCostTest`), **not** as evidence the stick got faster, and the
next attempt should target the render path instead.

## Render path — the budget card (ticket 12, 2026-12-13)

| Change | Baseline → result | Verdict |
| --- | --- | --- |
| `SiteCard` takes a budget draw path behind `LocalLightweightGraphics`: one cached outline, rounded clip in the layer instead of `clipPath` per draw, no resting ring stroke, and the focused ring drawn without the `PathOperation.Difference` cut | **baseline: not captured on sabrina in this round** → result: not measured | **pending measurement — revert if neutral.** The change is gated to `Grafică ușoară` (default on for budget SoCs and for the QA override), so flagship and phone rendering are untouched either way. Do not record it as a win until `gfxinfo` on physical sabrina shows jank or p50 frame time moving by more than the run-to-run spread. |

What the sabrina profile (Chromecast with Google TV) pointed at: ~49% of scroll CPU is
`libhwui` + `libGLES_mali` against ~11% for app Kotlin, and the signature is
rounded-rectangle tessellation and clip stacks. That makes the render path the
only lever with headroom left after the two composition-phase changes above
measured neutral.

**The measurement is the whole point of this row.** The ticket requires the
baseline captured on physical sabrina *before* the change, and a result that
beats the spread. Neither exists yet, so the code ships gated and unclaimed: if
it measures inside the spread, revert it rather than keep it as hygiene.

## Reverted — measured, not kept

| Idea | Baseline → result | Why it went |
| --- | --- | --- |
| Fix the "shimmer storm": `DsShimmer` owns an unbounded `rememberInfiniteTransition` and reads it in the body | churn measured real: **60 snapshot writes per 60 frames**, one per frame forever | **dead code.** `DsShimmer` is reached only from `FilmCard.CardArt`, and `FilmCard` has no caller outside its own `@Preview`. The live cards are `PhonePosterCard`, `SitePosterCard`, `TvxFilmCard`, all `AsyncImage`, all already skippable. Nothing to fix. |
| Add missing `key =` to `SiteHomeScreen`'s lazy lists | — | **false positive.** The scan matched files without the string `key = `; that `LazyColumn` is built from singleton `item {}` blocks, which need no keys. |
| Enable Compose strong skipping mode | build fails (pre-migration) | Compose compiler 1.5.8 rejected it: `error: unsupported plugin option: ...enableStrongSkippingMode`. It is now simply what Kotlin 2.2's Compose compiler does by default; nothing to enable. Side effect: the old list-based positive control skips like everything else, so the control takes a `CalPayload` with no `equals` (see the instruments section). |
| Count allocated bytes per recomposition as the metric | `SiteTicker` 71,922 → 71,978 B/flip | **neutral, and uninformative.** The floor for an empty parent was 19,551 B/flip and a skippable sibling measured 12,211 — below the floor. The instrument's noise is larger than the thing being measured, so it cannot attribute anything. Replaced by the identity test, which can. |
| Route the component under test through a `@Composable` lambda parameter | reported `SiteTicker runs=0` before any fix | **the harness was wrong, not the app.** A non-inline composable lambda forms its own group, which skips on unchanged captures and shields the child. Every zero measured that way was meaningless. Fixed by writing the component directly in the body that reads `tick`, then adding the positive control. |

## Blocked — on-device numbers

**Resolved.** Physical hardware became available and the device work was run on
three targets: the Chromecast with Google TV (the reference stick), the TV AVD
(unusable — it terminates whenever this app launches) and a flagship phone (the
ceiling reference). The stick's numbers are the ones quoted below.

The short version, measured on sabrina in a **release** build:

- **Idle is genuinely solved.** 0 frames and 0–10 ms CPU over 20 s untouched.
- **Scrolling Home is the real problem**: 94.6–96.4% janky, p50 250 ms,
  ~330–360 ms CPU per fling.
- **It is render-bound.** Rounded-corner tessellation (`GrAAConvexTessellator`
  + `ClipStack` ≈ 7% of all CPU) and the Mali driver dominate; app code is 11%.
- **Debug vs release is not a detail**: 6,884 ms vs 3,067 ms cold start, and
  190–199 MB vs 120–133 MB PSS. Every earlier perf note in this repo is a debug
  number.
- The `SiteTicker` fix is **inside the device's noise floor** — one container out
  of eleven. Kept because the headless counter proves it, not because the device
  noticed.

The numbers below are the partial AVD run that predated that work. They are kept
for the record and are **not** a before/after.

| config | outcome |
| --- | --- |
| `-gpu auto`, 2048 MB, Gradle daemon up | ran long enough for one BEFORE sample set, then the process vanished |
| `-gpu auto`, 2048 MB, after `pm clear` | died at `am start` |
| `-gpu swiftshader_indirect`, 2048 MB | died on the first interaction batch |
| `-gpu swiftshader_indirect`, 1536 MB, Gradle stopped (5.7 GB free) | died at `am start` |
| `-gpu swiftshader_indirect`, 2560 MB, release APK | died ~20 s after `am start` |
| `-gpu swiftshader_indirect`, 1024 MB, `-cores 2`, release APK | died ~22 s after `am start` |

Nothing is logged at the point of death and no crash dump is written, so this is
an environment limit rather than a finding about the app.

The one BEFORE set that completed, under `-gpu auto`, 6 taps on "Surprinde-mă":

```
frames 259 / 257 / 203 · janky 63.7% / 71.2% / 74.4% · p50 36/40/34 ms · p95 69/73/65 ms
```

and idle 20 s untouched: `272 frames, 100% janky, p50 32 ms`, with **zero**
`Recomp` lines — the hero drift from the earlier fix is draw-only, as designed.

**These are not a before/after.** There is no comparable AFTER set, so they
establish only that the interaction path is expensive enough to be worth
measuring on real hardware, and that the AVD is not the place to do it. A real
stick is needed to confirm the device-level gain.

## Still open — the same fix, applied to the rest

> **Superseded in part by the device work.** Profiling sabrina with `simpleperf`
> showed the stick is render-bound, not recomposition-bound: `libhwui` 32.8% +
> `libGLES_mali` 16.2% of scroll CPU against 11.3% for the app's own Kotlin. The
> containers below are still worth fixing — they are strictly less work — but
> they will not make scrolling smooth on the stick. See the device numbers above.

`SiteTicker` was one of **11** hot containers that cannot skip for this single
reason. These are the remaining ones, all confirmed by compiler metrics and by
their position inside a lazy item scope:

| composable | unstable parameter | screen / trigger |
| --- | --- | --- |
| `ProgramBody` | `showsBySlug: Map<String, Show>` | Grila — 30 s clock |
| `SiteChannelColumn` | `slots: List<ProgramSlot>` | Grila — 30 s clock |
| `GuideChannelRow` | `slots: List<ProgramSlot>` | Grila (legacy rail) — 30 s clock |
| `SiteChannelCard` | `shows: List<Show>` | Home channel ring |
| `ChannelShelf` | `savedIds: Set<String>` | Canale shelves |
| `EpisodeToolbar` | `seasons: List<Int>`, `focusRequesters: List<FocusRequester>` | detail |
| `EpisodeSectionHeader` | `episodes: List<Episode>`, `seasons: List<Int>` | detail |
| `ShowDetailHeader` | — | detail |
| `RelatedShowsSection` | — | detail |
| `ContinueRail` | `episodes: List<Episode>`, `showImages: Map<String, String>` | My List |

The recipe is the one just proven: wrap the collection in an `@Immutable` holder,
build the holder inside the `remember` that already produces the list, add
`recomp("Tag")`, and assert 0 in `SiteRecompositionCostTest` before believing
the metric moved.

Note that the three guide screens re-render on a 30 s clock rather than per
frame, so this is a "the screen hitches every half minute and on every
interaction" fix, not a frame-rate fix. Worth doing; not urgent in the way an
always-on painter would be.

## Regression guard

`SiteRecompositionCostTest` fails if `SiteTicker` starts re-running on an
unrelated parent change, if the phone ticker regresses, if the positive control
stops firing (which would mean the counter itself broke), or if a lifted text
style is rebuilt per pass. All four are exact integers on a virtual clock, so the
guard cannot flake on a slow machine.
