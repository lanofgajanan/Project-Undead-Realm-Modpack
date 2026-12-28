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
                Component.literal("\u00A73\u00A7lHQ  \u00A78/  Field operations")
        ));
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.35f);
    }

    public static void openSupplyDropLauncher(ServerPlayer sp) {
        if (sp == null) return;
        sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new DropLauncherMenu(id, inv, sp),
                Component.literal("\u00A74\u00A7lORBITAL  \u00A78/  Supply drops")
        ));
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.25f);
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
                case 2, 6 -> clickSound(sp, 1.15f);
                case 8 -> { sp.closeContainer(); server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(),"squad"); return; }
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
                        server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(),"squad view 7");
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
                        server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(),"squad view 6");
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
                    if (rightClick) {
                        sp.displayClientMessage(SupplyDropHandler.buildStatusPanel(sp), false);
                    } else {
                        openSupplyDropLauncher(sp);
                    }
                }
                case 14 -> { // Weekly Community Goal
                    if (rightClick) {
                        CommunityGoalHandler.donateHeldItem(sp);
                        clickSound(sp, 1.25f);
                    } else {
                        closeAfter = true;
                        sp.closeContainer();
                        server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(),"squad view 8");
                    }
                }
                case 15 -> { // Daily Contract & Record
                    if (rightClick) {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(SquadSystemsHandler.buildStatsPanel(sp), false);
                    } else {
                        closeAfter = true;
                        sp.closeContainer();
                        server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(),"squad view 9");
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
                                        TacticalUi.runBtn("Fire SOS", ChatFormatting.RED, "/sos", "Send emergency distress flare & coordinates"),
                                        TacticalUi.runBtn("Rally Ping", ChatFormatting.GREEN, "/ping Rally Point", "Mark a rally point at your location"),
                                        TacticalUi.runBtn("\u2620 Last Death", ChatFormatting.YELLOW, "/lastdeath", "Show distance & bearing to your last death"),
                                        TacticalUi.runBtn("HQ GUI", ChatFormatting.AQUA, "/hq", "Re-open Tactical HQ")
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
                                    TacticalUi.runBtn("HQ GUI", ChatFormatting.AQUA, "/hq", "Re-open Tactical HQ"),
                                    TacticalUi.runBtn("Sitrep", ChatFormatting.GRAY, "/sitrep", "View server sitrep")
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

    private static void drawFrame(ServerPlayer sp, SimpleContainer inv, Item accent) {
        ItemStack background = new ItemStack(Items.BLACK_STAINED_GLASS_PANE);
        ItemStack stripe = new ItemStack(accent);
        background.set(DataComponents.HIDE_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        stripe.set(DataComponents.HIDE_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        for (int i = 0; i < SIZE; i++) {
            boolean edge = i % 9 == 0 || i % 9 == 8;
            inv.setItem(i, (edge ? stripe : background).copy());
        }

        int cash = CommTowerHandler.countCash(sp);
        List<String> wallet = new ArrayList<>();
        wallet.add("\u00A7f" + cash + " RC \u00A77in inventory");
        wallet.add("\u00A77Equivalent to \u00A7f" + cash / 9 + " bundles + " + cash % 9 + " RC");
        var surge = SupplyRadioMerchant.getDailyBioSurge();
        if (surge != null) {
            wallet.add("");
            wallet.add("\u00A7aBio-Salvage  +" + surge.bonusPct() + "% today");
            wallet.add("\u00A77Radio Ch. 6  \u00A7f" + surge.displayName());
        }
        inv.setItem(2, named(ModItems.CASH_BUNDLE.get(), "\u00A76\u00A7lFIELD WALLET", wallet, false));
        inv.setItem(6, named(Items.RECOVERY_COMPASS, "\u00A7b\u00A7lREFRESH", List.of(
                "\u00A77Update balances and status",
                "\u00A77without closing this menu."
        ), false));
    }

    private static void populateSlots(ServerPlayer sp, SimpleContainer inv) {
        drawFrame(sp, inv, Items.CYAN_STAINED_GLASS_PANE);
        inv.setItem(8, named(Items.MAP, "§aFIELD TABLET", List.of("§7Company, crew, flight operations • /squad"),false));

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
            satLore.add("\u00A7e\u25B6 Left: \u00A7fRun Telemetry Scan");
        } else {
            int pct = BioSatelliteHandler.getSatellitePercent(data);
            satLore.add("\u00A7eBuilding \u2014 \u00A7f" + pct + "% Complete");
            satLore.add("\u00A77Hull: " + TacticalUi.progressBar(data.getSatHull(), BallisticsConfig.SAT_HULL_TARGET.get(), 8));
            satLore.add("\u00A77Avionics: " + TacticalUi.progressBar(data.getSatAvionics(), BallisticsConfig.SAT_AVIONICS_TARGET.get(), 8));
            satLore.add("\u00A77Fuel: " + TacticalUi.progressBar(data.getSatFuel(), BallisticsConfig.SAT_FUEL_TARGET.get(), 8));
            satLore.add("\u00A77Bio-Samples: " + TacticalUi.progressBar(data.getSatBioSamples(), BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get(), 8));
            satLore.add("\u00A77Credit Bundles: " + TacticalUi.progressBar(data.getSatCashStacks(), BallisticsConfig.SAT_CASH_STACKS_TARGET.get(), 8));
            satLore.add("");
            satLore.add("\u00A7e\u25B6 Left: \u00A7fView Full Panel");
            satLore.add("\u00A7b\u25B6 Right: \u00A7fDonate Held Item");
        }
        inv.setItem(10, named(Items.SPYGLASS, "\u00A7b\u00A7lORBITAL BIO-SATELLITE", satLore, satOn));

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
            relLore.add("\u00A7e\u25B6 Left: \u00A7fClaim Daily /resupply");
        } else {
            relLore.add("\u00A7eBuilding \u2014 \u00A7f" + BioSatelliteHandler.getRelayPercent(data) + "% Complete");
            relLore.add("\u00A77Frame: " + TacticalUi.progressBar(data.getRelayHull(), BallisticsConfig.RELAY_HULL_TARGET.get(), 8));
            relLore.add("\u00A77Electronics: " + TacticalUi.progressBar(data.getRelayElectronics(), BallisticsConfig.RELAY_ELECTRONICS_TARGET.get(), 8));
            relLore.add("\u00A77Fuel: " + TacticalUi.progressBar(data.getRelayFuel(), BallisticsConfig.RELAY_FUEL_TARGET.get(), 8));
            relLore.add("\u00A77Credit Bundles: " + TacticalUi.progressBar(data.getRelayCashStacks(), BallisticsConfig.RELAY_CASH_STACKS_TARGET.get(), 8));
            relLore.add("");
            relLore.add("\u00A7e\u25B6 Left: \u00A7fView Full Panel");
            relLore.add("\u00A7b\u25B6 Right: \u00A7fDonate Held Item");
        }
        inv.setItem(11, named(Items.BEACON, "\u00A76\u00A7lORBITAL RELAY", relLore, resupplyReady));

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
        towLore.add("\u00A7e\u25B6 Left: \u00A7fScan Local / List All");
        towLore.add("\u00A7b\u25B6 Right: \u00A7fRefuel Held Bucket");
        inv.setItem(12, named(Items.LIGHTNING_ROD, "\u00A7a\u00A7lCOMM TOWERS", towLore, onlineTowers > 0));

        // Slot 13: Orbital Supply Drops
        long dropCd = SupplyDropHandler.getCooldownRemainingSeconds(sp.getUUID());
        inv.setItem(13, named(ModItems.CRATE.get(), "\u00A76\u00A7l\u2708 ORBITAL SUPPLY DROPS", List.of(
                "\u00A77Safe Drops (0 Spore):",
                "\u00A7d  Medic \u00A7f" + SupplyDropHandler.DropType.MEDIC.getCostStacks() + " \u00A78| \u00A7eAmmo \u00A7f" + SupplyDropHandler.DropType.AMMO.getCostStacks() + " \u00A78| \u00A7fBuild \u00A7f" + SupplyDropHandler.DropType.CONSTRUCTION.getCostStacks(),
                "\u00A76  Eng \u00A7f" + SupplyDropHandler.DropType.ENGINEERING.getCostStacks() + " \u00A78| \u00A7bTactical \u00A7f" + SupplyDropHandler.DropType.TACTICAL.getCostStacks() + " \u00A78| \u00A7aNormal \u00A7f" + SupplyDropHandler.DropType.NORMAL.getCostStacks(),
                "\u00A76Super Drop: \u00A7f" + SupplyDropHandler.DropType.SUPER.getCostStacks() + " Stacks \u00A7c(Spore Ambush!)",
                "\u00A77Cooldown: " + (dropCd > 0 ? "\u00A7e" + dropCd + "s left" : "\u00A7aReady"),
                "",
                "\u00A7e\u25B6 Left: \u00A7fBrowse drops",
                "\u00A7b\u25B6 Right: \u00A7fTrack inbound crates"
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
        gLore.add("\u00A7e\u25B6 Left: \u00A7fView Goal Panel");
        if (goal.isSupplyDrive()) {
            gLore.add("\u00A7b\u25B6 Right: \u00A7fDonate Held Item");
        }
        inv.setItem(14, named(Items.TARGET, "\u00A76\u00A7l\u2605 COMMUNITY GOAL", gLore, data.isRadioDiscountActive()));

        // Slot 15: Daily Contract & Service Record
        String cStr = (!rec.activeContractType.isEmpty() && !rec.activeContractAwarded)
                ? rec.activeContractProgress + "/" + rec.activeContractTarget
                : "None (click to assign!)";
        inv.setItem(15, named(Items.WRITABLE_BOOK, "\u00A7e\u00A7lCONTRACT & RECORD", List.of(
                "\u00A77Rank: \u00A7a" + SquadSystemsHandler.resolveRank(rec),
                "\u00A77Active Contract: \u00A7f" + cStr,
                "\u00A77Done Today: \u00A7f" + rec.contractsDoneToday + "/" + BallisticsConfig.MAX_CONTRACTS_PER_DAY.get(),
                "\u00A77Spore Kills: \u00A7f" + rec.sporeKills + " \u00A78| \u00A77Calamities: \u00A7c" + rec.calamityAssists,
                "",
                "\u00A7e\u25B6 Left: \u00A7fCheck / Assign Contract",
                "\u00A7b\u25B6 Right: \u00A7fView Service Record"
        ), false));

        // Slot 16: Hall of Fame & Last Death
        inv.setItem(16, named(Items.NETHER_STAR, "\u00A7d\u00A7lHALL OF FAME", List.of(
                "\u00A77Calamity First Kills: \u00A7e" + data.getFirstCalamityKills().size(),
                "\u00A77Blood Moon Survivors: \u00A7c" + data.getBloodMoonsSurvived().size(),
                "\u00A77Top Contributors: \u00A7a" + data.getTotalGoalContributions().size(),
                "\u00A77Last Death: " + (rec.hasLastDeath ? "\u00A7f" + rec.lastDeathX + ", " + rec.lastDeathY + ", " + rec.lastDeathZ : "\u00A78None"),
                "",
                "\u00A7e\u25B6 Left: \u00A7fOpen Hall of Fame",
                "\u00A7b\u25B6 Right: \u00A7fShow Last Death"
        ), !data.getFirstCalamityKills().isEmpty()));

        // Slot 20: Sell / Appraise Held Gun
        inv.setItem(20, named(ModItems.CASH.get(), "\u00A7a\u00A7lSELL / APPRAISE GUN", List.of(
                "\u00A77Stand within \u00A7f8 blocks\u00A77 of a Supply Radio",
                "\u00A77while holding an un-modded TaCZ gun.",
                "\u00A78(Or open Radio Ch.5 empty-handed!)",
                "",
                "\u00A7e\u25B6 Left: \u00A7fAppraise Held Gun",
                "\u00A7b\u25B6 Right: \u00A7fSell Held Gun (confirm)"
        ), false));

        // Slot 22: Squad Comms
        inv.setItem(22, named(Items.REDSTONE_TORCH, "\u00A7c\u00A7lSQUAD COMMS", List.of(
                "\u00A77Coordinate with teammates via",
                "\u00A77distress flares, rally pings & death coords.",
                "",
                "\u00A7e\u25B6 Left: \u00A7fOpen SOS / Ping Buttons",
                "\u00A7b\u25B6 Right: \u00A7fQuick Rally Ping Here"
        ), false));

        // Slot 24: Ballistics Cheat Sheet
        inv.setItem(24, named(Items.BOOK, "\u00A7e\u00A7lBALLISTICS CHEAT SHEET", List.of(
                "\u00A77AP Tiers: \u00A7eT2=0.15 \u00A76T3=0.25 \u00A7cT4=0.40",
                "\u00A77Headshots: \u00A7a+0.10 AP",
                "\u00A77Armor-Crack: \u00A7fHeavy melee \u00A7a-0.15 AP (6s)",
                "\u00A77Slayer Momentum: \u00A7c+1\u2665 \u00A7f& \u00A7a+15% gun dmg (4s)",
                "",
                "\u00A7e\u25B6 Click: \u00A7fPrint full cheat sheet in chat"
        ), false));
    }

    private static final class DropLauncherMenu extends ChestMenu {
        private final SimpleContainer inv;
        private DropOrder review;

        DropLauncherMenu(int containerId, Inventory playerInv, ServerPlayer owner) {
            this(containerId, playerInv, new SimpleContainer(SIZE), owner);
        }

        private DropLauncherMenu(int containerId, Inventory playerInv, SimpleContainer container, ServerPlayer owner) {
            super(MenuType.GENERIC_9x3, containerId, playerInv, container, 3);
            this.inv = container;
            populateDropLauncherSlots(owner, container);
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
            if (player instanceof ServerPlayer spCarry && !getCarried().isEmpty()) {
                CommunityGoalHandler.giveOrDrop(spCarry, getCarried().copy());
            }
            setCarried(ItemStack.EMPTY);
            if (!(player instanceof ServerPlayer sp)) return;
            if (slotId < 0 || slotId >= SIZE || (clickType != ClickType.PICKUP && clickType != ClickType.QUICK_MOVE)) {
                broadcastChanges();
                sendAllDataToRemote();
                sp.inventoryMenu.broadcastChanges();
                return;
            }

            if (review != null) {
                if (slotId == 21) {
                    review = null;
                    populateDropLauncherSlots(sp, inv);
                } else if (slotId == 23 && button == 0 && clickType == ClickType.PICKUP) {
                    DropOrder order = review;
                    if (CommTowerHandler.countCash(sp) < order.price() * 9) {
                        showReview(sp, inv, order);
                    } else if (order.price() != order.type().getCostStacks()) {
                        review = null;
                        populateDropLauncherSlots(sp, inv);
                        sp.displayClientMessage(Component.literal("\u00A7ePrice changed. Select a drop again."), true);
                    } else {
                        sp.closeContainer();
                        SupplyDropHandler.requestDrop(sp, order.type(), order.x(), order.z());
                        return;
                    }
                }
                sendAllDataToRemote();
                return;
            }

            boolean rightClick = (button == 1);
            boolean closeAfter = false;
            SupplyDropHandler.DropType selected = switch (slotId) {
                case 10 -> SupplyDropHandler.DropType.MEDIC;
                case 11 -> SupplyDropHandler.DropType.AMMO;
                case 12 -> SupplyDropHandler.DropType.CONSTRUCTION;
                case 13 -> SupplyDropHandler.DropType.ENGINEERING;
                case 14 -> SupplyDropHandler.DropType.TACTICAL;
                case 15 -> SupplyDropHandler.DropType.NORMAL;
                case 16 -> SupplyDropHandler.DropType.SUPER;
                default -> null;
            };

            if (selected != null) {
                if (rightClick) {
                    closeAfter = true;
                    sp.closeContainer();
                    var prompt = TacticalUi.header(selected.color, "\u2708", selected.displayName, "\u00A7f" + selected.getCostStacks() + " Credit Bundles")
                            .append(TacticalUi.line("\u00A77" + selected.getSummary()))
                            .append(TacticalUi.actionBar(
                                    TacticalUi.suggestBtn("Enter Custom X Z", ChatFormatting.GOLD,
                                            "/supplydrop " + selected.id + " ",
                                            "Pre-fills /supplydrop " + selected.id + " so you can enter X Z coordinates"),
                                    TacticalUi.runBtn("Back", ChatFormatting.AQUA,
                                            "/supplydrop gui", "Return to drop selection")
                            ))
                            .append(TacticalUi.footer());
                    sp.displayClientMessage(prompt, false);
                } else {
                    review = new DropOrder(selected, selected.getCostStacks(), sp.getBlockX(), sp.getBlockZ());
                    showReview(sp, inv, review);
                    clickSound(sp, 1.15f);
                    sendAllDataToRemote();
                    return;
                }
            } else {
                switch (slotId) {
                    case 2, 4, 6 -> clickSound(sp, 1.15f);
                    case 20 -> {
                        closeAfter = true;
                        sp.closeContainer();
                        openFor(sp);
                    }
                    case 22 -> {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(SupplyDropHandler.buildStatusPanel(sp), false);
                    }
                    case 24 -> {
                        closeAfter = true;
                        sp.closeContainer();
                        sp.displayClientMessage(SupplyDropHandler.buildHelpPanel(sp), false);
                    }
                    default -> {
                    }
                }
            }

            if (!closeAfter) {
                populateDropLauncherSlots(sp, inv);
                broadcastChanges();
                sendAllDataToRemote();
                sp.inventoryMenu.broadcastChanges();
            }
        }
    }

    private static void populateDropLauncherSlots(ServerPlayer sp, SimpleContainer inv) {
        drawFrame(sp, inv, Items.ORANGE_STAINED_GLASS_PANE);

        long dropCd = SupplyDropHandler.getCooldownRemainingSeconds(sp.getUUID());
        int maxPending = BallisticsConfig.SUPPLY_DROP_MAX_PENDING.get();
        int maxDist = BallisticsConfig.SUPPLY_DROP_MAX_DISTANCE.get();
        inv.setItem(4, named(Items.COMPASS, "\u00A76\u00A7l\u2708 LAUNCHER STATUS", List.of(
                "\u00A77Cooldown: " + (dropCd > 0 ? "\u00A7e" + dropCd + "s remaining" : "\u00A7aREADY"),
                "\u00A77Inbound Airspace: \u00A7f" + SupplyDropHandler.getPendingCount() + "/" + maxPending,
                "\u00A77Max Range: \u00A7f" + maxDist + "m \u00A78(Overworld only)",
                "\u00A77Modifiers: " + (BallisticsConfig.SUPPLY_DROP_ENABLE_MODIFIERS.get() ? "\u00A7a6 Active + Blood Signal" : "\u00A78Standard"),
                "",
                "\u00A7e\u25B6 Click: \u00A7fRefresh cooldown & status"
        ), dropCd <= 0));

        int cash = CommTowerHandler.countCash(sp);
        inv.setItem(10, dropIcon(Items.GOLDEN_APPLE, SupplyDropHandler.DropType.MEDIC, cash));
        inv.setItem(11, dropIcon(Items.GUNPOWDER, SupplyDropHandler.DropType.AMMO, cash));
        inv.setItem(12, dropIcon(Items.BRICKS, SupplyDropHandler.DropType.CONSTRUCTION, cash));
        inv.setItem(13, dropIcon(Items.PISTON, SupplyDropHandler.DropType.ENGINEERING, cash));
        inv.setItem(14, dropIcon(Items.SPYGLASS, SupplyDropHandler.DropType.TACTICAL, cash));
        inv.setItem(15, dropIcon(ModItems.CRATE.get(), SupplyDropHandler.DropType.NORMAL, cash));
        inv.setItem(16, dropIcon(Items.NETHER_STAR, SupplyDropHandler.DropType.SUPER, cash));

        inv.setItem(20, named(Items.ARROW, "\u00A7e\u00A7l\u25C0 Back to HQ", List.of(
                "\u00A77Return to the main Tactical HQ terminal."
        ), false));
        inv.setItem(22, named(Items.CLOCK, "\u00A7b\u00A7l\u23F1 Inbound Status", List.of(
                "\u00A77Display all active inbound drops in chat."
        ), SupplyDropHandler.getPendingCount() > 0));
        inv.setItem(24, named(Items.BOOK, "\u00A76\u00A7lChat Command List", List.of(
                "\u00A77Print clickable /supplydrop commands in chat."
        ), false));
    }

    private record DropOrder(SupplyDropHandler.DropType type, int price, int x, int z) {}

    private static String riskLabel(SupplyDropHandler.DropType type) {
        return type.isSporeAmbush()
                ? "\u00A7cAmbush  " + BallisticsConfig.SUPPLY_DROP_SUPER_MOB_COUNT.get() + "+ Spore"
                : "\u00A7aSafe landing  \u00A77No Spore ambush";
    }

    private static void showReview(ServerPlayer sp, SimpleContainer inv, DropOrder order) {
        int cost = order.price() * 9;
        int balance = CommTowerHandler.countCash(sp);
        ItemStack pane = new ItemStack(Items.BLACK_STAINED_GLASS_PANE);
        pane.set(DataComponents.HIDE_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, pane.copy());
        inv.setItem(13, named(order.type().isSporeAmbush() ? Items.TNT : ModItems.CRATE.get(),
                order.type().color + "\u00A7l" + order.type().displayName, List.of(
                        riskLabel(order.type()),
                        "\u00A77Landing  \u00A7fX " + order.x() + "   Z " + order.z(),
                        "\u00A77Cost  \u00A7f" + order.price() + " stacks \u00A77(" + cost + " RC)",
                        "\u00A77Wallet  \u00A7f" + balance + " RC"
                ), false));
        inv.setItem(21, named(Items.RED_CONCRETE, "\u00A7c\u00A7lBACK", List.of("\u00A77Return without spending RC"), false));
        inv.setItem(23, named(balance >= cost ? Items.LIME_CONCRETE : Items.BARRIER,
                balance >= cost ? "\u00A7a\u00A7lCONFIRM  \u00A7f" + cost + " RC" : "\u00A7cShort by " + (cost - balance) + " RC",
                List.of("\u00A7f" + order.type().displayName, riskLabel(order.type()),
                        "\u00A77X " + order.x() + "   Z " + order.z(),
                        balance >= cost ? "\u00A7eLeft: \u00A7fPay and launch" : "\u00A77Go back to choose another drop"), false));
    }

    private static ItemStack dropIcon(Item item, SupplyDropHandler.DropType type, int cash) {
        int stacks = type.getCostStacks();
        int remaining = cash - stacks * 9;
        List<String> lore = new ArrayList<>();
        lore.add("\u00A77Cost  \u00A7f" + stacks + " stacks \u00A77(" + stacks * 9 + " RC)");
        lore.add(remaining >= 0 ? "\u00A7a" + remaining + " RC left after purchase" : "\u00A7cNeed " + -remaining + " more RC");
        lore.add(riskLabel(type));
        lore.add("");
        String line = "";
        for (String word : type.getSummary().split(" ")) {
            if (line.length() + word.length() > 32) {
                lore.add("\u00A77" + line);
                line = "";
            }
            line = line.isEmpty() ? word : line + " " + word;
        }
        lore.add("\u00A77" + line);
        lore.add("");
        lore.add("\u00A7eLeft: \u00A7fReview drop here");
        lore.add("\u00A7bRight: \u00A7fChoose X Z in chat");
        return named(item, type.color + "\u00A7l" + type.displayName, lore, type.isSporeAmbush());
    }

    private static ItemStack named(Item item, String name, List<String> loreLines, boolean glint) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(style -> style.withItalic(false)));
        if (loreLines != null && !loreLines.isEmpty()) {
            List<Component> comps = new ArrayList<>(loreLines.size());
            for (String s : loreLines) {
                comps.add(Component.literal(s).withStyle(style -> style.withItalic(false)));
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
