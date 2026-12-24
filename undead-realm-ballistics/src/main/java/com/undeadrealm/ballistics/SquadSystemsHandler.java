package com.undeadrealm.ballistics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.joml.Vector3f;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tactical squad utilities, personal daily contracts, survivor service records,
 * and unified sitrep / login briefing. Zero new blocks/items, zero tick loops.
 */
public final class SquadSystemsHandler {
    private static final Random RNG = new Random();
    private static final DustParticleOptions RED_FLARE = new DustParticleOptions(new Vector3f(1.0f, 0.1f, 0.1f), 2.5f);

    private static final Map<UUID, Long> lastSosMs = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> lastPingMs = new ConcurrentHashMap<>();

    private record ContractDef(String type, String label, int target, int cashReward) {}

    private static final List<ContractDef> CONTRACTS = List.of(
            new ContractDef("SPORE_KILLS", "Eliminate 15 Spore Infected", 15, 12),
            new ContractDef("MELEE_SPORE", "Eliminate 10 Spore Infected with melee", 10, 14),
            new ContractDef("ELITE_SPORE", "Eliminate 3 Hyper/Experiment/Organoid Spore", 3, 18),
            new ContractDef("PILLAGER_KILLS", "Eliminate 4 Pillagers", 4, 15),
            new ContractDef("ORGANOID_HUNTER", "Destroy 2 Spore Organoids/Mounds", 2, 16)
    );

    // =========================================================================
    // Events: Login Briefing, Last Death, Service Record & Daily Contracts
    // =========================================================================
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_LOGIN_BRIEFING.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        MinecraftServer server = sp.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(sp.getUUID().toString(), sp.getGameProfile().getName());
        if (ensureContractFresh(rec)) data.markRecordsDirty();
        long now = System.currentTimeMillis();

        CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
        int gTarget = CommunityGoalHandler.getActiveTarget(data);
        int gProg = Math.min(gTarget, data.getGoalProgress());

        String satStr = data.isSatelliteUnlocked() ? "\u00A7aONLINE" : "\u00A7eBuilding";
        String relStr = data.isRelayUnlocked() ? "\u00A7aONLINE" : "\u00A7eBuilding";
        String rank = resolveRank(rec);
        String contractStr = (!rec.activeContractType.isEmpty() && !rec.activeContractAwarded)
                ? rec.activeContractProgress + "/" + rec.activeContractTarget
                : "none (/contract)";

