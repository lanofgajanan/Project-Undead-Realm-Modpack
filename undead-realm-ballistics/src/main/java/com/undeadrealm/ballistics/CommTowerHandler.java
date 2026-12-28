package com.undeadrealm.ballistics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Co-op Outpost Communication Towers (Option A — pure system, zero blocks):
 * - 1 tower per player (max 6 server-wide, 300m radius, >=400m apart).
 * - Fueled with refined fuel buckets (1 bucket = 24 real hours, max 7 buckets / 168h).
 * - Anyone can fuel, scan, and receive alerts inside a tower's zone.
 * - Only the owner (or OP) can remove a tower.
 * - Linked with Bio-Satellite for instant Calamity, Big Spore, Raid & Blood Moon alerts.
 */
public final class CommTowerHandler {
    private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z0-9 _-]{2,24}$");

    private static final long BIG_MOB_ALERT_TTL_MS = 10L * 60L * 1000L;
    private static final int MAX_RAID_IDS = 200;

    private static final Map<UUID, String> playerActiveTower = new ConcurrentHashMap<>();
    private static final Map<String, Long> lastClusterAlertMs = new ConcurrentHashMap<>();
    private static final Map<String, Long> alertedBigMobs = new ConcurrentHashMap<>();
    private static final Set<Integer> alertedRaidIds = ConcurrentHashMap.newKeySet();

    private static double distSqXZ(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static AABB towerScanBox(ServerLevel level, BlockPos tPos, int radius) {
        return new AABB(
                tPos.getX() - radius, level.getMinBuildHeight(), tPos.getZ() - radius,
                tPos.getX() + radius, level.getMaxBuildHeight(), tPos.getZ() + radius
        );
    }

    private static boolean markBigMobAlerted(String towerKey, UUID mobId, long nowMs) {
        String key = towerKey + ":" + mobId;
        Long prev = alertedBigMobs.get(key);
        if (prev != null && (nowMs - prev) < BIG_MOB_ALERT_TTL_MS) {
            return false;
        }
        alertedBigMobs.put(key, nowMs);
        return true;
    }

    // =========================================================================
    // Periodic Monitoring (every 10s, zero chunk loading)
    // =========================================================================
    @SubscribeEvent
    public void onServerTickPost(ServerTickEvent.Post event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMM_TOWERS.get()) return;
        MinecraftServer server = event.getServer();
        int ticks = server.getTickCount();
        if (ticks <= 0 || ticks % 200 != 0) return;
        if (server.getPlayerList().getPlayers().isEmpty()) return;

        long now = System.currentTimeMillis();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        int radius = BallisticsConfig.TOWER_RADIUS.get();
        double rSq = (double) radius * radius;
        boolean satOnline = BallisticsConfig.ENABLE_BIO_SATELLITE.get() && data.isSatelliteUnlocked();

        // 1. Update player active tower zone & actionbar transitions
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            String dim = sp.level().dimension().location().toString();
            CommunitySavedData.TowerData found = findNearestTowerCovering(data, dim, sp.blockPosition(), rSq);
            String newKey = found != null ? found.name.toLowerCase(Locale.ROOT) : "";
            String oldKey = playerActiveTower.getOrDefault(sp.getUUID(), "");

            if (!newKey.equals(oldKey)) {
                if (newKey.isEmpty()) {
                    playerActiveTower.remove(sp.getUUID());
                    sp.displayClientMessage(Component.literal("\u00A78[\uD83D\uDCE1 Relay] Left tower coverage zone."), true);
                } else {
                    playerActiveTower.put(sp.getUUID(), newKey);
                    if (found.isOnline(now)) {
                        String hrs = formatDurationShort(found.remainingMs(now));
                        String link = satOnline ? " \u00A7b| Bio-Sat Linked" : "";
                        sp.displayClientMessage(
                                Component.literal("\u00A7a\uD83D\uDCE1 Connected: \u00A7f" + found.name + link + " \u00A77(" + hrs + " fuel)"),
                                true
                        );
                    } else {
                        sp.displayClientMessage(
                                Component.literal("\u00A7c\uD83D\uDCE1 Relay \u00A7f" + found.name + " \u00A7cOFFLINE \u2014 run \u00A7f/tower fuel"),
                                true
                        );
                    }
                }
            }
        }

        // Prune expired TTL entries every minute
        boolean checkFuel = (ticks % 1200 == 0);
        if (checkFuel) {
            alertedBigMobs.entrySet().removeIf(en -> (now - en.getValue()) >= BIG_MOB_ALERT_TTL_MS);
            if (alertedRaidIds.size() > MAX_RAID_IDS) {
                alertedRaidIds.clear();
            }
        }
        long warnMs = BallisticsConfig.TOWER_LOW_FUEL_WARN_HOURS.get() * 3_600_000L;

        for (CommunitySavedData.TowerData tower : data.getTowers()) {
            long rem = tower.remainingMs(now);
            boolean online = rem > 0L;

            if (checkFuel) {
                if (!online && !tower.outOfFuelWarned) {
                    tower.outOfFuelWarned = true;
                    data.markTowerDirty();
                    notifyPlayersInTower(server, data, tower, rSq, false,
                            "\u00A7c\uD83D\uDCE1 [TOWER OFFLINE] \u00A7f" + tower.name + " \u00A7cran out of fuel! Hold refined fuel & run \u00A7e/tower fuel\u00A7c.");
                } else if (online && rem <= warnMs && !tower.lowFuelWarned) {
                    tower.lowFuelWarned = true;
                    data.markTowerDirty();
                    notifyPlayersInTower(server, data, tower, rSq, false,
                            "\u00A7e\uD83D\uDCE1 [LOW FUEL] \u00A7f" + tower.name + " \u00A7ehas \u00A7c" + formatDurationShort(rem) + "\u00A7e left! Top up with \u00A7f/tower fuel\u00A7e.");
                }
            }

            if (!online) continue;

            // Only scan loaded entities if at least one player is inside this tower's range
            if (server.getAverageTickTimeNanos()>45000000 || !anyPlayerInTower(server, tower, rSq)) continue;

            ServerLevel level = getLevelById(server, tower.dimension);
            if (level == null) continue;
            BlockPos tPos = new BlockPos(tower.x, tower.y, tower.z);
            AABB box = towerScanBox(level, tPos, radius);
            String tKey = tower.name.toLowerCase(Locale.ROOT);

            int clusterCount = 0;
            for (Entity e : level.getEntities(null, box)) {
                if (!(e instanceof LivingEntity living)) continue;
                if (!living.isAlive() || e.isRemoved()) continue;
                if (!BallisticsHandler.isSporeMob(e)) continue;
                if (distSqXZ(e.blockPosition(), tPos) > rSq) continue;

                clusterCount++;
                boolean isBig = BallisticsHandler.isRootCalamity(e)
                        || BioSatelliteHandler.isProto(e)
                        || BioSatelliteHandler.isMound(e)
                        || BioSatelliteHandler.isWomb(e)
                        || BioSatelliteHandler.isExperiment(e)
                        || BioSatelliteHandler.isHyper(e)
                        || BioSatelliteHandler.isOrganoid(e);

                if (isBig && markBigMobAlerted(tKey, e.getUUID(), now)) {
                    String tag = satOnline ? "\u00A7b\uD83D\uDEF0+\uD83D\uDCE1 [EARLY WARNING]" : "\u00A76\uD83D\uDCE1 [PERIMETER ALERT]";
                    String bearing = RadioBroadcastHandler.formatBearing(tPos, e.blockPosition());
                    String name = e.getType().getDescription().getString();
                    notifyPlayersInTower(server, data, tower, rSq, false,
                            tag + " \u00A7c" + name + " \u00A77detected inside \u00A7f" + tower.name + " \u00A78(" + bearing + ")");
                }
            }

            int minCluster = BallisticsConfig.TOWER_CLUSTER_ALERT_MIN.get();
            if (clusterCount >= minCluster) {
                long last = lastClusterAlertMs.getOrDefault(tKey, 0L);
                if ((now - last) >= 90_000L) {
                    lastClusterAlertMs.put(tKey, now);
                    notifyPlayersInTower(server, data, tower, rSq, true,
                            "\u00A7e\uD83D\uDCE1 [" + tower.name + "] \u00A77Perimeter sensor detects \u00A7f" + clusterCount
                                    + " \u00A77Spore hostiles in range. Run \u00A7f/tower scan\u00A77.");
                }
            }

            // Raid early warning when linked with Bio-Satellite (check center AND players in 300m dome)
            if (satOnline) {
                Raid raid = level.getRaidAt(tPos);
                if (raid == null) {
                    for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                        if (!tower.dimension.equals(sp.level().dimension().location().toString())) continue;
                        if (distSqXZ(sp.blockPosition(), tPos) > rSq) continue;
                        Raid pRaid = level.getRaidAt(sp.blockPosition());
                        if (pRaid != null && pRaid.isActive()) {
                            raid = pRaid;
                            break;
                        }
                    }
                }
                if (raid != null && raid.isActive() && alertedRaidIds.add(raid.getId())) {
                    notifyPlayersInTower(server, data, tower, rSq, false,
                            "\u00A7b\uD83D\uDEF0+\uD83D\uDCE1 [RAID WARNING] \u00A7cHostile Raid detected near \u00A7f" + tower.name
                                    + " \u00A77(Wave " + raid.getGroupsSpawned() + ")!");
                }
            }
        }
    }

    // =========================================================================
    // Instant Early Warning on Spawn (Tower + Bio-Satellite BOTH online!)
    // =========================================================================
    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMM_TOWERS.get()) return;
        if (!BallisticsConfig.ENABLE_BIO_SATELLITE.get()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity e = event.getEntity();
        if (!BallisticsHandler.isSporeMob(e)) return;

        boolean isMajor = BallisticsHandler.isRootCalamity(e)
                || BioSatelliteHandler.isProto(e)
                || BioSatelliteHandler.isMound(e)
                || BioSatelliteHandler.isWomb(e)
                || BioSatelliteHandler.isExperiment(e)
                || BioSatelliteHandler.isHyper(e)
                || BioSatelliteHandler.isOrganoid(e);
        if (!isMajor) return;

        MinecraftServer server = level.getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (!data.isSatelliteUnlocked()) return;

        long now = System.currentTimeMillis();
        String dim = level.dimension().location().toString();
        double rSq = Math.pow(BallisticsConfig.TOWER_RADIUS.get(), 2);

        for (CommunitySavedData.TowerData tower : data.getTowers()) {
            if (!tower.isOnline(now) || !dim.equals(tower.dimension)) continue;
            BlockPos tPos = new BlockPos(tower.x, tower.y, tower.z);
            if (distSqXZ(e.blockPosition(), tPos) > rSq) continue;
            if (server.getAverageTickTimeNanos()>45000000 || !anyPlayerInTower(server, tower, rSq)) continue;
            String tKey = tower.name.toLowerCase(Locale.ROOT);
            if (!markBigMobAlerted(tKey, e.getUUID(), now)) continue;

            String bearing = RadioBroadcastHandler.formatBearing(tPos, e.blockPosition());
            String name = e.getType().getDescription().getString();
            String prefix = BallisticsHandler.isRootCalamity(e)
                    ? "\u00A74\u00A7l\uD83D\uDEF0+\uD83D\uDCE1 [CALAMITY INBOUND]"
                    : "\u00A7b\uD83D\uDEF0+\uD83D\uDCE1 [EARLY WARNING]";
            notifyPlayersInTower(server, data, tower, rSq, false,
                    prefix + " \u00A7c" + name + " \u00A77entered \u00A7f" + tower.name + " \u00A78(" + bearing + ")!");
        }
    }

    static void alertBloodMoon(MinecraftServer server, int raidNight) {
        if (!BallisticsConfig.ENABLE_COMM_TOWERS.get() || !BallisticsConfig.ENABLE_BIO_SATELLITE.get()) return;
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (!data.isSatelliteUnlocked()) return;
        long now = System.currentTimeMillis();
        double rSq = Math.pow(BallisticsConfig.TOWER_RADIUS.get(), 2);
        for (CommunitySavedData.TowerData tower : data.getTowers()) {
            if (!tower.isOnline(now)) continue;
            notifyPlayersInTower(server, data, tower, rSq, false,
                    "\u00A74\uD83D\uDEF0+\uD83D\uDCE1 [TOWER ALERT] \u00A7f" + tower.name
                            + " \u00A77detected Blood Moon Night " + raidNight + " siege signatures inbound!");
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        playerActiveTower.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        playerActiveTower.clear();
        lastClusterAlertMs.clear();
        alertedBigMobs.clear();
        alertedRaidIds.clear();
    }

    // =========================================================================
    // Commands
    // =========================================================================
    public static int setupTower(ServerPlayer player, String rawName) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMM_TOWERS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Communication Towers are disabled."), false);
            return 0;
        }
        String name = rawName == null ? "" : rawName.trim();
        if (!NAME_PATTERN.matcher(name).matches()) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Name must be 2\u201324 letters/numbers/spaces/dashes."), false);
            return 0;
        }

        MinecraftServer server = player.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        if (data.getTowerByName(name) != null) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] A tower named '\u00A7f" + name + "\u00A7c' already exists."), false);
            return 0;
        }

        String uuid = player.getUUID().toString();
        int maxPerPlayer = BallisticsConfig.TOWER_MAX_PER_PLAYER.get();
        if (data.countTowersByOwner(uuid) >= maxPerPlayer) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] You already own the max (" + maxPerPlayer + ") tower(s). Remove yours first with \u00A7f/tower remove <name>\u00A7c."), false);
            return 0;
        }
        int maxServer = BallisticsConfig.TOWER_MAX_SERVER.get();
        if (data.getTowers().size() >= maxServer) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Server tower limit reached (" + maxServer + "/" + maxServer + ")."), false);
            return 0;
        }

        String dim = player.level().dimension().location().toString();
        BlockPos pos = player.blockPosition().relative(player.getDirection(),2);
        var level=player.serverLevel();
        if (!level.isLoaded(pos) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
            || !level.mayInteract(player,pos) || !player.mayBuild() || !level.isEmptyBlock(pos)
            || !level.isUnobstructed(ModBlocks.TOWER.get().defaultBlockState(),pos,net.minecraft.world.phys.shapes.CollisionContext.empty())
            || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)) {
            player.displayClientMessage(Component.literal("Clear a solid spot two blocks ahead for the tower."),false);
            return 0;
        }
        int minSpacing = BallisticsConfig.TOWER_MIN_SPACING.get();
        double minSq = (double) minSpacing * minSpacing;
        for (CommunitySavedData.TowerData existing : data.getTowers()) {
            if (dim.equals(existing.dimension) && distSqXZ(pos, new BlockPos(existing.x, existing.y, existing.z)) < minSq) {
                player.displayClientMessage(
                        Component.literal("\u00A7c[Tower] Too close to '\u00A7f" + existing.name + "\u00A7c'. Towers must be at least " + minSpacing + "m apart."),
                        false
                );
                return 0;
            }
        }

        int cost = BallisticsConfig.TOWER_SETUP_CASH_COST.get();
        if (cost > 0 && !tryDeductCash(player, cost)) {
            int stacks = (cost + 8) / 9;
            player.displayClientMessage(
                    Component.literal("\u00A7c[Tower] Need \u00A7f" + cost + " Realm Credits \u00A7c(~" + stacks + " Credit Bundles) in your inventory to deploy a tower."),
                    false
            );
            return 0;
        }

        if (!level.setBlockAndUpdate(pos,ModBlocks.TOWER.get().defaultBlockState())) {
            if(cost>0) SupplyRadioMerchant.payoutCash(player,cost);
            player.displayClientMessage(Component.literal("Tower placement failed. Credits returned."),false);
            return 0;
        }
        Markers.ring(level,pos.above(),1.5);
        long starterMs = BallisticsConfig.TOWER_STARTER_FUEL_HOURS.get() * 3_600_000L;
        long fuelUntil = System.currentTimeMillis() + starterMs;
        CommunitySavedData.TowerData td = new CommunitySavedData.TowerData(
                name, uuid, player.getGameProfile().getName(), dim, pos.getX(), pos.getY(), pos.getZ(), fuelUntil
        );
        data.addTower(td);
        player.inventoryMenu.broadcastChanges();

        player.serverLevel().playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9f, 1.2f);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A7a\uD83D\uDCE1 [COMM TOWER DEPLOYED] \u00A7f" + player.getGameProfile().getName()
                        + " \u00A77brought relay \u00A7e" + name + " \u00A77online! (Radius: "
                        + BallisticsConfig.TOWER_RADIUS.get() + "m, Starter fuel: "
                        + BallisticsConfig.TOWER_STARTER_FUEL_HOURS.get() + "h)"),
                false
        );
        return 1;
    }

    public static int refuelTower(ServerPlayer player, String optionalName) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMM_TOWERS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Communication Towers are disabled."), false);
            return 0;
        }
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.TowerData tower = resolveTower(data, player, optionalName);
        if (tower == null) {
            player.displayClientMessage(Component.literal("\u00A7e[Tower] Stand inside a tower's range or specify \u00A7f/tower fuel <name>\u00A7e."), false);
            return 0;
        }

        ItemStack held = player.getMainHandItem();
        if (!BioSatelliteHandler.isRefinedFuelBucket(held)) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Hold a refined fuel bucket (Diesel, Gasoline, Biodiesel, or Kerosene) in your main hand."), false);
            return 0;
        }

        long now = System.currentTimeMillis();
        long perBucketMs = BallisticsConfig.TOWER_FUEL_HOURS_PER_BUCKET.get() * 3_600_000L;
        long maxMs = BallisticsConfig.TOWER_MAX_FUEL_BUCKETS.get() * perBucketMs;
        long currentRem = tower.remainingMs(now);
        long freeSpaceMs = maxMs - currentRem;
        if (freeSpaceMs < (perBucketMs / 4L)) {
            player.displayClientMessage(
                    Component.literal("\u00A7e[Tower] \u00A7f" + tower.name + "\u00A7e fuel tank is nearly full ("
                            + formatDurationShort(currentRem) + " / " + formatDurationShort(maxMs)
                            + ") \u2014 wait until at least " + formatDurationShort(perBucketMs / 4L)
                            + " is used so you don't waste a bucket!"),
                    false
            );
            return 0;
        }

        int maxBucketsNeeded = Math.max(1, (int) (freeSpaceMs / perBucketMs));
        int consume = Math.min(held.getCount(), maxBucketsNeeded);
        held.shrink(consume);
        CommunityGoalHandler.giveOrDrop(player, new ItemStack(Items.BUCKET, consume));
        player.inventoryMenu.broadcastChanges();

        long base = Math.max(now, tower.fuelUntilMs);
        tower.fuelUntilMs = Math.min(now + maxMs, base + consume * perBucketMs);
        tower.lowFuelWarned = false;
        tower.outOfFuelWarned = false;
        data.markTowerDirty();

        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.9f, 1.0f);
        player.serverLevel().getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A7a\uD83D\uDCE1 [Tower Fuel] \u00A7f" + player.getGameProfile().getName()
                        + " \u00A77refueled \u00A7e" + tower.name + " \u00A77(+" + consume + " bucket(s) \u2192 \u00A7a"
                        + formatDurationShort(tower.remainingMs(now)) + "\u00A77 left)."),
                false
        );
        return consume;
    }

    public static int scanTower(ServerPlayer player, String optionalName) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMM_TOWERS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Communication Towers are disabled."), false);
            return 0;
        }
        MinecraftServer server = player.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        CommunitySavedData.TowerData tower = resolveTower(data, player, optionalName);
        if (tower == null) {
            player.displayClientMessage(Component.literal("\u00A7e[Tower] Stand inside a tower's range or run \u00A7f/tower scan <name>\u00A7e."), false);
            return 0;
        }
        long now = System.currentTimeMillis();
        if (!tower.isOnline(now)) {
            player.displayClientMessage(Component.literal("\u00A7c\uD83D\uDCE1 [" + tower.name + "] OFFLINE \u2014 Out of fuel! Run \u00A7f/tower fuel " + tower.name), false);
            return 0;
        }

        ServerLevel level = getLevelById(server, tower.dimension);
        if (level == null) return 0;

        int radius = BallisticsConfig.TOWER_RADIUS.get();
        double rSq = (double) radius * radius;
        BlockPos tPos = new BlockPos(tower.x, tower.y, tower.z);
        AABB box = towerScanBox(level, tPos, radius);

        int reg = 0, evo = 0, hyp = 0, exp = 0, org = 0, cal = 0;
        double nearestBigSq = Double.MAX_VALUE;
        String nearestBigDesc = null;

        for (Entity e : level.getEntities(null, box)) {
            if (!(e instanceof LivingEntity living)) continue;
            if (!living.isAlive() || e.isRemoved()) continue;
            if (!BallisticsHandler.isSporeMob(e)) continue;
            double dSq = distSqXZ(e.blockPosition(), tPos);
            if (dSq > rSq) continue;

            boolean isBig = false;
            if (BallisticsHandler.isRootCalamity(e)) { cal++; isBig = true; }
            else if (BioSatelliteHandler.isProto(e) || BioSatelliteHandler.isMound(e) || BioSatelliteHandler.isWomb(e) || BioSatelliteHandler.isOrganoid(e)) { org++; isBig = true; }
            else if (BioSatelliteHandler.isExperiment(e)) { exp++; isBig = true; }
            else if (BioSatelliteHandler.isHyper(e)) { hyp++; isBig = true; }
            else if (BioSatelliteHandler.isEvolved(e)) { evo++; }
            else { reg++; }

            if (isBig && dSq < nearestBigSq) {
                nearestBigSq = dSq;
                nearestBigDesc = e.getType().getDescription().getString() + " (" + RadioBroadcastHandler.formatBearing(tPos, e.blockPosition()) + ")";
            }
        }

        int total = reg + evo + hyp + exp + org + cal;
        boolean satOnline = BallisticsConfig.ENABLE_BIO_SATELLITE.get() && data.isSatelliteUnlocked();
        long maxMs = BallisticsConfig.TOWER_MAX_FUEL_BUCKETS.get()
                * BallisticsConfig.TOWER_FUEL_HOURS_PER_BUCKET.get() * 3_600_000L;

        MutableComponent m = TacticalUi.header("\u00A7a", "\uD83D\uDCE1", "TOWER SCAN: " + tower.name, "\u00A77" + radius + "m radius");
        m.append(TacticalUi.line("\u00A77Fuel: " + TacticalUi.fuelBar(tower.remainingMs(now), maxMs)
                + " \u00A78| \u00A77Bio-Sat: " + (satOnline ? "\u00A7b\u2714 LINKED" : "\u00A78Offline")));
        m.append(TacticalUi.line("\u00A77Infected in Area: \u00A7f" + total
                + " \u00A78[Reg:" + reg + " Evo:" + evo + " Hyp:" + hyp
                + " Exp:" + exp + " Org:" + org + " Cal:" + cal + "]"));
        if (nearestBigDesc != null) {
            m.append(TacticalUi.line("\u00A7cNearest Major Threat: \u00A7f" + nearestBigDesc));
        }
        m.append(TacticalUi.actionBar(
                TacticalUi.runBtn("\u21BB Rescan", ChatFormatting.GREEN, "/tower scan " + tower.name, "Rescan this tower's 300m area"),
                TacticalUi.runBtn("\u26FD Refuel", ChatFormatting.GOLD, "/tower fuel " + tower.name, "Refuel using held fuel bucket"),
                TacticalUi.runBtn("\uD83D\uDCE1 All Towers", ChatFormatting.AQUA, "/tower list", "List all communication towers"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI")
        ));
        m.append(TacticalUi.footer());
        player.displayClientMessage(m, false);
        return 1;
    }

    public static Component buildTowerListPanel(MinecraftServer server, ServerPlayer playerOrNull) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        long now = System.currentTimeMillis();
        long maxMs = BallisticsConfig.TOWER_MAX_FUEL_BUCKETS.get()
                * BallisticsConfig.TOWER_FUEL_HOURS_PER_BUCKET.get() * 3_600_000L;
        int online = data.countOnlineTowers(now);
        boolean muted = false;
        if (playerOrNull != null) {
            muted = data.getOrCreateRecord(playerOrNull.getUUID().toString(), playerOrNull.getGameProfile().getName()).towerMuted;
        }

        MutableComponent m = TacticalUi.header("\u00A7a", "\uD83D\uDCE1", "COMMUNICATION TOWERS",
                "\u00A7f" + online + "/" + data.getTowers().size() + " ONLINE");
        if (data.getTowers().isEmpty()) {
            m.append(TacticalUi.line("\u00A77No towers deployed yet. Deploy one for \u00A7a"
                    + BallisticsConfig.TOWER_SETUP_CASH_COST.get() + " RC\u00A77 (includes 24h fuel)."));
        } else {
            for (CommunitySavedData.TowerData t : data.getTowers()) {
                long rem = t.remainingMs(now);
                boolean isUp = rem > 0L;
                String dot = isUp ? "\u00A7a\u25CF " : "\u00A7c\u25CF ";
                String dimTag = "";
                if (t.dimension != null && !"minecraft:overworld".equals(t.dimension)) {
                    int colon = t.dimension.indexOf(':');
                    dimTag = " (" + (colon >= 0 ? t.dimension.substring(colon + 1) : t.dimension) + ")";
                }
                MutableComponent row = Component.literal(dot + "\u00A7f" + t.name
                        + " \u00A78[" + t.ownerName + "] " + TacticalUi.fuelBar(rem, maxMs)
                        + " \u00A78@ " + t.x + "," + t.z + dimTag + " ")
                        .append(TacticalUi.runBtn("Scan", ChatFormatting.AQUA, "/tower scan " + t.name, "Scan " + t.name))
                        .append(Component.literal(" "))
                        .append(TacticalUi.runBtn("Fuel", ChatFormatting.GOLD, "/tower fuel " + t.name, "Refuel " + t.name + " with held bucket"));
                m.append(TacticalUi.rawLine(row));
            }
        }
        m.append(TacticalUi.actionBar(
                TacticalUi.suggestBtn("+ Setup Tower", ChatFormatting.GREEN, "/tower setup ", "Type a tower name to deploy here"),
                TacticalUi.runBtn(muted ? "\uD83D\uDD07 Unmute" : "\uD83D\uDD0A Mute", ChatFormatting.GRAY, "/tower mute", "Toggle minor cluster alerts"),
                TacticalUi.runBtn("\uD83D\uDEF0 Bio-Sat", ChatFormatting.AQUA, "/bio-satellite", "Open Bio-Satellite telemetry"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    public static String listTowers(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        long now = System.currentTimeMillis();
        if (data.getTowers().isEmpty()) {
            return "\u00A77\uD83D\uDCE1 [Comm Towers] None deployed yet. Use \u00A7f/tower setup <Name>\u00A77 ("
                    + BallisticsConfig.TOWER_SETUP_CASH_COST.get() + " RC).";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("\u00A7a\u00A7l\uD83D\uDCE1 [COMM TOWERS] \u00A77(")
                .append(data.countOnlineTowers(now)).append("/").append(data.getTowers().size()).append(" online)");
        for (CommunitySavedData.TowerData t : data.getTowers()) {
            String status = t.isOnline(now)
                    ? "\u00A7aONLINE \u00A77(" + formatDurationShort(t.remainingMs(now)) + ")"
                    : "\u00A7cOFFLINE (0h)";
            String dimTag = "";
            if (t.dimension != null && !"minecraft:overworld".equals(t.dimension)) {
                int colon = t.dimension.indexOf(':');
                String shortDim = colon >= 0 ? t.dimension.substring(colon + 1) : t.dimension;
                dimTag = " (" + shortDim + ")";
            }
            sb.append("\n\u00A77  \u2022 \u00A7f").append(t.name)
                    .append(" \u00A78[").append(t.ownerName).append("] ")
                    .append(status).append(" \u00A78@ ").append(t.x).append(", ").append(t.z).append(dimTag);
        }
        return sb.toString();
    }

    public static int removeTower(ServerPlayer player, String name) {
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.TowerData tower = data.getTowerByName(name);
        if (tower == null) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] No tower named '\u00A7f" + name + "\u00A7c'."), false);
            return 0;
        }
        boolean isOwner = player.getUUID().toString().equals(tower.ownerUuid);
        boolean isOp = player.hasPermissions(2);
        if (!isOwner && !isOp) {
            player.displayClientMessage(Component.literal("\u00A7c[Tower] Only the owner (\u00A7f" + tower.ownerName + "\u00A7c) or an OP can remove this tower."), false);
            return 0;
        }
        data.removeTower(tower.name);
        Markers.remove(player.server,tower);
        playerActiveTower.entrySet().removeIf(e -> e.getValue().equalsIgnoreCase(tower.name));
        int refund = isOwner ? BallisticsConfig.TOWER_SETUP_CASH_COST.get() / 2 : 0;
        if (refund > 0) {
            SupplyRadioMerchant.payoutCash(player, refund);
        }
        player.displayClientMessage(
                Component.literal("\u00A7e\uD83D\uDCE1 [Tower] Decommissioned \u00A7f" + tower.name + "\u00A7e."
                        + (refund > 0 ? " Refunded \u00A7a" + refund + " RC\u00A7e." : "")),
                false
        );
        return 1;
    }

    public static int toggleMute(ServerPlayer player) {
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), player.getGameProfile().getName());
        rec.towerMuted = !rec.towerMuted;
        data.markRecordsDirty();
        player.displayClientMessage(
                Component.literal("\u00A7e\uD83D\uDCE1 [Tower Alerts] Minor cluster alerts "
                        + (rec.towerMuted ? "\u00A7cMUTED \u00A77(Major/Calamity/Raid alerts stay ON)." : "\u00A7aUNMUTED\u00A77.")),
                false
        );
        return 1;
    }

    // =========================================================================
    // Helpers
    // =========================================================================
    static boolean isPlayerInOnlineTower(ServerPlayer player, CommunitySavedData data, long nowMs) {
        double rSq = Math.pow(BallisticsConfig.TOWER_RADIUS.get(), 2);
        String dim = player.level().dimension().location().toString();
        CommunitySavedData.TowerData t = findNearestTowerCovering(data, dim, player.blockPosition(), rSq);
        return t != null && t.isOnline(nowMs);
    }

    private static CommunitySavedData.TowerData resolveTower(CommunitySavedData data, ServerPlayer player, String optionalName) {
        if (optionalName != null && !optionalName.isBlank()) {
            return data.getTowerByName(optionalName);
        }
        double rSq = Math.pow(BallisticsConfig.TOWER_RADIUS.get(), 2);
        String dim = player.level().dimension().location().toString();
        return findNearestTowerCovering(data, dim, player.blockPosition(), rSq);
    }

    public static boolean adminRemoveTower(MinecraftServer server, String name) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        CommunitySavedData.TowerData removed = data.removeTower(name);
        if (removed == null) return false;
        Markers.remove(server,removed);
        playerActiveTower.entrySet().removeIf(e -> e.getValue().equalsIgnoreCase(removed.name));
        return true;
    }

    public static boolean adminRefuelTower(MinecraftServer server, String name) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        CommunitySavedData.TowerData tower = data.getTowerByName(name);
        if (tower == null) return false;
        long now = System.currentTimeMillis();
        long maxMs = BallisticsConfig.TOWER_MAX_FUEL_BUCKETS.get()
                * BallisticsConfig.TOWER_FUEL_HOURS_PER_BUCKET.get() * 3_600_000L;
        tower.fuelUntilMs = now + maxMs;
        tower.lowFuelWarned = false;
        tower.outOfFuelWarned = false;
        data.markTowerDirty();
        return true;
    }

    private static CommunitySavedData.TowerData findNearestTowerCovering(CommunitySavedData data, String dim, BlockPos pos, double rSq) {
        CommunitySavedData.TowerData best = null;
        double bestDist = Double.MAX_VALUE;
        for (CommunitySavedData.TowerData t : data.getTowers()) {
            if (!dim.equals(t.dimension)) continue;
            double d = distSqXZ(pos, new BlockPos(t.x, t.y, t.z));
            if (d <= rSq && d < bestDist) {
                bestDist = d;
                best = t;
            }
        }
        return best;
    }

    private static boolean anyPlayerInTower(MinecraftServer server, CommunitySavedData.TowerData tower, double rSq) {
        BlockPos tPos = new BlockPos(tower.x, tower.y, tower.z);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (tower.dimension.equals(sp.level().dimension().location().toString())
                    && distSqXZ(sp.blockPosition(), tPos) <= rSq) {
                return true;
            }
        }
        return false;
    }

    private static void notifyPlayersInTower(MinecraftServer server, CommunitySavedData data,
                                             CommunitySavedData.TowerData tower, double rSq,
                                             boolean respectMute, String msg) {
        BlockPos tPos = new BlockPos(tower.x, tower.y, tower.z);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!tower.dimension.equals(sp.level().dimension().location().toString())) continue;
            if (distSqXZ(sp.blockPosition(), tPos) > rSq) {
                if (!BallisticsConfig.COMPANIES.get()) continue;
                var company=CommandData.get(server).member(sp.getUUID());
                if (!Fleet.ownsTower(company,tower) ||
                    (respectMute && !Fleet.signal(sp.serverLevel(),sp.blockPosition(),company))) continue;
            }
            if (respectMute) {
                CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(sp.getUUID().toString(), sp.getGameProfile().getName());
                if (rec.towerMuted) continue;
            }
            sp.displayClientMessage(Component.literal(msg), false);
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.7f, respectMute ? 1.0f : 1.5f);
        }
    }

    private static ServerLevel getLevelById(MinecraftServer server, String dimId) {
        try {
            ResourceLocation rl = ResourceLocation.parse(dimId);
            for (ServerLevel lvl : server.getAllLevels()) {
                if (lvl.dimension().location().equals(rl)) return lvl;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    static int countCash(ServerPlayer player) {
        int available = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() == ModItems.CASH.get()) available += s.getCount();
            else if (s.getItem() == ModItems.CASH_BUNDLE.get()) available += s.getCount() * 9;
        }
        return available;
    }

    static boolean tryDeductCash(ServerPlayer player, int needed) {
        if (countCash(player) < needed) return false;
        var inv = player.getInventory();

        int remaining = needed;
        // First consume singles
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() == ModItems.CASH.get()) {
                int take = Math.min(s.getCount(), remaining);
                s.shrink(take);
                remaining -= take;
            }
        }
        // Then consume bundles (giving change if needed)
        int change = 0;
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() == ModItems.CASH_BUNDLE.get()) {
                int bundlesNeeded = (remaining + 8) / 9;
                int take = Math.min(s.getCount(), bundlesNeeded);
                s.shrink(take);
                int value = take * 9;
                if (value >= remaining) {
                    change += (value - remaining);
                    remaining = 0;
                } else {
                    remaining -= value;
                }
            }
        }
        if (change > 0) {
            SupplyRadioMerchant.payoutCash(player, change);
        }
        return true;
    }

    static String formatDurationShort(long ms) {
        long totalMin = Math.max(0L, ms / 60_000L);
        long h = totalMin / 60L;
        long m = totalMin % 60L;
        if (h >= 24) {
            long d = h / 24L;
            long rh = h % 24L;
            return d + "d " + rh + "h";
        }
        return h + "h " + m + "m";
    }
}
