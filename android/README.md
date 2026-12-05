# Space Company for Android

A native Android version of Space Company, written in Kotlin with Jetpack Compose. It is a
port in stages. It covers **Earth** (resources, energy, machines, storage, laboratories and
research) and the **Solar System**: rocket fuel, building and launching a rocket, exploring the
Moon, Venus, Mars, the Asteroid Belt, Jupiter, Saturn and Pluto, the nine resources found there
with their machines and storage, Methane and Fusion power, and batteries.

| Start | Resources | Research | Space | Planets |
|---|---|---|---|---|
| ![](docs/fresh.png) | ![](docs/resources.png) | ![](docs/research.png) | ![](docs/space.png) | ![](docs/planets.png) |

## What's in it

- **Same game.** `game/` ports the web game's engine (`refreshPerSec`, `gainResources`, the
  purchase functions, storage upgrades, the rocket and `explore` from `solarSystem.js`, and
  `Game.tech`) expression by expression. Bots play the web game in headless Chromium and record
  what they did (`scripts/parity.js`): one plays the first hour on Earth, the other builds a rocket
  and explores the Solar System over about 13 game-hours. The unit tests replay both on the Kotlin
  engine and check every snapshot (142 in all) matches **bit for bit**, including power
  shortages, fuel and methane starvation, toggles, scrapping machines and offline catch-up. CI
  re-records both games from the current web code on every run.
- **Offline progress, like the original.** When you reopen the app, one second's production is
  applied to the whole time away (the web game's `handleOfflineGains`); returning from the
  background catches up the way a background browser tab does. A banner says how long you were away.
- **Local saves, web compatible.** Progress is saved as JSON in the app's private storage
  (`files/save.json`), every 5 seconds and when the app leaves the screen, and included in Android
  backup. The file uses the web game's own save layout, and Export / Import use its LZString save
  strings, so saves move **both ways** between the app and the web version. Parts of a web save
  that later stages will handle (planets, wonders, achievements…) are kept untouched.
- **Mission-control UI.** A dark, minimal, NASA-inspired interface: a hull-plate panel per
  resource with segmented gauges that glide between updates, telemetry readouts, a mission
  elapsed-time clock and a power-grid status light, chamfered buttons, stencilled labels and a
  four-band livery. Type is IBM Plex: Sans Condensed for labels, Mono for readouts, Sans for text
  (SIL Open Font License, see `licenses/`).

### Coming in later stages

Wonders, the Sol Center, interstellar travel, the Stargaze rebirth and achievements. The Wonder
Station, the Kuiper Belt and the Sol Center are on the map already, marked for a later update.

## Build

Requirements: JDK 17+ and the Android SDK (or open the `android/` folder in Android Studio).

```sh
cd android
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # parity and save tests
```

To re-record the reference game from the web version (needs Playwright):

```sh
node android/scripts/parity.js > android/app/src/test/resources/parity.json
```

## Releases

Signed APKs are published as [GitHub Releases](../../../releases). The release key must stay the
same forever: Android refuses to install an update signed with a different key. Keep a backup of
`space-company-release.jks` and its passwords somewhere safe.

To let CI sign and publish releases, add these repository secrets
(Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | contents of `keystore.base64.txt` (`base64 -w0 space-company-release.jks`) |
| `RELEASE_STORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | `spacecompany` |
| `RELEASE_KEY_PASSWORD` | key password |

Then either push a tag (`git tag v1.0.0 && git push origin v1.0.0`) or run the **Android**
workflow manually with a version number. Bump the version for every release.

For local release builds, put the same values in an untracked `android/keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

## Layout

```
app/src/main/java/com/spacecompany/
  game/Content.kt   resources, machines, research and planets
  game/Game.kt      the simulation (pure Kotlin)
  game/Save.kt      web-compatible save format and atomic file storage
  game/LZString.kt  port of lz-string's base64 codec, for save strings
  ui/               Compose screens, theme, view model (10 updates/s, as the web game)
scripts/parity.js   records the reference game from the web version
```

## Credits

Space Company is by sparticle999 and contributors, released under the MIT License (see
`../LICENCE.txt`). This app is an unofficial port and keeps that licence.
