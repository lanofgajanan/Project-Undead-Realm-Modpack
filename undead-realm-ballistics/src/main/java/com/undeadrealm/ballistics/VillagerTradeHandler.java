package com.undeadrealm.ballistics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.BasicItemListing;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

import java.util.List;

/**
 * Native NeoForge villager & wandering trader economy powered by Survivor Cash / Cash Stacks.
 * Includes Gun Buyback (sell spare looted/pillager guns for cash!) and scarce ammo pricing.
 * Completely replaces villager_gun_trades.js and removes the MoreJS dependency risk.
 */
public final class VillagerTradeHandler {
    @SubscribeEvent
    public void onVillagerTrades(VillagerTradesEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_CUSTOM_TRADES.get()) return;

        VillagerProfession prof = event.getType();
        if (prof == VillagerProfession.WEAPONSMITH) {
            addWeaponsmithTrades(event);
        } else if (prof == VillagerProfession.ARMORER) {
            addArmorerTrades(event);
        }
    }

    private void addWeaponsmithTrades(VillagerTradesEvent event) {
        var trades = event.getTrades();

        // Level 1: Scarce starter ammo + Gun Buyback + Gold/Cash exchange
        List<VillagerTrades.ItemListing> l1 = trades.get(1);
        l1.add(buy(cash(6), ammo("tacz:9mm", 12), 8, 2));
        l1.add(buy(cash(6), ammo("tacz:12g", 8), 8, 2));
        l1.add(buy(cash(7), ammo("tacz:45acp", 10), 8, 2));
        l1.add(buy(cash(8), ammo("tacz:357mag", 6), 6, 3));
        // Buyback (player sells spare looted guns & gold -> Survivor Cash)
        l1.add(sell(gun("tacz:glock_17", "SEMI"), cash(10), 12, 2));
        l1.add(sell(gun("tacz:m1911", "SEMI"), cash(12), 12, 2));
        l1.add(sell(gun("tacz:db_short", "SEMI"), cash(12), 12, 2));
        l1.add(sell(gun("tacz:db_long", "SEMI"), cash(14), 12, 2));
        l1.add(sell(new ItemStack(Items.GOLD_INGOT, 1), cash(2), 16, 1));

        // Level 2: .308, starter pistols + mid gun buyback + Diamond exchange
        List<VillagerTrades.ItemListing> l2 = trades.get(2);
        l2.add(buy(cash(10), ammo("tacz:308", 6), 6, 5));
        l2.add(buy(cash(24), gun("tacz:glock_17", "SEMI"), 4, 8));
        l2.add(buy(cash(28), gun("tacz:m1911", "SEMI"), 4, 8));
        l2.add(sell(gun("tacz:uzi", "AUTO"), cash(18), 8, 4));
        l2.add(sell(gun("tacz:kar98", "SEMI"), cash(20), 8, 4));
        l2.add(sell(gun("tacz:m870", "SEMI"), cash(22), 8, 4));
        l2.add(sell(new ItemStack(Items.DIAMOND, 1), cash(12), 12, 4));

        // Level 3: Rifle ammo + shotguns + AK buyback
        List<VillagerTrades.ItemListing> l3 = trades.get(3);
        l3.add(buy(cash(12), ammo("tacz:556x45", 10), 6, 10));
        l3.add(buy(cash(12), ammo("tacz:762x39", 10), 6, 10));
        l3.add(buy(cash(34), gun("tacz:db_short", "SEMI"), 4, 12));
        l3.add(buy(cash(40), gun("tacz:m870", "SEMI"), 4, 12));
        l3.add(sell(gun("tacz:ak47", "AUTO"), bundles(3), 6, 8));
        l3.add(sell(gun("tacz:ak74m", "AUTO"), bundles(3), 6, 8));
        l3.add(sell(gun("tacz:ak12", "AUTO"), bundles(4), 6, 8));

        // Level 4: SMGs + mid bulk ammo (priced in Cash Stacks)
        List<VillagerTrades.ItemListing> l4 = trades.get(4);
        l4.add(buy(bundles(6), gun("tacz:uzi", "AUTO"), 3, 15));
        l4.add(buy(bundles(7), gun("tacz:hk_mp5a5", "AUTO"), 3, 15));
        l4.add(buy(cash(14), ammo("tacz:556x45", 12), 6, 12));
        l4.add(buy(cash(14), ammo("tacz:762x39", 12), 6, 12));

        // Level 5: Assault Rifles + heavy ammo
        List<VillagerTrades.ItemListing> l5 = trades.get(5);
        l5.add(buy(bundles(12), gun("tacz:ak47", "AUTO"), 2, 25));
        l5.add(buy(bundles(14), gun("tacz:m4a1", "AUTO"), 2, 25));
        l5.add(buy(cash(16), ammo("tacz:308", 10), 6, 20));
    }

    private void addArmorerTrades(VillagerTradesEvent event) {
        var trades = event.getTrades();

        // Level 1: Basic grips
        trades.get(1).add(buy(cash(12), att("tacz:grip_vertical_military"), 4, 4));
        trades.get(1).add(buy(cash(12), att("tacz:grip_td"), 4, 4));

        // Level 2: Red dots + extended mag
        trades.get(2).add(buy(cash(18), att("tacz:sight_coyote"), 4, 8));
        trades.get(2).add(buy(cash(18), att("tacz:sight_t2"), 4, 8));
        trades.get(2).add(buy(bundles(2), att("tacz:extended_mag_1"), 3, 8));

        // Level 3: Scopes + stocks
        trades.get(3).add(buy(bundles(3), att("tacz:scope_acog_ta31"), 3, 12));
        trades.get(3).add(buy(bundles(3), att("tacz:scope_lpvo_1_6"), 3, 12));
        trades.get(3).add(buy(bundles(2), att("tacz:stock_moe"), 3, 10));

        // Level 4: Silencers
        trades.get(4).add(buy(bundles(5), att("tacz:muzzle_silencer_wraith"), 2, 18));
        trades.get(4).add(buy(bundles(5), att("tacz:muzzle_silencer_phantom_s1"), 2, 18));
        trades.get(4).add(buy(bundles(4), att("tacz:stock_sba3"), 3, 15));

        // Level 5: Ammo Mods (FMJ / HP / HE)
        trades.get(5).add(buy(bundles(9), att("tacz:ammo_mod_fmj"), 2, 25));
        trades.get(5).add(buy(bundles(10), att("tacz:ammo_mod_hp"), 2, 25));
        trades.get(5).add(buy(bundles(12), att("tacz:ammo_mod_he"), 2, 25));
    }

    @SubscribeEvent
    public void onWandererTrades(WandererTradesEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_CUSTOM_TRADES.get()) return;

        List<VillagerTrades.ItemListing> generic = event.getGenericTrades();
        generic.add(buy(cash(8), ammo("tacz:9mm", 12), 4, 2));
        generic.add(buy(cash(8), ammo("tacz:12g", 10), 4, 2));
        generic.add(buy(cash(9), ammo("tacz:45acp", 10), 4, 2));
        generic.add(buy(cash(10), ammo("tacz:357mag", 8), 4, 3));
        generic.add(buy(cash(12), ammo("tacz:308", 8), 4, 3));
        generic.add(buy(cash(12), ammo("tacz:556x45", 10), 4, 3));
        generic.add(buy(cash(12), ammo("tacz:762x39", 10), 4, 3));
        generic.add(buy(bundles(3), gun("tacz:cz75", "SEMI"), 2, 5));
        generic.add(buy(bundles(4), gun("tacz:m9a4", "SEMI"), 2, 5));
        // Valuables exchange
        generic.add(sell(new ItemStack(Items.GOLD_INGOT, 1), cash(2), 16, 1));
        generic.add(sell(new ItemStack(Items.DIAMOND, 1), cash(12), 12, 4));

        List<VillagerTrades.ItemListing> rare = event.getRareTrades();
        rare.add(buy(bundles(6), gun("tacz:p90", "AUTO"), 1, 10));
        rare.add(buy(bundles(7), gun("tacz:vector45", "AUTO"), 1, 10));
        rare.add(buy(bundles(8), gun("tacz:spas_12", "SEMI"), 1, 10));
        rare.add(buy(bundles(5), att("tacz:muzzle_silencer_mirage"), 1, 10));
        rare.add(buy(bundles(10), att("tacz:ammo_mod_i"), 1, 15));

        ItemStack pickup = createSbwVehicleContainer("superbwarfare:sodayo_pick_up");
        if (!pickup.isEmpty()) rare.add(buy(bundles(32), pickup, 1, 30));
        ItemStack truck = createSbwVehicleContainer("superbwarfare:truck");
        if (!truck.isEmpty()) rare.add(buy(bundles(32), truck, 1, 30));
    }

    private static BasicItemListing buy(ItemStack price, ItemStack result, int maxTrades, int xp) {
        return new BasicItemListing(price, result, maxTrades, xp, 0.05f);
    }

    private static BasicItemListing sell(ItemStack itemToGive, ItemStack cashReward, int maxTrades, int xp) {
        return new BasicItemListing(itemToGive, cashReward, maxTrades, xp, 0.05f);
    }

    private static ItemStack cash(int count) {
        return new ItemStack(ModItems.CASH.get(), count);
    }

    private static ItemStack bundles(int count) {
        return new ItemStack(ModItems.CASH_BUNDLE.get(), count);
    }

    private static ItemStack gun(String gunId, String mode) {
        return TieredLootModifier.createGun(gunId, mode);
    }

    private static ItemStack ammo(String ammoId, int count) {
        return TieredLootModifier.createAmmo(ammoId, count);
    }

    private static ItemStack att(String attId) {
        return TieredLootModifier.createAttachment(attId);
    }

    static ItemStack createSbwVehicleContainer(String entityType) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("superbwarfare", "container"));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        CompoundTag be = new CompoundTag();
        be.putString("id", "superbwarfare:container");
        be.putString("EntityType", entityType);
        stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(be));
        return stack;
    }
}
