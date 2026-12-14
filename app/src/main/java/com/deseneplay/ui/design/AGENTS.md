# com.deseneplay.ui.design — the design system

The app's design tokens, transcribed from the DesenePlay site and kept in this package. One package owns every visual decision:
colour, type, spacing, motion and the small components the site repeats on page
after page. Screens and feature components consume it; nothing here knows about
screens, ViewModels or the network.

## Files

| File | Owns |
| --- | --- |
| `DsColors.kt` | `DsColors` palette values, `DsPalette.App` / `DsPalette.Web`, `DsChannelTint`, `DsSeason` + `DsSeasonPalette`, `DsColorScheme` (themed slots) and its resolution helpers |
| `DsTypography.kt` | `DsFonts`, `DsRamp` (`App`, `TenFoot`), `DsType` (the report's style names plus TV aliases), `dsTypeOf(ramp, assets)` |
| `DsDimens.kt` | `DsRadius`, `DsSpace`, `DsLayout`, `DsElevation`, `DsStroke` |
| `DsMotion.kt` | `DsMotion` durations, easings and the `translateY(-4px)` / `scale(1.045)` hover tokens |
| `DsTheme.kt` | `DsTheme`, the `DesenePlayTheme` (app ramp) and `DesenePlayTvTheme` (10-foot ramp) entry points, `Ds.colors` / `Ds.type` accessors |
| `components/` | `DsGlassSurface`, `dsGlassBackground`, `DsButton`, `DsTextButton`, `DsTextToggle`, `DsSearchField`, `DsChip`, `DsBadge`, `DsMetaChip`, `DsEyebrow`, `DsPageHeader`, `DsSectionHeader`, `DsProgressTrack`, `DsLoader`, `DsLoadingState`, `DsEmptyState`, `DsShimmer` |

## Rules

- **Components read `Ds.colors` / `Ds.type`; they never read `DsColors` directly.**
  `DsColors` is the raw palette the theme resolves from; reading it inside a
  composable bypasses the seasonal and channel overlays.
- **Static uses go through `DsColors`.** Non-composable contexts (previews,
  top-level constants, `Brush` arguments built outside composition) take the raw
  constant and say why in a comment.
- **Adding a colour, size or duration means adding a token**, not a literal. If
  the design system does not define it, extend `DsColors`/`DsSpace` first.
- **One policy per element.** If two screens need the same chip, button, field
  or loading state, it belongs in `components/` — not in both screens.
- **No stock Material widgets in screens.** Buttons, text actions, search
  fields, progress tracks and loaders come from `components/`; stock M3 is only
  what the system does not define yet (icon buttons, menus, dialogs, switches).
- **Parameters earn their place.** A component takes a knob only when a call
  site sets it; a spec value with no caller stays a literal inside the
  component until someone needs to change it.
- **Dependency direction:** `ui.design → domain` (for `Channel`) and Compose.
  Nothing in `ui.design` may import `ui.components`, `ui.screens` or `ui.tvx`.

## Season and channel overlays

Resolution is a single chain, in `DsTheme`:

```
DsPalette.App / DsPalette.Web       (base surfaces + accents)
  └─ DsSeason.palette               (swaps accent / focus / pink)
       └─ DsChannelTint.of(channel) (swaps accent + glow)
```

There is one table per palette, per season and per channel. `DsSeason` is
persisted by name through `DataStorePrefs`; `DesenePlayTheme(channel = …)` is
how the channel screen pins a channel's palette for one route.

## Ramps

`DsRamp.App` is the `mobile` pair (Bebas Neue display, Nunito reading, JetBrains
Mono eyebrows) and drives the phone UI through `DesenePlayTheme`.
`DsRamp.TenFoot` is the TV ramp (Outfit display, Nunito reading) and drives
`ui/tvx` through `DesenePlayTvTheme`. Both ramps expose the same style names, so
a component can move between form factors without renaming anything.
