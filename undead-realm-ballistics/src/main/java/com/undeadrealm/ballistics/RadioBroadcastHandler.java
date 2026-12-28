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

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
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
            // Ballistics & AP
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 89.4\u00A78] \u00A77\"AP thresholds: Tier-2 Hyper needs 0.15 AP, Tier-3 Experiments 0.25 AP, Tier-4 Calamities 0.40 AP. Aim high \u2014 headshots add +0.10 AP.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 89.4\u00A78] \u00A77\"Armor deflection bouncing your rounds? RPG-7, M320, and HE ammo mods punch straight through Spore chitin.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 89.4\u00A78] \u00A77\"Craft a Ballistics Manual (rotten flesh/fiber/biomass + any bullet + book) to inspect live base damage & AP for every gun.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 89.4\u00A78] \u00A77\"Stock manual numbers are only the floor \u2014 skill tree perks, attachments, and FMJ/HP/HE rounds push damage & AP even higher.\"",
            // Dead Island 2 Hybrid Combat
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"Crack heavy Spore armor with an axe, mace, hammer, or scythe first: Armor-Crack drops required bullet AP by 0.15 for 6 seconds.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"Finish infected in melee for Slayer Momentum \u2014 restores 1 full heart and boosts your gun damage by +15% for 4 seconds.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"Silencers cut gunshot noise aggro by 75%. Unsilenced .500 Mag and .50 BMG carry 56\u201368 blocks; 12g pulls from 52.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"Keep a sidearm quiet for clearing streets and save the heavy rifle mag for when a Calamity or Blood Moon hits.\"",
            // Supply Radio & Economy
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 101.8\u00A78] \u00A77\"Supply Radio intel: Sneak + Right-click to cycle all 6 black-market frequencies (Weapons, Attachments, Meds, Oil/Vehicles, Salvage, Bio-Salvage).\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 101.8\u00A78] \u00A77\"Sell spare guns without aiming: open a Supply Radio on \u00A7fCh.5 (Salvage)\u00A77 with an empty hand for 1-click buyback, or run \u00A7e/sellgun\u00A77 nearby.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 101.8\u00A78] \u00A77\"Reminder: infected never carry RC. Loot pre-war chests, complete daily /contract jobs, raid Pillagers, or liquidate surplus rifles.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 105.5\u00A78] \u00A77\"Black Market tankers buy crude oil, diesel, and gasoline buckets once Chapter 2 opens. Keep your TFMG & IE refineries pumping.\"",
            // Supply Drops
            "\u00A78[\u00A76\uD83D\uDCFB AIRDROP CTRL\u00A78] \u00A77\"Need gear fast? Call a safe Normal Supply Drop (15 Credit Bundles, ZERO Spore mobs, random drop modifier): \u00A7e/supplydrop normal <x> <z>\u00A77.\"",
            "\u00A78[\u00A76\uD83D\uDCFB AIRDROP CTRL\u00A78] \u00A77\"High-risk payout: Super Supply Drops (25 Credit Bundles) roll bonus T3/T4 gear & rare mods \u2014 but attract Spore mobs! Pick open ground: \u00A7e/supplydrop super <x> <z>\u00A77.\"",
            "\u00A78[\u00A76\uD83D\uDCFB AIRDROP CTRL\u00A78] \u00A77\"Short alias: \u00A7e/drop normal\u00A77 or \u00A7e/drop super\u00A77 lands on your current position. Check active inbound flares with \u00A7e/drop status\u00A77.\"",
            // Class Crafting & Gunsmith
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 105.5\u00A78] \u00A77\"Gunsmith bonus ammo stacks automatically on tacz:ammo crafts: Gunner +50%, Ghost +25%, Recon/Breacher +20%, Technician +15%.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 105.5\u00A78] \u00A77\"30 class-exclusive workbench recipes save major resources \u2014 Medics cut golden apple cost in half; Technicians craft cheaper Supply Radios & rails.\"",
            // Orbital Projects & Towers
            "\u00A78[\u00A7b\uD83D\uDCFB ORBITAL NET\u00A78] \u00A77\"Launch the Bio-Satellite via \u00A7e/bio-satellite donate\u00A77 to unlock live DEFCON tracking, Mound/Hivemind sectors, and hourly orbital sweeps.\"",
            "\u00A78[\u00A7b\uD83D\uDCFB ORBITAL NET\u00A78] \u00A77\"Build the Black Market Orbital Relay (\u00A7e/relay donate\u00A77) for a permanent radio buy discount, +20% gun buyback, and daily \u00A7e/resupply\u00A77 drops.\"",
            "\u00A78[\u00A7b\uD83D\uDCFB ORBITAL NET\u00A78] \u00A77\"Communication Towers (\u00A7e/tower setup <name>\u00A77) cover a 300m radius. 1 refined fuel bucket buys 24h uptime (stacks up to 7 days).\"",
            "\u00A78[\u00A7b\uD83D\uDCFB ORBITAL NET\u00A78] \u00A77\"Online towers scan local infected with \u00A7e/tower scan\u00A77, cut Bio-Satellite cooldown to 10s, and relay instant Raid & Calamity warnings.\"",
            // Squad, Contracts & Blood Moon
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 107.6\u00A78] \u00A77\"Check your full tactical overview anytime with \u00A7e/sitrep\u00A77, personal combat record with \u00A7e/stats\u00A77, and server records with \u00A7e/realmhall\u00A77.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 107.6\u00A78] \u00A77\"Complete up to 3 daily personal contracts via \u00A7e/contract\u00A77 for steady Realm Credits \u2014 they reset every midnight IST.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 107.6\u00A78] \u00A77\"Squad comms: \u00A7e/sos\u00A77 fires a distress beacon (faster cooldown inside a tower), \u00A7e/ping [label]\u00A77 marks rally points, \u00A7e/lastdeath\u00A77 finds your body.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 107.6\u00A78] \u00A77\"Blood Moon Sieges strike Saturdays 6\u20139 PM IST. Stay alive AND score at least 5 kills to claim the Dawn Siege payout.\"",
            "\u00A78[\u00A7a\uD83D\uDCFB RADIO 94.2\u00A78] \u00A77\"Static breaks through: '...don't trust the night sky on Saturdays. Board the doors, load FMJ, and stick with your squad before dusk.'\""
    };

    private static final String[] COMPASS = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};

    private static int transmissionCursor = 0;
    private static int liveDispatchCursor = 0;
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
        String msg;
        if (transmissionCursor % 3 == 2) {
            msg = buildLiveDispatch(server);
        } else {
            msg = TRANSMISSIONS[transmissionCursor % TRANSMISSIONS.length];
        }
        transmissionCursor++;
        server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
    }

    private static String buildLiveDispatch(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        int slot = liveDispatchCursor % 5;
        liveDispatchCursor++;

        return switch (slot) {
            case 0 -> {
                if (!BallisticsConfig.ENABLE_COMMUNITY_GOALS.get()) {
                    yield TRANSMISSIONS[transmissionCursor % TRANSMISSIONS.length];
                }
                CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
                int target = CommunityGoalHandler.getActiveTarget(data);
                int progress = Math.min(target, data.getGoalProgress());
                int pct = target > 0 ? (progress * 100) / target : 100;
                String cmd = goal.isSupplyDrive() ? "/goal donate" : "/goal";
                yield "\u00A78[\u00A76\uD83D\uDCFB DISPATCH \u2022 GOAL\u00A78] \u00A77Active: \u00A7f" + goal.title()
                        + " \u00A77(" + progress + "/" + target + ", \u00A7e" + pct + "%\u00A77) \u00A78\u2022 \u00A77Check \u00A7e" + cmd;
            }
            case 1 -> {
                int ch = data.getChapter();
                String chName = switch (ch) {
                    case 1 -> "Outbreak";
                    case 2 -> "Escalation";
                    default -> "Total War";
                };
                boolean goalSale = data.isRadioDiscountActive();
                boolean relayUp = BallisticsConfig.ENABLE_ORBITAL_RELAY.get() && data.isRelayUnlocked();
                String discStr;
                if (goalSale && relayUp) {
                    discStr = "\u00A7a-20% Goal Sale + -" + BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get() + "% Relay";
                } else if (goalSale) {
                    discStr = "\u00A7a-20% Goal Sale ACTIVE";
                } else if (relayUp) {
                    discStr = "\u00A7a-" + BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get() + "% Relay Active";
                } else {
                    discStr = "\u00A77Standard Rates";
                }
                int normCost = BallisticsConfig.SUPPLY_DROP_NORMAL_COST_STACKS.get();
                int superCost = BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get();
                yield "\u00A78[\u00A76\uD83D\uDCFB DISPATCH \u2022 MARKET\u00A78] \u00A77Ch." + ch + " (" + chName + ") \u00A78| \u00A77Radio: "
                        + discStr + " \u00A78| \u00A77Drops: \u00A7f" + normCost + "\u00A77/\u00A76" + superCost
                        + "\u00A77 bundles (\u00A7e/supplydrop\u00A77)";
            }
            case 2 -> {
                String satStr;
                if (data.isSatelliteUnlocked()) {
                    BioSatelliteHandler.SweepReport r = BioSatelliteHandler.getCachedOrRunSweep(server);
                    satStr = "\u00A7aONLINE \u00A77(DEFCON " + r.defcon() + ", Hiveminds: \u00A7f"
                            + r.totalHiveminds() + "\u00A77, Mounds: \u00A7f" + r.moundCount()
                            + "\u00A77, Hotspot: \u00A7e" + r.hotspotSector() + "\u00A77)";
                } else {
                    int satPct = computeSatPercent(data);
                    satStr = "\u00A7e" + satPct + "% built \u00A77(\u00A7e/bio-satellite donate\u00A77)";
                }
                String relStr;
                if (data.isRelayUnlocked()) {
                    relStr = "\u00A7aONLINE \u00A77(\u00A7e/resupply\u00A77)";
                } else {
                    int relPct = computeRelayPercent(data);
                    relStr = "\u00A7e" + relPct + "% built \u00A77(\u00A7e/relay donate\u00A77)";
                }
                yield "\u00A78[\u00A7b\uD83D\uDCFB DISPATCH \u2022 ORBITAL\u00A78] \u00A77Bio-Sat: " + satStr
                        + " \u00A78| \u00A77Relay: " + relStr;
            }
            case 3 -> {
                long nowMs = System.currentTimeMillis();
                Collection<CommunitySavedData.TowerData> towers = data.getTowers();
                int online = data.countOnlineTowers(nowMs);
                int lowFuelCount = 0;
                long warnMs = BallisticsConfig.TOWER_LOW_FUEL_WARN_HOURS.get() * 3_600_000L;
                for (CommunitySavedData.TowerData t : towers) {
                    long rem = t.remainingMs(nowMs);
                    if (rem > 0L && rem <= warnMs) lowFuelCount++;
                }
                String towerStr = "\u00A7f" + online + "/" + towers.size() + " online"
                        + (lowFuelCount > 0 ? " \u00A7c(" + lowFuelCount + " low fuel!)" : "");
                String bmStr = formatBloodMoonCountdown();
                yield "\u00A78[\u00A7c\uD83D\uDCFB DISPATCH \u2022 GRID\u00A78] \u00A77Towers: " + towerStr
                        + " \u00A78| \u00A77Blood Moon: " + bmStr;
            }
            default -> {
                SupplyRadioMerchant.BioSurgeInfo surge = SupplyRadioMerchant.getDailyBioSurge();
                if (surge == null) {
                    yield TRANSMISSIONS[transmissionCursor % TRANSMISSIONS.length];
                }
                yield "\u00A78[\u00A7d\uD83D\uDCFB DISPATCH \u2022 BIO-SURGE\u00A78] \u00A77Today's \u00A7a+"
                        + surge.bonusPct() + "% RC\u00A77 Spore bonus: \u00A7e" + surge.displayName()
                        + " \u00A78| \u00A77Sell on Supply Radio \u00A7fCh.6 (111.4 MHz)";
            }
        };
    }

    private static int computeSatPercent(CommunitySavedData data) {
        int hT = BallisticsConfig.SAT_HULL_TARGET.get();
        int aT = BallisticsConfig.SAT_AVIONICS_TARGET.get();
        int fT = BallisticsConfig.SAT_FUEL_TARGET.get();
        int bT = BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get();
        int cT = BallisticsConfig.SAT_CASH_STACKS_TARGET.get();
        int cur = Math.min(hT, data.getSatHull()) + Math.min(aT, data.getSatAvionics())
                + Math.min(fT, data.getSatFuel()) + Math.min(bT, data.getSatBioSamples())
                + Math.min(cT, data.getSatCashStacks());
        int max = hT + aT + fT + bT + cT;
        return max > 0 ? (cur * 100) / max : 100;
    }

    private static int computeRelayPercent(CommunitySavedData data) {
        int hT = BallisticsConfig.RELAY_HULL_TARGET.get();
        int eT = BallisticsConfig.RELAY_ELECTRONICS_TARGET.get();
        int fT = BallisticsConfig.RELAY_FUEL_TARGET.get();
        int cT = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get();
        int cur = Math.min(hT, data.getRelayHull()) + Math.min(eT, data.getRelayElectronics())
                + Math.min(fT, data.getRelayFuel()) + Math.min(cT, data.getRelayCashStacks());
        int max = hT + eT + fT + cT;
        return max > 0 ? (cur * 100) / max : 100;
    }

    private static String formatBloodMoonCountdown() {
        if (!BallisticsConfig.ENABLE_BLOODMOON.get()) return "\u00A78Disabled";
        ZonedDateTime now = BloodMoonHandler.getLocalNow();
        if (BloodMoonHandler.isInWindow(now)) return "\u00A74\u00A7lACTIVE NOW!";
        DayOfWeek targetDay = DayOfWeek.of(BallisticsConfig.BLOODMOON_DAY_OF_WEEK.get());
        int startHour = BallisticsConfig.BLOODMOON_START_HOUR.get();
        ZonedDateTime next = now.with(TemporalAdjusters.nextOrSame(targetDay))
                .withHour(startHour).withMinute(0).withSecond(0).withNano(0);
        if (!next.isAfter(now)) {
            next = next.plusWeeks(1);
        }
        Duration dur = Duration.between(now, next);
        long totalMin = Math.max(1L, dur.toMinutes());
        long days = totalMin / (24L * 60L);
        long hours = (totalMin % (24L * 60L)) / 60L;
        long mins = totalMin % 60L;
        if (days > 0) return "\u00A7e" + days + "d " + hours + "h";
        return "\u00A7c" + hours + "h " + mins + "m";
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
                                Component.literal("\u00A76\u2605 [First-Kill Bounty] Awarded \u00A7f" + share + " Credit Bundles\u00A76!"),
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
