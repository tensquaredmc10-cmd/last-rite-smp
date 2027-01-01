package com.tensquared.lastrite;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

public final class Txt {
    public static final int RED = 0xFF5555, GREEN = 0x55FF55, YELLOW = 0xFFFF55, GRAY = 0xAAAAAA, DARK = 0x777777, GOLD = 0xFFAA00, WHITE = 0xFFFFFF;

    private Txt() {}

    public static MutableComponent of(String s, int color) { return Component.literal(s).withStyle(Style.EMPTY.withColor(color).withItalic(false)); }

    public static MutableComponent name(MythicType t) { return of(t.display, t.color).withStyle(s -> s.withBold(true)); }

    public static MutableComponent tag() { return of("[Last Rite] ", 0xD8B45A); }

    public static void tell(ServerPlayer p, Component c) { p.sendSystemMessage(tag().append(c)); }

    public static void bar(ServerPlayer p, String s, int color) { p.displayClientMessage(of(s, color), true); }

    public static void broadcast(Component c) {
        if (LastRite.server() != null) LastRite.server().getPlayerList().broadcastSystemMessage(tag().append(c), false);
    }

    public static void admins(Component c) {
        LastRite.LOG.info(c.getString());
        if (LastRite.server() != null) for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers()) if (LastRite.admin(p)) tell(p, c);
    }

    public static String time(long seconds) { return String.format("%d:%02d", seconds / 60, seconds % 60); }

    public static String clock(double s) { return s >= 60 ? time((long) Math.ceil(s)) : s >= 10 ? (int) Math.ceil(s) + "s" : String.format("%.1fs", s); }
}
