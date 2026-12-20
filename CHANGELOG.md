# Changelog

All notable changes to **ModSync** are documented in this file.

## [1.0.1] - 2026-12-20

### Added
- Support and bug report Discord contact link (`https://discord.gg/pqCfsNytfa`) in `fabric.mod.json` and `README.md`.
- Strict license (`LICENSE` — PolyForm Strict License 1.0.0, Copyright (c) 2026 itz0cat).
- `CHANGELOG.md` and expanded `README.md` covering configuration, manifest schema, connection flow, and Hotwire compliance.
- Automated release notes generation on `v*` tags in GitHub Actions.

### Fixed
- Used the exact `dev.moon.hotwire.api.ApiStatus` (`state()`, `progress()`, `message()`) and `dev.moon.hotwire.api.SwitchProgress` (`running()`, `fraction()`, `step()`, `subject()`) fields verified against `hotwire-core.jar` in CI so the progress screen shows human-readable status text and accurate progress bar values.

## [1.0.0] - 2026-12-20

### Added
- Initial client-side Fabric mod scaffold for Minecraft `1.21.11` (Java 21).
- Compile-only Hotwire integration isolated in `HotwireCompat` via Modrinth Maven (`META-INF/jars/hotwire-core.jar`), with `"hotwire": "*"` in `"suggests"` only.
- Asynchronous HTTPS manifest fetcher (`config/modsync.json` mapping server addresses to manifest URLs).
- Full multiplayer pre-connect flow: Hotwire missing screen, `api.showPrompt()`, `api.findDownloadsWarning()`, disabled-mod re-enable (`.on(modId)`), missing-mod install (`.add(slug)` / `.add(slug, version)`), scrollable `ConfirmPlanScreen`, `Install and restart later`, live `ProgressScreen`, and `FaultsWarningScreen`.
- GitHub Actions workflow building a single JAR artifact and publishing releases on `v*` tags.
