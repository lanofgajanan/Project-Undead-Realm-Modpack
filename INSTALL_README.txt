Project Undead Realm — Client Modpack v1.2.5
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)
Core Mod:  undead_realm_ballistics 1.2.2

Recommended Install — Prism Launcher / Modrinth App / ATLauncher:
1. Drag and drop UNDEAD_REALM_MODPACK_V1.2.5.mrpack directly into your launcher.
2. The launcher automatically downloads Modrinth mods, installs NeoForge
   21.1.268, and places all configs, KubeJS scripts, custom mods, and pre-sorted
   zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install:
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.2.5.zip and copy mods/, config/, kubejs/,
   resourcepacks/, and options.txt into your instance's .minecraft/ (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.2.5:
- Radial Skill Tree Overhaul (100% server-side Puffish Skills 0.19.2):
  - All 8 class trees rebuilt into 43-node 6-spoke radial constellations (28 pts,
    cross-spoke synergies, capstones, themed colors & backgrounds).
  - Refreshed 31-node Drifter (remnant) radial wheel (16 pts out of 19 max).
  - Hardened 9-node circular Choose Class ring (strict single-class lock,
    starting_points=1, spent_points_limit=1, exclusive_root=true, no XP bar).
  - Fixed dead TaCZ ammo recovery/bonus procs, replaced blank builtin/entity icons,
    and closed all XP farming exploits (player, target dummy & Silk Touch ore loops).
- 7 Orbital Supply Drops + 27-Slot Launcher GUI (undead_realm_ballistics v1.2.2):
  - Added 5 safe specialized drops (0 Spore mobs):
    - Medic (7 Stacks), Ammo (8 Stacks), Construction (8 Stacks),
      Engineering (10 Stacks), Tactical (11 Stacks).
  - Alongside Normal (15 Stacks, safe) and Super (25 Stacks, 10+ Spore ambush).
  - Interactive 27-slot Orbital Drop Launcher GUI via /supplydrop gui (/drop gui)
    or Left-Click Slot 13 in /hq.
- Tiered Pre-Loaded TaCZ Ammo Boxes:
  - Normal & Ammo drops guarantee an Iron Ammo Box (upgrades to Gold).
  - Super drops guarantee a Gold Ammo Box (upgrades to Diamond).
- Includes everything from v1.2.4: Gun buyback buff + anti-exploit guards, Tactical
  HQ Chest GUI (/hq), hot-reloading JSON Supply Radio trades, ADS-free gun selling,
  DH 3.5.0 & JEI sync, Simple Voice Chat (24454/udp), and sorted zero-conflict keybinds.
