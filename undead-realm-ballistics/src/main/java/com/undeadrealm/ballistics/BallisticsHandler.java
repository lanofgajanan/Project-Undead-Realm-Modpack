package com.undeadrealm.ballistics;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core combat handler (zero client-only imports):
 * - TaCZ AP armor penetration gating (EventPriority.HIGHEST, before AP/non-AP split)
 * - Caliber/ammo-based gunshot noise aggro (silencers cut radius by 75%)
 * - Heavy melee Armor-Crack ("Sunder") & melee kill Slayer Momentum
 * - Melee bonus multipliers vs Tier 2+ armored mobs
 * - Ballistics Manual auto-population on craft / right-click
 */
public final class BallisticsHandler {
    private static final Field FIELD_ARMOR_IGNORE;
    private static final Field FIELD_EXPLOSION;

    private static final List<Class<?>> SPORE_TIER4_CLASSES;
    private static final List<Class<?>> SPORE_TIER3_CLASSES;
    private static final List<Class<?>> SPORE_TIER2_CLASSES;
    private static final List<Class<?>> SPORE_ALL_HOSTILE_CLASSES;

    static {
        Field ai = null;
        Field exp = null;
        try {
            ai = EntityKineticBullet.class.getDeclaredField("armorIgnore");
            ai.setAccessible(true);
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.error("[Undead Realm Ballistics] Failed to reflect EntityKineticBullet.armorIgnore!", t);
        }
        try {
            exp = EntityKineticBullet.class.getDeclaredField("explosion");
            exp.setAccessible(true);
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.warn("[Undead Realm Ballistics] Failed to reflect EntityKineticBullet.explosion.", t);
        }
        FIELD_ARMOR_IGNORE = ai;
        FIELD_EXPLOSION = exp;

        SPORE_TIER4_CLASSES = loadOptionalClasses(
                "com.Harbinger.Spore.Sentities.BaseEntities.Calamity",
                "com.Harbinger.Spore.Sentities.BaseEntities.CalamityMultipart",
                "com.Harbinger.Spore.Sentities.BaseEntities.HohlMultipart",
                "com.Harbinger.Spore.Sentities.BaseEntities.LeviathanMultipart"
        );
        SPORE_TIER3_CLASSES = loadOptionalClasses(
                "com.Harbinger.Spore.Sentities.BaseEntities.Experiment",
                "com.Harbinger.Spore.Sentities.BaseEntities.Organoid"
        );
        SPORE_TIER2_CLASSES = loadOptionalClasses(
                "com.Harbinger.Spore.Sentities.BaseEntities.Hyper"
        );
        SPORE_ALL_HOSTILE_CLASSES = loadOptionalClasses(
                "com.Harbinger.Spore.Sentities.BaseEntities.Infected",
                "com.Harbinger.Spore.Sentities.BaseEntities.Hyper",
                "com.Harbinger.Spore.Sentities.BaseEntities.Experiment",
                "com.Harbinger.Spore.Sentities.BaseEntities.Organoid",
                "com.Harbinger.Spore.Sentities.BaseEntities.Calamity"
        );
    }

    // Parsed config caches
    private static volatile Map<String, Float> gunApOverrides = Map.of();
    private static volatile Set<String> bypassGunIds = Set.of();
    private static volatile Set<String> exemptEntityIds = Set.of();
    private static volatile Set<String> tier2Overrides = Set.of();
    private static volatile Set<String> tier3Overrides = Set.of();
    private static volatile Set<String> tier4Overrides = Set.of();
    private static volatile Map<String, Float> meleeExactMultipliers = Map.of();
    private static volatile List<SubstringRule> meleeSubstringMultipliers = List.of();
    private static volatile Map<String, Double> caliberNoiseMap = Map.of();
    private static volatile Set<String> armorCrackExact = Set.of();
    private static volatile List<String> armorCrackSubstr = List.of();

    // Runtime trackers
    private static final Map<String, Long> lastFeedbackTimeMs = new ConcurrentHashMap<>();
    private static final Map<String, Integer> deflectionMessageCount = new ConcurrentHashMap<>();
    private static final Set<String> penetrationMessageShown = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> lastNoiseTimeMs = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> crackedArmorExpiryMs = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> slayerMomentumExpiryMs = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> lastSlayerProcMs = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> lastCrackFeedbackMs = new ConcurrentHashMap<>();

