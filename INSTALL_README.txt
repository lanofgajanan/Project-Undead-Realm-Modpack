Project Undead Realm — Client Modpack v1.2.8
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)
Core Mod:  undead_realm_ballistics 1.2.4

Recommended Install — Prism Launcher / Modrinth App / ATLauncher:
1. Drag and drop UNDEAD_REALM_MODPACK_V1.2.8.mrpack directly into your launcher.
2. The launcher automatically downloads Modrinth mods, installs NeoForge
   21.1.268, and places all configs, KubeJS scripts, custom mods, and pre-sorted
   zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install:
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.2.8.zip and copy mods/, config/, kubejs/,
   resourcepacks/, and options.txt into your instance's .minecraft/ (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.2.8 (undead_realm_ballistics 1.2.4 — Allied Factions, Derelicts-Only & 2-OCPU Perf):
- NEW MODS ADDED:
  - [TaCZ/SBW] Combined Arms 0.1.8a (tacz_sewv) — NPCs crew Superb Warfare tanks,
    helicopters, mortars, and TOWs; Doctrine Ledger, Tactical Data Terminal, Quick
    Command Wheel, Xaero's World Map RTS Panel & Frontline Territory Mode, Handheld
    Radio (Simple Voice Chat nets), Medics (PlayerRevive auto-revive), Combat Engineers,
    FOB fortifications (sandbags, trenches, helipads, runways, ammo stockpiles, FPAS),
    and desert/forest outposts.
  - TaCZ: Simple Enemy Mod (UNOFFICIAL PORT 1.21.1-0.1.6-hotfix.1) — RU/US hostile
    factions and recruitable allied PMCs (Recruit Table, 16 Emeralds default) with
    tactical cover, suppression, hearing, and squad combat memory.
  - Serene Seasons 10.1.0.9 — lightweight Glitchfiend replacement for Ecliptic Seasons
    with native ToughAsNails seasonal temperature integration, Calendar, and Season Sensor.
- REMOVED FOR PERFORMANCE (client + server unless noted):
  - Create Aeronautics + Sable + Veil (client), Ecliptic Seasons, TaCZ Pack Upgrader,
    GWOLF's API + GWOLFLib + Mod File Verifier API + End Memory Leak API,
    Berezka API TaCZ Addon, InControl, Custom BattleRoyale, TaCZ Armor Scaling.
  - Distant Horizons 3.5.0 removed from SERVER only (still kept on clients — fixes
    the server-side C2ME ClassCastException and removes 95 MB server SQLite load!).
  - Kept hidden dependencies of kept mods: resourcefulconfig (structure_layout_optimizer),
    berezka_api (the_lost_city), and client-only anvianslib (SodiumExtraInformation).
- ALLIED FACTIONS & ZERO-WAR SUPPORT MODE (v1.2.8 / Ballistics 1.2.4):
  - Auto-allies RU <-> US on server start (autoAllyCombinedArmsFactions = true) +
    ruUnitsFriendly = true, usUnitsFriendly = true so soldiers NEVER fight each other
    or players — they fight Spore, monsters & Pillagers!
  - Atmospheric Derelict events (wrecked vehicle + 3 stranded survivors) stay ON.
  - Heavy wars/invasions/convoys/garrisons/shelling/naval/air-war events turned OFF.
  - Boosted FOB call-in ranges: Heli Evac 512m, Plane Command 1024m, Mortar Radio 1024m.
  - Aggressive 2-OCPU #PERF. tuning: pathSearchesPerTick=1, wideScanEnabled=false,
    groundFarLodBlocks=64, idleWander/Hybrid=false, SEM profilers disabled.
  - Economy: gunDropChance = 0.12 (12%), ammoDropChance = 0.35 (35%).
- NEW ZERO-CONFLICT KEYBINDS (auto-applied in options.txt):
  - SEM Commander Menu: ; | Quick Command Wheel: ' | TDT: , | Map Markers: .
  - Dismiss Toast: Backslash | Spawn Zone Map: 0 | Voice Order: F6 | RTS Panel: F7 | Frontline: F8
- Includes everything from v1.2.6 (Ballistics 1.2.4 Ch.6 Bio-Salvage, Daily Bio-Surge,
  Ammo Boxes, Copper trades, 43-node radial skill trees, 7 Supply Drops & /hq GUI).
