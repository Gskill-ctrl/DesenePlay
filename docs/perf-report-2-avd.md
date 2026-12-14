# Perf report 2/3 — TV AVD (`DesenePlay_TV_1080p`)

**Result: no measurements. The AVD terminates every time this app launches.**
Six attempts across two build variants, two GPU modes and four memory configs.
This report documents the failure so the next person does not spend an hour on it.

## The AVD

| property | value |
| --- | --- |
| name | `DesenePlay_TV_1080p` |
| `ro.product.model` | AOSP TV on x86 |
| display | 1920x1080, 320 dpi — matches the reference stick |
| `ro.hardware` / `ro.soc.model` | `ranchu` / `ranchu` |
| AVD config | `hw.ramSize=2048`, `hw.cpu.ncore=4`, `hw.gpu.mode=auto` |

Other TV AVDs on this machine (`Television_4K`, `ade_1926c083_tv_1080p`) have no
`config.ini` entries for RAM/cores — they are shells, not usable devices.

**A measurement caveat that would have applied even if it had survived:** `ranchu`
matches nothing in `DeviceCapability.BudgetParts` (`amlogic, s905, s805, rk3228,
sun50, allwinner`), so the AVD reports itself as a **non-budget** device and
starts with heavy effects **on** — the opposite of a real Chromecast. It cannot
reproduce sabrina's configuration no matter how it is booted, short of flipping
the stored preference by hand.

## Attempts

| # | build | GPU | `-memory` | host free RAM | outcome |
| --- | --- | --- | --- | --- | --- |
| 1 | debug (HEAD) | `auto` | 2048 (AVD default) | ~3.4 GB | survived boot, install, onboarding, Home render, one idle capture (272 frames / 100% jank) and one interaction batch; died at the next `install` |
| 2 | debug (HEAD) | `auto` | 2048 | ~3.4 GB | died at `am start` |
| 3 | debug (after) | `swiftshader_indirect` | 2048 | ~5.7 GB | survived boot, install, Home render; died on the first interaction batch |
| 4 | debug (after) | `swiftshader_indirect` | 1536 | 5,677 MB | died at `am start` |
| 5 | **release** | `swiftshader_indirect` | 2560 | 4,519 MB | `am start` returned `TotalTime: 948`, device gone 20 s later |
| 6 | **release** | `swiftshader_indirect` | 1024, `-cores 2` | 6,192 MB | `am start` returned `TotalTime: 2937`, device gone 22 s later |

Attempt 1 is the only one that produced usable numbers, and they are **not
comparable to anything** — the matching "after" run never completed. Those
debug-build, non-budget-config figures were: idle 20 s → 272 frames, 100% janky,
p50 32 ms; 6 hero taps → 259/257/203 frames, 63.7/71.2/74.4% jank, p95 69/73/65 ms.

## What was ruled out

- **Host RAM.** 6.2 GB free with a 1 GB guest, and it still died. Earlier
  attempts at 3.4 GB free died too, so pressure was never the cause.
- **Guest crash.** No kernel panic, no console log, no tombstone written.
- **Native fault.** No Windows Application-log Error event for `emulator.exe` or
  `qemu-system-x86_64-headless.exe`, and no new minidump in
  `%LOCALAPPDATA%\CrashDumps` (newest entry predates the session).
- **Gradle contention.** The daemon was stopped for attempts 4–6.
- **Build variant.** Both the 25 MB debug APK and the 4.6 MB release APK trigger it.

The backend exits **cleanly** — it stops logging after `Boot completed` and the
process disappears. That signature is a termination, not a crash, and I cannot
attribute it further from this side.

## Consequence for the perf work

The AVD was going to serve as the reproducible CI target for the recomposition
guards, since it needs no physical hardware. It cannot. The guards therefore run
where they already do — **headless, in Robolectric** (`SiteRecompositionCostTest`),
which is exact, deterministic, and needs no device at all — and the device-level
numbers come from physical hardware (report 1 and report 3).

Nothing in the codebase should be concluded from AVD data for this app until
someone determines why `TvMainActivity` takes the emulator down. A useful next
step, if the AVD matters to you: boot it, launch a trivial Compose app, and see
whether *any* heavy 1080p Compose rendering kills it, or only this one.
