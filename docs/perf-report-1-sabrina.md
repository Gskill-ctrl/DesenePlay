# Perf report 1/3 — sabrina (Chromecast with Google TV)

Physical reference device. Measured 2026-12-12 over wireless ADB.

## The device, as the app sees it

| property | value | note |
| --- | --- | --- |
| `ro.product.device` | `sabrina` | the codename the repo docs use |
| `ro.product.model` | Chromecast | |
| Android / SDK | 14 / 34 | |
| `ro.hardware` | `amlogic` | matches `DeviceCapability.BudgetParts` |
| `ro.soc.model` | **`AMLS905D3`** | docs and tests say **S905X4** — see Findings |
| `ro.zygote` | `zygote32` | 32-bit, as documented |
| `MemTotal` | 1,974,804 kB (~1.9 GB) | `MemFree` at rest: **103 MB** |
| GPU | Mali (`libGLES_mali.so`), GLES 3.2 | `ro.hwui.use_vulkan` empty → GL path |
| display | 3840x2160 panel, **override 1920x1080**, 320 dpi | |

`amlogic` + `s905` both hit the budget list, so `DeviceCapability.defaultsToLightweightGraphics()`
is true here and heavy effects start off. That is the intended behaviour and the
measurements below confirm it pays off.

## Builds measured

| build | size | SiteTickerStrip |
| --- | --- | --- |
| debug, HEAD (before) | 25,171,346 B | 0 |
| debug, with the fix | 25,171,346 B | 4 |
| **release, R8 full mode** | **4,610,788 B** | 4 |

Release is **5.5× smaller** than debug.

## Method

`dumpsys gfxinfo com.deseneplay reset` before each phase, then
`/proc/<pid>/stat` utime+stime (jiffies at 100 Hz) around it to get CPU
milliseconds. `input tap`/`input swipe` scripted at fixed coordinates taken from
`uiautomator dump`, not guessed.

Two harness bugs found and fixed while building this, both of which produced
plausible-looking false results:

- `input keyevent BACK` on TV drops to the launcher. Every later phase then
  measured a **backgrounded** app: 0 frames, ~0 CPU — which reads exactly like a
  fast build. The harness now asserts `mCurrentFocus` and aborts the phase.
- A scroll phase leaves the billboard off-screen, so the next phase's taps hit
  nothing and also report 0 frames. The harness now rewinds to the top and flags
  any interactive phase that rendered zero frames.

## Results

### Idle — the headline win, and it is already fixed

20 s untouched on Home:

| build | frames | CPU |
| --- | --- | --- |
| debug before | **0** | 60 ms |
| debug after | **0** | 10–70 ms |
| release | **0** | 0–10 ms |

The app renders **nothing** while nobody interacts. The device-tier default plus
the draw-only hero drift plus the single-pass marquee all hold on real hardware.
For comparison, the AVD (which does not match the budget fingerprint) rendered
272 frames in the same window.

### Startup

| build | cold | warm |
| --- | --- | --- |
| debug | 6,884 ms | 5,159 ms |
| release | **3,067 ms** | — |

### Interaction and scroll

CPU ms per phase, 2 runs each.

| phase | debug before | debug after | release |
| --- | --- | --- | --- |
| favourite toggle ×12 | 2,150 / 1,820 | 3,170 / 2,100 | 1,110 / 920 |
| hero turn ×10 | 10,650 / 4,480 | 2,520 / 2,890 | 6,110 / 4,330 |
| **scroll ×15 flings** | 6,160 / 5,930 | 6,880 / 6,500 | **5,460 / 4,980** |
| tab navigation ×5 | 15,570 / 9,420 | 20,490 / 12,930 | 8,610 / 4,170 |

Frame quality, release build:

| phase | janky | p50 | p95 |
| --- | --- | --- | --- |
| favourite toggle | 100% | 101–109 ms | 117–150 ms |
| hero turn | 98.5–99.4% | 93–97 ms | 129–150 ms |
| **scroll** | **94.6–96.4%** | **250 ms** | 250 ms |
| tab navigation | 23.4–34.3% | 32–61 ms | 300 ms |

### Memory

| build | TOTAL PSS | Graphics |
| --- | --- | --- |
| debug | 190–199 MB | 42–57 MB |
| release | **120–133 MB** | 56–57 MB |

On a 1.9 GB device that boots with ~103 MB free, 120–190 MB PSS is the second
real constraint. Graphics stays ~57 MB in both builds — that is the render
surfaces, not the heap.

## Where the time actually goes

`simpleperf record --app com.deseneplay -f 900` across 20 scroll flings on the
debug build (release is not profileable: not debuggable, device unrooted).
1,149 samples, cpu-cycles.

| shared object | self | what it is |
| --- | --- | --- |
| **`libhwui.so`** | **32.8%** | Android's render thread: display-list recording, render-node tree |
| **`libGLES_mali.so`** | **16.2%** | the Mali driver |
| `libart.so` | 14.8% | ART runtime |
| `libc.so` | 12.5% | memcpy/malloc |
| `[JIT app cache]` | **11.3%** | **the app's own Kotlin — composition, layout, draw** |
| `kernel.kallsyms` | 8.7% | syscalls |

