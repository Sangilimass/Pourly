# Pourly for Android — Product Requirements Document (PRD)

**Document Version:** 1.0  
**Target Parity:** Pourly Web v2.0.0  
**Date:** December 21, 2026  
**Platform:** Native Android (Kotlin + Jetpack Compose)  
**Target SDK:** Min SDK 26 (Android 8.0) · Compile / Target SDK 35 (Android 15)  

---

## 1. Product Vision & Goals

Pourly for Android brings the full **Pourly** water-sorting puzzle experience—exact deterministic levels, realistic laminar pouring physics, procedural sound synthesis, crisp glass-morphism visual design, and optional cloud account sync—to native Android phones, foldables, tablets, and Chromebooks.

### Core Goals
1. **100% Gameplay & Level Parity:** A player opening Level *N* on Android sees the exact same bottle layout, colors, and solver-verified target moves as Web v2.0.0.
2. **Offline-First Guest Experience:** All 5,500+ campaign levels (and Endless mode beyond 5,500) plus daily challenges work completely offline without requiring an account or login banner.
3. **60 / 120 Hz Native Pouring Animation:** Zero-jank Canvas/Compose animation matching the web app's 4-phase, lip-pivot-locked, gravity-leveling liquid physics.
4. **Seamless Cloud Sync (Optional):** Existing PostgreSQL accounts sync progress, streaks, boosters, avatars, usernames, and live in-progress boards losslessly between Web and Android.

### Non-Goals (Out of Scope for v1.0)
- Forced login, paywalls, energy timers, or interstitial ads.
- Multiplayer / real-time PvP or public leaderboards.
- Moving/renaming the existing web backend schema without backwards compatibility.

---

## 2. Target Audience & Core User Journeys

### Target Users
- **Logic puzzle enthusiasts** seeking genuinely extreme, deeply backtracking water-sort puzzles with zero filler or trivial levels.
- **Returning Pourly Web players** who want pocket offline play with automatic cross-device progress sync.
- **Accessibility-focused players** relying on colorblind symbols, reduced motion, haptics, and crisp Light/Dark contrast.

### Primary User Journeys
1. **Instant Guest Play:** Launch app → Tap **Play** → Immediately solve Level 1 (10 bottles: 8 full mixed + 2 empty) offline with zero sign-in prompts.
2. **Mid-Game Save Prompt (Guests Only):** Tap **Home** inside gameplay (or from Win dialog) → See friendly modal: *"Don't lose your progress! Create a free account to save your game and continue anytime."* with actions **Login**, **Create Account**, **Continue Without Account**.
3. **Account Signup & Guest Migration:** Sign up or log in with email/password → Local DataStore/Room progress and active board automatically merge losslessly with PostgreSQL (`max` unlocked level, best moves/stars per level, max boosters/streak, newest active board).
4. **Profile Customization:** Tap the top-left profile icon → Pick from 12 game-themed avatars, set username (2–24 chars), view current level & progress, or log out.
5. **Cross-Device Resume:** Play Level 451 on Web → Open Android → Session restores automatically and resumes Level 451 mid-board.
6. **Password Reset:** Request reset via Forgot Password → Deep-link via Android App Link (`/reset-password?token=...`) to set a new password and revoke existing sessions.

### Standing Product & UI Rules
- **Dark Mode** is the default theme; **Light Mode** maintains crisp contrast.
- **No `"Relaxing"` marketing copy** anywhere in the UI.
- **No move counts** displayed in the gameplay HUD or Win modal.
- **No `Levels` button** inside the Win modal (actions: `Next Level`, `Home`, `Replay`; Daily adds `Share Result` & `Classic`).
- **No `Levels`, `Daily`, `How to Play`, or `Tips` sections** added to the simplified home screen.
- **Homepage** displays top-left **Profile icon**, **Settings button**, and primary **Play** CTA.
- **Completed-bottle checkmark badge** renders on **top of the cork**.
- **No login banners** on homepage or during normal gameplay; Save Progress modal appears **only** when a guest navigates Home from gameplay.

---

## 3. Core Puzzle Engine & Parity Specification

