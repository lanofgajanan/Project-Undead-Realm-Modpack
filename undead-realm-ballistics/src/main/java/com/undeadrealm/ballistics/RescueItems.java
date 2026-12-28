package com.undeadrealm.ballistics;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Shared item code. Only the server can queue a flight or spend a beacon. */
final class RescueItems {
    private RescueItems() {}

    static final class Kit extends Item {
        Kit(Properties properties) { super(properties); }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("urb.ark.equip").withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("urb.ark.revive").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("urb.ark.pmc").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    static final class Beacon extends Item {
        private static final int DURATION = 100;

        Beacon(Properties properties) { super(properties); }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("urb.beacon.hold").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("urb.beacon.route").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("urb.beacon.payment").withStyle(ChatFormatting.AQUA));
        }

        @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return DURATION; }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isSpectator() || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (player instanceof ServerPlayer p && (!UndeadRealmBallistics.hasFlightMods()
                    || !BallisticsConfig.COMPANIES.get() || !BallisticsConfig.FLIGHTS.get())) {
                p.displayClientMessage(Component.translatable("urb.beacon.unavailable").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
            if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
                if (player instanceof ServerPlayer p)
                    p.displayClientMessage(Component.translatable("urb.beacon.peaceful").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
            if (!(user instanceof ServerPlayer p) || left <= 0 || left > DURATION || left % 10 != 0) return;
            int dots = (DURATION - left) / 10;
            p.displayClientMessage(Component.translatable("urb.beacon.sending", "▰".repeat(dots) + "▱".repeat(10-dots), (left + 19) / 20)
                .withStyle(ChatFormatting.GOLD), true);
            p.playNotifySound(SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, .2f, .7f + dots * .1f);
        }

        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
            if (left > 0 && user instanceof ServerPlayer p)
                p.displayClientMessage(Component.translatable("urb.beacon.cancelled").withStyle(ChatFormatting.GRAY), true);
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!(user instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || !p.isUsingItem() ||
                p.getUseItemRemainingTicks() > 0 ||
                p.getItemInHand(p.getUsedItemHand()) != stack || p.getCooldowns().isOnCooldown(this)) return stack;
            // Debounce a held button. The mission controller owns the five-minute flight cooldown.
            p.getCooldowns().addCooldown(this, 40);
            if (!UndeadRealmBallistics.hasFlightMods() || !BallisticsConfig.COMPANIES.get()) {
                p.displayClientMessage(Component.translatable("urb.beacon.unavailable"), true);
                return stack;
            }
            var data = CommandData.get(p.server);
            try {
                var mission = Operations.request(p, data, data.member(p.getUUID()), new String[]{"beacon"});
                mission.beaconSlot = p.getUsedItemHand() == InteractionHand.OFF_HAND
                    ? Inventory.SLOT_OFFHAND : p.getInventory().selected;
                data.setDirty();
                p.displayClientMessage(Component.translatable("urb.beacon.queued", mission.x, mission.z)
                    .withStyle(ChatFormatting.GREEN), true);
                p.playNotifySound(SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, .55f, 1.3f);
            } catch (IllegalArgumentException ex) {
                p.displayClientMessage(Component.literal(ex.getMessage()).withStyle(ChatFormatting.RED), true);
            }
            // Operations consumes the item only after confirmed lift.
            return stack;
        }
    }
}
