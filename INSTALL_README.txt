Project Undead Realm — Client Modpack v1.2.2
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)
Core Mod:  undead_realm_ballistics 1.1.0

Recommended Install — Prism Launcher / Modrinth App / ATLauncher (~101 MB):
1. Drag and drop UNDEAD_REALM_MODPACK_V1.2.2.mrpack directly into your launcher.
2. The launcher automatically downloads Modrinth mods, installs NeoForge
   21.1.268, and places all configs, KubeJS scripts, custom mods, and pre-sorted
   zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install (~456 MB):
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.2.2.zip and copy mods/, config/, kubejs/,
   resourcepacks/, and options.txt into your instance's .minecraft/ (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.2.2:
- Undead Realm Ballistics v1.1.0:
  - Coordinate-Selectable Orbital Supply Drops (/supplydrop & /drop):
    - Normal Supply Drop (10 Cash Stacks): loaded T2/T3 gun, ammo, attachment, meds,
      plates, food & grenades — SAFE, zero Spore mobs!
    - Super Supply Drop (15 Cash Stacks): loaded T3/T4 primary + secondary gun, rare
      ammo mod, silencer/optic, heavy meds, C4, steel & fuel — spawns 10 Spore mobs!
    - Smoke flare column, 15s countdown, safe replaceable-block landing, auto-refund if blocked.
  - ADS-Free Gun Selling (fixes TaCZ right-click aiming blocking sales):
    - Channel 5 (107.6 MHz Salvage): open with an empty hand — every un-modded TaCZ gun in
      your inventory appears at the top as a 1-click buyback offer.
    - /sellgun [confirm|appraise] & /appraise commands when within 8 blocks of a Supply Radio.
  - Expanded Atmospheric Radio: 26 informative lore/mechanics broadcasts + 4 rotating live
    telemetry dispatches (Community Goal, Market/Discounts, Orbital Grid, Towers/Blood Moon).
- Server & Client Sync:
  - Distant Horizons upgraded to 3.5.0 (server-side LOD streaming tuned with savedLodsOnly=true).
  - JEI (+ MezzConfig) now synced on both server and client.
  - Simple Voice Chat configured on port 24454/udp over Tailscale.
  - Includes all v1.2.1 pre-sorted zero-conflict keybinds & trimmed pack size.
