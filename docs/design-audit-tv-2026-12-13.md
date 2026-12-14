# Design audit — TV shell (sabrina, 1920x1080 @320dpi)

Date: 2026-12-13. Method: `/design-review` (gstack), degraded mode — gstack is not
installed on this host, so the Aside/headless drivers, the impeccable detector and
the DESIGN.md checker did not run. Everything below is measured from the **rendered
app on physical hardware** via `adb` screencap + `uiautomator` dumps, not from source.

Target: `com.deseneplay` release build (installed 2026-12-12 21:09, built from the
same UI code as HEAD `0a2dc89`).

**Scope limit: the phone shell was not audited.** The NX741J is offline and its
mDNS serial does not resolve (`cannot resolve host 'adb-324653022097-hWJVDz (2)…'`).
The TV AVD is not a substitute — it is `ranchu`, matches no budget fingerprint, and
terminates ~20 s after launch. Grades below cover the 10-foot UI only; **Responsive
and Motion are unmeasured** and excluded from the score.

> **Superseded 2026-12-13 (same day).** The phone shell *has* now been audited, on
> two purpose-built AVDs, and the TV shell was re-audited on a third. See
> [AVD round](#avd-round-three-emulators--the-phone-shell) below — it changes the
> scores, adds 10 findings, and **retracts two claims made in this document**.
> The physical-sabrina findings above stand on their own evidence.

## Scores

- **Design Score: C+** (2.87/4 over the 8 gradable categories; B- if you ignore
  performance feel)
- **AI Slop Score: B** — this does not look like the three generic AI looks. It has a
  real brand voice and real licensed artwork. The slop is confined to the copy layer.

| Category | Grade | Driven by |
| --- | --- | --- |
| Visual Hierarchy | B | H2, H4, M5 |
| Typography | C+ | H4, M1, M7 |
| Spacing & Layout | B | H2, M5 |
| Color & Contrast | C+ | H1, H3, M6 |
| Interaction States | B | H1 (good focus, wrong system), M4 |
| Content Quality | C | H4, H5, M1, M3 |
| AI Slop | B | numbered labels, dark glow, kicker-above-heading |
| Performance Feel | D | 94–96% janky scroll on this device (`PERF.md`) |
| Responsive | not graded | phone offline |
| Motion | not graded | still captures only |

## Screens covered

Home (Descoperă) · Canale Live · Desene (catalog) · Colecții · Grila · Lista mea
(empty) · Show detail (Oban) · Player · Profile/Preferences · Search + keyboard.

## High impact

> **Addressed 2026-12-13 (ticket 04).** Focus is one hue now: `DsColors.FocusRing`
> (`#F5F7FF`), resolved into `DsColorScheme.focus` and used by every `SiteCard`
> and `TvxFocusCard` call site. The seasonal overlay no longer touches it, because
> a season recolours the brand surfaces, not the pointer. The primary action is
> one colour too — the periwinkle `#D7C9FF` pill on Home's "Descoperă", the
> detail's "Vizionează acum" and the player's "Redă" — and the detail's second
> save verb ("Urmărește") is gone. **The pixel sampler was not re-run**: the
> measured hues below are the audit's, and the re-measurement is outstanding.

**H1 — Focus has no system colour.** Measured ring hues on one screen: nav `#4ecddc`
cyan, ticker `#fe79b5` pink, channel card `#ef8f8d` coral (tinted from the channel's
own brand), profile "Grafică ușoară" row amber. On a D-pad device focus *is* the
cursor; four hues teach the viewer nothing about where they are. Fix: one focus token
app-wide, brand colour reserved for content.
The focus *treatment* itself is the strongest part of this UI — bold, unmistakable,
never a thin hairline. Only the hue is wrong.

**H2 — The persistent ticker sits on top of focusable content.** On Home, 6 focusable
nodes cross the bar's top edge (y=994); walking DOWN lands focus on a card at
`[327,987][812,1045]`, i.e. *under* the bar, and further DOWN dead-ends. The focused
item is never scrolled clear. Fix: bottom content padding on the scroll container
equal to the bar height.

**H3 — Three primary-action colours, and two save buttons that mean the same thing.**
Home hero "Descoperă" is lavender, detail "Vizionează acum" is cyan, player "Redă" is
yellow. On detail, "+ Lista mea" and "★ Urmărește" sit side by side — two near-synonym
verbs with different icons for what the user cannot tell apart. Per the mindless-choice
audit this is a HIGH: the click requires thought about whether it is the right one.

**H4 — The kicker→heading pattern repeats the heading.** Seven of nine screens lead a
section with a mono kicker that restates it. Worst cases: "DIN LUMEA JETIX" above
"JETIX"; "0 TITLURI SALVATE" above "LISTA MEA". The empty state says the same fact
three times ("0 titluri", "LISTA ESTE GOALĂ", "ÎNCĂ N-AI SALVAT NIMIC") and then
*explains* the interaction ("Deschide un serial și apasă „Lista mea”…") — an
instruction longer than one clause means the design failed to communicate it.
Also present: `[numbered-section-labels]` (01/02 chips that add nothing next to a
48px channel name) and `[aphoristic-cadence]` ("PERSONAJE MICI. POVEȘTI MARI.",
"Aventuri, superputeri și încă un episod înainte de teme.").

**H5 — Romanian diacritics are lost in content but kept in chrome.** Posters read
"Phineas si Ferb", "Pilotii NASCAR", "Noua familie Addams", "S1 E1 · Un nou inceput",
"VIATA CU LOUIE" while the UI around them writes "Aventuri, superputeri și încă un
episod". Same language, two orthographies, on the same screen. Separately
`SiteDetailScreen.kt:546` hardcodes `"$seasons sezoane"`, so one season renders
**"1 sezoane"**.

## Medium

- **M1 Mid-word truncation destroys the disambiguator.** Ticker: "BOOMERA…", "200…".
  Search results meta: "2001 · CARTO…", "2002 · MINIM…" — the truncated token is the
  channel, which is exactly what distinguishes the row.
- **M2 Search layout.** The keyboard owns the middle band and results are pushed to
  the bottom edge and clipped; "4 titluri" is shown for an empty query.
- **M3 Detail synopsis is unedited machine text**: raw Japanese in parentheses and
  mangled studio credits ("Savvin Lee/MMC-Siffel … Savin The World Productions").
- **M4 The focused node is always a bare `View` with no `content-desc`** (the label
  lives on a child TextView). Announcements depend on child merging.
- **M5 Card rows are not baseline-aligned** — a two-line title ("Spider Man: Seria
  animată") pushes its meta and "+" below its neighbours' in the same row.
- **M6 Contrast is genuinely good** — one pass found 8–30 failures per screen; both
  passes were wrong (thin-antialiasing and dark-on-light-badge artefacts). Corrected
  per-pixel measurement finds **two** real AA failures: "PERSONAJE MICI. POVEȘTI
  MARI." 3.75:1 (needs 4.5) and the detail "Gen" label 2.30:1. Do not chase contrast.
- **M7 Smallest type is 10.5–12sp** (21–24px at 320dpi) — "Nevăzut" 21px,
  "URMEAZĂ 10:47" 24px, card meta ~29px. This sits *at* the floor `tenFootMonoSize`
  declares ("never below 18 px at 1080p"), so it is a policy question, not a bug —
  but it is the marginal tier at a 3 m viewing distance.
- **M8 Player has no scrubber affordance** — a hairline bar at 0:00/0:00, and a large
  dead area above the controls while buffering.

## What is right

Breadcrumbs on detail ("Acasă › Desene animate › Oban") · a real on-screen keyboard
**with ă â î ș ț keys** · empty state has message + action, not "No items" · loading
copy "Se pregătește episodul…" uses the ellipsis character · "Citește tot" gives an
escape hatch on long synopses · settings apply with no Save button · consistent 3-face
system (condensed display / humanist sans / mono) · nav gaps a uniform 20px · real
licensed artwork, no stock or generated imagery · no purple-gradient SaaS hero anywhere.

## Quick wins (<30 min each)

1. One `DsFocusRing` token for every focusable, replacing brand-tinted rings (H1).
2. Bottom padding on the Home scroll container = ticker height (H2).
3. Fix `"$seasons sezoane"` → singular/plural (H5).
4. Delete the kicker wherever it restates the heading (H4) — pure removal.
5. Truncate the ticker/results at word boundaries, or drop the channel from the
   ticker string (M1).

## Baseline note

`ui-audit/DESIGN-REVIEW.md` (2026-11-15) predates the current site skin and is built
from `.figcraft` mockups, not the running app, so no score delta is computed against
it. This is the first live-device audit; it is the baseline for the next one.

---

# AVD round — three emulators + the phone shell

Same date, second pass. Three AVDs created in the project directory at
`D:/DesenePlay/.avd-qa` (excluded via `.git/info/exclude`, not `.gitignore`, so no
tracked file changed). No system images were downloaded — the SDK already had
`android-33/android-tv/x86`, `android-34/google_apis/x86_64` and
`android-37.0/google_apis_playstore/x86_64`. WHPX acceleration verified
(`-accel-check` → `WHPX(10.0.26300) is installed and usable`). The release APK ships
`x86_64` native libs, so it installs unmodified.

| AVD | Image | Resolution | Density | RAM | Cores | GPU | Boot |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `QA_TV1080` | android-33 android-tv x86 | 1920x1080 | 320 | 3072 MB | 4 | host | ~25 s |
| `QA_PhoneFlagship` | android-34 google_apis x86_64 | 1080x2400 | 420 | 4096 MB | 4 | host | ~30 s |
| `QA_PhoneLowEnd` | android-34 google_apis x86_64 | 720x1280 | 240 | 1536 MB | 2 | swiftshader_indirect | 75 s |

**The old TV AVD is not the same failure.** `DesenePlay_TV_1080p` had
`hw.gpu.enabled=no`; these three boot fine and the app runs to completion on all of
them, including the profile flow that used to kill the emulator. The earlier
"terminates ~20 s after launching TvMainActivity" was a property of that config, not
of the app.

## The low-end AVD is not a low-end device — and neither is the TV one

`ro.hardware = ranchu` on every emulator. `DeviceCapability.BudgetParts` is
`amlogic, s905, s805, rk3328, sun50, allwinner` — none match. So the 720p / 1.5 GB /
software-GPU profile is classified **flagship** and gets heavy effects ON. These AVDs
audit the *heavy* render path on *weak* hardware, which is a useful stress case but
is not what a budget phone or a real stick does. sabrina remains the only real
budget sample.

> **Updated 2026-12-13 (ticket 11).** The budget tier can now be forced on an
> emulator, so this limitation no longer blocks budget-tier QA:
>
> ```bash
> adb shell setprop debug.deseneplay.budget_tier 1   # force budget
> adb shell setprop debug.deseneplay.budget_tier 0   # force flagship
> adb shell setprop debug.deseneplay.budget_tier ""  # back to the SoC fingerprint
> adb shell am force-stop com.deseneplay
> ```
>
> With `1` set, the low-end phone AVD and the TV AVD default to `Grafică ușoară`
> on and `ClarityPreset.SHARP`. The override is read only in a debug build, so a
> release APK ignores it no matter what the device property says. Coverage lives
> in `DeviceCapabilityTest` (override on, override off, no override, release
> build). What the AVD still cannot tell you is how a *real* Amlogic stick
> performs — it is a capability for exercising the path, not a hardware model.

## New screens reached

A fresh install lands on the **profile-creation gate**, which the stick could not show
because it already had profiles. That flow is now audited on TV and both phones.

## High impact (phone + first-run)

**P1 — The phone bottom navigation is 8 icon-only destinations with no labels.**
The labels exist in the semantics tree (`Acasă, Desene, Grila, Colecții, Lista mea,
Cinema, Lobby, Profil`) but are not rendered, at 1080x2400 and at 720x1280 alike.
Eight unlabelled glyphs, several semantically overlapping — a play triangle, a
filmstrip, and "Cinema"; an info circle and "Profil". This fails the trunk test on the
primary navigation: I cannot say what three of the icons do without tapping them.

**P2 — The first-run gate uses the system phone IME, and it breaks the flow on both
form factors.**
- *TV:* while the keyboard is open, D-pad navigation is swallowed — focus stayed on the
  `EditText` through `DPAD_DOWN`, and `DPAD_CENTER` inserted a stray character
  ("Andrei" → **"Andreia"**) instead of confirming. The button *is* `focusable=true`
  and D-pad reaches it fine once the IME is dismissed, so the block is the IME, not
  the layout.
- *Phone:* the IME resizes the window so the `ScrollView` ends at y=1517 while
  "Creează profilul" sits at y=1670 — the button leaves the hierarchy entirely
  (`uiautomator` reports 7 texts instead of 9). It is reachable by scrolling, but
  nothing indicates that.
- The app **already ships a correct 10-foot keyboard** — the Search screen uses a
  custom D-pad-navigable QWERTY *with ă â î ș ț keys*. The gate doesn't use it. This
  is a reuse failure, not a missing capability.

**P3 — The system keyboard renders light-on-black against a pure-black app.**
On both phones the IME is a white panel with dark keys, dropped into a `#05070a` UI.
The app never declares night mode, so the system draws the light IME. It is the single
most jarring thing on any screen in this audit.

**P4 — On TV the avatar picker is invisible until you press the IME action.**
The screen copy says "Alege un nume și un **avatar**", but only an `EditText` and one
button are interactive (18 nodes, 2 controls). The "ALEGE UN AVATAR" row appears only
after `KEYCODE_ENTER`. The visible hint says "Apasă OK pe telecomandă ca să scrii
numele" — it describes writing the name, not revealing the avatars. No affordance
connects the promise to the action.

## Medium

- **P5 Brand lockup differs per shell.** TV: lowercase text-only "deseneplay •".
  Phone: a pink→purple→cyan gradient "d" mark plus **all-caps** "DESENEPLAY •". Same
  product, two logos, two cases.
- **P6 Hero headline sits on top of art that already contains the title.** On phone
  Home the poster art renders "MUCHA LUCHA!" in its own lettering and the UI draws
  "MUCHA LUCHA" over it, with the cyan kicker landing on the starburst. Instant-fail
  criterion: busy imagery behind text.
- **P7 Two text-only actions in the hero** — "SURPRINDE-MĂ ↻" and "ÎNCEPE EPISODUL →"
  are bare coloured type under two real buttons. They do not look clickable, and there
  are four competing calls to action in one card.
- **P8 "Creează profilul" reads as disabled.** A dark grey pill is the primary action
  on the app's first screen, while every other primary is lavender, cyan or yellow.
- **P9 Filter chip row clips mid-word at the right edge** ("Rece…") on both phone
  widths, with no peek or fade to say it scrolls. Same missing off-screen cue as the
  TV card rows.
- **P10 The systemic copy findings reproduce on phone.** Kicker-restates-heading
  ("BIBLIOTECA"/"COLECȚII", "LISTA MEA"/"CE PĂSTREZI", "PROFIL"/"SETĂRI"/"PROFIL" —
  three times on one screen), mid-word truncation ("2014 · CARTOON NE…",
  "1995 · BOOMER…"), and diacritic loss in content ("Dincolo de hotarul **gradinii**",
  "Phineas si Ferb") all appear identically at 420 and 240 dpi. They are data and
  template problems, not TV layout problems.

## Retracted from the sabrina pass

1. **"The phone hero synopsis is unclamped."** Wrong. `uiautomator` returns the full
   bound string whether or not the `TextView` clamps it; the screenshot shows the
   3-line clamp with "…" working correctly on phone. A clamp claim must come from
   pixels, never from the a11y text.
2. **My first two contrast passes** (8–30 failures/screen) remain retracted — see M6.
   The phone round strengthens this: **0 contrast failures and 0 sub-48dp targets
   across 6 flagship screens and 3 low-end screens.** Colour and touch sizing are not
   problems in this app.

## What the phone round adds to the positives

Layout survives 720x1280 with no overflow, no clipped text and no horizontal scroll ·
the poster grid reflows 6-up → 3-up → 2-up · the empty state carries message + action
at every size · the custom Search keyboard is a genuinely good 10-foot pattern (and
the reason P2 is a bug rather than a gap) · settings are grouped with a description
under each toggle.

## Revised scores

- **Design Score: C+** (unchanged headline) — Responsive now grades **B** (clean
  reflow, no breakage at 720p) and Content drops to **C**, which roughly cancel.
- **AI Slop Score: B** — unchanged. Real art, distinct voice; the tells are the mono
  kicker/numbering layer and the light-IME clash.
- **Motion still unmeasured** — still frames only.

| Category | Grade | Weight | Note |
| --- | --- | --- | --- |
| Visual Hierarchy | B | 15% | P6, P7 added |
| Typography | C+ | 15% | P10 systemic |
| Spacing & Layout | B | 15% | P9 added |
| Color & Contrast | B- | 10% | raised: 0 fails on 9 phone screens |
| Interaction States | C+ | 10% | P1, P2 — nav and first-run |
| Responsive | B | 10% | now measured |
| Content Quality | C | 10% | P4, P10 |
| AI Slop | B | 5% | |
| Motion | not graded | 5% | needs video capture |
| Performance Feel | D | 5% | physical stick only |

## Revised priorities

1. **P2 + P3** — route the gate through the app's own TV keyboard, or at minimum
   declare night mode so the IME is dark. This is the first screen every new user
   sees and it is currently broken on TV and ugly on phone.
2. **P1** — label the bottom nav, or cut it to 5 destinations. Eight unlabelled icons
   is the worst wayfinding in the app.
3. **H1** — one focus token and one primary-action colour, replacing the four hues
   (cyan `#4ecddc`, pink `#fe79b5`, coral `#ef8f8d`, amber). Still the cheapest big win.
4. **H2** — bottom padding on the Home scroll container so the ticker stops covering
   focusable content.
5. **H5 / P10** — fix `"$seasons sezoane"` (`SiteDetailScreen.kt:546`) and the content
   diacritics at the data layer. One fix, every screen, both shells.

## Reproducing this round

```bash
export ANDROID_AVD_HOME='D:\DesenePlay\.avd-qa'
export JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'   # AdoptOpenJDK 17 has a trailing-backslash JAVA_HOME that breaks avdmanager.bat
emulator -avd QA_TV1080 -no-window -no-audio -no-boot-anim -gpu host -accel on
adb -s emulator-5554 install -r -t app/build/outputs/apk/release/app-release.apk
```

Two harness traps hit and fixed during this round, both of which produce *plausible
wrong data* rather than an error:

- Polling `adb devices | head -1` to detect boot returns the **physical stick**, not
  the emulator — it reported "BOOTED after 5s" for an AVD that was still offline.
  Filter on `^emulator-`.
- `MSYS_NO_PATHCONV=1` is needed for `/data/local/tmp` device paths but silently
  breaks host-side paths for Windows binaries (`git`, `adb install`). Scope it to the
  calls that need it.

Emulators were shut down after capture. Screenshots and hierarchy dumps are in
`%TEMP%/dr/` (sabrina), `%TEMP%/dr/emu/` (TV), `%TEMP%/dr/phone/` (flagship),
`%TEMP%/dr/low/` (low-end) — not committed.
