package com.undeadrealm.ballistics;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure server-side Orbital Bio-Satellite & Black Market Orbital Relay mega-projects:
 * - Zero new blocks/items, zero client classes, zero chunk loading.
 * - Bio-Satellite reads Spore's real SporeSavedData + loaded entities via reflection
 *   and reports APPROXIMATE areas (Sector + distance from spawn), never raw X/Z.
 * - Automatic hourly orbital sweep broadcasts when players are online.
 * - Orbital Relay grants permanent Supply Radio discount, gun buyback bonus, and daily /resupply.
 */
public final class BioSatelliteHandler {
    private static final TagKey<Item> TAG_STEEL = itemTag("c", "ingots/steel");
    private static final TagKey<Item> TAG_BRASS = itemTag("c", "ingots/brass");
    private static final TagKey<Item> TAG_DIESEL = itemTag("c", "buckets/diesel");
    private static final TagKey<Item> TAG_GASOLINE = itemTag("c", "buckets/gasoline");

    private static final Set<String> HULL_EXTRA = Set.of("tfmg:heavy_plate", "create:sturdy_sheet");
    private static final Set<String> AVIONICS_ITEMS = Set.of(
            "immersiveengineering:component_electronic",
            "immersiveengineering:component_electronic_adv",
            "tfmg:circuit_board",
            "create:precision_mechanism",
            "create:electron_tube"
    );
    private static final Set<String> FUEL_EXTRA = Set.of(
            "immersiveengineering:biodiesel_bucket",
            "tfmg:kerosene_bucket",
            "tfmg:diesel_bucket",
            "tfmg:gasoline_bucket",
            "immersivepetroleum:diesel_bucket",
            "immersivepetroleum:gasoline_bucket"
    );
    private static final Set<String> BIO_SAMPLES = Set.of(
            "spore:cerebrum",
            "spore:mutated_heart",
            "spore:organoid_membrane",
            "spore:spine_fragment",
            "spore:tumor",
            "spore:altered_spleen",
            "spore:alveolic_sack"
    );

    // Optional Spore reflection handles
    private static final Class<?> CLS_SAVED_DATA;
    private static final Method MTH_GET_DATA_LOC;
    private static final Method MTH_GET_HIVEMIND_COUNT;
    private static final Method MTH_GET_HIVEMINDS;

    private static final Class<?> CLS_PROTO;
    private static final Method MTH_PROTO_BIOMASS;
    private static final Method MTH_PROTO_HOSTS;

    private static final Class<?> CLS_MOUND;
    private static final Method MTH_MOUND_AGE;
    private static final Method MTH_MOUND_MAX_AGE;

    private static final Class<?> CLS_WOMB;
    private static final Class<?> CLS_ORGANOID;
    private static final Class<?> CLS_EXPERIMENT;
    private static final Class<?> CLS_HYPER;
    private static final Class<?> CLS_EVOLVED;
    private static final Class<?> CLS_INFECTED;

    static {
        CLS_SAVED_DATA = optClass("com.Harbinger.Spore.ExtremelySusThings.SporeSavedData");
        MTH_GET_DATA_LOC = optMethod(CLS_SAVED_DATA, "getDataLocation", ServerLevel.class);
        MTH_GET_HIVEMIND_COUNT = optMethod(CLS_SAVED_DATA, "getAmountOfHiveminds");
        MTH_GET_HIVEMINDS = optMethod(CLS_SAVED_DATA, "getHiveminds", ServerLevel.class);

        CLS_PROTO = optClass("com.Harbinger.Spore.Sentities.Organoids.Proto");
        MTH_PROTO_BIOMASS = optMethod(CLS_PROTO, "getBiomass");
        MTH_PROTO_HOSTS = optMethod(CLS_PROTO, "getHosts");

        CLS_MOUND = optClass("com.Harbinger.Spore.Sentities.Organoids.Mound");
        MTH_MOUND_AGE = optMethod(CLS_MOUND, "getAge");
        MTH_MOUND_MAX_AGE = optMethod(CLS_MOUND, "getMaxAge");

        CLS_WOMB = optClass("com.Harbinger.Spore.Sentities.Organoids.Womb");
        CLS_ORGANOID = optClass("com.Harbinger.Spore.Sentities.BaseEntities.Organoid");
        CLS_EXPERIMENT = optClass("com.Harbinger.Spore.Sentities.BaseEntities.Experiment");
        CLS_HYPER = optClass("com.Harbinger.Spore.Sentities.BaseEntities.Hyper");
        CLS_EVOLVED = optClass("com.Harbinger.Spore.Sentities.BaseEntities.EvolvedInfected");
        CLS_INFECTED = optClass("com.Harbinger.Spore.Sentities.BaseEntities.Infected");
    }

    private static final Map<UUID, Long> lastScanMs = new ConcurrentHashMap<>();
    private static volatile SweepReport cachedReport = null;
    private static volatile long cachedReportMs = 0L;

