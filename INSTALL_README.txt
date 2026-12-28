Project Undead Realm — Client Modpack v1.3.0
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)
Core Mod:  undead_realm_ballistics 1.3.0

Recommended Install — Prism Launcher / Modrinth App / ATLauncher:
1. Drag and drop UNDEAD_REALM_MODPACK_V1.3.0.mrpack directly into your launcher.
2. The launcher automatically downloads Modrinth mods, installs NeoForge
   21.1.268, and places all configs, defaultconfigs, KubeJS scripts, custom mods,
   and pre-sorted zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install:
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.3.0.zip and copy mods/, config/, defaultconfigs/,
   kubejs/, resourcepacks/, and options.txt into your instance's .minecraft/
   (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.3.0 (Field Tablet, Black Hawk Extraction, AshVehicle & Gore Plus 1.1.0):
- UNDEAD REALM BALLISTICS 1.3.0:
  - Native Field Tablet (F9, /squad, or HQ slot 8) with 7 sections, Support detail
    pages (/squad view 6..9), and searchable /squad orders reference.
  - Company Command System: create/manage companies, ranks, handover, treasury
    (deposit/withdraw/reserve/daily cap), home pads, fleet registration, crew
    assignments, and automatic opt-in ammo refill from FOB stock.
  - Black Hawk (ashvehicle:uh_60) Emergency Extraction & Prepaid Distress Beacon
    (hold Use for 100 consecutive ticks / 5s) + A.R.K. auto-revive rescue gear
    (200 ticks per equipped kit), plus Raven-style MH-60M/UH-60 squad insertions
    and routine contractor helicopter pickups/deployments (superbwarfare:ah_6).
  - Updated Bio-Salvage (Ch.6) single-item Spore economy (24 non-craftable sales,
    craftable tumor removed).
  - 8 server-safe mixins: CrewSeatMixin, PassengerGuardMixin, FleetAccessMixin,
    BoatCollisionMixin, CraftingMenuMixin, MerchantMenuMixin, AbstractArrowMixin,
    MerchantOfferMixin + Hologram API client crash fix.
- ASHVEHICLE 4.6.1-0.8.9.2 (GPL-3.0, Authors: Arusan, SamLam140330):
  - Adds MH-60M, UH-60 Black Hawk, and additional modern military aircraft/vehicles.
  - Includes local compatibility adapter (patches/AshCompat.java in repo) aligning
    getOBB->getObb for SuperbWarfare 0.8.9.2-hotfix, uh-60->uh_60 data filename,
    and replacing an invalid tank item icon with vanilla minecart.
- GORE PLUS 1.1.0 (CurseForge: gore-plus):
  - Realistic voxel wounds, blood spray/pools, TaCZ gunshot gore, and ragdolls.
  - Pre-tuned via defaultconfigs/goreplus-server.toml & config/goreplus-server.toml
    for visual-only gore (dropAllGear=false, injuries=false, undeadLives=0,
    players=false, villagerFear=false, maxBodies=8, bodySeconds=30, maxPieces=24,
    pieceSeconds=12) to preserve pack balance and 2-OCPU server performance.
- Includes everything from v1.2.9 (Combined Arms 0.1.8a, Simple Enemy Mod, Serene
  Seasons 10.1.0.9, client-only Distant Horizons 3.5.0, 43-node radial skill trees,
  7 Supply Drops, /hq GUI, and zero-conflict keybinds).
