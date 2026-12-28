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
 * All channel offers and gun buyback values are editable via config/undead_realm_radio_trades.json
 * (auto-reloads on file edit or /undeadrealm radio reload).
 */
public final class SupplyRadioMerchant implements Merchant {
    public static final int CHANNEL_COUNT = 6;

    private static final String[] FALLBACK_TITLES = {
            "89.4 MHz \u2022 Arms & Ammo",
            "94.2 MHz \u2022 Attachments & FMJ",
            "101.8 MHz \u2022 Medic, Food & Defense",
            "105.5 MHz \u2022 Industrial, Oil & Vehicles",
            "107.6 MHz \u2022 Salvage & RC Exchange",
            "111.4 MHz \u2022 Bio-Salvage (Spore)"
    };

    private Player tradingPlayer;
    private MerchantOffers offers;

    private SupplyRadioMerchant(Player player, int channel, int chapter, boolean discounted, boolean relayUnlocked) {
        this.tradingPlayer = player;
        this.offers = buildOffers(player, channel, chapter, discounted, relayUnlocked, BallisticsConfig.RADIO_MAX_USES_PER_SESSION.get());
    }

    public static String getChannelTitle(int channel) {
        int idx = Math.floorMod(channel, CHANNEL_COUNT);
        RadioTradesConfig.TradesFile cfg = RadioTradesConfig.get();
        if (cfg != null && cfg.channels != null) {
            for (RadioTradesConfig.ChannelConfig c : cfg.channels) {
                if (c != null && c.channel == idx && c.title != null && !c.title.isBlank()) {
                    return c.title;
                }
            }
        }
        return FALLBACK_TITLES[idx];
    }

    public record BioSurgeInfo(String itemId, String displayName, int bonusPct) {}