    private static TagKey<Item> itemTag(String ns, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    private static Class<?> optClass(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method optMethod(Class<?> cls, String name, Class<?>... params) {
        if (cls == null) return null;
        try {
            Method m = cls.getMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean isRefinedFuelBucket(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(TAG_DIESEL) || stack.is(TAG_GASOLINE)) return true;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return rl != null && FUEL_EXTRA.contains(rl.toString().toLowerCase(Locale.ROOT));
    }

    static String progressBar(int current, int target) {
        int clamped = Math.max(0, Math.min(target, current));
        int pct = target > 0 ? (clamped * 100) / target : 100;
        int filled = Math.max(0, Math.min(10, pct / 10));
        return "\u00A7a" + "\u2588".repeat(filled) + "\u00A78" + "\u2591".repeat(10 - filled)
                + " \u00A7f" + clamped + "/" + target + " \u00A77(" + pct + "%)";
    }

    static boolean isInstance(Class<?> cls, Object obj) {
        return cls != null && obj != null && cls.isInstance(obj);
    }

    static boolean isProto(Entity e) { return isInstance(CLS_PROTO, e); }
    static boolean isMound(Entity e) { return isInstance(CLS_MOUND, e); }
    static boolean isWomb(Entity e) { return isInstance(CLS_WOMB, e); }
    static boolean isOrganoid(Entity e) { return isInstance(CLS_ORGANOID, e); }
    static boolean isExperiment(Entity e) { return isInstance(CLS_EXPERIMENT, e); }
    static boolean isHyper(Entity e) { return isInstance(CLS_HYPER, e); }
    static boolean isEvolved(Entity e) { return isInstance(CLS_EVOLVED, e); }
    static boolean isInfected(Entity e) { return isInstance(CLS_INFECTED, e); }

    // =========================================================================
    // Hourly Orbital Sweep
    // =========================================================================
    @SubscribeEvent
    public void onServerTickPost(ServerTickEvent.Post event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_BIO_SATELLITE.get()) return;
        MinecraftServer server = event.getServer();
        if (server.getPlayerList().getPlayers().isEmpty()) return;

        int intervalTicks = Math.max(6000, BallisticsConfig.SAT_HOURLY_BROADCAST_MINUTES.get() * 1200);
        int ticks = server.getTickCount();
        if (ticks <= 0 || ticks % intervalTicks != 0) return;

        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (!data.isSatelliteUnlocked()) return;

        SweepReport report = runSweep(server, true);
        String msg = formatCompactHourly(report);
        server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        lastScanMs.clear();
        sectors.clear();
        cachedReport = null;
        cachedReportMs = 0L;
    }

    // =========================================================================
    // Bio-Satellite Public API
    // =========================================================================
    public static String handleSatelliteQuery(MinecraftServer server, ServerPlayer playerOrNull) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_BIO_SATELLITE.get()) {
            return "\u00A7c[Bio-Satellite] System is disabled in config.";
        }
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (!data.isSatelliteUnlocked()) {
            return formatSatelliteStatus(data);
        }

        if (playerOrNull != null) {
            long now = System.currentTimeMillis();
            int baseCd = BallisticsConfig.SAT_SCAN_COOLDOWN_SECONDS.get();
            boolean inTower = CommTowerHandler.isPlayerInOnlineTower(playerOrNull, data, now);
            long cdMs = (inTower ? Math.min(baseCd, 10) : baseCd) * 1000L;
            Long prev = lastScanMs.get(playerOrNull.getUUID());
            if (prev != null && (now - prev) < cdMs) {
                long left = Math.max(1L, (cdMs - (now - prev)) / 1000L);
                return "\u00A7e[Bio-Satellite] Orbital optics recharging (" + left + "s).";
            }
            lastScanMs.put(playerOrNull.getUUID(), now);
        }

        SweepReport report = runSweep(server, false);
        return formatFullReport(report);
    }

    public static String formatSatelliteStatus(CommunitySavedData data) {
        int hT = BallisticsConfig.SAT_HULL_TARGET.get();
        int aT = BallisticsConfig.SAT_AVIONICS_TARGET.get();
        int fT = BallisticsConfig.SAT_FUEL_TARGET.get();
        int bT = BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get();
        int cT = BallisticsConfig.SAT_CASH_STACKS_TARGET.get();
        int totalCur = Math.min(hT, data.getSatHull()) + Math.min(aT, data.getSatAvionics())
                + Math.min(fT, data.getSatFuel()) + Math.min(bT, data.getSatBioSamples())
                + Math.min(cT, data.getSatCashStacks());
        int totalMax = hT + aT + fT + bT + cT;
        int overallPct = totalMax > 0 ? (totalCur * 100) / totalMax : 100;

        StringBuilder sb = new StringBuilder();
        sb.append("\u00A7b\u00A7l\uD83D\uDEF0 [ORBITAL BIO-SATELLITE] \u00A77(")
                .append(data.isSatelliteUnlocked() ? "\u00A7aONLINE" : "\u00A7e" + overallPct + "% Built").append("\u00A77)\n");
        sb.append("\u00A77  1. Hull (Steel/Heavy Plate/Sturdy Sheet): ").append(progressBar(data.getSatHull(), hT)).append("\n");
        sb.append("\u00A77  2. Avionics (Electronics/Circuit/Mech/Tube): ").append(progressBar(data.getSatAvionics(), aT)).append("\n");
        sb.append("\u00A77  3. Propellant (Diesel/Gas/Biodiesel Bucket): ").append(progressBar(data.getSatFuel(), fT)).append("\n");
        sb.append("\u00A77  4. Bio-Sensors (Rare Spore Organs): ").append(progressBar(data.getSatBioSamples(), bT)).append("\n");
        sb.append("\u00A77  5. Launch Fund (Credit Bundles): ").append(progressBar(data.getSatCashStacks(), cT));
        if (!data.isSatelliteUnlocked()) {
            sb.append("\n\u00A7e  Hold any material above & run \u00A7f/bio-satellite donate\u00A7e!");
        }
        appendTopContributors(sb, data.getSatContributors());
        return sb.toString();
    }

