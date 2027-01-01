package com.tensquared.lastrite;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Hud {
    private static final Map<UUID, Long> PAUSED = new HashMap<>();
    private final LastRite plugin;

    public Hud(LastRite plugin) { this.plugin = plugin; }

    /** Leaves a message on screen for a moment before cooldowns come back. */
    public static void say(Player p, Component c) {
        p.sendActionBar(c);
        PAUSED.put(p.getUniqueId(), System.currentTimeMillis() + 1200);
    }

    public static void forget(UUID id) { PAUSED.remove(id); }

    public void tick() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (PAUSED.getOrDefault(p.getUniqueId(), 0L) > now) continue;
            MythicType main = plugin.guardian.mainHand(p), off = plugin.guardian.offHand(p);
            if (main == null && off == null) {
                if (plugin.thunder.inFlight(p)) main = MythicType.THUNDER; else continue;
            }
            Component c = Component.empty();
            if (main != null) c = c.append(line(p, main, Keybinds.Hand.MAIN));
            if (main != null && off != null) c = c.append(Txt.of("  ||  ", NamedTextColor.WHITE));
            if (off != null) c = c.append(line(p, off, Keybinds.Hand.OFF));
            p.sendActionBar(c);
        }
    }

    private Component line(Player p, MythicType t, Keybinds.Hand hand) {
        Component c = Component.empty();
        boolean first = true;
        for (Ability a : t.abilities()) {
            if (!first) c = c.append(Txt.of(" | ", NamedTextColor.DARK_GRAY));
            first = false;
            Keybinds.Key k = plugin.keybinds.keyOf(p.getUniqueId(), hand, a);
            c = c.append(plugin.abilities.status(p, a, a.bindable() && k != Keybinds.Key.NONE ? k.label : null));
        }
        return c;
    }
}
