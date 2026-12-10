# Custom Sprite Packs

PKWatch ships with built-in procedural retro pixel sprites so no copyrighted game assets are distributed with the app. You can import your own custom pixel-art sprites at any time.

## Supported Naming Conventions

Name each transparent-background PNG by its 4-digit (or unpadded) **National Dex ID**:

- Standard sprite: `0025.png` (or `25.png`)
- Shiny sprite (optional): `0025_shiny.png` (or `25_shiny.png`)

Supported National Dex range: `#0001` through `#1025` (Generations 1–9).

## Importing Into PKWatch

1. Place your PNG files inside a `.zip` archive (flat or in folders) — or select a single `.png` file.
2. Open **PKWatch Companion** on your phone -> **Sprites & Help** -> **Import Sprite PNG / ZIP Pack**.
3. Imported sprites are synced over Wear OS Data Layer to your watch.

## Rendering & Always-On Display Behavior

- **Full-Color Theme:** Renders your PNG sprites with crisp nearest-neighbor scaling.
- **Authentic 4-Shade LCD Theme:** Automatically quantizes non-transparent pixels into 4 retro monochrome LCD shades (`#0F380F`, `#306230`, `#8BAC0F`, `#D4E8A0`) while keeping the background transparent.
- **Always-On Display (AOD):** Automatically brightens sprite shades on pure `#000000` AMOLED black to keep burn-in risk and on-pixel ratio low.
