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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Atmospheric Radio Transmissions, Biomonitor Death Alerts, and Calamity Radar / Hall of Fame.
 * All alerts are clean server system messages (ready for automatic Discord bridging via Simple Discord Link).
 */
public final class RadioBroadcastHandler {
    private static final String[] TRANSMISSIONS = {
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 89.4\u00A78] \u00A77\"Any survivors still listening: crack heavy Spore chitin with melee before burning rifle ammo.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"Silencers cut gunshot noise by 75%. Loud calibers bring the whole block running.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 101.8\u00A78] \u00A77\"Reminder: infected don't carry cash. Loot pre-war chests, run Bounties, or sell surplus guns at a Supply Radio.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 105.5\u00A78] \u00A77\"Black Market buyers are paying top dollar for refined diesel and gasoline once Chapter 2 opens.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 107.6\u00A78] \u00A77\"Check /goal for the active server objective and /realmhall for the Calamity First-Kill Hall of Fame.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 89.4\u00A78] \u00A77\"Craft a Ballistics Manual (rotten flesh/fiber + any bullet + book) to inspect every gun's base damage & AP.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 101.8\u00A78] \u00A77\"Static breaks through: '...don't trust the night sky on Saturdays. Board the doors before dusk.'\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"If a squadmate goes down, stick together — a Blood Moon doesn't forgive solo heroes.\""
    };

    private static final String[] COMPASS = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};

    private static int transmissionCursor = 0;
    private static int lastCountdownDay = -1;

    private static final Set<UUID> alertedCalamities = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Map<UUID, Float>> calamityDamage = new ConcurrentHashMap<>();
    private static final Map<UUID, String> playerNames = new ConcurrentHashMap<>();

    // =========================================================================
    // 1. Periodic Atmospheric Transmissions & Blood Moon Countdown
    // =========================================================================
    @SubscribeEvent
    public void onServerTickPost(ServerTickEvent.Post event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_ATMOSPHERIC_RADIO.get()) return;
        MinecraftServer server = event.getServer();
        if (server.getPlayerList().getPlayers().isEmpty()) return;

        int ticks = server.getTickCount();
        int intervalTicks = Math.max(1200, BallisticsConfig.RADIO_INTERVAL_MINUTES.get() * 1200);
        if (ticks > 0 && ticks % intervalTicks == 0) {
            broadcastNow(server);
        }

        // Check Saturday Blood Moon 60-minute countdown once per minute
        if (ticks % 1200 == 0 && BallisticsConfig.ENABLE_BLOODMOON.get()) {
            ZonedDateTime now = BloodMoonHandler.getLocalNow();
            int targetDay = BallisticsConfig.BLOODMOON_DAY_OF_WEEK.get();
            int startHour = BallisticsConfig.BLOODMOON_START_HOUR.get();
            int dayOfYear = now.getDayOfYear();
            if (now.getDayOfWeek().getValue() == targetDay
                    && now.getHour() == Math.floorMod(startHour - 1, 24)
                    && lastCountdownDay != dayOfYear) {
                lastCountdownDay = dayOfYear;
                server.getPlayerList().broadcastSystemMessage(
                        Component.literal("\u00A78[\u00A7c\uD83D\uDCFB EMERGENCY BROADCAST\u00A78] \u00A7e1 hour until the Saturday Blood Moon Siege! Stock up on FMJ & medkits."),
                        false
                );
            }
        }
    }

    public static void broadcastNow(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        String msg;
        if (BallisticsConfig.ENABLE_COMMUNITY_GOALS.get() && transmissionCursor % 4 == 3) {
            CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
            int target = CommunityGoalHandler.getActiveTarget(data);
            int progress = Math.min(target, data.getGoalProgress());
            msg = "\u00A78[\u00A76\uD83D\uDCFB DISPATCH\u00A78] \u00A77Active Community Goal: \u00A7f" + goal.title()
                    + " \u00A77(" + progress + "/" + target + ") \u00A78\u2022 \u00A77Check \u00A7e/goal";
        } else {
            msg = TRANSMISSIONS[transmissionCursor % TRANSMISSIONS.length];
        }
        transmissionCursor++;
        server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
    }

    // =========================================================================
    // 2. Calamity Radar Alert on Spawn
    // =========================================================================
    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_CALAMITY_ALERTS.get()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity entity = event.getEntity();
        if (!BallisticsHandler.isRootCalamity(entity)) return;
        if (alertedCalamities.size() > 200) {
            alertedCalamities.clear();
        }
        if (!alertedCalamities.add(entity.getUUID())) return;

        MinecraftServer server = level.getServer();
        String name = entity.getType().getDescription().getString();
        String loc = formatSector(server.overworld().getSharedSpawnPos(), entity.blockPosition());
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A78[\u00A74\uD83D\uDCFB CALAMITY RADAR\u00A78] \u00A7cClass-4 Bio-Signature detected: \u00A7f"
                        + name + " \u00A78\u2022 \u00A7e" + loc),
                false
        );
    }

    // =========================================================================
    // 3. Calamity Damage Contribution Tracking
    // =========================================================================
    @SubscribeEvent
    public void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_CALAMITY_ALERTS.get()) return;
        Entity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel)) return;
        if (!BallisticsHandler.isRootCalamity(target)) return;
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof ServerPlayer sp)) return;

        float dealt = event.getNewDamage();
        if (dealt <= 0.0f) return;
        if (calamityDamage.size() > 200) {
            calamityDamage.clear();
        }
        playerNames.put(sp.getUUID(), sp.getGameProfile().getName());
        calamityDamage.computeIfAbsent(target.getUUID(), k -> new HashMap<>())
                .merge(sp.getUUID(), dealt, Float::sum);
    }

    // =========================================================================
    // 4. Biomonitor Death Alerts & Calamity First-Kill Hall of Fame
    // =========================================================================
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (!BallisticsConfig.ENABLED.get()) return;
        Entity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();

        // Player Biomonitor flatline alert
        if (victim instanceof ServerPlayer fallen && BallisticsConfig.ENABLE_BIOMONITOR_ALERTS.get()) {
            String sector = formatSector(server.overworld().getSharedSpawnPos(), fallen.blockPosition());
            String cause = resolveDeathCause(event);
            server.getPlayerList().broadcastSystemMessage(
                    Component.literal("\u00A78[\u00A7c\uD83D\uDCFB BIOMONITOR\u00A78] \u00A77Signal lost \u2014 \u00A7f"
                            + fallen.getGameProfile().getName() + " \u00A77flatlined in \u00A7e" + sector
                            + " \u00A78\u2022 \u00A7c" + cause),
                    false
            );
            return;
        }

        // Calamity Slain + First-Kill Hall of Fame
        if (BallisticsConfig.ENABLE_CALAMITY_ALERTS.get() && BallisticsHandler.isRootCalamity(victim)) {
            UUID id = victim.getUUID();
            alertedCalamities.remove(id);
            Map<UUID, Float> dmgMap = calamityDamage.remove(id);

            List<Map.Entry<UUID, Float>> ranked = new ArrayList<>();
            if (dmgMap != null && !dmgMap.isEmpty()) {
                ranked.addAll(dmgMap.entrySet());
                ranked.sort(Map.Entry.<UUID, Float>comparingByValue(Comparator.reverseOrder()));
            } else if (event.getSource().getEntity() instanceof ServerPlayer sp) {
                playerNames.put(sp.getUUID(), sp.getGameProfile().getName());
                ranked.add(Map.entry(sp.getUUID(), 0.0f));
            }

            if (ranked.isEmpty()) return;

            String speciesName = victim.getType().getDescription().getString();
            ResourceLocation rl = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
            String speciesId = rl != null ? rl.toString() : speciesName;

            List<String> topNames = new ArrayList<>();
            for (int i = 0; i < Math.min(3, ranked.size()); i++) {
                UUID pid = ranked.get(i).getKey();
                topNames.add(playerNames.getOrDefault(pid, "Survivor"));
            }
            String slayerSummary = String.join(", ", topNames);

            server.getPlayerList().broadcastSystemMessage(
                    Component.literal("\u00A76\u2620 [CALAMITY ELIMINATED] \u00A7f" + speciesName
                            + " \u00A77brought down by \u00A7e" + slayerSummary + "\u00A77!"),
                    false
            );

            CommunitySavedData community = CommunitySavedData.get(server.overworld());
            for (int i = 0; i < Math.min(3, ranked.size()); i++) {
                UUID pid = ranked.get(i).getKey();
                String pname = playerNames.getOrDefault(pid, "Survivor");
                community.getOrCreateRecord(pid.toString(), pname).calamityAssists++;
            }
            community.markRecordsDirty();

            String hallEntry = speciesName + " \u2014 " + slayerSummary + " (" + LocalDate.now() + ")";
            if (community.recordFirstCalamityKill(speciesId, hallEntry)) {
                server.getPlayerList().broadcastSystemMessage(
                        Component.literal("\u00A76\u00A7l\u2605 [SERVER FIRST KILL] \u00A7e" + speciesName
                                + " \u00A77claimed by \u00A7f" + slayerSummary + "\u00A77! Recorded in \u00A7e/realmhall\u00A77."),
                        false
                );

                // One-time First-Kill bounty (min 2 Cash Stacks per top online contributor)
                int share = Math.max(2, 5 / Math.max(1, Math.min(3, ranked.size())));
                for (int i = 0; i < Math.min(3, ranked.size()); i++) {
                    ServerPlayer sp = server.getPlayerList().getPlayer(ranked.get(i).getKey());
                    if (sp != null) {
                        CommunityGoalHandler.giveOrDrop(sp, new ItemStack(ModItems.CASH_BUNDLE.get(), share));
                        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.35f);
                        sp.displayClientMessage(
                                Component.literal("\u00A76\u2605 [First-Kill Bounty] Awarded \u00A7f" + share + " Cash Stacks\u00A76!"),
                                false
                        );
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        alertedCalamities.clear();
        calamityDamage.clear();
        playerNames.clear();
        lastCountdownDay = -1;
    }

    // =========================================================================
    // Helpers
    // =========================================================================
    static String formatSector(BlockPos spawn, BlockPos target) {
        double dx = target.getX() - spawn.getX();
        double dz = target.getZ() - spawn.getZ();
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (dist < 40) return "Sector 0 (~" + dist + "m)";
        double deg = Math.toDegrees(Math.atan2(dz, dx));
        if (deg < 0) deg += 360.0;
        int idx = (int) Math.round(deg / 45.0) % 8;
        return "Sector " + COMPASS[idx] + " (~" + dist + "m)";
    }

    static String formatBearing(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (dist < 10) return "here (" + dist + "m)";
        double deg = Math.toDegrees(Math.atan2(dz, dx));
        if (deg < 0) deg += 360.0;
        int idx = (int) Math.round(deg / 45.0) % 8;
        return dist + "m " + COMPASS[idx];
    }

    private static String resolveDeathCause(LivingDeathEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null) {
            return attacker.getName().getString();
        }
        return event.getSource().getMsgId().replace('_', ' ');
    }
}
