<div align="center">

# PKWalker

**A retro step-walking companion simulator, Wear OS 5+ Watch Face, and Android Companion Hub for circular smartwatches and Android foldables.**

[![Wear OS 5+](https://img.shields.io/badge/Wear%20OS-5%2B-4285F4?logo=wearos&logoColor=white)](https://developer.android.com/wear)
[![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about)
[![Watch Face Format v2](https://img.shields.io/badge/Watch%20Face%20Format-v2-0F380F)](https://developer.android.com/training/wearables/wff)
[![Kotlin 2.0](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

---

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

---

## Features

### Watch Face (`:watchface`) & Always-On Display
- **Declarative Watch Face Format v2:** Runs natively on Wear OS 5+ with zero background watch-face code overhead.
- **2 Selectable Shell Themes:** Switch directly in the watch face customizer between **Classic Capsule** (glossy red/white shell + matte retro sage LCD) and **4-Shade LCD** (classic monochrome olive).
- **Minimal Burn-In-Safe AOD:** Drops shell fills and borders to pure `#000000` AMOLED black, keeping only floating time, battery %, weather, static partner sprite, steps, and Watts.
- **Living Partner Animation:** Partner sprites bounce, pace horizontally, and squash/stretch smoothly while active.
- **3 Permanent Hardware Quick-Launch Buttons:** Tap **`◀ RDR`** (PK Radar), **`● DWS`** (Dowsing), or **`▶ BAG`** (Bag, Routes & Config) directly on the watch face.

### Watch App (`:wear`)
- **Passive Step Tracking:** Uses Wear OS `HealthServicesClient` (`STEPS_DAILY`) to convert walking into **Watts** (`20 steps = 1W`) and **XP** (`1 step = 1 XP`, classic 1-level-per-stroll cap with an optional *Uncapped XP Mode*).
- **PK Radar (`10W`):** Encounter and battle wild visitors (`Hit`, `Evade`, `Catch`) with segmented retro HP bars and animated 2-frame sprites (up to 3 visitors per stroll).
- **Dowsing Machine (`3W`):** Search 6 grass patches with 2 tries and `"It's near!"` / `"It's far away..."` proximity hints (up to 3 items per stroll).
- **Hourly Wake Gift & Bored System:** On wake/open (once every 60 minutes, 40% trigger chance), partners gift items from index `0..8` of the active route's 10-item table based on hourly steps (`>= 500`), award `+50W` if holding 3 items, share friendship-scaled Watts (`10W–50W`), or give a bored comment after an hour with `< 50` steps.
- **Real-World Weather Sync (OFF by default):** Opt-in coarse-location sync via [Open-Meteo](https://open-meteo.com/) (no API key required) displays live weather (`°C`) on the watch and energizes matching partner types.

### Phone Companion Hub & Standalone Walker (`:mobile`)
- **Standalone Phone Walker Mode (No Watch Required):** Enable **Phone Walker Mode** in the **Walker** tab to track daily steps directly via your phone's hardware step counter (`TYPE_STEP_COUNTER`) and use the full in-app **Handheld PKWalker** (PK Radar, Dowsing, Wake Gifts, Routes, and Return Stroll). Every action syncs bidirectionally whenever a Wear OS watch is connected.
- **Adaptive Dark-First UI:** Dark mode by default with Light and System Auto toggles; bottom `NavigationBar` when folded and `NavigationRail` + split panes when unfolded.
- **32 Scenic Routes (Gen 1–9):** Includes all **8 Pre-National** routes, **12 Post-National** routes, **7 Special** routes, and **5 dedicated Gen 5–9 regional routes** (*Unova Meadow*, *Kalos Promenade*, *Alola Coral Shore*, *Galar Wild Area*, *Paldea Crater*) inside a slide-in visual route drawer with custom biome artwork.
- **PKPark:** Display up to **30** Box companions in 4 selectable pixel-art habitats (*Sunlit Commons*, *Lakeside Pond*, *Autumn Woods*, *Starlit Clearing*) with wandering 2-frame sprites, thought bubbles, and an interactive **Field Journal**.
- **Awards / Achievements Hub:** Tracks steps, Watts, discovery (`Caught Something Rare`, `Caught Something Legendary`, `Sparkling Find`), companion hours (`5h / 10h / 50h / 100h`), first transfer, PKPark curator, and every Watt-gated route unlock across watch and phone—structured for future retroactive Google Play Games syncing.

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
1. `PKWalker-vX.Y.Z-phone.apk` -> Install directly on your **Android phone** (works both **standalone** with Phone Walker Mode and paired with a watch).
2. `PKWalker-vX.Y.Z-watch-app.apk` -> Sideload to your **Wear OS 5+ watch** *(optional if using Phone Walker standalone)*.
3. `PKWalker-vX.Y.Z-watch-face.apk` -> Sideload to your **Wear OS 5+ watch** *(optional)*.

### Sideloading to the Watch via ADB
On your watch, enable **Settings -> Developer options -> ADB debugging / Wireless debugging**, then run:
```bash
adb connect <watch-ip>:<port>
adb install -r PKWalker-v1.1.0-watch-app.apk
adb install -r PKWalker-v1.1.0-watch-face.apk
```
Then long-press your watch screen -> **Add watch face** -> select **PKWalker** (tap **Customize** to switch between *Classic Capsule* and *4-Shade LCD*).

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

- **PKForge Interop:** Export `.pk4`–`.pk9` files, PKSM `.bnk` banks, or Showdown pastes from PKForge and open/share/paste them into **PKWalker -> Transfers**. Raw `.pk*` binary bytes are preserved on round-trips with checksum updates.
- **Console Wi-Fi Bridge:** Connect your phone and modded 3DS/DSi/Switch to the same Wi-Fi network, launch **FTPD** on the console, choose the matching preset in **Transfers**, enter the console IP, and pull/push files with automatic timestamped `.bak` backups.

---

## Custom Sprite Packs

PKWalker ships with built-in procedural retro pixel sprites so no copyrighted game assets are distributed. You can import your own PNG or ZIP sprite pack (`0025.png`, `0025_shiny.png`, `#0001..#1025`) in **Settings -> Import Sprite PNG / ZIP Pack**—see [docs/SPRITE_PACKS.md](docs/SPRITE_PACKS.md) for full details.

---

## Contributing & License

Contributions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

PKWalker is completely free and open-source with no ads or locked features. If you enjoy the project and ever wish to leave an optional tip, there is a [Ko-fi page](https://ko-fi.com/xclouduk).

Licensed under the [MIT License](LICENSE).

> **Disclaimer:** PKWalker is an independent, unofficial fan-made open-source project and is not affiliated with, endorsed by, or associated with Nintendo, Creatures Inc., GAME FREAK Inc., or The Pokémon Company. No copyrighted game assets, ROMs, or sprites are included in this repository.
