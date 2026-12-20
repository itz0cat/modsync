# ModSync

**ModSync** is a standalone client-side Fabric mod for **Minecraft 1.21.11** (Java 21) that checks a server's HTTPS mod manifest before connecting and uses [Hotwire](https://modrinth.com/mod/irenehotwire) (optional, compile-only, never bundled) to enable disabled mods or install missing Modrinth mods.

> ModSync is a Fabric mod — **not** a Minecraft client.

---

## Features

- Intercepts joining a configured server on the Multiplayer screen before connecting.
- Fetches the server's mod manifest asynchronously over **HTTPS**.
- Compares required `modId`s against installed mods via Hotwire (`api.getMods()`):
  - **Already installed & enabled**: connects normally.
  - **Installed but disabled (`!on()`)**: adds `.on(modId)` to the `ChangeRequest`.
  - **Missing**: adds `.add(slug)` (latest compatible) or `.add(slug, version)` (pinned Modrinth version ID).
- Respects Hotwire's required prompts:
  - Shows a dedicated install screen if Hotwire is not installed (linking to Modrinth).
  - Calls `api.showPrompt()` first and stops immediately if Hotwire opens its prompt.
  - Checks `api.findDownloadsWarning()` before calling `planChange(...)` and displays its text with countdown timer for acceptance (declining aborts planning and connecting).
- Shows a scrollable confirmation screen displaying `plan.getLines()` verbatim:
  - Disables **Install** and displays `plan.getBlockers()` when `plan.canApply()` is `false`.
  - Offers **Install and restart later** (`plan.acceptAtNextStart()`) when `plan.canWaitForNextStart()` is `true`, without connecting until restart.
- Displays live progress using Hotwire's `api.getStatus()` and `api.getProgress()`.
- Handles every outcome safely:
  - `DONE` with non-empty `atNextStart()`: prompts to restart and does **not** connect.
  - `DONE` with reason `FAULTS`: warns that a report was saved to `hotwire/reports`, letting the player choose **Connect Anyway** or **Back**.
  - `DONE` (clean): connects automatically.
  - `REFUSED` / `FAILED` / `NEEDS_REOPEN`: shows `result.message()` and does **not** connect.
- **Never** calls `.join()` on Hotwire futures from the game thread.
- **Modrinth only** — no CurseForge support or workarounds.

---

## Requirements

- **Minecraft**: `1.21.11`
- **Java**: `21` or newer
- **Fabric Loader**: `>=0.18.4`
- **Fabric API**: `0.141.3+1.21.11` (or compatible `1.21.11` build)
- **Hotwire** *(optional / suggested)*: [irenehotwire on Modrinth](https://modrinth.com/mod/irenehotwire) — required at runtime only when syncing servers listed in `config/modsync.json`.

---

## Configuration

On first launch, ModSync creates `config/modsync.json`:

```json
{
  "defaultPort": 25580,
  "ports": {
    "play.example.com": 25581
  },
  "trustedServers": []
}
```

- On Join, ModSync derives `http://<server-host>:<port>/modsync.json` (using `ports[host]` or `defaultPort` `25580`).
- Plain HTTP is allowed **only** for this server-derived URL.
- If the fetch fails or the server is not running [ModSyncServer](https://github.com/itz0cat/modsyncserver), ModSync connects normally.
- First time a server returns a manifest, ModSync displays the mod list and asks whether to trust it before saving the host to `trustedServers`.

### Manifest Format (`ModSyncServer`)

JSON array of entries:

```json
[
  {
    "modId": "zoomify",
    "projectId": "w7ThoJFB",
    "slug": "zoomify",
    "versionId": "<modrinth-version-id>",
    "versionNumber": "2.14.6+1.21.11"
  }
]
```

- Missing mods use `ChangeRequest.add(projectId, versionId)`.
- Installed-but-disabled mods use `ChangeRequest.on(modId)`.
- Installed mods with a different version are shown honestly as mismatches on the confirm screen, because Hotwire's public API has no supported call to move an installed mod to a specific version (`ChangeRequest.update(...)` always fetches the newest).

---

## Connection Flow

1. Player clicks **Join Server** on the Multiplayer screen.
2. If the server address has no manifest URL in `config/modsync.json`, connect normally.
3. If Hotwire is not loaded, show the **Hotwire Required** screen with a link to Modrinth.
4. Call `api.showPrompt()`; if it returns `true`, stop so the player can complete Hotwire's opening prompt first.
5. Check `api.findDownloadsWarning()`; if non-null, show its text and wait timer. Accepting calls `warning.accept()` and continues; declining cancels everything.
6. Fetch the manifest asynchronously over HTTPS and compare against `api.getMods()`.
7. If nothing is missing or disabled, connect normally.
8. Call `api.planChange(request)` with `.tag("modsync")` while displaying live progress.
9. Show `plan.getLines()` verbatim in **Confirm Mod Changes** with **Install** (enabled only if `plan.canApply()`), optional **Install and restart later** (only if `plan.canWaitForNextStart()`), and **Cancel**.
10. Apply the plan and handle `DONE` / `FAULTS` / `atNextStart()` / `REFUSED` / `FAILED` / `NEEDS_REOPEN` as described above.

---

## Hotwire Integration & Compliance

- Hotwire is declared under `"suggests"` only in `fabric.mod.json`.
- Gradle extracts `META-INF/jars/hotwire-core.jar` from Modrinth Maven (`https://api.modrinth.com/maven`) as `compileOnly` — Hotwire is **never** bundled and no Hotwire code is copied into this repository.
- Every reference to `dev.moon.hotwire.api.*` is isolated inside `dev.modsync.HotwireCompat` and gated behind `FabricLoader.getInstance().isModLoaded("hotwire")`.
- Fully standalone — separate from Kat and Cat Client.

---

## Building

Builds run on GitHub Actions (producing a single JAR in `build/libs/`, no sources JAR):

- Push to `main` builds and uploads the JAR as an Actions artifact.
- Pushing a `v*` tag (e.g. `v1.0.1`) builds and publishes the single JAR to [GitHub Releases](https://github.com/itz0cat/modsync/releases).

---

## Support & Bug Reports

Join the Discord server for support, questions, and bug reports:

**[https://discord.gg/pqCfsNytfa](https://discord.gg/pqCfsNytfa)**

---

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for version history and patch notes.

## License

Copyright (c) 2026 **itz0cat**. All rights reserved under the **PolyForm Strict License 1.0.0** — see [LICENSE](LICENSE) for the full text.

No redistribution, modification, bundling, or commercial use is permitted without prior written permission.