        sp.displayClientMessage(Component.literal(
                "\u00A78[\u00A7bSITREP\u00A78] \u00A7fCh." + data.getChapter()
                        + " \u00A78| \u00A77Goal: \u00A7e" + goal.title() + " (" + gProg + "/" + gTarget + ")"
                        + " \u00A78| \u00A77Rank: \u00A7a" + rank
        ), false);
        MutableComponent gridLine = Component.literal(
                "\u00A78[\u00A7bGRID\u00A78] \u00A77Bio-Sat: " + satStr
                        + " \u00A78| \u00A77Relay: " + relStr
                        + " \u00A78| \u00A77Towers: \u00A7f" + data.countOnlineTowers(now) + "/" + data.getTowers().size()
                        + " \u00A78| \u00A77Contract: \u00A7e" + contractStr + " "
        ).append(TacticalUi.runBtn("\uD83D\uDDA5 Open HQ", ChatFormatting.AQUA, "/hq", "Open interactive Tactical HQ GUI"))
                .append(Component.literal(" "))
                .append(TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.YELLOW, "/sitrep", "View clickable server dashboard"));
        sp.displayClientMessage(gridLine, false);
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (!BallisticsConfig.ENABLED.get()) return;
        Entity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());

        // 1. Private last death coordinates
        if (victim instanceof ServerPlayer fallen && BallisticsConfig.ENABLE_SQUAD_TOOLS.get()) {
            CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(fallen.getUUID().toString(), fallen.getGameProfile().getName());
            BlockPos bp = fallen.blockPosition();
            rec.hasLastDeath = true;
            rec.lastDeathMs = System.currentTimeMillis();
            rec.lastDeathDim = level.dimension().location().toString();
            rec.lastDeathX = bp.getX();
            rec.lastDeathY = bp.getY();
            rec.lastDeathZ = bp.getZ();
            data.markRecordsDirty();

            fallen.displayClientMessage(
                    Component.literal("\u00A77[Death Tracker] Body location saved: \u00A7f" + bp.getX() + ", " + bp.getY() + ", " + bp.getZ()
                            + " \u00A78(" + shortDim(rec.lastDeathDim) + ") \u2014 run \u00A7e/lastdeath\u00A78 to navigate back."),
                    false
            );
            return;
        }

        // 2. Service Record & Daily Contract progress
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof ServerPlayer killer)) return;

        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(killer.getUUID().toString(), killer.getGameProfile().getName());
        boolean isSpore = BallisticsHandler.isSporeMob(victim);
        boolean isPillager = victim instanceof Pillager;
        boolean isMelee = event.getSource().getDirectEntity() == killer;
        int tier = BallisticsHandler.resolveMobTier(victim);
        boolean isOrg = BioSatelliteHandler.isOrganoid(victim) || BioSatelliteHandler.isMound(victim) || BioSatelliteHandler.isProto(victim) || BioSatelliteHandler.isWomb(victim);

        if (isSpore) rec.sporeKills++;
        if (isSpore && isMelee) rec.meleeKills++;
        if (isPillager) rec.pillagerKills++;
        data.markRecordsDirty();

        if (!BallisticsConfig.ENABLE_DAILY_CONTRACTS.get()) return;
        if (ensureContractFresh(rec)) data.markRecordsDirty();
        if (rec.activeContractType.isEmpty() || rec.activeContractAwarded) return;

        boolean match = switch (rec.activeContractType) {
            case "SPORE_KILLS" -> isSpore;
            case "MELEE_SPORE" -> isSpore && isMelee;
            case "ELITE_SPORE" -> isSpore && tier >= 2;
            case "PILLAGER_KILLS" -> isPillager;
            case "ORGANOID_HUNTER" -> isOrg;
            default -> false;
        };
        if (!match) return;

        rec.activeContractProgress++;
        if (rec.activeContractProgress >= rec.activeContractTarget) {
            rec.activeContractAwarded = true;
            rec.contractsDoneToday++;
            rec.contractsCompleted++;
            int baseReward = findContract(rec.activeContractType).cashReward();
            int towerBonus = Math.min(4, data.countOnlineTowers(System.currentTimeMillis()));
            int totalCash = baseReward + towerBonus;
            SupplyRadioMerchant.payoutCash(killer, totalCash);
            String ammoDesc = BioSatelliteHandler.giveMatchingAmmoMag(killer, killer.getMainHandItem());
            killer.serverLevel().playSound(null, killer.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
            killer.displayClientMessage(
                    Component.literal("\u00A7a\u2605 [CONTRACT COMPLETE] Awarded \u00A7f" + totalCash + " Cash"
                            + (towerBonus > 0 ? " (+" + towerBonus + " Tower bonus)" : "")
                            + " + " + ammoDesc + "\u00A7a! (" + rec.contractsDoneToday + "/" + BallisticsConfig.MAX_CONTRACTS_PER_DAY.get() + " today)"),
                    false
            );
        } else {
            killer.displayClientMessage(
                    Component.literal("\u00A7e[Contract] \u00A7f" + rec.activeContractProgress + "/" + rec.activeContractTarget),
                    true
            );
        }
        data.markRecordsDirty();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        lastSosMs.clear();
        lastPingMs.clear();
    }

    // =========================================================================
    // Commands
    // =========================================================================
    public static int sendSos(ServerPlayer player) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SQUAD_TOOLS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[SOS] Squad tools are disabled."), false);
            return 0;
        }
        long now = System.currentTimeMillis();
        MinecraftServer server = player.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        boolean inTower = CommTowerHandler.isPlayerInOnlineTower(player, data, now);
        int baseCd = BallisticsConfig.SOS_COOLDOWN_SECONDS.get();
        long cdMs = (inTower ? Math.min(baseCd, 120) : baseCd) * 1000L;

        Long prev = lastSosMs.get(player.getUUID());
        if (prev != null && (now - prev) < cdMs) {
            long left = Math.max(1L, (cdMs - (now - prev)) / 1000L);
            player.displayClientMessage(Component.literal("\u00A7e[SOS] Distress flare recharging (" + left + "s)."), false);
            return 0;
        }
        lastSosMs.put(player.getUUID(), now);

        BlockPos pos = player.blockPosition();
        ServerLevel lvl = player.serverLevel();
        String dim = shortDim(lvl.dimension().location().toString());
        int hp = Math.round(player.getHealth());
        int maxHp = Math.round(player.getMaxHealth());

        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
        lvl.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.5f, 0.7f);
        lvl.sendParticles(RED_FLARE, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5, 40, 0.6, 4.0, 0.6, 0.05);
        lvl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5, 16, 0.3, 2.5, 0.3, 0.03);

        for (ServerPlayer mate : server.getPlayerList().getPlayers()) {
            String distInfo = "";
            if (!mate.getUUID().equals(player.getUUID())) {
                if (mate.level().dimension().equals(lvl.dimension())) {
                    distInfo = " \u00A7e(" + RadioBroadcastHandler.formatBearing(mate.blockPosition(), pos) + ")";
                } else {
                    distInfo = " \u00A78(diff. dim)";
                }
            }
            mate.displayClientMessage(Component.literal(
                    "\u00A74\u00A7l[SOS FLARE] \u00A7f" + player.getGameProfile().getName()
                            + " \u00A7cneeds backup! HP: \u00A7f" + hp + "/" + maxHp
                            + " \u00A77@ \u00A7f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                            + " \u00A78[" + dim + "]" + distInfo
            ), false);
            mate.serverLevel().playSound(null, mate.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.9f, 0.8f);
        }
        return 1;
    }

    public static int sendPing(ServerPlayer player, String rawLabel) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SQUAD_TOOLS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Ping] Squad tools are disabled."), false);
            return 0;
        }
        long now = System.currentTimeMillis();
        long cdMs = BallisticsConfig.PING_COOLDOWN_SECONDS.get() * 1000L;
        Long prev = lastPingMs.get(player.getUUID());
        if (prev != null && (now - prev) < cdMs) {
            long left = Math.max(1L, (cdMs - (now - prev)) / 1000L);
            player.displayClientMessage(Component.literal("\u00A7e[Ping] Wait " + left + "s before pinging again."), false);
            return 0;
        }
        lastPingMs.put(player.getUUID(), now);

        String label = (rawLabel == null || rawLabel.isBlank()) ? "Rally Point" : rawLabel.trim();
        if (label.length() > 36) label = label.substring(0, 36);

        BlockPos pos = player.blockPosition();
        ServerLevel lvl = player.serverLevel();
        String dim = shortDim(lvl.dimension().location().toString());
        lvl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 2.2, pos.getZ() + 0.5, 18, 0.4, 1.5, 0.4, 0.02);

        for (ServerPlayer mate : lvl.getServer().getPlayerList().getPlayers()) {
            String distInfo = "";
            if (!mate.getUUID().equals(player.getUUID())) {
                distInfo = mate.level().dimension().equals(lvl.dimension())
                        ? " \u00A7e(" + RadioBroadcastHandler.formatBearing(mate.blockPosition(), pos) + ")"
                        : " \u00A78(diff. dim)";
            }
            mate.displayClientMessage(Component.literal(
                    "\u00A7a[PING] \u00A7f" + player.getGameProfile().getName()
                            + " \u00A77marked \u00A7e" + label
                            + " \u00A77@ \u00A7f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                            + " \u00A78[" + dim + "]" + distInfo
            ), false);
        }
        return 1;
    }

    public static int showLastDeath(ServerPlayer player) {
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), player.getGameProfile().getName());
        if (!rec.hasLastDeath) {
            player.displayClientMessage(Component.literal("\u00A77[Death Tracker] No deaths recorded yet."), false);
            return 0;
        }
        BlockPos deathPos = new BlockPos(rec.lastDeathX, rec.lastDeathY, rec.lastDeathZ);
        String curDim = player.level().dimension().location().toString();
        String dist = curDim.equals(rec.lastDeathDim)
                ? RadioBroadcastHandler.formatBearing(player.blockPosition(), deathPos)
                : "different dimension";
        long minsAgo = Math.max(0L, (System.currentTimeMillis() - rec.lastDeathMs) / 60_000L);
        player.displayClientMessage(Component.literal(
                "\u00A7e[Death Tracker] \u00A7f" + deathPos.getX() + ", " + deathPos.getY() + ", " + deathPos.getZ()
                        + " \u00A78[" + shortDim(rec.lastDeathDim) + "] \u00A77(" + dist + ", " + minsAgo + "m ago)"
        ), false);
        return 1;
    }

    public static int showOrAssignContract(ServerPlayer player) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_DAILY_CONTRACTS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Contract] Daily contracts are disabled."), false);
            return 0;
        }
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), player.getGameProfile().getName());
        if (ensureContractFresh(rec)) data.markRecordsDirty();

        int maxPerDay = BallisticsConfig.MAX_CONTRACTS_PER_DAY.get();
        if (rec.contractsDoneToday >= maxPerDay) {
            player.displayClientMessage(Component.literal("\u00A7a[Contract] Daily limit reached (" + rec.contractsDoneToday + "/" + maxPerDay + "). Come back tomorrow (IST)!"), false);
            return 0;
        }

        if (rec.activeContractType.isEmpty() || rec.activeContractAwarded) {
            ContractDef chosen = CONTRACTS.get(RNG.nextInt(CONTRACTS.size()));
            rec.activeContractType = chosen.type();
            rec.activeContractProgress = 0;
            rec.activeContractTarget = chosen.target();
            rec.activeContractAwarded = false;
            data.markRecordsDirty();
            player.displayClientMessage(
                    TacticalUi.header("\u00A76", "\uD83D\uDCDC", "NEW DAILY CONTRACT", "\u00A7f" + (rec.contractsDoneToday + 1) + "/" + maxPerDay)
                            .append(TacticalUi.line("\u00A7f" + chosen.label()))
                            .append(TacticalUi.line("\u00A77Reward: \u00A7a" + chosen.cashReward() + " Cash + 1 Mag \u00A78(+" + Math.min(4, data.countOnlineTowers(System.currentTimeMillis())) + " Tower bonus)"))
                            .append(TacticalUi.actionBar(
                                    TacticalUi.runBtn("\uD83D\uDCCA Stats", ChatFormatting.YELLOW, "/stats", "View Service Record"),
                                    TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View server sitrep"),
                                    TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI")
                            ))
                            .append(TacticalUi.footer()),
                    false
            );
            return 1;
        }

        ContractDef def = findContract(rec.activeContractType);
        player.displayClientMessage(
                TacticalUi.header("\u00A76", "\uD83D\uDCDC", "ACTIVE CONTRACT", "\u00A77Today: \u00A7f" + rec.contractsDoneToday + "/" + maxPerDay)
                        .append(TacticalUi.line("\u00A7f" + def.label()))
                        .append(TacticalUi.line(TacticalUi.progressBar(rec.activeContractProgress, rec.activeContractTarget, 10)))
                        .append(TacticalUi.actionBar(
                                TacticalUi.runBtn("\uD83D\uDCCA Stats", ChatFormatting.YELLOW, "/stats", "View Service Record"),
                                TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View server sitrep"),
                                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI")
                        ))
                        .append(TacticalUi.footer()),
                false
        );
        return 1;
    }

    public static Component buildStatsPanel(ServerPlayer player) {
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), player.getGameProfile().getName());
        int bm = data.getBloodMoonsSurvived().getOrDefault(player.getGameProfile().getName(), 0);
        int goalPts = data.getTotalGoalContributions().getOrDefault(player.getGameProfile().getName(), 0);
        String rank = resolveRank(rec);

        return TacticalUi.header("\u00A76", "\u2605", "SERVICE RECORD", "\u00A7f" + player.getGameProfile().getName())
                .append(TacticalUi.line("\u00A77Rank: \u00A7a\u00A7l" + rank))
                .append(TacticalUi.line("\u00A77Spore Kills: \u00A7f" + rec.sporeKills + " \u00A78(Melee: " + rec.meleeKills + ") \u00A78| \u00A77Calamities: \u00A7c" + rec.calamityAssists))
                .append(TacticalUi.line("\u00A77Pillager Kills: \u00A7f" + rec.pillagerKills + " \u00A78| \u00A77Blood Moons: \u00A7e" + bm))
                .append(TacticalUi.line("\u00A77Contracts: \u00A7f" + rec.contractsCompleted + " \u00A78| \u00A77Goal Pts: \u00A7a" + goalPts + " \u00A78| \u00A77Donations: \u00A7b" + rec.projectDonations))
                .append(TacticalUi.actionBar(
                        TacticalUi.runBtn("\uD83D\uDCDC Contract", ChatFormatting.GOLD, "/contract", "View or assign daily contract"),
                        TacticalUi.runBtn("\uD83C\uDFC6 Hall", ChatFormatting.LIGHT_PURPLE, "/realmhall", "Open Hall of Fame"),
                        TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI")
                ))
                .append(TacticalUi.footer());
    }

    public static Component buildSitrepPanel(MinecraftServer server, ServerPlayer playerOrNull) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        long now = System.currentTimeMillis();
        CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
        int gTarget = CommunityGoalHandler.getActiveTarget(data);
        int gProg = Math.min(gTarget, data.getGoalProgress());

        String relayStatus;
        if (!data.isRelayUnlocked()) {
            relayStatus = "\u00A7e" + BioSatelliteHandler.getRelayPercent(data) + "% Built";
        } else if (playerOrNull == null) {
            relayStatus = "\u00A7a\u2714 ONLINE";
        } else {
            long cdMs = BallisticsConfig.RELAY_RESUPPLY_COOLDOWN_HOURS.get() * 3_600_000L;
            long last = data.getLastResupplyMs(playerOrNull.getUUID().toString());
            long elapsed = now - last;
            relayStatus = (last <= 0L || elapsed >= cdMs)
                    ? "\u00A7a\u2714 ONLINE (/resupply READY!)"
                    : "\u00A7aONLINE \u00A77(in " + CommTowerHandler.formatDurationShort(cdMs - elapsed) + ")";
        }

        MutableComponent m = TacticalUi.header("\u00A7b", "\u2605", "UNDEAD REALM SITREP", "\u00A7fCh." + data.getChapter());
        m.append(TacticalUi.line("\u00A77Goal: \u00A7e" + goal.title() + " " + TacticalUi.progressBar(gProg, gTarget, 8)));
        m.append(TacticalUi.line("\u00A77Bio-Sat: " + (data.isSatelliteUnlocked()
                ? "\u00A7a\u2714 ONLINE \u00A77(DEFCON " + BioSatelliteHandler.getCurrentDefcon(server) + ")"
                : "\u00A7e" + BioSatelliteHandler.getSatellitePercent(data) + "% Built")));
        m.append(TacticalUi.line("\u00A77Relay: " + relayStatus));
        m.append(TacticalUi.line("\u00A77Towers: \u00A7f" + data.countOnlineTowers(now) + "/" + data.getTowers().size() + " online \u00A78| \u00A77Blood Moon: \u00A7c" + nextBloodMoonCountdown()));
        if (playerOrNull != null) {
            CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(playerOrNull.getUUID().toString(), playerOrNull.getGameProfile().getName());
            m.append(TacticalUi.line("\u00A77Rank: \u00A7a" + resolveRank(rec) + " \u00A78| \u00A77Contracts Today: \u00A7f" + rec.contractsDoneToday + "/" + BallisticsConfig.MAX_CONTRACTS_PER_DAY.get()));
        }
        m.append(TacticalUi.divider());
        m.append(TacticalUi.actionBar(
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open interactive 27-slot HQ menu"),
                TacticalUi.runBtn("\uD83D\uDEF0 Bio-Sat", ChatFormatting.AQUA, "/bio-satellite", "Bio-Satellite telemetry & donations"),
                TacticalUi.runBtn("\uD83D\uDCE1 Relay", ChatFormatting.GOLD, "/relay", "Orbital Relay & /resupply"),
                TacticalUi.runBtn("\uD83D\uDCE1 Towers", ChatFormatting.GREEN, "/tower list", "Manage Communication Towers")
        ));
        m.append(Component.literal("\n"));
        m.append(TacticalUi.actionBar(
                TacticalUi.runBtn("\u2708 Drops", ChatFormatting.GOLD, "/supplydrop", "Call Normal or Super Supply Drop"),
                TacticalUi.runBtn("\uD83C\uDFAF Goal", ChatFormatting.YELLOW, "/goal", "View active Community Goal"),
                TacticalUi.runBtn("\uD83D\uDCDC Contract", ChatFormatting.YELLOW, "/contract", "View or assign daily contract"),
                TacticalUi.runBtn("\uD83D\uDCCA Stats", ChatFormatting.GRAY, "/stats", "View Service Record"),
                TacticalUi.runBtn("\uD83C\uDFC6 Hall", ChatFormatting.LIGHT_PURPLE, "/realmhall", "Hall of Fame")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    public static String formatStats(ServerPlayer player) {
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(player.getUUID().toString(), player.getGameProfile().getName());
        int bm = data.getBloodMoonsSurvived().getOrDefault(player.getGameProfile().getName(), 0);
        int goalPts = data.getTotalGoalContributions().getOrDefault(player.getGameProfile().getName(), 0);
        String rank = resolveRank(rec);

        return "\u00A76\u00A7l\u2605 [SERVICE RECORD: " + player.getGameProfile().getName() + "]\u00A7r\n"
                + "\u00A7b  Rank: \u00A7a" + rank + "\n"
                + "\u00A77  Spore Kills: \u00A7f" + rec.sporeKills
                + " \u00A78(Melee: " + rec.meleeKills + ")"
                + " \u00A78| \u00A77Calamities: \u00A7c" + rec.calamityAssists + "\n"
                + "\u00A77  Pillager Kills: \u00A7f" + rec.pillagerKills
                + " \u00A78| \u00A77Blood Moons: \u00A7e" + bm + "\n"
                + "\u00A77  Contracts: \u00A7f" + rec.contractsCompleted
                + " \u00A78| \u00A77Goal Pts: \u00A7a" + goalPts
                + " \u00A78| \u00A77Project Donations: \u00A7b" + rec.projectDonations;
    }

    public static String formatSitrep(MinecraftServer server, ServerPlayer playerOrNull) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        long now = System.currentTimeMillis();
        CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
        int gTarget = CommunityGoalHandler.getActiveTarget(data);
        int gProg = Math.min(gTarget, data.getGoalProgress());

        StringBuilder sb = new StringBuilder();
        sb.append("\u00A7b\u00A7l\u2605 [UNDEAD REALM SITREP]\u00A7r\n");
        sb.append("\u00A77  Chapter: \u00A7f").append(data.getChapter())
                .append(" \u00A78| \u00A77Goals Completed: \u00A7f").append(data.getGoalsCompleted()).append("\n");
        sb.append("\u00A77  Active Goal: \u00A7e").append(goal.title()).append(" \u00A7f").append(gProg).append("/").append(gTarget).append("\n");
        sb.append("\u00A77  Bio-Satellite: ").append(data.isSatelliteUnlocked() ? "\u00A7aONLINE (DEFCON " + BioSatelliteHandler.getCurrentDefcon(server) + ")" : "\u00A7eBuilding (/bio-satellite)").append("\n");
        String relayStatus;
        if (!data.isRelayUnlocked()) {
            relayStatus = "\u00A7eBuilding (/relay)";
        } else if (playerOrNull == null) {
            relayStatus = "\u00A7aONLINE (/resupply)";
        } else {
            long cdMs = BallisticsConfig.RELAY_RESUPPLY_COOLDOWN_HOURS.get() * 3_600_000L;
            long last = data.getLastResupplyMs(playerOrNull.getUUID().toString());
            long elapsed = now - last;
            if (last <= 0L || elapsed >= cdMs) {
                relayStatus = "\u00A7aONLINE (/resupply READY!)";
            } else {
                relayStatus = "\u00A7aONLINE \u00A77(resupply in " + CommTowerHandler.formatDurationShort(cdMs - elapsed) + ")";
            }
        }
        sb.append("\u00A77  Orbital Relay: ").append(relayStatus).append("\n");
        sb.append("\u00A77  Comm Towers: \u00A7f").append(data.countOnlineTowers(now)).append("/").append(data.getTowers().size()).append(" online (/tower list)\n");
        sb.append("\u00A77  Next Blood Moon: \u00A7c").append(nextBloodMoonCountdown());
        if (playerOrNull != null) {
            CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(playerOrNull.getUUID().toString(), playerOrNull.getGameProfile().getName());
            sb.append("\n\u00A77  Your Rank: \u00A7a").append(resolveRank(rec))
                    .append(" \u00A78| \u00A77Contracts Today: \u00A7f").append(rec.contractsDoneToday)
                    .append("/").append(BallisticsConfig.MAX_CONTRACTS_PER_DAY.get());
        }
        return sb.toString();
    }

    static String resolveRank(CommunitySavedData.PlayerRecord rec) {
        int score = rec.sporeKills + (rec.pillagerKills * 2) + (rec.calamityAssists * 40)
                + (rec.contractsCompleted * 15) + (rec.projectDonations * 2);
        if (score >= 1000) return "Apex";
        if (score >= 500) return "Commander";
        if (score >= 250) return "Vanguard";
        if (score >= 100) return "Operative";
        return "Scavenger";
    }

    private static boolean ensureContractFresh(CommunitySavedData.PlayerRecord rec) {
        String today = BloodMoonHandler.getLocalNow().toLocalDate().toString();
        if (!today.equals(rec.contractDay)) {
            rec.contractDay = today;
            rec.contractsDoneToday = 0;
            rec.activeContractType = "";
            rec.activeContractProgress = 0;
            rec.activeContractTarget = 0;
            rec.activeContractAwarded = false;
            return true;
        }
        return false;
    }

    private static ContractDef findContract(String type) {
        for (ContractDef c : CONTRACTS) {
            if (c.type().equals(type)) return c;
        }
        return CONTRACTS.get(0);
    }

    static String nextBloodMoonCountdown() {
        if (!BallisticsConfig.ENABLE_BLOODMOON.get()) return "Disabled";
        ZonedDateTime now = BloodMoonHandler.getLocalNow();
        if (BloodMoonHandler.isInWindow(now)) return "ACTIVE NOW!";
        int targetDay = BallisticsConfig.BLOODMOON_DAY_OF_WEEK.get();
        int startHour = BallisticsConfig.BLOODMOON_START_HOUR.get();
        ZonedDateTime next = now.withHour(startHour).withMinute(0).withSecond(0).withNano(0);
        int daysUntil = Math.floorMod(targetDay - now.getDayOfWeek().getValue(), 7);
        next = next.plusDays(daysUntil);
        if (!next.isAfter(now)) next = next.plusDays(7);
        Duration dur = Duration.between(now, next);
        long d = dur.toDays();
        long h = dur.toHoursPart();
        return d + "d " + h + "h (Sat " + startHour + ":00 IST)";
    }

    private static String shortDim(String dim) {
        if (dim == null) return "overworld";
        int idx = dim.indexOf(':');
        return idx >= 0 ? dim.substring(idx + 1) : dim;
    }
}