Top symbols:

| symbol group | self |
| --- | --- |
| `GrAAConvexTessellator::*` (`createOuterRing` 1.51 + `Ring::init` 1.07 + `createInsetRings` 0.96 + `tessellate` 0.74) | **≈4.3%** |
| `scudo::Allocator::*` (allocate 2.02 + loadHeader 1.42 + quarantineOrDeallocate 1.19 + mutex 0.62) | **≈5.3%** |
| `RenderNodeDrawable::drawContent`/`onDraw`, `RenderNode::prepareTreeImpl` | ≈3.3% |
| `ClipStack::clip`/`apply`, `SurfaceDrawContext::addDrawOp`, `gen_key` | ≈2.7% |
| ART interpreter (`Execute`, `ExecuteSwitchImplCpp`, `artQuickToInterpreterBridge`) | ≈4.5% (debug-build inflated) |

**The app's own code is the smallest of these.** HWUI + the Mali driver together
are ~49% of scroll CPU; Compose composition and layout is ~11%.

## Findings

1. **Recomposition is not the bottleneck on this device. Rendering is.** The
   premise that low-end devices "can't handle recomposition" is only partly
   true: on sabrina, ~49% of scroll CPU is HWUI + GL, ~11% is app code. Fixing
   recomposition alone cannot make scrolling fast here.

2. **Scrolling Home is the worst path, and it is real in release**: 94–96%
   janky, p50 250 ms, ~330–360 ms CPU per fling. That is roughly 4 fps of
   visible motion.

3. **The cost signature is rounded-rectangle geometry.** `GrAAConvexTessellator`
   + `ClipStack` ≈ 7% of total CPU is Skia triangulating AA rounded outlines.
   The UI has **126 `.clip(` and 64 `.border(` sites**, and the design language
   puts a rounded clip *and* a stroked ring on every card, chip, pill and button
   — several nested inside each other. This is inherent to the skin, not sloppy
   code: `SiteCard` already uses `drawWithCache` to build each outline once and
   keeps the layer unclipped so the ring can paint outside. Reducing it further
   is a **design decision** (fewer rounded layers per card, or a cheaper corner
   treatment on budget devices), not a code cleanup, and needs sign-off.

4. **Native allocator churn ≈5.3%** (`scudo`) during scroll. Worth a separate
   pass on per-frame allocations in draw/layout lambdas.

5. **Debug-vs-release is not a detail — it is 2.2× startup and 35% of PSS.**
   Any perf work on this app that is measured only on a debug build is measuring
   a different app. The repo's existing perf notes (`docs/network-profile.md`,
   commit dd3caa2) are all debug-build numbers.

6. **The SiteTicker fix is real but invisible here — and it was the wrong target.**
   Headless: 5 body runs → 0 per unrelated parent flip. On device: every delta
   sits inside the run-to-run spread (favourite toggle 1,820–3,170 ms spans both
   arms). One container out of eleven non-skippable hot containers is below this
   device's noise floor. Because both kept changes remove *composition*-phase
   work and that phase is only ~11% of scroll CPU, no compose-phase change can
   move this metric far — so `performance-optimization` Step 4 rates the result
   neutral, which is a revert. They are retained as hygiene under a regression
   test, not as a perf win; see the caveat in `PERF.md`. The next attempt must
   target the render path.

7. **Bug (WIP profile feature, not mine):** on the 10-foot profile screen the
   soft IME opens over "Creează profilul", hiding the submit button. Reachable
   via D-pad, but the layout assumes no keyboard.

8. **Doc/test mismatch — fixed.** `DeviceCapabilityTest` and `ClarityPresetTest`
   asserted `socModel = "S905X4"`, and the `DeviceCapability` KDoc said S905X4.
   This unit reports **`AMLS905D3`**, and `Build.HARDWARE` is **`amlogic`**
   (`ro.hardware`), not `sabrina` — so the asserted pair never occurs on real
   hardware. Both strings match the `"s905"` substring, so behaviour was always
   correct; the tests encoded a chip and a hardware string this device does not
   report. Now asserted against the measured fingerprint
   (`amlogic` / `AMLS905D3`), with the KDoc corrected to the observed part number
   and `midr_el1` 0x411fd050 as the source for "Cortex-A55". `AGENTS.md` did not
   actually mention the SoC — that half of this finding was wrong.

## What I could not measure on this device

- **Release-build CPU attribution.** `simpleperf --app` refuses a non-debuggable
  package on an unrooted device, so the profile above is debug-only. The
  render-bound conclusion transfers because HWUI and the Mali driver are native
  and unaffected by Kotlin debug mode, and because release scroll is still 94%
  janky at p50 250 ms — but the *proportions* are debug proportions.
- **`recomp()` counts in release** — compiled out by design.
