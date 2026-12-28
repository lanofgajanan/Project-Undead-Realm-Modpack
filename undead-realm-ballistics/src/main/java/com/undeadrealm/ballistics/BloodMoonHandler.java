package com.undeadrealm.ballistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Native Saturday Blood Moon Siege handler with timezone support (default Asia/Kolkata IST),
 * persistent SavedData, surface heightmap spawning (no cave suffocation!), scheduled wave 2,
 * and anti-cheese Dawn Siege Rewards (enrolled at Wave 1, survive + >= minKills required).
 */
public final class BloodMoonHandler {
    private static final Random RNG = new Random();

    private static final List<String> NIGHT1_MOBS = List.of(
            "spore:inf_human", "spore:howler", "spore:knight",
            "spore:brute", "spore:slasher", "spore:braiomil",
            "spore:jagd", "spore:inf_pillager"
    );
    private static final List<String> NIGHT2_MOBS = List.of(
            "spore:griefer", "spore:howler", "spore:mephitic",
            "spore:knight", "spore:brute", "spore:slasher",
            "spore:volatile", "spore:leaper", "spore:spitter",
            "spore:stalker", "spore:bloater", "spore:scavenger"
    );

    private record PendingWave(int triggerTick, int raidNight, List<UUID> playerIds) {}

    private static final class SiegeEntry {
        final String playerName;
        int kills = 0;
        boolean survived = true;

        SiegeEntry(String playerName) {
            this.playerName = playerName;
        }
    }

    private static final class ActiveSiege {
        final int raidNight;
        final int endTick;
        final Map<UUID, SiegeEntry> participants = new HashMap<>();

        ActiveSiege(int raidNight, int endTick) {
            this.raidNight = raidNight;
            this.endTick = endTick;
        }
    }

    private static final List<PendingWave> pendingWaves = new ArrayList<>();
    private static ActiveSiege activeSiege = null;

    @SubscribeEvent
    public void onServerTickPost(ServerTickEvent.Post event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_BLOODMOON.get()) return;

        MinecraftServer server = event.getServer();
        int ticks = server.getTickCount();

        // Process any scheduled second waves
        if (!pendingWaves.isEmpty()) {
            Iterator<PendingWave> it = pendingWaves.iterator();
            while (it.hasNext()) {
                PendingWave w = it.next();
                if (ticks >= w.triggerTick()) {
                    it.remove();
                    spawnSecondWave(server, w.raidNight(), w.playerIds());
                }
            }
        }

        // Conclude active siege for anti-cheese Dawn Rewards
        if (activeSiege != null && ticks >= activeSiege.endTick) {
            concludeSiege(server);
        }

        // Reset raid streak outside Saturday window every 5 minutes
        if (ticks % 6000 == 0) {
            ZonedDateTime now = getLocalNow();
            if (!isInWindow(now)) {
                ServerLevel overworld = server.overworld();
                BloodMoonSavedData data = BloodMoonSavedData.get(overworld);
                if (data.getRaidNight() > 0) {
                    data.setRaidNight(0);
                }
            }
        }

        // Check night start every 100 ticks
        if (ticks % 100 != 0) return;

        ServerLevel overworld = server.overworld();
        long dayLen = BallisticsConfig.BLOODMOON_DAY_LENGTH_TICKS.get();
        long nightStart = BallisticsConfig.BLOODMOON_NIGHT_START_TICK.get();
        long dayTime = Math.floorMod(overworld.getDayTime(), dayLen);
        if (dayTime < nightStart || dayTime >= 22000) return;

        long currentDay = overworld.getDayTime() / dayLen;
        BloodMoonSavedData data = BloodMoonSavedData.get(overworld);
        if (currentDay <= data.getLastRaidDay()) return;

        if (!isInWindow(getLocalNow())) return;

        data.setLastRaidDay(currentDay);
        triggerNight(server, data);
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (activeSiege == null) return;
        Entity victim = event.getEntity();