### 3.1 Invariants (Every Level Including Level 1 & Daily Challenge)
| Parameter | Specification |
| --- | --- |
| Bottle capacity | `4` layers |
| Minimum colors | `8` (`MIN_COLORS = 8`) |
| Maximum colors | `18` (`COLOR_ORDER.length = 18`) |
| Fixed empty bottles | `2` (`FIXED_EMPTY_BOTTLES = 2`) |
| Minimum total bottles | `10` (8 full mixed + 2 empty) |
| Maximum base bottles | `20` (18 full mixed + 2 empty) |
| Extra `+1 Tube` boosters | Up to `2` per level (`MAX_EXTRA_TUBES = 2` → max `22` bottles rendered) |
| Initial fill invariant | Every non-empty starter bottle is **100% full** (4 layers); zero partial starter bottles; zero uniform monochrome starter bottles; zero adjacent matching pairs targeted (`trans ≈ 3.00 / color`) |
| Campaign count | `5,500` levels (`TOTAL_LEVELS = 5500`) + **Endless mode** (`5,501+`) |
| Solvability guarantee | 100% forward-verified legal solution witness stored at generation time |

### 3.2 Deterministic PRNG & Seed Parity
To generate bit-for-bit identical boards as Web v2.0.0, port these exact unsigned 32-bit functions into Kotlin (using `UInt` / `Int` bitwise math matching JS `Math.imul` and `>>> 0`):
- **Hash:** FNV-1a 32-bit (`2166136261u`, multiplier `16777619u`).
- **PRNG:** `mulberry32(seed)` (`+ 0x6d2b79f5`, shifts `15`, `7`, `14`, divide by `4294967296.0`).
- **Campaign seed namespace:** `pourly-v4-extreme-level-${levelNumber}`
- **Daily seed namespace:** `pourly-daily-v4-extreme-${yyyy-mm-dd}` (`14–18` colors, `16–20` bottles, always `2` empty).

### 3.3 18 Unique Liquid Colors & Accessibility Symbols
| # | ID | Name | Hex | Light Hex | Deep Hex | Symbol | Pattern | Text On Color |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `cobalt` | Cobalt | `#3A86FF` | `#73ACFF` | `#1D5CD1` | `●` | waves | `#FFFFFF` |
| 2 | `coral` | Coral | `#FF6B57` | `#FF9B8C` | `#CC3E2B` | `▲` | diagonal | `#FFFFFF` |
| 3 | `emerald` | Emerald | `#22C997` | `#63E3BA` | `#128F69` | `◆` | dots | `#0C2B22` |
| 4 | `amber` | Amber | `#FFC42E` | `#FFDC78` | `#CC8E00` | `★` | stripes | `#231C06` |
| 5 | `plum` | Plum | `#A16EFF` | `#C5A3FF` | `#6C3AD1` | `■` | grid | `#FFFFFF` |
| 6 | `teal` | Teal | `#27C3DB` | `#71DEEF` | `#128A9E` | `◇` | chevron | `#0A2930` |
| 7 | `tangerine` | Tangerine | `#FF9234` | `#FFB97A` | `#CC6208` | `✚` | plus | `#2B1605` |
| 8 | `rose` | Rose | `#F266A8` | `#FA9DC9` | `#BE3475` | `♥` | ring | `#FFFFFF` |
| 9 | `lime` | Lime | `#8CD136` | `#B6E673` | `#5B9616` | `▾` | triangle | `#192907` |
| 10 | `indigo` | Indigo | `#6470F5` | `#9BA3FF` | `#3A44C4` | `◈` | diamond | `#FFFFFF` |
| 11 | `crimson` | Crimson | `#E04861` | `#F08193` | `#A62339` | `✖` | cross | `#FFFFFF` |
| 12 | `bronze` | Bronze | `#B88454` | `#D8AD83` | `#82562C` | `≡` | bars | `#24160A` |
| 13 | `magenta` | Magenta | `#C428A8` | `#E666CE` | `#8C1275` | `⬣` | ring | `#FFFFFF` |
| 14 | `forest` | Forest | `#2E7D32` | `#59A85E` | `#1B521E` | `♣` | diagonal | `#FFFFFF` |
| 15 | `slate` | Slate | `#7B8DA6` | `#A8B7CC` | `#52637D` | `◎` | dots | `#FFFFFF` |
| 16 | `maroon` | Maroon | `#8C2438` | `#B84F63` | `#5E1221` | `✦` | diamond | `#FFFFFF` |
| 17 | `olive` | Olive | `#8F8C26` | `#C2BE56` | `#5D5B12` | `◐` | stripes | `#FFFFFF` |
| 18 | `navy` | Navy | `#1E3A73` | `#466AB0` | `#0F214A` | `⬟` | chevron | `#FFFFFF` |

