package com.undeadrealm.ballistics;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Server-safe pure view rows for native tablet Support sub-pages:
 * - Page 6: Black Market Orbital Relay
 * - Page 7: Orbital Bio-Satellite
 * - Page 8: Weekly Shared Community Goal
 */
public final class SupportPanels {
    private static final int PROTO_WORLD_THRESHOLD = 3;

    private SupportPanels() {
    }

    public static void fill(List<String[]> rows, ServerPlayer p, int page) {
        if (rows == null || p == null) return;
        if (page < 6 || page > 8) return;

        MinecraftServer server = p.serverLevel().getServer();
        if (server == null) return;

        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        switch (page) {
            case 6 -> fillOrbitalRelay(rows, p, data);
            case 7 -> fillBioSatellite(rows, data);
            case 8 -> fillWeeklyGoal(rows, p, data);
            default -> {
            }
        }
    }

    private static void fillOrbitalRelay(List<String[]> rows, ServerPlayer p, CommunitySavedData data) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_ORBITAL_RELAY.get()) {
            info(rows, "Orbital Relay: Disabled in config");
            row(rows, "Back to Support", "squad view 5");
            return;
        }

        boolean unlocked = data.isRelayUnlocked();
        int pct = BioSatelliteHandler.getRelayPercent(data);
        int hullTarget = BallisticsConfig.RELAY_HULL_TARGET.get();
        int elecTarget = BallisticsConfig.RELAY_ELECTRONICS_TARGET.get();
        int fuelTarget = BallisticsConfig.RELAY_FUEL_TARGET.get();
        int cashTarget = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get();
        int radioDiscount = BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get();
        int buybackBonus = BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get();
        int resupplyHours = BallisticsConfig.RELAY_RESUPPLY_COOLDOWN_HOURS.get();

        info(rows, "Orbital Relay: " + (unlocked ? "ONLINE (100%)" : pct + "% built"));
        info(rows, "Frame (Steel/Brass/Plate): " + progress(data.getRelayHull(), hullTarget));
        info(rows, "Transceivers (Circuit/Mech/Tube): " + progress(data.getRelayElectronics(), elecTarget));
        info(rows, "Fuel (Diesel/Gas Bucket): " + progress(data.getRelayFuel(), fuelTarget));
        info(rows, "Uplink Fund (Credit Bundles): " + progress(data.getRelayCashStacks(), cashTarget));
        info(rows, (unlocked ? "Active Perks: -" : "Unlocks: -")
                + radioDiscount + "% Radio Buy, +" + buybackBonus + "% Gun Sell");

        if (unlocked) {
            long now = System.currentTimeMillis();
            long cdMs = resupplyHours * 3_600_000L;
            long last = data.getLastResupplyMs(p.getUUID().toString());
            long elapsed = now - last;
            String resupplyState = (last > 0L && elapsed >= 0L && elapsed < cdMs)
                    ? CommTowerHandler.formatDurationShort(cdMs - elapsed) + " left"
                    : "Ready (/resupply)";
            info(rows, "Daily /resupply (" + resupplyHours + "h cd): " + resupplyState);
        } else {
            info(rows, "Unlocks: Daily /resupply (" + resupplyHours + "h cooldown)");
        }

        if (!data.getRelayContributors().isEmpty()) {
            info(rows, "Top Donors: " + formatTop(data.getRelayContributors()));
        }
        if (!unlocked) {
            row(rows, "Donate Held Material (9 RC = 1 Bundle)", "!squad donate relay");
        }
        row(rows, "Back to Support", "squad view 5");
    }

    private static void fillBioSatellite(List<String[]> rows, CommunitySavedData data) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_BIO_SATELLITE.get()) {
            info(rows, "Bio-Satellite: Disabled in config");
            row(rows, "Back to Support", "squad view 5");
            return;
        }

        boolean unlocked = data.isSatelliteUnlocked();
        int pct = BioSatelliteHandler.getSatellitePercent(data);
        int hullTarget = BallisticsConfig.SAT_HULL_TARGET.get();
        int avionicsTarget = BallisticsConfig.SAT_AVIONICS_TARGET.get();
        int fuelTarget = BallisticsConfig.SAT_FUEL_TARGET.get();
        int bioTarget = BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get();
        int cashTarget = BallisticsConfig.SAT_CASH_STACKS_TARGET.get();
        int scanCd = BallisticsConfig.SAT_SCAN_COOLDOWN_SECONDS.get();
        int towerScanCd = Math.min(scanCd, 10);
        int sweepMinutes = Math.max(5, BallisticsConfig.SAT_HOURLY_BROADCAST_MINUTES.get());

        info(rows, "Bio-Satellite: " + (unlocked ? "ONLINE (100%)" : pct + "% built"));
        info(rows, "Hull (Steel/Plate/Sheet): " + progress(data.getSatHull(), hullTarget));
        info(rows, "Avionics (Circuit/Mech/Tube): " + progress(data.getSatAvionics(), avionicsTarget));
        info(rows, "Propellant (Diesel/Gas Bucket): " + progress(data.getSatFuel(), fuelTarget));
        info(rows, "Bio-Sensors (Spore Organs): " + progress(data.getSatBioSamples(), bioTarget));
        info(rows, "Launch Fund (Credit Bundles): " + progress(data.getSatCashStacks(), cashTarget));

        if (unlocked) {
            if (data.getLastSweepInfected() >= 0) {
                info(rows, "Last Sweep: " + data.getLastSweepInfected() + " Bio, " + data.getLastSweepMounds() + " Mounds");
                info(rows, "Hiveminds: " + data.getLastSweepHiveminds() + "/" + PROTO_WORLD_THRESHOLD + " (Transform at " + PROTO_WORLD_THRESHOLD + ")");
            } else {
                info(rows, "Last Sweep: Pending first orbital sweep");
            }
            info(rows, "Auto Sweep: " + sweepMinutes + "m | Scan CD: " + scanCd + "s (" + towerScanCd + "s Tower)");
        } else {
            info(rows, "Unlocks: Spore Telemetry, " + sweepMinutes + "m Sweeps, Tower Link");
            info(rows, "Scan CD: " + scanCd + "s (" + towerScanCd + "s in Online Tower)");
        }

        if (!data.getSatContributors().isEmpty()) {
            info(rows, "Top Donors: " + formatTop(data.getSatContributors()));
        }
        if (!unlocked) {
            row(rows, "Donate Held Material (9 RC = 1 Bundle)", "!squad donate satellite");
        }
        row(rows, "Back to Support", "squad view 5");
    }

    private static void fillWeeklyGoal(List<String[]> rows, ServerPlayer p, CommunitySavedData data) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMMUNITY_GOALS.get()) {
            info(rows, "Weekly Goal: Disabled in config");
            row(rows, "Back to Support", "squad view 5");
            return;
        }

        CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
        int target = CommunityGoalHandler.getActiveTarget(data);
        int minShare = Math.max(1, target / 20);
        int chapter = data.getChapter();
        int playerShare = data.getGoalContributions().getOrDefault(p.getGameProfile().getName(), 0);

        info(rows, "Weekly Goal: " + goal.title() + " (" + (goal.isSupplyDrive() ? "Supply Drive" : "Combat Purge") + ")");
        info(rows, "Progress: " + progress(data.getGoalProgress(), target));
        info(rows, goalObjective(goal));
        info(rows, "Chapter " + chapter + " (" + chapterName(chapter) + ") | Completed: " + data.getGoalsCompleted());

        if (BallisticsConfig.AUTO_ADVANCE_CHAPTERS.get() && goal.unlockChapter() > chapter) {
            info(rows, "Unlocks: Chapter " + goal.unlockChapter() + " (" + chapterName(goal.unlockChapter()) + ")");
        }

        info(rows, "Your Share: " + playerShare + "/" + minShare
                + (playerShare >= minShare ? " (Crate Qualified)" : " (5% for Crate)"));

        if (data.isRadioDiscountActive()) {
            long remMs = Math.max(0L, data.getRadioDiscountUntilMs() - System.currentTimeMillis());
            info(rows, "Radio Sale: -20% Active (" + CommTowerHandler.formatDurationShort(remMs) + " left)");
        } else {
            info(rows, "Reward: 24h -20% Radio Sale + Milestone Crate");
        }

        if (!data.getGoalContributions().isEmpty()) {
            info(rows, "Top Contributors: " + formatTop(data.getGoalContributions()));
        }
        if (goal.isSupplyDrive()) {
            row(rows, "Donate Held Material", "!squad donate goal");
        }
        row(rows, "Back to Support", "squad view 5");
    }

    private static String goalObjective(CommunityGoalHandler.GoalDef goal) {
        return switch (goal.kind()) {
            case DRIVE_METALS -> "Accepts: Steel or Brass Ingots";
            case DRIVE_FUEL_MEDS -> "Accepts: Oil/Diesel/Gas Buckets or Medkits";
            case SPORE_ELITES -> "Target: Spore Hypers, Experiments & Organoids";
            case SPORE_ALL, SPORE_LARGE -> "Target: Spore Infected across the realm";
        };
    }

    private static String chapterName(int chapter) {
        return switch (chapter) {
            case 1 -> "Outbreak";
            case 2 -> "Escalation";
            case 3 -> "Total War";
            default -> "Chapter " + chapter;
        };
    }

    private static String progress(int current, int target) {
        int clamped = Math.max(0, Math.min(target, current));
        int pct = target > 0 ? (clamped * 100) / target : 100;
        return clamped + "/" + target + " (" + pct + "%)";
    }

    private static String formatTop(Map<String, Integer> map) {
        List<Map.Entry<String, Integer>> top = map.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3)
                .toList();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < top.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(top.get(i).getKey()).append(" (").append(top.get(i).getValue()).append(")");
        }
        return sb.toString();
    }

    private static void info(List<String[]> rows, String label) {
        rows.add(new String[]{label, ""});
    }

    private static void row(List<String[]> rows, String label, String action) {
        rows.add(new String[]{label, action});
    }
}
