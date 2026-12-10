# Contributing to PKWatch

Thanks for helping improve **PKWatch**!

## Development Setup

1. Open the repository root in **Android Studio** (Ladybug or newer) with **JDK 17** and **Android SDK 35**.
2. Run Gradle sync.
3. Verify the pure Kotlin core tests pass before opening a PR:
   ```bash
   ./gradlew :shared:test
   ```
   (Or `gradle :shared:test` if using a system Gradle installation.)

## Code & Style Guidelines

- Follow standard Kotlin official code style (`kotlin.code.style=official`).
- Keep pure gameplay rules, catalogs, and binary codecs in `:shared` with unit tests under `shared/src/test`.
- Keep `:watchface` strictly declarative Watch Face Format v2 XML/resources (`android:hasCode="false"`).
- Maintain `applicationId = "com.pkwalker.app"` in both `:mobile` and `:wear` so Wear OS Data Layer sync keeps working.

## Important Asset & Legal Policy

- **Never commit** copyrighted sprites, ripped game assets, ROMs, `.sav` files, `.bnk` banks, `.pk*` files, or signing keystores.
- Procedural placeholder sprites and user-imported sprite packs (`docs/SPRITE_PACKS.md`) are used so the repository stays clean.
