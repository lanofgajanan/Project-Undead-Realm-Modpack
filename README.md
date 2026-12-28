# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **SuperbWarfare**, **[TaCZ/SBW] Combined Arms**, **AshVehicle**, **Gore Plus**, **Simple Enemy Mod**, **Create**, **TFMG**, **Immersive Engineering**, **Serene Seasons**, radial class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.3.0)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.3.0.mrpack`** *(recommended)* | ~219.94 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 99 Modrinth mods from CDN + bundles 49 others incl. Combined Arms, AshVehicle, Gore Plus & SEM) |
| **`UNDEAD_REALM_MODPACK_V1.3.0.zip`** | ~514.46 MB | **TLauncher / manual / offline installs** — self-contained with all 148 client mods |
| **`UNDEAD_REALM_SERVER_V1.3.0.zip`** | ~459.92 MB | **Dedicated server hosting** — clean 116-mod server pack (configs, defaultconfigs, KubeJS, tuned `user_jvm_args.txt` & `server.properties`; no world/logs/secrets) |
| **`undead_realm_ballistics-1.3.0.jar`** | ~483 KB | Standalone custom gameplay mod (already bundled inside all packs above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for client setup, [`SERVER_INSTALL_README.txt`](SERVER_INSTALL_README.txt) for dedicated server setup (including Java 25 vs Java 21 notes), [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics and sorted keybinds, and [`SQUAD_ORDERS.md`](SQUAD_ORDERS.md) for all 48 Field Tablet / `/squad` orders.

---

## What's New in v1.3.0 (`undead_realm_ballistics` v1.3.0 — Field Tablet, Black Hawk Extraction, AshVehicle & Gore Plus)

- **Native Field Tablet (`F9`, `/squad`, HQ Slot 8):**
  - 7 native sections + Support detail pages (`/squad view 6..9`) wired to `/relay`, `/bio-satellite`, `/goal`, and `/contract`.
  - Searchable `/squad orders` command reference (48 orders; see [`SQUAD_ORDERS.md`](SQUAD_ORDERS.md)).
- **Company Command System:**
  - Create/manage companies, ranks, leadership handover, home pads, treasury (`deposit`/`withdraw`/`reserve`/daily spending cap), fleet registration, crew assignments, and opt-in automatic ammo refill from FOB stock.
  - Commanders can board and inspect registered company vehicle inventories; members can board empty-handed when a driver is seated.
- **Black Hawk Extraction, Rescue Gear & Squad Insertions:**
  - **Emergency Extraction (`72 RC`)** and **Prepaid Distress Beacon** (hold Use 100 consecutive ticks / 5s) deploy `ashvehicle:uh_60` Black Hawks.
  - **A.R.K.** (Curios charm or explicit PMC gear) auto-revives downed units after 200 ticks.
  - Routine contractor trips (`/squad hire` `36 RC`, `/squad hiredeploy <x> <z>` `45 RC`) remain on `superbwarfare:ah_6`.
  - Raven-style MH-60M/UH-60 squad insertions with native ropes and landing fallback.
- **AshVehicle `4.6.1-0.8.9.2` (GPL-3.0, Authors: Arusan, SamLam140330):**
  - Adds MH-60M, UH-60 Black Hawk, and modern military aircraft/vehicles.
  - Locally adapted for SuperbWarfare `0.8.9.2-hotfix` compatibility — source patch included at [`patches/AshCompat.java`](patches/AshCompat.java) (renames `getOBB` → `getObb`, aligns `uh-60.json` → `uh_60.json`, and replaces an invalid tank item icon with vanilla minecart).
- **Gore Plus `1.1.0` (CurseForge: `gore-plus`):**
  - Realistic voxel wounds, blood spray/pools, TaCZ gunshot gore, and short-lived ragdolls.
  - Pre-tuned via `defaultconfigs/goreplus-server.toml` & `config/goreplus-server.toml` for **visual-only gore** (`dropAllGear=false`, `injuries=false`, `undeadLives=0`, `players=false`, `villagerFear=false`, `maxBodies=8`, `bodySeconds=30`, `maxPieces=24`, `pieceSeconds=12`).
- **Bio-Salvage Ch.6 Update & 8 Server-Safe Mixins (`CLIENT_REF_COUNT=0`):**
  - Single-item Spore costs & RC payouts (`24` non-craftable sales; craftable tumor removed; `133` total offers across 6 channels).
  - Mixins: `CrewSeatMixin`, `PassengerGuardMixin`, `FleetAccessMixin`, `BoatCollisionMixin`, `CraftingMenuMixin`, `MerchantMenuMixin`, `AbstractArrowMixin`, `MerchantOfferMixin` + Hologram API client concurrency fix.
- **Includes everything from v1.2.9–v1.2.7** — Combined Arms `0.1.8a`, Simple Enemy Mod, Serene Seasons `10.1.0.9`, client-only Distant Horizons `3.5.0`, 43-node radial skill trees, 7 Supply Drops, `/hq` GUI, and `259` zero-conflict keybinds.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`), tests (`tests/`), and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `patches/AshCompat.java` — GPL-3.0 local compatibility adapter source for AshVehicle `4.6.1-0.8.9.2` + SuperbWarfare `0.8.9.2-hotfix`.
- `kubejs/` — Radial class skill trees (Puffish Skills 0.19.2), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` & `defaultconfigs/` — Synced gameplay configs (`goreplus-server.toml`, `lootr-common.toml`, `playerrevive.json`, `securitycraft-server.toml`, `sem-common.toml`, `sereneseasons/`, `spore-startup.toml`, `superbwarfare-server.toml`, `tacz-common.toml`, `tacz_attributes_addon/`, `tacz_sewv-server.toml`, `undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, `259` `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md`, `SQUAD_ORDERS.md`, `INSTALL_README.txt`, `SERVER_INSTALL_README.txt` — Full player manual, order reference, and install guides.
