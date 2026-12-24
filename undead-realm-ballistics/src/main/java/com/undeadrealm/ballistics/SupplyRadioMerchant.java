package com.undeadrealm.ballistics;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure server-side Merchant backing the Supply Radio / Black Market Terminal.
 * Zero BlockEntity, zero tick loops, zero client-only classes.
 * Supports Server Chapters (1=Outbreak, 2=Escalation, 3=Total War) and
 * 24-hour 20% Community Goal discounts (applied to BUY offers ONLY — zero arbitrage).
 */
public final class SupplyRadioMerchant implements Merchant {
    private static final String[] CHANNEL_TITLES = {
            "89.4 MHz \u2022 Arms & Ammo",
            "94.2 MHz \u2022 Attachments & FMJ",
            "101.8 MHz \u2022 Medic, Food & Defense",
            "105.5 MHz \u2022 Industrial, Oil & Vehicles",
            "107.6 MHz \u2022 Salvage & Cash Exchange"
    };

    private static final Map<String, Integer> GUN_BUYBACK_PRICES = Map.ofEntries(
            Map.entry("tacz:glock_17", 10),
            Map.entry("tacz:m1911", 12),
            Map.entry("tacz:cz75", 12),
            Map.entry("tacz:m9a4", 14),
            Map.entry("tacz:db_short", 12),
            Map.entry("tacz:db_long", 14),
            Map.entry("tacz:uzi", 18),
            Map.entry("tacz:hk_mp5a5", 20),
            Map.entry("tacz:kar98", 20),
            Map.entry("tacz:m870", 22),
            Map.entry("tacz:p90", 24),
            Map.entry("tacz:vector45", 26),
            Map.entry("tacz:spas_12", 26),
            Map.entry("tacz:ak47", 27),
            Map.entry("tacz:ak74m", 27),
            Map.entry("tacz:ak12", 36),
            Map.entry("tacz:m4a1", 36)
    );

    private Player tradingPlayer;
    private MerchantOffers offers;

    private SupplyRadioMerchant(Player player, int channel, int chapter, boolean discounted, boolean relayUnlocked) {
        this.tradingPlayer = player;
        this.offers = buildOffers(player, channel, chapter, discounted, relayUnlocked, BallisticsConfig.RADIO_MAX_USES_PER_SESSION.get());
    }

    public static String getChannelTitle(int channel) {
        int idx = Math.floorMod(channel, CHANNEL_TITLES.length);
        return CHANNEL_TITLES[idx];
    }

    public static void openFor(ServerPlayer player, int channel) {
        int idx = Math.floorMod(channel, CHANNEL_TITLES.length);
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        boolean chaptersEnabled = BallisticsConfig.ENABLE_SERVER_CHAPTERS.get();
        int chapter = chaptersEnabled ? data.getChapter() : 3;
        boolean discounted = data.isRadioDiscountActive();
        boolean relayUnlocked = BallisticsConfig.ENABLE_ORBITAL_RELAY.get() && data.isRelayUnlocked();

        String title = getChannelTitle(idx)
                + (chaptersEnabled ? " [Ch." + chapter + "]" : "")
                + (discounted ? " \u2605-20%" : "")
                + (relayUnlocked ? " \uD83D\uDEF0" : "");

        SupplyRadioMerchant merchant = new SupplyRadioMerchant(player, idx, chapter, discounted, relayUnlocked);
        merchant.openTradingScreen(player, Component.literal(title), 5);
    }

    public static int appraiseGun(ItemStack stack) {
        return appraiseGun(stack, false);
    }

