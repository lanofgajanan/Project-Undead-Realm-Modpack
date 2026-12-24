# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **Create**, **TFMG**, **Immersive Engineering**, **SuperbWarfare**, custom class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.1)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.1.mrpack`** *(recommended)* | ~101 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 106 Modrinth mods directly from CDN) |
| **`UNDEAD_REALM_MODPACK_V1.2.1.zip`** | ~456 MB | **TLauncher / manual / offline installs** — self-contained with all 156 mods |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for step-by-step setup and recommended Java 21 ZGC flags, and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.1

- **Pre-sorted zero-conflict keybinds (`options.txt`)** — resolved 30+ colliding keys across TaCZ, Xaero's Map, Voice Chat, Sophisticated Backpacks, Aircraft, and tech mods (unbound useless debug/creative junk).
- **Much smaller downloads** — removed the duplicate pre-extracted `tacz/` folder (~58 MB / 4,421 files), bloat/server-only jars (`CrashAssistant`, `ftbbackups2`, `immersive_optimization`), and caches; added `.mrpack` distribution (~80% smaller than v1.1.0).
- **Unified `undead-realm-ballistics` mod** — Spore AP armor gating, Dead Island 2 melee/noise loop, Survivor Cash economy, 5-channel Supply Radio (loaded guns, attachment safety lock, double-sneak sell confirmation), fixed live **Ballistics Manual** (70 guns), **Orbital Bio-Satellite** (`/bio-satellite`), **Black Market Orbital Relay** (`/relay`, `/resupply`), **Co-op Outpost Comm Towers** (`/tower`), **Squad Tools & Daily Contracts** (`/sos`, `/ping`, `/lastdeath`, `/contract`, `/stats`, `/sitrep`), and scheduled **Saturday Blood Moon Sieges** (`18:00–22:00 IST`).
- **Synced configs & bug fixes** — disabled random Enhanced Celestials Blood Moons, fixed Gunsmith ammo bonus dupe exploit, discount arbitrage, Blood Moon dimension safety, TaCZ friendly fire/sound anger, SecurityCraft team ownership, Lootr blast resistance, and PlayerRevive glowing downed teammates.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Class skill trees (Pufferfish's Skills), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 251 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
- `*_SKILL_TREE.md`, `BALANCE_SPREADSHEET.md`, `SKILL_TREE_DESIGN.md` — Design and balance docs for extended development.
