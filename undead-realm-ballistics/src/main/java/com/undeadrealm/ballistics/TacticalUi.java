package com.undeadrealm.ballistics;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Shared server-side UI kit for Project Undead Realm:
 * - Dark-military framed chat cards with clickable RUN_COMMAND / SUGGEST_COMMAND buttons
 * - Color-coded progress & fuel bars
 * - Screen Title & Subtitle helpers (100% vanilla packets, zero client mods required)
 */
public final class TacticalUi {
    private static final String BORDER_FOOTER = "\n\u00A78\u2570\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500";

    public static MutableComponent header(String accentColor, String icon, String title, String badge) {
        String prefix = "\u00A78\u256D\u2500\u2500\u2500 " + accentColor + "\u00A7l";
        if (icon != null && !icon.isEmpty()) {
            prefix += icon + " ";
        }
        prefix += title;
        if (badge != null && !badge.isEmpty()) {
            prefix += " \u00A78\u2502 " + badge;
        }
        prefix += " \u00A78\u2500\u2500\u2500\n";
        return Component.literal(prefix);
    }

    public static MutableComponent footer() {
        return Component.literal(BORDER_FOOTER);
    }

    public static MutableComponent line(String text) {
        return Component.literal("\u00A78\u2502 " + text + "\n");
    }

    public static MutableComponent rawLine(Component content) {
        return Component.literal("\u00A78\u2502 ").append(content).append(Component.literal("\n"));
    }

    public static MutableComponent divider() {
        return Component.literal("\u00A78\u251C\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\n");
    }

    public static MutableComponent runBtn(String label, ChatFormatting color, String command, String hoverText) {
        return Component.literal("[" + label + "]")
                .withStyle(style -> style
                        .withColor(color)
                        .withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hoverText))));
    }

    public static MutableComponent suggestBtn(String label, ChatFormatting color, String command, String hoverText) {
        return Component.literal("[" + label + "]")
                .withStyle(style -> style
                        .withColor(color)
                        .withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hoverText))));
    }

    public static MutableComponent actionBar(MutableComponent... buttons) {
        MutableComponent row = Component.literal("\u00A78\u2502 ");
        boolean first = true;
        for (MutableComponent btn : buttons) {
            if (btn == null) continue;
            if (!first) row.append(Component.literal(" "));
            row.append(btn);
            first = false;
        }
        return row;
    }

    public static String progressBar(int current, int target, int width) {
        int clamped = Math.max(0, Math.min(target, current));
        int pct = target > 0 ? (clamped * 100) / target : 100;
        int filled = target > 0 ? Math.max(0, Math.min(width, (clamped * width) / target)) : width;
        String col = pct >= 100 ? "\u00A7b" : (pct >= 75 ? "\u00A7a" : (pct >= 25 ? "\u00A7e" : "\u00A7c"));
        return col + "\u2588".repeat(filled) + "\u00A78" + "\u2591".repeat(Math.max(0, width - filled))
                + " \u00A7f" + clamped + "/" + target + " \u00A77(" + pct + "%)";
    }

    public static String fuelBar(long remMs, long maxMs) {
        int width = 8;
        long clamped = Math.max(0L, Math.min(maxMs, remMs));
        int filled = maxMs > 0L ? (int) Math.max(0L, Math.min(width, (clamped * width) / maxMs)) : 0;
        if (clamped > 0L && filled == 0) filled = 1;
        long hours = clamped / 3_600_000L;
        String col = clamped <= 0L ? "\u00A78" : (hours <= 6L ? "\u00A7c" : (hours <= 24L ? "\u00A7e" : "\u00A7a"));
        return col + "\u2588".repeat(filled) + "\u00A78" + "\u2591".repeat(Math.max(0, width - filled))
                + " " + (clamped <= 0L ? "\u00A7c0h" : "\u00A7f" + CommTowerHandler.formatDurationShort(clamped));
    }

    public static String checkMark(int current, int target) {
        return current >= target ? "\u00A7a\u2714 " : "\u00A78\u25CB ";
    }

    public static void sendTitle(ServerPlayer sp, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (sp == null || sp.connection == null) return;
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
        sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title != null ? title : "")));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle != null ? subtitle : "")));
    }

    public static void broadcastTitle(MinecraftServer server, String title, String subtitle) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sendTitle(sp, title, subtitle, 10, 50, 15);
        }
    }

    private TacticalUi() {}
}
