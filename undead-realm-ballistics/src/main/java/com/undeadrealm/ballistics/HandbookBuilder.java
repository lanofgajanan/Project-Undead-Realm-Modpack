package com.undeadrealm.ballistics;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.ExplosionData;
import com.tacz.guns.resource.pojo.data.gun.ExtraDamage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Dynamically generates the in-game "Ballistics Manual" (minecraft:written_book)
 * directly from live BallisticsConfig thresholds and live TaCZ TimelessAPI gun data.
 * Zero client-only imports: safe on both singleplayer and dedicated servers.
 */
public final class HandbookBuilder {
    public static final String TAG_KEY = "undead_realm_handbook";
    private static final String TITLE = "Ballistics Manual";
    private static final String AUTHOR = "Undead Realm Command";
    private static final int GUNS_PER_PAGE = 4;

    private static final List<String> TYPE_ORDER = List.of(
            "sniper", "mg", "dmr", "rifle", "shotgun", "smg", "pistol", "rpg"
    );

    private record GunEntry(
            String id,
            String displayName,
            String type,
            float damage,
            int pellets,
            float baseAp,
            boolean bypass
    ) {}

    private HandbookBuilder() {
    }

    public static boolean isHandbook(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(Items.WRITTEN_BOOK)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.contains(TAG_KEY)) {
            return true;
        }
        WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return content != null
                && TITLE.equals(content.title().raw())
                && AUTHOR.equals(content.author());
    }

    public static ItemStack createPopulatedHandbook() {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        populateHandbook(stack);
        return stack;
    }

    public static String getDiagnosticSummary(ItemStack stack) {
        boolean isHb = isHandbook(stack);
        boolean expBypass = BallisticsConfig.EXPLOSIVE_BYPASSES_DEFLECTION.get();
        Map<String, List<GunEntry>> grouped = collectGuns(expBypass);
        int gunCount = 0;
        for (List<GunEntry> list : grouped.values()) {
            gunCount += list.size();
        }
        WrittenBookContent content = stack != null ? stack.get(DataComponents.WRITTEN_BOOK_CONTENT) : null;
        int pageCount = content != null ? content.pages().size() : 0;
        String preview = "";
        if (content != null && content.pages().size() >= 3) {
            preview = content.pages().get(2).raw().getString().replace('\n', ' ');
            if (preview.length() > 90) {
                preview = preview.substring(0, 90) + "...";
            }
        }
        return "isHandbook=" + isHb
                + ", guns=" + gunCount
                + ", categories=" + grouped.size()
                + ", pages=" + pageCount
                + ", page3=\"" + preview + "\"";
    }

    public static void populateHandbook(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;

        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(TAG_KEY, true));

        float t2Req = BallisticsConfig.TIER2_REQUIRED_AP.get().floatValue();
        float t3Req = BallisticsConfig.TIER3_REQUIRED_AP.get().floatValue();
        float t4Req = BallisticsConfig.TIER4_REQUIRED_AP.get().floatValue();
        float hsBonus = BallisticsConfig.HEADSHOT_AP_BONUS.get().floatValue();
        float band = BallisticsConfig.PARTIAL_PENETRATION_BAND.get().floatValue();
        float minMult = BallisticsConfig.PARTIAL_PENETRATION_MIN_MULTIPLIER.get().floatValue();
        boolean expBypass = BallisticsConfig.EXPLOSIVE_BYPASSES_DEFLECTION.get();

        List<Filterable<Component>> pages = new ArrayList<>();

        // Page 1 — Cover & Base Damage Warning
        pages.add(page(buildCoverPage(hsBonus)));

        // Page 2 — Armor Tiers & Mechanics (live config)
        pages.add(page(buildMechanicsPage(t2Req, t3Req, t4Req, hsBonus, band, minMult, expBypass)));

        // Pages 3+ — Live TaCZ gun entries grouped by category
        Map<String, List<GunEntry>> grouped = collectGuns(expBypass);
        List<String> orderedTypes = new ArrayList<>();
        for (String t : TYPE_ORDER) {
            if (grouped.containsKey(t)) orderedTypes.add(t);
        }
        List<String> extras = new ArrayList<>();
        for (String t : grouped.keySet()) {
            if (!TYPE_ORDER.contains(t)) extras.add(t);
        }
        extras.sort(String::compareTo);
        orderedTypes.addAll(extras);

        if (orderedTypes.isEmpty()) {
            pages.add(page(Component.literal("No TaCZ guns loaded yet.\n\nRe-open this manual after joining a world.")
                    .withStyle(ChatFormatting.DARK_GRAY)));
        } else {
            for (String type : orderedTypes) {
                List<GunEntry> list = grouped.get(type);
                list.sort(Comparator
                        .comparing(GunEntry::bypass).reversed()
                        .thenComparing(Comparator.comparingDouble(GunEntry::baseAp).reversed())
                        .thenComparing(Comparator.comparingDouble(GunEntry::damage).reversed())
                        .thenComparing(GunEntry::displayName));

                int totalSubPages = (list.size() + GUNS_PER_PAGE - 1) / GUNS_PER_PAGE;
                for (int p = 0; p < totalSubPages; p++) {
                    int from = p * GUNS_PER_PAGE;
                    int to = Math.min(list.size(), from + GUNS_PER_PAGE);
                    String header = type.toUpperCase(Locale.ROOT)
                            + (totalSubPages > 1 ? " (" + (p + 1) + "/" + totalSubPages + ")" : "");
                    pages.add(page(buildGunPage(header, list.subList(from, to), t2Req, t3Req, t4Req)));
                }
            }
        }

        pages.add(page(Component.literal("Field tablet\nF9 or /squad\n\nCreate a company. Deposit RC in Bank. Register your vehicle in Fleet. Assign its pilot in Crew. Set a clear home pad.\n\nOne bundle = 9 RC.")));
        pages.add(page(Component.literal("Flights\n\nUse Ops near a tower. Hire pickup for 36 RC or deploy for 45 RC. Emergency pickup costs 72 RC or one beacon.\n\nBoard empty-handed. The pilot keeps seat zero.")));
        pages.add(page(Component.literal("Distress beacon\n\nHold Use for 5s in a clear area. Release early to abort. Stay near pickup.\n\nOne beacon is spent at lift. Fly to home, bed or spawn. Use Ops for custom X Z.")));
        pages.add(page(Component.literal("Rescue\n\nWear an A.R.K. in the Curios charm slot, or equip a PMC in Crew. A spare cannot revive you.\n\nRevival after 10s uses one kit. A manual save first keeps it.")));

        pages.add(page(Component.literal("Air insertion\n\nName a squad in Crew. Assign a separate pilot and park at home. Stage soldiers within 12m.\n\nIn Fleet choose the aircraft, enter X Z and confirm Insert. Cargo seats rappel. The pilot lands for gunners and returns.")));
        pages.add(page(Component.literal("Bank and supply\n\nOne bundle equals 9 RC. Bank accepts both. Deposit all empties your wallet.\n\nRadio trades make change. Sell individual Spore samples on channel 6.")));

        // Final Page — Color Legend & Reminder
        pages.add(page(buildLegendPage()));

        WrittenBookContent content = new WrittenBookContent(
                Filterable.passThrough(TITLE),
                AUTHOR,
                0,
                pages,
                true
        );
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
    }

    private static Filterable<Component> page(Component component) {
        return Filterable.passThrough(component);
    }

    private static Component buildCoverPage(float hsBonus) {
        MutableComponent c = Component.empty();
        c.append(Component.literal("UNDEAD REALM\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        c.append(Component.literal("Ballistics Manual\n").withStyle(ChatFormatting.BLACK, ChatFormatting.BOLD));
        c.append(Component.literal("───────────────\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("\n⚠ WARNING:\n").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        c.append(Component.literal("All damage & AP figures in this book are ").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("BASE stock stats").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        c.append(Component.literal(".\n\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("Skill tree perks, weapon attributes, attachments (FMJ/HP/HE) and headshots (+")
                .withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal(fmt(hsBonus) + " AP").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
        c.append(Component.literal(") can stack MORE damage & AP on top!").withStyle(ChatFormatting.DARK_GRAY));
        return c;
    }

    private static Component buildMechanicsPage(
            float t2Req, float t3Req, float t4Req,
            float hsBonus, float band, float minMult, boolean expBypass
    ) {
        MutableComponent c = Component.empty();
        c.append(Component.literal("ARMOR TIERS\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        c.append(Component.literal("───────────────\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("T1 ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        c.append(Component.literal("Infected: Any gun\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("T2 ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        c.append(Component.literal("Hyper: AP >= " + fmt(t2Req) + "\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("T3 ").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        c.append(Component.literal("Exp/Org: AP >= " + fmt(t3Req) + "\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("T4 ").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
        c.append(Component.literal("Calamity: AP >= " + fmt(t4Req) + "\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("Headshot: +" + fmt(hsBonus) + " AP\n").withStyle(ChatFormatting.DARK_GRAY));
        if (band > 0.0f) {
            c.append(Component.literal("Partial: " + Math.round(minMult * 100) + "-100%\n")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        c.append(Component.literal("FMJ: x1.75 (<=0.5 AP)\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("Exp. bypass: " + (expBypass ? "YES" : "NO") + "\n")
                .withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("Melee: Always pierces\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("Heavy melee: cracks AP\n").withStyle(ChatFormatting.GOLD));
        c.append(Component.literal("Silencer: -75% noise").withStyle(ChatFormatting.DARK_GREEN));
        return c;
    }

    private static Component buildGunPage(String header, List<GunEntry> guns, float t2Req, float t3Req, float t4Req) {
        MutableComponent c = Component.empty();
        c.append(Component.literal(header + "\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        c.append(Component.literal("───────────────\n").withStyle(ChatFormatting.DARK_GRAY));

        for (GunEntry g : guns) {
            String badge;
            ChatFormatting badgeColor;
            if (g.bypass()) {
                badge = "ALL*";
                badgeColor = ChatFormatting.DARK_PURPLE;
            } else {
                int stockTier = maxTier(g.baseAp(), t2Req, t3Req, t4Req);
                badge = "T" + stockTier;
                badgeColor = tierColor(stockTier);
            }

            // Line 1: Gun Name + Tier badge
            c.append(Component.literal(truncate(g.displayName(), 12) + " ").withStyle(ChatFormatting.BLACK, ChatFormatting.BOLD));
            c.append(Component.literal("[" + badge + "]\n").withStyle(badgeColor, ChatFormatting.BOLD));

            // Line 2: Base Damage | AP (+ optional FMJ upgrade)
            String dmgText = g.pellets() > 1
                    ? fmtDmg(g.damage()) + "(" + g.pellets() + "p)"
                    : fmtDmg(g.damage());
            String line2 = "D:" + dmgText + " AP:" + fmt(g.baseAp());
            if (!g.bypass()) {
                int stockTier = maxTier(g.baseAp(), t2Req, t3Req, t4Req);
                float fmjAp = g.baseAp() <= 0.5f ? g.baseAp() * 1.75f : g.baseAp() * 1.5f;
                int fmjTier = maxTier(fmjAp, t2Req, t3Req, t4Req);
                if (stockTier < 4 && fmjTier > stockTier) {
                    line2 += " F:T" + fmjTier;
                }
            }
            c.append(Component.literal(line2 + "\n").withStyle(ChatFormatting.DARK_GRAY));
        }
        return c;
    }

    private static Component buildLegendPage() {
        MutableComponent c = Component.empty();
        c.append(Component.literal("LEGEND & NOTES\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        c.append(Component.literal("───────────────\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("[T4] ").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
        c.append(Component.literal("Pierces Calamities\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("[T3] ").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        c.append(Component.literal("Up to Experiments\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("[T2] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        c.append(Component.literal("Up to Hyper\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("[T1] ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        c.append(Component.literal("Basic Infected only\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("[ALL*] ").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        c.append(Component.literal("Bypasses armor\n").withStyle(ChatFormatting.BLACK));
        c.append(Component.literal("F:T# = tier with FMJ\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("D:#(Np) = total dmg\n  across N pellets\n").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.literal("Right-click anytime to refresh live config data!")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        return c;
    }

    private static Map<String, List<GunEntry>> collectGuns(boolean expBypass) {
        Map<String, List<GunEntry>> grouped = new LinkedHashMap<>();
        Set<Map.Entry<ResourceLocation, CommonGunIndex>> all;
        try {
            all = TimelessAPI.getAllCommonGunIndex();
        } catch (Throwable t) {
            UndeadRealmBallistics.LOGGER.warn("[Undead Realm Ballistics] Could not query TimelessAPI: {}", t.toString());
            return grouped;
        }
        if (all == null) return grouped;

        for (Map.Entry<ResourceLocation, CommonGunIndex> entry : all) {
            ResourceLocation rl = entry.getKey();
            CommonGunIndex idx = entry.getValue();
            if (rl == null || idx == null) continue;

            BulletData bullet = idx.getBulletData();
            if (bullet == null) continue;

            String fullId = rl.toString().toLowerCase(Locale.ROOT);
            String type = idx.getType() != null && !idx.getType().isBlank()
                    ? idx.getType().toLowerCase(Locale.ROOT)
                    : "other";
            float dmg = bullet.getDamageAmount();
            int pellets = Math.max(1, bullet.getBulletAmount());

            Float override = BallisticsHandler.getGunApOverride(fullId);
            float baseAp;
            if (override != null) {
                baseAp = override;
            } else {
                ExtraDamage extra = bullet.getExtraDamage();
                baseAp = extra != null ? extra.getArmorIgnore() : 0.0f;
            }
            baseAp = Math.max(0.0f, Math.min(2.0f, baseAp));

            ExplosionData exp = bullet.getExplosionData();
            boolean bypass = BallisticsHandler.isBypassGun(fullId)
                    || (expBypass && exp != null && exp.isExplode());

            String display = formatGunName(rl.getPath());
            grouped.computeIfAbsent(type, k -> new ArrayList<>())
                    .add(new GunEntry(fullId, display, type, dmg, pellets, baseAp, bypass));
        }
        return grouped;
    }

    private static int maxTier(float ap, float t2Req, float t3Req, float t4Req) {
        if (ap >= t4Req) return 4;
        if (ap >= t3Req) return 3;
        if (ap >= t2Req) return 2;
        return 1;
    }

    private static ChatFormatting tierColor(int tier) {
        return switch (tier) {
            case 4 -> ChatFormatting.DARK_GREEN;
            case 3 -> ChatFormatting.DARK_AQUA;
            case 2 -> ChatFormatting.GOLD;
            default -> ChatFormatting.RED;
        };
    }

    private static String formatGunName(String path) {
        String[] parts = path.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            // Short weapon tokens/numbers stay uppercase (e.g. AK47, M4A1, SCAR, H, P90, HK)
            if (p.length() <= 4 || p.matches(".*\\d.*")) {
                sb.append(p.toUpperCase(Locale.ROOT));
            } else {
                sb.append(Character.toUpperCase(p.charAt(0)));
                sb.append(p.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }

    private static String truncate(String s, int maxLen) {
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 1) + ".";
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String fmtDmg(float v) {
        if (Math.abs(v - Math.round(v)) < 0.05f) {
            return String.valueOf(Math.round(v));
        }
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
