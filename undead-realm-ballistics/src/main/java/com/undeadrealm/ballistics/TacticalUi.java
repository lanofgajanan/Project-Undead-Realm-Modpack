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
    private static final String RULE = "\u00A78" + "\u2500".repeat(20);

    public static MutableComponent header(String accentColor, String icon, String title, String badge) {
        String symbol = icon == null || icon.isBlank() || icon.codePointAt(0) > 0xFFFF ? "" : icon + " ";
        String status = badge == null || badge.isBlank() ? "" : " \u00A78/ \u00A7r" + badge;
        return Component.literal(accentColor + "\u00A7l" + symbol + title + status + "\n");
    }

    public static MutableComponent footer() {
        return Component.literal("\n" + RULE);
    }

    public static MutableComponent line(String text) {
        return rawLine(Component.literal(text));
    }

    public static MutableComponent rawLine(Component content) {
        return Component.literal("  ").append(content).append("\n");
    }

    public static MutableComponent divider() {
        return Component.literal(RULE + "\n");
    }

    public static MutableComponent runBtn(String label, ChatFormatting color, String command, String hoverText) {
        return button(label, color, command, hoverText, ClickEvent.Action.RUN_COMMAND);
    }

    public static MutableComponent suggestBtn(String label, ChatFormatting color, String command, String hoverText) {
        return button(label, color, command, hoverText, ClickEvent.Action.SUGGEST_COMMAND);
    }

    private static MutableComponent button(String label, ChatFormatting color, String command, String hoverText,
                                            ClickEvent.Action action) {
        boolean suggest = action == ClickEvent.Action.SUGGEST_COMMAND;
        // Some clients render supplementary emoji as empty squares.
        if (!label.isEmpty() && label.codePointAt(0) > 0xFFFF) {
            label = label.substring(2).stripLeading();
        }
        Component hint = Component.literal(hoverText + "\n\u00A77" + (suggest ? "Edit in chat  " : "Run  ")
                + "\u00A7f" + command);
        return Component.literal("[" + label + (suggest ? "..." : "") + "]")
                .withStyle(style -> style.withColor(color)
                        .withClickEvent(new ClickEvent(action, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hint)));
    }

    public static MutableComponent actionBar(MutableComponent... buttons) {
        MutableComponent row = Component.empty();
        int lineLength = 0;
        for (MutableComponent button : buttons) {
            if (button == null) continue;
            String text = button.getString();
            int length = text.codePointCount(0, text.length());
            if (lineLength > 0 && lineLength + 1 + length > 42) {
                row.append("\n");
                lineLength = 0;
            }
            String spacing = lineLength == 0 ? "  " : " ";
            row.append(spacing).append(button);
            lineLength += spacing.length() + length;
        }
        return row;
    }

    public static String progressBar(int current, int target, int width) {
        width = Math.max(0, width);
        int clamped = Math.max(0, Math.min(target, current));
        int pct = target > 0 ? (int) (clamped * 100L / target) : 100;
        int filled = target > 0 ? Math.max(0, Math.min(width, (int) (clamped * (long) width / target))) : width;
        String col = pct >= 100 ? "\u00A7b" : (pct >= 75 ? "\u00A7a" : (pct >= 25 ? "\u00A7e" : "\u00A7c"));
        return col + "\u258C".repeat(filled) + "\u00A78" + "\u258C".repeat(Math.max(0, width - filled))
                + " \u00A7f" + clamped + "/" + target + " \u00A77(" + pct + "%)";
    }

    public static String fuelBar(long remMs, long maxMs) {
        int width = 8;
        long clamped = Math.max(0L, Math.min(maxMs, remMs));
        int filled = maxMs > 0L ? (int) Math.max(0L, Math.min(width, (double) clamped / maxMs * width)) : 0;
        if (clamped > 0L && filled == 0) filled = 1;
        long hours = clamped / 3_600_000L;
        String col = clamped <= 0L ? "\u00A78" : (hours <= 6L ? "\u00A7c" : (hours <= 24L ? "\u00A7e" : "\u00A7a"));
        return col + "\u258C".repeat(filled) + "\u00A78" + "\u258C".repeat(Math.max(0, width - filled))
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