### 3.4 Difficulty Tier Progression (8 Tiers)
| Tier ID | Label | Levels | Colors (Bottles) | `minTransPerColor` | `minExplored` | `maxNodes` | Boss Cadence |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `beginner` | Hard Start | `1–10` | `8–10` (`10–12`) | `2.85` | `55 + 8L` | `4,500` | L10 |
| `easy` | Tactical | `11–30` | `10–12` (`12–14`) | `2.85` | `110 + 5(L-10)` | `5,000` | every 10 |
| `intermediate` | Brutal | `31–60` | `12–14` (`14–16`) | `2.88` | `180 + 6(L-30)` | `5,500` | every 10 |
| `hard` | Hard | `61–450` | `13–16` (`15–18`) | `2.88` | `240–380` (boss `380`) | `6,000` | every 25 |
| `very-hard` | Very Hard | `451–1,200` | `15–17` (`17–19`) | `2.90` | `340–500` (boss `520`) | `6,500` | every 25 |
| `expert` | Expert | `1,201–2,400` | `16–18` (`18–20`) | `2.90` | `450–610` (boss `680`) | `7,000` | every 25 |
| `master` | Master | `2,401–3,800` | `17–18` (`19–20`) | `2.92` | `580` (boss `820`) | `7,500` | every 20 |
| `insane` | Insane | `3,801–5,500+` | `18` (`20`) | `2.92` | `680` (boss `950`) | `8,000` | every 20 |

*Note: Tier subtitle label appears under `LEVEL N` on gameplay HUD for `hard`, `very-hard`, `expert`, `master`, and `insane`. Level milestones occur at `100`, `450`, `1,200`, `2,400`, `3,800`, and `5,500`.*

### 3.5 Generation & Solver Architecture
- Run generation and hint solving off the main thread (`Dispatchers.Default`).
- **Candidate construction (`buildExtremeRainbowBottles`):** Fill pool with `capacity` copies of each color → Fisher-Yates shuffle → 4 passes of cross-bottle swaps eliminating adjacent matching layers (creates asymmetric buried depth instead of unzippable symmetric Latin rectangles) → reject any uniform monochrome tube → append `2` empty tubes.
- **Validation solver (`fastSolve`):** Compact 5-bit-per-color `IntArray` canonical state packing (supports up to 31 colors), symmetry pruning (only pour into first empty tube, never touch solved monochrome bottles, skip futile uniform-to-uniform transfers), `topFreq` uncover bonus (`-8`).
- **Fallback chain:** Up to `maxAttempts` candidates → `buildInvertibleFullFallback` (reverse-scramble + partial-tube packer + forward legality verification) → wide-budget Weighted A* (`findSolution`, `maxNodes = 25000`, `weight = 4.5`) → emergency invertible fallback.
- **Hint system (`getHint`):** Return stored `level.solution[0]` in 0 ms on untouched boards; otherwise run `fastSolve` (`maxNodes ≤ 12,000`) → Weighted A* (`maxNodes = 15,000`, `weight = 2.6`) → high-weight fallback (`maxNodes = 25,000`, `weight = 6.0`) → best pruned move or dead-end signal.

### 3.6 Boosters & Star Rating
- **Starting / default counts:** `hintsRemaining = 7`, `skipsRemaining = 3`, `faucetsRemaining = 3`.
- **Extra tube booster (`+1 Tube`):** Max `2` empty tubes added per level (no global token cap).
- **Refill Boosters:** Free ad-free refill button available when tokens run low (`hints < 3`, `faucets < 1`, or `skips < 1`) or when tapping a depleted booster.
- **Star formula:**
  - `3 stars`: `moves <= moveTarget`
  - `2 stars`: `moves <= ceil(moveTarget * 1.45) + 2`
  - `1 star`: otherwise

---

## 4. Visual Design, Layout & Pouring Animation

