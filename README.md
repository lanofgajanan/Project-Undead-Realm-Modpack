# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **Create**, **TFMG**, **Immersive Engineering**, **SuperbWarfare**, custom class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.2)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.2.mrpack`** *(recommended)* | ~101 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 106 Modrinth mods directly from CDN) |
| **`UNDEAD_REALM_MODPACK_V1.2.2.zip`** | ~456 MB | **TLauncher / manual / offline installs** — self-contained with all 156 mods |
| **`undead_realm_ballistics-1.1.0.jar`** | ~258 KB | Standalone custom gameplay mod (already bundled inside both modpacks above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for step-by-step setup and recommended Java 21 ZGC flags, and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.2 (`undead_realm_ballistics` v1.1.0)

- **Coordinate-Selectable Orbital Supply Drops (`/supplydrop`, `/drop`)** — call a safe **Normal Supply Drop** (`10` Cash Stacks, zero Spore mobs) or a high-risk **Super Supply Drop** (`15` Cash Stacks, T3/T4 rifles + rare ammo mod + C4 + steel/fuel, spawns `10` Spore mobs) to your chosen Overworld `(x, z)` with flare smoke descent and auto-refund protection.
- **ADS-Free Gun Selling** — fixes TaCZ right-click aiming blocking gun sales: open any Supply Radio on **Channel 5 (`107.6 MHz • Salvage`)** with an empty hand for 1-click inventory buyback offers, or stand within 8 blocks and use **`/appraise`** / **`/sellgun [confirm]`**.
- **Expanded Informative Atmospheric Radio** — `26` lore & mechanics broadcasts plus `4` rotating live telemetry dispatches (Active Goal, Chapter/Market Discounts, Orbital Grid, and Tower Fuel + Blood Moon Countdown).
- **Server & Client Sync** — Distant Horizons upgraded to `3.5.0` (server tuned with `savedLodsOnly=true` to eliminate live chunk-gen lag spikes), JEI (+ MezzConfig) synced on server & client, Simple Voice Chat configured on `24454/udp` over Tailscale.
- **Includes everything from v1.2.1** — pre-sorted zero-conflict keybinds (`options.txt`), trimmed pack size (removed duplicate `tacz/` folder & bloat jars), Spore AP armor gating, Dead Island 2 melee/noise loop, fixed Ballistics Manual, Bio-Satellite, Orbital Relay, Comm Towers, Squad Tools, and Saturday Blood Moon Sieges.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Class skill trees (Pufferfish's Skills), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 251 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
