# Product Requirements Document (PRD) — Pourly

**Version:** 1.0 (Current Production Baseline)  
**Platform:** Android (`minSdk 24`, `targetSdk 37`, `compileSdk 37`)  
**Application ID:** `com.aistudio.pourly.kxmpzq`  
**Tech Stack:** Kotlin `2.4.21`, Jetpack Compose (BOM `2026.06.01`), Material 3, Room `2.7.0`, DataStore Preferences `1.1.7`, Coroutines/Flow, Unity Ads SDK `4.22.0`  
**Architecture:** MVVM + Offline-First Repository Layer

---

## 1. Product Overview & Vision

**Pourly** is a precision, offline-first water-sorting logic puzzle game built natively for Android. It combines deterministic, high-difficulty puzzles with physically inspired laminar pouring animations, procedural crystal-glass & water audio synthesis, visual theme customization, celebratory victory particle effects, and rewarded video monetization via Unity Ads.

### Product Principles
- **Clarity & Craft:** Tactile glass bottles, high-contrast liquids, crisp typography (Poppins), and Dark Mode by default.
- **Fair Challenge:** Every generated puzzle is deterministically seeded and solver-verified; players never watch a rewarded ad for a dead-end Hint or Auto-Fill.
- **Instant, Offline-First Play:** Full core gameplay, customization, and progress saving work offline without requiring sign-in.
- **Restrained UX:** Clean home screen, distraction-free HUD (no move counters), and generous touch targets (`48.dp+`) with accessible options.

---

## 2. Target Audience & Accessibility
- **Primary Audience:** Casual-to-hardcore mobile puzzle players who enjoy tactile sorting games with escalating logic depth.
- **Accessibility Support:**
  - **Color Symbols (`colorblindMode`):** Renders unique geometric Unicode symbols (`●`, `▲`, `◆`, `★`, `■`, `≡`, `✚`, `♥`) inside every liquid segment.
  - **Reduce Motion (`reducedMotion` + system animator scale):** Skips tilting pour animations, celebration bursts, and spring transitions while keeping gameplay fully functional.
  - **Calm Audio & Clean Finish (`relaxMode`):** Uses softer glass chimes and hides star ratings on the Level Complete dialog.
  - **Adaptive Layout & Touch Targets:** Scales dynamically across phones, foldables, and tablets using `BoxWithConstraints` and `widthIn(max = ...)`, enforcing `48.dp+` interactive targets, `contentDescription` semantics, keyboard shortcuts (`Z`/`Backspace`, `R`, `H`, `Esc`, `1`–`9`), and readable button typography (`14.sp–19.sp`).

---

## 3. Core Gameplay Specification

### 3.1 Puzzle Rules & Constants
| Constant | Value | Description |
| :--- | :--- | :--- |
| Bottle Capacity | `5` segments | Vertical capacity per glass bottle |
| Liquid Colors | `8` distinct colors | Strictly 8 unique colors across every palette |
| Empty Bottles | `3` fixed | Starting empty helper bottles |
| Base Board Size | `11` bottles | Displayed in **2 aligned rows: 6 top, 5 bottom** |
| Max Extra Tubes | `2` per level | Expandable up to `13` bottles (`6+6` or `7+6`) |
| Campaign Size | `5,500` levels | Deterministic, solver-backed levels |
| Milestone Levels | `100, 450, 1200, 2400, 3800, 5500` | Trigger enriched gold celebration effects |
| Undo History Cap | `120` moves | Per-level move stack |
| Starting Boosters | Undo `5`, Hint `5`, Skip `3`, Faucet `3` | Capped at `99` |

### 3.2 Difficulty Progression
| Tier | Levels | HUD Subtitle | Boss Cadence |
| :--- | :--- | :--- | :--- |
| Hard Start | `1–10` | Hidden | Every 10 levels |
| Tactical | `11–30` | Hidden | Every 10 levels |
| Brutal | `31–60` | Hidden | Every 10 levels |
| Hard | `61–450` | Shown | Every 25 levels |
| Very Hard | `451–1200` | Shown | Every 25 levels |
| Expert | `1201–2400` | Shown | Every 25 levels |
| Master | `2401–3800` | Shown | Every 20 levels |
| Insane | `3801+` | Shown | Every 20 levels |

