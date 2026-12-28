package com.undeadrealm.ballistics;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Rotating Weekly Shared Community Goals:
 * Alternates between Combat Purges (Spore infected / Tier 2-3 elites) and
 * Industrial Supply Drives (Steel/Brass ingots, Oil/Fuel buckets, Medical Kits).
 * Completing a goal unlocks Server Chapters (1->2->3), activates a 24h 20%
 * Supply Radio discount, and awards Milestone Crates to every >=5% contributor
 * (queued cleanly for offline contributors).
 */
public final class CommunityGoalHandler {
    private static final long DISCOUNT_DURATION_MS = 24L * 60L * 60L * 1000L;
    private static final Random RNG = new Random();

    private static final TagKey<Item> TAG_STEEL_INGOT = itemTag("c", "ingots/steel");
    private static final TagKey<Item> TAG_BRASS_INGOT = itemTag("c", "ingots/brass");
    private static final TagKey<Item> TAG_CRUDE_BUCKET = itemTag("c", "buckets/crude_oil");
    private static final TagKey<Item> TAG_DIESEL_BUCKET = itemTag("c", "buckets/diesel");
    private static final TagKey<Item> TAG_GASOLINE_BUCKET = itemTag("c", "buckets/gasoline");

    static final List<String> MID_ATTACHMENTS = List.of(
            "tacz:grip_vertical_military", "tacz:grip_td",
            "tacz:sight_coyote", "tacz:sight_t2",
            "tacz:extended_mag_1", "tacz:stock_moe"
    );
    static final List<String> HIGH_ATTACHMENTS = List.of(
            "tacz:scope_acog_ta31", "tacz:scope_lpvo_1_6",
            "tacz:stock_sba3", "tacz:muzzle_silencer_wraith",
            "tacz:muzzle_silencer_phantom_s1", "tacz:muzzle_silencer_mirage",
            "tacz:ammo_mod_fmj", "tacz:ammo_mod_hp", "tacz:ammo_mod_he", "tacz:ammo_mod_i"
    );

    public enum GoalKind {
        SPORE_ALL,
        DRIVE_METALS,
        SPORE_ELITES,
        DRIVE_FUEL_MEDS,
        SPORE_LARGE
    }

    public record GoalDef(String id, String title, String description, boolean isSupplyDrive, int baseTarget, int unlockChapter, GoalKind kind) {}

    private static final List<GoalDef> GOALS = List.of(
            new GoalDef("outbreak_purge", "Outbreak Purge", "Eliminate Spore Infected across the realm", false, 250, 2, GoalKind.SPORE_ALL),
            new GoalDef("industrial_drive", "Industrial Supply Drive", "Donate Steel or Brass Ingots via /goal donate", true, 64, 3, GoalKind.DRIVE_METALS),
            new GoalDef("elite_hunt", "Elite Bio-Hunt", "Eliminate Spore Hypers, Experiments & Organoids", false, 20, 0, GoalKind.SPORE_ELITES),
            new GoalDef("fuel_meds_drive", "Fuel & Medical Drive", "Donate Oil/Diesel/Gasoline Buckets or Medkits via /goal donate", true, 32, 0, GoalKind.DRIVE_FUEL_MEDS),
            new GoalDef("hivemind_purge", "Hivemind Purge", "Eliminate Spore Infected to push back the hive", false, 500, 0, GoalKind.SPORE_LARGE)
    );

