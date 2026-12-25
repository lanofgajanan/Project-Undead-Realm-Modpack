# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **SuperbWarfare**, **[TaCZ/SBW] Combined Arms**, **Simple Enemy Mod**, **Create**, **TFMG**, **Immersive Engineering**, **Serene Seasons**, radial class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.9)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.9.mrpack`** *(recommended)* | ~192.22 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 99 Modrinth mods from CDN + bundles 47 others incl. Combined Arms & SEM) |
| **`UNDEAD_REALM_MODPACK_V1.2.9.zip`** | ~486.72 MB | **TLauncher / manual / offline installs** — self-contained with all 146 client mods |
| **`UNDEAD_REALM_SERVER_V1.2.9.zip`** | ~441.57 MB | **Dedicated server hosting** — clean 114-mod server pack (configs, KubeJS, tuned `user_jvm_args.txt` & `server.properties`; no world/logs/secrets) |
| **`undead_realm_ballistics-1.2.5.jar`** | ~321 KB | Standalone custom gameplay mod (already bundled inside all packs above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for client setup, [`SERVER_INSTALL_README.txt`](SERVER_INSTALL_README.txt) for dedicated server setup (including Java 25 vs Java 21 notes), and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.9 (`undead_realm_ballistics` v1.2.5 — Bugfixes, 3 New Mixins & Anti-Cheese)

- **3 New Server-Safe Mixins (`CLIENT_REF_COUNT=0`):**
  - **`MerchantMenuMixin`** — fixes the live `ClassCastException: SupplyRadioMerchant cannot be cast to Entity` crash on Shift-Click trading.
  - **`AbstractArrowMixin`** — fixes the live `ReportedException: Saving entity NBT -> Cannot encode empty ItemStack` crash on chunk save.
  - **`MerchantOfferMixin`** — blocks both **Zombie-Villager curing** and **Hero of the Village** discounts on all Cash/Gun villager trades (including pre-existing villagers), closing the Weaponsmith → Supply Radio Ch.5 infinite-cash loop.
- **Cross-Mod Ally Synergy & Anti-Cheese:**
  - Allied RU/US/PMC soldiers are shielded from player friendly fire (`preventAlliedSoldierFriendlyFire = true`), excluded from Gunshot Noise Aggro & Slayer Momentum, drop zero loot if killed by a player, and apply **suppressive chip damage** (`0.25x` T2, `0.20x` T3, `0.15x` T4) against armored Spore instead of bouncing 100% of bullets.
  - **Villager Gun Pricing Aligned:** `glock_17`, `m1911`, and `db_short` raised to `36` Cash (`priceMultiplier = 0.0f`) to match Supply Radio Ch.1.
  - **PMC Recruiting Tied to Cash Economy:** `recruitItem = "undead_realm_ballistics:cash_bundle"`, `recruitPrice = 6` (`54` Cash). `unitCorpseRu` / `unitCorpseUs` disabled (`unitCorpsePmc = true` stays ON).
  - **Puffish Skills XP Anti-Cheese:** All 10 categories exclude `#undead_realm_ballistics:no_skill_xp` (players, dummies, villagers, wandering traders, iron golems & allied soldiers).
- **Clean Boot Datapacks:** Fixed `tacz:use_magic_damage_on` (corrected `spore:gazenbreacher` / `spore:stahl`, marked `required: false`) and fixed broken `createimmersivetacz:nitropowder_fluid` recipe (now uses IE `dust_saltpeter` or TFMG `nitrate_dust`).
- **Includes everything from v1.2.8–v1.2.7** — Auto-allied RU ↔ US, Derelicts-only events, boosted `512m`/`1024m` FOB support ranges, 2-OCPU `#PERF.` optimization, Combined Arms `0.1.8a`, Simple Enemy Mod, Serene Seasons `10.1.0.9`, client-only Distant Horizons `3.5.0`, and `258` zero-conflict keybinds.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Radial class skill trees (Puffish Skills 0.19.2), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`, `sem-common.toml`, `tacz_sewv-server.toml`, `sereneseasons/`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 258 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