        if (victim instanceof ServerPlayer fallen) {
            SiegeEntry entry = activeSiege.participants.get(fallen.getUUID());
            if (entry != null && entry.survived) {
                entry.survived = false;
                fallen.displayClientMessage(
                        Component.literal("\u00A7c[Blood Moon] You fell during the siege \u2014 Dawn Survivor Bonus forfeited."),
                        false
                );
            }
            return;
        }

        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof ServerPlayer killer && (victim instanceof Enemy || BallisticsHandler.isSporeMob(victim))) {
            SiegeEntry entry = activeSiege.participants.get(killer.getUUID());
            if (entry != null && entry.survived) {
                entry.kills++;
                int minKills = BallisticsConfig.BLOODMOON_MIN_KILLS.get();
                if (entry.kills <= minKills) {
                    String suffix = entry.kills == minKills ? " \u00A7a(Qualified! Survive to Dawn!)" : "";
                    killer.displayClientMessage(
                            Component.literal("\u00A7c\u2620 Blood Moon Kills: \u00A7f" + entry.kills + "/" + minKills + suffix),
                            true
                    );
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        pendingWaves.clear();
        activeSiege = null;
    }

    public static int triggerManual(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        BloodMoonSavedData data = BloodMoonSavedData.get(overworld);
        return triggerNight(server, data);
    }

    public static boolean finishActiveSiege(MinecraftServer server) {
        if (activeSiege == null) return false;
        concludeSiege(server);
        return true;
    }

    private static int triggerNight(MinecraftServer server, BloodMoonSavedData data) {
        int raidNight = data.getRaidNight() + 1;
        data.setRaidNight(raidNight);

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return raidNight;

        if (activeSiege != null) {
            concludeSiege(server);
        }

        List<ServerPlayer> overworldPlayers = new ArrayList<>();
        for (ServerPlayer player : players) {
            if (player.isSpectator()) continue;
            if (player.level().dimension() == Level.OVERWORLD) {
                overworldPlayers.add(player);
            } else {
                player.displayClientMessage(
                        Component.literal("\u00A7c[Blood Moon] A Blood Moon Siege has begun in the Overworld!"),
                        false
                );
            }
        }
        if (overworldPlayers.isEmpty()) return raidNight;

        int durationTicks = BallisticsConfig.BLOODMOON_SIEGE_DURATION_SECONDS.get() * 20;
        int minKills = BallisticsConfig.BLOODMOON_MIN_KILLS.get();
        activeSiege = new ActiveSiege(raidNight, server.getTickCount() + durationTicks);
        for (ServerPlayer player : overworldPlayers) {
            activeSiege.participants.put(player.getUUID(), new SiegeEntry(player.getGameProfile().getName()));
        }

        if (raidNight <= 2) {
            List<String> pool = raidNight == 1 ? NIGHT1_MOBS : NIGHT2_MOBS;
            int count = raidNight == 1 ? BallisticsConfig.BLOODMOON_NIGHT1_WAVE1.get() : BallisticsConfig.BLOODMOON_NIGHT2_WAVE1.get();
            broadcast(server, "\u00A74\u00A7l[THE UNDEAD REALM] \u2620 BLOOD MOON \u2014 Spore Raid Night " + raidNight + "! The infected are coming!");

            List<UUID> uuids = new ArrayList<>();
            for (ServerPlayer player : overworldPlayers) {
                uuids.add(player.getUUID());
                spawnWaveAround(player.serverLevel(), player, pool, count, 30, 45);
            }
            pendingWaves.add(new PendingWave(server.getTickCount() + 1200, raidNight, uuids));
        } else {
            broadcast(server, "\u00A74\u00A7l[THE UNDEAD REALM] \u2620 BLOOD MOON \u2014 Pillager Raid incoming! Defend your base!");
            for (ServerPlayer player : overworldPlayers) {
                player.addEffect(new MobEffectInstance(MobEffects.RAID_OMEN, 2400, 2));
            }
            if (raidNight >= 4) {
                data.setRaidNight(0);
            }
        }

        if (BallisticsConfig.BLOODMOON_ENABLE_REWARDS.get()) {
            broadcast(server, "\u00A7e[Blood Moon] Survive & score \u00A7f\u2265" + minKills + " kills \u00A7efor Dawn Siege Rewards!");
        }
        CommTowerHandler.alertBloodMoon(server, raidNight);
        return raidNight;
    }

    private static void concludeSiege(MinecraftServer server) {
        ActiveSiege siege = activeSiege;
        activeSiege = null;
        if (siege == null || !BallisticsConfig.BLOODMOON_ENABLE_REWARDS.get()) return;

        int minKills = BallisticsConfig.BLOODMOON_MIN_KILLS.get();
        CommunitySavedData community = CommunitySavedData.get(server.overworld());
        List<String> summaryParts = new ArrayList<>();

        for (Map.Entry<UUID, SiegeEntry> e : siege.participants.entrySet()) {
            SiegeEntry entry = e.getValue();
            if (!entry.survived || entry.kills < minKills) continue;

            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) continue;

            int stacks;
            String lootSummary;
            if (siege.raidNight <= 1) {
                stacks = 3;
                CommunityGoalHandler.giveOrDrop(player, new ItemStack(ModItems.CASH_BUNDLE.get(), stacks));
                String attId = CommunityGoalHandler.MID_ATTACHMENTS.get(RNG.nextInt(CommunityGoalHandler.MID_ATTACHMENTS.size()));
                CommunityGoalHandler.giveOrDrop(player, TieredLootModifier.createAttachment(attId));
                ItemStack meds = CommunityGoalHandler.getOptionalItem("superbwarfare:medical_kit", 2);
                CommunityGoalHandler.giveOrDrop(player, meds);
                lootSummary = "3 Credit Bundles + Attachment + 2 Medkits";
            } else if (siege.raidNight == 2) {
                stacks = 5;
                CommunityGoalHandler.giveOrDrop(player, new ItemStack(ModItems.CASH_BUNDLE.get(), stacks));
                String attId = CommunityGoalHandler.HIGH_ATTACHMENTS.get(RNG.nextInt(CommunityGoalHandler.HIGH_ATTACHMENTS.size()));
                CommunityGoalHandler.giveOrDrop(player, TieredLootModifier.createAttachment(attId));
                lootSummary = "5 Credit Bundles + Rare Attachment";
            } else {
                stacks = 4;
                CommunityGoalHandler.giveOrDrop(player, new ItemStack(ModItems.CASH_BUNDLE.get(), stacks));
                String attId = CommunityGoalHandler.HIGH_ATTACHMENTS.get(RNG.nextInt(CommunityGoalHandler.HIGH_ATTACHMENTS.size()));
                CommunityGoalHandler.giveOrDrop(player, TieredLootModifier.createAttachment(attId));
                lootSummary = "4 Credit Bundles + Rare Attachment";
            }

            community.recordBloodMoonSurvived(entry.playerName);
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.3f);
            player.displayClientMessage(
                    Component.literal("\u00A7a\u2605 [BLOOD MOON SURVIVED] Awarded \u00A7f" + lootSummary + "\u00A7a (" + entry.kills + " kills)!"),
                    false
            );
            summaryParts.add(entry.playerName + " (" + entry.kills + " kills)");
        }

        if (summaryParts.isEmpty()) {
            broadcast(server, "\u00A76[THE UNDEAD REALM] Dawn breaks. No survivors qualified for the Blood Moon payout (need alive + \u2265" + minKills + " kills).");
        } else {
            broadcast(server, "\u00A7a\u00A7l[BLOOD MOON SURVIVED] \u00A7fNight " + siege.raidNight + " survivors: \u00A7e" + String.join(", ", summaryParts));
        }
    }

    private static void spawnSecondWave(MinecraftServer server, int raidNight, List<UUID> playerIds) {
        List<String> pool = raidNight == 1 ? NIGHT1_MOBS : NIGHT2_MOBS;
        int count = raidNight == 1 ? BallisticsConfig.BLOODMOON_NIGHT1_WAVE2.get() : BallisticsConfig.BLOODMOON_NIGHT2_WAVE2.get();
        broadcast(server, "\u00A7c[THE UNDEAD REALM] \u2620 Second wave incoming!");
        for (UUID id : playerIds) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && player.isAlive() && !player.isSpectator() && player.level().dimension() == Level.OVERWORLD) {
                spawnWaveAround(player.serverLevel(), player, pool, count, 25, 40);
            }
        }
    }

    private static void spawnWaveAround(ServerLevel level, ServerPlayer player, List<String> mobIds, int count, int minDist, int maxDist) {
        int px = player.getBlockX();
        int pz = player.getBlockZ();
        for (int i = 0; i < count; i++) {
            String mobId = mobIds.get(level.random.nextInt(mobIds.size()));
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(mobId));
            if (type == null || type == EntityType.PIG) continue;

            double angle = level.random.nextDouble() * Math.PI * 2.0;
            int dist = minDist + level.random.nextInt(Math.max(1, maxDist - minDist + 1));
            int sx = px + (int) Math.round(Math.cos(angle) * dist);
            int sz = pz + (int) Math.round(Math.sin(angle) * dist);
            // Spawn safely on surface heightmap (prevents underground suffocation / sky drops).
            int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            if (sy <= level.getMinBuildHeight()) sy = player.getBlockY();

            Entity entity = type.create(level);
            if (entity == null) continue;
            entity.moveTo(sx + 0.5, sy + 0.1, sz + 0.5, level.random.nextFloat() * 360.0f, 0.0f);
            if (entity instanceof Mob mob) {
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(new BlockPos(sx, sy, sz)), MobSpawnType.EVENT, null);
                mob.setTarget(player);
            }
            level.addFreshEntity(entity);
        }
    }

    static ZonedDateTime getLocalNow() {
        String tz = BallisticsConfig.BLOODMOON_TIMEZONE.get();
        ZoneId zone;
        try {
            zone = ZoneId.of(tz);
        } catch (Exception e) {
            zone = ZoneId.of("Asia/Kolkata");
        }
        return ZonedDateTime.now(zone);
    }

    static boolean isInWindow(ZonedDateTime now) {
        int start = BallisticsConfig.BLOODMOON_START_HOUR.get();
        int end = BallisticsConfig.BLOODMOON_END_HOUR.get();
        int targetDay = BallisticsConfig.BLOODMOON_DAY_OF_WEEK.get(); // 1=Mon..6=Sat..7=Sun (ISO)
        return now.getDayOfWeek().getValue() == targetDay && now.getHour() >= start && now.getHour() < end;
    }

    private static void broadcast(MinecraftServer server, String msg) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
    }
}