    private record SubstringRule(String substring, float multiplier) {}

    private static List<Class<?>> loadOptionalClasses(String... names) {
        List<Class<?>> loaded = new ArrayList<>(names.length);
        ClassLoader cl = BallisticsHandler.class.getClassLoader();
        for (String name : names) {
            try {
                loaded.add(Class.forName(name, false, cl));
            } catch (ClassNotFoundException ignored) {
            } catch (Throwable t) {
                UndeadRealmBallistics.LOGGER.warn("[Undead Realm Ballistics] Optional class {} error: {}", name, t.toString());
            }
        }
        return List.copyOf(loaded);
    }

    public static void rebuildCaches() {
        gunApOverrides = parseFloatMap(BallisticsConfig.GUN_AP_OVERRIDES.get(), "gunApOverrides", 0.0f, 2.0f);
        bypassGunIds = parseStringSet(BallisticsConfig.BYPASS_GUN_IDS.get());
        exemptEntityIds = parseStringSet(BallisticsConfig.EXEMPT_ENTITY_IDS.get());
        tier2Overrides = parseStringSet(BallisticsConfig.TIER2_ENTITY_OVERRIDES.get());
        tier3Overrides = parseStringSet(BallisticsConfig.TIER3_ENTITY_OVERRIDES.get());
        tier4Overrides = parseStringSet(BallisticsConfig.TIER4_ENTITY_OVERRIDES.get());

        Map<String, Float> exact = new HashMap<>();
        List<SubstringRule> substr = new ArrayList<>();
        for (String entry : BallisticsConfig.WEAPON_MULTIPLIERS.get()) {
            if (entry == null) continue;
            int eq = entry.indexOf('=');
            if (eq <= 0 || eq >= entry.length() - 1) continue;
            String key = entry.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            try {
                float mult = clamp(Float.parseFloat(entry.substring(eq + 1).trim()), 0.05f, 20.0f);
                if (key.contains(":")) exact.put(key, mult);
                else substr.add(new SubstringRule(key, mult));
            } catch (NumberFormatException ignored) {
            }
        }
        meleeExactMultipliers = Map.copyOf(exact);
        meleeSubstringMultipliers = List.copyOf(substr);

        Map<String, Double> noise = new HashMap<>();
        for (String entry : BallisticsConfig.CALIBER_NOISE_RADII.get()) {
            if (entry == null) continue;
            int eq = entry.indexOf('=');
            if (eq <= 0 || eq >= entry.length() - 1) continue;
            String key = entry.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            try {
                double val = Math.max(0.0, Math.min(128.0, Double.parseDouble(entry.substring(eq + 1).trim())));
                noise.put(key, val);
            } catch (NumberFormatException ignored) {
            }
        }
        caliberNoiseMap = Map.copyOf(noise);

        Set<String> crackExact = new HashSet<>();
        List<String> crackSub = new ArrayList<>();
        for (String s : BallisticsConfig.ARMOR_CRACK_WEAPONS.get()) {
            if (s == null || s.isBlank()) continue;
            String k = s.trim().toLowerCase(Locale.ROOT);
            if (k.contains(":")) crackExact.add(k);
            else crackSub.add(k);
        }
        armorCrackExact = Set.copyOf(crackExact);
        armorCrackSubstr = List.copyOf(crackSub);
    }

