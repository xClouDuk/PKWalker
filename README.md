<div align="center">

# PKWalker

**A retro step-walking companion simulator, Wear OS 5+ Watch Face, and Android Companion Hub for circular smartwatches and Android phones, foldables included.**

[![Wear OS 5+](https://img.shields.io/badge/Wear%20OS-5%2B-4285F4?logo=wearos&logoColor=white)](https://developer.android.com/wear)
[![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about)
[![Watch Face Format v2](https://img.shields.io/badge/Watch%20Face%20Format-v2-0F380F)](https://developer.android.com/training/wearables/wff)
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
- [PKForge & Console Wi-Fi Connectivity](#pkforge--console-wi-fi-connectivity)
- [Custom Sprite Packs](#custom-sprite-packs)
- [Contributing & License](#contributing--license)

---

## Overview

**PKWalker** brings the classic handheld step-walking experience to modern smartwatches and Android phones. Your smartwatch acts as the live pedometer, watch face, and minigame device, while the Android companion app serves as your storage Box, **PKPark** habitat, **Awards** hub, **PKForge** file bridge, and **3DS / DSi / Switch** Wi-Fi transfer hub.

> Tested on **Google Pixel Watch 3** (Wear OS 5) and **Google Pixel 10 Pro Fold** (adaptive folded & unfolded layouts), and designed to scale cleanly across round Wear OS watches including the **Samsung Galaxy Watch** family.

https://github.com/user-attachments/assets/3d9bf759-6331-48c8-a53b-1e4d838bcbe4


---

## Features

### Watch Face (`:watchface`) & Always-On Display
- **Declarative Watch Face Format v2:** Runs natively on Wear OS 5+ with zero background watch-face code overhead.
- **2 Selectable Shell Themes:** Switch directly in the watch face customizer between **Full-Color Edition** (two-tone handheld shell + matte retro sage LCD) and **4-Shade LCD** (classic monochrome olive).
- **Minimal Burn-In-Safe AOD:** Drops shell fills and borders to pure `#000000` AMOLED black, enlarges the AOD sprite (`126x114`) to match the active face, and applies minute-based pixel-shift protection across all AOD elements while keeping Time, Steps, Battery %, Watts, Weather, and your Partner Companion crisp.
- **Living Partner Animation:** Partner sprites bounce, pace horizontally, and squash/stretch smoothly while active.
- **3 Permanent Hardware Quick-Launch Buttons:** Tap **`◀ RDR`** (PK Radar, left), **`● BAG`** (Bag, Routes & Config, middle), or **`▶ DWS`** (Dowsing, right) directly on the watch face, with Battery % (top left), Weather (top right), synced PKWalker Stroll/Daily Steps (bottom left), and Watts (bottom right).

### Watch App (`:wear`)
- **Low-Power & Health App Step Tracking:** Choose between **Built-in Sensor** (works offline on every phone/watch via hardware `TYPE_STEP_COUNTER`) or **Health App** (pulls filtered steps from **Health Connect** - Samsung Health, Fitbit, Google Fit, Zepp/Amazfit, Mi Fitness, Garmin/Huawei via Health Sync - with automatic contributor detection and per-source origin filtering, plus **Wear OS Health Services** `STEPS_DAILY` on your watch). Switch anytime between **Responsive Sync** and **Battery Saver** sync modes. Converts walking into **Watts** (`20 steps = 1W`) and **XP** (`1 step = 1 XP`, classic 1-level-per-stroll cap with an optional *Uncapped XP Mode*), synced 1:1 with the watch face.
- **PK Radar (`10W`):** Encounter and battle wild visitors (`Hit`, `Evade`, `Catch`) with segmented retro HP bars and animated 2-frame sprites (up to 3 visitors per stroll).
- **Dowsing Machine (`3W`):** Search 6 grass patches with 2 tries and `"It's near!"` / `"It's far away..."` proximity hints (up to 3 items per stroll).
- **Hourly Wake Gift & Bored System:** On wake/open (once every 60 minutes, 40% trigger chance), partners gift items from index `0..8` of the active route's 10-item table based on hourly steps (`>= 500`), award `+50W` if holding 3 items, share friendship-scaled Watts (`10W–50W`), or give a bored comment after an hour with `< 50` steps.
- **Real-World Weather Sync (OFF by default):** Opt-in coarse-location sync via [Open-Meteo](https://open-meteo.com/) (no API key required) displays live weather on the watch and energizes matching partner types, with a synced **°C / °F toggle** on both watch and phone (auto-defaulted from your region until changed).

### Phone Companion Hub & Standalone Walker (`:mobile`)
- **Standalone Phone Walker Mode (No Watch Required):** Enable **Phone Walker Mode** in the **Walker** tab to track daily steps directly via your phone's hardware step counter (`TYPE_STEP_COUNTER`) and use the full in-app **Handheld PKWalker** (PK Radar, Dowsing, Wake Gifts, Routes, and Return Stroll). Every action syncs bidirectionally whenever a Wear OS watch is connected.
- **Resizable Home Screen Widget:** Add the **PKWalker Handheld** widget to your Android home screen (Classic Capsule or 4-Shade LCD style) showing your live partner sprite, steps, Watts, and quick **Radar / Gift / Dowsing** shortcuts.
- **Adaptive Dark-First UI:** Dark mode by default with Light and System Auto toggles; bottom `NavigationBar` when folded and `NavigationRail` + split panes when unfolded.
- **32 Scenic Routes:** Includes all **8 Pre-National** routes (*Breezy Meadow*, *Rustling Woods*, *Craggy Trail*, etc.), **12 Post-National** routes, **7 Special** routes, and **5 late-era biome routes** (*Highland Meadow*, *Promenade Terrace*, *Coral Archipelago*, *Misty Wilds*, *Starfall Basin*) inside a slide-in visual route drawer with custom biome artwork.
- **Original Trainer (OT) Onboarding & Profile:** Prompts for your OT name on first boot (backfilling existing Box companions) and lets you update OT in Settings afterward for newly caught companions.
- **National Index Box Grid, Bag, Evolutions & Legal Move Swapper:** Displays stored companions in National Index order alongside your **Item Bag**. Tapping any companion opens IVs, EVs, Nature, Ability, steps walked, Friendship, **Give / Take Held Item**, eligible **Evolutions** (level, steps-boosted friendship, real-time Day/Night, real-world Weather, and Evolution Stones), **Rename**, **3v3 Team** assignment, and a Gen IX / latest legal level-up Move Swapper.
- **3v3 Route Battles:** Assemble a 3-companion team from your Box and challenge route-scaled trainers in **Free Entry (50% XP, 0W)** or **Watt-Boosted Battle (15W entry, 100% XP, 3-8W return on win, bonus Handheld encounter chance with 1% shiny rate)** with live **Held Item** effects (*Quick Claw*, *Oran/Sitrus Berries*, *Leftovers*, *Choice Band/Specs/Scarf*, *Focus Sash*, etc.), 100% procedural Canvas battle animations, and strict **Moves / Switch** controls.
- **PKPark:** Display up to **30** Box companions in 4 selectable pixel-art habitats (*Sunlit Commons*, *Lakeside Pond*, *Autumn Woods*, *Starlit Clearing*) with wandering 2-frame sprites, thought bubbles, and an interactive **Field Journal**.
- **Awards / Achievements Hub:** Tracks steps, Watts, discovery (`Caught Something Rare`, `Caught Something Legendary`, `Sparkling Find`), companion hours (`5h / 10h / 50h / 100h`), Route Battle & Watt-Boosted victories, companion level milestones (`Lv.60 / 80 / 100`), full 3v3 squad level milestones (`Lv.60+ / 80+ / 100`), first transfer, PKPark curator, and every Watt-gated route unlock across watch and phone-structured for future retroactive Google Play Games syncing.
- **GitHub Update Checker:** Checks `xClouDuk/PKWalker` GitHub Releases automatically on launch (toggleable) and manually via **Settings -> Check for Updates**, with direct phone APK installation for standalone users and keep-in-sync guidance for paired watch setups.

---

## Architecture

```mermaid
flowchart LR
    Phone["Phone Companion (:mobile)<br/>Box • PKPark • Awards Hub • Weather"] <-->|Wear Data Layer| Watch["Watch App (:wear)<br/>Health Services • Radar • Dowsing • Gifts"]
    Watch -->|6 Complication Services| Face["Watch Face (:watchface)<br/>WFF v2 • Capsule & LCD • AOD"]
    PKForge["Official PKForge<br/>.pk* / .bnk / Showdown"] <-->|SAF / Share Intent| Phone
    CFW["Modded 3DS / DSi / Switch<br/>FTPD & sys-botbase"] <-->|Local Wi-Fi + .bak Backups| Phone
    Core[":shared (Pure Kotlin)<br/>Engine • 32 Routes • Dex #1–#1025 • Codecs"] -.-> Phone
    Core -.-> Watch
```

| Module | Role | Package / `applicationId` |
| --- | --- | --- |
| `:shared` | Pure Kotlin game engine, 32-route catalog, Gen 1–9 metadata (`#1..#1025`), `.pk4–.pk9` / PKSM `.bnk` / Showdown / `.sav` codecs, Achievements engine, and sync contracts | `com.pkwalker.shared` |
| `:watchface` | Resource-only **Watch Face Format v2** package (`android:hasCode="false"`) with Classic Capsule & 4-Shade LCD styles, 3 quick-action slots, and minimal AOD | `com.pkwalker.watchface` |
| `:wear` | Wear OS interactive app, `HealthServicesClient` step tracker, 2-frame pixel renderer, 6 Complication Data Sources, and Wear Data Layer sync | `com.pkwalker.app` |
| `:mobile` | Material 3 phone/foldable companion hub, PKPark, Awards Hub, Open-Meteo weather client, PKForge interop, and 3DS/DSi/Switch FTP/RAM clients | `com.pkwalker.app` |

> **Why 3 APKs?** Wear OS 5+ requires declarative Watch Face Format (`:watchface`) packages to have `android:hasCode="false"`, separate from the Kotlin watch app (`:wear`), while `:mobile` and `:wear` share `applicationId = "com.pkwalker.app"` so Google Play Services Wear Data Layer syncs seamlessly.

---

## Supported Devices & Compatibility

| Target | Minimum Version | Notes |
| --- | --- | --- |
| **Android Phone / Foldable** | Android 8.0 (API 26)+ | Adaptive `NavigationBar` / `NavigationRail` + split PKPark layout |
| **Wear OS Watch** | Wear OS 5 (API 34)+ | Required for Watch Face Format v2 (`com.google.wear.watchface.format.version = 2`) |
| **Modded 3DS** | Luma3DS + FTPD | Port `5000`, `/3ds/PKSM/banks/*.bnk` & `/3ds/Checkpoint/saves` |
| **Modded DSi** | TWiLight Menu++ + FTPD | Port `5000`, `/roms/nds/saves/*.sav` (with local `.bak` backups) |
| **Modded Switch** | Atmosphère + FTPD / `sys-botbase` | Port `5000` (`/JKSV`) or TCP port `6000` (`peek`/`poke`) |

---

## Installation (GitHub Releases)

Download the APKs for your setup from the latest **GitHub Release**:
1. **`PKWalker-vX.Y.Z-phone.apk`** - Android Phone / Foldable app *(works standalone with Phone Walker Mode or paired with a watch)*.
2. **`PKWalker-vX.Y.Z-watch-app.apk`** - Wear OS 5+ watch app & complication providers *(optional if using Phone Walker standalone)*.
3. **`PKWalker-vX.Y.Z-watch-face.apk`** - Wear OS 5+ Watch Face Format v2 watch face *(optional)*.

### 1. Phone Installation (No PC / ADB Needed)
1. Download `PKWalker-v1.3.1-phone.apk` directly on your Android phone.
2. Tap the downloaded `.apk` file to install it (Android will ask once to allow *"Install unknown apps"* for your browser or Files app).
3. If you don't own a Wear OS smartwatch, open PKWalker -> **Walker** tab -> toggle **Phone Walker Mode (Standalone)** ON and you're ready to go!

### 2. Watch Installation (Galaxy Watch 7, Pixel Watch 3 & Other Wear OS 5+ Watches)
Wear OS doesn't include a built-in `.apk` installer, so the two watch APKs need to be sent over Wi-Fi using **Wireless debugging**. You can do this either **straight from your Android phone (no PC needed)** or from a computer.

#### Step A: Unlock Developer Options on Your Watch (One-Time)
Make sure your watch and phone (or PC) are connected to the **same Wi-Fi network**:
- **Samsung Galaxy Watch (e.g., Galaxy Watch 7):**
  1. Open **Settings -> About watch -> Software information**.
  2. Tap **Software version** **7 times** until *"Developer mode turned on"* appears.
  3. Press Back twice to the main **Settings** list and scroll to the bottom for **Developer options**.
- **Google Pixel Watch:**
  1. Open **Settings -> System -> About -> Versions**.
  2. Tap **Build number** **7 times** until you become a developer.
  3. Open **Settings -> Developer options**.

#### Step B: Turn On Wireless Debugging
1. Open **Settings -> Developer options** on your watch.
2. Turn **ADB debugging** **ON**.
3. Tap **Wireless debugging** and turn it **ON** (choose *"Always allow on this network"* if prompted).
4. **Keep the Wireless debugging screen open** on your watch so it stays awake during installation.

#### Step C: Install Both Watch APKs (Choose Option 1 or Option 2)

<details open>
<summary><strong>Option 1 (Easiest): Install Straight From Your Android Phone - No PC Required</strong></summary>

1. Download `PKWalker-v1.3.1-watch-app.apk` and `PKWalker-v1.3.1-watch-face.apk` onto your phone.
2. Install **[Wear Installer 2](https://play.google.com/store/apps/details?id=org.freepoc.wearinstaller2)** (free on Google Play) on your phone.
3. On your watch's **Wireless debugging** screen, tap **Pair new device** - it will show an **IP address & port** (for example `192.168.1.42:41234`) and a **6-digit pairing code**.
4. Open **Wear Installer 2** on your phone -> tap **Settings / Pair** and enter that IP address, port, and 6-digit code *(one-time setup)*.
5. Open the **Custom APK** tab in **Wear Installer 2**, pick `PKWalker-v1.3.1-watch-app.apk`, and tap **Install**.
6. Repeat for `PKWalker-v1.3.1-watch-face.apk`.

</details>

<details>
<summary><strong>Option 2: Install From a Windows or Mac Computer (ADB)</strong></summary>

1. Download Google's free **[Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)** zip and unzip it into a folder.
2. Copy `PKWalker-v1.3.1-watch-app.apk` and `PKWalker-v1.3.1-watch-face.apk` into that unzipped `platform-tools` folder.
3. Open **PowerShell / Command Prompt** (Windows) or **Terminal** (Mac) inside that folder.
4. **One-time pairing:** On your watch's **Wireless debugging** screen, tap **Pair new device**, then run using the pairing IP & port shown on the watch:
   ```bash
   adb pair 192.168.1.42:41234
   ```
   Enter the **6-digit code** displayed on the watch and press Enter.
5. **Connect:** Go back one screen on your watch to the main **Wireless debugging** page. Notice the **port number shown here is different** from the pairing port (for example `192.168.1.42:38511`). Run:
   ```bash
   adb connect 192.168.1.42:38511
   ```
6. **Install both APKs:**
   ```bash
   adb install -r PKWalker-v1.3.1-watch-app.apk
   adb install -r PKWalker-v1.3.1-watch-face.apk
   ```
   *(On Windows PowerShell, prefix with `.\adb` if `adb` is not in your system PATH.)*

</details>

#### Step D: Finish Watch Setup
1. Turn **Wireless debugging** back **OFF** under **Settings -> Developer options** (to save watch battery).
2. **Select the Watch Face:** Long-press your current watch face -> swipe right -> tap **Add watch face** -> scroll to **Downloaded** -> select **PKWalker** *(tap **Customize** anytime to switch between Full-Color Edition and 4-Shade LCD)*.
3. **Allow Step Counting:** Open **PKWalker** once from your watch's app drawer and tap **Allow** when asked for Physical activity / Sensors.

> **Upgrading from an earlier version?** Install the latest APKs right over your existing installs (`-r` / Android update prompt) without uninstalling - your Box companions, items, PKPark residents, and Awards are preserved.

---

## Building from Source

1. Open the repository in **Android Studio** (Ladybug / Rabbit 3 or newer) with **JDK 21** and **Android SDK 35**.
2. Let Gradle sync finish (`Gradle 8.11.1` / `AGP 8.7.3` / `Kotlin 2.0.21`).
3. Run the pure Kotlin test suite:
   ```bash
   ./gradlew :shared:test
   ```
4. Build all debug APKs:
   ```bash
   ./gradlew :mobile:assembleDebug :wear:assembleDebug :watchface:assembleDebug
   ```

---

## PKForge & Console Wi-Fi Connectivity

> **Security Note:** Only download PKForge from the official open-source GitHub repository: **[sofianeelhor/PKForge](https://github.com/sofianeelhor/PKForge)**. Avoid unofficial mirror sites.

- **PKForge Interop:** Export `.pk4`–`.pk9` files, PKSM `.bnk` banks, or Showdown pastes from PKForge and open/share/paste them into **PKWalker -> Transfers**. Full stats (IVs, EVs, Nature, Ability, OT, Moves) synthesize cleanly into `.pk9` / `.pk7` binaries on export - remember to verify legality if you swapped moves inside PKWalker.
- **Console Wi-Fi Bridge:** Connect your phone and modded 3DS/DSi/Switch to the same Wi-Fi network, launch **FTPD** on the console, choose the matching preset in **Transfers**, enter the console IP, and pull/push files with automatic timestamped `.bak` backups.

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
