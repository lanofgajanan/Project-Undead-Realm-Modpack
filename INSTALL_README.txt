Project Undead Realm — Client Modpack v1.2.6
=============================================
Minecraft: 1.21.1
Modloader: NeoForge 21.1.268
Java:      Java 21 (64-bit)
Core Mod:  undead_realm_ballistics 1.2.3

Recommended Install — Prism Launcher / Modrinth App / ATLauncher:
1. Drag and drop UNDEAD_REALM_MODPACK_V1.2.6.mrpack directly into your launcher.
2. The launcher automatically downloads Modrinth mods, installs NeoForge
   21.1.268, and places all configs, KubeJS scripts, custom mods, and pre-sorted
   zero-conflict keybinds (options.txt).

Manual / TLauncher / Offline Install:
1. Create a fresh Minecraft 1.21.1 instance with NeoForge 21.1.268.
2. Extract UNDEAD_REALM_MODPACK_V1.2.6.zip and copy mods/, config/, kubejs/,
   resourcepacks/, and options.txt into your instance's .minecraft/ (or minecraft/) folder.
   (Note: TaCZ automatically extracts its default gun pack into tacz/ on first launch.
   options.txt ONLY sets keybinds + autoJump:false — your graphics/FOV stay yours!)

Performance Settings:
- Allocate 4096 MB - 6144 MB RAM (recommended: 6144 MB).
- Recommended JVM args (smooth low-stutter GC on Java 21):
  -XX:+UseZGC -XX:+ZGenerational -XX:+ZUncommit -XX:ZUncommitDelay=30

What's New in v1.2.6 (undead_realm_ballistics 1.2.3):
- New 6th Supply Radio Channel — Ch.6 (111.4 MHz • Bio-Salvage (Spore)):
  - 25 non-craftable Spore sell offers (Ch.1, non-discountable):
    - Tier 1 bulk mob drops: 8–11 Cash (fiber, claw, armor, tendons, fang, spike,
      tumor, wing membrane, innards, spine segment).
    - Tier 2 organs & lab drops: 7–18 Cash (heart, cerebrum, sacks, sickle/shield
      fragments, spleen, organoid membrane, documents, vigil eye = 2 Stacks).
    - Tier 3 Calamity boss trophies: 5–6 Cash Stacks (ligaments, fins, amalgamated
      heart, hyperbolized liver, acidic gland).
  - Expensive Chapter 3 ONLY Bio-Research gear (discountable):
    - Syringe (6 Cash Stacks), Ice Canister (10 Cash Stacks), P.C.I. (36 Cash Stacks).
- Daily Bio-Research Surge (+50% Cash):
  - 1 rotating Spore item pays +50% Cash each day (rotates midnight IST),
    pinned at the top of Ch.6 and announced on Atmospheric Radio live dispatches.
- Tiered TaCZ Ammo Boxes in Ch.1 (Arms & Ammo):
  - Iron Ammo Box (2 Stacks, Ch.1), Gold (5 Stacks, Ch.2), Diamond (10 Stacks, Ch.3).
- Copper Ingot Trades:
  - Buy 12x Copper Ingot for 6 Cash on Ch.4 (Industrial).
  - Sell 16x Copper Ingot for 3 Cash on Ch.5 (Salvage) — zero arbitrage.
- Includes everything from v1.2.5: 43-node radial class skill trees, 7 Supply Drops
  + 27-slot Launcher GUI, tiered pre-loaded Ammo Boxes in drops, Tactical HQ GUI (/hq),
  ADS-free gun selling, DH 3.5.0 & JEI sync, Voice Chat (24454/udp), sorted keybinds.
