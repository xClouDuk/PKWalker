<div align="center">

# PKWalker

**A retro step-walking companion simulator, Wear OS 3.0+ Watch Face, Visual Save-Sync Hub, and Android Companion App for circular smartwatches and Android phones, foldables included.**

[![Wear OS 3.0+](https://img.shields.io/badge/Wear%20OS-3.0%2B-4285F4?logo=wearos&logoColor=white)](https://developer.android.com/wear)
[![Watch Face: WFF v1 + Wear OS 3 Legacy](https://img.shields.io/badge/Watch%20Face-WFF%20v1%20%2B%20Wear%20OS%203%20Legacy-0F380F)](https://developer.android.com/training/wearables/wff)
[![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about)
[![Kotlin 2.0](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![AI Disclosure: ai-generated](https://img.shields.io/badge/AI%20Disclosure-ai--generated-6E56CF)](AI_DISCLOSURE.md)

</div>

---

## Discord
PKWalker has an official Discord Community server now! Join here - https://discord.gg/e2KJ7hWKfa

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Architecture](#architecture)
- [Supported Devices & Compatibility](#supported-devices--compatibility)
- [Installation (GitHub Releases)](#installation-github-releases)
- [Building from Source](#building-from-source)
- [Save-Sync, PKForge & Console Wi-Fi Connectivity](#save-sync-pkforge--console-wi-fi-connectivity)
- [Custom Sprite Packs](#custom-sprite-packs)
- [Contributing & License](#contributing--license)

---

## Overview

**PKWalker** brings the classic handheld step-walking experience to modern Wear OS smartwatches (Wear OS 3.0 through Wear OS 6+) and Android phones. Your smartwatch acts as a live pedometer, watch face, and minigame device, or you can run the full experience standalone on your phone or via Health Connect for step-only trackers, while the Android companion app serves as your storage Box, **PKDex**, **3v3 Route Battles** arena, **PKGameCorner** (Voltorb Flip & PKSlots), **PKShop**, **PKPark** habitat, **Emblems & Awards** hub, **Visual Local Save-Sync Bridge** (Gen 1–7 + PKSM `.bnk`), **PKForge** file bridge, **3DS / DSi / Switch** Wi-Fi transfer hub, and **Built-In Phone-to-Watch Wireless ADB Updater**.

> Tested on **Google Pixel Watch 3** and **Google Pixel 10 Pro Fold** (adaptive folded & unfolded layouts), and designed to scale cleanly across round Wear OS watches including the **Samsung Galaxy Watch** family (Wear OS 3.0–6+).

https://github.com/user-attachments/assets/3d9bf759-6331-48c8-a53b-1e4d838bcbe4

---

## Features

### Watch Face (`:watchface` & Built-In Wear OS 3 Legacy Watch Face)
- **Watch Face Format v1 (`:watchface`, Wear OS 4.0+ / API 33+):** Declarative `android:hasCode="false"` watch face package supporting Wear OS 4, Wear OS 5, and Wear OS 6+ with zero background watch-face code overhead.
- **Automatic Built-In Legacy Watch Face (`:wear`, Wear OS 3.0–3.2 / API 30–32):** Older Wear OS 3 watches receive an interactive Jetpack `CanvasRenderer2` watch face (`PkWalkerLegacyWatchFaceService`) bundled right inside the Watch App APK-and it automatically hides itself on Wear OS 4+ so only the WFF package appears.
- **2 Selectable Shell Themes:** Switch anytime between **Full-Color Edition** (two-tone handheld shell + matte retro sage LCD) and **4-Shade LCD** (classic monochrome olive).
- **Minimal Burn-In-Safe AOD:** Drops shell fills and borders to pure `#000000` AMOLED black, matches AOD companion sprite sizing with clean aspect ratios, and applies minute-based pixel-shift protection across all AOD elements while keeping Time, Steps, Battery %, Watts, Weather, and your Partner Companion crisp.
- **Living Partner Animation:** Partner sprites bounce, pace horizontally, and animate smoothly while active.
- **3 Permanent Hardware Quick-Launch Buttons:** Tap **`◀ RDR`** (PK Radar, left), **`● BAG`** (Bag, Routes & Config, middle), or **`▶ DWS`** (Dowsing, right) directly on the watch face, with Battery % (top left), Weather (top right), synced PKWalker Stroll/Daily Steps (bottom left), and Watts (bottom right).

### Watch App (`:wear`, Wear OS 3.0+ / API 30+)
- **Flexible Step Tracking & Health App Integration:** Choose between **Built-in Sensor** (works offline on every phone/watch via hardware `TYPE_STEP_COUNTER`) or **Health App** (pulls filtered steps from **Health Connect**-Samsung Health, Fitbit, Google Fit, Zepp/Amazfit, Mi Fitness, Garmin/Huawei via Health Sync-with automatic contributor labeling and per-source filtering, plus **Wear OS Health Services** `STEPS_DAILY` on your watch). Switch anytime between **Responsive Sync** and **Battery Saver** sync modes. Converts walking into **Watts** (`20 steps = 1W`) and **XP** (`1 step = 1 XP`, classic 1-level-per-stroll cap with an optional *Uncapped XP Mode*), synced 1:1 with the watch face.
- **PK Radar (`10W`):** Encounter and battle wild visitors (`Hit`, `Evade`, `Catch`) across all **1,025** species on their native routes with classic HP-based catch rates (`~17.56%` at 4 HP, `~28.75%` at 3 HP, `~49.30%` at 2 HP, `~91.27%` at 1 HP) and authentic simultaneous `Hit`/`Evade`/`Flee` combat outcomes (3–11 visitors per stroll depending on earned Emblems).
- **Dowsing Machine (`3W`):** Search 6 grass patches with 2 tries and `"It's near!"` / `"It's far away..."` proximity hints (3–11 items per stroll, including Gen VII TMs & Gen VI HMs).
- **Hourly Wake Gift & Bored System:** On wake/open (once every 60 minutes, 40% trigger chance), a clear pulsing **red heart** indicator signals when a gift check is ready; partners gift items from index `0..8` of the active route's 10-item table (plus Gen VII TMs / Gen VI HMs), award `+50W` if holding full items, share friendship-scaled Watts (`10W–50W`), or give a bored comment after an hour with `< 50` steps.
- **Real-World Weather Sync (OFF by default):** Opt-in coarse-location sync via [Open-Meteo](https://open-meteo.com/) (no API key required) displays live weather on the watch and energizes matching partner types, with a synced **°C / °F toggle** on both watch and phone (auto-defaulted from your region until changed).

### Phone Companion Hub & Standalone Walker (`:mobile`)
- **Standalone Phone Walker Mode (No Watch Required):** Enable **Phone Walker Mode** in the **Walker** tab to track steps via your phone's hardware step counter or **Health Connect** (great for step-only watches and bands) and use the full in-app **Handheld PKWalker** (PK Radar, Dowsing, Wake Gifts, Routes, and Return Stroll). Every action syncs bidirectionally whenever a Wear OS watch is connected.
- **Resizable Home Screen Widget:** Add the **PKWalker Handheld** widget to your Android home screen (Classic Capsule or 4-Shade LCD style) showing your live partner sprite, steps, Watts, and quick **Radar / Dowsing / Handheld** shortcuts.
- **Adaptive Dark-First UI, Display Scaling & Clear Navigation:** Dark mode by default with Light/System Auto toggles, automatic small-screen density normalization plus a manual **Display & UI Scale (`75%–120%`)** slider in Settings, bottom `NavigationBar` (**Walker**, **Box**, **Play**, **Plaza**, **Transfers**) when folded, scrollable `NavigationRail` when unfolded, a labeled **PKDex** pill in the top bar, and clean collapsible dropdown sections.
- **8 Escalating Progression Emblems:** Earn 8 smoothly escalating multi-requirement Emblems across all non-GameCorner activities (from walking 2,000 steps up to winning 500 trainer battles, Lv.80/Lv.100 squads, and PKDex mastery); each Emblem permanently expands your stroll bag capacity by +1 Visitor and +1 Item (3 base -> 11 max).
- **PKGameCorner (`Play` Tab):** Includes a one-time `18+` age check: **Voltorb Flip** (Lv.1–8 with `SecureRandom` anti-RNG-manipulation boards, Memo stamps, and W payouts) for everyone, plus rebalanced **PKSlots** (touchscreen 3-reel machine with 5W/15W/25W paylines and custom sprite support) for `18+`.
- **PKShop, Seasonal Events & PKPark (`Plaza` Tab):** Daily rotating **PKShop** (Held Items, Berries, TMs/HMs, **Other** items, and Astral Beacon), free GitHub-driven **Events** passes with zero FOMO (starting with **Winter Solstice Festival** featuring **Route Incense**, unlockable **Frostpine Clearing** habitat artwork, and a **★ Shiny Glaceon** finale, plus an **Upcoming** **Blossom Breeze** teaser), and **PKPark** hosting up to 30 companions.
- **Route Incense:** Use from your Bag via a searchable PKDex-style picker to give any species on your active stroll route a 60% encounter boost across PK Radar & Route Battles until caught or you switch routes.
- **TMs/HMs, Nature Mints, Vitamins & Ability Modifiers:** Use Gen VII TMs (`TM01–TM100`), Gen VI HMs (`HM01–HM07`), Nature Mints, EV Vitamins, and Ability Capsule/Patch directly from your **Item Bag** on any companion, or equip **EV Power Items** (*Power Weight* through *Power Anklet*) for `+8` EVs per Route Battle win.
- **32 Scenic Routes:** Includes all **8 Pre-National** routes (*Breezy Meadow*, *Rustling Woods*, *Craggy Trail*, etc.), **12 Post-National** routes, **7 Special** routes, and **5 late-era biome routes** (*Highland Meadow*, *Promenade Terrace*, *Coral Archipelago*, *Misty Wilds*, *Starfall Basin*) inside a slide-in visual route drawer with custom biome artwork.
- **Original Trainer (OT) Onboarding & Profile:** Prompts for your OT name on first boot (backfilling existing Box companions) and lets you update OT in Settings afterward for newly caught companions.
- **Visual Local Save-Sync Bridge (Gen 1–7 + PKSM `.bnk`):** Link GB/GBC (`.sav`/`.srm`), GBA (`.sav`/`.srm`), DS/DSi (`.sav`/`.dsv`), 3DS decrypted (`main`/`.dat`/`.bin`/`.sav`), and PKSM (`.bnk`) save files directly in **Transfers** to visually inspect Party & Boxes (`4×5` for GB/GBC, `5×6` for GBA/DS/3DS/Bank), stage safe two-way transfers, or cleanly **Unlink (`×`)** saves anytime without touching your files on disk.
- **National Index Box Grid, Bag, Evolutions & Legal Move Swapper:** Displays uniform-height companion cards in National Index order alongside your **Item Bag** (with **Use** buttons for Rare Candies, Evolution Stones, and TMs/HMs). Tapping any companion opens IVs, EVs, Nature, Ability, Gender/Variant notes, steps walked, Friendship, **Give / Take Held Item**, multi-branch **Evolutions** (level, steps-boosted friendship, real-time Day/Night, real-world Weather, Evolution Stones), **Rename**, manual `0–3` **Team** assignment, safe **Release confirmation dialog**, and a Gen IX / latest legal level-up Move Swapper.
- **PKDex (`#0001–#1025`):** Toggle between **Seen** (companions spotted in PK Radar, Route Battles, Astral Beacon, or caught), **Caught** (companions captured, evolved, or transferred in), and **All** (all 1,025 companions with silhouette sprites-both procedural and custom packs-and route location hints).
- **3v3 Route Battles (`Play` Tab):** Assemble up to a 3-companion team from your Box and challenge route-scaled trainers in **Free Entry (50% XP, 0W)** or **Watt-Boosted Battle (15W entry, 100% XP, 3–8W return on win, plus a bonus Handheld encounter trigger with 1% shiny rate when stroll slots have room and an active partner is strolling)**, featuring live **Held Item** effects (*Quick Claw*, *Oran/Sitrus Berries*, *Leftovers*, *Choice Band/Specs/Scarf*, *Focus Sash*, etc.), procedural Canvas battle animations, and strict **Moves / Switch** controls.
- **PKPark (`Plaza` Tab):** Display up to **30** Box companions in 4 selectable pixel-art habitats (*Sunlit Commons*, *Lakeside Pond*, *Autumn Woods*, *Starlit Clearing*) with wandering 2-frame sprites, thought bubbles, and an interactive **Field Journal**.
- **Awards & Emblems Hub:** Tracks 8 Emblems plus rarity-tiered Achievement Watt rewards (`25W`–`500W`, displayed on locked and unlocked cards and applied retroactively once for returning users) across watch and phone-structured for future retroactive Google Play Games syncing.
- **GitHub Auto-Updater & Built-In Wireless ADB Watch Pusher:** Checks `xClouDuk/PKWalker` GitHub Releases automatically on launch (toggleable) or via **Settings -> Check for Updates** with optional opt-in GitHub auto-updating (`DownloadManager` + `PackageInstaller`), version-mismatch safety alerts, and a **Push Bundled Watch Update** tool inside **Settings** that pairs over Wireless ADB straight from your phone (no PC needed) and automatically skips `:watchface` on Wear OS 3 watches.

---

## Architecture

```mermaid
flowchart LR
    Phone["Phone Companion (:mobile)<br/>Box • PKDex • Battles • Save-Sync • ADB Pusher"] <-->|Wear Data Layer| Watch["Watch App (:wear, API 30+)<br/>Sensors/Health • Minigames • Wear OS 3 Face"]
    Watch -->|6 Complication Services| Face["Watch Face (:watchface, API 33+)<br/>WFF v1 • Capsule & LCD • AOD"]
    LocalSaves["Local Saves (.sav/.srm/.dsv/main/.bnk)<br/>Gen 1–7 + PKSM"] <-->|SAF + Double-Read + CAS + .bak| Phone
    PKForge["Official PKForge<br/>.pk* / .bnk / Showdown"] <-->|SAF / Share Intent| Phone
    CFW["Modded 3DS / DSi / Switch<br/>FTPD & sys-botbase"] <-->|Local Wi-Fi + .bak Backups| Phone
    Core[":shared (Pure Kotlin)<br/>Engine • 32 Routes • Dex #1–#1025 • GameSaveBridge"] -.-> Phone
    Core -.-> Watch
```

| Module | Role | Package / `applicationId` |
| --- | --- | --- |
| `:shared` | Pure Kotlin game engine, 32-route catalog, Dex `#1..#1025` metadata, `GameSaveBridge` (Gen 1–7 `.sav`/`.srm`/`.dsv`/`main`/`.dat`/`.bin` & PKSM `.bnk`), `.pk4–.pk9` / Showdown codecs, Evolution/Learnset/Battle engines, and Achievements engine | `com.pkwalker.shared` |
| `:watchface` | Resource-only **Watch Face Format v1** package (`android:hasCode="false"`, API 33+) with Classic Capsule & 4-Shade LCD styles, 3 quick-action slots, and burn-in-safe AOD | `com.pkwalker.watchface` |
| `:wear` | Wear OS 3.0+ (`minSdk = 30`) interactive app, **Built-In Legacy Watch Face** for API 30–32, Health Services & sensor step tracker, 2-frame pixel renderer, 6 Complication Data Sources, and Wear Data Layer sync | `com.pkwalker.app` |
| `:mobile` | Material 3 phone/foldable companion hub, Visual Save-Sync, PKDex, 3v3 Battles, PKPark, Awards Hub, Open-Meteo weather, Health Connect, PKForge/FTP bridges, and Built-In Wireless ADB Watch Updater (bundles both watch APKs) | `com.pkwalker.app` |

> **Why 3 APKs?** Wear OS 4+ uses declarative Watch Face Format (`:watchface`, `android:hasCode="false"`, API 33+) separately from the Kotlin watch app (`:wear`), while **Wear OS 3.0–3.2 (API 30–32)** uses the Legacy Watch Face built into `:wear`. Meanwhile, `:mobile` and `:wear` share `applicationId = "com.pkwalker.app"` so Google Play Services Wear Data Layer syncs seamlessly, and `:mobile` bundles both watch APKs inside its assets so you can update your watch straight from your phone over Wireless ADB.

---

## Supported Devices & Compatibility

| Target | Minimum Version | Notes |
| --- | --- | --- |
| **Android Phone / Foldable** | Android 8.0 (API 26)+ | Adaptive `NavigationBar` / `NavigationRail`, Widget, Standalone Mode, Health Connect |
| **Wear OS 4 / 5 / 6 Watch** | Wear OS 4.0 (API 33)+ | Installs `:wear` Watch App + `:watchface` Watch Face Format v1 package |
| **Wear OS 3.0–3.2 Watch** | Wear OS 3.0 (API 30–32) | Installs `:wear` Watch App only (automatically activates built-in Legacy Watch Face) |
| **Step-Only Trackers & Watches** | Health Connect on Phone | Works with Samsung Health, Fitbit, Zepp/Amazfit, Mi Fitness, Garmin/Huawei (via Health Sync) using Phone **Health App** step tracking-no watch APK needed |
| **Visual Local Save-Sync** | Gen 1–7 & PKSM | GB/GBC (`.sav`/`.srm`), GBA (`.sav`/`.srm`), DS/DSi (`.sav`/`.dsv`), 3DS (`main`/`.dat`/`.bin`/`.sav`), PKSM (`.bnk`) |
| **Modded 3DS / DSi / Switch** | FTPD / `sys-botbase` | Luma3DS + FTPD (`5000`), TWiLight Menu++ + FTPD (`5000`), Atmosphère + FTPD (`5000`) / `sys-botbase` (`6000`) |

---

## Installation (GitHub Releases)

Download the APKs for your setup from the latest **[GitHub Release](https://github.com/xClouDuk/PKWalker/releases)**:
1. **`PKWalker-v1.6.0-phone.apk`** - Android Phone / Foldable app *(works standalone with Phone Walker Mode / Health Connect, AND bundles both watch APKs for easy phone-to-watch pushing)*.
2. **`PKWalker-v1.6.0-watch-app.apk`** - Wear OS 3.0+ watch app *(includes built-in Legacy Watch Face on Wear OS 3.0–3.2; optional if using Phone Walker standalone)*.
3. **`PKWalker-v1.6.0-watch-face.apk`** - Watch Face Format v1 watch face *(for Wear OS 4.0+ / API 33+ watches only; skipped automatically on Wear OS 3)*.

### 1. Phone Installation (No PC / ADB Needed)
1. Download `PKWalker-v1.6.0-phone.apk` directly on your Android phone.
2. Tap the downloaded `.apk` file to install it (Android will ask once to allow *"Install unknown apps"* for your browser or Files app).
3. If you don't own a Wear OS smartwatch, open PKWalker -> **Walker** tab -> toggle **Phone Walker Mode (Standalone)** ON (or enable **Health App** tracking in Settings for step-only watches) and you're ready to go!

### 2. Watch Installation (Wear OS 3.0 – Wear OS 6+)
Wear OS doesn't include a built-in `.apk` installer, so watch APKs are installed over Wi-Fi using **Wireless debugging**. You can push them **directly from inside the PKWalker phone app**, via **Wear Installer 2**, or from a PC.

#### Step A: Unlock Developer Options on Your Watch (One-Time)
Make sure your watch and phone (or PC) are connected to the **same Wi-Fi network**:
- **Samsung Galaxy Watch (Galaxy Watch 4 / 5 / 6 / 7 / Ultra):**
  1. Open **Settings -> About watch -> Software information**.
  2. Tap **Software version** **7 times** until *"Developer mode turned on"* appears.
  3. Press Back twice to the main **Settings** list and scroll to the bottom for **Developer options**.
- **Google Pixel Watch (Pixel Watch 1 / 2 / 3):**
  1. Open **Settings -> System -> About -> Versions**.
  2. Tap **Build number** **7 times** until you become a developer.
  3. Open **Settings -> Developer options**.

#### Step B: Turn On Wireless Debugging
1. Open **Settings -> Developer options** on your watch.
2. Turn **ADB debugging** **ON**.
3. Tap **Wireless debugging** and turn it **ON** (choose *"Always allow on this network"* if prompted).
4. **Keep the Wireless debugging screen open** on your watch so it stays awake during installation.

#### Step C: Install Watch APKs (Choose Option 1, 2, or 3)

<details open>
<summary><strong>Option 1 (Recommended): Push Straight From PKWalker Phone App - No PC or Extra Apps Needed</strong></summary>

1. Open **PKWalker** on your phone -> tap **Settings** (gear icon) -> **About PKWalker & Updates**.
2. Tap **Push Bundled Watch Update** (enabled automatically because both watch APKs are bundled inside the phone APK).
3. On first time, enter the **Pairing IP:Port** and **6-digit pairing code** shown under **Wireless debugging -> Pair new device** on your watch, then enter the main **Wireless debugging IP:Port** to connect and push.
4. PKWalker checks your watch's Android API level automatically: Wear OS 4+ watches receive both `:wear` and `:watchface`, while Wear OS 3.0–3.2 watches automatically skip `:watchface` and activate the built-in Legacy Watch Face.

</details>

<details>
<summary><strong>Option 2: Install Using Wear Installer 2 (Android Phone)</strong></summary>

1. Download `PKWalker-v1.6.0-watch-app.apk` (and `PKWalker-v1.6.0-watch-face.apk` if your watch is on Wear OS 4.0+) onto your phone.
2. Install **[Wear Installer 2](https://play.google.com/store/apps/details?id=org.freepoc.wearinstaller2)** (free on Google Play) on your phone.
3. On your watch's **Wireless debugging** screen, tap **Pair new device** to view the pairing **IP address & port** and **6-digit pairing code**.
4. Open **Wear Installer 2** -> **Settings / Pair** and enter that IP, port, and 6-digit code *(one-time setup)*.
5. Open the **Custom APK** tab in **Wear Installer 2**, pick `PKWalker-v1.6.0-watch-app.apk`, and tap **Install**.
6. *(Wear OS 4+ only)* Repeat for `PKWalker-v1.6.0-watch-face.apk`.

</details>

<details>
<summary><strong>Option 3: Install From a Windows or Mac Computer (ADB)</strong></summary>

1. Download Google's free **[Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)** zip and unzip it into a folder.
2. Copy `PKWalker-v1.6.0-watch-app.apk` (and `PKWalker-v1.6.0-watch-face.apk` for Wear OS 4+) into that `platform-tools` folder.
3. Open **PowerShell / Command Prompt** (Windows) or **Terminal** (Mac) inside that folder.
4. **One-time pairing:** On your watch's **Wireless debugging** screen, tap **Pair new device**, then run using the pairing IP & port shown on the watch:
   ```bash
   adb pair 192.168.1.42:41234
   ```
   Enter the **6-digit code** displayed on the watch and press Enter.
5. **Connect:** Go back one screen on your watch to the main **Wireless debugging** page and connect to the main **connect IP & port** (for example `192.168.1.42:38511`):
   ```bash
   adb connect 192.168.1.42:38511
   ```
6. **Install:**
   ```bash
   adb install -r PKWalker-v1.6.0-watch-app.apk
   # Wear OS 4.0+ (API 33+) only - omit on Wear OS 3 watches:
   adb install -r PKWalker-v1.6.0-watch-face.apk
   ```
   *(On Windows PowerShell, prefix with `.\adb` if `adb` is not in your system PATH.)*

</details>

#### Step D: Finish Watch Setup
1. Turn **Wireless debugging** back **OFF** under **Settings -> Developer options** (to save watch battery).
2. **Select the Watch Face:** Long-press your current watch face -> swipe right -> tap **Add watch face** -> scroll to **Downloaded** -> select **PKWalker** *(tap **Customize** anytime to switch between Full-Color Edition and 4-Shade LCD)*.
3. **Allow Step Counting:** Open **PKWalker** once from your watch's app drawer and tap **Allow** when asked for Physical activity / Sensors.

> **Upgrading from an earlier version?** Install the latest APKs right over your existing installs (`-r` / Android update prompt) without uninstalling-your Box companions, items, PKDex entries, PKPark residents, and Awards are preserved.

---

## Building from Source

1. Open the repository in **Android Studio** (Ladybug / Rabbit 3 or newer) with **JDK 21** and **Android SDK 35**.
2. Let Gradle sync finish (`Gradle 8.11.1` / `AGP 8.7.3` / `Kotlin 2.0.21`).
3. Run the pure Kotlin test suite:
   ```bash
   ./gradlew :shared:test
   ```
4. Build all debug or release APKs:
   ```bash
   ./gradlew :mobile:assembleDebug :wear:assembleDebug :watchface:assembleDebug
   ```

---

## Save-Sync, PKForge & Console Wi-Fi Connectivity

The **Transfers** tab groups three collapsible transfer tools so you can open only what you need:

1. **Visual Save-Sync Bridge (Local Emulators & Console Dumps):**
   - Link **GB/GBC** (`.sav`/`.srm`), **GBA** (`.sav`/`.srm`), **DS/DSi** (`.sav`/`.dsv`), **3DS decrypted** (`main`/`.dat`/`.bin`/`.sav`), or **PKSM** (`.bnk`) files directly from Android storage.
   - Multi-layer corruption protection: 150ms double-read stability check + `<5s` recent-write emulator warning, strict pre-flight checksum validation (damaged/unverified saves open Read-Only), live SHA-256 Compare-And-Swap race check before writing, rolling SHA-verified pre-write backups (`save_backups/`) with one-tap Restore, in-memory round-trip re-parse verification, `fsync` + post-write read-back check, generation Dex cap guards, and Minimum Playable Party Lock (`>= 1` hatched/playable companion remains in Party when withdrawing).
   - Enable **Local Save-Sync -> Auto-Read Save on App Open** in Settings for read-only auto-refresh on launch, or tap **`×`** on any linked save chip to safely unlink it without deleting your save or backups.
2. **PKForge & Local Save Interop:**
   > **Security Note:** Only download PKForge from the official open-source GitHub repository: **[sofianeelhor/PKForge](https://github.com/sofianeelhor/PKForge)**. Avoid unofficial mirror sites.
   - Import/export `.pk4`–`.pk9` files, PKSM `.bnk` banks, or Showdown sets via **Transfers -> PKForge & Local Save Interop** (or Android Share/Open intents). Selecting a mainline `.sav`/`.srm`/`.dsv`/`main` file here automatically forwards it to **Visual Save-Sync Bridge**. Remember to verify move legality if you swapped moves inside PKWalker before transferring back to a game.
3. **Console Wi-Fi Bridge (3DS / DSi / Switch):**
   - Connect your phone and modded 3DS/DSi/Switch to the same Wi-Fi network, launch **FTPD** on the console, select your console preset, enter the console IP, and browse/pull/push `.pk*` or `.bnk` files over Wi-Fi with automatic `.bak` backups (plus optional live Switch RAM `peek` over `sys-botbase` port `6000`).

---

## Custom Sprite Packs

PKWalker ships with built-in procedural retro pixel sprites so no copyrighted game assets are distributed. You can import your own PNG or ZIP sprite pack (supporting both normal `0025.png` and shiny `0025_shiny.png`, `#0001..#1025`) or clear all custom sprites anytime in **Settings**-see [docs/SPRITE_PACKS.md](docs/SPRITE_PACKS.md) for full details.

---

## Contributing & License

Contributions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

PKWalker is completely free and open-source with no ads or locked features. If you enjoy the project and ever wish to leave an optional tip, there is a [Ko-fi page](https://ko-fi.com/xclouduk).

For transparency on how this project was built, see [AI_DISCLOSURE.md](AI_DISCLOSURE.md) (`AI-Disclosure: ai-generated` with **Gemini 4 Neon** under maintainer direction and real-device testing).

Licensed under the [MIT License](LICENSE).

> **Disclaimer:** PKWalker is an independent, unofficial fan-made open-source project and is not affiliated with, endorsed by, or associated with Nintendo, Creatures Inc., or GAME FREAK Inc. No copyrighted game assets, ROMs, or sprites are included in this repository.