### 4.1 Design Tokens (Theme Parity)
| Token | Dark Mode (Default) | Light Mode |
| --- | --- | --- |
| Background Canvas | `#0B1020` | `#E9EDF7` |
| Surface | `#131A2F` | `#FFFFFF` |
| Elevated | `#1D2642` | `#DFE5F3` |
| Primary Ink | `#F2F5FC` | `#171C30` |
| Secondary Ink | `#9EAAC8` | `#434C68` |
| Accent Primary | `#7C73FF` (hover `#9088FF`) | `#5548D6` (hover `#4639C2`) |
| Accent Secondary (Coral) | `#FF8A75` | `#C64C32` |
| Success | `#2FD4A0` | `#167558` |
| Error / Danger | `#F27285` | `#BA364A` |
| Border Subtle | `#253052` | `#C6CFE6` |
| Glass Rim | `rgba(198,212,248,0.36)` | `rgba(54,68,114,0.56)` |
| Ambient Stage BG | `#080C18` + soft radial glows | `#E9EDF7` + soft radial glows |

- **Typography:** `Poppins` (bundled `.ttf` / downloadable Google Font) with tabular numerals (`tnum`) for level labels, streak, and booster counts.
- **Backdrops:** `Gradient Grid` (44dp radial-masked grid + soft corner glows) and `Flask Pattern` (96dp repeating diagonal rotated flask watermark).
- **Tube Skins:**
  - `classic` — **Lab Glass**: clear borosilicate walls, rim `rgba(200,214,245,0.36)`, cork `#C9986B`.
  - `frost` — **Sea Frost**: satin finish, rim `rgba(56,152,168,0.72)`, cork `#56C4A6`.
  - `crystal` — **Prism Gold**: faceted highlights, rim `rgba(214,154,42,0.78)`, cork `#E5B24C`.
- **Completed Bottle Seal:** Animated cork drops into neck with **checkmark badge positioned on top of the cork**, plus subtle flash halo (`550 ms`).
- **Invalid Move Shake:** `±4dp` horizontal micro-shake (`280 ms`).

### 4.2 Responsive Layout & Uniform Large-Screen Sizing
| Form Factor | Window Class | Layout Rule |
| --- | --- | --- |
| **Phones (Portrait)** | Compact (`< 600dp`) | `≤ 5` bottles: 1 row · `6–12`: 2 rows (`5+5`, `6+6`) · `13–18`: 3 rows · `19–22`: 4 balanced rows (`5+5+5+5`, `6+6+5+5`). Skip pill sits in compact sub-bar beneath top bar. |
| **Tablets (Portrait)** | Medium (`600–839dp`) | Stage max `760×860dp`; `≤ 6`: 1 row · `7–16`: 2 rows · `17–22`: 3 rows. |
| **Tablets (Landscape) / Foldables / Desktop / Chromebook** | Expanded (`≥ 840dp`) | **Uniform `2×11` Envelope:** Every level (10 to 22 bottles) computes identical bottle dimensions solely from viewport & worst-case `2 rows × 11 cols`, preventing jumping sizes between levels. Target height `264dp`, aspect ratio `0.352` (`80:220`), row gap `24dp`, col gap `20dp` (`≥1280dp`) / `16dp` (`<1280dp`), lift headroom `36dp`, min height `108dp`. Skip moves inline into top bar. |

### 4.3 Realistic 4-Phase Pouring Physics (Compose `Canvas` / `DrawScope`)
Port exact geometry from `lib/pour-geometry.ts` using reference bottle box `80 × 220`:
- **Pivot:** `(0.50W, 0.18H)`
- **Pouring lips:** Right `(64, 18)` / Left `(16, 18)`
- **Interior cavity:** `X: 13..67`, `Y: 36..204`
- **Hover target:** Lip hovers `max(26dp, 0.195 × H)` above destination rim with horizontal offset `∓0.26 × W` toward the destination mouth.
- **Tilt angles:** `absStart = 48° + (1 - startFill) × 14°`; `absEnd = min(67°, max(absStart + 5°, 54° + (1 - endFill) × 13°))`.
- **Stream width:** `mouthWidth = clamp(W × 0.132, 5.5, 12.0)`, `impactWidth = mouthWidth × 0.86`.
- **Gravity clipping:** World-horizontal half-plane polygon rotated by `-tiltDeg` inside `clipPath` so source liquid remains physically level with gravity throughout the pour.
- **Tapered laminar ribbon:** 24-segment quadratic Bézier ribbon with de Casteljau subdivision and trailing `tailPinch` (`0 → 1`) during detach.
- **Exact 4-Phase Timing:**
  1. `approach`: `250 ms` (`easeOutCubic`)
  2. `pour`: `280 + amount × 155 ms` (`easeInOutSine`) — synchronized source drain, destination rise, and stream tracking live surface Y
  3. `taper`: `140 ms` — tail detaches smoothly without blunt edge
  4. `return`: `270 ms` (`easeInOutCubic`) — bottle glides upright