### 3.3 Core Interaction Loop
1. **Select Source:** Tap a non-empty, unsolved bottle to lift it with a spring animation and glass-tap SFX.
2. **Select Target:** Tap a compatible target bottle (empty or matching top color with available space) to initiate a **4-phase lip-pivot-locked laminar pour** (Approach → Pour → Taper → Return) with area-preserving multi-layer gravity leveling.
3. **Invalid Tap / Switch:** Tapping an invalid empty/full bottle shakes it with invalid SFX/haptic; tapping another valid non-empty bottle smoothly switches selection.
4. **Bottle Completion:** Filling a bottle with 5 matching segments drops a material-matched cork with a checkmark badge on top, flashes the glass, and plays an ascending harmonic chime.
5. **Level Completion:** Solving all bottles plays a victory chime/haptic, persists progress immediately, runs a **780 ms edge-to-edge particle burst** over the completed bottles (input locked), and then presents the **Level Complete** dialog with continuous full-screen fireworks and ambient shimmer.

### 3.4 Puzzle Solver & Hint Guidance
- Backed by `PuzzleSolver` running asynchronously on `Dispatchers.Default` with stored-solution fallback.
- **Hint Overlay:** Highlights source bottle (**amber**, `FROM`) and target bottle (**green**, `TO`) with a pulsing halo and curved directional arc.
- Re-tapping Hint while a valid hint is active reminds the player without triggering another ad.

---

## 4. Screens & User Flows

### 4.1 Animated Splash Screen
- Edge-to-edge animated pouring-flask duo using the active **Tube Design** and **Liquid Palette** (cork seals on arrival), Poppins wordmark, tap-to-skip, and Reduce Motion support.

### 4.2 Home Screen
- **Simplified layout:**
  - Top-left: Circular player avatar button (opens **Profile Sheet**).
  - Top-right: Glossy circular Settings button (opens **Settings Sheet**).
  - Center: Floating hero trio of rendered glass bottles reflecting the active Tube Design and Liquid Palette, grounded contact shadow, and **Pourly** wordmark (no level pill below title).
  - Primary CTA: Glossy blue **Play** / **Continue** pill (`19.sp`).
  - No Levels list, Daily banner, How-to-Play, or Login banner.

### 4.3 Gameplay Screen
- **Top Header:** Glossy circular **Back** and **Settings** buttons (left), optically centered **`LEVEL N`** title with optional tier/boss subtitle (no move counts), and glossy circular **Restart** button (right).
- **Sub-Header Row:** Glossy blue **Themes** pill (left, opens Theme Studio live mid-game) and **Skip** pill with `AD` badge (right, Unity rewarded).
- **Center Stage:** Responsive 2-row glass bottle grid (`6+5`, balancing cleanly to `6+6` / `7+6` when extra tubes are added), laminar pouring overlay, hint arrow overlay, toast feedback pill, and non-blocking **`Loading ad…`** pill indicator.
- **Bottom Action Dock:** 4 large glossy blue buttons (`Undo` with count badge, `Hint` with `AD` badge, `Auto-Fill` with `AD` badge, `Tube+1` with `AD` badge).

### 4.4 Level Complete Dialog
- Edge-to-edge transparent `Dialog` window hosting multi-wave celebratory particles (radial burst, staggered side confetti cannons, top sprinkle, shockwave rings, glow pulse, and looping ambient bubbles/stars).
- Card contents: Level/Milestone badge, **Level Complete** heading, animated 3-star rating (hidden in Calm Mode), glossy **Next Level** primary button, **Home**, and **Replay** buttons.
- Explicitly excludes move counts and a "Levels" button.

### 4.5 Theme Studio Sheet (`ThemePickerSheet`)
- Accessible from the in-game **Themes** button and the **Tubes & Colors** preview card in Settings.
- **Live Preview Card:** 3 real glass bottles updating instantaneously with selected Tube Design, Liquid Palette, Dark/Light Mode, and Color Symbols.
- **5 Handcrafted Tube Designs (`TubeSkin`):**
  1. `Lab Glass` — Clear borosilicate glass with warm cork.
  2. `Sea Frost` — Frosted teal-mist glass with seafoam cork and etched neck bands.
  3. `Prism Gold` — Gilded rim, diagonal prism facet cuts, golden cork.
  4. `Obsidian` — Smoked midnight-violet quartz with lilac-silver rim and vertical lab tick marks.
  5. `Rose Copper` — Pearlescent rose-gold glass with brushed copper stopper and iridescent shimmer.
