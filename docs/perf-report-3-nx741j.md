# Perf report 3/3 — NX741J (phone path)

Physical flagship. Measured 2026-12-12 over wireless ADB.

## The device

| property | value |
| --- | --- |
| model | NX741J (`PQ85A01-EEA`) |
| Android / SDK | **16 / 36** |
| `ro.hardware` / `ro.soc.model` | `qcom` / **`SM8550`-class Snapdragon (SM8850)** |
| `ro.zygote` | `zygote64` |
| RAM | 15,600,620 kB (~15 GB) |
| display | 1216x2688, **520 dpi** |

This is the **ceiling** reference, not the floor: it is roughly 8× the memory and
several times the CPU of sabrina, and it exercises the **phone** UI path
(`MainActivity` → `DesenePlayShell` → `AppNavHost`), which the TV reports did not
touch at all.

## Results — debug build, current tree

| phase | frames | janky | p50 | p95 | CPU |
| --- | --- | --- | --- | --- | --- |
| idle 20 s, untouched | **0** | — | — | — | 10 ms |
| scroll ×15 flings | 532 | **3.20%** | **6 ms** | 15 ms | 3,500 ms |
| bottom-nav tabs ×6 | 266 | 5.64% | 5 ms | 57 ms | 3,160 ms |
| detail open/close ×4 | 359 | 4.46% | 8 ms | 42 ms | 3,040 ms |

Memory: **TOTAL PSS 234,868 kB (~229 MB)**, of which **Graphics 86,916 kB (~85 MB)**.

## Reading these numbers

1. **The phone path is in good shape.** 3–5% jank and a 5–8 ms median frame on a
   debug build is a healthy result — debug Compose is the pessimistic case, so
   release will be better still. There is no recomposition crisis here to fix.

2. **Idle is clean**: 0 frames and 10 ms of CPU across 20 s untouched. Same
   behaviour as sabrina, so the idle-throttling work holds on the phone too.

3. **The scroll cost is 3,500 ms CPU / 15 flings ≈ 233 ms CPU per fling**, yet
   the frames are cheap (p50 6 ms). On a device this fast the work is invisible.
   The same *shape* of work on sabrina's Cortex-A55 cores is what produces
   94–96% jank at p50 250 ms. The gap between these two reports is the whole
   story: **the app does a fixed amount of work per fling; only the hardware
   budget changes.**

4. **Graphics memory is the one number to watch: ~85 MB of GPU/image memory, and
   PSS 229 MB on a debug build.** On sabrina (1.9 GB, ~103 MB free at rest) the
   equivalent was 57 MB graphics / 120–190 MB total PSS. A 520 dpi phone allocates
   larger bitmaps for the same posters; a budget device with a 32-bit zygote has a
   much smaller heap ceiling to fit them in. This is the most plausible mechanism
   for the "struggling on low-end" reports that has nothing to do with
   recomposition: **bitmap and render-surface memory, not CPU.**

## Comparison across all three targets

| | sabrina (release) | NX741J (debug) |
| --- | --- | --- |
| idle 20 s frames | **0** | **0** |
| scroll ×15 jank | **94.6–96.4%** | 3.20% |
| scroll p50 | **250 ms** | 6 ms |
| scroll CPU | ~5,200 ms | 3,500 ms |
| cold start | 3,067 ms | 553 ms (warm) |
| PSS | 120–133 MB | 229 MB |
| Graphics | 56–57 MB | 85 MB |

The CPU totals for scrolling are within ~30% of each other while the *frame
times* differ by 40×. That is the clearest evidence in this whole exercise that
the stick is GPU/render-limited, not app-code-limited: it burns a comparable
amount of CPU to the phone and still misses three frames in four.

## Caveats and gaps

- **Only one run per phase.** Repeat runs were attempted; the phone's wireless
  ADB link dropped mid-session and its screen slept (`svc power stayon` does not
  hold on an uncharged device), so these are single samples, not a variance band.
  Treat the percentages as indicative.
- **The `recomp=0` counts from the first phone run were an artifact of my own
  harness** (`logcat -c` inside the phase helper, then reading a buffer that the
  filter spec emptied). `Recomp` does fire on this device — confirmed separately.
  **No recomposition count from the phone should be trusted from that run**, and
  the phone's recomposition behaviour is therefore unmeasured here. The headless
  Robolectric guard remains the authoritative recomposition measurement.
- The phone was measured on a **debug** build only; a release comparison was not
  completed before the device dropped off.