- **Performance rule:** Drive per-frame transforms, clip paths, and stream geometry via Compose `Animatable` / `withFrameNanos` inside a dedicated `drawWithCache` / `graphicsLayer` phase—**zero full-board recompositions** during pouring.

---

## 5. Audio, Haptics & Accessibility

### 5.1 Procedural PCM Audio Engine (Zero External Audio Assets)
Synthesize audio in Kotlin (`AudioTrack` PCM 16-bit 44.1 kHz or `Oboe`/`SoundPool` pre-rendered buffers at app startup) matching `lib/audio.ts`:
- **Bus:** Master gain (`0.9`) → dynamics limiter/compressor (`-16 dB`, ratio `4:1`) + algorithmic warm room reverb (`0.72 s` low-pass filtered impulse, wet send `0.24`).
- **Glass tap & select:** Pink-noise fingertip transient (`bandpass`, `Q=6`) + borosilicate sine partials (`1.0`, `2.756`, `5.404`) pitch-scaled by fill ratio (`1040→620 Hz` standard, `880→520 Hz` Relax Mode).
- **Deselect:** Warm sine drop (`0.36×` glass pitch down to `0.62×` over `85 ms`).
- **Pouring:** Bandpass-filtered pink-noise stream sweep (`520→2600 Hz`) + Minnaert bubble glugs (`285 Hz` base rising with destination fill) + settling droplet plink (`740–1850 Hz`).
- **Invalid move:** Low woody knock (`148→76 Hz` sine + `290 Hz` bandpass noise).
- **Undo:** Descending bandpass water swoosh (`1450→420 Hz`) + glass glide (`520→310 Hz`).
- **Restart:** Descending 3-note glass harp (`G5-E5-C5` standard / `D5-B4-G4` Relax Mode).
- **Hint:** Two-note celesta sparkle (`G5-D6` standard / `E5-B5` Relax Mode).
- **Bottle complete:** Cork pop (`195→540 Hz` + `1400 Hz` puff) + marimba root stepping **`C4 (261.63) → D4 (293.66) → E4 (329.63) → G4 (392.00 Hz)`** + ascending chord chime.
- **Level win:** `Cmaj9` crystalline arpeggio (or `Gmaj9` in Relax Mode) + sparkling droplet tail.
- **Toggle click:** Crisp `760/540 Hz` tick (`620/440 Hz` Relax Mode).
- **Audio focus:** Properly handle `AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` and mute cleanly on phone calls / hardware silent switch.

### 5.2 Haptics (`VibrationEffect`)
- Select / hint / toggle: crisp `14 ms` tick (`EFFECT_TICK`).
- Extra tube: `18 ms`.
- Invalid move: double pulse `[18, 18] ms`.
- Bottle complete: `[18, 28] ms`.
- Level win: celebratory `[30, 45, 50] ms`.
- Guard behind API checks & user `hapticsEnabled` toggle.

### 5.3 Accessibility
- **Color Symbols mode:** Renders each color's unique Unicode/vector glyph on every liquid layer with high-contrast `textOnColor`.
- **Reduce Motion mode:** Skips pouring tilt/stream interpolation and confetti; honors system `ANIMATOR_DURATION_SCALE == 0`.
- **TalkBack semantics:** Every bottle announces its index, contents bottom-to-top, fill ratio, selection state, and completion status (`"Bottle 3, 2 Cobalt on top of 2 Amber, 4 of 4 full"`).
- Minimum touch targets `48×48dp` for toolbar controls; full keyboard/D-pad support (`Z`/`Backspace` undo, `R` restart, `H` hint, `1–9` select bottle, `Esc` deselect) on Chromebooks & tablets.

---

## 6. Settings, Profiles & Avatars

### 6.1 User Settings (`DataStore<Preferences>`)
- `theme`: `light | dark | system` (default: `dark`)
- `backdropStyle`: `grid | flasks` (default: `grid`)
- `tubeSkin`: `classic | frost | crystal` (default: `classic`)
- `soundEnabled`: `true`
- `hapticsEnabled`: `true`
- `relaxMode`: `false` (calmer sounds, hides star ratings/move targets)
- `colorblindMode`: `false`
- `reducedMotion`: `false`
- `showMoveCount`: `true` (stored for parity; HUD hides move count by standing design rule)
- **Reset saved progress** with inline 2-step confirmation.

