# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **SuperbWarfare**, **[TaCZ/SBW] Combined Arms**, **Simple Enemy Mod**, **Create**, **TFMG**, **Immersive Engineering**, **Serene Seasons**, radial class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.7)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.7.mrpack`** *(recommended)* | ~192.21 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 99 Modrinth mods from CDN + bundles 47 others incl. Combined Arms & SEM) |
| **`UNDEAD_REALM_MODPACK_V1.2.7.zip`** | ~486.72 MB | **TLauncher / manual / offline installs** — self-contained with all 146 client mods |
| **`UNDEAD_REALM_SERVER_V1.2.7.zip`** | ~441.56 MB | **Dedicated server hosting** — clean 114-mod server pack (configs, KubeJS, tuned `user_jvm_args.txt` & `server.properties`; no world/logs/secrets) |
| **`undead_realm_ballistics-1.2.3.jar`** | ~316 KB | Standalone custom gameplay mod (already bundled inside all packs above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for client setup, [`SERVER_INSTALL_README.txt`](SERVER_INSTALL_README.txt) for dedicated server setup (including Java 25 vs Java 21 notes), and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.7 (Combined Arms + SEM + Serene Seasons + Performance Overhaul)

- **New Mods Added (`Client + Server`):**
  - **[TaCZ/SBW] Combined Arms `0.1.8a`** (`tacz_sewv-0.1.8a-mc1.21.1.jar`) — NPCs crew Superb Warfare vehicles & emplacements; Doctrine Ledger, Tactical Data Terminal, Quick Command Wheel, Xaero's World Map RTS Panel & Frontline Territory Mode, Handheld Radio (Simple Voice Chat nets + fire missions), FOB fortifications (Quarters Bench, Parking Field, Ammo Stockpile, Helipad, Runway, Sandbags, Trenches, FPAS), Medics (`PlayerRevive` auto-revive), Combat Engineers, Corpse & Spore awareness, and desert/forest military outposts.
  - **TaCZ: Simple Enemy Mod (UNOFFICIAL PORT `1.21.1-0.1.6-hotfix.1`)** — Hostile RU/US TaCZ-equipped patrols & recruitable allied PMCs (`Recruit Table`, `16` Emeralds default) with smart cover, suppression, tactical hearing, and squad combat memory.
  - **Serene Seasons `10.1.0.9`** — Lightweight (`159 KB`) Glitchfiend replacement for Ecliptic Seasons (`10.1 MB`) with native **ToughAsNails** seasonal temperature integration, Calendar, and Season Sensor.
- **Removed for Performance:**
  - **Client + Server:** Create Aeronautics + Sable + Veil *(client)*, Ecliptic Seasons, TaCZ Pack Upgrader, GWOLF's API + GWOLFLib + Mod File Verifier API + End Memory Leak API, Berezka API TaCZ Addon, InControl, Custom BattleRoyale, TaCZ Armor Scaling.
  - **Server only (`DistantHorizons 3.5.0` kept on clients!):** Eliminates the `95 MB` server SQLite load and fixes the server-side `C2ME` `ClassCastException`.
  - **Hidden deps kept:** `resourcefulconfig` (`structure_layout_optimizer`), `berezka_api` (`the_lost_city`), and client-only `anvianslib` (`SodiumExtraInformation`).
- **Tuned Server Defaults (`sem-common.toml` & `tacz_sewv-server.toml`):**
  - **Economy:** `gunDropChance = 0.12` (12%), `ammoDropChance = 0.35` (35%), hostile RU/US factions.
  - **Base safety:** `shellingEventsEnabled = false`, `autoBoardStealsPlayerVehicles = false`.
  - **2-OCPU smoothness:** `largeCombatEventsEnabled = false`, `navalEventsEnabled = false`, `planesInEvents = false`, `overflightEventsEnabled = false`, `eventMarksPerPlayer = 1`, `eventMarkCooldownSeconds = 420`, `structureVehicleMaxCount = 2`, `unitCorpseMaxPerDimension = 20`, `unitCorpseDespawnMinutes = 10` (ground patrols, armored vehicles, convoys, derelicts, FOBs, rare helicopters & `pmcRevive` enabled).
- **New Zero-Conflict Keybinds (`258` keys, `0` conflicts):**
  - `;` SEM Commander Menu · `'` (hold) Quick Command Wheel · `,` Tactical Data Terminal · `.` Map Markers · `\` Dismiss Notification · `0` Spawn Zone Map · `F6` Voice Order · `F7` RTS Panel · `F8` Frontline Tool.
- **Includes everything from v1.2.6–v1.2.2** — Ballistics `1.2.3` Ch.6 Bio-Salvage, Daily Bio-Surge (`+50%` Cash), tiered TaCZ Ammo Boxes, Copper trades, 43-node radial skill trees, 7 Supply Drops + 27-slot Launcher GUI, Tactical HQ GUI (`/hq`), ADS-free gun selling, Simple Voice Chat (`24454/udp`), and Saturday Blood Moon Sieges.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Radial class skill trees (Puffish Skills 0.19.2), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`, `sem-common.toml`, `tacz_sewv-server.toml`, `sereneseasons/`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 258 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
