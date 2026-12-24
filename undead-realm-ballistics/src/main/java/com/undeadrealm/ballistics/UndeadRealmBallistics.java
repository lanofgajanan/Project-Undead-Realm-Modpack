package com.undeadrealm.ballistics;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for the unified Project Undead Realm gameplay mod:
 * - Caliber/AP armor penetration gating against Spore's entity hierarchy + multipart bosses
 * - Dead Island 2 loop: ammo-based gunshot noise aggro (silencers -75%), melee Armor-Crack, Slayer Momentum
 * - Survivor Cash / Cash Stack economy (chests, Bountiful contracts, gun buyback, human raiders only)
 * - True cheaper class-exclusive recipes + TaCZ Gunsmith Table bonus ammo with class overlap
 * - Reworked 4-tier vanilla + modded structure loot (CTOV, YUNG's, Spore, IE, SuperbWarfare)
 * - Timezone-aware Saturday Blood Moon Siege with ground-surface spawning + admin commands
 * - Live-generated in-game Ballistics Manual handbook
 * - Native SuperbWarfare firearm/part recipe removal
 * - Zero-tick Supply Radio / Black Market Terminal (5 channels + gun appraisal/buyback)
 * - Community & Retention: Server Chapters, Weekly Shared Goals, Blood Moon Rewards,
 *   Atmospheric Radio, Biomonitor Death Alerts & Calamity First-Kill Hall of Fame
 */
@Mod(UndeadRealmBallistics.MOD_ID)
public final class UndeadRealmBallistics {
    public static final String MOD_ID = "undead_realm_ballistics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public UndeadRealmBallistics(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, BallisticsConfig.SPEC, "undead_realm_ballistics.toml");

        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        TieredLootModifier.SERIALIZERS.register(modEventBus);

        modEventBus.addListener(ModItems::onBuildCreativeTab);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);

        NeoForge.EVENT_BUS.register(new BallisticsHandler());
        NeoForge.EVENT_BUS.register(new ClassCraftingHandler());
        NeoForge.EVENT_BUS.register(new VillagerTradeHandler());
        NeoForge.EVENT_BUS.register(new BloodMoonHandler());
        NeoForge.EVENT_BUS.register(new CommunityGoalHandler());
        NeoForge.EVENT_BUS.register(new RadioBroadcastHandler());
        NeoForge.EVENT_BUS.register(new BioSatelliteHandler());
        NeoForge.EVENT_BUS.register(new CommTowerHandler());
        NeoForge.EVENT_BUS.register(new SquadSystemsHandler());
        NeoForge.EVENT_BUS.register(new SupplyDropHandler());
        NeoForge.EVENT_BUS.register(new UndeadRealmCommands());

        LOGGER.info("[Undead Realm Ballistics] Unified mod initialized. Configure via config/undead_realm_ballistics.toml");
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == BallisticsConfig.SPEC) {
            BallisticsHandler.rebuildCaches();
            RadioTradesConfig.get();
            LOGGER.info("[Undead Realm Ballistics] Config loaded and caches built.");
        }
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == BallisticsConfig.SPEC) {
            BallisticsHandler.rebuildCaches();
            LOGGER.info("[Undead Realm Ballistics] Config reloaded and caches refreshed.");
        }
    }
}