### 6.2 12 Game-Themed Player Avatars
| ID | Label | Icon | Gradient |
| --- | --- | --- | --- |
| `cobalt-drop` *(default)* | Cobalt Drop | droplets | `#6EA8FF → #3E63F5 → #23339B` |
| `coral-flask` | Coral Flask | flask-conical | `#FF9E88 → #F15B4C → #B52B34` |
| `emerald-potion` | Emerald Vial | beaker | `#67F0C4 → #1DBB89 → #0E6E58` |
| `amber-spark` | Amber Spark | sparkles | `#FFE07A → #F4A825 → #BD630D` |
| `violet-mist` | Violet Mist | zap | `#C7A4FF → #7C5CF6 → #4829A8` |
| `aqua-prism` | Aqua Prism | gem | `#7FF4FF → #24B8D4 → #0E678A` |
| `ruby-flame` | Ruby Pour | flame | `#FF8FB8 → #E03F7D → #8F1B4A` |
| `mint-leaf` | Lime Dew | leaf | `#C6F77B → #65C430 → #2F7A1C` |
| `indigo-moon` | Indigo Moon | moon | `#98A5FF → #525BE6 → #242670` |
| `sunset-wave` | Sunset Wave | waves | `#FFB56B → #F26B5B → #9A37B5` |
| `prism-star` | Prism Star | star | `#8EF1F9 → #7C73FF → #E25EC6` |
| `crystal-crown` | Master Crown | crown | `#FFF0A8 → #E8B130 → #9E5E10` |

---

## 7. Backend API, Database Schema & Offline Sync

### 7.1 PostgreSQL Schema (Shared with Web — Zero Destructive Changes)
Existing Cloud SQL PostgreSQL tables (`us-west1`):
- `users`: `id (uuid PK)`, `email (unique)`, `password_hash (scrypt$salt$hash)`, `username`, `avatar_id`, `profile_completed`, `created_at`, `updated_at`
- `sessions`: `id (uuid PK)`, `user_id (FK cascade)`, `token_hash (SHA-256 unique)`, `expires_at (30 days)`, `created_at`, `last_seen_at`
- `password_reset_tokens`: `id (uuid PK)`, `user_id (FK cascade)`, `token_hash (SHA-256 unique)`, `expires_at (30 min)`, `used_at`, `created_at`
- `player_progress`: `user_id (uuid PK/FK cascade)`, `current_level`, `highest_unlocked`, `total_completed`, `total_hints_used`, `total_undos_used`, `hints_remaining (7)`, `skips_remaining (3)`, `faucets_remaining (3)`, `daily_streak`, `last_daily_date`, `levels_json (jsonb)`, `daily_history_json (jsonb)`, `active_board_json (jsonb)`, `updated_at`

### 7.2 REST API Contract (Existing `/api/*` Endpoints)
| Method & Path | Purpose | Key Payload / Response |
| --- | --- | --- |
| `POST /api/auth/signup` | Create account + migrate guest progress | `{ email, password, username?, avatarId?, guestProgress?, guestActiveBoard? }` → `201 { user, progress, activeBoard }` |
| `POST /api/auth/login` | Sign in + merge guest progress | `{ email, password, guestProgress?, guestActiveBoard? }` → `200 { user, progress, activeBoard }` |
| `POST /api/auth/logout` | Revoke session | `200` + clears session cookie |
| `GET /api/auth/me` | Restore session & cloud state | `200 { user, progress, activeBoard }` (or `{ user: null }`) |
| `POST /api/auth/forgot-password` | Request 30-min reset link | `{ email }` → `200 { ok, message }` *(add email delivery for prod)* |
| `POST /api/auth/reset-password` | Consume reset token & set new password | `{ token, password }` → `200` |
| `PATCH /api/profile` | Update username & avatar | `{ username, avatarId }` → `200 { user }` |
| `GET /api/progress` | Fetch saved player progress | `200 { progress, activeBoard }` |
| `PUT /api/progress` | Upsert progress & active board (debounced `550 ms`) | `{ progress, activeBoard }` → `200 { ok, progress, activeBoard }` |