    private static Set<String> parseStringSet(List<? extends String> list) {
        Set<String> set = new HashSet<>();
        for (String s : list) {
            if (s != null) {
                String trimmed = s.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        return Set.copyOf(set);
    }

    private static Map<String, Float> parseFloatMap(List<? extends String> list, String section, float min, float max) {
        Map<String, Float> map = new HashMap<>();
        for (String entry : list) {
            if (entry == null) continue;
            int eq = entry.indexOf('=');
            if (eq <= 0 || eq >= entry.length() - 1) continue;
            String key = entry.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            try {
                map.put(key, clamp(Float.parseFloat(entry.substring(eq + 1).trim()), min, max));
            } catch (NumberFormatException ignored) {
            }
        }
        return Map.copyOf(map);
    }

    // =========================================================================
    // 1. Dead Island 2 — Caliber-Based Gunshot Noise Aggro
    // =========================================================================
    @SubscribeEvent
    public void onGunFire(GunFireEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_GUNSHOT_NOISE.get()) return;
        if (!event.getLogicalSide().isServer()) return;

        LivingEntity shooter = event.getShooter();
        if (shooter == null || !(shooter.level() instanceof ServerLevel level)) return;
        if (!(shooter instanceof Player player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        long now = System.currentTimeMillis();
        long cooldown = BallisticsConfig.NOISE_COOLDOWN_MS.get();
        Long last = lastNoiseTimeMs.get(player.getUUID());
        if (last != null && (now - last) < cooldown) return;
        lastNoiseTimeMs.put(player.getUUID(), now);

        ItemStack gunStack = event.getGunItemStack();
        if (gunStack.isEmpty() || !(gunStack.getItem() instanceof IGun iGun)) return;

        ResourceLocation gunId = iGun.getGunId(gunStack);
        double radius = BallisticsConfig.DEFAULT_NOISE_RADIUS.get();
        String ammoPath = "";
        if (gunId != null) {
            Optional<CommonGunIndex> optIdx = TimelessAPI.getCommonGunIndex(gunId);
            if (optIdx.isPresent() && optIdx.get().getGunData() != null) {
                ResourceLocation ammoId = optIdx.get().getGunData().getAmmoId();
                if (ammoId != null) {
                    String fullAmmo = ammoId.toString().toLowerCase(Locale.ROOT);
                    ammoPath = ammoId.getPath().toLowerCase(Locale.ROOT);
                    if (caliberNoiseMap.containsKey(fullAmmo)) {
                        radius = caliberNoiseMap.get(fullAmmo);
                    } else if (caliberNoiseMap.containsKey(ammoPath)) {
                        radius = caliberNoiseMap.get(ammoPath);
                    }
                }
            }
        }

        // Silencers cut radius by silencerNoiseMultiplier (except launchers/explosives)
        if (!"rpg_rocket".equals(ammoPath) && !"40mm".equals(ammoPath)) {
            ResourceLocation muzzleId = iGun.getAttachmentId(gunStack, AttachmentType.MUZZLE);
            if (muzzleId != null && muzzleId.getPath().toLowerCase(Locale.ROOT).contains("silencer")) {
                radius *= BallisticsConfig.SILENCER_NOISE_MULTIPLIER.get();
            }
        }

        if (radius <= 0.5) return;

        double rSq = radius * radius;
        AABB box = player.getBoundingBox().inflate(radius, radius * 0.5, radius);
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && isHostileOrSpore(m));
        for (Mob mob : mobs) {
            if (mob.distanceToSqr(player) <= rSq && mob.getTarget() == null) {
                mob.setTarget(player);
            }
        }
    }

    // =========================================================================
    // 2. TaCZ Bullet Hit — AP Gating, Armor-Crack Synergy, Slayer Momentum
    // =========================================================================
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onGunHit(EntityHurtByGunEvent.Pre event) {
        if (!BallisticsConfig.ENABLED.get()) return;
        if (!event.getLogicalSide().isServer()) return;

        Entity hurtEntity = event.getHurtEntity();
        if (hurtEntity == null) return;

        LivingEntity attacker = event.getAttacker();
        ServerPlayer player = attacker instanceof ServerPlayer sp ? sp : null;

        // Two-way TaCZ friendly-fire shield between players and allied US / PMC soldiers
        if (BallisticsConfig.PREVENT_ALLIED_SOLDIER_FRIENDLY_FIRE.get()) {
            if (player != null && isAlliedSoldier(hurtEntity)) {
                event.setCanceled(true);
                return;
            }
            if (hurtEntity instanceof Player && attacker != null && isAlliedSoldier(attacker)) {
                event.setCanceled(true);
                return;
            }
        }

        // Apply Slayer Momentum gun damage bonus on ALL targets if active!
        if (player != null && BallisticsConfig.ENABLE_SLAYER_MOMENTUM.get() && isSlayerMomentumActive(player.getUUID())) {
            float bonus = BallisticsConfig.SLAYER_GUN_DAMAGE_BONUS.get().floatValue();
            if (bonus > 0.0f) {
                event.setBaseAmount(event.getBaseAmount() * (1.0f + bonus));
            }
        }

        int tier = resolveMobTier(hurtEntity);
        if (tier < 2) return;

        boolean debug = BallisticsConfig.DEBUG_LOGGING.get();
        ResourceLocation gunRl = event.getGunId();
        String gunId = gunRl != null ? gunRl.toString().toLowerCase(Locale.ROOT) : "";
        String entityId = getEntityId(hurtEntity);

        if (!gunId.isEmpty() && bypassGunIds.contains(gunId)) return;
        Entity bullet = event.getBullet();
        if (BallisticsConfig.EXPLOSIVE_BYPASSES_DEFLECTION.get() && isBulletExplosive(bullet)) return;

        Float overrideAp = !gunId.isEmpty() ? gunApOverrides.get(gunId) : null;
        float rawAp = clamp(overrideAp != null ? overrideAp : readBulletArmorIgnore(bullet), 0.0f, 2.0f);

        boolean headshot = event.isHeadShot();
        float headshotBonus = headshot ? BallisticsConfig.HEADSHOT_AP_BONUS.get().floatValue() : 0.0f;
        float effAp = rawAp + headshotBonus;

        float requiredAp = getRequiredAp(tier);
        if (BallisticsConfig.ENABLE_ARMOR_CRACK.get() && isArmorCracked(hurtEntity)) {
            requiredAp = Math.max(0.0f, requiredAp - BallisticsConfig.ARMOR_CRACK_AP_REDUCTION.get().floatValue());
        }

        if (effAp < requiredAp) {
            // Let allied SEM/Combined Arms soldiers apply suppressive chip damage vs armored Spore
            // instead of bouncing 100% of bullets uselessly.
            if (attacker != null && isAlliedSoldier(attacker)) {
                double baseChip = BallisticsConfig.ALLIED_SOLDIER_SPORE_CHIP_MULTIPLIER.get();
                if (baseChip > 0.0) {
                    float chipMult = (float) (tier == 2 ? baseChip : (tier == 3 ? baseChip * 0.8 : baseChip * 0.6));
                    event.setBaseAmount(Math.max(0.5f, event.getBaseAmount() * chipMult));
                    return;
                }
            }

            event.setCanceled(true);

            if (hurtEntity.level() instanceof ServerLevel serverLevel) {
                Vec3 impactPos = (bullet != null)
                        ? bullet.position()
                        : hurtEntity.position().add(0.0, hurtEntity.getBbHeight() * 0.6, 0.0);

                if (BallisticsConfig.PLAY_RICOCHET_SOUND.get()) {
                    float pitch = 1.6f + serverLevel.random.nextFloat() * 0.45f;
                    serverLevel.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                            SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.35f, pitch);
                }
                if (BallisticsConfig.SPAWN_RICOCHET_SPARKS.get()) {
                    serverLevel.sendParticles(ParticleTypes.CRIT, impactPos.x, impactPos.y, impactPos.z, 6, 0.12, 0.12, 0.12, 0.15);
                    serverLevel.sendParticles(ParticleTypes.SMOKE, impactPos.x, impactPos.y, impactPos.z, 2, 0.06, 0.06, 0.06, 0.02);
                }
            }

            if (player != null) {
                sendDeflectionFeedback(player, tier, effAp, requiredAp);
            }
            if (debug) {
                UndeadRealmBallistics.LOGGER.info(
                        "[Ballistics] BLOCKED entity={} (T{}) gun={} hs={} rawAP={} effAP={} reqAP={}",
                        entityId, tier, gunId, headshot, fmt(rawAp), fmt(effAp), fmt(requiredAp));
            }
            return;
        }

        float band = BallisticsConfig.PARTIAL_PENETRATION_BAND.get().floatValue();
        float minMult = BallisticsConfig.PARTIAL_PENETRATION_MIN_MULTIPLIER.get().floatValue();
        float mult = 1.0f;
        if (band > 0.0f && effAp < requiredAp + band) {
            float t = (effAp - requiredAp) / band;
            mult = minMult + t * (1.0f - minMult);
            event.setBaseAmount(event.getBaseAmount() * mult);
        }

        if (player != null && tier == 4) {
            sendTier4PenetrationFeedback(player);
        }
        if (debug) {
            UndeadRealmBallistics.LOGGER.info(
                    "[Ballistics] {} entity={} (T{}) gun={} hs={} rawAP={} effAP={} reqAP={} mult={}",
                    mult < 1.0f ? "PARTIAL" : "FULL",
                    entityId, tier, gunId, headshot, fmt(rawAp), fmt(effAp), fmt(requiredAp), fmt(mult));
        }
    }

    // =========================================================================
    // 3. Melee Bonus Damage + Heavy Melee Armor-Crack ("Sunder")
    // =========================================================================
    @SubscribeEvent
    public void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!BallisticsConfig.ENABLED.get()) return;