    private static TagKey<Item> itemTag(String ns, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    public static GoalDef getActiveGoal(CommunitySavedData data) {
        int idx = Math.floorMod(data.getGoalIndex(), GOALS.size());
        return GOALS.get(idx);
    }

    public static int getActiveTarget(CommunitySavedData data) {
        GoalDef def = getActiveGoal(data);
        int cycle = data.getGoalIndex() / GOALS.size();
        return def.baseTarget() + (cycle * Math.max(1, def.baseTarget() / 2));
    }

    // =========================================================================
    // Combat Purge Progress
    // =========================================================================
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMMUNITY_GOALS.get()) return;
        Entity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof ServerPlayer killer)) return;

        MinecraftServer server = level.getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        GoalDef goal = getActiveGoal(data);
        if (goal.isSupplyDrive()) return;

        boolean matches = switch (goal.kind()) {
            case SPORE_ALL, SPORE_LARGE -> BallisticsHandler.isSporeMob(victim);
            case SPORE_ELITES -> {
                int tier = BallisticsHandler.resolveMobTier(victim);
                yield BallisticsHandler.isSporeMob(victim) && tier >= 2;
            }
            default -> false;
        };
        if (!matches) return;

        addProgressAndCheck(server, data, killer.getGameProfile().getName(), killer.getUUID().toString(), 1, killer);
    }

    // =========================================================================
    // Offline Milestone Crate Delivery
    // =========================================================================
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel overworld = player.serverLevel().getServer().overworld();
        CommunitySavedData data = CommunitySavedData.get(overworld);
        int pending = data.consumePendingGoalRewards(player.getUUID().toString());
        if (pending > 0) {
            for (int i = 0; i < pending; i++) {
                giveMilestoneCrate(player);
            }
            player.displayClientMessage(
                    Component.literal("\u00A7a\u2605 [Community Goal] Delivered \u00A7f" + pending + "x Milestone Crate(s)\u00A7a earned while you were offline!"),
                    false
            );
        }
    }

    // =========================================================================
    // Supply Drive Donation (/goal donate)
    // =========================================================================
    public static int donateHeldItem(ServerPlayer player) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_COMMUNITY_GOALS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Community Goal] Community Goals are disabled."), false);
            return 0;
        }
        MinecraftServer server = player.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        GoalDef goal = getActiveGoal(data);
        if (!goal.isSupplyDrive()) {
            player.displayClientMessage(
                    Component.literal("\u00A7e[Community Goal] The current goal (\u00A7f" + goal.title() + "\u00A7e) is a Combat Purge, not a Supply Drive."),
                    false
            );
            return 0;
        }

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !matchesSupplyDrive(held, goal.kind())) {
            String need = goal.kind() == GoalKind.DRIVE_METALS
                    ? "Steel or Brass Ingots"
                    : "Oil/Diesel/Gasoline Buckets or SuperbWarfare Medkits";
            player.displayClientMessage(
                    Component.literal("\u00A7c[Community Goal] Hold \u00A7f" + need + " \u00A7cin your main hand to donate."),
                    false
            );
            return 0;
        }

        int target = getActiveTarget(data);
        int remaining = Math.max(1, target - data.getGoalProgress());
        int donate = Math.min(held.getCount(), remaining);
        String itemName = held.getHoverName().getString();
        boolean returnsBucket = isFuelOrOilBucket(held);
        held.shrink(donate);
        if (returnsBucket) {
            giveOrDrop(player, new ItemStack(Items.BUCKET, donate));
        }
        player.inventoryMenu.broadcastChanges();

        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A7b\u2726 [Supply Drive] \u00A7f" + player.getGameProfile().getName()
                        + " \u00A77donated \u00A7a" + donate + "x " + itemName
                        + " \u00A77(" + Math.min(target, data.getGoalProgress() + donate) + "/" + target + ")"),
                false
        );
        addProgressAndCheck(server, data, player.getGameProfile().getName(), player.getUUID().toString(), donate, player);
        return donate;
    }

    private static boolean isFuelOrOilBucket(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (BioSatelliteHandler.isRefinedFuelBucket(stack) || stack.is(TAG_CRUDE_BUCKET)) {
            return true;
        }
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (rl == null) return false;
        String id = rl.toString();
        return "tfmg:crude_oil_bucket".equals(id) || "immersivepetroleum:crudeoil_bucket".equals(id);
    }

    private static boolean matchesSupplyDrive(ItemStack stack, GoalKind kind) {
        if (kind == GoalKind.DRIVE_METALS) {
            return stack.is(TAG_STEEL_INGOT) || stack.is(TAG_BRASS_INGOT);
        }
        if (kind == GoalKind.DRIVE_FUEL_MEDS) {
            if (isFuelOrOilBucket(stack)) {
                return true;
            }
            ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return rl != null && "superbwarfare:medical_kit".equals(rl.toString());
        }
        return false;
    }

    // =========================================================================
    // Progress, Completion & Rewards
    // =========================================================================
    private static void addProgressAndCheck(
            MinecraftServer server,
            CommunitySavedData data,
            String playerName,
            String playerUuid,
            int amount,
            ServerPlayer actor
    ) {
        int target = getActiveTarget(data);
        int before = data.getGoalProgress();
        data.addGoalProgress(playerName, playerUuid, amount);
        int after = data.getGoalProgress();

        if (after >= target) {
            completeCurrentGoal(server, data);
            return;
        }

        // Notify every 25% server milestone
        int prevQ = (before * 4) / target;
        int newQ = (after * 4) / target;
        if (newQ > prevQ) {
            GoalDef goal = getActiveGoal(data);
            server.getPlayerList().broadcastSystemMessage(
                    Component.literal("\u00A76[Community Goal] \u00A7f" + goal.title()
                            + " \u00A77reached \u00A7e" + (newQ * 25) + "% \u00A77(" + after + "/" + target + ")!"),
                    false
            );
        } else if (actor != null) {
            actor.displayClientMessage(
                    Component.literal("\u00A76[Goal] \u00A7f" + after + "/" + target + " \u00A77(" + getActiveGoal(data).title() + ")"),
                    true
            );
        }
    }

    public static void completeCurrentGoal(MinecraftServer server, CommunitySavedData data) {
        GoalDef finished = getActiveGoal(data);
        int target = getActiveTarget(data);
        int minContribution = Math.max(1, target / 20); // >= 5% participation

        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A76\u00A7l\u2605 [COMMUNITY GOAL COMPLETE] \u00A7e" + finished.title()
                        + " \u00A7aCOMPLETE! \u00A7f24h -20% Supply Radio Discount active!"),
                false
        );
        TacticalUi.broadcastTitle(server,
                "\u00A76\u00A7l\u2605 GOAL COMPLETE!",
                "\u00A7a" + finished.title() + " \u00A78\u2022 \u00A7e24h -20% Radio Sale!");

        // Unlock Server Chapter if linked
        if (BallisticsConfig.AUTO_ADVANCE_CHAPTERS.get()
                && finished.unlockChapter() > 0
                && finished.unlockChapter() > data.getChapter()) {
            data.setChapter(finished.unlockChapter());
            String name = finished.unlockChapter() == 2 ? "Escalation" : "Total War";
            server.getPlayerList().broadcastSystemMessage(
                    Component.literal("\u00A7b\u00A7l\u2726 [CHAPTER " + finished.unlockChapter() + " UNLOCKED: " + name.toUpperCase()
                            + "] \u00A77New Supply Radio tiers are now online!"),
                    false
            );
        }

        data.setRadioDiscountUntilMs(System.currentTimeMillis() + DISCOUNT_DURATION_MS);

        // Distribute Milestone Crates to all >=5% contributors
        int rewarded = 0;
        for (Map.Entry<String, Integer> entry : data.getGoalContributions().entrySet()) {
            if (entry.getValue() < minContribution) continue;
            String name = entry.getKey();
            String uuidStr = data.getContributorUuid(name);
            ServerPlayer online = null;
            if (uuidStr != null && !uuidStr.isBlank()) {
                try {
                    online = server.getPlayerList().getPlayer(UUID.fromString(uuidStr));
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (online != null) {
                giveMilestoneCrate(online);
                online.displayClientMessage(
                        Component.literal("\u00A7a\u2605 [Milestone Crate] Awarded \u00A7f3 Credit Bundles + 1 Attachment\u00A7a for contributing " + entry.getValue() + "!"),
                        false
                );
            } else if (uuidStr != null && !uuidStr.isBlank()) {
                data.queueGoalReward(uuidStr, 1);
            }
            rewarded++;
        }

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.25f);
        }

        data.advanceGoal();
        GoalDef next = getActiveGoal(data);
        int nextTarget = getActiveTarget(data);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("\u00A7e[Next Community Goal] \u00A7f" + next.title()
                        + " \u00A77\u2014 " + next.description() + " (0/" + nextTarget + ") \u00A78[Rewarded " + rewarded + " survivor(s)]"),
                false
        );
    }

    private static void giveMilestoneCrate(ServerPlayer player) {
        giveOrDrop(player, new ItemStack(ModItems.CASH_BUNDLE.get(), 3));
        List<String> pool = RNG.nextBoolean() ? MID_ATTACHMENTS : HIGH_ATTACHMENTS;
        ItemStack att = TieredLootModifier.createAttachment(pool.get(RNG.nextInt(pool.size())));
        giveOrDrop(player, att);
    }

    static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    // =========================================================================
    // Status & Admin Helpers
    // =========================================================================
    public static String formatGoalStatus(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        GoalDef goal = getActiveGoal(data);
        int target = getActiveTarget(data);
        int progress = Math.min(target, data.getGoalProgress());
        int pct = target > 0 ? (progress * 100) / target : 0;
        int filled = Math.max(0, Math.min(10, pct / 10));
        String bar = "\u00A7a" + "\u2588".repeat(filled) + "\u00A78" + "\u2591".repeat(10 - filled);

        StringBuilder sb = new StringBuilder();
        sb.append("\u00A76\u2605 [COMMUNITY GOAL] \u00A7f").append(goal.title())
                .append(" \u00A78[Ch.").append(data.getChapter()).append("]\n")
                .append("\u00A77  ").append(goal.description()).append("\n")
                .append("  ").append(bar).append(" \u00A7f").append(progress).append("/").append(target)
                .append(" \u00A77(").append(pct).append("%)");
        if (data.isRadioDiscountActive()) {
            long hrsLeft = Math.max(1L, (data.getRadioDiscountUntilMs() - System.currentTimeMillis()) / 3_600_000L);
            sb.append(" \u00A7a\u2605 -20% Radio Sale (").append(hrsLeft).append("h left)");
        }

        List<Map.Entry<String, Integer>> top = data.getGoalContributions().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3)
                .toList();
        if (!top.isEmpty()) {
            sb.append("\n\u00A77  Top Contributors: ");
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append("\u00A7f").append(top.get(i).getKey()).append("\u00A77 (").append(top.get(i).getValue()).append(")");
            }
        }
        return sb.toString();
    }

    public static Component buildGoalPanel(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        GoalDef goal = getActiveGoal(data);
        int target = getActiveTarget(data);
        int progress = Math.min(target, data.getGoalProgress());

        MutableComponent m = TacticalUi.header("\u00A76", "\u2605", "COMMUNITY GOAL",
                "\u00A7bCh." + data.getChapter() + (goal.isSupplyDrive() ? " \u00A78\u2022 \u00A7eSUPPLY DRIVE" : " \u00A78\u2022 \u00A7cPURGE"));
        m.append(TacticalUi.line("\u00A7f\u00A7l" + goal.title()));
        m.append(TacticalUi.line("\u00A77" + goal.description()));
        m.append(TacticalUi.line(TacticalUi.progressBar(progress, target, 12)));
        if (data.isRadioDiscountActive()) {
            long hrsLeft = Math.max(1L, (data.getRadioDiscountUntilMs() - System.currentTimeMillis()) / 3_600_000L);
            m.append(TacticalUi.line("\u00A7a\u2605 Active Perk: -20% Supply Radio Sale (" + hrsLeft + "h left)"));
        }
        List<Map.Entry<String, Integer>> top = data.getGoalContributions().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3)
                .toList();
        if (!top.isEmpty()) {
            StringBuilder c = new StringBuilder("\u00A77Top Contributors: ");
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) c.append("\u00A78, ");
                c.append("\u00A7f").append(top.get(i).getKey()).append("\u00A77 (").append(top.get(i).getValue()).append(")");
            }
            m.append(TacticalUi.line(c.toString()));
        }
        m.append(TacticalUi.actionBar(
                goal.isSupplyDrive() ? TacticalUi.runBtn("+ Donate Held", ChatFormatting.GREEN, "/goal donate", "Donate item held in your main hand") : null,
                TacticalUi.runBtn("\uD83C\uDFC6 Hall of Fame", ChatFormatting.GOLD, "/realmhall", "View server Hall of Fame"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI"),
                TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View unified server sitrep")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    public static void adminAddProgress(MinecraftServer server, int amount) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        addProgressAndCheck(server, data, "Admin", "", amount, null);
    }

    public static void adminNextGoal(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        data.skipGoalWithoutReward();
    }

    public static ItemStack getOptionalItem(String id, int count) {
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id));
        if (opt.isPresent() && opt.get() != Items.AIR) {
            return new ItemStack(opt.get(), count);
        }
        return ItemStack.EMPTY;
    }
}
