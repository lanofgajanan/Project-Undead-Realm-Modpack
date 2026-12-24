Project Undead Realm — Client Modpack v1.2.1
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)

Recommended Install — Prism Launcher / Modrinth App / ATLauncher (~102 MB):
1. Drag and drop UNDEAD_REALM_MODPACK_V1.2.1.mrpack directly into your launcher.
2. The launcher automatically downloads 106 Modrinth mods, installs NeoForge
   21.1.268, and places all configs, KubeJS scripts, custom mods, and pre-sorted
   zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install (~456 MB):
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.2.1.zip and copy mods/, config/, kubejs/,
   resourcepacks/, and options.txt into your instance's .minecraft/ (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.2.1:
- Pre-sorted, zero-conflict keybinds (options.txt) — cleaned up 30+ colliding keys
  across TaCZ, Xaero's Map, Voice Chat, Sophisticated Backpacks, Aircraft & Tech mods.
  Full cheat sheet included in PLAYER_GUIDE.md!
- Unbound useless Creative/Debug keys (Save/Load Toolbar, Ecliptic/InControl debug,
  KubeDex, IE Magnet on 'S', duplicate TaCZ crawl, disabled SuperbWarfare gun keys).
- Includes everything from v1.2.0: trimmed pack size (removed duplicate tacz/ folder,
  bloat jars & caches), .mrpack distribution, Orbital Bio-Satellite, Orbital Relay,
  Comm Towers, Squad Tools, loaded Supply Radio guns + safety lock, fixed Ballistics
  Manual, Saturday Blood Moon schedule, and all anti-dupe/bug fixes.
