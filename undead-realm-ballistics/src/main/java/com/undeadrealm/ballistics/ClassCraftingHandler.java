package com.undeadrealm.ballistics;

import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;

import java.util.List;
import java.util.Set;

/**
 * Grants bonus TaCZ ammo rounds when crafting ammo in the TaCZ Gunsmith Table,
 * scaled by each player's class tag (with natural overlap across combat/tech classes).
 */
public final class ClassCraftingHandler {
    private static final ResourceLocation TACZ_AMMO_ID = ResourceLocation.fromNamespaceAndPath("tacz", "ammo");
    private static final String TAG_BONUS_PROCESSED = "urb_ammo_bonused";

    @SubscribeEvent
    public void onItemToss(ItemTossEvent event) {
        if (event.getEntity() != null) {
            event.getEntity().getPersistentData().putBoolean(TAG_BONUS_PROCESSED, true);
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!BallisticsConfig.ENABLED.get()) return;
        if (!BallisticsConfig.ENABLE_GUNSMITH_AMMO_BONUS.get()) return;
        if (event.loadedFromDisk()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof ItemEntity itemEntity)) return;
        if (itemEntity.getPersistentData().getBoolean(TAG_BONUS_PROCESSED)) return;
        if (itemEntity.getOwner() != null) return;
        if (itemEntity.hasPickUpDelay()) return;

        ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty()) return;
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!TACZ_AMMO_ID.equals(itemId)) return;

        // TaCZ's GunSmithTableMenu.lambda$doCraft$4 spawns the crafted stack directly at
        // (player.getX(), player.getY() + 0.5, player.getZ()) with no owner and pickupDelay == 0.
        AABB searchBox = itemEntity.getBoundingBox().inflate(0.75);
        List<ServerPlayer> players = level.getEntitiesOfClass(
                ServerPlayer.class,
                searchBox,
                p -> p.containerMenu instanceof GunSmithTableMenu
                        && Math.abs(itemEntity.getX() - p.getX()) < 0.1
                        && Math.abs(itemEntity.getZ() - p.getZ()) < 0.1
                        && Math.abs(itemEntity.getY() - (p.getY() + 0.5)) < 0.15
        );
        if (players.isEmpty()) return;

        ServerPlayer crafter = players.get(0);
        double bonusPct = getBestAmmoBonus(crafter);
        if (bonusPct <= 0.0) return;

        int baseCount = stack.getCount();
        int extra = (int) Math.round(baseCount * bonusPct);
        if (extra <= 0) extra = 1;

        // Mark original so it can never double-trigger on reload/re-add.
        itemEntity.getPersistentData().putBoolean(TAG_BONUS_PROCESSED, true);

        // Spawn bonus ammo matching exact components (AmmoId), also marked processed.
        int remaining = extra;
        int maxStack = stack.getMaxStackSize();
        while (remaining > 0) {
            int give = Math.min(remaining, maxStack);
            remaining -= give;
            ItemStack bonusStack = stack.copyWithCount(give);
            ItemEntity bonusEntity = new ItemEntity(level, crafter.getX(), crafter.getY() + 0.5, crafter.getZ(), bonusStack);
            bonusEntity.setNoPickUpDelay();
            bonusEntity.getPersistentData().putBoolean(TAG_BONUS_PROCESSED, true);
            level.addFreshEntity(bonusEntity);
        }

        crafter.displayClientMessage(
                Component.literal("\u00A7a[Class Ammo Bonus] \u00A7f+" + extra + " bonus rounds!"),
                true
        );
    }

    private static double getBestAmmoBonus(ServerPlayer player) {
        Set<String> tags = player.getTags();
        double best = 0.0;
        if (tags.contains("class_gunner")) best = Math.max(best, BallisticsConfig.AMMO_BONUS_GUNNER.get());
        if (tags.contains("class_ghost")) best = Math.max(best, BallisticsConfig.AMMO_BONUS_GHOST.get());
        if (tags.contains("class_recon")) best = Math.max(best, BallisticsConfig.AMMO_BONUS_RECON.get());
        if (tags.contains("class_breacher")) best = Math.max(best, BallisticsConfig.AMMO_BONUS_BREACHER.get());
        if (tags.contains("class_technician")) best = Math.max(best, BallisticsConfig.AMMO_BONUS_TECHNICIAN.get());
        return best;
    }
}
