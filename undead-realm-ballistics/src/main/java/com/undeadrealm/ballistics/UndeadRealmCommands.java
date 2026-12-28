package com.undeadrealm.ballistics;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Commands for Undead Realm:
 *   Player commands (all players):
 *     /goal
 *     /goal donate
 *     /realmhall
 *   Admin commands (OP 2):
 *     /undeadrealm bloodmoon trigger|status|reset|finish
 *     /undeadrealm chapter get|set <1|2|3>
 *     /undeadrealm goal status|next|complete|add <amount>
 *     /undeadrealm radio broadcast
 */
public final class UndeadRealmCommands {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("EEE HH:mm z");

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();

        // Player command: /goal and /goal donate
        d.register(
                Commands.literal("goal")
                        .executes(ctx -> {
                            if(ctx.getSource().getPlayer()!=null && BallisticsConfig.COMPANIES.get()) {
                        ctx.getSource().getServer().getCommands().performPrefixedCommand(ctx.getSource(),"squad view 8"); return 1;
                    }
                    Component panel = CommunityGoalHandler.buildGoalPanel(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> panel, false);
                            return 1;
                        })
                        .then(Commands.literal("donate").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Community Goal] Only players can donate items."));
                                return 0;
                            }
                            return CommunityGoalHandler.donateHeldItem(sp);
                        }))
        );

        // Player command: /realmhall
        d.register(
                Commands.literal("realmhall")
                        .executes(ctx -> {
                            Component hall = buildHallOfFamePanel(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> hall, false);
                            return 1;
                        })
        );

        // Bio-Satellite commands: /bio-satellite, /bio-satelite, /satellite
        d.register(buildSatelliteCommand("bio-satellite"));
        d.register(buildSatelliteCommand("bio-satelite"));
        d.register(buildSatelliteCommand("satellite"));

        // Orbital Relay: /relay [donate] and /resupply
        d.register(
                Commands.literal("relay")
                        .executes(ctx -> {
                            CommunitySavedData data = CommunitySavedData.get(ctx.getSource().getServer().overworld());
                            if(ctx.getSource().getPlayer()!=null && BallisticsConfig.COMPANIES.get()) {
                        ctx.getSource().getServer().getCommands().performPrefixedCommand(ctx.getSource(),"squad view 6"); return 1;
                    }
                    Component panel = BioSatelliteHandler.buildRelayPanel(data, ctx.getSource().getPlayer());
                            ctx.getSource().sendSuccess(() -> panel, false);
                            return 1;
                        })
                        .then(Commands.literal("donate").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Orbital Relay] Only players can donate items."));
                                return 0;
                            }
                            return BioSatelliteHandler.donateRelay(sp);
                        }))
        );
        d.register(
                Commands.literal("resupply")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Resupply] Only players can claim a resupply drop."));
                                return 0;
                            }
                            return BioSatelliteHandler.claimDailyResupply(sp);
                        })
        );

        // Communication Towers: /tower setup|fuel|scan|list|mute|remove
        d.register(
                Commands.literal("tower")
                        .executes(ctx -> {
                            Component panel = CommTowerHandler.buildTowerListPanel(ctx.getSource().getServer(), ctx.getSource().getPlayer());
                            ctx.getSource().sendSuccess(() -> panel, false);
                            return 1;
                        })
                        .then(Commands.literal("list").executes(ctx -> {
                            Component panel = CommTowerHandler.buildTowerListPanel(ctx.getSource().getServer(), ctx.getSource().getPlayer());
                            ctx.getSource().sendSuccess(() -> panel, false);
                            return 1;
                        }))
                        .then(Commands.literal("setup")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayer();
                                            if (sp == null) return 0;
                                            return CommTowerHandler.setupTower(sp, StringArgumentType.getString(ctx, "name"));
                                        })))
                        .then(Commands.literal("fuel")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayer();
                                    if (sp == null) return 0;
                                    return CommTowerHandler.refuelTower(sp, null);
                                })
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayer();
                                            if (sp == null) return 0;
                                            return CommTowerHandler.refuelTower(sp, StringArgumentType.getString(ctx, "name"));
                                        })))
                        .then(Commands.literal("scan")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayer();
                                    if (sp == null) return 0;
                                    return CommTowerHandler.scanTower(sp, null);
                                })
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayer();
                                            if (sp == null) return 0;
                                            return CommTowerHandler.scanTower(sp, StringArgumentType.getString(ctx, "name"));
                                        })))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayer();
                                            if (sp == null) return 0;
                                            return CommTowerHandler.removeTower(sp, StringArgumentType.getString(ctx, "name"));
                                        })))
                        .then(Commands.literal("mute").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) return 0;
                            return CommTowerHandler.toggleMute(sp);
                        }))
        );

        // Tactical squad tools & personal progression
        d.register(Commands.literal("sos").executes(ctx -> {
            ServerPlayer sp = ctx.getSource().getPlayer();
            if (sp == null) return 0;
            return SquadSystemsHandler.sendSos(sp);
        }));
        d.register(Commands.literal("ping")
                .executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayer();
                    if (sp == null) return 0;
                    return SquadSystemsHandler.sendPing(sp, "Rally Point");
                })
                .then(Commands.argument("label", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) return 0;
                            return SquadSystemsHandler.sendPing(sp, StringArgumentType.getString(ctx, "label"));
                        })));
        d.register(Commands.literal("lastdeath").executes(ctx -> {
            ServerPlayer sp = ctx.getSource().getPlayer();
            if (sp == null) return 0;
            return SquadSystemsHandler.showLastDeath(sp);
        }));
        d.register(Commands.literal("contract").executes(ctx -> {
            ServerPlayer sp = ctx.getSource().getPlayer();
            if (sp == null) return 0;
            if(!BallisticsConfig.COMPANIES.get()) return SquadSystemsHandler.showOrAssignContract(sp);
            sp.server.getCommands().performPrefixedCommand(ctx.getSource(),"squad view 9");return 1;
        }).then(Commands.literal("accept").then(Commands.argument("choice",IntegerArgumentType.integer(1,3))
            .executes(ctx->SquadSystemsHandler.contract(ctx.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(ctx,"choice")))))
            .then(Commands.literal("submit").executes(ctx->SquadSystemsHandler.contract(ctx.getSource().getPlayerOrException(),4))));
        d.register(Commands.literal("stats").executes(ctx -> {
            ServerPlayer sp = ctx.getSource().getPlayer();
            if (sp == null) return 0;
            Component s = SquadSystemsHandler.buildStatsPanel(sp);
            ctx.getSource().sendSuccess(() -> s, false);
            return 1;
        }));
        d.register(Commands.literal("sitrep").executes(ctx -> {
            Component s = SquadSystemsHandler.buildSitrepPanel(ctx.getSource().getServer(), ctx.getSource().getPlayer());
            ctx.getSource().sendSuccess(() -> s, false);
            return 1;
        }));

        // Interactive 27-slot Tactical HQ Chest GUI: /hq, /terminal, /menu
        d.register(buildHqCommand("hq"));
        d.register(buildHqCommand("terminal"));
        d.register(buildHqCommand("menu"));

        // Coordinate-selectable Supply Drops: /supplydrop and /drop
        d.register(buildSupplyDropCommand("supplydrop"));
        d.register(buildSupplyDropCommand("drop"));

        // ADS-free gun buyback commands: /sellgun [confirm|appraise] and /appraise
        d.register(
                Commands.literal("sellgun")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Supply Radio] Only players can sell guns."));
                                return 0;
                            }
                            return SupplyRadioBlock.handleSellGunCommand(sp, false, false);
                        })
                        .then(Commands.literal("confirm").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Supply Radio] Only players can sell guns."));
                                return 0;
                            }
                            return SupplyRadioBlock.handleSellGunCommand(sp, true, false);
                        }))
                        .then(Commands.literal("appraise").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Supply Radio] Only players can appraise guns."));
                                return 0;
                            }
                            return SupplyRadioBlock.handleSellGunCommand(sp, false, true);
                        }))
        );
        d.register(
                Commands.literal("appraise")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("[Supply Radio] Only players can appraise guns."));
                                return 0;
                            }
                            return SupplyRadioBlock.handleSellGunCommand(sp, false, true);
                        })
        );

        // Admin command tree: /undeadrealm ...
        d.register(
                Commands.literal("undeadrealm")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("bloodmoon")
                                .then(Commands.literal("trigger").executes(ctx -> {
                                    int night = BloodMoonHandler.triggerManual(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7a[Undead Realm] Triggered Blood Moon Night " + night + "."),
                                            true
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("finish").executes(ctx -> {
                                    boolean ok = BloodMoonHandler.finishActiveSiege(ctx.getSource().getServer());
                                    if (!ok) {
                                        ctx.getSource().sendFailure(Component.literal("[Blood Moon] No active siege to finish."));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7a[Undead Realm] Concluded active Blood Moon siege and paid out rewards."),
                                            true
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("status").executes(ctx -> {
                                    ServerLevel overworld = ctx.getSource().getServer().overworld();
                                    BloodMoonSavedData data = BloodMoonSavedData.get(overworld);
                                    ZonedDateTime now = BloodMoonHandler.getLocalNow();
                                    boolean active = BloodMoonHandler.isInWindow(now);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal(
                                                    "\u00A7e[Blood Moon Status] \u00A7fLocal: " + now.format(FMT)
                                                            + " | Window active: " + (active ? "\u00A7aYES" : "\u00A7cNO")
                                                            + "\u00A7f | Raid night: " + data.getRaidNight()
                                                            + " | Last day: " + data.getLastRaidDay()
                                            ),
                                            false
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("reset").executes(ctx -> {
                                    ServerLevel overworld = ctx.getSource().getServer().overworld();
                                    BloodMoonSavedData.get(overworld).reset();
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7a[Undead Realm] Blood Moon counter reset."),
                                            true
                                    );
                                    return 1;
                                }))
                        )
                        .then(Commands.literal("chapter")
                                .then(Commands.literal("get").executes(ctx -> {
                                    CommunitySavedData data = CommunitySavedData.get(ctx.getSource().getServer().overworld());
                                    int ch = data.getChapter();
                                    String label = chapterName(ch);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7b[Server Chapter] \u00A7fChapter " + ch + ": " + label),
                                            false
                                    );
                                    return ch;
                                }))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("chapter", IntegerArgumentType.integer(1, 3))
                                                .executes(ctx -> {
                                                    int ch = IntegerArgumentType.getInteger(ctx, "chapter");
                                                    MinecraftServer server = ctx.getSource().getServer();
                                                    CommunitySavedData.get(server.overworld()).setChapter(ch);
                                                    String label = chapterName(ch);
                                                    server.getPlayerList().broadcastSystemMessage(
                                                            Component.literal("\u00A7b\u00A7l\u2726 [CHAPTER " + ch + ": " + label.toUpperCase()
                                                                    + "] \u00A77Supply Radio tiers updated."),
                                                            false
                                                    );
                                                    return 1;
                                                })
                                        )
                                )
                        )
                        .then(Commands.literal("goal")
                                .then(Commands.literal("status").executes(ctx -> {
                                    String status = CommunityGoalHandler.formatGoalStatus(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal(status), false);
                                    return 1;
                                }))
                                .then(Commands.literal("next").executes(ctx -> {
                                    MinecraftServer server = ctx.getSource().getServer();
                                    CommunityGoalHandler.adminNextGoal(server);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7a[Community Goal] Skipped to next goal.\n"
                                                    + CommunityGoalHandler.formatGoalStatus(server)),
                                            true
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("complete").executes(ctx -> {
                                    MinecraftServer server = ctx.getSource().getServer();
                                    CommunitySavedData data = CommunitySavedData.get(server.overworld());
                                    CommunityGoalHandler.completeCurrentGoal(server, data);
                                    return 1;
                                }))
                                .then(Commands.literal("add")
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 10000))
                                                .executes(ctx -> {
                                                    int amt = IntegerArgumentType.getInteger(ctx, "amount");
                                                    MinecraftServer server = ctx.getSource().getServer();
                                                    CommunityGoalHandler.adminAddProgress(server, amt);
                                                    ctx.getSource().sendSuccess(
                                                            () -> Component.literal("\u00A7a[Community Goal] Added +" + amt + " progress."),
                                                            true
                                                    );
                                                    return 1;
                                                })
                                        )
                                )
                        )
                        .then(Commands.literal("radio")
                                .then(Commands.literal("broadcast").executes(ctx -> {
                                    RadioBroadcastHandler.broadcastNow(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7a[Radio] Sent atmospheric broadcast."),
                                            false
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("reload").executes(ctx -> {
                                    String msg = RadioTradesConfig.reloadNow();
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7a[Supply Radio] " + msg),
                                            true
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("reset-trades").executes(ctx -> {
                                    String msg = RadioTradesConfig.resetToDefaults();
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("\u00A7e[Supply Radio] " + msg),
                                            true
                                    );
                                    return 1;
                                }))
                        )
                        .then(Commands.literal("reset").executes(ctx -> {
                            MinecraftServer server = ctx.getSource().getServer();
                            CommunitySavedData.get(server.overworld()).resetProgression();
                            ctx.getSource().sendSuccess(
                                    () -> Component.literal("\u00A7a[Undead Realm] Reset Chapter -> 1, Goals Completed -> 0, goal progress & Hall of Fame cleared."),
                                    true
                            );
                            return 1;
                        }))
                        .then(Commands.literal("satellite")
                                .then(Commands.literal("status").executes(ctx -> {
                                    CommunitySavedData data = CommunitySavedData.get(ctx.getSource().getServer().overworld());
                                    ctx.getSource().sendSuccess(() -> Component.literal(BioSatelliteHandler.formatSatelliteStatus(data)), false);
                                    return 1;
                                }))
                                .then(Commands.literal("unlock").executes(ctx -> {
                                    CommunitySavedData.get(ctx.getSource().getServer().overworld()).unlockSatellite();
                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[Bio-Satellite] Unlocked (admin override)."), true);
                                    return 1;
                                }))
                                .then(Commands.literal("reset").executes(ctx -> {
                                    CommunitySavedData.get(ctx.getSource().getServer().overworld()).resetSatellite();
                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7e[Bio-Satellite] Reset to 0% / locked."), true);
                                    return 1;
                                }))
                                .then(Commands.literal("scan").executes(ctx -> {
                                    BioSatelliteHandler.SweepReport rep = BioSatelliteHandler.runSweep(ctx.getSource().getServer(), false);
                                    ctx.getSource().sendSuccess(() -> Component.literal(BioSatelliteHandler.formatFullReport(rep)), false);
                                    return 1;
                                }))
                        )
                        .then(Commands.literal("relay")
                                .then(Commands.literal("status").executes(ctx -> {
                                    CommunitySavedData data = CommunitySavedData.get(ctx.getSource().getServer().overworld());
                                    ctx.getSource().sendSuccess(() -> Component.literal(BioSatelliteHandler.formatRelayStatus(data)), false);
                                    return 1;
                                }))
                                .then(Commands.literal("unlock").executes(ctx -> {
                                    CommunitySavedData.get(ctx.getSource().getServer().overworld()).unlockRelay();
                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[Orbital Relay] Unlocked (admin override)."), true);
                                    return 1;
                                }))
                                .then(Commands.literal("reset").executes(ctx -> {
                                    CommunitySavedData.get(ctx.getSource().getServer().overworld()).resetRelay();
                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7e[Orbital Relay] Reset to 0% / locked."), true);
                                    return 1;
                                }))
                        )
                        .then(Commands.literal("tower")
                                .then(Commands.literal("list").executes(ctx -> {
                                    String list = CommTowerHandler.listTowers(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal(list), false);
                                    return 1;
                                }))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    String name = StringArgumentType.getString(ctx, "name");
                                                    boolean ok = CommTowerHandler.adminRemoveTower(ctx.getSource().getServer(), name);
                                                    if (!ok) {
                                                        ctx.getSource().sendFailure(Component.literal("[Tower] No tower named '" + name + "'."));
                                                        return 0;
                                                    }
                                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[Tower] Removed '" + name + "'."), true);
                                                    return 1;
                                                })))
                                .then(Commands.literal("refuel")
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    String name = StringArgumentType.getString(ctx, "name");
                                                    boolean ok = CommTowerHandler.adminRefuelTower(ctx.getSource().getServer(), name);
                                                    if (!ok) {
                                                        ctx.getSource().sendFailure(Component.literal("[Tower] No tower named '" + name + "'."));
                                                        return 0;
                                                    }
                                                    ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[Tower] Refueled '" + name + "' to max capacity."), true);
                                                    return 1;
                                                })))
                        )
                        .then(Commands.literal("handbook").executes(ctx -> {
                            ItemStack book = HandbookBuilder.createPopulatedHandbook();
                            String summary = HandbookBuilder.getDiagnosticSummary(book);
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp != null) {
                                if (!sp.getInventory().add(book)) {
                                    sp.drop(book, false);
                                }
                                sp.inventoryMenu.broadcastChanges();
                                ctx.getSource().sendSuccess(() -> Component.literal("\u00A7a[Handbook] Given populated Ballistics Manual. " + summary), false);
                            } else {
                                ctx.getSource().sendSuccess(() -> Component.literal("[Handbook] " + summary), false);
                            }
                            return 1;
                        }))
                        .then(buildAdminSupplyDropBranch())
        );
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildAdminSupplyDropBranch() {
        LiteralArgumentBuilder<CommandSourceStack> b = Commands.literal("supplydrop")
                .then(Commands.literal("status").executes(ctx -> {
                    String msg = SupplyDropHandler.formatStatus(ctx.getSource().getPlayer());
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                }));
        for (SupplyDropHandler.DropType type : SupplyDropHandler.DropType.values()) {
            addAdminDropLiteral(b, type.id, type);
        }
        return b;
    }

    private static void addAdminDropLiteral(LiteralArgumentBuilder<CommandSourceStack> parent,
                                            String name, SupplyDropHandler.DropType type) {
        parent.then(Commands.literal(name)
                .then(Commands.argument("x", IntegerArgumentType.integer(-29999900, 29999900))
                        .then(Commands.argument("z", IntegerArgumentType.integer(-29999900, 29999900))
                                .executes(ctx -> SupplyDropHandler.adminSpawnDrop(
                                        ctx.getSource().getServer(),
                                        ctx.getSource().getPlayer(),
                                        type,
                                        IntegerArgumentType.getInteger(ctx, "x"),
                                        IntegerArgumentType.getInteger(ctx, "z")
                                )))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildSupplyDropCommand(String literal) {
        LiteralArgumentBuilder<CommandSourceStack> b = Commands.literal(literal)
                .executes(ctx -> {
                    Component help = SupplyDropHandler.buildHelpPanel(ctx.getSource().getPlayer());
                    ctx.getSource().sendSuccess(() -> help, false);
                    return 1;
                })
                .then(Commands.literal("status").executes(ctx -> {
                    Component msg = SupplyDropHandler.buildStatusPanel(ctx.getSource().getPlayer());
                    ctx.getSource().sendSuccess(() -> msg, false);
                    return 1;
                }))
                .then(Commands.literal("gui").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayer();
                    if (sp == null) {
                        ctx.getSource().sendFailure(Component.literal("[Supply Drop] Only players can open the Orbital Drop Launcher GUI."));
                        return 0;
                    }
                    CommandTerminalGui.openSupplyDropLauncher(sp);
                    return 1;
                }));

        addPlayerDropLiteral(b, "ammo", SupplyDropHandler.DropType.AMMO);
        addPlayerDropLiteral(b, "medic", SupplyDropHandler.DropType.MEDIC);
        addPlayerDropLiteral(b, "construction", SupplyDropHandler.DropType.CONSTRUCTION);
        addPlayerDropLiteral(b, "build", SupplyDropHandler.DropType.CONSTRUCTION);
        addPlayerDropLiteral(b, "engineering", SupplyDropHandler.DropType.ENGINEERING);
        addPlayerDropLiteral(b, "eng", SupplyDropHandler.DropType.ENGINEERING);
        addPlayerDropLiteral(b, "tactical", SupplyDropHandler.DropType.TACTICAL);
        addPlayerDropLiteral(b, "gear", SupplyDropHandler.DropType.TACTICAL);
        addPlayerDropLiteral(b, "normal", SupplyDropHandler.DropType.NORMAL);
        addPlayerDropLiteral(b, "super", SupplyDropHandler.DropType.SUPER);
        return b;
    }

    private static void addPlayerDropLiteral(LiteralArgumentBuilder<CommandSourceStack> parent,
                                             String alias, SupplyDropHandler.DropType type) {
        parent.then(Commands.literal(alias)
                .executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayer();
                    if (sp == null) {
                        ctx.getSource().sendFailure(Component.literal(
                                "[Supply Drop] Only players can call paid drops; use /undeadrealm supplydrop " + type.id + " <x> <z>."));
                        return 0;
                    }
                    return SupplyDropHandler.requestDrop(sp, type, sp.getBlockX(), sp.getBlockZ());
                })
                .then(Commands.argument("x", IntegerArgumentType.integer(-29999900, 29999900))
                        .then(Commands.argument("z", IntegerArgumentType.integer(-29999900, 29999900))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayer();
                                    if (sp == null) {
                                        ctx.getSource().sendFailure(Component.literal(
                                                "[Supply Drop] Only players can call paid drops; use /undeadrealm supplydrop " + type.id + " <x> <z>."));
                                        return 0;
                                    }
                                    return SupplyDropHandler.requestDrop(
                                            sp,
                                            type,
                                            IntegerArgumentType.getInteger(ctx, "x"),
                                            IntegerArgumentType.getInteger(ctx, "z")
                                    );
                                }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildHqCommand(String literal) {
        return Commands.literal(literal).executes(ctx -> {
            ServerPlayer sp = ctx.getSource().getPlayer();
            if (sp == null) {
                ctx.getSource().sendFailure(Component.literal("[HQ] Only players can open the Tactical HQ GUI."));
                return 0;
            }
            CommandTerminalGui.openFor(sp);
            return 1;
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildSatelliteCommand(String literal) {
        return Commands.literal(literal)
                .executes(ctx -> {
                    if(ctx.getSource().getPlayer()!=null && BallisticsConfig.COMPANIES.get()) {
                        ctx.getSource().getServer().getCommands().performPrefixedCommand(ctx.getSource(),"squad view 7"); return 1;
                    }
                    Component panel = BioSatelliteHandler.buildSatellitePanel(ctx.getSource().getServer(), ctx.getSource().getPlayer());
                    ctx.getSource().sendSuccess(() -> panel, false);
                    return 1;
                })
                .then(Commands.literal("donate").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayer();
                    if (sp == null) {
                        ctx.getSource().sendFailure(Component.literal("[Bio-Satellite] Only players can donate items."));
                        return 0;
                    }
                    return BioSatelliteHandler.donateSatellite(sp);
                }));
    }

    private static String chapterName(int ch) {
        return switch (ch) {
            case 1 -> "Outbreak";
            case 2 -> "Escalation";
            default -> "Total War";
        };
    }

    static Component buildHallOfFamePanel(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        MutableComponent m = TacticalUi.header("\u00A76", "\u2605", "HALL OF FAME",
                "\u00A7bCh." + data.getChapter() + " \u00A78\u2022 \u00A7f" + data.getGoalsCompleted() + " goals");

        Map<String, String> firsts = data.getFirstCalamityKills();
        m.append(TacticalUi.line("\u00A7c\u00A7lCalamity First Kills"));
        if (firsts.isEmpty()) {
            m.append(TacticalUi.line("\u00A78  (None claimed yet \u2014 be the first!)"));
        } else {
            for (String entry : firsts.values()) {
                m.append(TacticalUi.line("  \u00A77\u2022 \u00A7e" + entry));
            }
        }

        List<Map.Entry<String, Integer>> bmTop = data.getBloodMoonsSurvived().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(5)
                .toList();
        m.append(TacticalUi.line("\u00A74\u00A7lBlood Moon Survivors"));
        if (bmTop.isEmpty()) {
            m.append(TacticalUi.line("\u00A78  (No qualifying payouts yet)"));
        } else {
            for (var e : bmTop) {
                m.append(TacticalUi.line("  \u00A77\u2022 \u00A7f" + e.getKey() + " \u00A78\u2014 \u00A7e" + e.getValue() + " siege(s)"));
            }
        }

        List<Map.Entry<String, Integer>> goalTop = data.getTotalGoalContributions().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(5)
                .toList();
        m.append(TacticalUi.line("\u00A7a\u00A7lTop Community Contributors"));
        if (goalTop.isEmpty()) {
            m.append(TacticalUi.line("\u00A78  (No contributions yet)"));
        } else {
            for (var e : goalTop) {
                m.append(TacticalUi.line("  \u00A77\u2022 \u00A7f" + e.getKey() + " \u00A78\u2014 \u00A7a" + e.getValue() + " pts"));
            }
        }

        m.append(TacticalUi.actionBar(
                TacticalUi.runBtn("\uD83C\uDFAF Goal", ChatFormatting.YELLOW, "/goal", "View active Community Goal"),
                TacticalUi.runBtn("\uD83D\uDCCA Stats", ChatFormatting.GOLD, "/stats", "View your Service Record"),
                TacticalUi.runBtn("\uD83D\uDDA5 HQ GUI", ChatFormatting.AQUA, "/hq", "Open Tactical HQ GUI")
        ));
        m.append(TacticalUi.footer());
        return m;
    }

    private static String formatHallOfFame(MinecraftServer server) {
        CommunitySavedData data = CommunitySavedData.get(server.overworld());
        StringBuilder sb = new StringBuilder();
        sb.append("\u00A76\u00A7l\u2605 [UNDEAD REALM HALL OF FAME]\u00A7r\n");
        sb.append("\u00A7b  Server Chapter: \u00A7f").append(data.getChapter()).append(" (").append(chapterName(data.getChapter())).append(")")
                .append(" \u00A78| \u00A77Goals Completed: \u00A7f").append(data.getGoalsCompleted()).append("\n");

        Map<String, String> firsts = data.getFirstCalamityKills();
        sb.append("\u00A7c  Calamity First Kills:\n");
        if (firsts.isEmpty()) {
            sb.append("\u00A78    (None claimed yet \u2014 be the first!)\n");
        } else {
            for (String entry : firsts.values()) {
                sb.append("\u00A77    \u2022 \u00A7e").append(entry).append("\n");
            }
        }

        List<Map.Entry<String, Integer>> bmTop = data.getBloodMoonsSurvived().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(5)
                .toList();
        sb.append("\u00A74  Blood Moon Survivors:\n");
        if (bmTop.isEmpty()) {
            sb.append("\u00A78    (No qualifying Blood Moon payouts yet)\n");
        } else {
            for (var e : bmTop) {
                sb.append("\u00A77    \u2022 \u00A7f").append(e.getKey()).append(" \u00A78\u2014 \u00A7e").append(e.getValue()).append(" siege(s)\n");
            }
        }

        List<Map.Entry<String, Integer>> goalTop = data.getTotalGoalContributions().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(5)
                .toList();
        sb.append("\u00A7a  Top Community Contributors:\n");
        if (goalTop.isEmpty()) {
            sb.append("\u00A78    (No contributions yet)");
        } else {
            for (int i = 0; i < goalTop.size(); i++) {
                var e = goalTop.get(i);
                if (i > 0) sb.append("\n");
                sb.append("\u00A77    \u2022 \u00A7f").append(e.getKey()).append(" \u00A78\u2014 \u00A7a").append(e.getValue()).append(" pts");
            }
        }
        return sb.toString();
    }
}
