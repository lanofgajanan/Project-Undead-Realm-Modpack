package com.undeadrealm.ballistics;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers Undead Realm currency and block items:
 *   undead_realm_ballistics:cash         ("Survivor Cash")
 *   undead_realm_ballistics:cash_bundle  ("Cash Stack" = 9 Survivor Cash)
 *   undead_realm_ballistics:supply_radio ("Supply Radio")
 */
public final class ModItems {
    private static final ResourceKey<CreativeModeTab> INGREDIENTS_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.withDefaultNamespace("ingredients"));
    private static final ResourceKey<CreativeModeTab> FUNCTIONAL_BLOCKS_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.withDefaultNamespace("functional_blocks"));

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UndeadRealmBallistics.MOD_ID);

    public static final DeferredItem<Item> CASH = ITEMS.registerSimpleItem(
            "cash",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> CASH_BUNDLE = ITEMS.registerSimpleItem(
            "cash_bundle",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> CRATE = ITEMS.registerSimpleItem("drop_case",new Item.Properties());
    public static final DeferredItem<Item> ARK = ITEMS.registerItem("ark", RescueItems.Kit::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BEACON = ITEMS.registerItem("distress_beacon", RescueItems.Beacon::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> SUPPLY_RADIO = ITEMS.registerSimpleBlockItem(ModBlocks.SUPPLY_RADIO);

    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (INGREDIENTS_TAB.equals(event.getTabKey())) {
            event.accept(CASH);
            event.accept(CASH_BUNDLE);
        }
        if (FUNCTIONAL_BLOCKS_TAB.equals(event.getTabKey())) {
            event.accept(SUPPLY_RADIO);
            event.accept(ARK);
            event.accept(BEACON);
        }
    }

    private ModItems() {
    }
}