- **5 Distinct 8-Color Liquid Palettes (`LiquidPalette`):**
  1. `Classic` — Crisp & vibrant (signature palette).
  2. `Macaron` — Soft candy pastels.
  3. `Neon Glow` — Electric arcade pop.
  4. `Jewel Reef` — Deep ocean gems.
  5. `Autumn` — Warm earthy tones.
- Active palette automatically drives bottles, tilted slabs, pour streams, Home hero trio, Splash animation, and celebration particles.

### 4.6 Settings Sheet
- **Appearance:** Theme (`Dark` default / `Light` / `System`), Backdrop (`Gradient Grid` / `Flask Pattern`), **Tubes & Colors** live preview card → opens Theme Studio.
- **Audio & Feedback:** Sound Effects toggle, Haptics toggle, Calm Audio & Clean Finish toggle.
- **Accessibility:** Color Symbols toggle, Reduce Motion toggle.
- **Progress:** Two-step inline **Reset Saved Progress** button with 4-second auto-disarm.

### 4.7 Save Progress Prompt & Player Profile Sheet
- **Save Progress Modal:** Shown only when an unsigned guest taps Home from gameplay or the Win dialog; offers Create Account, Login, or Continue Without Account.
- **Profile Sheet:** Editable username (up to 24 chars), 12 gradient avatars, optional server URL field for sync configuration, and offline-first status note.

---

## 5. Audio, Haptics & Visual Effects

### 5.1 Procedural Audio Engine (`PourlyAudioEngine` + `PourlyDsp`)
- Zero external audio assets; all SFX synthesized in real time as 16-bit PCM at `44.1 kHz` with RBJ biquad bandpass filtering, Minnaert bubble physics, damped shimmer echo, soft limiting, and click-free micro-fades.
- Dedicated cues: `GameStart`, `Select`, `Deselect`, `Pour` (fill-scaled), `Invalid`, `Undo`, `Restart`, `Hint`, `AutoFill`, `AddTube`, `Skip`, `BottleComplete` (ascending chain pitch), `Win`, and `Toggle`.
- Manages `AudioFocusRequest` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) and cleanly releases tracks on `ViewModel.onCleared()`.

### 5.2 Haptics (`HapticsController`)
- Distinct feedback for ticks, invalid moves, bottle completions, extra tubes, and level wins; respects user haptics toggle.

### 5.3 Celebratory Particle System (`CelebrationParticles`)
- Closed-form damped kinematics (drag + gravity + sine flutter) driven by a single monotonic `withFrameNanos` clock—100% frame-rate independent (60/90/120 Hz) with zero per-frame allocations and reusable `Path`.
- 5 silhouettes: `CONFETTI_RIBBON` (3D flip), `STAR_SPARKLE` (twinkling 4-point glow), `LIQUID_DROP` (velocity-aligned glossy teardrop), `GLASS_BUBBLE` (buoyant rising iridescent ring), and `DIAMOND_SHARD`.
- Milestone levels increase particle density, add extra golden accents, and fire an additional wave of side cannons and shockwave rings.

---

## 6. Monetization & Ad Integration (Unity Ads)

- **SDK:** `com.unity3d.ads:unity-ads:4.22.0` (AdMob/UMP completely removed).
- **Configuration (BuildConfig via `gradle.properties` / env vars):**
  - `UNITY_GAME_ID`: `5764788` (defaults to test ID `14851` when unset)
  - `UNITY_REWARDED_PLACEMENT_ID`: `Rewarded_Android` (defaults to `rewardedVideo` when using `14851`)
  - `UNITY_TEST_MODE`: `true` (must be set to `false` for production release)
- **Rewarded Placements:** `Hint`, `Auto-Fill`, `Tube+1`, and `Skip` (all mapped to `RewardedAction` enum so placements can be split per action later without UI changes).
- **Strict Reward Gating (`UnityRewardGuard`):** Rewards are granted **only** when Unity Ads returns `UnityAdsShowCompletionState.COMPLETED`. Dismissed/skipped, failed, or unsupported states show clear toast feedback without granting rewards or losing progress.
- **Pre-Flight Safety:** `prepareHint` and `prepareAutoFill` verify a valid move exists before showing an ad; `isRewardedAdInFlight` prevents duplicate launches; `Loading ad…` overlay communicates load wait state.
- **ProGuard:** Unity Ads keep rules configured in `app/proguard-rules.pro`.

