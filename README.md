# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **Create**, **TFMG**, **Immersive Engineering**, **SuperbWarfare**, custom class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.4)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.4.mrpack`** *(recommended)* | ~101 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 106 Modrinth mods directly from CDN) |
| **`UNDEAD_REALM_MODPACK_V1.2.4.zip`** | ~456 MB | **TLauncher / manual / offline installs** — self-contained with all 156 mods |
| **`undead_realm_ballistics-1.2.1.jar`** | ~298 KB | Standalone custom gameplay mod (already bundled inside both modpacks above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for step-by-step setup and recommended Java 21 ZGC flags, and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.4 (`undead_realm_ballistics` v1.2.1)

- **Gun Buyback Buff + Anti-Exploit** — guns now sell for 2–3 Cash Stacks scaling by tier (pistols 18 → rifles 27–30 Cash), but can never be resold for more than 90% of the cheapest discounted Supply Radio price (pistol buy prices raised), and high-value guns are rare in Supply Drops.

- **Interactive Tactical HQ Chest GUI (`/hq`, `/terminal`, `/menu`)** — pure server-side 27-slot dashboard with live tooltips, glints, and left/right-click shortcuts for Sitrep, Bio-Satellite, Orbital Relay, Comm Towers, Supply Drops, Weekly Goal, Daily Contract/Stats, Hall of Fame/Last Death, Sell/Appraise Gun, Squad Comms, and the AP Combat Cheat Sheet.
- **Upgraded Clickable/Hoverable Chat Dashboards** — framed interactive panels across `/bio-satellite`, `/relay`, `/tower`, `/supplydrop`, `/goal`, `/sitrep`, `/stats`, `/contract`, `/realmhall`, `/sellgun`, and the login briefing, plus screen titles on major milestones.
- **Orbital Supply Drops Rebalance & Modifiers (`/supplydrop`, `/drop`)** — **Normal (`15` Cash Stacks, safe)** and **Super (`25` Cash Stacks, `10+` Spore)** drops with a live **BossBar countdown**, touchdown screen titles within `120m`, guaranteed core + chance-based bonus loot, **6 weighted Random Drop Modifiers** (`Standard Manifest`, `Armory Surplus`, `Field Hospital`, `Ordnance Cache`, `Spec-Ops Jackpot`, `Rough Re-entry`), and a **25% `Blood Signal`** event on Super Drops (`+4` elite Spore, `+15%` bonus loot chance).
- **Hot-Reloading JSON Supply Radio Trades (`config/undead_realm_radio_trades.json`)** — all `101` offers across `5` channels and `17` gun buyback prices are editable without rebuilding (OP: `/undeadrealm radio reload` | `reset-trades`). **Gold Ingot** sell trade buffed to **`5` Cash** across Supply Radio Ch.5, Weaponsmith, and Wandering Trader.
- **8 Bug Fixes & Hardening** — HQ GUI carried-item deletion guard & menu broadcast sync, removed duplicate Tower error message when outside coverage, reused `10s` Bio-Satellite sweep cache across HQ GUI & Radio dispatches, barrel `put()` splits over-stacked ammo cleanly across consecutive slots, removed duplicate C4 slot on Super Drops with `Ordnance Cache`, and safe `ResourceLocation.tryParse` + cost/result stack clamping for user-edited JSON trades.
- **Includes everything from v1.2.2 & v1.2.1** — ADS-free gun selling (Ch.5 & `/sellgun`), 26 informative radio broadcasts + 4 live telemetry dispatches, Distant Horizons `3.5.0` & JEI sync, Simple Voice Chat (`24454/udp`), pre-sorted zero-conflict keybinds, Spore AP armor gating, Dead Island 2 loop, and Saturday Blood Moon Sieges.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Class skill trees (Pufferfish's Skills), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 251 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
