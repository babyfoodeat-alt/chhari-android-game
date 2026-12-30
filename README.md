# CHHARI — Traditional Pakistani/Punjabi Android Board Game

A complete, offline-first Android game built with **Kotlin**, **Jetpack Compose**, **MVVM**, **Room**, **DataStore**, **Coroutines/Flow**, and **Compose Canvas** physics & board rendering.

> **Download Installable APK:**
> - Direct download: [`apk/Chhari-v1.0.0-release.apk`](https://github.com/babyfoodeat-alt/chhari-android-game/raw/main/apk/Chhari-v1.0.0-release.apk) (12 MB, signed release build)
> - Or from the latest [GitHub Actions](https://github.com/babyfoodeat-alt/chhari-android-game/actions) build artifacts.

## Features Implemented
- **Full Authentic Chhari Rules** (`ChhariGameEngine` & `ChhariRules` — completely independent of UI)
  - 4 players: **Yellow (Top)**, **Blue (Left)**, **Green (Right)**, **Red (Bottom)** — 16 gotiyan total.
  - **Individual 4-Player** & **Team 2-vs-2** (Team A: Yellow + Red, Team B: Blue + Green).
  - **Four Physical Wooden Sticks**: `1→1`, `2→2`, `3→3`, `4→8 (Extra Throw)`, `0→Chari = 4 (Extra Throw)` with continuous extra-throw accumulation.
  - **Interactive Stick Physics**: Arrange stick order, choose throwing style (*Normal*, *Gentle*, *Strong*, *Fast*), flick up or tap to throw, realistic bounce/roll/shadow animation whose **settled faces strictly match engine scoring**. Optional quick-throw mode.
  - **Home Entry**: Requires `1`, `Chari (4)`, or `8`. `2` or `3` alone cannot bring a goti out.
  - **Point Distribution**: Split accumulated points freely across multiple eligible gotiyan with live path & destination preview.
  - **Kutt (Capture)**: X-marked safe squares cannot be captured. Capturing awards **one separate +4 bonus per turn**, supporting both **Same Goti Only** and **Any Goti** modes.
  - **Kutt Required & No-Kutt Required** inner-route lock modes, including independent per-player locks and automatic **lock reset** if all 4 gotiyan of a player are eliminated back to Home.
  - **Pakki & Kachi Status**: First full outer circuit back to Home promotes a goti to `PAKKI`; captured away from Home resets it to `KACHI`.
  - **Exclusive Inner Routes & Exact Winning Box**: No cross-player inner entry, no overshooting `CENTER_WIN`.
  - **Team Stacking & Protection**: Teammates form protected stacks that opponents cannot capture.
- **Fair Computer AI**: Easy, Medium, and Hard difficulty levels (zero RNG cheating).
- **6 Languages with Live RTL/LTR Switching**: English, Urdu (RTL), Hindi, Punjabi Shahmukhi (RTL), Punjabi Gurmukhi, Saraiki (RTL).
- **Offline Audio**: 11 bundled wooden SFX & optional ambient loop WAV assets with separate SFX/music controls.
- **Offline Persistence**: Room database for auto-save/resume match, match history, and player profiles; DataStore for preferences.
- **Online-Multiplayer-Ready Architecture**: `GameState`, `GameAction`, and `GameEvent` are fully serializable (`kotlinx.serialization`).

## Configurable Board Layout
All outer-loop coordinates, movement direction (`COUNTER_CLOCKWISE` / `CLOCKWISE`), X-marked safe squares, player-exclusive inner routes, and home waiting slots are defined in:
`app/src/main/java/com/chhari/game/board/BoardRouteConfig.kt`

See [`docs/BOARD_ROUTE_NOTES.md`](docs/BOARD_ROUTE_NOTES.md) for details on customizing the layout to match any specific village reference diagram.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

The installable APK is published in the repository's **GitHub Releases** page.
