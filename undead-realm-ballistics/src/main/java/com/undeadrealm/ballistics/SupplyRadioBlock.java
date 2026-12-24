package com.undeadrealm.ballistics;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zero-tick-overhead Black Market Supply Radio / Terminal.
 * No BlockEntity, no entity AI, no safe-zone cheese — just pure Survivor Cash trading
 * and instant gun appraisal/buyback right from any player base.
 */
public final class SupplyRadioBlock extends Block {
    public static final IntegerProperty CHANNEL = IntegerProperty.create("channel", 0, 5);

    private record PendingSale(String gunId, long expiresAtMs) {}
    private static final Map<UUID, PendingSale> pendingSales = new ConcurrentHashMap<>();

    static void clearPendingSales() {
        pendingSales.clear();
    }

    public SupplyRadioBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(CHANNEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHANNEL);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.literal("\u00A7aBlack Market Supply Terminal (6 Channels)"));
        tooltipComponents.add(Component.literal("\u00A77Right-click: \u00A7fOpen current radio channel"));
        tooltipComponents.add(Component.literal("\u00A77Sneak + Right-click: \u00A7fTune next channel (1\u20136)"));
        tooltipComponents.add(Component.literal("\u00A77Sell TaCZ guns: \u00A7fOpen Ch.5 (Salvage) \u00A78or \u00A7f/sellgun"));
        tooltipComponents.add(Component.literal("\u00A77Sell Spore drops: \u00A7fOpen Ch.6 (Bio-Salvage)"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SUPPLY_RADIO.get()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(stack.getItem() instanceof IGun) || !BallisticsConfig.ENABLE_RADIO_GUN_BUYBACK.get()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
            return ItemInteractionResult.sidedSuccess(true);
        }

        CommunitySavedData community = CommunitySavedData.get(serverLevel.getServer().overworld());
        boolean relayBonus = BallisticsConfig.ENABLE_ORBITAL_RELAY.get() && community.isRelayUnlocked();
        int value = SupplyRadioMerchant.appraiseGun(stack, relayBonus);
        String gunName = stack.getHoverName().getString();
        if (player.isShiftKeyDown()) {
            IGun iGun = (IGun) stack.getItem();
            if (hasAnyAttachment(serverLevel, stack)) {
                serverLevel.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.7f, 1.0f);
                sp.displayClientMessage(
                        Component.literal("\u00A7c[Supply Radio] Remove installed attachments before selling this gun (safety lock)!"),
                        false
                );
                return ItemInteractionResult.SUCCESS;
            }

            ResourceLocation rl = iGun.getGunId(stack);
            String gunKey = rl != null ? rl.toString() : stack.getDescriptionId();
            long now = System.currentTimeMillis();
            if (pendingSales.size() > 100) {
                pendingSales.entrySet().removeIf(e -> now > e.getValue().expiresAtMs());
            }
            PendingSale prev = pendingSales.get(sp.getUUID());
            if (prev == null || now > prev.expiresAtMs() || !gunKey.equals(prev.gunId())) {
                pendingSales.put(sp.getUUID(), new PendingSale(gunKey, now + 5000L));
                serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 0.9f);
                sp.displayClientMessage(
                        Component.literal("\u00A7e[Supply Radio] Sneak + Right-click again within 5s to SELL \u00A7f"
                                + gunName + " \u00A7efor \u00A7a" + value + " Cash\u00A7e!"),
                        false
                );
                return ItemInteractionResult.SUCCESS;
            }

            pendingSales.remove(sp.getUUID());
            stack.shrink(1);
            SupplyRadioMerchant.payoutCash(sp, value);
            sp.inventoryMenu.broadcastChanges();
            serverLevel.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.85f, 1.15f);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                    8, 0.35, 0.25, 0.35, 0.02);
            sp.displayClientMessage(
                    Component.literal("\u00A7a[Supply Radio] Sold \u00A7f" + gunName + " \u00A7afor \u00A7f" + value + " Survivor Cash\u00A7a"
                            + (relayBonus ? " \u00A7b(Orbital Relay bonus!)" : "") + "."),
                    false
            );
        } else {
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.15f);
            sp.displayClientMessage(
                    Component.literal("\u00A7e[Supply Radio] Appraised \u00A7f" + gunName + " \u00A7efor \u00A7a" + value + " Survivor Cash\u00A7e"
                            + (relayBonus ? " \u00A7b(Relay +" + BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get() + "%)" : "")
                            + "\u00A7e. Sneak + Right-click to sell."),
                    true
            );
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SUPPLY_RADIO.get()) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.sidedSuccess(true);
        }

        if (player.isShiftKeyDown()) {
            int next = (state.getValue(CHANNEL) + 1) % SupplyRadioMerchant.CHANNEL_COUNT;
            level.setBlock(pos, state.setValue(CHANNEL, next), 3);
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7f, 1.0f + next * 0.15f);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                    4, 0.25, 0.2, 0.25, 0.04);
            sp.displayClientMessage(
                    Component.literal("\u00A7a[Supply Radio] Tuned to " + SupplyRadioMerchant.getChannelTitle(next)),
                    true
            );
        } else {
            int ch = state.getValue(CHANNEL);
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4f, 1.3f);
            if (ch == 4) {
                sp.displayClientMessage(
                        Component.literal("\u00A7e[Supply Radio Tip] \u00A77Un-modded TaCZ guns in your inventory appear at the top of \u00A7fCh.5 (Salvage)\u00A77 for 1-click sale \u2014 or hold a gun nearby and run \u00A7f/sellgun\u00A77!"),
                        false
                );
            } else if (ch == 5) {
                SupplyRadioMerchant.BioSurgeInfo surge = SupplyRadioMerchant.getDailyBioSurge();
                if (surge != null) {
                    sp.displayClientMessage(
                            Component.literal("\u00A7d[\u26A1 Bio-Research Surge] \u00A77Today's \u00A7a+" + surge.bonusPct()
                                    + "% Cash\u00A77 Spore buyback: \u00A7e" + surge.displayName()
                                    + " \u00A78(top of Ch.6, rotates midnight IST)"),
                            false
                    );
                }
            }
            SupplyRadioMerchant.openFor(sp, ch);
        }
        return InteractionResult.SUCCESS;
    }

    static boolean hasAnyAttachment(ServerLevel level, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IGun iGun)) return false;
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            if (!iGun.getAttachment(level.registryAccess(), stack, type).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    static BlockPos findNearbySupplyRadio(ServerPlayer player, int radius) {
        Level level = player.level();
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -4; dy <= 4; dy++) {
                    BlockPos check = origin.offset(dx, dy, dz);
                    if (level.getBlockState(check).is(ModBlocks.SUPPLY_RADIO.get())) {
                        double dSq = check.distSqr(origin);
                        if (dSq < bestDistSq) {
                            bestDistSq = dSq;
                            best = check;
                        }
                    }
                }
            }
        }
        return best;
    }

    public static int handleSellGunCommand(ServerPlayer sp, boolean forceConfirm, boolean appraiseOnly) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SUPPLY_RADIO.get() || !BallisticsConfig.ENABLE_RADIO_GUN_BUYBACK.get()) {
            sp.displayClientMessage(Component.literal("\u00A7c[Supply Radio] Gun buyback is currently disabled."), false);
            return 0;
        }
        ItemStack stack = sp.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof IGun iGun)) {
            sp.displayClientMessage(Component.literal("\u00A7c[Supply Radio] Hold a TaCZ gun in your main hand first (or open a Supply Radio on Ch.5 Salvage with an empty hand)."), false);
            return 0;
        }
        BlockPos radioPos = findNearbySupplyRadio(sp, 8);
        if (radioPos == null) {
            sp.displayClientMessage(Component.literal("\u00A7c[Supply Radio] Stand within 8 blocks of a Supply Radio block to sell or appraise guns."), false);
            return 0;
        }

        ServerLevel serverLevel = sp.serverLevel();
        CommunitySavedData community = CommunitySavedData.get(serverLevel.getServer().overworld());
        boolean relayBonus = BallisticsConfig.ENABLE_ORBITAL_RELAY.get() && community.isRelayUnlocked();
        int value = SupplyRadioMerchant.appraiseGun(stack, relayBonus);
        String gunName = stack.getHoverName().getString();
        boolean attached = hasAnyAttachment(serverLevel, stack);

        if (appraiseOnly) {
            serverLevel.playSound(null, radioPos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.15f);
            sp.displayClientMessage(
                    Component.literal("\u00A7e[Supply Radio] Appraised \u00A7f" + gunName + " \u00A7efor \u00A7a" + value + " Survivor Cash\u00A7e"
                            + (relayBonus ? " \u00A7b(Relay +" + BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get() + "%)" : "")
                            + (attached ? " \u00A7c[Remove attachments before selling!]" : "\u00A7e. Run \u00A7f/sellgun\u00A7e to sell.")),
                    false
            );
            return 1;
        }

        if (attached) {
            serverLevel.playSound(null, radioPos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.7f, 1.0f);
            sp.displayClientMessage(
                    Component.literal("\u00A7c[Supply Radio] Remove installed attachments before selling this gun (safety lock)!"),
                    false
            );
            return 0;
        }

        ResourceLocation rl = iGun.getGunId(stack);
        String gunKey = rl != null ? rl.toString() : stack.getDescriptionId();
        long now = System.currentTimeMillis();
        if (pendingSales.size() > 100) {
            pendingSales.entrySet().removeIf(e -> now > e.getValue().expiresAtMs());
        }
        PendingSale prev = pendingSales.get(sp.getUUID());
        if (!forceConfirm && (prev == null || now > prev.expiresAtMs() || !gunKey.equals(prev.gunId()))) {
            pendingSales.put(sp.getUUID(), new PendingSale(gunKey, now + 10_000L));
            serverLevel.playSound(null, radioPos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 0.9f);
            sp.displayClientMessage(
                    TacticalUi.header("\u00A7a", "\uD83D\uDCB5", "GUN APPRAISAL", "\u00A7a" + value + " Cash")
                            .append(TacticalUi.line("\u00A7f" + gunName + (relayBonus ? " \u00A7b(Relay bonus included)" : "")))
                            .append(TacticalUi.line("\u00A77Click below within \u00A7e10s\u00A77 to confirm sale:"))
                            .append(TacticalUi.actionBar(
                                    TacticalUi.runBtn("\u2714 CONFIRM SELL", ChatFormatting.GREEN, "/sellgun confirm", "Sell " + gunName + " for " + value + " Survivor Cash"),
                                    TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI")
                            ))
                            .append(TacticalUi.footer()),
                    false
            );
            return 1;
        }

        pendingSales.remove(sp.getUUID());
        stack.shrink(1);
        SupplyRadioMerchant.payoutCash(sp, value);
        sp.inventoryMenu.broadcastChanges();
        serverLevel.playSound(null, radioPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.85f, 1.15f);
        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                radioPos.getX() + 0.5, radioPos.getY() + 1.1, radioPos.getZ() + 0.5,
                8, 0.35, 0.25, 0.35, 0.02);
        sp.displayClientMessage(
                Component.literal("\u00A7a[Supply Radio] Sold \u00A7f" + gunName + " \u00A7afor \u00A7f" + value + " Survivor Cash\u00A7a"
                        + (relayBonus ? " \u00A7b(Orbital Relay bonus!)" : "") + "."),
                false
        );
        return 1;
    }
}