        LivingEntity target = event.getEntity();
        int tier = resolveMobTier(target);
        if (tier < 2) return;

        float dmg = event.getNewDamage();
        if (dmg <= 0.0f) return;

        DamageSource source = event.getSource();
        if (!"player".equals(source.getMsgId())) return;
        if (!(source.getEntity() instanceof Player player)) return;
        if (source.getDirectEntity() != player) return;

        ItemStack held = player.getMainHandItem();

        if (BallisticsConfig.ENABLE_MELEE_BONUS.get()) {
            float mult = resolveMeleeMultiplier(held);
            if (mult != 1.0f) {
                event.setNewDamage(dmg * mult);
            }
        }

        // Heavy melee cracks Tier 2+ chitin so follow-up shots penetrate!
        if (BallisticsConfig.ENABLE_ARMOR_CRACK.get() && isHeavyArmorCrackWeapon(held)) {
            long now = System.currentTimeMillis();
            if (crackedArmorExpiryMs.size() > 500) {
                crackedArmorExpiryMs.entrySet().removeIf(e -> e.getValue() < now);
            }
            long expiry = now + BallisticsConfig.ARMOR_CRACK_DURATION_MS.get();
            crackedArmorExpiryMs.put(target.getUUID(), expiry);
            if ((Entity) target instanceof PartEntity<?> part && part.getParent() != null) {
                crackedArmorExpiryMs.put(part.getParent().getUUID(), expiry);
            }
            if (player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
                Long lastMsg = lastCrackFeedbackMs.get(sp.getUUID());
                if (lastMsg == null || (now - lastMsg) >= 1500L) {
                    lastCrackFeedbackMs.put(sp.getUUID(), now);
                    sl.playSound(null, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                            SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.35f, 1.4f);
                    sp.displayClientMessage(
                            Component.literal("\u00A76[ARMOR CRACKED] \u00A77-"
                                    + fmt(BallisticsConfig.ARMOR_CRACK_AP_REDUCTION.get().floatValue()) + " AP required!"),
                            true
                    );
                }
            }
        }
    }

    // =========================================================================
    // 4. Slayer Momentum on Melee Kill (NO cash drops on infected!)
    // =========================================================================
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim == null || victim.level().isClientSide()) return;
        crackedArmorExpiryMs.remove(victim.getUUID());

        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.ENABLE_SLAYER_MOMENTUM.get()) return;
        if (!isHostileOrSpore(victim)) return;

        DamageSource source = event.getSource();
        if (!"player".equals(source.getMsgId())) return;
        if (!(source.getEntity() instanceof ServerPlayer player)) return;
        if (source.getDirectEntity() != player) return;

        long now = System.currentTimeMillis();
        long cd = BallisticsConfig.SLAYER_MOMENTUM_COOLDOWN_MS.get();
        Long last = lastSlayerProcMs.get(player.getUUID());
        if (last != null && (now - last) < cd) return;
        lastSlayerProcMs.put(player.getUUID(), now);

        float heal = BallisticsConfig.SLAYER_KILL_HEAL_AMOUNT.get().floatValue();
        if (heal > 0.0f && player.getHealth() < player.getMaxHealth()) {
            player.heal(heal);
        }
        slayerMomentumExpiryMs.put(player.getUUID(), now + BallisticsConfig.SLAYER_MOMENTUM_DURATION_MS.get());
    }

    // =========================================================================
    // 5. Handbook Auto-Population & Immediate Slot Sync
    // =========================================================================
    private static void syncHandSlot(ServerPlayer sp, InteractionHand hand, ItemStack stack) {
        sp.inventoryMenu.broadcastChanges();
        if (sp.containerMenu != sp.inventoryMenu) {
            sp.containerMenu.broadcastChanges();
        }
        int slotIdx = hand == InteractionHand.MAIN_HAND
                ? 36 + sp.getInventory().selected
                : 45;
        sp.connection.send(new ClientboundContainerSetSlotPacket(
                sp.inventoryMenu.containerId,
                sp.inventoryMenu.incrementStateId(),
                slotIdx,
                stack.copy()
        ));
    }

    @SubscribeEvent
    public void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        ItemStack crafted = event.getCrafting();
        if (HandbookBuilder.isHandbook(crafted)) {
            HandbookBuilder.populateHandbook(crafted);
            if (event.getEntity() instanceof ServerPlayer sp) {
                sp.inventoryMenu.broadcastChanges();
                if (sp.containerMenu != sp.inventoryMenu) {
                    sp.containerMenu.broadcastChanges();
                }
            }
        }
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide()) return;
        ItemStack held = event.getItemStack();
        if (HandbookBuilder.isHandbook(held)) {
            HandbookBuilder.populateHandbook(held);
            if (event.getEntity() instanceof ServerPlayer sp) {
                syncHandSlot(sp, event.getHand(), held);
            }
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        ItemStack held = event.getItemStack();
        if (HandbookBuilder.isHandbook(held)) {
            HandbookBuilder.populateHandbook(held);
            if (event.getEntity() instanceof ServerPlayer sp) {
                syncHandSlot(sp, event.getHand(), held);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        boolean updated = false;
        int size = sp.getInventory().getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = sp.getInventory().getItem(i);
            if (HandbookBuilder.isHandbook(stack)) {
                HandbookBuilder.populateHandbook(stack);
                updated = true;
            }
        }
        if (updated) {
            sp.inventoryMenu.broadcastChanges();
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        lastFeedbackTimeMs.clear();
        deflectionMessageCount.clear();
        penetrationMessageShown.clear();
        lastNoiseTimeMs.clear();
        crackedArmorExpiryMs.clear();
        slayerMomentumExpiryMs.clear();
        lastSlayerProcMs.clear();
        lastCrackFeedbackMs.clear();
        SupplyRadioBlock.clearPendingSales();
    }

    static Float getGunApOverride(String gunId) {
        return gunId != null && !gunId.isEmpty() ? gunApOverrides.get(gunId) : null;
    }

    static boolean isBypassGun(String gunId) {
        return gunId != null && !gunId.isEmpty() && bypassGunIds.contains(gunId);
    }

    // =========================================================================
    // Helpers
    // =========================================================================
    private static boolean isArmorCracked(Entity entity) {
        long now = System.currentTimeMillis();
        Long exp = crackedArmorExpiryMs.get(entity.getUUID());
        if (exp != null) {
            if (now <= exp) return true;
            crackedArmorExpiryMs.remove(entity.getUUID());
        }
        if (entity instanceof PartEntity<?> part && part.getParent() != null) {
            Long pexp = crackedArmorExpiryMs.get(part.getParent().getUUID());
            if (pexp != null) {
                if (now <= pexp) return true;
                crackedArmorExpiryMs.remove(part.getParent().getUUID());
            }
        }
        return false;
    }

    private static boolean isSlayerMomentumActive(UUID uuid) {
        Long exp = slayerMomentumExpiryMs.get(uuid);
        if (exp == null) return false;
        if (System.currentTimeMillis() <= exp) return true;
        slayerMomentumExpiryMs.remove(uuid);
        return false;
    }

    // =========================================================================
    // 4b. Allied Soldier Friendly-Fire Shield & Anti-Murder-Farm Drop Guard
    // =========================================================================
    @SubscribeEvent
    public void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!BallisticsConfig.ENABLED.get() || !BallisticsConfig.PREVENT_ALLIED_SOLDIER_FRIENDLY_FIRE.get()) return;
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (isAlliedSoldier(victim) && source.getEntity() instanceof Player) {
            event.setCanceled(true);
            return;
        }
        if (victim instanceof Player && isAlliedDamageSource(source)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (!isAlliedSoldier(victim)) return;
        if (event.getSource().getEntity() instanceof Player || victim.getKillCredit() instanceof Player) {
            event.getDrops().clear();
        }
    }

    private static boolean isAlliedDamageSource(DamageSource source) {
        if (source == null) return false;
        return isAlliedEntityOrCrewedVehicle(source.getEntity())
                || isAlliedEntityOrCrewedVehicle(source.getDirectEntity());
    }

    private static boolean isAlliedEntityOrCrewedVehicle(Entity entity) {
        if (entity == null) return false;
        if (isAlliedSoldier(entity)) return true;
        List<Entity> passengers = entity.getPassengers();
        if (!passengers.isEmpty()) {
            boolean hasAlly = false;
            for (Entity p : passengers) {
                if (isHostileRuSoldier(p)) return false;
                if (isAlliedSoldier(p)) hasAlly = true;
            }
            if (hasAlly) return true;
        }
        return false;
    }

    static boolean isHostileRuSoldier(Entity entity) {
        if (entity == null) return false;
        String id = getEntityId(entity);
        if (!(id.startsWith("simpleenemymod:") || id.startsWith("tacz_sewv:"))) return false;
        String path = id.substring(id.indexOf(':') + 1);
        return path.equals("ruunit") || path.startsWith("ru_") || path.contains("ru_unit");
    }

    static boolean isAlliedSoldier(Entity entity) {
        if (entity == null) return false;
        String id = getEntityId(entity);
        if (!(id.startsWith("simpleenemymod:") || id.startsWith("tacz_sewv:"))) return false;
        return CrewSafety.pmc(entity) || CrewSafety.us(entity);
    }

    private static boolean isHostileOrSpore(Entity entity) {
        if (isAlliedSoldier(entity)) return false;
        if (entity instanceof Enemy) return true;
        for (Class<?> cls : SPORE_ALL_HOSTILE_CLASSES) {
            if (cls.isInstance(entity)) return true;
        }
        return false;
    }

    private static boolean isHeavyArmorCrackWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (rl == null) return false;
        String id = rl.toString().toLowerCase(Locale.ROOT);
        if (armorCrackExact.contains(id)) return true;
        for (String sub : armorCrackSubstr) {
            if (id.contains(sub)) return true;
        }
        return false;
    }

    static int resolveMobTier(Entity entity) {
        if (entity == null) return 0;
        int directTier = resolveDirectTier(entity);
        if (directTier != -1) return directTier;
        if (entity instanceof PartEntity<?> part && part.getParent() != null && part.getParent() != entity) {
            int parentTier = resolveDirectTier(part.getParent());
            if (parentTier >= 0) return parentTier;
        }
        return 0;
    }

    private static int resolveDirectTier(Entity entity) {
        String id = getEntityId(entity);
        if (exemptEntityIds.contains(id)) return 0;
        if (tier4Overrides.contains(id)) return 4;
        if (tier3Overrides.contains(id)) return 3;
        if (tier2Overrides.contains(id)) return 2;

        if (BallisticsConfig.AUTO_DETECT_SPORE_TIERS.get()) {
            for (Class<?> cls : SPORE_TIER4_CLASSES) if (cls.isInstance(entity)) return 4;
            for (Class<?> cls : SPORE_TIER3_CLASSES) if (cls.isInstance(entity)) return 3;
            for (Class<?> cls : SPORE_TIER2_CLASSES) if (cls.isInstance(entity)) return 2;
        }
        return -1;
    }

    private static String getEntityId(Entity entity) {
        ResourceLocation rl = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return rl != null ? rl.toString().toLowerCase(Locale.ROOT) : "";
    }

    private static float readBulletArmorIgnore(Entity bullet) {
        if (bullet == null || FIELD_ARMOR_IGNORE == null || !(bullet instanceof EntityKineticBullet)) return 0.0f;
        try {
            return FIELD_ARMOR_IGNORE.getFloat(bullet);
        } catch (Throwable ignored) {
            return 0.0f;
        }
    }

    private static boolean isBulletExplosive(Entity bullet) {
        if (bullet == null || FIELD_EXPLOSION == null || !(bullet instanceof EntityKineticBullet)) return false;
        try {
            return FIELD_EXPLOSION.getBoolean(bullet);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static float getRequiredAp(int tier) {
        return switch (tier) {
            case 2 -> BallisticsConfig.TIER2_REQUIRED_AP.get().floatValue();
            case 3 -> BallisticsConfig.TIER3_REQUIRED_AP.get().floatValue();
            case 4 -> BallisticsConfig.TIER4_REQUIRED_AP.get().floatValue();
            default -> 0.0f;
        };
    }

    private static float resolveMeleeMultiplier(ItemStack stack) {
        float fallback = BallisticsConfig.DEFAULT_MELEE_MULTIPLIER.get().floatValue();
        if (stack == null || stack.isEmpty()) return fallback;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (rl == null) return fallback;
        String itemId = rl.toString().toLowerCase(Locale.ROOT);
        Float exact = meleeExactMultipliers.get(itemId);
        if (exact != null) return exact;
        for (SubstringRule rule : meleeSubstringMultipliers) {
            if (itemId.contains(rule.substring())) return rule.multiplier();
        }
        return fallback;
    }

    private static void sendDeflectionFeedback(ServerPlayer player, int tier, float effAp, float reqAp) {
        String key = player.getUUID() + "_t" + tier;
        long now = System.currentTimeMillis();
        Long last = lastFeedbackTimeMs.get(key);
        if (last != null && (now - last) < BallisticsConfig.FEEDBACK_COOLDOWN_MS.get()) return;

        int maxMsgs = BallisticsConfig.MAX_DEFLECTION_MESSAGES_PER_TIER.get();
        if (maxMsgs > 0 && deflectionMessageCount.merge(key, 1, Integer::sum) > maxMsgs) return;
        lastFeedbackTimeMs.put(key, now);

        String text = switch (tier) {
            case 2 -> "\u00A7c[DEFLECTED] \u00A77Hardened chitin (AP " + fmt(effAp) + "/" + fmt(reqAp) + "). Stronger caliber, FMJ, or heavy melee.";
            case 3 -> "\u00A7c[DEFLECTED] \u00A77Reinforced bio-armor (AP " + fmt(effAp) + "/" + fmt(reqAp) + "). Rifles, shotguns, FMJ, or melee crack.";
            default -> "\u00A7c[DEFLECTED] \u00A74Calamity armor \u00A77(AP " + fmt(effAp) + "/" + fmt(reqAp) + "). High-caliber, sniper, FMJ, or melee crack.";
        };
        player.displayClientMessage(Component.literal(text), BallisticsConfig.USE_ACTION_BAR.get());
    }

    private static void sendTier4PenetrationFeedback(ServerPlayer player) {
        String key = player.getUUID() + "_pen_4";
        if (penetrationMessageShown.add(key)) {
            player.displayClientMessage(
                    Component.literal("\u00A7a[PENETRATING] \u00A77Your rounds are punching through Calamity armor!"),
                    BallisticsConfig.USE_ACTION_BAR.get()
            );
        }
    }

    static boolean isSporeMob(Entity entity) {
        if (entity == null) return false;
        for (Class<?> cls : SPORE_ALL_HOSTILE_CLASSES) {
            if (cls.isInstance(entity)) return true;
        }
        for (Class<?> cls : SPORE_TIER4_CLASSES) {
            if (cls.isInstance(entity)) return true;
        }
        if (entity instanceof Mob) {
            return getEntityId(entity).startsWith("spore:");
        }
        return false;
    }

    static boolean isRootCalamity(Entity entity) {
        if (!(entity instanceof Mob)) return false;
        if (entity.getClass().getSimpleName().contains("Multipart")) return false;
        return resolveMobTier(entity) == 4;
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