### 7.3 Security Requirements
- **Session transport on Android:** Backwards-compatible support for either encrypted persistent `CookieJar` storing `pourly_session` (`EncryptedSharedPreferences` / Android Keystore) or additive `Authorization: Bearer <token>` header support on the server (see Open Decisions §10).
- **Password hashing:** Server-side per-user salted `scrypt` (`N=16384, r=8, p=1, keyLen=64`) with constant-time comparison; client never hashes or stores plaintext passwords.
- **Validation parity:** Email (`5–254`), password (`8–128`), username (`2–24`, `^[a-zA-Z0-9][a-zA-Z0-9 _.-]*$`), avatar in 12 allowed IDs, boards ≤ `24` tubes × `8` layers, history capped at last `120` moves, level map capped at `6,000`, daily history capped at `1,500`.
- **Network security:** HTTPS-only (`android:usesCleartextTraffic="false"` in release), optional certificate pinning, ProGuard/R8 shrinking enabled.
- **Play Store compliance:** Account deletion option in Profile panel (`DELETE /api/account` addition recommended before Play submission) and privacy policy link.

### 7.4 Offline-First Sync Strategy
- **Local storage:** Room database (level records, daily history, active board snapshot) + DataStore (settings).
- **Board hydration guard:** Restore saved active board only if `saved.levelId == level.id`, `saved.initialBottles.size == level.bottles.size`, and `saved.bottles.size >= level.bottles.size`.
- **Lossless merge (`mergePlayerProgress`):**
  - `levels`: union; keep `min(bestMoves)`, `min(moveTarget)`, `max(stars)`, earliest `completedAt`.
  - `dailyHistory`: union; keep `min(moves)`, `min(moveTarget)`, earliest `completedAt`.
  - `highestUnlocked`, `currentLevel`, `dailyStreak`, `hintsRemaining`, `skipsRemaining`, `faucetsRemaining`: `max` (boosters clamped `0..99`).
  - `activeBoard`: keep record with newer `savedAt` ISO timestamp.
- **Background flush:** Debounce writes (`550 ms`), retry pending dirty state via `WorkManager` with `NetworkType.CONNECTED` and exponential backoff, and flush on `ON_STOP` lifecycle event.

---

## 8. Android Architecture & Recommended Stack

```text
app/
├── data/
│   ├── local/         # Room DB (levels, dailies, activeBoard) + DataStore (settings)
│   ├── remote/        # Ktor / Retrofit API client + CookieJar/Bearer interceptor
│   └── repository/    # ProgressRepository, AuthRepository, SettingsRepository
├── domain/
│   ├── engine/        # Pure Kotlin: Types, Rules, Solver (fastSolve + Weighted A*), Generator
│   ├── physics/       # Pure Kotlin: PourGeometry (lip lock, gravity clip, Bezier ribbon)
│   └── merge/         # Pure Kotlin: ProgressMerge (exact parity with progress-merge.ts)
├── audio/             # Procedural AudioTrack PCM synthesizer + HapticsController
├── ui/
│   ├── theme/         # Dark/Light Material 3 color tokens + Poppins typography
│   ├── home/          # HomeScreen (Profile icon, Settings, Play CTA, SaveProgressDialog)
│   ├── game/          # GameScreen, GlassBottle, PourOverlay Canvas, WinDialog, BoostersDock
│   ├── auth/          # LoginScreen, SignupScreen, ForgotPasswordScreen, ResetPasswordScreen
│   ├── profile/       # ProfileBottomSheet (12 avatars, username edit, stats, logout)
│   └── settings/      # SettingsBottomSheet (theme, backdrop, skins, toggles, reset)
└── widget/            # Optional v1.1 Home-screen Daily Streak widget
```

- **Tech stack:** Kotlin 2.x · Jetpack Compose + Material 3 · Navigation Compose · Coroutines/Flow · Hilt (DI) · Room · DataStore Preferences · Ktor Client (or Retrofit + OkHttp + kotlinx.serialization) · WorkManager · AndroidX Core SplashScreen · App Links (`assetlinks.json`).
- **Testing pyramid:**
  - **JVM Unit Tests (JUnit 5):** Cross-verify PRNG outputs, board hashes, and generated Level `1`, `10`, `50`, `450`, `1200`, `2400`, `3800`, `5500` directly against Web TypeScript fixtures; test `PourGeometry`, `ProgressMerge`, and `AudioSynthesis`.
  - **Compose UI Tests:** Guest play, Save Progress prompt trigger, uniform `2×11` tablet sizing, 4-row phone wrapping, Color Symbols toggle, Dark/Light contrast.
  - **Macrobenchmark / Baseline Profiles:** Ensure cold start `< 1.0 s` and zero dropped frames during 4-layer pours.

