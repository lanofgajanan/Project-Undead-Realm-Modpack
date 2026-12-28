package com.undeadrealm.ballistics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Hot-reloading JSON config for Supply Radio / Black Market trades and gun buyback prices.
 * File location: config/undead_realm_radio_trades.json
 *
 * Edit prices, items, channels, or gun buyback values anytime without recompiling or restarting:
 * the file automatically reloads whenever its modification timestamp changes, or manually via
 * /undeadrealm radio reload.
 */
public final class RadioTradesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String FILE_NAME = "undead_realm_radio_trades.json";

    private static volatile TradesFile cached = null;
    private static volatile long lastModifiedMillis = -1L;

    public static final class TradesFile {
        public String _readme;
        public Map<String, Integer> gunBuybackPrices = new LinkedHashMap<>();
        public Map<String, Integer> defaultBuybackByType = new LinkedHashMap<>();
        public List<ChannelConfig> channels = new ArrayList<>();
    }

    public static final class ChannelConfig {
        public int channel;
        public String title;
        public List<OfferEntry> offers = new ArrayList<>();

        public ChannelConfig() {}

        public ChannelConfig(int channel, String title, List<OfferEntry> offers) {
            this.channel = channel;
            this.title = title;
            this.offers = offers;
        }
    }

    public static final class OfferEntry {
        public int chapter = 1;
        public boolean discountable = true;
        public ItemSpec cost;
        public ResultSpec result;

        public OfferEntry() {}

        public OfferEntry(int chapter, boolean discountable, ItemSpec cost, ResultSpec result) {
            this.chapter = chapter;
            this.discountable = discountable;
            this.cost = cost;
            this.result = result;
        }
    }

    public static final class ItemSpec {
        public String item;
        public int count = 1;

        public ItemSpec() {}

        public ItemSpec(String item, int count) {
            this.item = item;
            this.count = count;
        }
    }

    public static final class ResultSpec {
        public String item;
        public int count = 1;
        public String tacz_gun;
        public String fire_mode;
        public Integer mag_ammo;
        public String tacz_ammo;
        public Integer tacz_ammo_box;
        public String tacz_attachment;
        public String potion;
        public String sbw_vehicle;

        public ResultSpec() {}
    }

    public static Path getConfigPath() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    public static synchronized TradesFile get() {
        Path path = getConfigPath();
        if (!Files.exists(path)) {
            TradesFile defaults = createDefaults();
            writeFile(path, defaults);
            cached = defaults;
            lastModifiedMillis = safeLastModified(path);
            UndeadRealmBallistics.LOGGER.info("[Supply Radio] Generated default trade config at {}", path);
            return cached;
        }

        long mtime = safeLastModified(path);
        if (cached != null && mtime == lastModifiedMillis) {
            return cached;
        }

        TradesFile loaded = readFile(path);
        if (loaded != null && loaded.channels != null && !loaded.channels.isEmpty()) {
            normalize(loaded);
            if (mergeMissingDefaultChannels(loaded)) {
                writeFile(path, loaded);
                mtime = safeLastModified(path);
            }
            cached = loaded;
            lastModifiedMillis = mtime;
            UndeadRealmBallistics.LOGGER.info("[Supply Radio] Loaded trade config: {}", summarize(loaded));
        } else if (cached == null) {
            UndeadRealmBallistics.LOGGER.warn("[Supply Radio] Invalid {} — using built-in defaults until fixed.", FILE_NAME);
            cached = createDefaults();
            lastModifiedMillis = mtime;
        } else {
            UndeadRealmBallistics.LOGGER.warn("[Supply Radio] Failed to reload {}; keeping previous valid config.", FILE_NAME);
            lastModifiedMillis = mtime;
        }
        return cached;
    }

    public static synchronized String reloadNow() {
        lastModifiedMillis = -1L;
        Path path = getConfigPath();
        if (!Files.exists(path)) {
            get();
            return "Generated default " + FILE_NAME + " (" + summarize(cached) + ")";
        }
        TradesFile loaded = readFile(path);
        if (loaded == null || loaded.channels == null || loaded.channels.isEmpty()) {
            return "ERROR: Failed to parse " + FILE_NAME + " — check server logs. Keeping previous config.";
        }
        normalize(loaded);
        boolean migrated = mergeMissingDefaultChannels(loaded);
        if (migrated) {
            writeFile(path, loaded);
        }
        cached = loaded;
        lastModifiedMillis = safeLastModified(path);
        return (migrated ? "Migrated & reloaded " : "Reloaded ") + FILE_NAME + ": " + summarize(loaded);
    }

    public static synchronized String resetToDefaults() {
        Path path = getConfigPath();
        try {
            if (Files.exists(path)) {
                Path bak = path.resolveSibling(FILE_NAME + ".bak");
                Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.warn("[Supply Radio] Could not back up {}: {}", FILE_NAME, t.getMessage());
        }
        TradesFile defaults = createDefaults();
        writeFile(path, defaults);
        cached = defaults;
        lastModifiedMillis = safeLastModified(path);
        return "Reset " + FILE_NAME + " to defaults (backup saved as .bak). " + summarize(defaults);
    }

    private static String summarize(TradesFile f) {
        int offers = 0;
        if (f.channels != null) {
            for (ChannelConfig c : f.channels) {
                if (c != null && c.offers != null) offers += c.offers.size();
            }
        }
        int guns = f.gunBuybackPrices != null ? f.gunBuybackPrices.size() : 0;
        int chCount = f.channels != null ? f.channels.size() : 0;
        return offers + " offers across " + chCount + " channels, " + guns + " gun buyback prices";
    }

    private static void normalize(TradesFile f) {
        if (f.gunBuybackPrices == null) f.gunBuybackPrices = new LinkedHashMap<>();
        if (f.defaultBuybackByType == null) f.defaultBuybackByType = new LinkedHashMap<>();
        // Normalize gun IDs to lowercase keys
        Map<String, Integer> normGuns = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : f.gunBuybackPrices.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                normGuns.put(e.getKey().toLowerCase(Locale.ROOT), Math.max(1, e.getValue()));
            }
        }
        f.gunBuybackPrices = normGuns;
        Map<String, Integer> normTypes = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : f.defaultBuybackByType.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                normTypes.put(e.getKey().toLowerCase(Locale.ROOT), Math.max(1, e.getValue()));
            }
        }
        f.defaultBuybackByType = normTypes;
    }

    private static boolean mergeMissingDefaultChannels(TradesFile loaded) {
        if (loaded == null) return false;
        if (loaded.channels == null) loaded.channels = new ArrayList<>();
        TradesFile defaults = createDefaults();
        boolean changed = false;

        for (ChannelConfig defCh : defaults.channels) {
            ChannelConfig existing = null;
            for (ChannelConfig c : loaded.channels) {
                if (c != null && c.channel == defCh.channel) {
                    existing = c;
                    break;
                }
            }
            if (existing == null) {
                loaded.channels.add(defCh);
                UndeadRealmBallistics.LOGGER.info("[Supply Radio] Auto-added missing default channel {} ({}) with {} offers.",
                        defCh.channel, defCh.title, defCh.offers.size());
                changed = true;
            } else if (defCh.channel == 0) {
                if (existing.offers == null) existing.offers = new ArrayList<>();
                boolean hasAmmoBox = false;
                for (OfferEntry o : existing.offers) {
                    if (o != null && o.result != null && o.result.tacz_ammo_box != null) {
                        hasAmmoBox = true;
                        break;
                    }
                }
                if (!hasAmmoBox) {
                    int added = 0;
                    for (OfferEntry defOffer : defCh.offers) {
                        if (defOffer != null && defOffer.result != null && defOffer.result.tacz_ammo_box != null) {
                            existing.offers.add(defOffer);
                            added++;
                        }
                    }
                    if (added > 0) {
                        UndeadRealmBallistics.LOGGER.info("[Supply Radio] Auto-added {} default Ammo Box offer(s) to Channel 0.", added);
                        changed = true;
                    }
                }
            } else if (defCh.channel == 3) {
                if (existing.offers == null) existing.offers = new ArrayList<>();
                boolean hasCopperBuy = false;
                for (OfferEntry o : existing.offers) {
                    if (o != null && o.result != null && "minecraft:copper_ingot".equalsIgnoreCase(o.result.item)) {
                        hasCopperBuy = true;
                        break;
                    }
                }
                if (!hasCopperBuy) {
                    for (OfferEntry defOffer : defCh.offers) {
                        if (defOffer != null && defOffer.result != null && "minecraft:copper_ingot".equalsIgnoreCase(defOffer.result.item)) {
                            existing.offers.add(defOffer);
                            UndeadRealmBallistics.LOGGER.info("[Supply Radio] Auto-added default Copper Ingot buy offer to Channel 3.");
                            changed = true;
                            break;
                        }
                    }
                }
            } else if (defCh.channel == 4) {
                if (existing.offers == null) existing.offers = new ArrayList<>();
                boolean hasCopperSell = false;
                for (OfferEntry o : existing.offers) {
                    if (o != null && o.cost != null && "minecraft:copper_ingot".equalsIgnoreCase(o.cost.item)) {
                        hasCopperSell = true;
                        break;
                    }
                }
                if (!hasCopperSell) {
                    for (OfferEntry defOffer : defCh.offers) {
                        if (defOffer != null && defOffer.cost != null && "minecraft:copper_ingot".equalsIgnoreCase(defOffer.cost.item)) {
                            existing.offers.add(0, defOffer);
                            UndeadRealmBallistics.LOGGER.info("[Supply Radio] Auto-added default Copper Ingot sell offer to Channel 4.");
                            changed = true;
                            break;
                        }
                    }
                }
            } else if (defCh.channel == 5) {
                if (existing.offers == null) existing.offers = new ArrayList<>();
                // Tumors can be multiplied by crafting with four biomass in Spore 2.2.0j.
                changed |= existing.offers.removeIf(o -> o!=null && o.cost!=null && "spore:tumor".equals(o.cost.item));
                for (OfferEntry o:existing.offers) {
                    if(o==null || o.cost==null || o.result==null || o.cost.item==null || o.cost.count<=1 ||
                        !o.cost.item.startsWith("spore:") || !(CASH.equals(o.result.item) || BUNDLE.equals(o.result.item))) continue;
                    if(defCh.offers.stream().noneMatch(d->o.cost.item.equals(d.cost.item))) continue;
                    double rc=o.result.count*(BUNDLE.equals(o.result.item)?9.0:1.0);
                    o.result.count=(int)Math.clamp(Math.rint(rc/o.cost.count),1,64);
                    o.result.item=CASH;
                    o.cost.count=1;
                    changed=true;
                }
                for (OfferEntry defOffer : defCh.offers) {
                    if (defOffer == null || defOffer.result == null || defOffer.result.item == null) continue;
                    String resId = defOffer.result.item;
                    if (!resId.startsWith("spore:")) continue;
                    boolean found = false;
                    for (OfferEntry o : existing.offers) {
                        if (o != null && o.result != null && resId.equalsIgnoreCase(o.result.item)) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) {
                        existing.offers.add(defOffer);
                        UndeadRealmBallistics.LOGGER.info("[Supply Radio] Auto-added default Ch.3 Bio-Research buy offer ({}) to Channel 5.", resId);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private static long safeLastModified(Path path) {
        try {
            FileTime ft = Files.getLastModifiedTime(path);
            return ft != null ? ft.toMillis() : -1L;
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static TradesFile readFile(Path path) {
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, TradesFile.class);
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.error("[Supply Radio] Error reading {}: {}", path, t.getMessage());
            return null;
        }
    }

    private static void writeFile(Path path, TradesFile data) {
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(data, w);
            }
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.error("[Supply Radio] Error writing {}: {}", path, t.getMessage());
        }
    }

    static ItemStack resolveResult(ResultSpec r) {
        if (r == null) return ItemStack.EMPTY;
        try {
            if (r.tacz_gun != null && !r.tacz_gun.isBlank()) {
                String mode = (r.fire_mode != null && !r.fire_mode.isBlank()) ? r.fire_mode : "SEMI";
                int mag = r.mag_ammo != null ? Math.max(0, r.mag_ammo) : 0;
                return TieredLootModifier.createLoadedGun(r.tacz_gun, mode, mag);
            }
            if (r.tacz_ammo_box != null) {
                return SupplyDropHandler.createAmmoBox(
                        r.tacz_ammo_box,
                        r.tacz_ammo,
                        (r.tacz_ammo != null && !r.tacz_ammo.isBlank()) ? Math.max(0, r.count) : 0
                );
            }
            if (r.tacz_ammo != null && !r.tacz_ammo.isBlank()) {
                return TieredLootModifier.createAmmo(r.tacz_ammo, Math.max(1, r.count));
            }
            if (r.tacz_attachment != null && !r.tacz_attachment.isBlank()) {
                return TieredLootModifier.createAttachment(r.tacz_attachment);
            }
            if (r.sbw_vehicle != null && !r.sbw_vehicle.isBlank()) {
                return VillagerTradeHandler.createSbwVehicleContainer(r.sbw_vehicle);
            }
            if (r.potion != null && !r.potion.isBlank()) {
                String p = r.potion.toLowerCase(Locale.ROOT);
                if ("splash_strong_healing".equals(p)) {
                    return PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING);
                }
                if ("regeneration".equals(p)) {
                    return PotionContents.createItemStack(Items.POTION, Potions.REGENERATION);
                }
                boolean splash = p.startsWith("splash:");
                String potId = splash ? p.substring("splash:".length()) : p;
                if (!potId.contains(":")) potId = "minecraft:" + potId;
                ResourceLocation potRl = ResourceLocation.tryParse(potId);
                if (potRl == null) return ItemStack.EMPTY;
                Optional<Holder.Reference<Potion>> opt = BuiltInRegistries.POTION.getHolder(potRl);
                if (opt.isPresent()) {
                    return PotionContents.createItemStack(splash ? Items.SPLASH_POTION : Items.POTION, opt.get());
                }
                return ItemStack.EMPTY;
            }
            if (r.item != null && !r.item.isBlank()) {
                ResourceLocation itemRl = ResourceLocation.tryParse(r.item);
                if (itemRl == null) return ItemStack.EMPTY;
                Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(itemRl);
                if (opt.isPresent() && opt.get() != Items.AIR) {
                    int maxStack = Math.max(1, opt.get().getDefaultMaxStackSize());
                    return new ItemStack(opt.get(), Math.max(1, Math.min(maxStack, r.count)));
                }
            }
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.warn("[Supply Radio] Skipping invalid trade result ({}): {}",
                    r.item != null ? r.item : r.tacz_gun, t.getMessage());
        }
        return ItemStack.EMPTY;
    }

    // =========================================================================
    // Default Trade Table Builders
    // =========================================================================
    private static final String CASH = "undead_realm_ballistics:cash";
    private static final String BUNDLE = "undead_realm_ballistics:cash_bundle";

    private static OfferEntry buyCash(int chapter, int costCash, ResultSpec res) {
        return new OfferEntry(chapter, true, new ItemSpec(CASH, costCash), res);
    }

    private static OfferEntry buyBundle(int chapter, int costBundles, ResultSpec res) {
        return new OfferEntry(chapter, true, new ItemSpec(BUNDLE, costBundles), res);
    }

    private static OfferEntry sell(int chapter, String sellItem, int sellCount, String rewardItem, int rewardCount) {
        return new OfferEntry(chapter, false, new ItemSpec(sellItem, sellCount), resItem(rewardItem, rewardCount));
    }

    private static ResultSpec resItem(String item, int count) {
        ResultSpec r = new ResultSpec();
        r.item = item;
        r.count = count;
        return r;
    }

    private static ResultSpec resGun(String gunId, String mode, int mag) {
        ResultSpec r = new ResultSpec();
        r.tacz_gun = gunId;
        r.fire_mode = mode;
        r.mag_ammo = mag;
        r.count = 1;
        return r;
    }

    private static ResultSpec resAmmo(String ammoId, int count) {
        ResultSpec r = new ResultSpec();
        r.tacz_ammo = ammoId;
        r.count = count;
        return r;
    }

    private static ResultSpec resAmmoBox(int level) {
        ResultSpec r = new ResultSpec();
        r.tacz_ammo_box = level;
        r.count = 1;
        return r;
    }

    private static ResultSpec resAtt(String attId) {
        ResultSpec r = new ResultSpec();
        r.tacz_attachment = attId;
        r.count = 1;
        return r;
    }

    private static ResultSpec resPotion(String key) {
        ResultSpec r = new ResultSpec();
        r.potion = key;
        r.count = 1;
        return r;
    }

    private static ResultSpec resVehicle(String entityType) {
        ResultSpec r = new ResultSpec();
        r.sbw_vehicle = entityType;
        r.count = 1;
        return r;
    }

    public static TradesFile createDefaults() {
        TradesFile f = new TradesFile();
        f._readme = "Edit Supply Radio trades & gun buyback prices here (no restart needed — auto-reloads on save, or run /undeadrealm radio reload). "
                + "Fields: channel (0-5), chapter (1-3), discountable (true=affected by Goal/Relay discounts; keep false for sell/exchange!), "
                + "cost:{item,count}, result:{item,count} OR special keys: tacz_gun(+fire_mode,mag_ammo), tacz_ammo(+count), tacz_ammo_box(0=iron,1=gold,2=diamond), tacz_attachment, potion(splash_strong_healing|regeneration|minecraft:id|splash:minecraft:id), sbw_vehicle. "
                + "Un-modded TaCZ guns in your inventory also auto-appear at the top of Channel 4 (Salvage). Channel 5 (Bio-Salvage) buys Spore drops.";

        // Gun buyback prices (in single Survivor Cash; 9 Cash = 1 Cash Stack)
        f.gunBuybackPrices.put("tacz:glock_17", 18);
        f.gunBuybackPrices.put("tacz:m1911", 18);
        f.gunBuybackPrices.put("tacz:cz75", 18);
        f.gunBuybackPrices.put("tacz:m9a4", 18);
        f.gunBuybackPrices.put("tacz:db_short", 18);
        f.gunBuybackPrices.put("tacz:db_long", 20);
        f.gunBuybackPrices.put("tacz:uzi", 22);
        f.gunBuybackPrices.put("tacz:hk_mp5a5", 22);
        f.gunBuybackPrices.put("tacz:kar98", 24);
        f.gunBuybackPrices.put("tacz:m870", 20);
        f.gunBuybackPrices.put("tacz:p90", 23);
        f.gunBuybackPrices.put("tacz:vector45", 23);
        f.gunBuybackPrices.put("tacz:spas_12", 24);
        f.gunBuybackPrices.put("tacz:ak47", 27);
        f.gunBuybackPrices.put("tacz:ak74m", 27);
        f.gunBuybackPrices.put("tacz:ak12", 30);
        f.gunBuybackPrices.put("tacz:m4a1", 30);

        f.defaultBuybackByType.put("pistol", 18);
        f.defaultBuybackByType.put("smg", 22);
        f.defaultBuybackByType.put("shotgun", 22);
        f.defaultBuybackByType.put("rifle", 27);
        f.defaultBuybackByType.put("sniper", 30);
        f.defaultBuybackByType.put("mg", 32);
        f.defaultBuybackByType.put("rpg", 36);
        f.defaultBuybackByType.put("default", 20);

        // Channel 0: Arms & Ammo
        List<OfferEntry> ch0 = new ArrayList<>();
        ch0.add(buyCash(1, 6, resAmmo("tacz:9mm", 12)));
        ch0.add(buyCash(1, 6, resAmmo("tacz:12g", 8)));
        ch0.add(buyCash(1, 7, resAmmo("tacz:45acp", 10)));
        ch0.add(buyCash(1, 8, resAmmo("tacz:357mag", 6)));
        ch0.add(buyCash(1, 9, resAmmo("tacz:792x57", 8)));
        ch0.add(buyCash(1, 36, resGun("tacz:glock_17", "SEMI", 17)));
        ch0.add(buyCash(1, 36, resGun("tacz:m1911", "SEMI", 7)));
        ch0.add(buyBundle(1, 4, resGun("tacz:cz75", "SEMI", 16)));
        ch0.add(buyBundle(1, 4, resGun("tacz:m9a4", "SEMI", 17)));
        ch0.add(buyCash(1, 36, resGun("tacz:db_short", "SEMI", 2)));
        ch0.add(buyCash(2, 10, resAmmo("tacz:57x28", 16)));
        ch0.add(buyCash(2, 10, resAmmo("tacz:308", 6)));
        ch0.add(buyCash(2, 12, resAmmo("tacz:545x39", 10)));
        ch0.add(buyCash(2, 12, resAmmo("tacz:556x45", 10)));
        ch0.add(buyCash(2, 12, resAmmo("tacz:762x39", 10)));
        ch0.add(buyCash(2, 40, resGun("tacz:m870", "SEMI", 5)));
        ch0.add(buyBundle(2, 6, resGun("tacz:uzi", "AUTO", 20)));
        ch0.add(buyBundle(2, 7, resGun("tacz:hk_mp5a5", "AUTO", 30)));
        ch0.add(buyBundle(2, 7, resGun("tacz:p90", "AUTO", 50)));
        ch0.add(buyBundle(2, 7, resGun("tacz:vector45", "AUTO", 20)));
        ch0.add(buyBundle(2, 8, resGun("tacz:spas_12", "SEMI", 5)));
        ch0.add(buyBundle(3, 3, resAmmo("tacz:50bmg", 6)));
        ch0.add(buyBundle(3, 12, resGun("tacz:ak47", "AUTO", 30)));
        ch0.add(buyBundle(3, 14, resGun("tacz:m4a1", "AUTO", 30)));
        ch0.add(buyBundle(1, 2, resAmmoBox(0)));
        ch0.add(buyBundle(2, 5, resAmmoBox(1)));
        ch0.add(buyBundle(3, 10, resAmmoBox(2)));
        f.channels.add(new ChannelConfig(0, "89.4 MHz \u2022 Arms & Ammo", ch0));

        // Channel 1: Attachments & FMJ
        List<OfferEntry> ch1 = new ArrayList<>();
        ch1.add(buyCash(1, 12, resAtt("tacz:grip_vertical_military")));
        ch1.add(buyCash(1, 12, resAtt("tacz:grip_td")));
        ch1.add(buyCash(1, 18, resAtt("tacz:sight_coyote")));
        ch1.add(buyCash(1, 18, resAtt("tacz:sight_t2")));
        ch1.add(buyBundle(2, 2, resAtt("tacz:extended_mag_1")));
        ch1.add(buyBundle(2, 3, resAtt("tacz:scope_acog_ta31")));
        ch1.add(buyBundle(2, 3, resAtt("tacz:scope_lpvo_1_6")));
        ch1.add(buyBundle(2, 2, resAtt("tacz:stock_moe")));
        ch1.add(buyBundle(2, 4, resAtt("tacz:stock_sba3")));
        ch1.add(buyBundle(2, 5, resAtt("tacz:muzzle_silencer_wraith")));
        ch1.add(buyBundle(2, 5, resAtt("tacz:muzzle_silencer_phantom_s1")));
        ch1.add(buyBundle(2, 5, resAtt("tacz:muzzle_silencer_mirage")));
        ch1.add(buyBundle(3, 9, resAtt("tacz:ammo_mod_fmj")));
        ch1.add(buyBundle(3, 10, resAtt("tacz:ammo_mod_hp")));
        ch1.add(buyBundle(3, 12, resAtt("tacz:ammo_mod_he")));
        ch1.add(buyBundle(3, 10, resAtt("tacz:ammo_mod_i")));
        f.channels.add(new ChannelConfig(1, "94.2 MHz \u2022 Attachments & FMJ", ch1));

        // Channel 2: Medic, Food & Defense
        List<OfferEntry> ch2 = new ArrayList<>();
        ch2.add(buyCash(1, 12, resItem("superbwarfare:medical_kit", 2)));
        ch2.add(buyCash(1, 10, resItem("minecraft:golden_apple", 2)));
        ch2.add(buyCash(1, 12, resPotion("splash_strong_healing")));
        ch2.add(buyCash(1, 10, resPotion("regeneration")));
        ch2.add(buyCash(1, 4, resItem("toughasnails:purified_water_bottle", 4)));
        ch2.add(buyCash(1, 14, resItem("toughasnails:iron_purified_water_canteen", 1)));
        ch2.add(buyCash(1, 8, resItem("farmersdelight:steak_and_potatoes", 4)));
        ch2.add(buyCash(1, 8, resItem("farmersdelight:beef_stew", 4)));
        ch2.add(buyCash(1, 7, resItem("farmersdelight:hamburger", 4)));
        ch2.add(buyCash(1, 10, resItem("securitycraft:keypad", 2)));
        ch2.add(buyBundle(1, 3, resItem("securitycraft:universal_block_reinforcer_lvl1", 1)));
        ch2.add(buyCash(2, 14, resItem("superbwarfare:armor_plate", 2)));
        ch2.add(buyCash(2, 10, resItem("superbwarfare:hand_grenade", 2)));
        ch2.add(buyCash(2, 8, resItem("superbwarfare:m18_smoke_grenade", 2)));
        ch2.add(buyCash(2, 16, resItem("securitycraft:bouncing_betty", 2)));
        ch2.add(buyCash(3, 16, resItem("superbwarfare:claymore_mine", 1)));
        ch2.add(buyBundle(3, 4, resItem("superbwarfare:c4_bomb", 1)));
        ch2.add(buyBundle(3, 10, resItem("securitycraft:sentry", 1)));
        ch2.add(buyBundle(3, 14, resItem("immersiveengineering:turret_gun", 1)));
        f.channels.add(new ChannelConfig(2, "101.8 MHz \u2022 Medic, Food & Defense", ch2));

        // Channel 3: Industrial, Oil & Vehicles
        List<OfferEntry> ch3 = new ArrayList<>();
        ch3.add(buyCash(1, 8, resItem("create:andesite_alloy", 8)));
        ch3.add(buyCash(1, 10, resItem("create:zinc_ingot", 8)));
        ch3.add(buyCash(1, 6, resItem("minecraft:copper_ingot", 12)));
        ch3.add(buyCash(1, 8, resItem("immersiveengineering:treated_wood_horizontal", 16)));
        ch3.add(buyCash(1, 10, resItem("immersiveengineering:wirecoil_copper", 8)));
        ch3.add(buyCash(1, 10, resItem("tfmg:coal_coke", 16)));
        ch3.add(sell(2, "tfmg:crude_oil_bucket", 1, CASH, 12));
        ch3.add(sell(2, "immersivepetroleum:crudeoil_bucket", 1, CASH, 12));
        ch3.add(sell(2, "tfmg:diesel_bucket", 1, BUNDLE, 2));
        ch3.add(sell(2, "tfmg:gasoline_bucket", 1, BUNDLE, 2));
        ch3.add(sell(2, "immersivepetroleum:diesel_bucket", 1, BUNDLE, 2));
        ch3.add(sell(2, "immersivepetroleum:gasoline_bucket", 1, BUNDLE, 2));
        ch3.add(sell(2, "immersiveengineering:biodiesel_bucket", 1, CASH, 16));
        ch3.add(buyBundle(2, 4, resItem("tfmg:diesel_bucket", 1)));
        ch3.add(buyBundle(2, 4, resItem("tfmg:gasoline_bucket", 1)));
        ch3.add(buyCash(2, 14, resItem("create:brass_ingot", 6)));
        ch3.add(buyCash(2, 16, resItem("create:electron_tube", 4)));
        ch3.add(buyBundle(2, 2, resItem("create:sturdy_sheet", 4)));
        ch3.add(buyCash(2, 16, resItem("immersiveengineering:ingot_steel", 6)));
        ch3.add(buyBundle(2, 2, resItem("immersiveengineering:component_electronic", 2)));
        ch3.add(buyCash(2, 14, resItem("tfmg:aluminum_ingot", 6)));
        ch3.add(buyBundle(2, 3, resItem("tfmg:circuit_board", 2)));
        ch3.add(buyBundle(3, 3, resItem("create:precision_mechanism", 2)));
        ch3.add(buyBundle(3, 2, resItem("tfmg:heavy_plate", 4)));
        ch3.add(buyBundle(3, 3, resItem("superbwarfare:repair_tool", 1)));
        ch3.add(buyBundle(3, 32, resVehicle("superbwarfare:sodayo_pick_up")));
        ch3.add(buyBundle(3, 32, resVehicle("superbwarfare:truck")));
        ch3.add(buyBundle(3, 4, resItem("immersive_aircraft:propeller", 1)));
        ch3.add(buyBundle(3, 6, resItem("immersive_aircraft:engine", 1)));
        ch3.add(buyBundle(3, 28, resItem("immersive_aircraft:biplane", 1)));
        ch3.add(buyBundle(3, 36, resItem("immersive_aircraft:cargo_airship", 1)));
        f.channels.add(new ChannelConfig(3, "105.5 MHz \u2022 Industrial, Oil & Vehicles", ch3));

        // Channel 4: Salvage & Cash Exchange (Gold Ingot buffed: 2 -> 5 Cash!)
        List<OfferEntry> ch4 = new ArrayList<>();
        ch4.add(sell(1, "minecraft:gold_ingot", 1, CASH, 5));
        ch4.add(sell(1, "minecraft:copper_ingot", 16, CASH, 3));
        ch4.add(sell(1, "minecraft:emerald", 1, CASH, 3));
        ch4.add(sell(1, "minecraft:diamond", 1, CASH, 12));
        ch4.add(sell(1, "minecraft:netherite_scrap", 1, BUNDLE, 4));
        ch4.add(sell(1, CASH, 9, BUNDLE, 1));
        ch4.add(sell(1, BUNDLE, 1, CASH, 9));
        ch4.add(buyCash(1, 6, resItem("minecraft:gunpowder", 16)));
        ch4.add(buyCash(1, 4, resItem("minecraft:coal", 16)));
        ch4.add(buyCash(1, 8, resItem("minecraft:iron_ingot", 8)));
        ch4.add(buyCash(1, 5, resItem("minecraft:leather", 8)));
        ch4.add(buyBundle(1, 4, resItem("sophisticatedbackpacks:backpack", 1)));
        ch4.add(buyBundle(2, 9, resItem("sophisticatedbackpacks:iron_backpack", 1)));
        f.channels.add(new ChannelConfig(4, "107.6 MHz \u2022 Salvage & Cash Exchange", ch4));

        // Channel 5: Bio-Salvage (Spore mob & boss trophy buyback — all non-craftable, all Ch.1, non-discountable)
        List<OfferEntry> ch5 = new ArrayList<>();
        // Tier 1: Common & Evolved Mob Bulk Drops
        ch5.add(sell(1, "spore:mutated_fiber", 1, CASH, 1));
        ch5.add(sell(1, "spore:claw_fragment", 1, CASH, 1));
        ch5.add(sell(1, "spore:armor_fragment", 1, CASH, 1));
        ch5.add(sell(1, "spore:tendons", 1, CASH, 1));
        ch5.add(sell(1, "spore:fang", 1, CASH, 1));
        ch5.add(sell(1, "spore:spike", 1, CASH, 1));
        ch5.add(sell(1, "spore:wing_membrane", 1, CASH, 2));
        ch5.add(sell(1, "spore:innards", 1, CASH, 2));
        ch5.add(sell(1, "spore:spine_fragment", 1, CASH, 2));
        // Tier 2: Uncommon Organs, Specialist & Lab Drops
        ch5.add(sell(1, "spore:mutated_heart", 1, CASH, 7));
        ch5.add(sell(1, "spore:cerebrum", 1, CASH, 8));
        ch5.add(sell(1, "spore:alveolic_sack", 1, CASH, 5));
        ch5.add(sell(1, "spore:sickle_fragment", 1, CASH, 10));
        ch5.add(sell(1, "spore:shield_fragment", 1, CASH, 6));
        ch5.add(sell(1, "spore:altered_spleen", 1, CASH, 11));
        ch5.add(sell(1, "spore:corrosive_sack", 1, CASH, 6));
        ch5.add(sell(1, "spore:organoid_membrane", 1, CASH, 3));
        ch5.add(sell(1, "spore:documents", 1, CASH, 13));
        ch5.add(sell(1, "spore:vigil_eye", 1, BUNDLE, 2));
        // Tier 3: Calamity Boss Trophies
        ch5.add(sell(1, "spore:ligaments", 1, BUNDLE, 5));
        ch5.add(sell(1, "spore:fins", 1, BUNDLE, 5));
        ch5.add(sell(1, "spore:amalgamated_heart", 1, BUNDLE, 6));
        ch5.add(sell(1, "spore:hyperbolized_liver", 1, BUNDLE, 6));
        ch5.add(sell(1, "spore:acidic_gland", 1, BUNDLE, 6));
        // Chapter 3 ONLY: Expensive Bio-Research Gear (discountable)
        ch5.add(buyBundle(3, 6, resItem("spore:syringe", 1)));
        ch5.add(buyBundle(3, 10, resItem("spore:ice_canister", 1)));
        ch5.add(buyBundle(3, 36, resItem("spore:pci", 1)));
        f.channels.add(new ChannelConfig(5, "111.4 MHz \u2022 Bio-Salvage (Spore)", ch5));

        return f;
    }

    private RadioTradesConfig() {}
}