---

## 7. Data Persistence & Technical Architecture

### 7.1 Local Storage
- **Room Database (`pourly_offline.db`, v1):**
  - `level_records` (`levelNumber` PK, `bestMoves`, `moveTarget`, `stars`, `completedAt`)
  - `daily_records` (`dateKey` PK, `moves`, `moveTarget`, `completedAt`)
  - `active_board` (`id=1` PK, `levelId`, `levelNumber`, `initialBottlesJson`, `bottlesJson`, `historyJson`, `moves`, `extraTubesUsed`, `savedAt`)
- **DataStore Preferences (`pourly_prefs`):**
  - Appearance: `theme_mode` (default `dark`), `backdrop_style` (`grid`), `tube_skin` (`classic`), `liquid_palette` (`classic`)
  - Preferences: `sound_enabled`, `haptics_enabled`, `relax_mode`, `colorblind_mode`, `reduced_motion`
  - Profile: `profile_username`, `profile_avatar_id`, `profile_signed_in`, `profile_email`, `profile_server_url`
  - Counters: `current_level`, `highest_unlocked`, `total_completed`, `total_hints_used`, `total_undos_used`, booster counts, `daily_streak`, `last_daily_date`

### 7.2 Permissions & Security
- Manifest permissions (install-time only, zero dangerous runtime permissions): `VIBRATE`, `INTERNET`, `ACCESS_NETWORK_STATE`.
- `android:usesCleartextTraffic="false"` enforced.
- No hardcoded secrets in Kotlin source; signing configs managed by the build pipeline.

### 7.3 Key Package Structure
- `com.example.domain.engine` — `GameTypes`, `GameRules`, `LevelGenerator`, `PuzzleSolver`, `DeterministicRng`
- `com.example.domain.physics` — `PourGeometry`, `ActivePourAnim`
- `com.example.domain.merge` — `ProgressMerge`
- `com.example.data.local` — `PourlyDatabase`, `SettingsRepository`
- `com.example.data.repository` — `ProgressRepository`
- `com.example.audio` — `PourlyDsp`, `PourlyAudioEngine`, `HapticsController`
- `com.example.unityads` — `UnityAdsConfig`, `UnityAdsManager`
- `com.example.ui` — `PourlyViewModel`, `home`, `game`, `settings`, `profile`, `splash`, `components`, `theme`

---

## 8. Quality Assurance & Current Test Coverage

Automated JVM/Robolectric tests (`./gradlew :app:testDebugUnitTest`):
- `PourlyEngineTest` — Core rules, pouring constraints, deterministic level validity.
- `HintSystemTest` — Solver hint accuracy and dead-end detection.
- `PourlyAudioDspTest` — Procedural synthesis sanity, clamping, and duration checks.
- `UnityAdsManagerTest` — Strict reward-completion gating and error handling.
- `CelebrationParticlesTest` — Multi-shape emission, milestone scaling, buoyant bubble physics, shockwave easing, and ambient wrapping.
- `ThemeCustomizationTest` — 5 unique tube skins, 5 palettes with strictly 8 distinct colors each, `CLASSIC` parity, safe fallbacks, and celebration palette integration.
- `ExampleRobolectricTest` — Android context/resource smoke test.

---

## 9. Known Limitations & Release Checklist
- **Production Release Gate:** Set `UNITY_TEST_MODE=false` in `gradle.properties` (or CI env override) before store publication and verify live fill with Unity Ads Game ID `5764788` / `Rewarded_Android` on physical devices.
- **Known Benign Emulator Log:** Android System WebView (initialized internally by Unity Ads) emits `E/chromium: variations_seed_loader.cc(37) Seed missing signature.` on cloud/streaming emulators; non-fatal and external to app code.
- **Optional Future Enhancements:**
  - Wire optional cloud backend sync using the existing `profile_server_url` and `ProgressMerge` utilities (or Firebase Auth/Firestore).
  - Split Unity rewarded placements per action (`Hint`, `Auto-Fill`, `Tube+1`, `Skip`) for granular eCPM reporting.
  - Surface Daily Challenge entry and Level Select (only if product requirements change from the current simplified Home flow).
  - Enable R8 minification (`isMinifyEnabled = true`) after verifying release ProGuard rules with Unity Ads on physical hardware.
