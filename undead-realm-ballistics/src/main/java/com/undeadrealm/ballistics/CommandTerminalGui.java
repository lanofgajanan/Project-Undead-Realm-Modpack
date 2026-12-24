package com.undeadrealm.ballistics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure server-side 3-row (27-slot) interactive Tactical HQ Chest GUI (/hq, /terminal, /menu).
 * Zero custom blocks, zero client mod updates — uses vanilla ChestMenu with click interception.
 */
public final class CommandTerminalGui {
    private static final int SIZE = 27;

    public static void openFor(ServerPlayer sp) {
        if (sp == null) return;
        sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new TerminalMenu(id, inv, sp),
                Component.literal("\u00A78\u00A7l[\u00A7b\u00A7lUNDEAD REALM HQ\u00A78\u00A7l]")
        ));
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.35f);
    }

    private static final class TerminalMenu extends ChestMenu {
        private final SimpleContainer inv;

        TerminalMenu(int containerId, Inventory playerInv, ServerPlayer owner) {
            this(containerId, playerInv, new SimpleContainer(SIZE), owner);
        }

        private TerminalMenu(int containerId, Inventory playerInv, SimpleContainer container, ServerPlayer owner) {
            super(MenuType.GENERIC_9x3, containerId, playerInv, container, 3);
            this.inv = container;
            populateSlots(owner, container);
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public void clicked(int slotId, int button, ClickType clickType, Player player) {
            // Never allow moving/taking/dropping GUI icons!
            if (player instanceof ServerPlayer spCarry && !getCarried().isEmpty()) {
                CommunityGoalHandler.giveOrDrop(spCarry, getCarried().copy());
            }
            setCarried(ItemStack.EMPTY);
            if (!(player instanceof ServerPlayer sp)) return;
            if (slotId < 0 || slotId >= SIZE) {
                broadcastChanges();
                sendAllDataToRemote();
                sp.inventoryMenu.broadcastChanges();
                return;
            }
            if (clickType != ClickType.PICKUP && clickType != ClickType.QUICK_MOVE) {
                broadcastChanges();
                sendAllDataToRemote();
                sp.inventoryMenu.broadcastChanges();
                return;
            }

            boolean rightClick = (button == 1);
            MinecraftServer server = sp.serverLevel().getServer();
            CommunitySavedData data = CommunitySavedData.get(server.overworld());
            boolean closeAfter = false;

            switch (slotId) {
                case 4 -> { // Live Server Sitrep
                    closeAfter = true;
                    sp.closeContainer();
                    sp.displayClientMessage(SquadSystemsHandler.buildSitrepPanel(server, sp), false);
                }
                case 10 -> { // Orbital Bio-Satellite
                    if (rightClick) {
                        BioSatelliteHandler.donateSatellite(sp);
                        clickSound(sp, 1.2f);
                    } else {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(BioSatelliteHandler.buildSatellitePanel(server, sp), false);
                    }
                }
                case 11 -> { // Black Market Orbital Relay
                    if (rightClick) {
                        BioSatelliteHandler.donateRelay(sp);
                        clickSound(sp, 1.2f);
                    } else if (data.isRelayUnlocked()) {
                        BioSatelliteHandler.claimDailyResupply(sp);
                        clickSound(sp, 1.15f);
                    } else {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(BioSatelliteHandler.buildRelayPanel(data, sp), false);
                    }
                }
                case 12 -> { // Communication Towers
                    if (rightClick) {
                        CommTowerHandler.refuelTower(sp, null);
                        clickSound(sp, 1.0f);
                    } else {
                        closeAfter = true;
                        sp.closeContainer();
                        if (CommTowerHandler.isPlayerInOnlineTower(sp, data, System.currentTimeMillis())) {
                            CommTowerHandler.scanTower(sp, null);
                        } else {
                            sp.displayClientMessage(CommTowerHandler.buildTowerListPanel(server, sp), false);
                        }
                    }
                }
                case 13 -> { // Orbital Supply Drops
                    closeAfter = true;
                    sp.closeContainer();
                    sp.displayClientMessage(
                            rightClick ? SupplyDropHandler.buildStatusPanel(sp) : SupplyDropHandler.buildHelpPanel(sp),
                            false
                    );
                }
                case 14 -> { // Weekly Community Goal
                    if (rightClick) {
                        CommunityGoalHandler.donateHeldItem(sp);
                        clickSound(sp, 1.25f);
                    } else {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(CommunityGoalHandler.buildGoalPanel(server), false);
                    }
                }
                case 15 -> { // Daily Contract & Record
                    if (rightClick) {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(SquadSystemsHandler.buildStatsPanel(sp), false);
                    } else {
                        SquadSystemsHandler.showOrAssignContract(sp);
                        clickSound(sp, 1.1f);
                    }
                }
                case 16 -> { // Hall of Fame & Last Death
                    closeAfter = true;
                    sp.closeContainer();
                    if (rightClick) {
                        SquadSystemsHandler.showLastDeath(sp);
                    } else {
                        sp.displayClientMessage(UndeadRealmCommands.buildHallOfFamePanel(server), false);
                    }
                }
                case 20 -> { // Sell / Appraise Held Gun
                    closeAfter = true;
                    sp.closeContainer();
                    SupplyRadioBlock.handleSellGunCommand(sp, false, !rightClick);
                }
                case 22 -> { // Squad Comms (SOS / Ping)
                    closeAfter = true;
                    sp.closeContainer();
                    if (rightClick) {
                        SquadSystemsHandler.sendPing(sp, "Rally Point");
                    } else {
                        var msg = TacticalUi.header("\u00A7c", "\uD83D\uDCE1", "SQUAD COMMS", "\u00A77Emergency & Rally")
                                .append(TacticalUi.line("\u00A77Broadcast your location, HP & direction to online teammates."))
                                .append(TacticalUi.actionBar(
                                        TacticalUi.runBtn("\uD83D\uDEA8 Fire SOS", ChatFormatting.RED, "/sos", "Send emergency distress flare & coordinates"),
                                        TacticalUi.runBtn("\uD83D\uDCCD Rally Ping", ChatFormatting.GREEN, "/ping Rally Point", "Mark a rally point at your location"),
                                        TacticalUi.runBtn("\u2620 Last Death", ChatFormatting.YELLOW, "/lastdeath", "Show distance & bearing to your last death"),
                                        TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Re-open Tactical HQ")
                                ))
                                .append(TacticalUi.footer());
                        sp.displayClientMessage(msg, false);
                    }
                }
                case 24 -> { // Ballistics & AP Cheat Sheet
                    closeAfter = true;
                    sp.closeContainer();
                    var msg = TacticalUi.header("\u00A7e", "\uD83D\uDCD6", "BALLISTICS & COMBAT INTEL", "\u00A77Quick Reference")
                            .append(TacticalUi.line("\u00A77AP Thresholds: \u00A7eT2=0.15 \u00A78\u2022 \u00A76T3=0.25 \u00A78\u2022 \u00A7cT4=0.40 \u00A78| \u00A7aHeadshot: +0.10 AP"))
                            .append(TacticalUi.line("\u00A77Armor-Crack: \u00A7fHeavy melee lowers required AP by \u00A7a-0.15\u00A7f for \u00A7a6s"))
                            .append(TacticalUi.line("\u00A77Slayer Momentum: \u00A7fMelee kill heals \u00A7c+1\u2665 \u00A7f& \u00A7a+15% gun dmg\u00A7f for 4s"))
                            .append(TacticalUi.line("\u00A77Bypass Deflection: \u00A7fRPG-7, M320, HE ammo mod & all melee"))
                            .append(TacticalUi.line("\u00A77Gunsmith Bonus Ammo: \u00A7fGunner +50% \u00A78| \u00A7fGhost +25% \u00A78| \u00A7fRecon/Breacher +20% \u00A78| \u00A7fTech +15%"))
                            .append(TacticalUi.line("\u00A77Manual Recipe: \u00A7eRotten Flesh / Fiber / Biomass + Bullet + Book"))
                            .append(TacticalUi.actionBar(
                                    TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Re-open Tactical HQ"),
                                    TacticalUi.runBtn("\uD83D\uDCCB Sitrep", ChatFormatting.GRAY, "/sitrep", "View server sitrep")
                            ))
                            .append(TacticalUi.footer());
                    sp.displayClientMessage(msg, false);
                }
                default -> {
                    // Decorative pane
                }
            }

            if (!closeAfter) {
                populateSlots(sp, inv);
                broadcastChanges();
                sendAllDataToRemote();
                sp.inventoryMenu.broadcastChanges();
            }
        }
    }

    private static void clickSound(ServerPlayer sp, float pitch) {
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, pitch);
    }

    private static void populateSlots(ServerPlayer sp, SimpleContainer inv) {
        ItemStack black = named(Items.BLACK_STAINED_GLASS_PANE, " ", List.of(), false);
        ItemStack gray = named(Items.GRAY_STAINED_GLASS_PANE, " ", List.of(), false);
        for (int i = 0; i < SIZE; i++) {
            boolean corner = (i == 0 || i == 8 || i == 18 || i == 26);
            inv.setItem(i, corner ? black.copy() : gray.copy());
        }

        MinecraftServer server = sp.serverLevel().getServer();
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        long now = System.currentTimeMillis();
        CommunitySavedData.PlayerRecord rec = data.getOrCreateRecord(sp.getUUID().toString(), sp.getGameProfile().getName());

        // Slot 4: Live Server Sitrep
        int defcon = data.isSatelliteUnlocked() ? BioSatelliteHandler.getCurrentDefcon(server) : -1;
        inv.setItem(4, named(Items.CLOCK, "\u00A7b\u00A7l\u2605 LIVE SERVER SITREP", List.of(
                "\u00A77Chapter: \u00A7f" + data.getChapter() + " \u00A78| \u00A77Goals Done: \u00A7f" + data.getGoalsCompleted(),
                "\u00A77Bio-Sat: " + (data.isSatelliteUnlocked() ? "\u00A7aONLINE \u00A77(DEFCON " + defcon + ")" : "\u00A7e" + BioSatelliteHandler.getSatellitePercent(data) + "% Built"),
                "\u00A77Relay: " + (data.isRelayUnlocked() ? "\u00A7aONLINE" : "\u00A7e" + BioSatelliteHandler.getRelayPercent(data) + "% Built"),
                "\u00A77Towers: \u00A7f" + data.countOnlineTowers(now) + "/" + data.getTowers().size() + " online",
                "\u00A77Blood Moon: \u00A7c" + SquadSystemsHandler.nextBloodMoonCountdown(),
                "",
                "\u00A7e\u25B6 Click: \u00A7fOpen full clickable Sitrep"
        ), false));

        // Slot 10: Orbital Bio-Satellite
        boolean satOn = data.isSatelliteUnlocked();
        List<String> satLore = new ArrayList<>();
        if (satOn) {
            BioSatelliteHandler.SweepReport r = BioSatelliteHandler.getCachedOrRunSweep(server);
            satLore.add("\u00A7a\u2714 ONLINE \u00A78| \u00A77DEFCON \u00A7f" + r.defcon());
            satLore.add("\u00A77Hiveminds: \u00A7f" + r.totalHiveminds() + "/" + r.protoWorldThreshold() + " \u00A78| \u00A77Calamities: \u00A7c" + r.calamities().size());
            satLore.add("\u00A77Mounds: \u00A7f" + r.moundCount() + " \u00A78| \u00A77Loaded Bio: \u00A7f" + r.totalLoadedSpore());
            satLore.add("\u00A77Hotspot: \u00A7e" + r.hotspotSector());
            satLore.add("");
            satLore.add("\u00A7e\u25B6 Left-Click: \u00A7fRun Telemetry Scan");
        } else {
            int pct = BioSatelliteHandler.getSatellitePercent(data);
            satLore.add("\u00A7eBuilding \u2014 \u00A7f" + pct + "% Complete");
            satLore.add("\u00A77Hull: " + TacticalUi.progressBar(data.getSatHull(), BallisticsConfig.SAT_HULL_TARGET.get(), 8));
            satLore.add("\u00A77Avionics: " + TacticalUi.progressBar(data.getSatAvionics(), BallisticsConfig.SAT_AVIONICS_TARGET.get(), 8));
            satLore.add("\u00A77Fuel: " + TacticalUi.progressBar(data.getSatFuel(), BallisticsConfig.SAT_FUEL_TARGET.get(), 8));
            satLore.add("\u00A77Bio-Samples: " + TacticalUi.progressBar(data.getSatBioSamples(), BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get(), 8));
            satLore.add("\u00A77Cash Stacks: " + TacticalUi.progressBar(data.getSatCashStacks(), BallisticsConfig.SAT_CASH_STACKS_TARGET.get(), 8));
            satLore.add("");
            satLore.add("\u00A7e\u25B6 Left-Click: \u00A7fView Full Panel");
            satLore.add("\u00A7a\u25B6 Right-Click: \u00A7fDonate Held Item");
        }
        inv.setItem(10, named(Items.SPYGLASS, "\u00A7b\u00A7l\uD83D\uDEF0 ORBITAL BIO-SATELLITE", satLore, satOn));

        // Slot 11: Black Market Orbital Relay
        boolean relOn = data.isRelayUnlocked();
        long cdMs = BallisticsConfig.RELAY_RESUPPLY_COOLDOWN_HOURS.get() * 3_600_000L;
        long lastResupply = data.getLastResupplyMs(sp.getUUID().toString());
        boolean resupplyReady = relOn && (lastResupply <= 0L || (now - lastResupply) >= cdMs);
        List<String> relLore = new ArrayList<>();
        if (relOn) {
            relLore.add("\u00A7a\u2714 ONLINE \u00A78| \u00A77-" + BallisticsConfig.RELAY_RADIO_DISCOUNT_PCT.get() + "% Buy \u00A78| \u00A77+" + BallisticsConfig.RELAY_GUN_BUYBACK_BONUS_PCT.get() + "% Sell");
            relLore.add(resupplyReady
                    ? "\u00A7a\u2605 Daily /resupply READY!"
                    : "\u00A77Next /resupply: \u00A7e" + CommTowerHandler.formatDurationShort(cdMs - (now - lastResupply)));
            relLore.add("");
            relLore.add("\u00A7e\u25B6 Left-Click: \u00A7fClaim Daily /resupply");
        } else {
            relLore.add("\u00A7eBuilding \u2014 \u00A7f" + BioSatelliteHandler.getRelayPercent(data) + "% Complete");
            relLore.add("\u00A77Frame: " + TacticalUi.progressBar(data.getRelayHull(), BallisticsConfig.RELAY_HULL_TARGET.get(), 8));
            relLore.add("\u00A77Electronics: " + TacticalUi.progressBar(data.getRelayElectronics(), BallisticsConfig.RELAY_ELECTRONICS_TARGET.get(), 8));
            relLore.add("\u00A77Fuel: " + TacticalUi.progressBar(data.getRelayFuel(), BallisticsConfig.RELAY_FUEL_TARGET.get(), 8));
            relLore.add("\u00A77Cash Stacks: " + TacticalUi.progressBar(data.getRelayCashStacks(), BallisticsConfig.RELAY_CASH_STACKS_TARGET.get(), 8));
            relLore.add("");
            relLore.add("\u00A7e\u25B6 Left-Click: \u00A7fView Full Panel");
            relLore.add("\u00A7a\u25B6 Right-Click: \u00A7fDonate Held Item");
        }
        inv.setItem(11, named(Items.BEACON, "\u00A76\u00A7l\uD83D\uDEF0 ORBITAL RELAY", relLore, resupplyReady));

        // Slot 12: Communication Towers
        int onlineTowers = data.countOnlineTowers(now);
        List<String> towLore = new ArrayList<>();
        towLore.add("\u00A77Active Grid: \u00A7f" + onlineTowers + "/" + data.getTowers().size() + " online \u00A78(" + BallisticsConfig.TOWER_RADIUS.get() + "m)");
        towLore.add("\u00A77Fuel: \u00A7f1 bucket = " + BallisticsConfig.TOWER_FUEL_HOURS_PER_BUCKET.get() + "h \u00A78(max " + BallisticsConfig.TOWER_MAX_FUEL_BUCKETS.get() + "d)");
        int shown = 0;
        for (CommunitySavedData.TowerData t : data.getTowers()) {
            if (shown >= 3) break;
            String st = t.isOnline(now) ? "\u00A7a\u25CF " + CommTowerHandler.formatDurationShort(t.remainingMs(now)) : "\u00A7c\u25CF OFFLINE";
            towLore.add("\u00A77\u2022 \u00A7f" + t.name + " " + st);
            shown++;
        }
        towLore.add("");
        towLore.add("\u00A7e\u25B6 Left-Click: \u00A7fScan Local / List All");
        towLore.add("\u00A7a\u25B6 Right-Click: \u00A7fRefuel Held Bucket");
        inv.setItem(12, named(Items.LIGHTNING_ROD, "\u00A7a\u00A7l\uD83D\uDCE1 COMM TOWERS", towLore, onlineTowers > 0));

        // Slot 13: Orbital Supply Drops
        int normCost = BallisticsConfig.SUPPLY_DROP_NORMAL_COST_STACKS.get();
        int supCost = BallisticsConfig.SUPPLY_DROP_SUPER_COST_STACKS.get();
        long dropCd = SupplyDropHandler.getCooldownRemainingSeconds(sp.getUUID());
        inv.setItem(13, named(Items.BARREL, "\u00A76\u00A7l\u2708 ORBITAL SUPPLY DROPS", List.of(
                "\u00A7aNormal Drop: \u00A7f" + normCost + " Cash Stacks \u00A78(Safe, 0 Spore)",
                "\u00A76Super Drop: \u00A7f" + supCost + " Cash Stacks \u00A7c(Spore Ambush!)",
                "\u00A77Modifiers: " + (BallisticsConfig.SUPPLY_DROP_ENABLE_MODIFIERS.get() ? "\u00A7aActive (6 + Blood Signal)" : "\u00A78Standard"),
                "\u00A77Cooldown: " + (dropCd > 0 ? "\u00A7e" + dropCd + "s left" : "\u00A7aReady"),
                "",
                "\u00A7e\u25B6 Left-Click: \u00A7fOpen Drop Launcher Panel",
                "\u00A7b\u25B6 Right-Click: \u00A7fCheck Inbound Drops"
        ), dropCd <= 0 && SupplyDropHandler.getPendingCount() > 0));

        // Slot 14: Weekly Community Goal
        CommunityGoalHandler.GoalDef goal = CommunityGoalHandler.getActiveGoal(data);
        int gTarget = CommunityGoalHandler.getActiveTarget(data);
        int gProg = Math.min(gTarget, data.getGoalProgress());
        List<String> gLore = new ArrayList<>();
        gLore.add("\u00A7f" + goal.title() + " \u00A78[Ch." + data.getChapter() + "]");
        gLore.add("\u00A77" + TacticalUi.progressBar(gProg, gTarget, 10));
        if (data.isRadioDiscountActive()) {
            long hrsLeft = Math.max(1L, (data.getRadioDiscountUntilMs() - now) / 3_600_000L);
            gLore.add("\u00A7a\u2605 -20% Radio Sale (" + hrsLeft + "h left)");
        }
        gLore.add("");
        gLore.add("\u00A7e\u25B6 Left-Click: \u00A7fView Goal Panel");
        if (goal.isSupplyDrive()) {
            gLore.add("\u00A7a\u25B6 Right-Click: \u00A7fDonate Held Item");
        }
        inv.setItem(14, named(Items.TARGET, "\u00A76\u00A7l\u2605 COMMUNITY GOAL", gLore, data.isRadioDiscountActive()));

        // Slot 15: Daily Contract & Service Record
        String cStr = (!rec.activeContractType.isEmpty() && !rec.activeContractAwarded)
                ? rec.activeContractProgress + "/" + rec.activeContractTarget
                : "None (click to assign!)";
        inv.setItem(15, named(Items.WRITABLE_BOOK, "\u00A7e\u00A7l\uD83D\uDCDC CONTRACT & RECORD", List.of(
                "\u00A77Rank: \u00A7a" + SquadSystemsHandler.resolveRank(rec),
                "\u00A77Active Contract: \u00A7f" + cStr,
                "\u00A77Done Today: \u00A7f" + rec.contractsDoneToday + "/" + BallisticsConfig.MAX_CONTRACTS_PER_DAY.get(),
                "\u00A77Spore Kills: \u00A7f" + rec.sporeKills + " \u00A78| \u00A77Calamities: \u00A7c" + rec.calamityAssists,
                "",
                "\u00A7e\u25B6 Left-Click: \u00A7fCheck / Assign Contract",
                "\u00A7b\u25B6 Right-Click: \u00A7fView Service Record"
        ), false));

        // Slot 16: Hall of Fame & Last Death
        inv.setItem(16, named(Items.NETHER_STAR, "\u00A7d\u00A7l\uD83C\uDFC6 HALL OF FAME", List.of(
                "\u00A77Calamity First Kills: \u00A7e" + data.getFirstCalamityKills().size(),
                "\u00A77Blood Moon Survivors: \u00A7c" + data.getBloodMoonsSurvived().size(),
                "\u00A77Top Contributors: \u00A7a" + data.getTotalGoalContributions().size(),
                "\u00A77Last Death: " + (rec.hasLastDeath ? "\u00A7f" + rec.lastDeathX + ", " + rec.lastDeathY + ", " + rec.lastDeathZ : "\u00A78None"),
                "",
                "\u00A7e\u25B6 Left-Click: \u00A7fOpen Hall of Fame",
                "\u00A7c\u25B6 Right-Click: \u00A7fShow Last Death"
        ), !data.getFirstCalamityKills().isEmpty()));

        // Slot 20: Sell / Appraise Held Gun
        inv.setItem(20, named(Items.EMERALD, "\u00A7a\u00A7l\uD83D\uDCB5 SELL / APPRAISE GUN", List.of(
                "\u00A77Stand within \u00A7f8 blocks\u00A77 of a Supply Radio",
                "\u00A77while holding an un-modded TaCZ gun.",
                "\u00A78(Or open Radio Ch.5 empty-handed!)",
                "",
                "\u00A7e\u25B6 Left-Click: \u00A7fAppraise Held Gun",
                "\u00A7a\u25B6 Right-Click: \u00A7fSell Held Gun (confirm)"
        ), false));

        // Slot 22: Squad Comms
        inv.setItem(22, named(Items.REDSTONE_TORCH, "\u00A7c\u00A7l\uD83D\uDCE1 SQUAD COMMS", List.of(
                "\u00A77Coordinate with teammates via",
                "\u00A77distress flares, rally pings & death coords.",
                "",
                "\u00A7e\u25B6 Left-Click: \u00A7fOpen SOS / Ping Buttons",
                "\u00A7a\u25B6 Right-Click: \u00A7fQuick Rally Ping Here"
        ), false));

        // Slot 24: Ballistics Cheat Sheet
        inv.setItem(24, named(Items.BOOK, "\u00A7e\u00A7l\uD83D\uDCD6 BALLISTICS CHEAT SHEET", List.of(
                "\u00A77AP Tiers: \u00A7eT2=0.15 \u00A76T3=0.25 \u00A7cT4=0.40",
                "\u00A77Headshots: \u00A7a+0.10 AP",
                "\u00A77Armor-Crack: \u00A7fHeavy melee \u00A7a-0.15 AP (6s)",
                "\u00A77Slayer Momentum: \u00A7c+1\u2665 \u00A7f& \u00A7a+15% gun dmg (4s)",
                "",
                "\u00A7e\u25B6 Click: \u00A7fPrint full cheat sheet in chat"
        ), false));
    }

    private static ItemStack named(Item item, String name, List<String> loreLines, boolean glint) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        if (loreLines != null && !loreLines.isEmpty()) {
            List<Component> comps = new ArrayList<>(loreLines.size());
            for (String s : loreLines) {
                comps.add(Component.literal(s));
            }
            stack.set(DataComponents.LORE, new ItemLore(comps));
        }
        if (glint) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        }
        return stack;
    }

    private CommandTerminalGui() {}
}
