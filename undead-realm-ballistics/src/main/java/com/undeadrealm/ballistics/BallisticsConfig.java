package com.undeadrealm.ballistics;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Heavily documented common config for Undead Realm Ballistics.
 * Generated at: config/undead_realm_ballistics.toml
 * Works identically on singleplayer and dedicated servers.
 */
public final class BallisticsConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // [general]
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING;

    // [penetration]
    public static final ModConfigSpec.DoubleValue TIER2_REQUIRED_AP;
    public static final ModConfigSpec.DoubleValue TIER3_REQUIRED_AP;
    public static final ModConfigSpec.DoubleValue TIER4_REQUIRED_AP;
    public static final ModConfigSpec.DoubleValue HEADSHOT_AP_BONUS;
    public static final ModConfigSpec.BooleanValue EXPLOSIVE_BYPASSES_DEFLECTION;
    public static final ModConfigSpec.DoubleValue PARTIAL_PENETRATION_BAND;
    public static final ModConfigSpec.DoubleValue PARTIAL_PENETRATION_MIN_MULTIPLIER;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GUN_AP_OVERRIDES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BYPASS_GUN_IDS;

    // [noise]
    public static final ModConfigSpec.BooleanValue ENABLE_GUNSHOT_NOISE;
    public static final ModConfigSpec.DoubleValue DEFAULT_NOISE_RADIUS;
    public static final ModConfigSpec.DoubleValue SILENCER_NOISE_MULTIPLIER;
    public static final ModConfigSpec.IntValue NOISE_COOLDOWN_MS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CALIBER_NOISE_RADII;

    // [synergy]
    public static final ModConfigSpec.BooleanValue ENABLE_ARMOR_CRACK;
    public static final ModConfigSpec.DoubleValue ARMOR_CRACK_AP_REDUCTION;
    public static final ModConfigSpec.IntValue ARMOR_CRACK_DURATION_MS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ARMOR_CRACK_WEAPONS;
    public static final ModConfigSpec.BooleanValue ENABLE_SLAYER_MOMENTUM;
    public static final ModConfigSpec.DoubleValue SLAYER_KILL_HEAL_AMOUNT;
    public static final ModConfigSpec.DoubleValue SLAYER_GUN_DAMAGE_BONUS;
    public static final ModConfigSpec.IntValue SLAYER_MOMENTUM_DURATION_MS;
    public static final ModConfigSpec.IntValue SLAYER_MOMENTUM_COOLDOWN_MS;

    // [mobs]
    public static final ModConfigSpec.BooleanValue AUTO_DETECT_SPORE_TIERS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TIER2_ENTITY_OVERRIDES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TIER3_ENTITY_OVERRIDES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TIER4_ENTITY_OVERRIDES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXEMPT_ENTITY_IDS;

    // [feedback]
    public static final ModConfigSpec.BooleanValue USE_ACTION_BAR;
    public static final ModConfigSpec.IntValue FEEDBACK_COOLDOWN_MS;
    public static final ModConfigSpec.IntValue MAX_DEFLECTION_MESSAGES_PER_TIER;
    public static final ModConfigSpec.BooleanValue PLAY_RICOCHET_SOUND;
    public static final ModConfigSpec.BooleanValue SPAWN_RICOCHET_SPARKS;

    // [melee]
    public static final ModConfigSpec.BooleanValue ENABLE_MELEE_BONUS;
    public static final ModConfigSpec.DoubleValue DEFAULT_MELEE_MULTIPLIER;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> WEAPON_MULTIPLIERS;

    // [class_crafting]
    public static final ModConfigSpec.BooleanValue ENABLE_CLASS_EXCLUSIVE_RECIPES;
    public static final ModConfigSpec.BooleanValue ENABLE_GUNSMITH_AMMO_BONUS;
    public static final ModConfigSpec.DoubleValue AMMO_BONUS_GUNNER;
    public static final ModConfigSpec.DoubleValue AMMO_BONUS_GHOST;
    public static final ModConfigSpec.DoubleValue AMMO_BONUS_RECON;
    public static final ModConfigSpec.DoubleValue AMMO_BONUS_BREACHER;
    public static final ModConfigSpec.DoubleValue AMMO_BONUS_TECHNICIAN;

    // [loot]
    public static final ModConfigSpec.BooleanValue ENABLE_TIERED_LOOT;
    public static final ModConfigSpec.BooleanValue INCLUDE_MODDED_CHESTS;
    public static final ModConfigSpec.BooleanValue RAIDERS_DROP_STOLEN_CASH;
    public static final ModConfigSpec.DoubleValue RAIDER_CASH_CHANCE;
    public static final ModConfigSpec.IntValue RAIDER_CASH_MIN;
    public static final ModConfigSpec.IntValue RAIDER_CASH_MAX;

    // [trades]
    public static final ModConfigSpec.BooleanValue ENABLE_CUSTOM_TRADES;

    // [bloodmoon]
    public static final ModConfigSpec.BooleanValue ENABLE_BLOODMOON;
    public static final ModConfigSpec.ConfigValue<String> BLOODMOON_TIMEZONE;
    public static final ModConfigSpec.IntValue BLOODMOON_DAY_OF_WEEK;
    public static final ModConfigSpec.IntValue BLOODMOON_START_HOUR;
    public static final ModConfigSpec.IntValue BLOODMOON_END_HOUR;
    public static final ModConfigSpec.LongValue BLOODMOON_DAY_LENGTH_TICKS;
    public static final ModConfigSpec.LongValue BLOODMOON_NIGHT_START_TICK;
    public static final ModConfigSpec.IntValue BLOODMOON_NIGHT1_WAVE1;
    public static final ModConfigSpec.IntValue BLOODMOON_NIGHT1_WAVE2;
    public static final ModConfigSpec.IntValue BLOODMOON_NIGHT2_WAVE1;
    public static final ModConfigSpec.IntValue BLOODMOON_NIGHT2_WAVE2;
    public static final ModConfigSpec.BooleanValue BLOODMOON_ENABLE_REWARDS;
    public static final ModConfigSpec.IntValue BLOODMOON_MIN_KILLS;
    public static final ModConfigSpec.IntValue BLOODMOON_SIEGE_DURATION_SECONDS;

    // [supply_radio]
    public static final ModConfigSpec.BooleanValue ENABLE_SUPPLY_RADIO;
    public static final ModConfigSpec.BooleanValue ENABLE_RADIO_GUN_BUYBACK;
    public static final ModConfigSpec.IntValue RADIO_MAX_USES_PER_SESSION;

    // [community]
    public static final ModConfigSpec.BooleanValue ENABLE_SERVER_CHAPTERS;
    public static final ModConfigSpec.IntValue STARTING_CHAPTER;
    public static final ModConfigSpec.BooleanValue AUTO_ADVANCE_CHAPTERS;
    public static final ModConfigSpec.BooleanValue ENABLE_COMMUNITY_GOALS;
    public static final ModConfigSpec.BooleanValue ENABLE_ATMOSPHERIC_RADIO;
    public static final ModConfigSpec.IntValue RADIO_INTERVAL_MINUTES;
    public static final ModConfigSpec.BooleanValue ENABLE_BIOMONITOR_ALERTS;
    public static final ModConfigSpec.BooleanValue ENABLE_CALAMITY_ALERTS;

    // [combined_arms]
    public static final ModConfigSpec.BooleanValue AUTO_ALLY_COMBINED_ARMS_FACTIONS;
    public static final ModConfigSpec.BooleanValue PREVENT_ALLIED_SOLDIER_FRIENDLY_FIRE;
    public static final ModConfigSpec.DoubleValue ALLIED_SOLDIER_SPORE_CHIP_MULTIPLIER;

    // [satellite]
    public static final ModConfigSpec.BooleanValue ENABLE_BIO_SATELLITE;
    public static final ModConfigSpec.IntValue SAT_HULL_TARGET;
    public static final ModConfigSpec.IntValue SAT_AVIONICS_TARGET;
    public static final ModConfigSpec.IntValue SAT_FUEL_TARGET;
    public static final ModConfigSpec.IntValue SAT_BIO_SAMPLE_TARGET;
    public static final ModConfigSpec.IntValue SAT_CASH_STACKS_TARGET;
    public static final ModConfigSpec.IntValue SAT_SCAN_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue SAT_HOURLY_BROADCAST_MINUTES;

    // [relay]
    public static final ModConfigSpec.BooleanValue ENABLE_ORBITAL_RELAY;
    public static final ModConfigSpec.IntValue RELAY_HULL_TARGET;
    public static final ModConfigSpec.IntValue RELAY_ELECTRONICS_TARGET;
    public static final ModConfigSpec.IntValue RELAY_FUEL_TARGET;
    public static final ModConfigSpec.IntValue RELAY_CASH_STACKS_TARGET;
    public static final ModConfigSpec.IntValue RELAY_RADIO_DISCOUNT_PCT;
    public static final ModConfigSpec.IntValue RELAY_GUN_BUYBACK_BONUS_PCT;
    public static final ModConfigSpec.IntValue RELAY_RESUPPLY_COOLDOWN_HOURS;

    // [towers]
    public static final ModConfigSpec.BooleanValue ENABLE_COMM_TOWERS;
    public static final ModConfigSpec.IntValue TOWER_SETUP_CASH_COST;
    public static final ModConfigSpec.IntValue TOWER_RADIUS;
    public static final ModConfigSpec.IntValue TOWER_MIN_SPACING;
    public static final ModConfigSpec.IntValue TOWER_MAX_PER_PLAYER;
    public static final ModConfigSpec.IntValue TOWER_MAX_SERVER;
    public static final ModConfigSpec.IntValue TOWER_STARTER_FUEL_HOURS;
    public static final ModConfigSpec.IntValue TOWER_FUEL_HOURS_PER_BUCKET;
    public static final ModConfigSpec.IntValue TOWER_MAX_FUEL_BUCKETS;
    public static final ModConfigSpec.IntValue TOWER_LOW_FUEL_WARN_HOURS;
    public static final ModConfigSpec.IntValue TOWER_CLUSTER_ALERT_MIN;

    // [squad]
    public static final ModConfigSpec.BooleanValue ENABLE_SQUAD_TOOLS;
    public static final ModConfigSpec.IntValue SOS_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue PING_COOLDOWN_SECONDS;
    public static final ModConfigSpec.BooleanValue ENABLE_DAILY_CONTRACTS;
    public static final ModConfigSpec.IntValue MAX_CONTRACTS_PER_DAY;
    public static final ModConfigSpec.BooleanValue ENABLE_LOGIN_BRIEFING;

    // [supply_drop]
    public static final ModConfigSpec.BooleanValue ENABLE_SUPPLY_DROPS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_AMMO_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_MEDIC_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_CONSTRUCTION_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_ENGINEERING_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_TACTICAL_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_NORMAL_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_SUPER_COST_STACKS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_MAX_DISTANCE;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_DELAY_SECONDS;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_SUPER_MOB_COUNT;
    public static final ModConfigSpec.IntValue SUPPLY_DROP_MAX_PENDING;
    public static final ModConfigSpec.BooleanValue SUPPLY_DROP_ENABLE_MODIFIERS;

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue PROTECT_CREW;
    public static final ModConfigSpec.BooleanValue REMOVE_US;
    public static final ModConfigSpec.BooleanValue RECOVERY;
    public static final ModConfigSpec.BooleanValue COMPANIES;
    public static final ModConfigSpec.BooleanValue FLIGHTS;
    public static final ModConfigSpec.BooleanValue MEDICAL;
    public static final ModConfigSpec.BooleanValue LOGISTICS;
    static {
        BUILDER.comment(
                "==============================================================================",
                "  Undead Realm Ballistics Configuration (config/undead_realm_ballistics.toml)",
                "==============================================================================",
                "  Unified core config for Project Undead Realm:",
                "    [general]        - Master toggle & debug logging",
                "    [penetration]    - TaCZ AP thresholds, headshot bonus, partial pen, overrides",
                "    [noise]          - Dead Island 2 ammo/caliber-based gunshot noise aggro",
                "    [synergy]        - Melee Armor-Crack ('Sunder') & Slayer Momentum loop",
                "    [mobs]           - Automatic Spore hierarchy detection & custom overrides",
                "    [feedback]       - Actionbar/chat notices, ricochet sound & spark particles",
                "    [melee]          - Melee bonus damage multipliers vs Tier 2+ armored mobs",
                "    [class_crafting] - Class-exclusive cheaper recipes & Gunsmith ammo bonus",
                "    [loot]           - 4-tier vanilla + modded structure loot & raider cash",
                "    [trades]         - Realm Credits / Stack villager trades & gun buyback",
                "    [bloodmoon]      - Timezone-aware Saturday Blood Moon Siege",
                "    [supply_drop]    - Coordinate-selectable Normal & Super supply drops",
                "  Changes hot-reload automatically via ModConfigEvent.Reloading.",
                "=============================================================================="
        ).push("general");

        ENABLED = BUILDER
                .comment("Master toggle for ALL Undead Realm Ballistics systems.", "Default: true")
                .define("enabled", true);

        DEBUG_LOGGING = BUILDER
                .comment("Logs every Tier 2+ bullet hit (entity, tier, gun, AP, outcome) to latest.log.", "Default: false")
                .define("debugLogging", false);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Armor penetration thresholds, headshot bonus, bypass rules, and partial-pen scaling.",
                "Formula: effAP = rawAP + (isHeadshot ? headshotApBonus : 0.0)",
                "If mob armor is cracked by heavy melee, requiredAp is lowered by armorCrackApReduction."
        ).push("penetration");

        TIER2_REQUIRED_AP = BUILDER
                .comment("Minimum effAP for Tier 2 (Spore Hyper Evolved). Default: 0.15 | Range: 0.0 ~ 2.0")
                .defineInRange("tier2RequiredAp", 0.15, 0.0, 2.0);
        TIER3_REQUIRED_AP = BUILDER
                .comment("Minimum effAP for Tier 3 (Spore Experiments & Organoids). Default: 0.25 | Range: 0.0 ~ 2.0")
                .defineInRange("tier3RequiredAp", 0.25, 0.0, 2.0);
        TIER4_REQUIRED_AP = BUILDER
                .comment("Minimum effAP for Tier 4 (Spore Calamities + multipart boss segments). Default: 0.40 | Range: 0.0 ~ 2.0")
                .defineInRange("tier4RequiredAp", 0.40, 0.0, 2.0);
        HEADSHOT_AP_BONUS = BUILDER
                .comment("Flat AP bonus on TaCZ headshots. Default: 0.10 | Range: 0.0 ~ 1.0")
                .defineInRange("headshotApBonus", 0.10, 0.0, 1.0);
        EXPLOSIVE_BYPASSES_DEFLECTION = BUILDER
                .comment("If true, explosive TaCZ rounds (RPG-7, M320, HE ammo mod) always bypass deflection. Default: true")
                .define("explosiveBypassesDeflection", true);
        PARTIAL_PENETRATION_BAND = BUILDER
                .comment("AP margin above requiredAp over which damage ramps from minMultiplier -> 1.0. Set 0.0 to disable. Default: 0.15")
                .defineInRange("partialPenetrationBand", 0.15, 0.0, 1.0);
        PARTIAL_PENETRATION_MIN_MULTIPLIER = BUILDER
                .comment("Damage multiplier when effAP barely equals requiredAp. Default: 0.60 | Range: 0.05 ~ 1.0")
                .defineInRange("partialPenetrationMinMultiplier", 0.60, 0.05, 1.0);
        GUN_AP_OVERRIDES = BUILDER
                .comment("Optional per-gun AP overrides (format: \"tacz:m870=0.30\"). Replaces bullet armorIgnore. Default: []")
                .defineListAllowEmpty("gunApOverrides", List.of(), BallisticsConfig::isStringEntry);
        BYPASS_GUN_IDS = BUILDER
                .comment("Gun IDs that ALWAYS bypass armor deflection. Default: [\"tacz:rpg7\", \"tacz:m320\"]")
                .defineListAllowEmpty("bypassGunIds", List.of("tacz:rpg7", "tacz:m320"), BallisticsConfig::isStringEntry);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Dead Island 2 Pillar #1: Guns Are LOUD (Ammo/Caliber-Based Aggro).",
                "Reads the gun's real ammo caliber (so a .500 Mag revolver is loud like a sniper, not a 9mm!).",
                "Attaching any TaCZ silencer cuts radius by silencerNoiseMultiplier (except RPG/40mm)."
        ).push("noise");

        ENABLE_GUNSHOT_NOISE = BUILDER
                .comment("When true, firing a gun alerts nearby hostile/Spore mobs toward the shooter. Default: true")
                .define("enableGunshotNoise", true);
        DEFAULT_NOISE_RADIUS = BUILDER
                .comment("Fallback noise radius (in blocks) for unlisted calibers. Default: 36.0")
                .defineInRange("defaultNoiseRadius", 36.0, 0.0, 128.0);
        SILENCER_NOISE_MULTIPLIER = BUILDER
                .comment("Noise multiplier when a muzzle silencer is attached (0.25 = 75% quieter). Default: 0.25")
                .defineInRange("silencerNoiseMultiplier", 0.25, 0.05, 1.0);
        NOISE_COOLDOWN_MS = BUILDER
                .comment("Minimum ms between noise-aggro scans per player (prevents lag on full-auto). Default: 1000")
                .defineInRange("noiseCooldownMs", 1000, 100, 10000);
        CALIBER_NOISE_RADII = BUILDER
                .comment("Per-caliber noise radius in blocks (format: \"ammo_id_or_path=blocks\").")
                .defineListAllowEmpty("caliberNoiseRadii", List.of(
                        "22wmr=20",
                        "9mm=26",
                        "45acp=26",
                        "762x25=28",
                        "46x30=28",
                        "57x28=30",
                        "300blk=30",
                        "357mag=38",
                        "545x39=40",
                        "556x45=42",
                        "58x42=42",
                        "762x39=44",
                        "50ae=46",
                        "68x51fury=46",
                        "12g=52",
                        "45_70=52",
                        "308=54",
                        "762x54=54",
                        "30_06=56",
                        "792x57=56",
                        "500mag=56",
                        "338=60",
                        "50bmg=68",
                        "40mm=68",
                        "rpg_rocket=72"
                ), BallisticsConfig::isStringEntry);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Dead Island 2 Pillar #3: Hybrid Melee-Gun Synergy Loop.",
                "1) Armor-Crack: hitting a Tier 2+ mob with a heavy melee weapon lowers its required bullet AP.",
                "2) Slayer Momentum: getting a melee kill heals you and briefly boosts your gun damage."
        ).push("synergy");

        ENABLE_ARMOR_CRACK = BUILDER
                .comment("When true, heavy melee hits crack Tier 2+ mob armor for armorCrackDurationMs. Default: true")
                .define("enableArmorCrack", true);
        ARMOR_CRACK_AP_REDUCTION = BUILDER
                .comment("Required bullet AP reduction while a mob's armor is cracked. Default: 0.15")
                .defineInRange("armorCrackApReduction", 0.15, 0.0, 1.0);
        ARMOR_CRACK_DURATION_MS = BUILDER
                .comment("Duration (ms) that Armor-Crack stays active after a heavy melee hit. Default: 6000")
                .defineInRange("armorCrackDurationMs", 6000, 500, 60000);
        ARMOR_CRACK_WEAPONS = BUILDER
                .comment("Item IDs or substrings that count as heavy melee weapons for Armor-Crack.")
                .defineListAllowEmpty("armorCrackWeapons", List.of(
                        "axe", "mace", "halberd", "hammer", "scythe",
                        "spore:bone_blade", "spore:living_blade", "spore:parasitic_blade",
                        "spore:fleshy_axe", "spore:claw_gauntlet"
                ), BallisticsConfig::isStringEntry);

        ENABLE_SLAYER_MOMENTUM = BUILDER
                .comment("When true, melee kills on hostile/Spore mobs heal you and boost gun damage briefly. Default: true")
                .define("enableSlayerMomentum", true);
        SLAYER_KILL_HEAL_AMOUNT = BUILDER
                .comment("HP restored on a melee kill (2.0 = 1 full heart). Default: 2.0")
                .defineInRange("slayerKillHealAmount", 2.0, 0.0, 20.0);
        SLAYER_GUN_DAMAGE_BONUS = BUILDER
                .comment("Bonus gun damage multiplier while Slayer Momentum is active (0.15 = +15%). Default: 0.15")
                .defineInRange("slayerGunDamageBonus", 0.15, 0.0, 2.0);
        SLAYER_MOMENTUM_DURATION_MS = BUILDER
                .comment("Duration (ms) of the gun damage boost after a melee kill. Default: 4000")
                .defineInRange("slayerMomentumDurationMs", 4000, 500, 30000);
        SLAYER_MOMENTUM_COOLDOWN_MS = BUILDER
                .comment("Cooldown (ms) between Slayer Momentum heal procs per player. Default: 1500")
                .defineInRange("slayerMomentumCooldownMs", 1500, 0, 30000);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Entity tier classification. Resolution order:",
                "exemptEntityIds -> tier4 -> tier3 -> tier2 -> Spore class hierarchy -> PartEntity parent."
        ).push("mobs");

        AUTO_DETECT_SPORE_TIERS = BUILDER
                .comment("Auto-classify Spore mobs via Java base classes (Hyper=T2, Experiment/Organoid=T3, Calamity+Parts=T4). Default: true")
                .define("autoDetectSporeTiers", true);
        TIER2_ENTITY_OVERRIDES = BUILDER
                .comment("Extra entity IDs forced into Tier 2. Default: []")
                .defineListAllowEmpty("tier2EntityOverrides", List.of(), BallisticsConfig::isStringEntry);
        TIER3_ENTITY_OVERRIDES = BUILDER
                .comment("Extra entity IDs forced into Tier 3. Default: []")
                .defineListAllowEmpty("tier3EntityOverrides", List.of(), BallisticsConfig::isStringEntry);
        TIER4_ENTITY_OVERRIDES = BUILDER
                .comment("Extra entity IDs forced into Tier 4. Default: []")
                .defineListAllowEmpty("tier4EntityOverrides", List.of(), BallisticsConfig::isStringEntry);
        EXEMPT_ENTITY_IDS = BUILDER
                .comment("Entity IDs exempt from deflection and melee bonuses. Default: []")
                .defineListAllowEmpty("exemptEntityIds", List.of(), BallisticsConfig::isStringEntry);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment("Player feedback on deflected shots (actionbar/chat, sound, sparks).").push("feedback");
        USE_ACTION_BAR = BUILDER
                .comment("true = clean HUD actionbar; false = chat messages. Default: true")
                .define("useActionBar", true);
        FEEDBACK_COOLDOWN_MS = BUILDER
                .comment("Cooldown (ms) between deflection notices per player per tier. Default: 3000")
                .defineInRange("feedbackCooldownMs", 3000, 0, 60000);
        MAX_DEFLECTION_MESSAGES_PER_TIER = BUILDER
                .comment("Max deflection notices per player per tier (0 = always show respecting cooldown). Default: 0")
                .defineInRange("maxDeflectionMessagesPerTier", 0, 0, 1000);
        PLAY_RICOCHET_SOUND = BUILDER
                .comment("Play metallic anvil clink on deflection. Default: true")
                .define("playRicochetSound", true);
        SPAWN_RICOCHET_SPARKS = BUILDER
                .comment("Spawn crit + smoke spark particles on deflection. Default: true")
                .define("spawnRicochetSparks", true);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment("Melee weapons always bypass gun deflection and deal bonus damage to Tier 2+ mobs.").push("melee");
        ENABLE_MELEE_BONUS = BUILDER
                .comment("Master toggle for melee bonus damage multipliers. Default: true")
                .define("enableMeleeBonus", true);
        DEFAULT_MELEE_MULTIPLIER = BUILDER
                .comment("Fallback multiplier for unlisted melee weapons vs Tier 2+ mobs. Default: 1.0")
                .defineInRange("defaultMeleeMultiplier", 1.0, 0.1, 10.0);
        WEAPON_MULTIPLIERS = BUILDER
                .comment("Format: \"item_id_or_substring=multiplier\". Exact namespace:id matches first.")
                .defineListAllowEmpty("weaponMultipliers", List.of(
                        "netherite_axe=2.5", "diamond_axe=2.2", "iron_axe=1.8", "stone_axe=1.4", "golden_axe=1.6",
                        "netherite_sword=2.0", "diamond_sword=1.8", "iron_sword=1.5", "stone_sword=1.3", "golden_sword=1.4",
                        "better_weaponry:great_axe=3.0", "better_weaponry:battle_axe=2.8",
                        "better_weaponry:iron_rapier=1.6", "better_weaponry:diamond_rapier=2.0", "better_weaponry:netherite_rapier=2.2",
                        "better_weaponry:iron_dagger=1.4", "better_weaponry:diamond_dagger=1.8", "better_weaponry:netherite_dagger=2.0",
                        "better_weaponry:iron_halberd=2.2", "better_weaponry:diamond_halberd=2.5", "better_weaponry:netherite_halberd=2.8",
                        "better_weaponry:iron_mace=2.0", "better_weaponry:diamond_mace=2.4", "better_weaponry:netherite_mace=2.8",
                        "better_weaponry:iron_spear=1.6", "better_weaponry:diamond_spear=2.0", "better_weaponry:netherite_spear=2.2",
                        "better_weaponry:iron_scythe=1.8", "better_weaponry:diamond_scythe=2.2", "better_weaponry:netherite_scythe=2.5",
                        "spore:bone_blade=2.5", "spore:living_blade=3.0", "spore:parasitic_blade=3.5",
                        "spore:fleshy_axe=3.0", "spore:bone_scythe=2.8", "spore:claw_gauntlet=2.5",
                        "immersiveengineering:hammer=1.8", "immersiveengineering:sword_steel=2.0", "minecraft:mace=2.8"
                ), BallisticsConfig::isStringEntry);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Class-exclusive cheaper crafting recipes (gated via server-side CraftingMenuMixin)",
                "and TaCZ Gunsmith Table bonus ammo yields with natural role overlap."
        ).push("class_crafting");

        ENABLE_CLASS_EXCLUSIVE_RECIPES = BUILDER
                .comment("When true, recipes under undead_realm_ballistics:class/<name>/* require tag class_<name>. Default: true")
                .define("enableClassExclusiveRecipes", true);
        ENABLE_GUNSMITH_AMMO_BONUS = BUILDER
                .comment("When true, crafting tacz:ammo at a TaCZ Gunsmith Table spawns bonus rounds based on class. Default: true")
                .define("enableGunsmithAmmoBonus", true);
        AMMO_BONUS_GUNNER = BUILDER
                .comment("Extra ammo fraction for Gunner (0.50 = +50% bonus rounds). Default: 0.50")
                .defineInRange("ammoBonusGunner", 0.50, 0.0, 3.0);
        AMMO_BONUS_GHOST = BUILDER
                .comment("Extra ammo fraction for Ghost (0.25 = +25% bonus rounds). Default: 0.25")
                .defineInRange("ammoBonusGhost", 0.25, 0.0, 3.0);
        AMMO_BONUS_RECON = BUILDER
                .comment("Extra ammo fraction for Recon (0.20 = +20% bonus rounds). Default: 0.20")
                .defineInRange("ammoBonusRecon", 0.20, 0.0, 3.0);
        AMMO_BONUS_BREACHER = BUILDER
                .comment("Extra ammo fraction for Breacher (0.20 = +20% bonus rounds). Default: 0.20")
                .defineInRange("ammoBonusBreacher", 0.20, 0.0, 3.0);
        AMMO_BONUS_TECHNICIAN = BUILDER
                .comment("Extra ammo fraction for Technician (0.15 = +15% bonus rounds). Default: 0.15")
                .defineInRange("ammoBonusTechnician", 0.15, 0.0, 3.0);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Reworked 4-tier chest loot (guns, scarce ammo, attachments, medical kits, pre-war cash).",
                "Zero infected/Spore mobs ever drop cash — only chests, Bountiful contracts, gun buyback,",
                "and optionally human raiders (pillager/vindicator/evoker)."
        ).push("loot");

        ENABLE_TIERED_LOOT = BUILDER
                .comment("Master toggle for the 4-tier GlobalLootModifier. Default: true")
                .define("enableTieredLoot", true);
        INCLUDE_MODDED_CHESTS = BUILDER
                .comment("Also inject loot into CTOV, YUNG's Dungeons/Desert Temples, Spore Labs, IE, and SBW chests. Default: true")
                .define("includeModdedChests", true);
        RAIDERS_DROP_STOLEN_CASH = BUILDER
                .comment("Allow human raiders (Pillager/Vindicator/Evoker) to occasionally drop stolen Realm Credits. Default: true")
                .define("raidersDropStolenCash", true);
        RAIDER_CASH_CHANCE = BUILDER
                .comment("Chance (0.0 ~ 1.0) that a human raider drops stolen Realm Credits. Default: 0.40")
                .defineInRange("raiderCashChance", 0.40, 0.0, 1.0);
        RAIDER_CASH_MIN = BUILDER
                .comment("Minimum Realm Credits dropped by raiders. Default: 2")
                .defineInRange("raiderCashMin", 2, 1, 64);
        RAIDER_CASH_MAX = BUILDER
                .comment("Maximum Realm Credits dropped by raiders. Default: 5")
                .defineInRange("raiderCashMax", 5, 1, 64);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment("Realm Credits / Credit Bundle villager & wandering trader economy (with gun buyback).").push("trades");
        ENABLE_CUSTOM_TRADES = BUILDER
                .comment("Add custom Weaponsmith, Armorer, and Wandering Trader trades using Realm Credits. Default: true")
                .define("enableCustomTrades", true);
        BUILDER.pop();

        // ---------------------------------------------------------------------
        BUILDER.comment(
                "Saturday Blood Moon Siege event (timezone-aware, ground-surface wave spawning).",
                "Admin commands: /undeadrealm bloodmoon trigger | status | reset"
        ).push("bloodmoon");

        ENABLE_BLOODMOON = BUILDER
                .comment("Master toggle for the Saturday Blood Moon Siege. Default: true")
                .define("enableBloodMoon", true);
        BLOODMOON_TIMEZONE = BUILDER
                .comment("IANA timezone ID for the real-world schedule window (works cleanly on UTC servers). Default: \"Asia/Kolkata\"")
                .define("timezone", "Asia/Kolkata");
        BLOODMOON_DAY_OF_WEEK = BUILDER
                .comment("ISO day of week (1=Mon, 2=Tue, ..., 6=Sat, 7=Sun). Default: 6 (Saturday)")
                .defineInRange("dayOfWeek", 6, 1, 7);
        BLOODMOON_START_HOUR = BUILDER
                .comment("Start hour in 24h format (inclusive). Default: 18 (6 PM)")
                .defineInRange("startHour", 18, 0, 23);
        BLOODMOON_END_HOUR = BUILDER
                .comment("End hour in 24h format (exclusive). Default: 21 (9 PM)")
                .defineInRange("endHour", 21, 1, 24);
        BLOODMOON_DAY_LENGTH_TICKS = BUILDER
                .comment("Minecraft day length in ticks (customtimecycle keeps dayTime 0..24000). Default: 24000")
                .defineInRange("dayLengthTicks", 24000L, 1200L, 240000L);
        BLOODMOON_NIGHT_START_TICK = BUILDER
                .comment("Tick within dayLengthTicks when night starts (12500 for 24000-tick cycle). Default: 12500")
                .defineInRange("nightStartTick", 12500L, 0L, 240000L);
        BLOODMOON_NIGHT1_WAVE1 = BUILDER
                .comment("Spore mobs per player in Night 1 Wave 1. Default: 8")
                .defineInRange("night1Wave1", 8, 1, 50);
        BLOODMOON_NIGHT1_WAVE2 = BUILDER
                .comment("Spore mobs per player in Night 1 Wave 2 (+60s). Default: 6")
                .defineInRange("night1Wave2", 6, 0, 50);
        BLOODMOON_NIGHT2_WAVE1 = BUILDER
                .comment("Spore mobs per player in Night 2 Wave 1. Default: 12")
                .defineInRange("night2Wave1", 12, 1, 50);
        BLOODMOON_NIGHT2_WAVE2 = BUILDER
                .comment("Spore mobs per player in Night 2 Wave 2 (+60s). Default: 10")
                .defineInRange("night2Wave2", 10, 0, 50);
        BLOODMOON_ENABLE_REWARDS = BUILDER
                .comment("Award anti-cheese Dawn Siege payouts (Credit Bundles + attachments + medkits) to players who survive AND reach minKillsForReward. Default: true")
                .define("enableRewards", true);
        BLOODMOON_MIN_KILLS = BUILDER
                .comment("Minimum hostile/Spore/Pillager kills required during a Blood Moon siege to qualify for the Dawn Payout. Default: 5")
                .defineInRange("minKillsForReward", 5, 1, 50);
        BLOODMOON_SIEGE_DURATION_SECONDS = BUILDER
                .comment("Seconds after Wave 1 starts before the Blood Moon siege concludes and pays out (or use /undeadrealm bloodmoon finish). Default: 300")
                .defineInRange("siegeDurationSeconds", 300, 30, 1800);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [supply_radio] Zero-Tick Black Market Supply Radio / Terminal",
                " Lets players spend Realm Credits, buy ammo/guns/attachments/medkits/vehicles,",
                " and appraise/sell looted TaCZ guns directly from their base with zero villager",
                " babysitting and zero server tick overhead.",
                "------------------------------------------------------------------------------"
        ).push("supply_radio");
        ENABLE_SUPPLY_RADIO = BUILDER
                .comment("Enable the Supply Radio block trading interface. Default: true")
                .define("enableSupplyRadio", true);
        ENABLE_RADIO_GUN_BUYBACK = BUILDER
                .comment("Allow holding a TaCZ gun and right-clicking (appraise) / sneak+right-clicking (sell) the Supply Radio for Realm Credits. Default: true")
                .define("enableRadioGunBuyback", true);
        RADIO_MAX_USES_PER_SESSION = BUILDER
                .comment("Max purchases per offer each time the Supply Radio UI is opened. Default: 64")
                .defineInRange("radioMaxUsesPerSession", 64, 1, 999);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [community] Server Retention & Progression Features",
                " - Server Chapters (1=Outbreak, 2=Escalation, 3=Total War) gate Supply Radio",
                " - Weekly Shared Community Goals (Combat Purges & Factory/Supply Drives)",
                " - Atmospheric Radio Transmissions, Biomonitor Death Alerts & Calamity Radar",
                "------------------------------------------------------------------------------"
        ).push("community");
        ENABLE_SERVER_CHAPTERS = BUILDER
                .comment("Gate Supply Radio tiers by Server Chapter (1 -> 2 -> 3). If false, all radio gear is always unlocked. Default: true")
                .define("enableServerChapters", true);
        STARTING_CHAPTER = BUILDER
                .comment("Initial Server Chapter for brand-new worlds (1=Outbreak, 2=Escalation, 3=Total War). Default: 1")
                .defineInRange("startingChapter", 1, 1, 3);
        AUTO_ADVANCE_CHAPTERS = BUILDER
                .comment("Automatically unlock Chapter 2 & 3 when the corresponding Community Goals are completed. Default: true")
                .define("autoAdvanceChapters", true);
        ENABLE_COMMUNITY_GOALS = BUILDER
                .comment("Enable rotating server-wide Community Goals (/goal and /goal donate) with 24h radio discounts & milestone crates. Default: true")
                .define("enableCommunityGoals", true);
        ENABLE_ATMOSPHERIC_RADIO = BUILDER
                .comment("Broadcast periodic atmospheric radio transmissions & Saturday Blood Moon countdowns. Default: true")
                .define("enableAtmosphericRadio", true);
        RADIO_INTERVAL_MINUTES = BUILDER
                .comment("Real-world minutes between periodic radio broadcasts when players are online. Default: 15")
                .defineInRange("radioIntervalMinutes", 15, 1, 120);
        ENABLE_BIOMONITOR_ALERTS = BUILDER
                .comment("Broadcast [BIOMONITOR] sector & distance flatline alerts when a player dies. Default: true")
                .define("enableBiomonitorAlerts", true);
        ENABLE_CALAMITY_ALERTS = BUILDER
                .comment("Broadcast emergency radar alerts when a Tier-4 Spore Calamity spawns and record Server First Kills (/realmhall). Default: true")
                .define("enableCalamityAlerts", true);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [satellite] Orbital Bio-Satellite Community Mega-Project (/bio-satellite)",
                " Donate items via /bio-satellite donate to permanently launch the satellite.",
                " Once online: live Spore telemetry (approx. sector/distance), DEFCON level,",
                " Hivemind/Mound/Calamity tracking, and hourly orbital sweeps.",
                "------------------------------------------------------------------------------"
        ).push("satellite");
        ENABLE_BIO_SATELLITE = BUILDER
                .comment("Enable the Orbital Bio-Satellite community mission & telemetry commands. Default: true")
                .define("enableBioSatellite", true);
        SAT_HULL_TARGET = BUILDER
                .comment("Steel Ingots, TFMG Heavy Plates, or Create Sturdy Sheets required. Default: 256")
                .defineInRange("hullTarget", 256, 1, 10000);
        SAT_AVIONICS_TARGET = BUILDER
                .comment("IE Electronic Components, TFMG Circuit Boards, Create Precision Mechanisms, or Electron Tubes required. Default: 64")
                .defineInRange("avionicsTarget", 64, 1, 10000);
        SAT_FUEL_TARGET = BUILDER
                .comment("Refined fuel buckets (Diesel/Gasoline/Biodiesel/Kerosene) required. Empty buckets are returned. Default: 64")
                .defineInRange("fuelTarget", 64, 1, 10000);
        SAT_BIO_SAMPLE_TARGET = BUILDER
                .comment("Rare Spore bio-samples (cerebrum, mutated_heart, organoid_membrane, spine_fragment, tumor, etc.) required. Default: 64")
                .defineInRange("bioSampleTarget", 64, 1, 10000);
        SAT_CASH_STACKS_TARGET = BUILDER
                .comment("Credit Bundles (9 RC = 1 Stack) required for launch funding. Default: 32")
                .defineInRange("cashStacksTarget", 32, 1, 10000);
        SAT_SCAN_COOLDOWN_SECONDS = BUILDER
                .comment("Cooldown in seconds between /bio-satellite scans (cut to 10s inside an online tower). Default: 30")
                .defineInRange("scanCooldownSeconds", 30, 0, 600);
        SAT_HOURLY_BROADCAST_MINUTES = BUILDER
                .comment("Minutes between automatic Bio-Satellite orbital sweep broadcasts when players are online. Default: 60")
                .defineInRange("hourlyBroadcastMinutes", 60, 5, 360);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [relay] Black Market Orbital Relay Mega-Project (/relay & /resupply)",
                " Once completed: permanent Supply Radio discount, gun buyback bonus,",
                " and daily /resupply emergency drop (meds, water, plate, matching ammo).",
                "------------------------------------------------------------------------------"
        ).push("relay");
        ENABLE_ORBITAL_RELAY = BUILDER
                .comment("Enable the Black Market Orbital Relay mega-project & /resupply. Default: true")
                .define("enableOrbitalRelay", true);
        RELAY_HULL_TARGET = BUILDER
                .comment("Steel/Brass Ingots, TFMG Heavy Plates, or Create Sturdy Sheets required. Default: 192")
                .defineInRange("hullTarget", 192, 1, 10000);
        RELAY_ELECTRONICS_TARGET = BUILDER
                .comment("Electronic Components, Circuit Boards, Precision Mechanisms, or Electron Tubes required. Default: 48")
                .defineInRange("electronicsTarget", 48, 1, 10000);
        RELAY_FUEL_TARGET = BUILDER
                .comment("Refined fuel buckets required. Empty buckets are returned. Default: 48")
                .defineInRange("fuelTarget", 48, 1, 10000);
        RELAY_CASH_STACKS_TARGET = BUILDER
                .comment("Credit Bundles required for uplink funding. Default: 40")
                .defineInRange("cashStacksTarget", 40, 1, 10000);
        RELAY_RADIO_DISCOUNT_PCT = BUILDER
                .comment("Permanent Supply Radio BUY discount % once Relay is online (stacks with 24h goal sale). Default: 10")
                .defineInRange("radioExtraDiscountPercent", 10, 0, 50);
        RELAY_GUN_BUYBACK_BONUS_PCT = BUILDER
                .comment("Permanent bonus % on Supply Radio gun buyback appraisals once Relay is online. Default: 20")
                .defineInRange("gunBuybackBonusPercent", 20, 0, 100);
        RELAY_RESUPPLY_COOLDOWN_HOURS = BUILDER
                .comment("Hours between /resupply emergency drops per player. Default: 24")
                .defineInRange("resupplyCooldownHours", 24, 1, 168);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [towers] Co-op Outpost Communication Towers (/tower)",
                " Pure system (zero blocks). Fueled with refined fuel buckets (24h each, max 7).",
                " Monitors loaded Spore mobs in range; links with Bio-Satellite for instant",
                " Calamity, Big Spore, Raid, and Blood Moon early-warning alerts.",
                "------------------------------------------------------------------------------"
        ).push("towers");
        ENABLE_COMM_TOWERS = BUILDER
                .comment("Enable Communication Towers (/tower setup/fuel/scan/list/mute/remove). Default: true")
                .define("enableCommTowers", true);
        TOWER_SETUP_CASH_COST = BUILDER
                .comment("Realm Credits required to deploy a tower (108 = 12 Credit Bundles). Default: 108")
                .defineInRange("towerSetupCashCost", 108, 0, 10000);
        TOWER_RADIUS = BUILDER
                .comment("Detection & early-warning radius (blocks) around each tower. Default: 300")
                .defineInRange("towerRadius", 300, 50, 1000);
        TOWER_MIN_SPACING = BUILDER
                .comment("Minimum distance (blocks) between any two towers in the same dimension. Default: 400")
                .defineInRange("minTowerSpacing", 400, 50, 5000);
        TOWER_MAX_PER_PLAYER = BUILDER
                .comment("Max towers owned per player. Default: 1")
                .defineInRange("maxTowersPerPlayer", 1, 1, 10);
        TOWER_MAX_SERVER = BUILDER
                .comment("Max total towers allowed server-wide. Default: 6")
                .defineInRange("maxTowersServer", 6, 1, 32);
        TOWER_STARTER_FUEL_HOURS = BUILDER
                .comment("Starter fuel (hours) included when deploying a new tower. Default: 24")
                .defineInRange("starterFuelHours", 24, 0, 168);
        TOWER_FUEL_HOURS_PER_BUCKET = BUILDER
                .comment("Real hours of uptime added per refined fuel bucket. Default: 24")
                .defineInRange("fuelHoursPerBucket", 24, 1, 168);
        TOWER_MAX_FUEL_BUCKETS = BUILDER
                .comment("Max stacked fuel capacity in buckets (7 = 168h / 7 days). Default: 7")
                .defineInRange("maxFuelBuckets", 7, 1, 30);
        TOWER_LOW_FUEL_WARN_HOURS = BUILDER
                .comment("Warn players in range when fuel drops below this many hours. Default: 6")
                .defineInRange("lowFuelWarnHours", 6, 1, 48);
        TOWER_CLUSTER_ALERT_MIN = BUILDER
                .comment("Minimum regular Spore mobs in range to trigger a minor cluster alert. Default: 3")
                .defineInRange("clusterAlertMinCount", 3, 1, 50);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [squad] Tactical Squad Tools, Daily Contracts & Service Records",
                " Commands: /sos, /ping, /lastdeath, /contract, /stats, /sitrep",
                "------------------------------------------------------------------------------"
        ).push("squad");
        ENABLE_SQUAD_TOOLS = BUILDER
                .comment("Enable /sos, /ping, /lastdeath, /stats, and /sitrep commands. Default: true")
                .define("enableSquadTools", true);
        SOS_COOLDOWN_SECONDS = BUILDER
                .comment("Cooldown in seconds for /sos (reduced to 120s inside an online tower). Default: 300")
                .defineInRange("sosCooldownSeconds", 300, 10, 3600);
        PING_COOLDOWN_SECONDS = BUILDER
                .comment("Cooldown in seconds for /ping. Default: 30")
                .defineInRange("pingCooldownSeconds", 30, 5, 600);
        ENABLE_DAILY_CONTRACTS = BUILDER
                .comment("Enable personal daily contracts (/contract). Default: true")
                .define("enableDailyContracts", true);
        MAX_CONTRACTS_PER_DAY = BUILDER
                .comment("Max contracts a player can complete per real-world day (IST). Default: 3")
                .defineInRange("maxContractsPerDay", 3, 1, 20);
        ENABLE_LOGIN_BRIEFING = BUILDER
                .comment("Show a compact 3-line sitrep briefing when a player logs in. Default: true")
                .define("enableLoginBriefing", true);
        BUILDER.pop();

        // ------------------------------------------------------------------
        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [supply_drop] Coordinate-Selectable Orbital Supply Drops (/supplydrop, /drop)",
                " Specialized Safe Drops (0 Spore): Medic (7), Ammo (8), Construction (8),",
                "   Engineering (10), Tactical (11), Normal (15).",
                " Super Drop (25 Credit Bundles): Elite gear + rare ammo mod, Spore ambush!",
                " Core items are guaranteed; bonus loot rolls by chance + random Drop Modifier.",
                "------------------------------------------------------------------------------"
        ).push("supply_drop");
        ENABLE_SUPPLY_DROPS = BUILDER
                .comment("Enable coordinate-selectable /supplydrop and /drop commands. Default: true")
                .define("enableSupplyDrops", true);
        SUPPLY_DROP_AMMO_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for an Ammo Supply Drop. Default: 8")
                .defineInRange("ammoDropCostStacks", 8, 1, 64);
        SUPPLY_DROP_MEDIC_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for a Medic Supply Drop. Default: 7")
                .defineInRange("medicDropCostStacks", 7, 1, 64);
        SUPPLY_DROP_CONSTRUCTION_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for a Construction Supply Drop. Default: 8")
                .defineInRange("constructionDropCostStacks", 8, 1, 64);
        SUPPLY_DROP_ENGINEERING_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for an Engineering Supply Drop. Default: 10")
                .defineInRange("engineeringDropCostStacks", 10, 1, 64);
        SUPPLY_DROP_TACTICAL_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for a Tactical Supply Drop. Default: 11")
                .defineInRange("tacticalDropCostStacks", 11, 1, 64);
        SUPPLY_DROP_NORMAL_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for a Normal Supply Drop. Default: 15")
                .defineInRange("normalDropCostStacks", 15, 1, 64);
        SUPPLY_DROP_SUPER_COST_STACKS = BUILDER
                .comment("Cost in Credit Bundles (9 RC each) for a Super Supply Drop. Default: 25")
                .defineInRange("superDropCostStacks", 25, 1, 64);
        SUPPLY_DROP_COOLDOWN_SECONDS = BUILDER
                .comment("Per-player cooldown in seconds between supply drop calls. Default: 300")
                .defineInRange("dropCooldownSeconds", 300, 0, 3600);
        SUPPLY_DROP_MAX_DISTANCE = BUILDER
                .comment("Max horizontal distance (blocks) from the caller to the target coordinates. Default: 250")
                .defineInRange("maxDropDistance", 250, 16, 1000);
        SUPPLY_DROP_DELAY_SECONDS = BUILDER
                .comment("Seconds between calling a drop and crate touchdown. Default: 15")
                .defineInRange("dropDelaySeconds", 15, 3, 120);
        SUPPLY_DROP_SUPER_MOB_COUNT = BUILDER
                .comment("Number of Spore mobs spawned in a ring around a Super Supply Drop on landing. Default: 10")
                .defineInRange("superDropSporeMobCount", 10, 1, 40);
        SUPPLY_DROP_MAX_PENDING = BUILDER
                .comment("Max concurrent inbound supply drops allowed server-wide. Default: 3")
                .defineInRange("maxPendingDrops", 3, 1, 10);
        SUPPLY_DROP_ENABLE_MODIFIERS = BUILDER
                .comment("Roll random drop modifiers (Armory Surplus, Field Hospital, Ordnance Cache, Spec-Ops Jackpot, Rough Re-entry, Blood Signal). Default: true")
                .define("enableDropModifiers", true);
        BUILDER.pop();

        BUILDER.comment(
                "------------------------------------------------------------------------------",
                " [combined_arms] Optional [TaCZ/SBW] Combined Arms player diplomacy and crew management",
                "------------------------------------------------------------------------------"
        ).push("combined_arms");
        AUTO_ALLY_COMBINED_ARMS_FACTIONS = BUILDER
                .comment("When true and tacz_sewv is loaded, allies players and marks RU hostile. Default: true")
                .define("autoAllyCombinedArmsFactions", true);
        PREVENT_ALLIED_SOLDIER_FRIENDLY_FIRE = BUILDER
                .comment("When true, prevents players from accidentally damaging allied simpleenemymod/tacz_sewv soldiers with bullets, melee, or explosions. Default: true")
                .define("preventAlliedSoldierFriendlyFire", true);
        ALLIED_SOLDIER_SPORE_CHIP_MULTIPLIER = BUILDER
                .comment("Suppressive chip damage multiplier when an allied soldier's bullet fails full Tier 2+ Spore AP (T2=mult, T3=mult*0.8, T4=mult*0.6). Set 0.0 to restore full deflection. Default: 0.25")
                .defineInRange("alliedSoldierSporeChipMultiplier", 0.25, 0.0, 1.0);
        BUILDER.pop();

        PROTECT_CREW = BUILDER.define("protectCrew", true);
        REMOVE_US = BUILDER.define("removeUS", true);
        RECOVERY = BUILDER.define("recovery", true);
        COMPANIES = BUILDER.define("companies", true);
        FLIGHTS = BUILDER.define("flights", true);
        MEDICAL = BUILDER.define("medical", true);
        LOGISTICS = BUILDER.define("logistics", true);
        SPEC = BUILDER.build();
    }

    private static boolean isStringEntry(Object obj) {
        return obj instanceof String s && !s.isBlank();
    }

    private BallisticsConfig() {
    }
}
