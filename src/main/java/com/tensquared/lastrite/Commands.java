package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public final class Commands implements TabExecutor {
    private static final List<String> SUB = List.of("give", "reset", "release", "lock", "ritual", "testmode", "setkills", "info", "reload");
    private final LastRite plugin;

    public Commands(LastRite plugin) { this.plugin = plugin; }

    private static void ok(CommandSender s, String m) { s.sendMessage(Txt.tag().append(Txt.of(m, NamedTextColor.GREEN))); }

    private static boolean no(CommandSender s, String m) { s.sendMessage(Txt.tag().append(Txt.of(m, NamedTextColor.RED))); return true; }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (c.getName().equals("mythics")) { if (s instanceof Player p) new InfoMenus.Mythics(plugin, p).open(); return true; }
        if (c.getName().equals("keybinds")) { if (s instanceof Player p) new InfoMenus.Keys(plugin, p).open(); return true; }
        if (a.length == 0) return no(s, "Use: /lastrite " + String.join(" | ", SUB));
        switch (a[0].toLowerCase()) {
            case "give" -> {
                MythicType t = a.length > 1 ? MythicType.byId(a[1]) : null;
                Player p = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : s instanceof Player x ? x : null;
                if (t == null || p == null) return no(s, "Use: /lastrite give <weapon> <player>");
                MythicState m = plugin.store.state(t);
                if (m.status != MythicState.Status.NOT_FORGED) return no(s, t.display + " is " + m.status + ". Use /lastrite reset " + t.id + " first.");
                if (p.getInventory().firstEmpty() < 0) return no(s, p.getName() + " has no free slot");
                p.getInventory().addItem(plugin.guardian.create(t, null));
                plugin.guardian.scan(p);
                ok(s, "Gave " + t.display + " to " + p.getName());
            }
            case "reset" -> {
                MythicType t = a.length > 1 ? MythicType.byId(a[1]) : null;
                if (t == null) return no(s, "Use: /lastrite reset <weapon>");
                MythicState m = plugin.store.state(t);
                if (m.status == MythicState.Status.RITUAL) return no(s, "Stop the ritual first: /lastrite ritual stop");
                for (Player p : Bukkit.getOnlinePlayers()) if (t == MythicType.THUNDER) plugin.thunder.end(p);
                m.clear();
                plugin.store.save(false);
                plugin.guardian.scanAll();
                ok(s, t.display + " was reset. Any old copy stops working and it can be forged again.");
            }
            case "lock", "release" -> {
                MythicType t = a.length > 1 ? MythicType.byId(a[1]) : null;
                if (t == null) return no(s, "Use: /lastrite " + a[0] + " <weapon>");
                boolean lock = a[0].equalsIgnoreCase("lock");
                plugin.store.state(t).locked = lock;
                plugin.store.save(false);
                ok(s, t.display + (lock ? " is locked. It can't be forged and its abilities are off." : " is released."));
            }
            case "ritual" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("stop")) {
                    if (!plugin.ritual.stop()) return no(s, "No ritual is running");
                    ok(s, "Ritual stopped. The ingredients dropped at the table.");
                    return true;
                }
                if (a.length > 1 && a[1].equalsIgnoreCase("skip")) {
                    if (plugin.store.ritual == null) return no(s, "No ritual is running");
                    long left = a.length > 2 ? seconds(a[2]) * 20 : 200;
                    plugin.store.ritual.elapsed = Math.max(0, plugin.store.ritual.total - Math.max(20, left));
                    ok(s, "The ritual now ends in " + Math.max(20, left) / 20 + " seconds");
                    return true;
                }
                MythicType t = a.length > 2 && a[1].equalsIgnoreCase("start") ? MythicType.byId(a[2]) : null;
                if (t == null) return no(s, "Use: /lastrite ritual start <weapon> | stop | skip [seconds left]");
                if (!(s instanceof Player p)) return no(s, "Look at a crafting table in the game to start a ritual");
                Block b = p.getTargetBlockExact(6);
                if (b == null) return no(s, "Look at a crafting table");
                String why = plugin.ritual.start(t, b, p.getUniqueId(), p.getName(), List.<ItemStack>of());
                if (why != null) return no(s, why);
                ok(s, "Ritual started");
            }
            case "testmode" -> {
                plugin.store.testMode = a.length > 1 ? a[1].equalsIgnoreCase("on") : !plugin.store.testMode;
                plugin.store.save(false);
                ok(s, "Test mode is " + (plugin.store.testMode ? "ON: no cooldowns and every ability is unlocked" : "off"));
            }
            case "setkills" -> {
                MythicType t = a.length > 2 ? MythicType.byId(a[1]) : null;
                if (t == null) return no(s, "Use: /lastrite setkills <weapon> <number>");
                plugin.store.state(t).kills = (int) seconds(a[2]);
                plugin.store.save(false);
                ok(s, t.display + " now has " + plugin.store.state(t).kills + " kills");
            }
            case "info" -> {
                for (MythicState m : plugin.store.states.values())
                    s.sendMessage(Txt.name(m.type).append(Txt.gray("  " + m.status + (m.locked ? " (locked)" : "") + ", owner " + m.ownerName + ", " + m.kills + " kills, " + m.lastSeen
                            + (m.recovering ? ", NOT SEEN SINCE THE LAST CRASH" : ""))));
            }
            case "reload" -> { plugin.reloadAll(); ok(s, "Config reloaded"); }
            default -> { return no(s, "Use: /lastrite " + String.join(" | ", SUB)); }
        }
        return true;
    }

    private static long seconds(String s) { try { return Math.max(0, Long.parseLong(s)); } catch (NumberFormatException e) { return 0; } }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!c.getName().equals("lastrite")) return List.of();
        Stream<String> weapons = Arrays.stream(MythicType.values()).map(t -> t.id);
        String sub = a[0].toLowerCase();
        Stream<String> out = switch (a.length) {
            case 1 -> SUB.stream();
            case 2 -> switch (sub) {
                case "give", "reset", "release", "lock", "setkills" -> weapons;
                case "ritual" -> Stream.of("start", "stop", "skip");
                case "testmode" -> Stream.of("on", "off");
                default -> Stream.empty();
            };
            case 3 -> sub.equals("ritual") && a[1].equalsIgnoreCase("start") ? weapons : sub.equals("give") ? Bukkit.getOnlinePlayers().stream().map(Player::getName) : Stream.empty();
            default -> Stream.empty();
        };
        String typed = a[a.length - 1].toLowerCase();
        return new ArrayList<>(out.filter(x -> x.toLowerCase().startsWith(typed)).toList());
    }
}
