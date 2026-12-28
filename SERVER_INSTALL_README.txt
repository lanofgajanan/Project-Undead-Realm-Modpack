Project Undead Realm — Dedicated Server Pack v1.3.0
===================================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Core Mod:  undead_realm_ballistics 1.3.0 (100% server-side compatible)

Setup Instructions:
1. Install the NeoForge 21.1.268 dedicated server into a fresh folder:
   java -jar neoforge-21.1.268-installer.jar --installServer
2. Copy mods/, config/, defaultconfigs/, kubejs/, user_jvm_args.txt,
   and server.properties from this archive into the server folder.
3. Accept the Minecraft EULA by creating eula.txt containing:
   eula=true
4. Open / forward required ports:
   - 25565/tcp (Minecraft)
   - 24454/udp (Simple Voice Chat)
5. Start the server:
   ./run.sh   (Linux)   or   run.bat   (Windows)
   (TaCZ automatically generates tacz/ defaults on first start.)

Java & JVM Notes:
- Allocate 4G–7G RAM (user_jvm_args.txt is pre-tuned with -Xms4G -Xmx7G G1GC).
- IMPORTANT: user_jvm_args.txt includes -XX:+UseCompactObjectHeaders (Java 24+/25 only).
  - Recommended: OpenJDK 25 (runs out of the box).
  - If using Java 21, remove the `-XX:+UseCompactObjectHeaders` line from user_jvm_args.txt.

What's New in v1.3.0 (116 Server Mods):
- Undead Realm Ballistics 1.3.0: Field Tablet (/squad, F9, HQ slot 8), company
  fleet/crew/treasury/dispatch systems, Black Hawk (ashvehicle:uh_60) emergency
  and prepaid Distress Beacon extractions, A.R.K. auto-revive rescue gear,
  Raven-style squad insertions, updated Ch.6 Bio-Salvage single-item Spore
  economy (24 non-craftable sales, craftable tumor excluded), and 8 server-safe
  mixins (CLIENT_REF_COUNT=0).
- AshVehicle 4.6.1-0.8.9.2 (GPL-3.0, Authors: Arusan, SamLam140330): modern
  military aircraft/vehicles including MH-60M and UH-60 Black Hawk. Includes
  local SuperbWarfare 0.8.9.2-hotfix compatibility adapter (patches/AshCompat.java
  in the GitHub repository).
- Gore Plus 1.1.0 (CurseForge: gore-plus): realistic voxel wounds, blood effects,
  TaCZ gunshot gore, and short-lived ragdolls. Pre-tuned via defaultconfigs/ and
  config/ goreplus-server.toml for visual-only gore (dropAllGear=false,
  injuries=false, undeadLives=0, players=false, villagerFear=false, maxBodies=8,
  bodySeconds=30, maxPieces=24, pieceSeconds=12).
- Server tuning preserved from v1.2.9: Distant Horizons 3.5.0 is client-only,
  Combined Arms 0.1.8a derelict-only + 2-OCPU #PERF., SEM 12% gun / 35% ammo
  drops, Serene Seasons 10.1.0.9, region-file-compression=lz4, simulation-distance=5.
  (NOTE: online-mode is set to false to match our Tailscale private server — change
   to online-mode=true if hosting publicly!)
- All 6 Supply Radio channels are hot-reloadable via config/undead_realm_radio_trades.json
  (OP: /undeadrealm radio reload | /undeadrealm radio reset-trades).
