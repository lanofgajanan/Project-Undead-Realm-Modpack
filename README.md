# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **Create**, **TFMG**, **Immersive Engineering**, **SuperbWarfare**, radial class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.5)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.5.mrpack`** *(recommended)* | ~101.34 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 106 Modrinth mods directly from CDN) |
| **`UNDEAD_REALM_MODPACK_V1.2.5.zip`** | ~456.16 MB | **TLauncher / manual / offline installs** — self-contained with all 156 mods |
| **`undead_realm_ballistics-1.2.2.jar`** | ~311 KB | Standalone custom gameplay mod (already bundled inside both modpacks above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for step-by-step setup and recommended Java 21 ZGC flags, and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.5 (`undead_realm_ballistics` v1.2.2)

- **Radial Skill Tree Overhaul (100% server-side)** — All 8 class trees rebuilt into **43-node 6-spoke radial constellations** (`28` pts, cross-spoke synergies, capstones, themed colors & backgrounds), refreshed **31-node Drifter** (`remnant`, `16` pts out of `19` max), and hardened **9-node circular `Choose Class`** (strict single-class lock with `starting_points: 1`, `spent_points_limit: 1`, `exclusive_root: true`, and no XP bar). Fixed dead TaCZ ammo recovery/bonus procs, replaced blank `builtin/entity` icons, and closed all XP farming exploits (PvP, Target Dummy & Silk Touch ore loops).
- **7 Orbital Supply Drops + 27-Slot Launcher GUI (`/supplydrop gui`, `/hq` Slot 13)** — Added **5 safe specialized drops** (0 Spore mobs) alongside Normal (`15` Stacks) and Super (`25` Stacks, `10+` Spore ambush):
  - **Medic (`7` Stacks)** — Medkits, golden apples, healing/regen potions, water, rations & armor plates.
  - **Ammo (`8` Stacks)** — Matching ammo stacks, secondary caliber, gunpowder, grenades & ammo mod roll.
  - **Construction (`8` Stacks)** — Concrete, deepslate, treated wood, sandbags, barbed wire & SecurityCraft gear.
  - **Engineering (`10` Stacks)** — Create shafts/cogs/brass, IE steel/coils/components, TFMG plates & tools.
  - **Tactical (`11` Stacks)** — Elite attachments, armor plates, smoke/frag grenades, claymores & backpack roll.
- **Tiered Pre-Loaded TaCZ Ammo Boxes** — Normal & Ammo drops guarantee a pre-loaded **Iron Ammo Box** (upgrades to **Gold** on Armory Surplus, Spec-Ops Jackpot, or 30% roll); Super drops guarantee a **Gold Ammo Box** (upgrades to **Diamond** on Armory Surplus, Spec-Ops Jackpot, Blood Signal, or 45% roll).
- **Includes everything from v1.2.4, v1.2.3 & v1.2.2** — Gun buyback buff + anti-exploit guards, Tactical HQ Chest GUI (`/hq`), hot-reloading JSON Supply Radio trades, ADS-free gun selling (Ch.5 & `/sellgun`), 26 atmospheric radio broadcasts + 4 live telemetry dispatches, Distant Horizons `3.5.0` & JEI sync, Simple Voice Chat (`24454/udp`), pre-sorted zero-conflict keybinds, Spore AP armor gating, Dead Island 2 loop, and Saturday Blood Moon Sieges.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Radial class skill trees (Puffish Skills 0.19.2), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 251 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
