package com.tensquared.lastrite;

import org.bukkit.configuration.file.FileConfiguration;

public final class Cfg {
    private final LastRite plugin;
    private FileConfiguration c;

    public Cfg(LastRite plugin) { this.plugin = plugin; reload(); }

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        c = plugin.getConfig();
        c.options().copyDefaults(true);
    }

    public double d(String p) { return c.getDouble(p); }
    public int i(String p) { return c.getInt(p); }
    public boolean b(String p) { return c.getBoolean(p); }
    public String s(String p) { return c.getString(p, ""); }
    public java.util.List<String> list(String p) { return c.getStringList(p); }
    public int ticks(String p) { return (int) Math.round(c.getDouble(p) * 20); }
}
