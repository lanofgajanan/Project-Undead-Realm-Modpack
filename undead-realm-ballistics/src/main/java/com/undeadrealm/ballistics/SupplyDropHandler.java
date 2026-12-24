package com.undeadrealm.ballistics;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure server-side coordinate-selectable Orbital Supply Drops (/supplydrop, /drop):
 * - Normal Drop (default 10 Cash Stacks): Safe gear crate, ZERO Spore mobs.
 * - Super Drop  (default 15 Cash Stacks): Elite T3/T4 gear + rare ammo mod, guarded by Spore ambush.
 * - Zero new blocks/items, zero client classes, safe surface placement (never overwrites player blocks).
 */
public final class SupplyDropHandler {
    private static final Random RNG = new Random();
    private static final DustParticleOptions GREEN_FLARE = new DustParticleOptions(new Vector3f(0.15f, 1.0f, 0.25f), 2.4f);
    private static final DustParticleOptions SUPER_FLARE = new DustParticleOptions(new Vector3f(1.0f, 0.25f, 0.1f), 2.8f);
    private static final DustParticleOptions GOLD_FLARE = new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.15f), 2.4f);

    private record GunSpec(String gunId, String ammoId, String fireMode, int magSize) {}

    private static final List<GunSpec> NORMAL_GUNS = List.of(
            new GunSpec("tacz:hk_mp5a5", "tacz:9mm", "AUTO", 30),
            new GunSpec("tacz:ump45", "tacz:45acp", "AUTO", 25),
            new GunSpec("tacz:vector45", "tacz:45acp", "AUTO", 25),
            new GunSpec("tacz:m870", "tacz:12g", "SEMI", 6),
            new GunSpec("tacz:spas_12", "tacz:12g", "SEMI", 8),
            new GunSpec("tacz:m1014", "tacz:12g", "SEMI", 7),
            new GunSpec("tacz:p90", "tacz:57x28", "AUTO", 50),
            new GunSpec("tacz:ak47", "tacz:762x39", "AUTO", 30),
            new GunSpec("tacz:ak74m", "tacz:545x39", "AUTO", 30),
            new GunSpec("tacz:m4a1", "tacz:556x45", "AUTO", 30),
            new GunSpec("tacz:hk416d", "tacz:556x45", "AUTO", 30),
            new GunSpec("tacz:scar_l", "tacz:556x45", "AUTO", 30),
            new GunSpec("tacz:aug", "tacz:556x45", "AUTO", 30),
            new GunSpec("tacz:g36k", "tacz:556x45", "AUTO", 30)
    );

    private static final List<GunSpec> SUPER_PRIMARY_GUNS = List.of(
            new GunSpec("tacz:scar_h", "tacz:308", "AUTO", 20),
            new GunSpec("tacz:fn_fal", "tacz:308", "AUTO", 20),
            new GunSpec("tacz:hk_g3", "tacz:308", "AUTO", 20),
            new GunSpec("tacz:qbz_191", "tacz:58x42", "AUTO", 30),
            new GunSpec("tacz:mk14", "tacz:308", "SEMI", 20),
            new GunSpec("tacz:scar_mk20", "tacz:308", "SEMI", 20),
            new GunSpec("tacz:svd", "tacz:762x54", "SEMI", 10),
            new GunSpec("tacz:hcar", "tacz:30_06", "AUTO", 20),
            new GunSpec("tacz:fn_evolys", "tacz:556x45", "AUTO", 100),
            new GunSpec("tacz:taurus500", "tacz:500mag", "SEMI", 5),
            new GunSpec("tacz:ak12", "tacz:545x39", "AUTO", 30),
            new GunSpec("tacz:m4a1", "tacz:556x45", "AUTO", 30),
            new GunSpec("tacz:hk416d", "tacz:556x45", "AUTO", 30)
    );

    private static final List<GunSpec> SUPER_SECONDARY_GUNS = List.of(
            new GunSpec("tacz:hk_mp5a5", "tacz:9mm", "AUTO", 30),
            new GunSpec("tacz:p90", "tacz:57x28", "AUTO", 50),
            new GunSpec("tacz:vector45", "tacz:45acp", "AUTO", 25),
            new GunSpec("tacz:spas_12", "tacz:12g", "SEMI", 8),
            new GunSpec("tacz:m1014", "tacz:12g", "SEMI", 7),
            new GunSpec("tacz:deagle", "tacz:50ae", "SEMI", 7),
            new GunSpec("tacz:ak47", "tacz:762x39", "AUTO", 30)
    );

    private static final List<String> NORMAL_ATTACHMENTS = List.of(
            "tacz:grip_vertical_military", "tacz:grip_vertical_talon", "tacz:grip_td",
            "tacz:sight_coyote", "tacz:sight_t1", "tacz:sight_t2",
            "tacz:scope_acog_ta31", "tacz:scope_lpvo_1_6", "tacz:stock_moe",
            "tacz:stock_sba3", "tacz:extended_mag_1"
    );

    private static final List<String> SUPER_AMMO_MODS = List.of(
            "tacz:ammo_mod_fmj", "tacz:ammo_mod_hp", "tacz:ammo_mod_he", "tacz:ammo_mod_i"
    );

    private static final List<String> SUPER_ELITE_ATTACHMENTS = List.of(
            "tacz:muzzle_silencer_wraith", "tacz:muzzle_silencer_phantom_s1", "tacz:muzzle_silencer_mirage",
            "tacz:scope_acog_ta31", "tacz:scope_lpvo_1_6", "tacz:stock_sba3"
    );

    private static final List<String> FALLBACK_AMMO = List.of(
            "tacz:9mm", "tacz:45acp", "tacz:12g", "tacz:556x45", "tacz:762x39", "tacz:545x39"
    );

    private static final List<String> SPORE_REGULAR_POOL = List.of(
            "spore:inf_human", "spore:inf_villager", "spore:inf_pillager",
            "spore:howler", "spore:braiomil", "spore:jagd", "spore:bloater", "spore:scavenger"
    );

    private static final List<String> SPORE_ELITE_POOL = List.of(
            "spore:brute", "spore:knight", "spore:slasher", "spore:volatile",
            "spore:stalker", "spore:leaper", "spore:spitter", "spore:griefer"
    );

    private static final class PendingDrop {
        final UUID callerId;
        final String callerName;
        final boolean isSuper;
        final int targetX;
        final int targetZ;
        final int landingTick;
        final int totalTicks;
        final String preferredAmmoId;
        final int paidCash;
        final boolean adminFree;
        final ServerBossEvent bossBar;
        boolean fiveSecWarned;

        PendingDrop(UUID callerId, String callerName, boolean isSuper, int targetX, int targetZ,
                    int landingTick, int totalTicks, String preferredAmmoId, int paidCash, boolean adminFree) {
            this.callerId = callerId;
            this.callerName = callerName;
            this.isSuper = isSuper;
            this.targetX = targetX;
            this.targetZ = targetZ;
            this.landingTick = landingTick;
            this.totalTicks = Math.max(20, totalTicks);
            this.preferredAmmoId = preferredAmmoId;
            this.paidCash = paidCash;
            this.adminFree = adminFree;
            String title = (isSuper ? "\u00A76\u00A7l\u2708 SUPER DROP" : "\u00A7a\u00A7l\u2708 NORMAL DROP")
                    + " \u00A7e@ (" + targetX + ", " + targetZ + ")";
            this.bossBar = new ServerBossEvent(
                    Component.literal(title),
                    isSuper ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN,
                    BossEvent.BossBarOverlay.NOTCHED_10
            );
        }
    }

    private enum DropModifier {
        STANDARD(35, "Standard Manifest", "\u00A77", 0.0),
        ARMORY_SURPLUS(18, "Armory Surplus", "\u00A7b", 0.10),
        FIELD_HOSPITAL(16, "Field Hospital", "\u00A7a", 0.0),
        ORDNANCE_CACHE(15, "Ordnance Cache", "\u00A7e", 0.0),
        SPEC_OPS_JACKPOT(10, "Spec-Ops Jackpot", "\u00A7d", 0.25),
        ROUGH_REENTRY(6, "Rough Re-entry", "\u00A7c", -0.20);

        final int weight;
        final String label;
        final String color;
        final double chanceDelta;

        DropModifier(int weight, String label, String color, double chanceDelta) {
            this.weight = weight;
            this.label = label;
            this.color = color;
            this.chanceDelta = chanceDelta;
        }
    }

    private static DropModifier rollModifier() {
        if (!BallisticsConfig.SUPPLY_DROP_ENABLE_MODIFIERS.get()) {
            return DropModifier.STANDARD;
        }
        int totalWeight = 0;
        for (DropModifier m : DropModifier.values()) totalWeight += m.weight;
        int r = RNG.nextInt(totalWeight);
        for (DropModifier m : DropModifier.values()) {
            r -= m.weight;
            if (r < 0) return m;
        }
        return DropModifier.STANDARD;
    }

    private static boolean roll(double baseChance, double delta) {
        double eff = Math.max(0.05, Math.min(0.98, baseChance + delta));
        return RNG.nextDouble() < eff;
    }

    private static int randBetween(int min, int max) {
        if (max <= min) return min;
        return min + RNG.nextInt(max - min + 1);
    }

    private static final List<PendingDrop> pendingDrops = new ArrayList<>();
    private static final Map<UUID, Long> lastDropMs = new ConcurrentHashMap<>();

    // =========================================================================
    // Public Command API
    // =========================================================================
    public static int requestDrop(ServerPlayer player, boolean isSuper, int targetX, int targetZ) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SUPPLY_DROPS.get()) {
            player.displayClientMessage(Component.literal("\u00A7c[Supply Drop] Supply Drops are disabled in config."), false);
            return 0;
        }

        MinecraftServer server = player.serverLevel().getServer();
        ServerLevel overworld = server.overworld();

        if (player.level().dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.literal("\u00A7c[Supply Drop] Orbital drops can only be called in the Overworld."), false);
            return 0;
        }

        if (!overworld.getWorldBorder().isWithinBounds(targetX, targetZ)) {
            player.displayClientMessage(Component.literal("\u00A7c[Supply Drop] Target coordinates are outside the world border."), false);
            return 0;
        }

        int maxDist = BallisticsConfig.SUPPLY_DROP_MAX_DISTANCE.get();
        double dx = targetX - player.getBlockX();
        double dz = targetZ - player.getBlockZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > maxDist) {
            player.displayClientMessage(Component.literal(
                    "\u00A7c[Supply Drop] Target is too far (\u00A7f" + Math.round(dist) + "m\u00A7c > max \u00A7f" + maxDist + "m\u00A7c)."
            ), false);
            return 0;
        }

        int maxPending = BallisticsConfig.SUPPLY_DROP_MAX_PENDING.get();
        if (pendingDrops.size() >= maxPending) {
            player.displayClientMessage(Component.literal(
                    "\u00A7e[Supply Drop] Airspace full (\u00A7f" + pendingDrops.size() + "/" + maxPending + "\u00A7e inbound). Wait for a crate to land."
            ), false);
            return 0;
        }

        long nowMs = System.currentTimeMillis();
        long cdMs = BallisticsConfig.SUPPLY_DROP_COOLDOWN_SECONDS.get() * 1000L;
        Long prevMs = lastDropMs.get(player.getUUID());
        if (cdMs > 0L && prevMs != null && (nowMs - prevMs) < cdMs) {
            long remSec = Math.max(1L, (cdMs - (nowMs - prevMs)) / 1000L);
            player.displayClientMessage(Component.literal(
                    "\u00A7e[Supply Drop] Orbital launcher recharging (\u00A7f" + formatSeconds(remSec) + "\u00A7e left)."
            ), false);
            return 0;
        }

        int costStacks = isSuper
                ? BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get()
                : BallisticsConfig.SUPPLY_DROP_NORMAL_COST_STACKS.get();
        int costCash = costStacks * 9;
        if (!CommTowerHandler.tryDeductCash(player, costCash)) {
            player.displayClientMessage(Component.literal(
                    "\u00A7c[Supply Drop] Need \u00A7f" + costStacks + " Cash Stacks\u00A7c (" + costCash + " Cash) for a "
                            + (isSuper ? "\u00A76SUPER" : "\u00A7aNORMAL") + "\u00A7c Supply Drop."
            ), false);
            return 0;
        }
        player.inventoryMenu.broadcastChanges();

        String preferredAmmo = detectPreferredAmmo(player);
        int delaySec = BallisticsConfig.SUPPLY_DROP_DELAY_SECONDS.get();
        int totalTicks = delaySec * 20;
        int landingTick = server.getTickCount() + totalTicks;

        PendingDrop drop = new PendingDrop(
                player.getUUID(),
                player.getGameProfile().getName(),
                isSuper,
                targetX,
                targetZ,
                landingTick,
                totalTicks,
                preferredAmmo,
                costCash,
                false
        );
        pendingDrops.add(drop);
        lastDropMs.put(player.getUUID(), nowMs);
        syncDropBossBar(server, drop, totalTicks);

        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, isSuper ? 0.85f : 1.15f);

        String tierLabel = isSuper
                ? "\u00A76\u00A7lSUPER SUPPLY DROP \u00A7c(SPORE AMBUSH EXPECTED!)"
                : "\u00A7a\u00A7lNORMAL SUPPLY DROP \u00A77(Safe — no Spore mobs)";
        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "\u00A78[\u00A76\u2708 AIRDROP INBOUND\u00A78] " + tierLabel
                        + " \u00A77called by \u00A7f" + drop.callerName
                        + " \u00A77@ \u00A7e(" + targetX + ", " + targetZ + ")"
                        + " \u00A78\u2022 \u00A77ETA \u00A7f" + delaySec + "s"
        ), false);
        return 1;
    }

    public static int adminSpawnDrop(MinecraftServer server, ServerPlayer callerOrNull, boolean isSuper, int targetX, int targetZ) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SUPPLY_DROPS.get()) {
            if (callerOrNull != null) {
                callerOrNull.displayClientMessage(Component.literal("\u00A7c[Supply Drop] Supply Drops are disabled in config."), false);
            }
            return 0;
        }
        ServerLevel overworld = server.overworld();
        if (!overworld.getWorldBorder().isWithinBounds(targetX, targetZ)) {
            if (callerOrNull != null) {
                callerOrNull.displayClientMessage(Component.literal("\u00A7c[Supply Drop] Target coordinates are outside the world border."), false);
            }
            return 0;
        }

        String callerName = callerOrNull != null ? callerOrNull.getGameProfile().getName() : "Command";
        UUID callerId = callerOrNull != null ? callerOrNull.getUUID() : null;
        String preferredAmmo = callerOrNull != null ? detectPreferredAmmo(callerOrNull) : null;
        int delaySec = BallisticsConfig.SUPPLY_DROP_DELAY_SECONDS.get();
        int totalTicks = delaySec * 20;
        int landingTick = server.getTickCount() + totalTicks;

        PendingDrop drop = new PendingDrop(
                callerId, callerName, isSuper, targetX, targetZ, landingTick, totalTicks, preferredAmmo, 0, true
        );
        pendingDrops.add(drop);
        syncDropBossBar(server, drop, totalTicks);

        String tierLabel = isSuper
                ? "\u00A76\u00A7lSUPER SUPPLY DROP \u00A7c(SPORE AMBUSH EXPECTED!)"
                : "\u00A7a\u00A7lNORMAL SUPPLY DROP \u00A77(Safe — no Spore mobs)";
        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "\u00A78[\u00A76\u2708 AIRDROP INBOUND\u00A78] " + tierLabel
                        + " \u00A77dispatched by \u00A7f" + callerName
                        + " \u00A77@ \u00A7e(" + targetX + ", " + targetZ + ")"
                        + " \u00A78\u2022 \u00A77ETA \u00A7f" + delaySec + "s"
        ), false);
        return 1;
    }

    public static String formatHelp(ServerPlayer playerOrNull) {
        int norm = BallisticsConfig.SUPPLY_DROP_NORMAL_COST_STACKS.get();
        int sup = BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get();
        int maxDist = BallisticsConfig.SUPPLY_DROP_MAX_DISTANCE.get();
        int mobCount = BallisticsConfig.SUPPLY_DROP_SUPER_MOB_COUNT.get();

        StringBuilder sb = new StringBuilder();
        sb.append("\u00A76\u00A7l\u2708 [ORBITAL SUPPLY DROPS]\n");
        sb.append("\u00A7a  Normal Drop \u00A77(\u00A7f").append(norm).append(" Cash Stacks\u00A77): ")
                .append("Guaranteed loaded T2/T3 gun, ammo, meds & water + chance-based bonus gear & random drop modifier. \u00A7aNO Spore mobs.\n");
        sb.append("\u00A76  Super Drop \u00A77(\u00A7f").append(sup).append(" Cash Stacks\u00A77): ")
                .append("Guaranteed T3/T4 primary, ammo, rare ammo mod, meds & plates + chance-based secondary/C4/steel/fuel & random drop modifier. ")
                .append("\u00A7cSpawns ").append(mobCount).append("+ Spore mobs!\n");
        sb.append("\u00A77  Usage: \u00A7e/supplydrop normal [x z] \u00A77| \u00A7e/supplydrop super [x z] \u00A77| \u00A7e/supplydrop status\n");
        sb.append("\u00A78  (Alias: /drop \u2022 Overworld only \u2022 Max distance: ").append(maxDist).append("m)");
        if (playerOrNull != null) {
            long rem = getCooldownRemainingSeconds(playerOrNull.getUUID());
            if (rem > 0) {
                sb.append("\n\u00A7e  Your cooldown: \u00A7f").append(formatSeconds(rem));
            }
        }
        return sb.toString();
    }

    public static Component buildHelpPanel(ServerPlayer playerOrNull) {
        int norm = BallisticsConfig.SUPPLY_DROP_NORMAL_COST_STACKS.get();
        int sup = BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get();
        int maxDist = BallisticsConfig.SUPPLY_DROP_MAX_DISTANCE.get();
        int mobCount = BallisticsConfig.SUPPLY_DROP_SUPER_MOB_COUNT.get();
        int px = playerOrNull != null ? playerOrNull.getBlockX() : 0;
        int pz = playerOrNull != null ? playerOrNull.getBlockZ() : 0;
        long cd = playerOrNull != null ? getCooldownRemainingSeconds(playerOrNull.getUUID()) : 0L;

        MutableComponent m = TacticalUi.header("\u00A76", "\u2708", "ORBITAL SUPPLY DROPS",
                cd > 0 ? "\u00A7eCD " + formatSeconds(cd) : "\u00A7aREADY");
        m.append(TacticalUi.line("\u00A7a\u25CF Normal \u00A77(\u00A7f" + norm + " Stacks\u00A77): Loaded T2/T3 gun, ammo, meds, water + bonus rolls. \u00A7aSafe (0 Spore)."));
        m.append(TacticalUi.line("\u00A76\u25CF Super \u00A77(\u00A7f" + sup + " Stacks\u00A77): T3/T4 primary, rare ammo mod, heavy meds + bonus rolls. \u00A7c" + mobCount + "+ Spore!"));
        m.append(TacticalUi.line("\u00A78Overworld only \u2022 Max " + maxDist + "m \u2022 6 Random Drop Modifiers \u2022 Auto-refund if blocked"));
        m.append(TacticalUi.actionBar(
                TacticalUi.suggestBtn("\uD83D\uDCE6 Normal @ Here", ChatFormatting.GREEN, "/supplydrop normal " + px + " " + pz, "Pre-fills command for your position (" + norm + " Cash Stacks)"),
                TacticalUi.suggestBtn("\uD83D\uDCCD Normal (X Z)", ChatFormatting.GREEN, "/supplydrop normal ", "Enter custom X Z coordinates"),
                TacticalUi.suggestBtn("\uD83D\uDD25 Super @ Here", ChatFormatting.GOLD, "/supplydrop super " + px + " " + pz, "Pre-fills Super Drop here (" + sup + " Cash Stacks — Spore ambush!)")
        ));
        m.append(Component.literal("\n"));
        m.append(TacticalUi.actionBar(
                TacticalUi.suggestBtn("\uD83D\uDCCD Super (X Z)", ChatFormatting.GOLD, "/supplydrop super ", "Pick open coords away from your base!"),
                TacticalUi.runBtn("\u23F1 Status", ChatFormatting.AQUA, "/supplydrop status", "Check inbound drops & cooldown"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    public static Component buildStatusPanel(ServerPlayer playerOrNull) {
        MutableComponent m = TacticalUi.header("\u00A76", "\u2708", "AIRDROP RADAR STATUS",
                "\u00A7f" + pendingDrops.size() + "/" + BallisticsConfig.SUPPLY_DROP_MAX_PENDING.get() + " INBOUND");
        if (pendingDrops.isEmpty()) {
            m.append(TacticalUi.line("\u00A77No active inbound supply drops right now."));
        } else {
            int curTick = playerOrNull != null ? playerOrNull.serverLevel().getServer().getTickCount() : -1;
            for (PendingDrop d : pendingDrops) {
                String tier = d.isSuper ? "\u00A76SUPER" : "\u00A7aNORMAL";
                String eta = curTick >= 0 ? Math.max(0, (d.landingTick - curTick + 19) / 20) + "s" : "inbound";
                m.append(TacticalUi.line("\u2022 " + tier + " \u00A77@ \u00A7e(" + d.targetX + ", " + d.targetZ + ") \u00A78| \u00A77By: \u00A7f" + d.callerName + " \u00A78| \u00A77ETA: \u00A7f" + eta));
            }
        }
        if (playerOrNull != null) {
            long rem = getCooldownRemainingSeconds(playerOrNull.getUUID());
            m.append(TacticalUi.line("\u00A77Your launcher cooldown: " + (rem > 0 ? "\u00A7e" + formatSeconds(rem) : "\u00A7aReady")));
        }
        m.append(TacticalUi.actionBar(
                TacticalUi.runBtn("\u21BB Refresh", ChatFormatting.AQUA, "/supplydrop status", "Refresh inbound status"),
                TacticalUi.runBtn("\u2708 Drop Menu", ChatFormatting.GOLD, "/supplydrop", "Open drop launcher panel"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.YELLOW, "/hq", "Open Tactical HQ GUI")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    static int getPendingCount() {
        return pendingDrops.size();
    }

    private static void syncDropBossBar(MinecraftServer server, PendingDrop drop, int remainingTicks) {
        float progress = Math.max(0.0f, Math.min(1.0f, (float) remainingTicks / (float) drop.totalTicks));
        int etaSec = Math.max(0, (remainingTicks + 19) / 20);
        String label = (drop.isSuper ? "\u00A76\u00A7l\u2708 SUPER DROP" : "\u00A7a\u00A7l\u2708 NORMAL DROP")
                + " \u00A7e@ (" + drop.targetX + ", " + drop.targetZ + ") \u00A77\u2014 ETA \u00A7f" + etaSec + "s";
        drop.bossBar.setName(Component.literal(label));
        drop.bossBar.setProgress(progress);

        double maxDistSq = 350.0 * 350.0;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            boolean inRange = sp.level().dimension() == Level.OVERWORLD
                    && sp.distanceToSqr(drop.targetX + 0.5, sp.getY(), drop.targetZ + 0.5) <= maxDistSq;
            if (inRange || sp.getUUID().equals(drop.callerId)) {
                drop.bossBar.addPlayer(sp);
            } else {
                drop.bossBar.removePlayer(sp);
            }
        }
    }

    public static String formatStatus(ServerPlayer playerOrNull) {
        StringBuilder sb = new StringBuilder();
        sb.append("\u00A76\u00A7l\u2708 [SUPPLY DROP STATUS]\n");
        if (pendingDrops.isEmpty()) {
            sb.append("\u00A77  No inbound supply drops right now.");
        } else {
            int curTick = playerOrNull != null ? playerOrNull.serverLevel().getServer().getTickCount() : -1;
            sb.append("\u00A77  Inbound (\u00A7f").append(pendingDrops.size()).append("/").append(BallisticsConfig.SUPPLY_DROP_MAX_PENDING.get()).append("\u00A77):");
            for (PendingDrop d : pendingDrops) {
                String tier = d.isSuper ? "\u00A76SUPER" : "\u00A7aNORMAL";
                String eta = curTick >= 0 ? Math.max(0, (d.landingTick - curTick + 19) / 20) + "s" : "inbound";
                sb.append("\n\u00A77    \u2022 ").append(tier).append(" \u00A77@ \u00A7e(").append(d.targetX).append(", ").append(d.targetZ)
                        .append(") \u00A78| \u00A77By: \u00A7f").append(d.callerName).append(" \u00A78| \u00A77ETA: \u00A7f").append(eta);
            }
        }
        if (playerOrNull != null) {
            long rem = getCooldownRemainingSeconds(playerOrNull.getUUID());
            sb.append("\n\u00A77  Your cooldown: ").append(rem > 0 ? "\u00A7e" + formatSeconds(rem) : "\u00A7aReady");
        }
        return sb.toString();
    }

    // =========================================================================
    // Tick & Lifecycle Events
    // =========================================================================
    @SubscribeEvent
    public void onServerTickPost(ServerTickEvent.Post event) {
        if (pendingDrops.isEmpty()) return;
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        int ticks = server.getTickCount();

        Iterator<PendingDrop> it = pendingDrops.iterator();
        while (it.hasNext()) {
            PendingDrop drop = it.next();
            int remaining = drop.landingTick - ticks;

            if (remaining <= 0) {
                it.remove();
                drop.bossBar.removeAllPlayers();
                landDrop(server, drop);
                continue;
            }

            if (ticks % 10 == 0) {
                syncDropBossBar(server, drop, remaining);
            }

            if (remaining <= 100 && !drop.fiveSecWarned) {
                drop.fiveSecWarned = true;
                String tier = drop.isSuper ? "\u00A76SUPER" : "\u00A7aNORMAL";
                server.getPlayerList().broadcastSystemMessage(Component.literal(
                        "\u00A78[\u00A76\u2708 AIRDROP\u00A78] " + tier + " \u00A77touching down in \u00A7e5 seconds \u00A77@ \u00A7e("
                                + drop.targetX + ", " + drop.targetZ + ")\u00A77!"
                ), false);
            }

            if (ticks % 20 == 0) {
                BlockPos checkPos = new BlockPos(drop.targetX, 64, drop.targetZ);
                if (overworld.isLoaded(checkPos)) {
                    int sy = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, drop.targetX, drop.targetZ);
                    if (sy <= overworld.getMinBuildHeight()) sy = 64;
                    DustParticleOptions flare = drop.isSuper ? SUPER_FLARE : GREEN_FLARE;
                    for (int h = 0; h < 20; h += 2) {
                        overworld.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                                drop.targetX + 0.5, sy + 1.0 + h, drop.targetZ + 0.5,
                                2, 0.25, 0.4, 0.25, 0.02);
                        overworld.sendParticles(flare,
                                drop.targetX + 0.5, sy + 1.2 + h, drop.targetZ + 0.5,
                                2, 0.2, 0.35, 0.2, 0.0);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        if (pendingDrops.isEmpty()) return;
        MinecraftServer server = event.getServer();
        List<PendingDrop> flush = new ArrayList<>(pendingDrops);
        pendingDrops.clear();
        for (PendingDrop drop : flush) {
            try {
                drop.bossBar.removeAllPlayers();
                landDrop(server, drop);
            } catch (Throwable t) {
                UndeadRealmBallistics.LOGGER.warn("[SupplyDrop] Failed to flush pending drop at ({}, {}): {}",
                        drop.targetX, drop.targetZ, t.getMessage());
            }
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        for (PendingDrop drop : pendingDrops) {
            drop.bossBar.removeAllPlayers();
        }
        pendingDrops.clear();
        lastDropMs.clear();
    }

    // =========================================================================
    // Touchdown, Safe Placement, Loot & Spore Ambush
    // =========================================================================
    private static void landDrop(MinecraftServer server, PendingDrop drop) {
        ServerLevel overworld = server.overworld();
        BlockPos dropPos = findSafeLandingPos(overworld, drop.targetX, drop.targetZ);
        if (dropPos == null) {
            refundDrop(server, drop, "No safe empty landing spot found near (" + drop.targetX + ", " + drop.targetZ + ").");
            return;
        }

        BlockState barrelState = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        overworld.setBlockAndUpdate(dropPos, barrelState);
        if (!(overworld.getBlockEntity(dropPos) instanceof BarrelBlockEntity barrel)) {
            refundDrop(server, drop, "Failed to create supply crate container.");
            return;
        }

        DropModifier modifier = rollModifier();
        boolean bloodSignal = drop.isSuper && BallisticsConfig.SUPPLY_DROP_ENABLE_MODIFIERS.get() && RNG.nextDouble() < 0.25;

        ItemStack nameStack = new ItemStack(Items.BARREL);
        String baseName = drop.isSuper ? "\u00A76\u00A7lSUPER DROP" : "\u00A7a\u00A7lNormal Drop";
        String modTag = modifier != DropModifier.STANDARD ? " " + modifier.color + "[" + modifier.label + "]" : "";
        nameStack.set(DataComponents.CUSTOM_NAME, Component.literal(baseName + modTag));
        barrel.applyComponentsFromItemStack(nameStack);

        if (drop.isSuper) {
            populateSuperLoot(barrel, modifier, bloodSignal);
        } else {
            populateNormalLoot(barrel, drop.preferredAmmoId, modifier);
        }
        barrel.setChanged();

        // Touchdown effects (zero block damage)
        double cx = dropPos.getX() + 0.5;
        double cy = dropPos.getY() + 0.5;
        double cz = dropPos.getZ() + 0.5;
        overworld.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 1, 0.0, 0.0, 0.0, 0.0);
        overworld.sendParticles(ParticleTypes.FIREWORK, cx, cy + 1.0, cz, 25, 0.8, 1.2, 0.8, 0.15);
        overworld.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy + 1.5, cz, 18, 0.6, 1.5, 0.6, 0.04);
        for (int h = 1; h <= 16; h += 2) {
            overworld.sendParticles(drop.isSuper ? GOLD_FLARE : GREEN_FLARE, cx, cy + h, cz, 3, 0.2, 0.3, 0.2, 0.0);
        }
        overworld.playSound(null, dropPos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.4f, 0.9f);
        overworld.playSound(null, dropPos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2f, drop.isSuper ? 0.85f : 1.25f);

        String coords = "(" + dropPos.getX() + ", " + dropPos.getY() + ", " + dropPos.getZ() + ")";
        String modAnnouncement = " \u00A78| " + modifier.color + "Modifier: " + modifier.label
                + (bloodSignal ? " \u00A74+ Blood Signal (+4 elites, +15% bonus loot)" : "");
        String titleHead = drop.isSuper ? "\u00A76\u00A7l\u2708 SUPER DROP LANDED" : "\u00A7a\u00A7l\u2708 SUPPLY DROP LANDED";
        String titleSub = modifier.color + modifier.label + " \u00A78\u2022 \u00A7f" + coords;
        for (ServerPlayer sp : overworld.players()) {
            if (sp.distanceToSqr(cx, cy, cz) <= 120.0 * 120.0) {
                TacticalUi.sendTitle(sp, titleHead, titleSub, 8, 45, 12);
            }
        }
        if (drop.isSuper) {
            int spawned = spawnSuperSporeAmbush(overworld, dropPos, bloodSignal ? 4 : 0);
            overworld.playSound(null, dropPos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8f, 0.9f);
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "\u00A76\u00A7l\u2708 [SUPER SUPPLY DROP LANDED] \u00A7f" + coords
                            + modAnnouncement
                            + " \u00A78\u2022 \u00A7c" + spawned + " Spore hostiles closing in!"
            ), false);
        } else {
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "\u00A7a\u00A7l\u2708 [NORMAL SUPPLY DROP LANDED] \u00A7f" + coords
                            + modAnnouncement
                            + " \u00A78\u2022 \u00A77Area clear (no Spore mobs)."
            ), false);
        }
    }

    private static BlockPos findSafeLandingPos(ServerLevel level, int centerX, int centerZ) {
        // Radius 0..3 spiral so we never overwrite non-replaceable player blocks
        for (int r = 0; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y <= level.getMinBuildHeight() || y >= level.getMaxBuildHeight() - 1) continue;
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.canBeReplaced()) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private static void refundDrop(MinecraftServer server, PendingDrop drop, String reason) {
        drop.bossBar.removeAllPlayers();
        if (!drop.adminFree && drop.callerId != null && drop.paidCash > 0) {
            lastDropMs.remove(drop.callerId);
            ServerPlayer caller = server.getPlayerList().getPlayer(drop.callerId);
            if (caller != null) {
                SupplyRadioMerchant.payoutCash(caller, drop.paidCash);
                caller.inventoryMenu.broadcastChanges();
                caller.displayClientMessage(Component.literal(
                        "\u00A7c[Supply Drop] Drop cancelled: " + reason + " \u00A7aRefunded " + (drop.paidCash / 9) + " Cash Stacks."
                ), false);
                return;
            }
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "\u00A7c[Supply Drop] Drop cancelled: " + reason
        ), false);
    }

    private static int populateNormalLoot(BarrelBlockEntity barrel, String preferredAmmoId, DropModifier mod) {
        int slot = 0;
        double delta = mod.chanceDelta;
        double ammoMult = (mod == DropModifier.ARMORY_SURPLUS) ? 1.5 : 1.0;

        // Guaranteed core (100%)
        GunSpec gun = pickGunSafe(NORMAL_GUNS, BallisticsConfig.SUPPLY_DROP_NORMAL_COST_STACKS.get() * 9);
        slot = put(barrel, slot, TieredLootModifier.createLoadedGun(gun.gunId(), gun.fireMode(), gun.magSize()));
        slot = put(barrel, slot, TieredLootModifier.createAmmo(gun.ammoId(), (int) Math.round(24 * ammoMult)));
        slot = put(barrel, slot, TieredLootModifier.createAmmo(gun.ammoId(), (int) Math.round(20 * ammoMult)));
        int baseMeds = (mod == DropModifier.FIELD_HOSPITAL) ? 6 : 3;
        slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:medical_kit", baseMeds));
        slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("toughasnails:purified_water_bottle", 3));

        // Chance-based bonus loot (modified by DropModifier)
        if (roll(0.75, delta)) {
            String bonusAmmo = (preferredAmmoId != null && !preferredAmmoId.isBlank())
                    ? preferredAmmoId
                    : FALLBACK_AMMO.get(RNG.nextInt(FALLBACK_AMMO.size()));
            slot = put(barrel, slot, TieredLootModifier.createAmmo(bonusAmmo, (int) Math.round(randBetween(24, 32) * ammoMult)));
        }
        if (mod == DropModifier.ARMORY_SURPLUS || roll(0.70, delta)) {
            String att = NORMAL_ATTACHMENTS.get(RNG.nextInt(NORMAL_ATTACHMENTS.size()));
            slot = put(barrel, slot, TieredLootModifier.createAttachment(att));
        }
        if (roll(0.65, delta)) {
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:armor_plate", randBetween(1, 2)));
        }
        if (mod == DropModifier.FIELD_HOSPITAL || roll(0.60, delta)) {
            int gapples = randBetween(2, 4) * ((mod == DropModifier.FIELD_HOSPITAL) ? 2 : 1);
            slot = put(barrel, slot, new ItemStack(Items.GOLDEN_APPLE, gapples));
        }
        if (mod == DropModifier.FIELD_HOSPITAL) {
            ItemStack pot = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING);
            slot = put(barrel, slot, pot.copy());
            slot = put(barrel, slot, pot);
        }
        if (roll(0.55, delta)) {
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("farmersdelight:steak_and_potatoes", randBetween(4, 8)));
        }
        if (mod == DropModifier.ORDNANCE_CACHE || roll(0.45, delta)) {
            int nades = randBetween(1, 3) + ((mod == DropModifier.ORDNANCE_CACHE) ? 2 : 0);
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:hand_grenade", nades));
        }
        if (mod == DropModifier.ORDNANCE_CACHE || roll(0.40, delta)) {
            int gp = randBetween(12, 20) + ((mod == DropModifier.ORDNANCE_CACHE) ? 12 : 0);
            slot = put(barrel, slot, new ItemStack(Items.GUNPOWDER, gp));
            if (mod == DropModifier.ORDNANCE_CACHE) {
                slot = put(barrel, slot, new ItemStack(Items.TNT, 2));
            }
        }
        if (mod == DropModifier.SPEC_OPS_JACKPOT || roll(0.25, delta)) {
            String eliteAtt = SUPER_ELITE_ATTACHMENTS.get(RNG.nextInt(SUPER_ELITE_ATTACHMENTS.size()));
            slot = put(barrel, slot, TieredLootModifier.createAttachment(eliteAtt));
        }
        return slot;
    }

    private static int populateSuperLoot(BarrelBlockEntity barrel, DropModifier mod, boolean bloodSignal) {
        int slot = 0;
        double delta = mod.chanceDelta + (bloodSignal ? 0.15 : 0.0);
        double ammoMult = (mod == DropModifier.ARMORY_SURPLUS) ? 1.5 : 1.0;

        // Guaranteed core (100%)
        GunSpec primary = pickGunSafe(SUPER_PRIMARY_GUNS, BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get() * 9);
        slot = put(barrel, slot, TieredLootModifier.createLoadedGun(primary.gunId(), primary.fireMode(), primary.magSize()));
        slot = put(barrel, slot, TieredLootModifier.createAmmo(primary.ammoId(), (int) Math.round(32 * ammoMult)));
        slot = put(barrel, slot, TieredLootModifier.createAmmo(primary.ammoId(), (int) Math.round(24 * ammoMult)));

        String ammoMod = SUPER_AMMO_MODS.get(RNG.nextInt(SUPER_AMMO_MODS.size()));
        slot = put(barrel, slot, TieredLootModifier.createAttachment(ammoMod));

        int baseMeds = (mod == DropModifier.FIELD_HOSPITAL) ? 8 : 4;
        slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:medical_kit", baseMeds));
        slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:armor_plate", 2));

        // Chance-based bonus loot (modified by DropModifier + Blood Signal)
        if (roll(0.65, delta)) {
            GunSpec secondary = pickGunSafe(SUPER_SECONDARY_GUNS, BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get() * 9);
            slot = put(barrel, slot, TieredLootModifier.createLoadedGun(secondary.gunId(), secondary.fireMode(), secondary.magSize()));
            slot = put(barrel, slot, TieredLootModifier.createAmmo(secondary.ammoId(), (int) Math.round(28 * ammoMult)));
        }
        if (mod == DropModifier.SPEC_OPS_JACKPOT || mod == DropModifier.ARMORY_SURPLUS || roll(0.70, delta)) {
            String eliteAtt = SUPER_ELITE_ATTACHMENTS.get(RNG.nextInt(SUPER_ELITE_ATTACHMENTS.size()));
            slot = put(barrel, slot, TieredLootModifier.createAttachment(eliteAtt));
        }
        if (roll(0.65, delta)) {
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:medical_kit", 2));
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:armor_plate", 2));
        }
        if (mod == DropModifier.FIELD_HOSPITAL || roll(0.60, delta)) {
            int gapples = randBetween(4, 6) * ((mod == DropModifier.FIELD_HOSPITAL) ? 2 : 1);
            slot = put(barrel, slot, new ItemStack(Items.GOLDEN_APPLE, gapples));
        }
        if (mod == DropModifier.FIELD_HOSPITAL) {
            ItemStack pot = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING);
            slot = put(barrel, slot, pot.copy());
            slot = put(barrel, slot, pot);
        }
        if (roll(0.35, delta)) {
            slot = put(barrel, slot, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
        }
        if (mod == DropModifier.ORDNANCE_CACHE || roll(0.60, delta)) {
            int nades = randBetween(2, 4) + ((mod == DropModifier.ORDNANCE_CACHE) ? 2 : 0);
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:hand_grenade", nades));
        }
        if (mod == DropModifier.ORDNANCE_CACHE) {
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:c4_bomb", 1));
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:claymore_mine", 2));
        } else if (roll(0.45, delta)) {
            if (RNG.nextBoolean()) {
                slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:c4_bomb", 1));
            } else {
                slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("superbwarfare:claymore_mine", 2));
            }
        }
        if (roll(0.55, delta)) {
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("immersiveengineering:ingot_steel", randBetween(6, 12)));
        }
        if (roll(0.50, delta)) {
            slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("tfmg:diesel_bucket", 1));
        }
        if (roll(0.30, delta)) {
            if (RNG.nextBoolean()) {
                slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("tfmg:heavy_plate", 4));
            } else {
                slot = put(barrel, slot, CommunityGoalHandler.getOptionalItem("create:precision_mechanism", 2));
            }
        }
        return slot;
    }

    /**
     * Anti-exploit: guns whose Supply Radio buyback value is a large share of the drop's price are
     * rare (weight 0.1 at >=25% of cost) and never spawn at >=100% of cost (unless nothing else exists).
     */
    private static GunSpec pickGunSafe(List<GunSpec> pool, int dropCostCash) {
        double[] w = new double[pool.size()];
        double total = 0.0;
        for (int i = 0; i < pool.size(); i++) {
            GunSpec g = pool.get(i);
            double weight = 1.0;
            try {
                int value = SupplyRadioMerchant.appraiseGun(
                        TieredLootModifier.createLoadedGun(g.gunId(), g.fireMode(), g.magSize()), true);
                double ratio = dropCostCash > 0 ? (double) value / dropCostCash : 0.0;
                if (ratio >= 1.0) weight = 0.0;
                else if (ratio >= 0.25) weight = 0.1;
            } catch (Throwable ignored) {
            }
            w[i] = weight;
            total += weight;
        }
        if (total <= 0.0) return pool.get(RNG.nextInt(pool.size()));
        double r = RNG.nextDouble() * total;
        for (int i = 0; i < w.length; i++) {
            r -= w[i];
            if (r < 0.0) return pool.get(i);
        }
        return pool.get(pool.size() - 1);
    }

    private static int put(BarrelBlockEntity barrel, int slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return slot;
        int max = Math.max(1, stack.getMaxStackSize());
        int remaining = stack.getCount();
        while (remaining > 0 && slot < barrel.getContainerSize()) {
            int take = Math.min(remaining, max);
            barrel.setItem(slot, stack.copyWithCount(take));
            remaining -= take;
            slot++;
        }
        return slot;
    }

    private static int spawnSuperSporeAmbush(ServerLevel level, BlockPos dropPos, int extraElites) {
        int baseCount = BallisticsConfig.SUPPLY_DROP_SUPER_MOB_COUNT.get();
        int count = baseCount + Math.max(0, extraElites);
        int spawned = 0;

        // Find nearest survival/adventure player within 64 blocks to aggro onto
        Player target = null;
        double bestDistSq = 64.0 * 64.0;
        AABB search = new AABB(dropPos).inflate(64.0);
        for (Player p : level.getEntitiesOfClass(Player.class, search, pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
            double d = p.distanceToSqr(dropPos.getX() + 0.5, dropPos.getY() + 0.5, dropPos.getZ() + 0.5);
            if (d < bestDistSq) {
                bestDistSq = d;
                target = p;
            }
        }

        for (int i = 0; i < count; i++) {
            boolean elite = (i >= baseCount) || RNG.nextDouble() < 0.30;
            List<String> pool = elite ? SPORE_ELITE_POOL : SPORE_REGULAR_POOL;
            String mobId = pool.get(RNG.nextInt(pool.size()));
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(mobId));
            if (type == null || type == EntityType.PIG) continue;

            double angle = RNG.nextDouble() * Math.PI * 2.0;
            int dist = 10 + RNG.nextInt(13); // 10..22 blocks ring
            int sx = dropPos.getX() + (int) Math.round(Math.cos(angle) * dist);
            int sz = dropPos.getZ() + (int) Math.round(Math.sin(angle) * dist);
            int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            if (sy <= level.getMinBuildHeight()) sy = dropPos.getY();

            Entity entity = type.create(level);
            if (entity == null) continue;
            entity.moveTo(sx + 0.5, sy + 0.1, sz + 0.5, RNG.nextFloat() * 360.0f, 0.0f);
            if (entity instanceof Mob mob) {
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(new BlockPos(sx, sy, sz)), MobSpawnType.EVENT, null);
                mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0, false, false));
                if (target != null) mob.setTarget(target);
            }
            level.addFreshEntity(entity);
            spawned++;
        }
        return spawned;
    }

    private static String detectPreferredAmmo(ServerPlayer player) {
        ItemStack gunStack = (player.getMainHandItem().getItem() instanceof IGun) ? player.getMainHandItem() : ItemStack.EMPTY;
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
                    if (foundAmmo != null) return foundAmmo.toString();
                }
            }
        }
        return null;
    }

    static long getCooldownRemainingSeconds(UUID playerId) {
        long cdMs = BallisticsConfig.SUPPLY_DROP_COOLDOWN_SECONDS.get() * 1000L;
        if (cdMs <= 0L) return 0L;
        Long prev = lastDropMs.get(playerId);
        if (prev == null) return 0L;
        long elapsed = System.currentTimeMillis() - prev;
        if (elapsed >= cdMs) return 0L;
        return Math.max(1L, (cdMs - elapsed) / 1000L);
    }

    private static String formatSeconds(long totalSec) {
        long m = totalSec / 60L;
        long s = totalSec % 60L;
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }
}
