# DesenePlay

DesenePlay is an Android app for phones and TVs. It lists cartoons by channel, season, and episode. It plays the episodes with a player made for a remote control.

DesenePlay reads the public site data and caches episodes on the device. It does not need an account to browse or watch. Profiles are local, on the device.

|  |  |
| --- | --- |
| ![Home](docs/screenshots/home.jpg) | ![Program guide](docs/screenshots/program.jpg) |
| ![Watch](docs/screenshots/watch.jpg) |  |

The screenshots show the TV version. The phone version has the same channels, search, lists, and player.

## What it does

- Browse cartoons by channel, with a program guide for what is on and next.
- Search, save favourites to My List, and start a season or episode from its page.
- Play with a remote-first player: play or pause, skip back and forward, next episode, and chapter-style controls on TV.
- Keep up to three local profiles on the phone. On TV, the first run asks you to pick or create a profile with the remote before the home screen opens.
- Cache the catalogue in a local Room database, so pages load fast and keep working offline for known titles.

## Build it

You need JDK 17 and Android SDK 34. The project builds with Gradle 9.3.1 (through the wrapper), Android Gradle Plugin 9.1.1, and Kotlin 2.2.10. Android Studio works too: open the repo folder and run the `app` configuration.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug
```

On Windows, use `gradlew.bat` if `./gradlew` does not run.

The workflow in `.github/workflows/ci.yml` runs the unit tests, lint, and both the debug and release builds on every push and pull request. Pushing a `v*` tag that matches `versionName` publishes an unsigned release APK through `.github/workflows/release.yml`.

Install the debug build on a connected phone, TV, or emulator:

```bash
./gradlew installDebug
```

The project is one Gradle module, `:app`, at the repo root. The build is in `build.gradle.kts` and `app/build.gradle.kts`. Dependencies are in `gradle/libs.versions.toml`.

## Project layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/deseneplay/ui/` | Phone and TV screens, navigation, and the design system |
| `app/src/main/java/com/deseneplay/ui/tvx/` | TV shell, the 10-foot screens, and the TV player |
| `app/src/main/java/com/deseneplay/ui/design/` | Colour, type, spacing, and motion tokens (`Ds`) |
| `app/src/main/java/com/deseneplay/domain/` | Models: `Show`, `Episode`, `Channel`, and the catalogue |
| `app/src/main/java/com/deseneplay/data/` | Site fetch, Room cache, and repositories |
| `app/src/main/java/com/deseneplay/di/` | Hilt wiring |
| `app/src/test/` and `app/src/androidTest/` | Unit tests and instrumented UI tests |
| `docs/` | UI map, performance notes, the ingestion ADR, and screenshots |

Key facts for a new reader:

- Two launcher activities ship in one APK: `MainActivity` for phones and `TvMainActivity` for TVs. Leanback and touchscreen features are optional, so one build runs on both.
- The TV app has one shell. After the profile gate, the same header, routes, and focus ring serve every TV screen. The player sits outside that shell.
- The player tint follows the channel you play. Jetix, Cartoon Network, Minimax, and Boomerang each carry their own accent into the on-screen controls.
- The UI is Compose end to end. There are no XML layouts and no Leanback screens.

See `docs/ui-map/UI_MAP.md` for a source-checked map of both shells, route by route. See `docs/PERF.md` for how performance is measured on low-power TV hardware.

## Status

Version `1.0.0` (`versionCode 1`). This is an early public source release. The catalogue and playback follow the live site, so a site change can need an app update.

## License

MIT. See `LICENSE`.

DesenePlay is a client for the DesenePlay site. It does not host video. If you fork it, keep the license notice and check the site terms before you use it in public.

## Contributing

Open an issue with the device, Android version, and steps to reproduce. For code changes, run `./gradlew testDebugUnitTest lintDebug` first and keep the change small.