---

## 9. Phased Rollout Roadmap (6 Weeks)

| Phase | Duration | Deliverables |
| --- | --- | --- |
| **Phase 1: Core Engine Parity** | Week 1 | Pure Kotlin port of `types`, `rules`, `solver`, `generator`, `pour-geometry`, `progress-merge`; golden-fixture parity tests against Web v2.0.0. |
| **Phase 2: Game UI & Animation** | Week 2–3 | Theme tokens, `Gradient Grid` & `Flask Pattern`, 3 tube skins, 4-phase Compose Canvas pouring animation, uniform `2×11` tablet/foldable & 4-row phone layouts, Win dialog, boosters, Undo/Restart/Hint/Skip. |
| **Phase 3: Audio, Haptics & Accessibility** | Week 4 | Procedural PCM audio engine (`AudioTrack`), haptics, Color Symbols, Reduce Motion, TalkBack semantics, keyboard shortcuts, Settings sheet. |
| **Phase 4: Auth, Profiles & Cloud Sync** | Week 5 | Optional login/signup/forgot/reset screens, App Links, Profile sheet with 12 avatars, Save Progress guest modal, Room/DataStore + WorkManager lossless sync with PostgreSQL. |
| **Phase 5: QA, Benchmarks & Play Launch** | Week 6 | Baseline Profiles, Macrobenchmarks, tablet/foldable testing, release signing, account deletion endpoint, Play Store assets, Internal → Closed → Production rollout. |

---

## 10. Open Decisions Before Kickoff

1. **Native auth transport:** Support additive `Authorization: Bearer <token>` header alongside `pourly_session` cookie on `/api/*`, or keep encrypted `OkHttp CookieJar` only? *(Bearer recommended for native mobile resilience.)*
2. **Password reset email delivery:** Configure a transactional email provider (Resend / SendGrid / Postmark) and host `/.well-known/assetlinks.json` so forgot-password reset links open directly inside the Android app.
3. **Target form factors & package ID:** Confirm universal Phone + Foldable + Tablet + Chromebook AAB and final Play Store application ID (e.g., `app.pourly.game`).
4. **In-app account deletion:** Add `DELETE /api/account` endpoint (and in-app confirmation flow) required by Google Play Data Safety policy for apps with account creation.
5. **Monetization stance:** Confirm v1.0 ships 100% ad-free with free booster refills (matching Web v2.0.0).

---

## 11. Release Acceptance Checklist

- [ ] Levels `1`, `10`, `61`, `451`, `1201`, `2401`, `3801`, `5500`, and `5501` match Web v2.0.0 layouts exactly.
- [ ] Every level starts with `≥ 10` bottles, all color bottles completely full (`4` layers), strictly `2` empty bottles, and zero impossible boards.
- [ ] All 18 unique colors and symbols display cleanly in both Dark Mode (default) and Light Mode.
- [ ] Pouring animation runs at stable 60/120 Hz with lip-pivot locking, gravity-leveling liquid clip, tapered detach, and zero visual clipping or flicker.
- [ ] Completed bottles show the checkmark badge on top of the cork with marimba scale audio (`C4 → D4 → E4 → G4`).
- [ ] Phone portrait wraps 19–22 bottles into 4 balanced rows with zero overflow; tablets/foldables/desktops render identical bottle sizes across Levels 1–5,500+ (`2×11` envelope).
- [ ] Guests can play offline with zero login banners; Save Progress popup appears **only** when a guest clicks Home from gameplay.
- [ ] Signup/login migrates local guest progress to PostgreSQL losslessly; logout clears local session safely; returning signed-in users restore their exact level and active board.
- [ ] No `"Relaxing"` copy, no move counts in HUD/Win modal, and no `Levels` button in Win modal.
- [ ] Cold start `< 1.0 s`, crash-free sessions `> 99.5%`, and TalkBack/Reduce Motion/Color Symbols pass QA.