    public static BioSurgeInfo getDailyBioSurge() {
        RadioTradesConfig.TradesFile cfg = RadioTradesConfig.get();
        if (cfg == null || cfg.channels == null) return null;
        java.util.List<String> candidates = new java.util.ArrayList<>();
        for (RadioTradesConfig.ChannelConfig chCfg : cfg.channels) {
            if (chCfg == null || chCfg.channel != 5 || chCfg.offers == null) continue;
            for (RadioTradesConfig.OfferEntry offer : chCfg.offers) {
                if (offer == null || offer.cost == null || offer.result == null) continue;
                if (offer.cost.item == null || !offer.cost.item.toLowerCase(Locale.ROOT).startsWith("spore:")) continue;
                if (offer.result.item == null) continue;
                String res = offer.result.item.toLowerCase(Locale.ROOT);
                if (!res.endsWith(":cash") && !res.endsWith(":cash_bundle")) continue;
                candidates.add(offer.cost.item);
            }
            break;
        }
        if (candidates.isEmpty()) return null;
        long day = BloodMoonHandler.getLocalNow().toLocalDate().toEpochDay();
        int idx = Math.floorMod((int) (day * 31L + 17L), candidates.size());
        String itemId = candidates.get(idx);
        String displayName = itemId;
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl != null) {
            Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(rl);
            if (opt.isPresent() && opt.get() != Items.AIR) {
                displayName = new ItemStack(opt.get()).getHoverName().getString();
            }
        }
        return new BioSurgeInfo(itemId, displayName, 50);
    }

    public static void openFor(ServerPlayer player, int channel) {
        int idx = Math.floorMod(channel, CHANNEL_COUNT);
        CommunitySavedData data = CommunitySavedData.get(player.serverLevel().getServer().overworld());
        boolean chaptersEnabled = BallisticsConfig.ENABLE_SERVER_CHAPTERS.get();
        int chapter = chaptersEnabled ? data.getChapter() : 3;
        boolean discounted = data.isRadioDiscountActive();
        boolean relayUnlocked = BallisticsConfig.ENABLE_ORBITAL_RELAY.get() && data.isRelayUnlocked();

        String title = getChannelTitle(idx)
                + (chaptersEnabled ? " [Ch." + chapter + "]" : "")
                + (discounted ? " \u2605-20%" : "")
                + (relayUnlocked ? " \uD83D\uDEF0" : "")
                + ((idx == 5 && getDailyBioSurge() != null) ? " \u26A1+50%" : "");

        SupplyRadioMerchant merchant = new SupplyRadioMerchant(player, idx, chapter, discounted, relayUnlocked);
        merchant.openTradingScreen(player, Component.literal(title), 5);
    }

    public static int appraiseGun(ItemStack stack) {
        return appraiseGun(stack, false);
    }

    public static int appraiseGun(ItemStack stack, boolean relayUnlocked) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IGun iGun)) return 0;
        RadioTradesConfig.TradesFile cfg = RadioTradesConfig.get();
        ResourceLocation gunId = iGun.getGunId(stack);
        int base = cfg.defaultBuybackByType.getOrDefault("default", 15);
        if (gunId != null) {
            String idKey = gunId.toString().toLowerCase(Locale.ROOT);
            Integer exact = cfg.gunBuybackPrices.get(idKey);
            if (exact != null) {
                base = exact;
            } else {
                Optional<CommonGunIndex> optIdx = TimelessAPI.getCommonGunIndex(gunId);
                if (optIdx.isPresent()) {
                    String type = optIdx.get().getType();
                    if (type != null) {
                        base = cfg.defaultBuybackByType.getOrDefault(type.toLowerCase(Locale.ROOT), base);
                    }
                }
            }
        }
        if (relayUnlocked) {
            int bonusPct = BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get();
            base = Math.max(base, (int) Math.round(base * (1.0 + bonusPct / 100.0)));
        }
        // Anti-arbitrage: never pay more than 90% of the cheapest possible (fully discounted) radio price
        // of the same gun, so buy-then-resell loops can never profit.
        if (gunId != null) {
            int lowest = lowestRadioBuyPrice(cfg, gunId.toString());
            if (lowest > 0) {
                base = Math.min(base, Math.max(1, (int) Math.floor(lowest * 0.9)));
            }
        }
        return base;
    }

    private static int lowestRadioBuyPrice(RadioTradesConfig.TradesFile cfg, String gunId) {
        int best = -1;
        if (cfg == null || cfg.channels == null) return best;
        for (RadioTradesConfig.ChannelConfig ch : cfg.channels) {
            if (ch == null || ch.offers == null) continue;
            for (RadioTradesConfig.OfferEntry o : ch.offers) {
                if (o == null || o.cost == null || o.result == null || o.result.tacz_gun == null) continue;
                if (!gunId.equalsIgnoreCase(o.result.tacz_gun)) continue;
                int unit;
                if (o.cost.item != null && o.cost.item.endsWith(":cash_bundle")) unit = 9;
                else if (o.cost.item != null && o.cost.item.endsWith(":cash")) unit = 1;
                else continue;
                int cnt = Math.min(64, Math.max(1, o.cost.count));
                if (o.discountable) cnt = Math.min(cnt, applyDiscount(cnt, true, true));
                int price = cnt * unit;
                if (best < 0 || price < best) best = price;
            }
        }
        return best;
    }

    /** Exchange only an exact shortfall on trade selection. No drops or partial conversions. */
    public void makeChange(ServerPlayer player,ItemCost cost) {
        if(player!=tradingPlayer)return;
        Item want=cost.item().value(),cash=ModItems.CASH.get(),bundle=ModItems.CASH_BUNDLE.get();
        if(want!=cash && want!=bundle)return;
        var inv=player.getInventory();
        Item other=want==cash?bundle:cash;
        int have=0,available=0;
        var source=new ItemStack(other);
        var result=new ItemStack(want);
        for(var stack:inv.items) {
            if(ItemStack.isSameItemSameComponents(stack,result))have+=stack.getCount();
            if(ItemStack.isSameItemSameComponents(stack,source))available+=stack.getCount();
        }
        int missing=cost.count()-have;
        if(missing<=0)return;
        int consume=want==bundle?missing*9:(missing+8)/9;
        if(available<consume) {
            player.displayClientMessage(Component.literal("Insufficient credits • need "+(cost.count()*(want==bundle?9:1))+" RC"),true);
            return;
        }
        var copy=inv.items.stream().map(ItemStack::copy).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        int left=consume;
        for(var stack:copy)if(ItemStack.isSameItemSameComponents(stack,source)) {
            int take=Math.min(stack.getCount(),left);
            stack.shrink(take); left-=take;
        }
        int give=want==bundle?missing:consume*9;
        for(int pass=0;pass<2;pass++)for(int i=0;i<copy.size() && give>0;i++) {
            ItemStack stack=copy.get(i);
            if(pass==0 && !ItemStack.isSameItemSameComponents(stack,result) || pass==1 && !stack.isEmpty())continue;
            int count=stack.getCount(),n=Math.min(give,result.getMaxStackSize()-count);
            copy.set(i,result.copyWithCount(count+n));give-=n;
        }
        if(give!=0) {
            player.displayClientMessage(Component.literal("Free a slot to exchange credits."),true);
            return;
        }
        for(int i=0;i<copy.size();i++)if(!ItemStack.matches(copy.get(i),inv.items.get(i)))inv.setItem(i,copy.get(i));
        inv.setChanged();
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

    private static final class GunBuybackGroup {
        final ItemStack sample;
        int count;

        GunBuybackGroup(ItemStack sample) {
            this.sample = sample;
            this.count = 1;
        }
    }

    private static MerchantOffers buildOffers(Player player, int channel, int chapter, boolean discounted, boolean relay, int maxUses) {
        MerchantOffers list = new MerchantOffers();

        // Channel 4 (Salvage): Dynamic 1-click gun buyback offers from player's inventory (ADS-free!)
        if (channel == 4 && BallisticsConfig.ENABLE_RADIO_GUN_BUYBACK.get() && player instanceof ServerPlayer sp) {
            appendInventoryGunBuybacks(sp, list, relay);
        }

        // Channel 5 (Bio-Salvage): determine today's +50% Daily Bio-Research Surge item
        BioSurgeInfo bioSurge = (channel == 5) ? getDailyBioSurge() : null;
        MerchantOffer surgedFirst = null;

        // Load configured channel offers from config/undead_realm_radio_trades.json
        RadioTradesConfig.TradesFile cfg = RadioTradesConfig.get();
        if (cfg != null && cfg.channels != null) {
            for (RadioTradesConfig.ChannelConfig chCfg : cfg.channels) {
                if (chCfg == null || chCfg.channel != channel || chCfg.offers == null) continue;
                for (RadioTradesConfig.OfferEntry offer : chCfg.offers) {
                    if (offer == null || offer.cost == null || offer.result == null) continue;
                    if (offer.chapter > chapter) continue;
                    if (offer.cost.item == null || offer.cost.item.isBlank()) continue;

                    ResourceLocation costRl = ResourceLocation.tryParse(offer.cost.item);
                    if (costRl == null) {
                        UndeadRealmBallistics.LOGGER.warn("[Supply Radio] Skipping offer with invalid cost item ID: '{}'", offer.cost.item);
                        continue;
                    }
                    Optional<Item> optCostItem = BuiltInRegistries.ITEM.getOptional(costRl);
                    if (optCostItem.isEmpty() || optCostItem.get() == Items.AIR) continue;

                    int costCount = Math.min(64, Math.max(1, offer.cost.count));
                    if (offer.discountable) {
                        costCount = applyDiscount(costCount, discounted, relay);
                    }
                    costCount = Math.min(64, Math.max(1, costCount));
                    ItemStack result = RadioTradesConfig.resolveResult(offer.result);
                    if (result == null || result.isEmpty()) continue;

                    if (bioSurge != null && offer.cost.item.equalsIgnoreCase(bioSurge.itemId())
                            && offer.result.item != null
                            && (offer.result.item.toLowerCase(Locale.ROOT).endsWith(":cash")
                            || offer.result.item.toLowerCase(Locale.ROOT).endsWith(":cash_bundle"))) {
                        boolean isBundle = offer.result.item.toLowerCase(Locale.ROOT).endsWith(":cash_bundle");
                        int baseCash = result.getCount() * (isBundle ? 9 : 1);
                        int boostedCash = Math.max(baseCash + 1, (int) Math.round(baseCash * (1.0 + bioSurge.bonusPct() / 100.0)));
                        ItemStack boosted;
                        if (boostedCash % 9 == 0) {
                            boosted = new ItemStack(ModItems.CASH_BUNDLE.get(), Math.min(64, Math.max(1, boostedCash / 9)));
                        } else if (boostedCash <= 64) {
                            boosted = new ItemStack(ModItems.CASH.get(), Math.max(1, boostedCash));
                        } else {
                            boosted = new ItemStack(ModItems.CASH_BUNDLE.get(), Math.min(64, Math.max(1, (boostedCash + 4) / 9)));
                        }
                        surgedFirst = new MerchantOffer(new ItemCost(optCostItem.get(), costCount), boosted, maxUses, 0, 0.0f);
                        continue;
                    }

                    addOffer(list, new ItemCost(optCostItem.get(), costCount), result, maxUses);
                }
                break;
            }
        }
        if (surgedFirst != null) {
            list.add(0, surgedFirst);
        }
        return list;
    }

    private static void appendInventoryGunBuybacks(ServerPlayer sp, MerchantOffers list, boolean relay) {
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

    static int applyDiscount(int count, boolean goalDiscount, boolean relayUnlocked) {
        if (count <= 1) return count;
        double mult = 1.0;
        if (goalDiscount) mult *= 0.8;
        if (relayUnlocked) {
            int pct = BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get();
            mult *= Math.max(0.5, 1.0 - (pct / 100.0));
        }
        return Math.max(1, (int) Math.round(count * mult));
    }

    private static void addOffer(MerchantOffers list, ItemCost cost, ItemStack result, int maxUses) {
        if (result == null || result.isEmpty()) return;
        list.add(new MerchantOffer(cost, result, maxUses, 0, 0.0f));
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
