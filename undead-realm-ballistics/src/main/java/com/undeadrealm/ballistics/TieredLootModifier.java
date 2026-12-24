package com.undeadrealm.ballistics;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Native NeoForge GlobalLootModifier implementing the reworked 4-tier
 * Dead Island 2-balanced gun, scarce ammo, attachment, medical kit, and pre-war cash loot.
 * Supports both vanilla and modded structures (CTOV, YUNG's, Spore, IE, SuperbWarfare).
 * Zero infected/Spore mobs ever drop cash — only chests and optional human raiders.
 */
public final class TieredLootModifier extends LootModifier {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, UndeadRealmBallistics.MOD_ID);

    public static final MapCodec<TieredLootModifier> CODEC = RecordCodecBuilder.mapCodec(
            inst -> codecStart(inst).apply(inst, TieredLootModifier::new)
    );

    public static final Supplier<MapCodec<TieredLootModifier>> TIERED_LOOT =
            SERIALIZERS.register("tiered_loot", () -> CODEC);

    private record GunSpec(String gunId, String ammoId, String fireMode) {}
    private record AmmoSpec(String ammoId, int min, int max) {}

    // -------------------------------------------------------------------------
    // Gun Pools (aligned to AP tiers; Minigun/M249/.50cal/AWP/RPG/GoldDeagle stay craft-only)
    // -------------------------------------------------------------------------
    private static final List<GunSpec> T1_GUNS = List.of(
            new GunSpec("tacz:glock_17", "tacz:9mm", "SEMI"),
            new GunSpec("tacz:m1911", "tacz:45acp", "SEMI"),
            new GunSpec("tacz:cz75", "tacz:9mm", "SEMI"),
            new GunSpec("tacz:m9a4", "tacz:9mm", "SEMI"),
            new GunSpec("tacz:p320", "tacz:9mm", "SEMI"),
            new GunSpec("tacz:taurus943", "tacz:357mag", "SEMI"),
            new GunSpec("tacz:db_short", "tacz:12g", "SEMI"),
            new GunSpec("tacz:db_long", "tacz:12g", "SEMI")
    );

    private static final List<GunSpec> T2_GUNS = List.of(
            new GunSpec("tacz:hk_mp5a5", "tacz:9mm", "AUTO"),
            new GunSpec("tacz:ump45", "tacz:45acp", "AUTO"),
            new GunSpec("tacz:uzi", "tacz:9mm", "AUTO"),
            new GunSpec("tacz:vector45", "tacz:45acp", "AUTO"),
            new GunSpec("tacz:m870", "tacz:12g", "SEMI"),
            new GunSpec("tacz:spas_12", "tacz:12g", "SEMI"),
            new GunSpec("tacz:m1014", "tacz:12g", "SEMI"),
            new GunSpec("tacz:rhino357", "tacz:357mag", "SEMI")
    );

    private static final List<GunSpec> T3_GUNS = List.of(
            new GunSpec("tacz:m4a1", "tacz:556x45", "AUTO"),
            new GunSpec("tacz:hk416d", "tacz:556x45", "AUTO"),
            new GunSpec("tacz:ak47", "tacz:762x39", "AUTO"),
            new GunSpec("tacz:ak74m", "tacz:545x39", "AUTO"),
            new GunSpec("tacz:ak12", "tacz:545x39", "AUTO"),
            new GunSpec("tacz:scar_l", "tacz:556x45", "AUTO"),
            new GunSpec("tacz:aug", "tacz:556x45", "AUTO"),
            new GunSpec("tacz:g36k", "tacz:556x45", "AUTO"),
            new GunSpec("tacz:p90", "tacz:57x28", "AUTO"),
            new GunSpec("tacz:hk_mp7a1", "tacz:46x30", "AUTO"),
            new GunSpec("tacz:sks_tactical", "tacz:762x39", "SEMI"),
            new GunSpec("tacz:deagle", "tacz:50ae", "SEMI")
    );

    private static final List<GunSpec> T4_GUNS = List.of(
            new GunSpec("tacz:scar_h", "tacz:308", "AUTO"),
            new GunSpec("tacz:fn_fal", "tacz:308", "AUTO"),
            new GunSpec("tacz:hk_g3", "tacz:308", "AUTO"),
            new GunSpec("tacz:qbz_191", "tacz:58x42", "AUTO"),
            new GunSpec("tacz:qbz_95", "tacz:58x42", "AUTO"),
            new GunSpec("tacz:mk14", "tacz:308", "SEMI"),
            new GunSpec("tacz:scar_mk20", "tacz:308", "SEMI"),
            new GunSpec("tacz:svd", "tacz:762x54", "SEMI"),
            new GunSpec("tacz:hcar", "tacz:30_06", "AUTO"),
            new GunSpec("tacz:taurus500", "tacz:500mag", "SEMI"),
            new GunSpec("tacz:fn_evolys", "tacz:556x45", "AUTO")
    );

    // -------------------------------------------------------------------------
    // Scarce Ammo Pools
    // -------------------------------------------------------------------------
    private static final List<AmmoSpec> T1_AMMO = List.of(
            new AmmoSpec("tacz:9mm", 4, 10),
            new AmmoSpec("tacz:45acp", 4, 8),
            new AmmoSpec("tacz:12g", 3, 6),
            new AmmoSpec("tacz:357mag", 3, 6)
    );

    private static final List<AmmoSpec> T2_AMMO = List.of(
            new AmmoSpec("tacz:9mm", 6, 14),
            new AmmoSpec("tacz:45acp", 6, 12),
            new AmmoSpec("tacz:12g", 4, 8),
            new AmmoSpec("tacz:357mag", 4, 8)
    );

    private static final List<AmmoSpec> T3_AMMO = List.of(
            new AmmoSpec("tacz:556x45", 8, 18),
            new AmmoSpec("tacz:762x39", 8, 16),
            new AmmoSpec("tacz:545x39", 8, 16),
            new AmmoSpec("tacz:57x28", 8, 16),
            new AmmoSpec("tacz:50ae", 4, 8)
    );

    private static final List<AmmoSpec> T4_AMMO = List.of(
            new AmmoSpec("tacz:308", 8, 16),
            new AmmoSpec("tacz:556x45", 12, 24),
            new AmmoSpec("tacz:58x42", 12, 22),
            new AmmoSpec("tacz:762x54", 6, 12),
            new AmmoSpec("tacz:30_06", 6, 12),
            new AmmoSpec("tacz:500mag", 4, 8)
    );

    // -------------------------------------------------------------------------
    // Attachment Pools
    // -------------------------------------------------------------------------
    private static final List<String> BASIC_ATTACHMENTS = List.of(
            "tacz:grip_vertical_military", "tacz:grip_vertical_talon", "tacz:grip_td",
            "tacz:sight_coyote", "tacz:sight_t1", "tacz:sight_t2"
    );
    private static final List<String> MID_ATTACHMENTS = List.of(
            "tacz:scope_acog_ta31", "tacz:scope_lpvo_1_6", "tacz:stock_moe",
            "tacz:stock_sba3", "tacz:extended_mag_1"
    );
    private static final List<String> SILENCERS = List.of(
            "tacz:muzzle_silencer_knight_qd", "tacz:muzzle_silencer_mirage",
            "tacz:muzzle_silencer_phantom_s1", "tacz:muzzle_silencer_ptilopsis",
            "tacz:muzzle_silencer_ursus", "tacz:muzzle_silencer_vulture",
            "tacz:muzzle_silencer_wraith", "tacz:muzzle_silencer_sg"
    );
    private static final List<String> T3_AMMO_MODS = List.of(
            "tacz:ammo_mod_fmj", "tacz:ammo_mod_hp", "tacz:ammo_mod_slug"
    );
    private static final List<String> T4_AMMO_MODS = List.of(
            "tacz:ammo_mod_fmj", "tacz:ammo_mod_hp", "tacz:ammo_mod_he", "tacz:ammo_mod_i"
    );

    // -------------------------------------------------------------------------
    // Chest Loot Table Sets (Vanilla + Modded)
    // -------------------------------------------------------------------------
    private static final Set<String> T1_VANILLA = Set.of(
            "minecraft:chests/village/village_shepherd",
            "minecraft:chests/village/village_butcher",
            "minecraft:chests/village/village_tannery",
            "minecraft:chests/village/village_temple",
            "minecraft:chests/village/village_plains_house",
            "minecraft:chests/village/village_desert_house",
            "minecraft:chests/village/village_savanna_house",
            "minecraft:chests/village/village_snowy_house",
            "minecraft:chests/village/village_taiga_house",
            "minecraft:chests/abandoned_mineshaft"
    );
    private static final Set<String> T1_MODDED = Set.of(
            "ctov:chests/village/village_badlands_house",
            "ctov:chests/village/village_bakery",
            "ctov:chests/village/village_beach_house",
            "ctov:chests/village/village_dark_forest_house",
            "ctov:chests/village/village_farm",
            "ctov:chests/village/village_forager",
            "ctov:chests/village/village_jungle_house",
            "ctov:chests/village/village_library",
            "ctov:chests/village/village_mountain_house",
            "ctov:chests/village/village_mushroom_house",
            "ctov:chests/village/village_swamp_house"
    );

    private static final Set<String> T2_VANILLA = Set.of(
            "minecraft:chests/village/village_weaponsmith",
            "minecraft:chests/village/village_armorer",
            "minecraft:chests/village/village_toolsmith",
            "minecraft:chests/pillager_outpost"
    );
    private static final Set<String> T2_MODDED = Set.of(
            "ctov:chests/village/village_smith",
            "wares:chests/village/badlands_warehouse",
            "wares:chests/village/beach_warehouse",
            "wares:chests/village/dark_forest_warehouse",
            "wares:chests/village/jungle_warehouse",
            "wares:chests/village/mountain_warehouse",
            "wares:chests/village/mushroom_warehouse",
            "wares:chests/village/swamp_warehouse",
            "immersiveengineering:chests/engineers_house",
            "betterdungeons:skeleton_dungeon/chests/common",
            "betterdungeons:small_dungeon/chests/loot_piles",
            "betterdungeons:spider_dungeon/chests/egg_room",
            "betterdungeons:zombie_dungeon/chests/common"
    );

    private static final Set<String> T3_VANILLA = Set.of(
            "minecraft:chests/simple_dungeon",
            "minecraft:chests/desert_pyramid",
            "minecraft:chests/jungle_temple"
    );
    private static final Set<String> T3_MODDED = Set.of(
            "betterdeserttemples:chests/lab",
            "betterdeserttemples:chests/tomb",
            "betterdeserttemples:chests/tomb_pharaoh",
            "betterdeserttemples:chests/pharaoh_hidden",
            "betterdeserttemples:chests/storage",
            "betterdungeons:skeleton_dungeon/chests/middle",
            "betterdungeons:zombie_dungeon/chests/special",
            "betterdungeons:small_nether_dungeon/chests/common",
            "spore:chests/equipment_chest",
            "spore:chests/document_chest"
    );

    private static final Set<String> T4_VANILLA = Set.of(
            "minecraft:chests/stronghold_corridor",
            "minecraft:chests/stronghold_crossing",
            "minecraft:chests/woodland_mansion",
            "minecraft:chests/bastion_treasure",
            "minecraft:chests/end_city_treasure"
    );
    private static final Set<String> T4_MODDED = Set.of(
            "superbwarfare:chests/blue_print_rare",
            "superbwarfare:chests/blue_print_epic",
            "spore:chests/organ_chest"
    );

    // Human raiders only (never infected/Spore mobs!).
    private static final Set<String> RAIDER_ENTITIES = Set.of(
            "minecraft:entities/pillager",
            "minecraft:entities/vindicator",
            "minecraft:entities/evoker"
    );

    public TieredLootModifier(LootItemCondition[] conditionsIn) {
        super(conditionsIn);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_TIERED_LOOT.get()) {
            return generatedLoot;
        }
        ResourceLocation tableRl = context.getQueriedLootTableId();
        if (tableRl == null) return generatedLoot;
        String id = tableRl.toString().toLowerCase(Locale.ROOT);
        RandomSource rng = context.getRandom();

        // Human raiders may carry stolen cash (NOT zombies/infected).
        if (BallisticsConfig.RAIDERS_DROP_STOLEN_CASH.get() && RAIDER_ENTITIES.contains(id)) {
            if (rng.nextDouble() < BallisticsConfig.RAIDER_CASH_CHANCE.get()) {
                int amt = nextBetween(rng, BallisticsConfig.RAIDER_CASH_MIN.get(), BallisticsConfig.RAIDER_CASH_MAX.get());
                generatedLoot.add(new ItemStack(ModItems.CASH.get(), amt));
            }
            return generatedLoot;
        }

        boolean modded = BallisticsConfig.INCLUDE_MODDED_CHESTS.get();
        int tier = 0;
        if (T4_VANILLA.contains(id) || (modded && T4_MODDED.contains(id))) tier = 4;
        else if (T3_VANILLA.contains(id) || (modded && T3_MODDED.contains(id))) tier = 3;
        else if (T2_VANILLA.contains(id) || (modded && T2_MODDED.contains(id))) tier = 2;
        else if (T1_VANILLA.contains(id) || (modded && T1_MODDED.contains(id))) tier = 1;

        if (tier == 0) return generatedLoot;

        switch (tier) {
            case 1 -> rollTier(generatedLoot, rng, T1_GUNS, 4, 8, 0.15, T1_AMMO, 0.30,
                    BASIC_ATTACHMENTS, 0.20, null, 0.0, null, 0.0, 0.10, 1, 1, 0.55, false, 4, 12);
            case 2 -> rollTier(generatedLoot, rng, T2_GUNS, 6, 12, 0.20, T2_AMMO, 0.35,
                    MID_ATTACHMENTS, 0.25, null, 0.0, null, 0.0, 0.15, 1, 1, 0.65, false, 8, 20);
            case 3 -> rollTier(generatedLoot, rng, T3_GUNS, 8, 16, 0.25, T3_AMMO, 0.40,
                    SILENCERS, 0.20, T3_AMMO_MODS, 0.12, null, 0.0, 0.20, 1, 2, 0.75, false, 16, 36);
            case 4 -> rollTier(generatedLoot, rng, T4_GUNS, 10, 20, 0.30, T4_AMMO, 0.45,
                    SILENCERS, 0.20, T4_AMMO_MODS, 0.22, null, 0.0, 0.25, 2, 2, 0.85, true, 3, 8);
        }
        return generatedLoot;
    }

    private static void rollTier(
            ObjectArrayList<ItemStack> loot,
            RandomSource rng,
            List<GunSpec> guns, int gunAmmoMin, int gunAmmoMax, double gunChance,
            List<AmmoSpec> ammoPool, double ammoChance,
            List<String> attPool1, double attChance1,
            List<String> attPool2, double attChance2,
            List<String> attPool3, double attChance3,
            double medChance, int medMin, int medMax,
            double cashChance, boolean useBundles, int cashMin, int cashMax
    ) {
        if (rng.nextDouble() < gunChance) {
            GunSpec g = guns.get(rng.nextInt(guns.size()));
            ItemStack gun = createGun(g.gunId(), g.fireMode());
            if (!gun.isEmpty()) {
                loot.add(gun);
                loot.add(createAmmo(g.ammoId(), nextBetween(rng, gunAmmoMin, gunAmmoMax)));
            }
        }
        if (rng.nextDouble() < ammoChance) {
            AmmoSpec a = ammoPool.get(rng.nextInt(ammoPool.size()));
            ItemStack ammo = createAmmo(a.ammoId(), nextBetween(rng, a.min(), a.max()));
            if (!ammo.isEmpty()) loot.add(ammo);
        }
        if (attPool1 != null && rng.nextDouble() < attChance1) {
            ItemStack att = createAttachment(attPool1.get(rng.nextInt(attPool1.size())));
            if (!att.isEmpty()) loot.add(att);
        }
        if (attPool2 != null && rng.nextDouble() < attChance2) {
            ItemStack att = createAttachment(attPool2.get(rng.nextInt(attPool2.size())));
            if (!att.isEmpty()) loot.add(att);
        }
        if (medChance > 0.0 && rng.nextDouble() < medChance) {
            Item medKit = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("superbwarfare", "medical_kit"));
            if (medKit != null && medKit != Items.AIR) {
                loot.add(new ItemStack(medKit, nextBetween(rng, medMin, medMax)));
            }
        }
        if (rng.nextDouble() < cashChance) {
            Item cashItem = useBundles ? ModItems.CASH_BUNDLE.get() : ModItems.CASH.get();
            loot.add(new ItemStack(cashItem, nextBetween(rng, cashMin, cashMax)));
        }
    }

    static ItemStack createGun(String gunId, String fireMode) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz", "modern_kinetic_gun"));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("GunId", gunId);
        tag.putString("GunFireMode", fireMode);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    static ItemStack createLoadedGun(String gunId, String fireMode, int magAmmo) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz", "modern_kinetic_gun"));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("GunId", gunId);
        tag.putString("GunFireMode", fireMode);
        tag.putInt("GunCurrentAmmoCount", Math.max(0, magAmmo));
        tag.putBoolean("HasBulletInBarrel", magAmmo > 0);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    static ItemStack createAmmo(String ammoId, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz", "ammo"));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item, count);
        CompoundTag tag = new CompoundTag();
        tag.putString("AmmoId", ammoId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    static ItemStack createAttachment(String attachmentId) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz", "attachment"));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("AttachmentId", attachmentId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static int nextBetween(RandomSource rng, int min, int max) {
        if (max <= min) return min;
        return min + rng.nextInt(max - min + 1);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
