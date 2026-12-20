# ModSync

Client-side Fabric mod for **Minecraft 1.21.11** (Java 21) that checks a server's HTTPS mod manifest before connecting and uses [Hotwire](https://modrinth.com/mod/irenehotwire) (optional, compile-only, never bundled) to enable disabled mods or install missing Modrinth mods.

ModSync is a standalone Fabric mod — **not** a Minecraft client.

## Configuration

Config file: `config/modsync.json`

```json
{
  "servers": {
    "play.example.com": "https://example.com/mods.json"
  }
}
```

Manifest JSON format (must be served over `https://`):

```json
[
  { "modId": "zoomify", "slug": "zoomify", "version": "" },
  { "modId": "sodium", "slug": "sodium", "version": "<modrinth-version-id>" }
]
```

- Leave `version` empty to request the newest compatible Modrinth release.
- Set `version` to a Modrinth version ID to pin an exact version.
- Modrinth only (no CurseForge support).

## Hotwire Integration & Compliance

- Hotwire is declared in `fabric.mod.json` under `"suggests"` only and added as `compileOnly` from `META-INF/jars/hotwire-core.jar` via Modrinth Maven (`https://api.modrinth.com/maven`).
- Hotwire is never bundled and no Hotwire code is copied into this repository.
- All Hotwire API calls are isolated in `dev.modsync.HotwireCompat` and gated behind `FabricLoader.getInstance().isModLoaded("hotwire")`.
- Calls `api.showPrompt()` first and stops if it returns `true`.
- Checks `api.findDownloadsWarning()` before `planChange(...)` and displays its text for player acceptance.
- Never calls `.join()` on Hotwire futures from the game thread.

## Support & Bug Reports

Join the Discord server for support and bug reports: [https://discord.gg/pqCfsNytfa](https://discord.gg/pqCfsNytfa)
