# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **Create**, **TFMG**, **Immersive Engineering**, **SuperbWarfare**, radial class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.6)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.6.mrpack`** *(recommended)* | ~101.34 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 106 Modrinth mods directly from CDN) |
| **`UNDEAD_REALM_MODPACK_V1.2.6.zip`** | ~456.16 MB | **TLauncher / manual / offline installs** — self-contained with all 156 client mods |
| **`UNDEAD_REALM_SERVER_V1.2.6.zip`** | ~436.40 MB | **Dedicated server hosting** — clean 125-mod server pack (configs, KubeJS, tuned `user_jvm_args.txt` & `server.properties`; no world/logs/secrets) |
| **`undead_realm_ballistics-1.2.3.jar`** | ~316 KB | Standalone custom gameplay mod (already bundled inside all packs above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for client setup, [`SERVER_INSTALL_README.txt`](SERVER_INSTALL_README.txt) for dedicated server setup (including Java 25 vs Java 21 notes), and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.6 (`undead_realm_ballistics` v1.2.3)

- **New 6th Supply Radio Tab — Ch.6 (`111.4 MHz • Bio-Salvage (Spore)`)** — 25 non-craftable Spore sell offers (Ch.1, non-discountable):
  - **Tier 1 Bulk (`8–11` Cash):** `32x` fiber → `8`, `16x` claw → `1 Stack`, `16x` armor → `10`, `12x` tendons → `1 Stack`, `8x` fang → `1 Stack`, `8x` spike → `1 Stack`, `8x` tumor → `11`, `6x` wing membrane → `11`, `4x` innards → `1 Stack`, `6x` spine → `11`.
  - **Tier 2 Organs & Lab (`7–18` Cash):** heart `7`, cerebrum `8`, `2x` alveolic sack `10`, sickle frag `10`, `2x` shield frag `11`, spleen `11`, `2x` corrosive sack `12`, `4x` organoid membrane `13`, documents `13`, `vigil_eye` → **`2 Stacks (18)`**.
  - **Tier 3 Calamity Trophies (`5–6` Cash Stacks):** ligaments / fins → `5 Stacks (45)`; amalgamated heart / hyperbolized liver / acidic gland → `6 Stacks (54)`.
  - **Expensive Chapter 3 Bio-Research Gear (discountable):** `Syringe` (`6` Stacks), `Ice Canister` (`10` Stacks), and `P.C.I.` (`36` Stacks).
- **Daily Bio-Research Surge (`+50%` Cash)** — 1 rotating Spore item pays `+50%` Cash each day (rotates midnight IST), pinned at the top of Ch.6 and announced on Atmospheric Radio live dispatches.
- **Tiered TaCZ Ammo Boxes in Ch.1 (`Arms & Ammo`)** — Empty **Iron** (`2` Stacks, Ch.1), **Gold** (`5` Stacks, Ch.2), and **Diamond** (`10` Stacks, Ch.3).
- **Copper Ingot Trades** — Buy `12x` for `6` Cash on Ch.4 (`Industrial`); sell `16x` for `3` Cash on Ch.5 (`Salvage`) — zero arbitrage.
- **Server Modpack Added** — First release bundling a clean, verified **`UNDEAD_REALM_SERVER_V1.2.6.zip`** alongside the client packs.
- **Includes everything from v1.2.5–v1.2.2** — 43-node radial class skill trees, 7 Supply Drops + 27-slot Launcher GUI, tiered pre-loaded Ammo Boxes in drops, gun buyback buff + anti-exploit guards, Tactical HQ Chest GUI (`/hq`), hot-reloading JSON trades (`134` offers across `6` channels, auto-migrating older configs), ADS-free gun selling, Distant Horizons `3.5.0` & JEI sync, Simple Voice Chat (`24454/udp`), pre-sorted zero-conflict keybinds, and Saturday Blood Moon Sieges.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Radial class skill trees (Puffish Skills 0.19.2), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 251 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
