package com.tensquared.lastrite;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;

public final class Txt {
    private Txt() {}

    public static Component of(String s, TextColor c) { return Component.text(s, c).decoration(TextDecoration.ITALIC, false); }

    public static Component gray(String s) { return of(s, NamedTextColor.GRAY); }

    public static Component name(MythicType t) { return of(t.display, t.color).decorate(TextDecoration.BOLD); }

    public static Component tag() { return of("[Last Rite] ", TextColor.color(0xD8B45A)); }

    public static void broadcast(Component c) { Bukkit.broadcast(tag().append(c)); }

    public static void admins(Component c) {
        Bukkit.getConsoleSender().sendMessage(tag().append(c));
        Bukkit.getOnlinePlayers().stream().filter(p -> p.hasPermission("lastrite.admin")).forEach(p -> p.sendMessage(tag().append(c)));
    }

    public static String time(long seconds) { return String.format("%d:%02d", seconds / 60, seconds % 60); }

    public static String pretty(String key) {
        StringBuilder b = new StringBuilder();
        for (String w : key.toLowerCase().split("[_ -]")) {
            if (w.isEmpty()) continue;
            if (!b.isEmpty()) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }
}
