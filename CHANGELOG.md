# Changelog

All notable changes to **ModSync** are documented in this file.

## [1.1.0] - 2026-12-20

### Added
- Automatic server-derived manifest discovery: on Join, fetches `http://<server-host>:25580/modsync.json` (port configurable per server in `config/modsync.json`). Plain HTTP is allowed **only** for this server-derived URL.
- Silent fallback: if the manifest fetch fails or ModSyncServer is absent, connects normally.
- First-time server trust prompt (`TrustServerScreen`) listing all required mods and persisting trusted hosts in `config/modsync.json`.
- Version mismatch detection comparing `ModState.version()` against `versionNumber` from the server manifest. Because Hotwire's `ChangeRequest` API has no supported method to move an already-installed mod to a specific Modrinth version (`.update(...)` always updates to newest, `.add(id, ver)` is for missing mods only), mismatches are displayed honestly on the confirm screen.

### Changed
- Missing mods are requested via `.add(projectId, versionId)` (falling back to `slug` only if `projectId` is absent); disabled mods continue to use `.on(modId)`.
- `ConfirmPlanScreen` now always renders `blockers` / version mismatch warnings even when `plan.canApply()` is `true` for the remaining installable mods.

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
