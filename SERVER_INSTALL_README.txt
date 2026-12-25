Project Undead Realm — Dedicated Server Pack v1.2.8
===================================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Core Mod:  undead_realm_ballistics 1.2.4 (100% server-side compatible)

Setup Instructions:
1. Install the NeoForge 21.1.268 dedicated server into a fresh folder:
   java -jar neoforge-21.1.268-installer.jar --installServer
2. Copy mods/, config/, kubejs/, defaultconfigs/ (if present), user_jvm_args.txt,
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

Key Server Tuning Included:
- Distant Horizons 3.5.0 is now CLIENT-ONLY (removed from server to fix C2ME
  ClassCastException and drop 95 MB server SQLite load).
- Sable, Create Aeronautics, Ecliptic Seasons, BattleRoyale, ArmorScaling,
  InControl, GWOLF suite, TaCZ Pack Upgrader, and Berezka TaCZ Addon removed.
- Added Simple Enemy Mod (friendly RU/US, 12% gun drop, 35% ammo drop, no
  village garrisons, SEM profilers off), Combined Arms 0.1.8a (auto-allied
  RU<->US via Ballistics 1.2.4, derelict-only events, boosted 512m/1024m FOB
  support ranges, aggressive 2-OCPU #PERF. tuning), and Serene Seasons 10.1.0.9.
- server.properties: region-file-compression=lz4, simulation-distance=5, view-distance=7.
  (NOTE: online-mode is set to false to match our Tailscale private server — change to
   online-mode=true if hosting publicly!)
- All 6 Supply Radio channels & 134 offers are hot-reloadable via config/undead_realm_radio_trades.json
  (OP: /undeadrealm radio reload | /undeadrealm radio reset-trades).
