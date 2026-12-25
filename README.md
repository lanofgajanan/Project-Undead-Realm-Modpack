# Project-Undead-Realm-Modpack

This modpack is one of the biggest and most time-consuming modpacks I've ever made.
I've been working on it for a long time — it's got everything you'd want in an infection apocalypse: **Spore**, **TaCZ**, **SuperbWarfare**, **[TaCZ/SBW] Combined Arms**, **Simple Enemy Mod**, **Create**, **TFMG**, **Immersive Engineering**, **Serene Seasons**, radial class skill trees, and a unified custom gameplay mod (**Undead Realm Ballistics**).

---

## Download (v1.2.8)

Grab the latest release from the [Releases page](https://github.com/lanofgajanan/Project-Undead-Realm-Modpack/releases/latest):

| File | Size | Best For |
|---|---:|---|
| **`UNDEAD_REALM_MODPACK_V1.2.8.mrpack`** *(recommended)* | ~192.21 MB | **Prism Launcher / Modrinth App / ATLauncher** — drag & drop 1-click install (downloads 99 Modrinth mods from CDN + bundles 47 others incl. Combined Arms & SEM) |
| **`UNDEAD_REALM_MODPACK_V1.2.8.zip`** | ~486.72 MB | **TLauncher / manual / offline installs** — self-contained with all 146 client mods |
| **`UNDEAD_REALM_SERVER_V1.2.8.zip`** | ~441.56 MB | **Dedicated server hosting** — clean 114-mod server pack (configs, KubeJS, tuned `user_jvm_args.txt` & `server.properties`; no world/logs/secrets) |
| **`undead_realm_ballistics-1.2.4.jar`** | ~317 KB | Standalone custom gameplay mod (already bundled inside all packs above) |

> See [`INSTALL_README.txt`](INSTALL_README.txt) for client setup, [`SERVER_INSTALL_README.txt`](SERVER_INSTALL_README.txt) for dedicated server setup (including Java 25 vs Java 21 notes), and [`PLAYER_GUIDE.md`](PLAYER_GUIDE.md) for gameplay mechanics, commands, and sorted keybinds.

---

## What's New in v1.2.8 (`undead_realm_ballistics` v1.2.4 — Allied Factions, Derelicts-Only & 2-OCPU Perf)

- **Automatic RU ↔ US Faction Alliance (`autoAllyCombinedArmsFactions = true`)** — `undead_realm_ballistics 1.2.4` automatically runs `sewv diplomacy pair side ru side us ally` on every server start (zero per-tick cost). With `ruUnitsFriendly = true` and `usUnitsFriendly = true`, **soldiers never fight each other or players** — everyone fights **Spore**, zombies & **Pillagers**!
- **Derelicts ON, Heavy Wars OFF** — Atmospheric **Derelict** events (wrecked vehicle at `15%` HP + up to `3` stranded survivors) stay enabled while invasions, convoys, village garrison tanks, base shelling, naval battles, and ambient air/ground wars are turned off.
- **Boosted FOB Support Call-In Ranges** — Heli Evac **`512m`**, Plane Air-Strike/Command **`1024m`**, Mortar/Artillery Radio **`1024m`**.
- **Aggressive 2-OCPU `#PERF.` Lag Optimization** — `pathSearchesPerTick = 1`, `pathMaxVisitedNodes = 256`, `pathSearchRange = 24`, `wideScanEnabled = false`, `groundFarLodBlocks = 64.0`, `coverBakeNanosPerTick = 1000000`, `engineerDrones = false`, `towAuto = false`, `autoManMortar = false`, `combatEngineerDig = false`, `autoEntrench = false`, `idleWander/Hybrid = false`, `unitCorpseMaxPerDimension = 16`, `unitCorpseDespawnMinutes = 8`, SEM Spark/tick profilers off, `enableVillageGarrison = false`.
- **Includes everything from v1.2.7** — Combined Arms `0.1.8a`, Simple Enemy Mod, Serene Seasons `10.1.0.9`, Distant Horizons `3.5.0` client-only, removed Sable/Aeronautics/Ecliptic/BattleRoyale/ArmorScaling/etc., and `258` zero-conflict keybinds.

---

## Repository Layout

- `undead-realm-ballistics/` — Source code (`src/`) and build script (`build.sh`) for the custom NeoForge 1.21.1 gameplay mod.
- `kubejs/` — Radial class skill trees (Puffish Skills 0.19.2), 8 starter kits, Enhanced Celestials overrides, and scripts.
- `config/` — Key synced server/client gameplay configs (`undead_realm_ballistics.toml`, `undead_realm_radio_trades.json`, `sem-common.toml`, `tacz_sewv-server.toml`, `sereneseasons/`, `tacz-common.toml`, `securitycraft-server.toml`, `lootr-common.toml`, `playerrevive.json`, and `tacz_attributes_addon/`).
- `options.txt` — Portable pre-sorted keybinds (`version:3955`, `autoJump:false`, 258 `key_*` bindings; no personal graphics/audio settings).
- `PLAYER_GUIDE.md` & `INSTALL_README.txt` — Full player manual, commands, keybind cheat sheet, and install guide.
