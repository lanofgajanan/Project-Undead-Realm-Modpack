Project Undead Realm — Client Modpack v1.2.4
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)
Core Mod:  undead_realm_ballistics 1.2.1

Recommended Install — Prism Launcher / Modrinth App / ATLauncher:
1. Drag and drop UNDEAD_REALM_MODPACK_V1.2.4.mrpack directly into your launcher.
2. The launcher automatically downloads Modrinth mods, installs NeoForge
   21.1.268, and places all configs, KubeJS scripts, custom mods, and pre-sorted
   zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install:
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.2.4.zip and copy mods/, config/, kubejs/,
   resourcepacks/, and options.txt into your instance's .minecraft/ (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.2.4:
- Undead Realm Ballistics v1.2.1 (gun buyback buff + anti-exploit):
  - Gun buyback 2-3 cash stacks scaling by tier; resale-profit loops closed; rare high-value guns in drops.
  -
  - Interactive Tactical HQ Chest GUI (/hq, /terminal, /menu):
    - Pure server-side 27-slot command dashboard with live icon tooltips, glints,
      and left/right-click shortcuts for Sitrep, Bio-Sat, Relay, Towers, Drops,
      Goals, Daily Contract, Hall of Fame, Gun Selling, Squad Comms & AP Cheat Sheet.
  - Upgraded Clickable/Hoverable Chat Dashboards across every system (Bio-Sat,
    Relay, Towers, Supply Drops, Goals, Sitrep, Stats, Contracts, Hall of Fame,
    Sellgun & login briefing) + screen titles on major milestones.
  - Orbital Supply Drop Rebalance & Modifiers (/supplydrop, /drop):
    - Normal Supply Drop raised to 15 Cash Stacks (safe, 0 Spore mobs).
    - Super Supply Drop raised to 25 Cash Stacks (spawns 10+ Spore mobs).
    - Live BossBar countdown, touchdown screen titles within 120m, guaranteed core +
      chance-based bonus loot, and 6 weighted Random Drop Modifiers (Standard Manifest,
      Armory Surplus, Field Hospital, Ordnance Cache, Spec-Ops Jackpot, Rough Re-entry)
      plus a 25% Blood Signal event on Super Drops (+4 elite Spore, +15% loot chance).
  - Hot-Reloading JSON Supply Radio Trades (config/undead_realm_radio_trades.json):
    - All 101 offers across 5 channels + 17 gun buyback prices editable without
      rebuilding the mod (OP: /undeadrealm radio reload | reset-trades).
    - Gold Ingot sell trade buffed to 5 Cash (Supply Radio Ch.5, Weaponsmith, Trader).
  - Bug Fixes & Hardening:
    - HQ GUI carried-item deletion guard + menu broadcast sync.
    - Eliminated duplicate Tower error line when clicking Towers outside coverage.
    - Reused 10s Bio-Satellite sweep cache across HQ GUI & Radio live dispatches.
    - Barrel put() splits over-stacked ammo cleanly across consecutive slots.
    - Cleaned up duplicate C4 slot on Super Drops with Ordnance Cache.
    - Safe ResourceLocation.tryParse + cost/result stack clamping for user-edited JSON trades.
- Includes all v1.2.2 features: ADS-free gun selling (Ch.5 & /sellgun), 26 informative
  radio broadcasts + 4 live telemetry dispatches, DH 3.5.0 & JEI sync, Voice Chat on
  24454/udp, and v1.2.1 pre-sorted zero-conflict keybinds.
