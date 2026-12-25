# Pourly

A precision, offline-first water-sorting logic puzzle game built natively for Android with **Kotlin** and **Jetpack Compose**.

Pourly combines 5,500 deterministically generated puzzles with laminar lip-pivot pouring physics, real-time procedural crystal-glass & water audio synthesis, customizable tube designs and liquid palettes, celebratory level-complete particle effects, and rewarded video monetization powered by **Unity Ads**.

For full product specifications and design rules, see [`PRD.md`](PRD.md).

---

## Key Features

- **5,500 Deterministic Levels:** Solver-verified puzzles across 8 escalating difficulty tiers (`Hard Start` through `Insane`), with boss and milestone levels (`100`, `450`, `1200`, `2400`, `3800`, `5500`).
- **Tactile Gameplay & Physics:**
  - Strictly **8 liquid colors**, **5 segments per bottle**, and a responsive **2-row board (`6+5`, expandable up to `13` bottles)** across phones, foldables, and tablets.
  - 4-phase lip-pivot-locked laminar pouring animation with volume-preserving multi-layer gravity leveling.
  - Smart hint solver with animated `FROM` (amber) / `TO` (green) guidance overlay.
- **Theme Studio (`ThemePickerSheet`):**
  - **5 Tube Designs:** Lab Glass, Sea Frost, Prism Gold, Obsidian, and Rose Copper.
  - **5 Liquid Palettes (8 distinct colors each):** Classic, Macaron, Neon Glow, Jewel Reef, and Autumn.
  - Live 3-bottle preview synced across the Splash screen, Home hero trio, Gameplay bottles, pouring streams, and celebration particles.
  - **Dark Mode** default with Light and System options, plus `Gradient Grid` and `Flask Pattern` backdrops.
- **Celebratory Particle Effects:** Frame-rate-independent damped physics overlay with shockwave rings, tumbling foil confetti ribbons, glossy liquid droplets, diamond shards, twinkling star sparkles, and rising glass bubbles (with bonus golden waves on milestone levels).
- **Procedural Audio & Haptics:** Real-time 44.1 kHz 16-bit PCM synthesis (`PourlyDsp`) with zero external audio assets—includes biquad-filtered water/bubble cues, harmonic cork-seal chimes, and `Calm Audio` mode.
- **Unity Ads Rewarded Integration:** Strictly gated rewarded video placements for **Hint**, **Auto-Fill**, **Tube+1**, and **Skip**—rewards are granted only after `UnityAdsShowCompletionState.COMPLETED`, with pre-flight solver validation so players never watch an ad for a dead-end move.
- **Offline-First Persistence:** Full progress, move history, and active board resume saved locally via **Room**, with appearance, audio, accessibility, and profile preferences saved in **DataStore**.
- **Accessibility:** Color Symbols (`colorblindMode`), Reduce Motion (also respects system animator scale), Calm Audio & Clean Finish, `48.dp+` touch targets, TalkBack semantics, and keyboard shortcuts (`Z`/`Backspace`, `R`, `H`, `Esc`, `1`–`9`).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin `2.4.21` |
| UI | Jetpack Compose (BOM `2026.06.01`), Material 3 |
| Architecture | MVVM (`ViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) |
| Persistence | Room `2.7.0` (`pourly_offline.db`), DataStore Preferences `1.1.7` |
| Async | Kotlin Coroutines & Flow `1.10.2` |
| Ads | Unity Ads SDK `4.22.0` |
| Testing | JUnit 4, Robolectric `4.16.1`, Coroutines Test |
| Android SDK | `minSdk 24`, `targetSdk 37`, `compileSdk 37` |

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt               # Edge-to-edge host, navigation, Unity Ads trigger
├── audio/
│   ├── PourlyDsp.kt              # Procedural PCM synthesis & biquad/bubble DSP
│   ├── PourlyAudioEngine.kt      # AudioTrack playback & audio focus management
│   └── HapticsController.kt      # Tactile feedback cues
├── data/
│   ├── local/
│   │   ├── PourlyDatabase.kt     # Room schema, DAOs, JSON board codec
│   │   └── SettingsRepository.kt # DataStore preferences, profile & counters
│   └── repository/
│       └── ProgressRepository.kt # Unified progress & active board persistence
├── domain/
│   ├── engine/                   # GameTypes, GameRules, LevelGenerator, PuzzleSolver, RNG
│   ├── merge/                    # ProgressMerge utilities
│   └── physics/                  # PourGeometry & ActivePourAnim
├── unityads/
│   ├── UnityAdsConfig.kt         # BuildConfig-backed config & UnityRewardGuard
│   └── UnityAdsManager.kt        # SDK init, preloading, rewarded ad flow
└── ui/
    ├── PourlyViewModel.kt        # Central state machine & game logic orchestration
    ├── components/               # GlassBottleCanvas, GlossyBlueButton, PourlyBackdrop, AvatarBadge
    ├── game/                     # GameScreen, GameDialogs, HintOverlay, CelebrationParticles
    ├── home/                     # HomeScreen
    ├── profile/                  # ProfileSheet
    ├── settings/                 # SettingsSheet, ThemePickerSheet
    ├── splash/                   # Animated SplashScreen
    └── theme/                    # Color, Typography, Theme
```

---

## Unity Ads Configuration

Unity Ads credentials are injected via `BuildConfig` from `gradle.properties` (or `-P` Gradle flags / environment variables):

```properties
UNITY_GAME_ID=5764788
UNITY_REWARDED_PLACEMENT_ID=Rewarded_Android
UNITY_TEST_MODE=true
```

- When unset, `app/build.gradle.kts` defaults to Unity's official Android test Game ID (`14851`) and placement (`rewardedVideo`) with `UNITY_TEST_MODE=true`.
- **Before releasing to production**, set `UNITY_TEST_MODE=false` and verify rewarded ad fill on physical Android devices.
- ProGuard keep rules for Unity Ads are included in `app/proguard-rules.pro`.

---

## Build & Test Commands

Run from the project root:

```bash
# Compile debug APK
./gradlew :app:assembleDebug

# Run all local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest

# Run specific test suites
./gradlew :app:testDebugUnitTest --tests com.example.PourlyEngineTest
./gradlew :app:testDebugUnitTest --tests com.example.HintSystemTest
./gradlew :app:testDebugUnitTest --tests com.example.PourlyAudioDspTest
./gradlew :app:testDebugUnitTest --tests com.example.UnityAdsManagerTest
./gradlew :app:testDebugUnitTest --tests com.example.CelebrationParticlesTest
./gradlew :app:testDebugUnitTest --tests com.example.ThemeCustomizationTest
```

---

## Permissions & Security

- Manifest declares only install-time permissions: `VIBRATE`, `INTERNET`, and `ACCESS_NETWORK_STATE` (no runtime dangerous permissions required).
- `android:usesCleartextTraffic="false"` is enforced.
- Do not hardcode API keys or signing secrets in source files.

---

## Notes

- On cloud/streaming emulators, Android System WebView (initialized internally by Unity Ads) may log `E/chromium: variations_seed_loader.cc(37) Seed missing signature.`. This is a non-fatal OS WebView startup message and does not affect gameplay, audio, particles, or ad behavior.