    public static int donateSatellite(ServerPlayer player) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_BIO_SATELLITE.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Bio-Satellite] System is disabled."), false);
            return 0;
        }
        MinecraftServer server = player.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (data.isSatelliteUnlocked()) {
            player.displayClientMessage(Component.literal("\u00A7a[Bio-Satellite] Already in orbit! Run \u00A7f/bio-satellite\u00A7a to scan."), false);
            return 0;
        }

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00A7e[Bio-Satellite] Hold Hull, Avionics, Fuel Bucket, Spore Organ, or Credit Bundle to donate."), false);
            return 0;
        }

        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(held.getItem());
        String id = rl != null ? rl.toString().toLowerCase(Locale.ROOT) : "";

        String pool = null;
        int remaining = 0;
        boolean returnsBucket = false;
        boolean singleCashToStack = false;

        if (held.is(TAG_STEEL) || HULL_EXTRA.contains(id)) {
            pool = "hull";
            remaining = BallisticsConfig.SAT_HULL_TARGET.get() - data.getSatHull();
        } else if (AVIONICS_ITEMS.contains(id)) {
            pool = "avionics";
            remaining = BallisticsConfig.SAT_AVIONICS_TARGET.get() - data.getSatAvionics();
        } else if (isRefinedFuelBucket(held)) {
            pool = "fuel";
            remaining = BallisticsConfig.SAT_FUEL_TARGET.get() - data.getSatFuel();
            returnsBucket = true;
        } else if (BIO_SAMPLES.contains(id)) {
            pool = "bio";
            remaining = BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get() - data.getSatBioSamples();
        } else if (held.getItem() == ModItems.CASH_BUNDLE.get()) {
            pool = "cash";
            remaining = BallisticsConfig.SAT_CASH_STACKS_TARGET.get() - data.getSatCashStacks();
        } else if (held.getItem() == ModItems.CASH.get()) {
            if (held.getCount() < 9) {
                player.displayClientMessage(Component.literal("\u00A7e[Bio-Satellite] Hold at least 9 Realm Credits (1 Credit Bundle) to donate!"), false);
                return 0;
            }
            pool = "cash";
            remaining = BallisticsConfig.SAT_CASH_STACKS_TARGET.get() - data.getSatCashStacks();
            singleCashToStack = true;
        }

        if (pool == null) {
            player.displayClientMessage(Component.literal("\u00A7c[Bio-Satellite] That item isn't needed for the launch. Check \u00A7f/bio-satellite\u00A7c."), false);
            return 0;
        }
        if (remaining <= 0) {
            player.displayClientMessage(Component.literal("\u00A7a[Bio-Satellite] That component is already 100% funded!"), false);
            return 0;
        }

        String playerName = player.getGameProfile().getName();
        String itemLabel = held.getHoverName().getString();
        int donated;
        if (singleCashToStack) {
            int maxStacks = held.getCount() / 9;
            donated = Math.min(maxStacks, remaining);
            held.shrink(donated * 9);
            itemLabel = "Credit Bundle(s)";
        } else {
            donated = Math.min(held.getCount(), remaining);
            held.shrink(donated);
            if (returnsBucket) {
                CommunityGoalHandler.giveOrDrop(player, new ItemStack(Items.BUCKET, donated));
            }
        }

        data.addSatProgress(pool, donated, playerName);
        player.inventoryMenu.broadcastChanges();
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), playerName);
        rec.projectDonations += donated;
        data.markRecordsDirty();

        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A7b\uD83D\uDEF0 [Bio-Satellite] \u00A7f" + playerName
                        + " \u00A77donated \u00A7a" + donated + "x " + itemLabel + " \u00A78(" + pool + ")"),
                false
        );

        if (isSatelliteComplete(data)) {
            data.unlockSatellite();
            broadcastLaunch(server,
                    "\u00A7b\u00A7l\uD83D\uDEF0 [ORBITAL LAUNCH COMPLETE] Bio-Satellite is now ONLINE!",
                    "\u00A7aUse \u00A7f/bio-satellite\u00A7a for live Spore telemetry! Hourly sweeps enabled & Communication Towers linked!");
        }
        return donated;
    }

    private static boolean isSatelliteComplete(CommunitySavedData data) {
        return data.getSatHull() >= BallisticsConfig.SAT_HULL_TARGET.get()
                && data.getSatAvionics() >= BallisticsConfig.SAT_AVIONICS_TARGET.get()
                && data.getSatFuel() >= BallisticsConfig.SAT_FUEL_TARGET.get()
                && data.getSatBioSamples() >= BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get()
                && data.getSatCashStacks() >= BallisticsConfig.SAT_CASH_STACKS_TARGET.get();
    }

    // =========================================================================
    // Black Market Orbital Relay Public API + /resupply
    // =========================================================================
    public static String formatRelayStatus(CommunitySavedData data) {
        int hT = BallisticsConfig.RELAY_HULL_TARGET.get();
        int eT = BallisticsConfig.RELAY_ELECTRONICS_TARGET.get();
        int fT = BallisticsConfig.RELAY_FUEL_TARGET.get();
        int cT = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get();
        int totalCur = Math.min(hT, data.getRelayHull()) + Math.min(eT, data.getRelayElectronics())
                + Math.min(fT, data.getRelayFuel()) + Math.min(cT, data.getRelayCashStacks());
        int totalMax = hT + eT + fT + cT;
        int overallPct = totalMax > 0 ? (totalCur * 100) / totalMax : 100;

        StringBuilder sb = new StringBuilder();
        sb.append("\u00A76\u00A7l\uD83D\uDEF0 [BLACK MARKET ORBITAL RELAY] \u00A77(")
                .append(data.isRelayUnlocked() ? "\u00A7aONLINE" : "\u00A7e" + overallPct + "% Built").append("\u00A77)\n");
        sb.append("\u00A77  1. Frame (Steel/Brass/Heavy Plate/Sturdy Sheet): ").append(progressBar(data.getRelayHull(), hT)).append("\n");
        sb.append("\u00A77  2. Transceivers (Electronics/Circuit/Mech/Tube): ").append(progressBar(data.getRelayElectronics(), eT)).append("\n");
        sb.append("\u00A77  3. Fuel (Diesel/Gas/Biodiesel Bucket): ").append(progressBar(data.getRelayFuel(), fT)).append("\n");
        sb.append("\u00A77  4. Uplink Fund (Credit Bundles): ").append(progressBar(data.getRelayCashStacks(), cT));
        if (data.isRelayUnlocked()) {
            sb.append("\n\u00A7a  Active Perks: \u00A7f-")
                    .append(BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get()).append("% Radio Buy, +")
                    .append(BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get()).append("% Gun Sell, Daily \u00A7e/resupply");
        } else {
            sb.append("\n\u00A7e  Unlocks: \u00A7f-").append(BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get())
                    .append("% Radio Buy, +").append(BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get())
                    .append("% Gun Sell & Daily \u00A7f/resupply\u00A7e! Run \u00A7f/relay donate\u00A7e.");
        }
        appendTopContributors(sb, data.getRelayContributors());
        return sb.toString();
    }

    public static int donateRelay(ServerPlayer player) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_ORBITAL_RELAY.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Orbital Relay] System is disabled."), false);
            return 0;
        }
        MinecraftServer server = player.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (data.isRelayUnlocked()) {
            player.displayClientMessage(Component.literal("\u00A7a[Orbital Relay] Already online! Use \u00A7f/resupply\u00A7a daily."), false);
            return 0;
        }

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00A7e[Orbital Relay] Hold Steel/Brass, Electronics, Fuel Bucket, or Credit Bundle to donate."), false);
            return 0;
        }

        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(held.getItem());
        String id = rl != null ? rl.toString().toLowerCase(Locale.ROOT) : "";

        String pool = null;
        int remaining = 0;
        boolean returnsBucket = false;
        boolean singleCashToStack = false;

        if (held.is(TAG_STEEL) || held.is(TAG_BRASS) || HULL_EXTRA.contains(id)) {
            pool = "hull";
            remaining = BallisticsConfig.RELAY_HULL_TARGET.get() - data.getRelayHull();
        } else if (AVIONICS_ITEMS.contains(id)) {
            pool = "electronics";
            remaining = BallisticsConfig.RELAY_ELECTRONICS_TARGET.get() - data.getRelayElectronics();
        } else if (isRefinedFuelBucket(held)) {
            pool = "fuel";
            remaining = BallisticsConfig.RELAY_FUEL_TARGET.get() - data.getRelayFuel();
            returnsBucket = true;
        } else if (held.getItem() == ModItems.CASH_BUNDLE.get()) {
            pool = "cash";
            remaining = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get() - data.getRelayCashStacks();
        } else if (held.getItem() == ModItems.CASH.get()) {
            if (held.getCount() < 9) {
                player.displayClientMessage(Component.literal("\u00A7e[Orbital Relay] Hold at least 9 Realm Credits (1 Credit Bundle) to donate!"), false);
                return 0;
            }
            pool = "cash";
            remaining = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get() - data.getRelayCashStacks();
            singleCashToStack = true;
        }

        if (pool == null) {
            player.displayClientMessage(Component.literal("\u00A7c[Orbital Relay] That item isn't needed. Check \u00A7f/relay\u00A7c."), false);
            return 0;
        }
        if (remaining <= 0) {
            player.displayClientMessage(Component.literal("\u00A7a[Orbital Relay] That component is already 100% funded!"), false);
            return 0;
        }

        String playerName = player.getGameProfile().getName();
        String itemLabel = held.getHoverName().getString();
        int donated;
        if (singleCashToStack) {
            donated = Math.min(held.getCount() / 9, remaining);
            held.shrink(donated * 9);
            itemLabel = "Credit Bundle(s)";
        } else {
            donated = Math.min(held.getCount(), remaining);
            held.shrink(donated);
            if (returnsBucket) {
                CommunityGoalHandler.giveOrDrop(player, new ItemStack(Items.BUCKET, donated));
            }
        }

        data.addRelayProgress(pool, donated, playerName);
        player.inventoryMenu.broadcastChanges();
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), playerName);
        rec.projectDonations += donated;
        data.markRecordsDirty();

        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A76\uD83D\uDEF0 [Orbital Relay] \u00A7f" + playerName
                        + " \u00A77donated \u00A7a" + donated + "x " + itemLabel + " \u00A78(" + pool + ")"),
                false
        );

        if (isRelayComplete(data)) {
            data.unlockRelay();
            broadcastLaunch(server,
                    "\u00A76\u00A7l\uD83D\uDEF0 [ORBITAL RELAY ONLINE] Black Market uplink established!",
                    "\u00A7aPermanent \u00A7f-" + BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get()
                            + "% Supply Radio BUY\u00A7a, \u00A7f+" + BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get()
                            + "% Gun Buyback\u00A7a & daily \u00A7f/resupply\u00A7a unlocked!");
        }
        return donated;
    }

    private static boolean isRelayComplete(CommunitySavedData data) {
        return data.getRelayHull() >= BallisticsConfig.RELAY_HULL_TARGET.get()
                && data.getRelayElectronics() >= BallisticsConfig.RELAY_ELECTRONICS_TARGET.get()
                && data.getRelayFuel() >= BallisticsConfig.RELAY_FUEL_TARGET.get()
                && data.getRelayCashStacks() >= BallisticsConfig.RELAY_CASH_STACKS_TARGET.get();
    }

    public static int claimDailyResupply(ServerPlayer player) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_ORBITAL_RELAY.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Resupply] Orbital Relay is disabled."), false);
            return 0;
        }
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        if (!data.isRelayUnlocked()) {
            player.displayClientMessage(Component.literal("\u00A7e[Resupply] Locked until the \u00A7fBlack Market Orbital Relay\u00A7e is built (\u00A7f/relay\u00A7e)."), false);
            return 0;
        }

        long now = System.currentTimeMillis();
        long cdMs = BallisticsConfig.RELAY_RESUPPLY_COOLDOWN_HOURS.get() * 3_600_000L;
        String uuid = player.getUUID().toString();
        long last = data.getLastResupplyMs(uuid);
        if (last > 0 && (now - last) < cdMs) {
            long remMin = Math.max(1L, (cdMs - (now - last)) / 60_000L);
            long h = remMin / 60L;
            long m = remMin % 60L;
            player.displayClientMessage(Component.literal("\u00A7e[Resupply] Next drop available in \u00A7f" + h + "h " + m + "m\u00A7e."), false);
            return 0;
        }

        data.setLastResupplyMs(uuid, now);
        CommunityGoalHandler.giveOrDrop(player, CommunityGoalHandler.getOptionalItem("superbwarfare:medical_kit", 2));
        CommunityGoalHandler.giveOrDrop(player, CommunityGoalHandler.getOptionalItem("toughasnails:purified_water_bottle", 2));
        CommunityGoalHandler.giveOrDrop(player, CommunityGoalHandler.getOptionalItem("superbwarfare:armor_plate", 1));

        String ammoDesc = giveMatchingAmmoMag(player, player.getMainHandItem());
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.2f);
        player.displayClientMessage(
                Component.literal("\u00A7a\uD83D\uDEF0 [Resupply Drop] Received \u00A7f2x Medkit, 2x Water, 1x Armor Plate, " + ammoDesc + "\u00A7a!"),
                false
        );
        return 1;
    }

    static String giveMatchingAmmoMag(ServerPlayer player, ItemStack heldGun) {
        String ammoId = "tacz:9mm";
        int amount = 16;
        ItemStack gunStack = (heldGun != null && heldGun.getItem() instanceof IGun) ? heldGun : ItemStack.EMPTY;
        if (gunStack.isEmpty()) {
            for (int i = 0; i < 9; i++) {
                ItemStack slot = player.getInventory().getItem(i);
                if (slot.getItem() instanceof IGun) {
                    gunStack = slot;
                    break;
                }
            }
        }
        if (gunStack.getItem() instanceof IGun iGun) {
            ResourceLocation gunId = iGun.getGunId(gunStack);
            if (gunId != null) {
                Optional<CommonGunIndex> optIdx = TimelessAPI.getCommonGunIndex(gunId);
                if (optIdx.isPresent() && optIdx.get().getGunData() != null) {
                    ResourceLocation foundAmmo = optIdx.get().getGunData().getAmmoId();
                    int foundMag = optIdx.get().getGunData().getAmmoAmount();
                    if (foundAmmo != null) ammoId = foundAmmo.toString();
                    if (foundMag > 0) amount = Math.min(60, foundMag);
                }
            }
        }
        ItemStack ammo = com.tacz.guns.api.item.builder.AmmoItemBuilder.create()
                .setId(ResourceLocation.parse(ammoId)).setCount(amount).build();
        ammo.getItem().verifyComponentsAfterLoad(ammo);
        CommunityGoalHandler.giveOrDrop(player, ammo);
        String shortName = ammoId.contains(":") ? ammoId.substring(ammoId.indexOf(':') + 1) : ammoId;
        return amount + "x " + shortName;
    }

    // =========================================================================
    // Spore Telemetry Sweep
    // =========================================================================
    public record CalamityEntry(String name, int hpPct, String area) {}
    public record ProtoEntry(int biomass, int hosts, String area) {}

    public record SweepReport(
            int totalHiveminds,
            int protoWorldThreshold,
            List<ProtoEntry> loadedProtos,
            List<CalamityEntry> calamities,
            int moundCount,
            int oldestMoundPct,
            String nearestMoundArea,
            int regularCount,
            int evolvedCount,
            int hyperCount,
            int experimentCount,
            int organoidCount,
            int totalLoadedSpore,
            String hotspotSector,
            int defcon,
            int deltaInfected,
            int deltaMounds,
            int deltaHiveminds,
            boolean hasDelta
    ) {}

    public static SweepReport runSweep(MinecraftServer server, boolean saveSnapshot) {
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        CommunitySavedData data = CommunitySavedData.get(overworld);

        // 1. Read real SporeSavedData hivemind count via reflection
        int totalHiveminds = 0;
        List<ProtoEntry> loadedProtos = new ArrayList<>();
        try {
            if (MTH_GET_DATA_LOC != null && MTH_GET_HIVEMIND_COUNT != null) {
                Object savedObj = MTH_GET_DATA_LOC.invoke(null, overworld);
                if (savedObj != null) {
                    Object cnt = MTH_GET_HIVEMIND_COUNT.invoke(savedObj);
                    if (cnt instanceof Integer i) totalHiveminds = i;
                }
            }
        } catch (Throwable ignored) {
        }

        // 2. Scan currently loaded Overworld entities (ZERO chunk loading!)
        int regular = 0, evolved = 0, hyper = 0, experiment = 0, organoid = 0, mounds = 0;
        int oldestMoundPct = 0;
        double nearestMoundDistSq = Double.MAX_VALUE;
        String nearestMoundArea = null;
        List<CalamityEntry> calamities = new ArrayList<>();
        Map<String, Integer> sectorCounts = new HashMap<>();

        for (Entity e : overworld.getAllEntities()) {
            if (!(e instanceof LivingEntity living)) continue;
            if (!living.isAlive() || e.isRemoved()) continue;
            if (!BallisticsHandler.isSporeMob(e)) continue;

            BlockPos bp = e.blockPosition();
            String sectorKey = sectorOnly(spawn, bp);
            sectorCounts.merge(sectorKey, 1, Integer::sum);

            if (BallisticsHandler.isRootCalamity(e)) {
                int hpPct = living.getMaxHealth() > 0
                        ? Math.round((living.getHealth() / living.getMaxHealth()) * 100f) : 100;
                calamities.add(new CalamityEntry(
                        e.getType().getDescription().getString(),
                        Math.max(1, hpPct),
                        RadioBroadcastHandler.formatSector(spawn, bp)
                ));
            } else if (isProto(e)) {
                int biomass = 0, hosts = 0;
                try {
                    if (MTH_PROTO_BIOMASS != null) biomass = (Integer) MTH_PROTO_BIOMASS.invoke(e);
                    if (MTH_PROTO_HOSTS != null) hosts = (Integer) MTH_PROTO_HOSTS.invoke(e);
                } catch (Throwable ignored) {
                }
                loadedProtos.add(new ProtoEntry(biomass, hosts, RadioBroadcastHandler.formatSector(spawn, bp)));
                organoid++;
            } else if (isMound(e)) {
                mounds++;
                organoid++;
                try {
                    if (MTH_MOUND_AGE != null && MTH_MOUND_MAX_AGE != null) {
                        int age = (Integer) MTH_MOUND_AGE.invoke(e);
                        int max = Math.max(1, (Integer) MTH_MOUND_MAX_AGE.invoke(e));
                        int pct = Math.min(100, Math.round((age * 100f) / max));
                        if (pct > oldestMoundPct) oldestMoundPct = pct;
                    }
                } catch (Throwable ignored) {
                }
                double dSq = spawn.distSqr(bp);
                if (dSq < nearestMoundDistSq) {
                    nearestMoundDistSq = dSq;
                    nearestMoundArea = RadioBroadcastHandler.formatSector(spawn, bp);
                }
            } else if (isOrganoid(e) || isWomb(e)) {
                organoid++;
            } else if (isExperiment(e)) {
                experiment++;
            } else if (isHyper(e)) {
                hyper++;
            } else if (isEvolved(e)) {
                evolved++;
            } else if (isInfected(e)) {
                regular++;
            } else {
                regular++;
            }
        }

        if (totalHiveminds < loadedProtos.size()) totalHiveminds = loadedProtos.size();
        int totalLoaded = regular + evolved + hyper + experiment + organoid + calamities.size();

        String hotspot = sectorCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .orElse("Clear");

        int defcon = 5;
        if (totalHiveminds >= 3 || calamities.size() >= 2) defcon = 1;
        else if (!calamities.isEmpty() || totalHiveminds >= 2) defcon = 2;
        else if (totalHiveminds == 1 || oldestMoundPct >= 80 || hyper + experiment >= 5) defcon = 3;
        else if (totalLoaded >= 15 || mounds > 0 || evolved >= 5) defcon = 4;

        boolean hasDelta = data.getLastSweepInfected() >= 0;
        int dInf = hasDelta ? (totalLoaded - data.getLastSweepInfected()) : 0;
        int dMnd = hasDelta ? (mounds - data.getLastSweepMounds()) : 0;
        int dHiv = hasDelta ? (totalHiveminds - data.getLastSweepHiveminds()) : 0;

        if (saveSnapshot) {
            data.setLastSweepSnapshot(totalLoaded, mounds, totalHiveminds);
        }

        SweepReport report = new SweepReport(
                totalHiveminds, 3, loadedProtos, calamities,
                mounds, oldestMoundPct, nearestMoundArea,
                regular, evolved, hyper, experiment, organoid,
                totalLoaded, hotspot, defcon, dInf, dMnd, dHiv, hasDelta
        );
        long nowMs=System.currentTimeMillis();
        sectors.entrySet().removeIf(entry->nowMs-entry.getValue().time>300_000L);
        sectorCounts.forEach((k,count)->sectors.put(k,new Observation(count,nowMs)));
        cachedReport = report;
        cachedReportMs = System.currentTimeMillis();
        return report;
    }

    private record Observation(int contacts,long time) {}
    // Only the nine existing compass sectors, populated by the shared loaded-entity sweep.
    private static final Map<String,Observation> sectors=new HashMap<>();
    static String recon(ServerPlayer player,String[] args) {
        var level=player.server.overworld();
        CommandCenter.check(player.level()==level,"Overworld only.");
        CommandCenter.check(BallisticsConfig.ENABLE_BIO_SATELLITE.get() &&
            CommunitySavedData.get(level).isSatelliteUnlocked(),"Build the bio-satellite in Support first.");
        if (player.server.getAverageTickTimeNanos()>45000000) return "Scan deferred • server busy";
        int x=args.length==1?player.getBlockX():CommandCenter.number(args[1]);
        int z=args.length==1?player.getBlockZ():CommandCenter.number(args[2]);
        CommandCenter.check(Math.abs((long)x)<29999900 && Math.abs((long)z)<29999900,"Outside world border.");
        var report=getCachedOrRunSweep(player.server);
        String key=sectorOnly(level.getSharedSpawnPos(),new BlockPos(x,0,z));
        var obs=sectors.get(key);
        String count=obs==null?"no recent sightings":obs.contacts+" observed "+Math.max(0,(System.currentTimeMillis()-obs.time)/1000)+"s ago";
        String pad=!level.hasChunk(x>>4,z>>4)?"terrain unknown":Operations.pad(level,x,z)==null?"pad unverified":"clear pad nearby";
        return key+" • "+count+" • "+pad+" • DEFCON "+report.defcon();
    }

    static SweepReport getCachedOrRunSweep(MinecraftServer server) {
        SweepReport snap = cachedReport;
        if (snap != null && (System.currentTimeMillis() - cachedReportMs) < 10_000L) {
            return snap;
        }
        return runSweep(server, false);
    }

    static int getCurrentDefcon(MinecraftServer server) {
        return getCachedOrRunSweep(server).defcon();
    }

    private static String defconLabel(int d) {
        return switch (d) {
            case 1 -> "\u00A74\u00A7lDEFCON 1 (CRITICAL)";
            case 2 -> "\u00A7cDEFCON 2 (SEVERE)";
            case 3 -> "\u00A76DEFCON 3 (ELEVATED)";
            case 4 -> "\u00A7eDEFCON 4 (GUARDED)";
            default -> "\u00A7aDEFCON 5 (LOW)";
        };
    }

    private static String deltaStr(int d, boolean has) {
        if (!has || d == 0) return "";
        return d > 0 ? " \u00A7c(\u25B2+" + d + ")" : " \u00A7a(\u25BC" + d + ")";
    }

    public static String formatFullReport(SweepReport r) {
        StringBuilder sb = new StringBuilder();
        sb.append("\u00A7b\u00A7l\uD83D\uDEF0 [BIO-SATELLITE TELEMETRY] \u00A7r").append(defconLabel(r.defcon())).append("\n");
        sb.append("\u00A77  Proto Hiveminds: \u00A7f").append(r.totalHiveminds()).append("/").append(r.protoWorldThreshold())
                .append(deltaStr(r.deltaHiveminds(), r.hasDelta()))
                .append(r.totalHiveminds() >= r.protoWorldThreshold() ? " \u00A74(WORLD TRANSFORMED!)" : "").append("\n");
        for (ProtoEntry p : r.loadedProtos()) {
            sb.append("\u00A7c    \u2022 Proto Hivemind \u00A77@ \u00A7e").append(p.area())
                    .append(" \u00A78| Biomass: ").append(p.biomass()).append(" | Hosts: ").append(p.hosts()).append("\n");
        }
        sb.append("\u00A77  Active Calamities: \u00A7f").append(r.calamities().size()).append("\n");
        for (CalamityEntry c : r.calamities()) {
            sb.append("\u00A74    \u2022 ").append(c.name()).append(" \u00A77(").append(c.hpPct()).append("% HP) @ \u00A7e").append(c.area()).append("\n");
        }
        sb.append("\u00A77  Mounds: \u00A7f").append(r.moundCount()).append(deltaStr(r.deltaMounds(), r.hasDelta()));
        if (r.moundCount() > 0) {
            sb.append(" \u00A78| Oldest: ").append(r.oldestMoundPct() >= 80 ? "\u00A7c" : "\u00A7e").append(r.oldestMoundPct()).append("%");
            if (r.nearestMoundArea() != null) sb.append(" \u00A78| Nearest: \u00A7e").append(r.nearestMoundArea());
        }
        sb.append("\n\u00A77  Loaded Bio-Signatures: \u00A7f").append(r.totalLoadedSpore()).append(deltaStr(r.deltaInfected(), r.hasDelta()))
                .append(" \u00A78[Reg:").append(r.regularCount())
                .append(" Evo:").append(r.evolvedCount())
                .append(" Hyp:").append(r.hyperCount())
                .append(" Exp:").append(r.experimentCount())
                .append(" Org:").append(r.organoidCount()).append("]\n");
        sb.append("\u00A77  Hotspot: \u00A7e").append(r.hotspotSector())
                .append(" \u00A78(Approx. sectors, loaded chunks only)");
        return sb.toString();
    }

    private static String formatCompactHourly(SweepReport r) {
        StringBuilder sb = new StringBuilder();
        sb.append("\u00A78[\u00A7b\uD83D\uDEF0 BIO-SATELLITE HOURLY SWEEP\u00A78] ").append(defconLabel(r.defcon()))
                .append(" \u00A77| Hiveminds: \u00A7f").append(r.totalHiveminds()).append("/").append(r.protoWorldThreshold())
                .append(deltaStr(r.deltaHiveminds(), r.hasDelta()))
                .append(" \u00A77| Calamities: \u00A7f").append(r.calamities().size())
                .append(" \u00A77| Mounds: \u00A7f").append(r.moundCount()).append(deltaStr(r.deltaMounds(), r.hasDelta()))
                .append(" \u00A77| Bio: \u00A7f").append(r.totalLoadedSpore()).append(deltaStr(r.deltaInfected(), r.hasDelta()))
                .append(" \u00A77| Hotspot: \u00A7e").append(r.hotspotSector());
        if (r.oldestMoundPct() >= 80 && r.nearestMoundArea() != null) {
            sb.append(" \u00A7c(ALERT: Mound @ ").append(r.oldestMoundPct()).append("% in ").append(r.nearestMoundArea()).append("!)");
        }
        return sb.toString();
    }

    private static String sectorOnly(BlockPos spawn, BlockPos target) {
        double dx = target.getX() - spawn.getX();
        double dz = target.getZ() - spawn.getZ();
        if (dx * dx + dz * dz < 1600) return "Sector 0";
        String[] c = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
        double deg = Math.toDegrees(Math.atan2(dz, dx));
        if (deg < 0) deg += 360.0;
        return "Sector " + c[(int) Math.round(deg / 45.0) % 8];
    }

    private static void appendTopContributors(StringBuilder sb, Map<String, Integer> map) {
        if (map.isEmpty()) return;
        List<Map.Entry<String, Integer>> top = map.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3).toList();
        sb.append("\n\u00A77  Top Contributors: ");
        for (int i = 0; i < top.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append("\u00A7f").append(top.get(i).getKey()).append("\u00A77 (").append(top.get(i).getValue()).append(")");
        }
    }

    static int getSatellitePercent(CommunitySavedData data) {
        int hT = BallisticsConfig.SAT_HULL_TARGET.get();
        int aT = BallisticsConfig.SAT_AVIONICS_TARGET.get();
        int fT = BallisticsConfig.SAT_FUEL_TARGET.get();
        int bT = BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get();
        int cT = BallisticsConfig.SAT_CASH_STACKS_TARGET.get();
        int totalCur = Math.min(hT, data.getSatHull()) + Math.min(aT, data.getSatAvionics())
                + Math.min(fT, data.getSatFuel()) + Math.min(bT, data.getSatBioSamples())
                + Math.min(cT, data.getSatCashStacks());
        int totalMax = hT + aT + fT + bT + cT;
        return totalMax > 0 ? (totalCur * 100) / totalMax : 100;
    }

    static int getRelayPercent(CommunitySavedData data) {
        int hT = BallisticsConfig.RELAY_HULL_TARGET.get();
        int eT = BallisticsConfig.RELAY_ELECTRONICS_TARGET.get();
        int fT = BallisticsConfig.RELAY_FUEL_TARGET.get();
        int cT = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get();
        int totalCur = Math.min(hT, data.getRelayHull()) + Math.min(eT, data.getRelayElectronics())
                + Math.min(fT, data.getRelayFuel()) + Math.min(cT, data.getRelayCashStacks());
        int totalMax = hT + eT + fT + cT;
        return totalMax > 0 ? (totalCur * 100) / totalMax : 100;
    }

    public static Component buildSatellitePanel(MinecraftServer server, ServerPlayer playerOrNull) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_BIO_SATELLITE.get()) {
            return TacticalUi.header("\u00A7b", "\uD83D\uDEF0", "ORBITAL BIO-SATELLITE", "\u00A7cDISABLED")
                    .append(TacticalUi.line("\u00A7cSystem is disabled in config."))
                    .append(TacticalUi.footer());
        }
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (!data.isSatelliteUnlocked()) {
            int pct = getSatellitePercent(data);
            MutableComponent m = TacticalUi.header("\u00A7b", "\uD83D\uDEF0", "ORBITAL BIO-SATELLITE", "\u00A7e" + pct + "% BUILT");
            m.append(TacticalUi.line(TacticalUi.checkMark(data.getSatHull(), BallisticsConfig.SAT_HULL_TARGET.get())
                    + "\u00A77Hull (Steel/Heavy/Sturdy): " + TacticalUi.progressBar(data.getSatHull(), BallisticsConfig.SAT_HULL_TARGET.get(), 10)));
            m.append(TacticalUi.line(TacticalUi.checkMark(data.getSatAvionics(), BallisticsConfig.SAT_AVIONICS_TARGET.get())
                    + "\u00A77Avionics (Circuit/Mech/Tube): " + TacticalUi.progressBar(data.getSatAvionics(), BallisticsConfig.SAT_AVIONICS_TARGET.get(), 10)));
            m.append(TacticalUi.line(TacticalUi.checkMark(data.getSatFuel(), BallisticsConfig.SAT_FUEL_TARGET.get())
                    + "\u00A77Propellant (Refined Fuel): " + TacticalUi.progressBar(data.getSatFuel(), BallisticsConfig.SAT_FUEL_TARGET.get(), 10)));
            m.append(TacticalUi.line(TacticalUi.checkMark(data.getSatBioSamples(), BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get())
                    + "\u00A77Bio-Sensors (Spore Organs): " + TacticalUi.progressBar(data.getSatBioSamples(), BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get(), 10)));
            m.append(TacticalUi.line(TacticalUi.checkMark(data.getSatCashStacks(), BallisticsConfig.SAT_CASH_STACKS_TARGET.get())
                    + "\u00A77Launch Fund (Credit Bundles): " + TacticalUi.progressBar(data.getSatCashStacks(), BallisticsConfig.SAT_CASH_STACKS_TARGET.get(), 10)));
            appendTopContributorsComp(m, data.getSatContributors());
            m.append(TacticalUi.line("\u00A77Hold any material above and click \u00A7a[+ Donate Held]\u00A77!"));
            m.append(TacticalUi.actionBar(
                    TacticalUi.runBtn("+ Donate Held", ChatFormatting.GREEN, "/bio-satellite donate", "Donate items held in your main hand"),
                    TacticalUi.runBtn("\u21BB Refresh", ChatFormatting.AQUA, "/bio-satellite", "Refresh Bio-Satellite progress"),
                    TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI"),
                    TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View unified server sitrep")
            ));
            m.append(TacticalUi.footer());
            return m;
        }

        if (playerOrNull != null) {
            long now = System.currentTimeMillis();
            int baseCd = BallisticsConfig.SAT_SCAN_COOLDOWN_SECONDS.get();
            boolean inTower = CommTowerHandler.isPlayerInOnlineTower(playerOrNull, data, now);
            long cdMs = (inTower ? Math.min(baseCd, 10) : baseCd) * 1000L;
            Long prev = lastScanMs.get(playerOrNull.getUUID());
            if (prev != null && (now - prev) < cdMs) {
                long left = Math.max(1L, (cdMs - (now - prev)) / 1000L);
                return TacticalUi.header("\u00A7b", "\uD83D\uDEF0", "BIO-SATELLITE", "\u00A7eRECHARGING")
                        .append(TacticalUi.line("\u00A7eOrbital optics recharging — ready in \u00A7f" + left + "s\u00A7e."
                                + (inTower ? " \u00A7b(Tower boost: 10s cd)" : " \u00A78(10s inside online tower)")))
                        .append(TacticalUi.actionBar(
                                TacticalUi.runBtn("\uD83D\uDCE1 Towers", ChatFormatting.GREEN, "/tower list", "Check Communication Towers"),
                                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI")
                        ))
                        .append(TacticalUi.footer());
            }
            lastScanMs.put(playerOrNull.getUUID(), now);
        }

        SweepReport r = getCachedOrRunSweep(server);
        MutableComponent m = TacticalUi.header("\u00A7b", "\uD83D\uDEF0", "BIO-SATELLITE TELEMETRY", defconLabel(r.defcon()));
        m.append(TacticalUi.line("\u00A77Proto Hiveminds: \u00A7f" + r.totalHiveminds() + "/" + r.protoWorldThreshold()
                + deltaStr(r.deltaHiveminds(), r.hasDelta())
                + (r.totalHiveminds() >= r.protoWorldThreshold() ? " \u00A74\u00A7l(WORLD TRANSFORMED!)" : "")));
        for (ProtoEntry p : r.loadedProtos()) {
            m.append(TacticalUi.line("\u00A7c  \u2022 Proto Hivemind \u00A77@ \u00A7e" + p.area() + " \u00A78| Biomass: " + p.biomass() + " | Hosts: " + p.hosts()));
        }
        m.append(TacticalUi.line("\u00A77Active Calamities: \u00A7f" + r.calamities().size()));
        for (CalamityEntry c : r.calamities()) {
            m.append(TacticalUi.line("\u00A74  \u2022 " + c.name() + " \u00A77(" + c.hpPct() + "% HP) @ \u00A7e" + c.area()));
        }
        StringBuilder mLine = new StringBuilder("\u00A77Mounds: \u00A7f" + r.moundCount() + deltaStr(r.deltaMounds(), r.hasDelta()));
        if (r.moundCount() > 0) {
            mLine.append(" \u00A78| Oldest: ").append(r.oldestMoundPct() >= 80 ? "\u00A7c" : "\u00A7e").append(r.oldestMoundPct()).append("%");
            if (r.nearestMoundArea() != null) mLine.append(" \u00A78| Nearest: \u00A7e").append(r.nearestMoundArea());
        }
        m.append(TacticalUi.line(mLine.toString()));
        m.append(TacticalUi.line("\u00A77Loaded Bio-Signatures: \u00A7f" + r.totalLoadedSpore() + deltaStr(r.deltaInfected(), r.hasDelta())
                + " \u00A78[Reg:" + r.regularCount() + " Evo:" + r.evolvedCount()
                + " Hyp:" + r.hyperCount() + " Exp:" + r.experimentCount() + " Org:" + r.organoidCount() + "]"));
        m.append(TacticalUi.line("\u00A77Hotspot: \u00A7e" + r.hotspotSector() + " \u00A78(approx. sectors, loaded chunks)"));
        m.append(TacticalUi.actionBar(
                TacticalUi.runBtn("\uD83D\uDEF0 Rescan", ChatFormatting.AQUA, "/bio-satellite", "Run another orbital sweep"),
                TacticalUi.runBtn("\uD83D\uDCE1 Towers", ChatFormatting.GREEN, "/tower list", "View Communication Towers"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI"),
                TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View unified server sitrep")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    public static Component buildRelayPanel(CommunitySavedData data, ServerPlayer playerOrNull) {
        boolean unlocked = data.isRelayUnlocked();
        int pct = getRelayPercent(data);
        String badge = unlocked ? "\u00A7a\u2714 ONLINE" : "\u00A7e" + pct + "% BUILT";
        MutableComponent m = TacticalUi.header("\u00A76", "\uD83D\uDEF0", "BLACK MARKET ORBITAL RELAY", badge);
        m.append(TacticalUi.line(TacticalUi.checkMark(data.getRelayHull(), BallisticsConfig.RELAY_HULL_TARGET.get())
                + "\u00A77Frame (Steel/Brass/Heavy): " + TacticalUi.progressBar(data.getRelayHull(), BallisticsConfig.RELAY_HULL_TARGET.get(), 10)));
        m.append(TacticalUi.line(TacticalUi.checkMark(data.getRelayElectronics(), BallisticsConfig.RELAY_ELECTRONICS_TARGET.get())
                + "\u00A77Transceivers (Circuit/Mech): " + TacticalUi.progressBar(data.getRelayElectronics(), BallisticsConfig.RELAY_ELECTRONICS_TARGET.get(), 10)));
        m.append(TacticalUi.line(TacticalUi.checkMark(data.getRelayFuel(), BallisticsConfig.RELAY_FUEL_TARGET.get())
                + "\u00A77Fuel (Refined Buckets): " + TacticalUi.progressBar(data.getRelayFuel(), BallisticsConfig.RELAY_FUEL_TARGET.get(), 10)));
        m.append(TacticalUi.line(TacticalUi.checkMark(data.getRelayCashStacks(), BallisticsConfig.RELAY_CASH_STACKS_TARGET.get())
                + "\u00A77Uplink Fund (Credit Bundles): " + TacticalUi.progressBar(data.getRelayCashStacks(), BallisticsConfig.RELAY_CASH_STACKS_TARGET.get(), 10)));
        appendTopContributorsComp(m, data.getRelayContributors());

        if (unlocked) {
            m.append(TacticalUi.line("\u00A7aActive Perks: \u00A7f-" + BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get()
                    + "% Radio Buy \u00A78| \u00A7f+" + BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get()
                    + "% Gun Sell \u00A78| \u00A7fDaily /resupply"));
            boolean ready = true;
            String cdText = "\u00A7aREADY NOW!";
            if (playerOrNull != null) {
                long cdMs = BallisticsConfig.RELAY_RESUPPLY_COOLDOWN_HOURS.get() * 3_600_000L;
                long last = data.getLastResupplyMs(playerOrNull.getUUID().toString());
                long elapsed = System.currentTimeMillis() - last;
                if (last > 0L && elapsed < cdMs) {
                    ready = false;
                    cdText = "\u00A7e" + CommTowerHandler.formatDurationShort(cdMs - elapsed);
                }
            }
            m.append(TacticalUi.line("\u00A77Daily Resupply: " + cdText));
            m.append(TacticalUi.actionBar(
                    ready ? TacticalUi.runBtn("\uD83D\uDCE6 Claim /resupply", ChatFormatting.GREEN, "/resupply", "Claim daily emergency drop")
                            : TacticalUi.runBtn("\u21BB Refresh", ChatFormatting.GOLD, "/relay", "Refresh relay status"),
                    TacticalUi.runBtn("\u2708 Supply Drops", ChatFormatting.GOLD, "/supplydrop", "Open Orbital Supply Drops"),
                    TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI"),
                    TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View unified sitrep")
            ));
        } else {
            m.append(TacticalUi.line("\u00A77Unlocks \u00A7f-" + BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get()
                    + "% Radio Buy, +" + BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get()
                    + "% Gun Sell & daily \u00A7e/resupply\u00A77!"));
            m.append(TacticalUi.actionBar(
                    TacticalUi.runBtn("+ Donate Held", ChatFormatting.GREEN, "/relay donate", "Donate material held in main hand"),
                    TacticalUi.runBtn("\u21BB Refresh", ChatFormatting.GOLD, "/relay", "Refresh relay progress"),
                    TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI"),
                    TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View unified sitrep")
            ));
        }
        m.append(TacticalUi.footer());
        return m;
    }

    private static void appendTopContributorsComp(MutableComponent m, Map<String, Integer> map) {
        if (map.isEmpty()) return;
        List<Map.Entry<String, Integer>> top = map.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3).toList();
        StringBuilder sb = new StringBuilder("\u00A77Top Contributors: ");
        for (int i = 0; i < top.size(); i++) {
            if (i > 0) sb.append("\u00A78, ");
            sb.append("\u00A7f").append(top.get(i).getKey()).append("\u00A77 (").append(top.get(i).getValue()).append(")");
        }
        m.append(TacticalUi.line(sb.toString()));
    }

    private static void broadcastLaunch(MinecraftServer server, String line1, String line2) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(line1), false);
        server.getPlayerList().broadcastSystemMessage(Component.literal(line2), false);
        TacticalUi.broadcastTitle(server, line1, line2);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
        }
    }
}