    public static int appraiseGun(ItemStack stack, boolean relayUnlocked) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IGun iGun)) return 0;
        ResourceLocation gunId = iGun.getGunId(stack);
        int base = 15;
        if (gunId != null) {
            String idKey = gunId.toString().toLowerCase(Locale.ROOT);
            Integer exact = GUN_BUYBACK_PRICES.get(idKey);
            if (exact != null) {
                base = exact;
            } else {
                Optional<CommonGunIndex> optIdx = TimelessAPI.getCommonGunIndex(gunId);
                if (optIdx.isPresent()) {
                    String type = optIdx.get().getType();
                    if (type != null) {
                        base = switch (type.toLowerCase(Locale.ROOT)) {
                            case "pistol" -> 12;
                            case "smg" -> 20;
                            case "shotgun" -> 22;
                            case "rifle" -> 30;
                            case "sniper" -> 45;
                            case "mg" -> 48;
                            case "rpg" -> 54;
                            default -> 15;
                        };
                    }
                }
            }
        }
        if (relayUnlocked) {
            int bonusPct = BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get();
            base = Math.max(base, (int) Math.round(base * (1.0 + bonusPct / 100.0)));
        }
        return base;
    }

    public static void payoutCash(ServerPlayer player, int totalCash) {
        if (totalCash <= 0) return;
        int stacks = totalCash / 9;
        int singles = totalCash % 9;

        while (stacks > 0) {
            int give = Math.min(64, stacks);
            ItemStack bundleStack = new ItemStack(ModItems.CASH_BUNDLE.get(), give);
            if (!player.getInventory().add(bundleStack)) {
                player.drop(bundleStack, false);
            }
            stacks -= give;
        }
        if (singles > 0) {
            ItemStack singleStack = new ItemStack(ModItems.CASH.get(), singles);
            if (!player.getInventory().add(singleStack)) {
                player.drop(singleStack, false);
            }
        }
    }

    private static MerchantOffers buildOffers(Player player, int channel, int chapter, boolean discounted, boolean relay, int maxUses) {
        MerchantOffers list = new MerchantOffers();
        switch (channel) {
            case 0 -> buildArmsAndAmmo(list, chapter, discounted, relay, maxUses);
            case 1 -> buildAttachments(list, chapter, discounted, relay, maxUses);
            case 2 -> buildMedicFoodAndDefense(list, chapter, discounted, relay, maxUses);
            case 3 -> buildIndustrialOilAndVehicles(list, chapter, discounted, relay, maxUses);
            default -> buildSalvageAndSupplies(player, list, chapter, discounted, relay, maxUses);
        }
        return list;
    }

    private static void buildArmsAndAmmo(MerchantOffers list, int chapter, boolean disc, boolean relay, int maxUses) {
        // Chapter 1: Outbreak (pistols, double-barrel, starter calibers incl. Kar98 7.92x57)
        addOffer(list, buyCash(6, disc, relay), ammo("tacz:9mm", 12), maxUses);
        addOffer(list, buyCash(6, disc, relay), ammo("tacz:12g", 8), maxUses);
        addOffer(list, buyCash(7, disc, relay), ammo("tacz:45acp", 10), maxUses);
        addOffer(list, buyCash(8, disc, relay), ammo("tacz:357mag", 6), maxUses);
        addOffer(list, buyCash(9, disc, relay), ammo("tacz:792x57", 8), maxUses);
        addOffer(list, buyCash(24, disc, relay), loadedGun("tacz:glock_17", "SEMI", 17), maxUses);
        addOffer(list, buyCash(28, disc, relay), loadedGun("tacz:m1911", "SEMI", 7), maxUses);
        addOffer(list, buyBundles(3, disc, relay), loadedGun("tacz:cz75", "SEMI", 16), maxUses);
        addOffer(list, buyBundles(4, disc, relay), loadedGun("tacz:m9a4", "SEMI", 17), maxUses);
        addOffer(list, buyCash(34, disc, relay), loadedGun("tacz:db_short", "SEMI", 2), maxUses);

        // Chapter 2: Escalation (SMGs, tactical shotguns, rifle calibers incl. P90 5.7x28 & AK-74M 5.45x39)
        if (chapter >= 2) {
            addOffer(list, buyCash(10, disc, relay), ammo("tacz:57x28", 16), maxUses);
            addOffer(list, buyCash(10, disc, relay), ammo("tacz:308", 6), maxUses);
            addOffer(list, buyCash(12, disc, relay), ammo("tacz:545x39", 10), maxUses);
            addOffer(list, buyCash(12, disc, relay), ammo("tacz:556x45", 10), maxUses);
            addOffer(list, buyCash(12, disc, relay), ammo("tacz:762x39", 10), maxUses);
            addOffer(list, buyCash(40, disc, relay), loadedGun("tacz:m870", "SEMI", 5), maxUses);
            addOffer(list, buyBundles(6, disc, relay), loadedGun("tacz:uzi", "AUTO", 20), maxUses);
            addOffer(list, buyBundles(7, disc, relay), loadedGun("tacz:hk_mp5a5", "AUTO", 30), maxUses);
            addOffer(list, buyBundles(7, disc, relay), loadedGun("tacz:p90", "AUTO", 50), maxUses);
            addOffer(list, buyBundles(7, disc, relay), loadedGun("tacz:vector45", "AUTO", 20), maxUses);
            addOffer(list, buyBundles(8, disc, relay), loadedGun("tacz:spas_12", "SEMI", 5), maxUses);
        }

        // Chapter 3: Total War (assault rifles & .50 BMG)
        if (chapter >= 3) {
            addOffer(list, buyBundles(3, disc, relay), ammo("tacz:50bmg", 6), maxUses);
            addOffer(list, buyBundles(12, disc, relay), loadedGun("tacz:ak47", "AUTO", 30), maxUses);
            addOffer(list, buyBundles(14, disc, relay), loadedGun("tacz:m4a1", "AUTO", 30), maxUses);
        }
    }

    private static void buildAttachments(MerchantOffers list, int chapter, boolean disc, boolean relay, int maxUses) {
        // Chapter 1: Basic grips & red dots
        addOffer(list, buyCash(12, disc, relay), att("tacz:grip_vertical_military"), maxUses);
        addOffer(list, buyCash(12, disc, relay), att("tacz:grip_td"), maxUses);
        addOffer(list, buyCash(18, disc, relay), att("tacz:sight_coyote"), maxUses);
        addOffer(list, buyCash(18, disc, relay), att("tacz:sight_t2"), maxUses);

        // Chapter 2: Extended mags, scopes, stocks & silencers
        if (chapter >= 2) {
            addOffer(list, buyBundles(2, disc, relay), att("tacz:extended_mag_1"), maxUses);
            addOffer(list, buyBundles(3, disc, relay), att("tacz:scope_acog_ta31"), maxUses);
            addOffer(list, buyBundles(3, disc, relay), att("tacz:scope_lpvo_1_6"), maxUses);
            addOffer(list, buyBundles(2, disc, relay), att("tacz:stock_moe"), maxUses);
            addOffer(list, buyBundles(4, disc, relay), att("tacz:stock_sba3"), maxUses);
            addOffer(list, buyBundles(5, disc, relay), att("tacz:muzzle_silencer_wraith"), maxUses);
            addOffer(list, buyBundles(5, disc, relay), att("tacz:muzzle_silencer_phantom_s1"), maxUses);
            addOffer(list, buyBundles(5, disc, relay), att("tacz:muzzle_silencer_mirage"), maxUses);
        }

        // Chapter 3: High-tier ammo mods (FMJ / HP / HE / I)
        if (chapter >= 3) {
            addOffer(list, buyBundles(9, disc, relay), att("tacz:ammo_mod_fmj"), maxUses);
            addOffer(list, buyBundles(10, disc, relay), att("tacz:ammo_mod_hp"), maxUses);
            addOffer(list, buyBundles(12, disc, relay), att("tacz:ammo_mod_he"), maxUses);
            addOffer(list, buyBundles(10, disc, relay), att("tacz:ammo_mod_i"), maxUses);
        }
    }

    private static void buildMedicFoodAndDefense(MerchantOffers list, int chapter, boolean disc, boolean relay, int maxUses) {
        // Chapter 1: Medical, rations & basic security
        addOptionalModOffer(list, buyCash(12, disc, relay), "superbwarfare:medical_kit", 2, maxUses);
        addOffer(list, buyCash(10, disc, relay), new ItemStack(Items.GOLDEN_APPLE, 2), maxUses);
        addOffer(list, buyCash(12, disc, relay), PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING), maxUses);
        addOffer(list, buyCash(10, disc, relay), PotionContents.createItemStack(Items.POTION, Potions.REGENERATION), maxUses);
        addOptionalModOffer(list, buyCash(4, disc, relay), "toughasnails:purified_water_bottle", 4, maxUses);
        addOptionalModOffer(list, buyCash(14, disc, relay), "toughasnails:iron_purified_water_canteen", 1, maxUses);
        addOptionalModOffer(list, buyCash(8, disc, relay), "farmersdelight:steak_and_potatoes", 4, maxUses);
        addOptionalModOffer(list, buyCash(8, disc, relay), "farmersdelight:beef_stew", 4, maxUses);
        addOptionalModOffer(list, buyCash(7, disc, relay), "farmersdelight:hamburger", 4, maxUses);
        addOptionalModOffer(list, buyCash(10, disc, relay), "securitycraft:keypad", 2, maxUses);
        addOptionalModOffer(list, buyBundles(3, disc, relay), "securitycraft:universal_block_reinforcer_lvl1", 1, maxUses);

        // Chapter 2: Armor plates, grenades & mines
        if (chapter >= 2) {
            addOptionalModOffer(list, buyCash(14, disc, relay), "superbwarfare:armor_plate", 2, maxUses);
            addOptionalModOffer(list, buyCash(10, disc, relay), "superbwarfare:hand_grenade", 2, maxUses);
            addOptionalModOffer(list, buyCash(8, disc, relay), "superbwarfare:m18_smoke_grenade", 2, maxUses);
            addOptionalModOffer(list, buyCash(16, disc, relay), "securitycraft:bouncing_betty", 2, maxUses);
        }

        // Chapter 3: Heavy explosives & automated turrets
        if (chapter >= 3) {
            addOptionalModOffer(list, buyCash(16, disc, relay), "superbwarfare:claymore_mine", 1, maxUses);
            addOptionalModOffer(list, buyBundles(4, disc, relay), "superbwarfare:c4_bomb", 1, maxUses);
            addOptionalModOffer(list, buyBundles(10, disc, relay), "securitycraft:sentry", 1, maxUses);
            addOptionalModOffer(list, buyBundles(14, disc, relay), "immersiveengineering:turret_gun", 1, maxUses);
        }
    }

    private static void buildIndustrialOilAndVehicles(MerchantOffers list, int chapter, boolean disc, boolean relay, int maxUses) {
        // Chapter 1: Early Create / IE / TFMG basics
        addOptionalModOffer(list, buyCash(8, disc, relay), "create:andesite_alloy", 8, maxUses);
        addOptionalModOffer(list, buyCash(10, disc, relay), "create:zinc_ingot", 8, maxUses);
        addOptionalModOffer(list, buyCash(8, disc, relay), "immersiveengineering:treated_wood_horizontal", 16, maxUses);
        addOptionalModOffer(list, buyCash(10, disc, relay), "immersiveengineering:wirecoil_copper", 8, maxUses);
        addOptionalModOffer(list, buyCash(10, disc, relay), "tfmg:coal_coke", 16, maxUses);

        // Chapter 2: Oil & Fuel Export/Import (SELL prices never discounted!), Steel, Brass, Circuits
        if (chapter >= 2) {
            addOptionalSellOffer(list, "tfmg:crude_oil_bucket", 1, new ItemStack(ModItems.CASH.get(), 12), maxUses);
            addOptionalSellOffer(list, "immersivepetroleum:crudeoil_bucket", 1, new ItemStack(ModItems.CASH.get(), 12), maxUses);
            addOptionalSellOffer(list, "tfmg:diesel_bucket", 1, new ItemStack(ModItems.CASH_BUNDLE.get(), 2), maxUses);
            addOptionalSellOffer(list, "tfmg:gasoline_bucket", 1, new ItemStack(ModItems.CASH_BUNDLE.get(), 2), maxUses);
            addOptionalSellOffer(list, "immersivepetroleum:diesel_bucket", 1, new ItemStack(ModItems.CASH_BUNDLE.get(), 2), maxUses);
            addOptionalSellOffer(list, "immersivepetroleum:gasoline_bucket", 1, new ItemStack(ModItems.CASH_BUNDLE.get(), 2), maxUses);
            addOptionalSellOffer(list, "immersiveengineering:biodiesel_bucket", 1, new ItemStack(ModItems.CASH.get(), 16), maxUses);

            addOptionalModOffer(list, buyBundles(4, disc, relay), "tfmg:diesel_bucket", 1, maxUses);
            addOptionalModOffer(list, buyBundles(4, disc, relay), "tfmg:gasoline_bucket", 1, maxUses);

            addOptionalModOffer(list, buyCash(14, disc, relay), "create:brass_ingot", 6, maxUses);
            addOptionalModOffer(list, buyCash(16, disc, relay), "create:electron_tube", 4, maxUses);
            addOptionalModOffer(list, buyBundles(2, disc, relay), "create:sturdy_sheet", 4, maxUses);
            addOptionalModOffer(list, buyCash(16, disc, relay), "immersiveengineering:ingot_steel", 6, maxUses);
            addOptionalModOffer(list, buyBundles(2, disc, relay), "immersiveengineering:component_electronic", 2, maxUses);
            addOptionalModOffer(list, buyCash(14, disc, relay), "tfmg:aluminum_ingot", 6, maxUses);
            addOptionalModOffer(list, buyBundles(3, disc, relay), "tfmg:circuit_board", 2, maxUses);
        }

        // Chapter 3: Endgame mechanisms, heavy plates, ground vehicles & aircraft
        if (chapter >= 3) {
            addOptionalModOffer(list, buyBundles(3, disc, relay), "create:precision_mechanism", 2, maxUses);
            addOptionalModOffer(list, buyBundles(2, disc, relay), "tfmg:heavy_plate", 4, maxUses);
            addOptionalModOffer(list, buyBundles(3, disc, relay), "superbwarfare:repair_tool", 1, maxUses);
            ItemStack pickup = VillagerTradeHandler.createSbwVehicleContainer("superbwarfare:sodayo_pick_up");
            addOffer(list, buyBundles(32, disc, relay), pickup, maxUses);
            ItemStack truck = VillagerTradeHandler.createSbwVehicleContainer("superbwarfare:truck");
            addOffer(list, buyBundles(32, disc, relay), truck, maxUses);
            addOptionalModOffer(list, buyBundles(4, disc, relay), "immersive_aircraft:propeller", 1, maxUses);
            addOptionalModOffer(list, buyBundles(6, disc, relay), "immersive_aircraft:engine", 1, maxUses);
            addOptionalModOffer(list, buyBundles(28, disc, relay), "immersive_aircraft:biplane", 1, maxUses);
            addOptionalModOffer(list, buyBundles(36, disc, relay), "immersive_aircraft:cargo_airship", 1, maxUses);
        }
    }

    private static final class GunBuybackGroup {
        final ItemStack sample;
        int count;

        GunBuybackGroup(ItemStack sample) {
            this.sample = sample;
            this.count = 1;
        }
    }

    private static void buildSalvageAndSupplies(Player player, MerchantOffers list, int chapter, boolean disc, boolean relay, int maxUses) {
        // Dynamic 1-click gun buyback offers from the player's inventory (ADS-free!)
        if (BallisticsConfig.ENABLE_RADIO_GUN_BUYBACK.get() && player instanceof ServerPlayer sp) {
            Map<CustomData, GunBuybackGroup> groups = new LinkedHashMap<>();
            int skippedAttached = 0;
            var inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (stack.isEmpty() || !(stack.getItem() instanceof IGun)) continue;
                if (SupplyRadioBlock.hasAnyAttachment(sp.serverLevel(), stack)) {
                    skippedAttached++;
                    continue;
                }
                CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
                if (cd == null) continue;
                GunBuybackGroup existing = groups.get(cd);
                if (existing != null) {
                    existing.count++;
                } else {
                    groups.put(cd, new GunBuybackGroup(stack.copyWithCount(1)));
                }
            }
            for (Map.Entry<CustomData, GunBuybackGroup> entry : groups.entrySet()) {
                CustomData cd = entry.getKey();
                GunBuybackGroup group = entry.getValue();
                int value = appraiseGun(group.sample, relay);
                ItemStack payout;
                if (value % 9 == 0) {
                    payout = new ItemStack(ModItems.CASH_BUNDLE.get(), Math.min(64, Math.max(1, value / 9)));
                } else if (value <= 64) {
                    payout = new ItemStack(ModItems.CASH.get(), Math.max(1, value));
                } else {
                    payout = new ItemStack(ModItems.CASH_BUNDLE.get(), Math.min(64, Math.max(1, (value + 4) / 9)));
                }
                DataComponentPredicate pred = DataComponentPredicate.builder()
                        .expect(DataComponents.CUSTOM_DATA, cd)
                        .build();
                ItemCost gunCost = new ItemCost(group.sample.getItemHolder(), 1, pred, group.sample);
                addOffer(list, gunCost, payout, group.count);
            }
            if (skippedAttached > 0) {
                sp.displayClientMessage(
                        Component.literal("\u00A7e[Supply Radio] " + skippedAttached + " gun(s) with attachments hidden by safety lock. Detach mods to sell them."),
                        false
                );
            }
        }

        // Valuables -> Survivor Cash (never discounted)
        addOffer(list, new ItemCost(Items.GOLD_INGOT, 1), new ItemStack(ModItems.CASH.get(), 2), maxUses);
        addOffer(list, new ItemCost(Items.EMERALD, 1), new ItemStack(ModItems.CASH.get(), 3), maxUses);
        addOffer(list, new ItemCost(Items.DIAMOND, 1), new ItemStack(ModItems.CASH.get(), 12), maxUses);
        addOffer(list, new ItemCost(Items.NETHERITE_SCRAP, 1), new ItemStack(ModItems.CASH_BUNDLE.get(), 4), maxUses);

        // Instant currency exchange (NEVER discounted — prevents infinite cash!)
        addOffer(list, new ItemCost(ModItems.CASH.get(), 9), new ItemStack(ModItems.CASH_BUNDLE.get(), 1), maxUses);
        addOffer(list, new ItemCost(ModItems.CASH_BUNDLE.get(), 1), new ItemStack(ModItems.CASH.get(), 9), maxUses);

        // Everyday survival supplies & packs
        addOffer(list, buyCash(6, disc, relay), new ItemStack(Items.GUNPOWDER, 16), maxUses);
        addOffer(list, buyCash(4, disc, relay), new ItemStack(Items.COAL, 16), maxUses);
        addOffer(list, buyCash(8, disc, relay), new ItemStack(Items.IRON_INGOT, 8), maxUses);
        addOffer(list, buyCash(5, disc, relay), new ItemStack(Items.LEATHER, 8), maxUses);
        addOptionalModOffer(list, buyBundles(4, disc, relay), "sophisticatedbackpacks:backpack", 1, maxUses);
        if (chapter >= 2) {
            addOptionalModOffer(list, buyBundles(9, disc, relay), "sophisticatedbackpacks:iron_backpack", 1, maxUses);
        }
    }

    private static int applyDiscount(int count, boolean goalDiscount, boolean relayUnlocked) {
        if (count <= 1) return count;
        double mult = 1.0;
        if (goalDiscount) mult *= 0.8;
        if (relayUnlocked) {
            int pct = BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get();
            mult *= Math.max(0.5, 1.0 - (pct / 100.0));
        }
        return Math.max(1, (int) Math.round(count * mult));
    }

    private static ItemCost buyCash(int count, boolean goalDiscount, boolean relayUnlocked) {
        return new ItemCost(ModItems.CASH.get(), applyDiscount(count, goalDiscount, relayUnlocked));
    }

    private static ItemCost buyBundles(int count, boolean goalDiscount, boolean relayUnlocked) {
        return new ItemCost(ModItems.CASH_BUNDLE.get(), applyDiscount(count, goalDiscount, relayUnlocked));
    }

    private static void addOffer(MerchantOffers list, ItemCost cost, ItemStack result, int maxUses) {
        if (result == null || result.isEmpty()) return;
        list.add(new MerchantOffer(cost, result, maxUses, 0, 0.0f));
    }

    private static void addOptionalModOffer(MerchantOffers list, ItemCost cost, String itemId, int count, int maxUses) {
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId));
        if (opt.isPresent() && opt.get() != Items.AIR) {
            list.add(new MerchantOffer(cost, new ItemStack(opt.get(), count), maxUses, 0, 0.0f));
        }
    }

    private static void addOptionalSellOffer(MerchantOffers list, String itemId, int sellCount, ItemStack reward, int maxUses) {
        if (reward == null || reward.isEmpty()) return;
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId));
        if (opt.isPresent() && opt.get() != Items.AIR) {
            list.add(new MerchantOffer(new ItemCost(opt.get(), sellCount), reward, maxUses, 0, 0.0f));
        }
    }

    private static ItemStack loadedGun(String gunId, String mode, int magAmmo) {
        return TieredLootModifier.createLoadedGun(gunId, mode, magAmmo);
    }

    private static ItemStack ammo(String ammoId, int count) {
        return TieredLootModifier.createAmmo(ammoId, count);
    }

    private static ItemStack att(String attId) {
        return TieredLootModifier.createAttachment(attId);
    }

    @Override
    public void setTradingPlayer(Player player) {
        this.tradingPlayer = player;
    }

    @Override
    public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.EXPERIENCE_ORB_PICKUP;
    }

    @Override
    public boolean isClientSide() {
        return this.tradingPlayer != null && this.tradingPlayer.level().isClientSide;
    }
}
