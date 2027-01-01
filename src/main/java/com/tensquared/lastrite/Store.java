package com.tensquared.lastrite;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Everything that must survive a restart or crash. Written to a temp file first, then swapped in. */
public final class Store {
    private final LastRite plugin;
    private final Path file;
    public final Map<MythicType, MythicState> states = new EnumMap<>(MythicType.class);
    /** player -> weapon -> deposited ritual items */
    public final Map<UUID, Map<MythicType, List<ItemStack>>> deposits = new HashMap<>();
    /** player -> "weapon/hand/ability" -> key name */
    public final Map<UUID, Map<String, String>> binds = new HashMap<>();
    public RitualData ritual;
    public boolean testMode;
    public boolean crashed;
    private boolean dirty;

    public static final class RitualData {
        public MythicType type;
        public UUID starter;
        public String starterName;
        public String world;
        public int x, y, z;
        public long elapsed;
        public long total;
        public int leaks;
        public List<ItemStack> items = new ArrayList<>();
    }

    public Store(LastRite plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("data.yml");
        for (MythicType t : MythicType.values()) states.put(t, new MythicState(t));
    }

    public MythicState state(MythicType t) { return states.get(t); }

    public void touch() { dirty = true; }

    public void flushIfDirty() { if (dirty) save(false); }

    public void load() {
        plugin.getDataFolder().mkdirs();
        if (!Files.exists(file)) { save(false); return; }
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(file.toFile());
        } catch (Exception e) {
            File bad = new File(plugin.getDataFolder(), "data-broken-" + System.currentTimeMillis() + ".yml");
            try { Files.copy(file, bad.toPath()); } catch (IOException ignored) { }
            throw new IllegalStateException("data.yml cannot be read, so the plugin will not start and risk duplicates. A copy is in " + bad.getName(), e);
        }
        crashed = !y.getBoolean("clean-shutdown", false);
        testMode = y.getBoolean("test-mode");
        for (MythicType t : MythicType.values()) {
            ConfigurationSection s = y.getConfigurationSection("weapons." + t.id);
            if (s == null) continue;
            MythicState m = states.get(t);
            m.status = MythicState.Status.valueOf(s.getString("status", "NOT_FORGED"));
            m.locked = s.getBoolean("locked");
            m.id = uuid(s.getString("id"));
            m.stamp = s.getInt("stamp");
            m.recovering = m.alive() && (crashed || s.getBoolean("recovering"));
            m.owner = uuid(s.getString("owner"));
            m.ownerName = s.getString("owner-name");
            m.holder = uuid(s.getString("holder"));
            m.kills = s.getInt("kills");
            m.lastSeen = s.getString("last-seen", "never");
            ConfigurationSection v = s.getConfigurationSection("victims");
            if (v != null) for (String k : v.getKeys(false)) m.victims.put(UUID.fromString(k), v.getLong(k));
            ConfigurationSection c = s.getConfigurationSection("ready-at");
            if (c != null) for (Ability a : t.abilities()) if (c.contains(a.id)) m.readyAt.put(a, c.getLong(a.id));
        }
        ConfigurationSection d = y.getConfigurationSection("deposits");
        if (d != null) for (String p : d.getKeys(false)) {
            ConfigurationSection ps = d.getConfigurationSection(p);
            if (ps == null) continue;
            for (String w : ps.getKeys(false)) {
                MythicType t = MythicType.byId(w);
                if (t != null) deposits.computeIfAbsent(UUID.fromString(p), u -> new EnumMap<>(MythicType.class)).put(t, items(ps.getString(w)));
            }
        }
        ConfigurationSection b = y.getConfigurationSection("binds");
        if (b != null) for (String p : b.getKeys(false)) {
            ConfigurationSection ps = b.getConfigurationSection(p);
            if (ps == null) continue;
            Map<String, String> m = new HashMap<>();
            for (String k : ps.getKeys(false)) m.put(k, ps.getString(k));
            binds.put(UUID.fromString(p), m);
        }
        ConfigurationSection r = y.getConfigurationSection("ritual");
        if (r != null) {
            RitualData q = new RitualData();
            q.type = MythicType.byId(r.getString("type"));
            q.starter = uuid(r.getString("starter"));
            q.starterName = r.getString("starter-name", "?");
            q.world = r.getString("world");
            q.x = r.getInt("x"); q.y = r.getInt("y"); q.z = r.getInt("z");
            q.elapsed = r.getLong("elapsed");
            q.total = r.getLong("total");
            q.leaks = r.getInt("leaks");
            q.items = items(r.getString("items"));
            if (q.type != null) ritual = q;
        }
        for (MythicState m : states.values())
            if (m.status == MythicState.Status.RITUAL && (ritual == null || ritual.type != m.type)) m.status = MythicState.Status.NOT_FORGED;
        save(false);
    }

    /** clean = true only from onDisable, so a missing flag on the next start means the server crashed. */
    public void save(boolean clean) {
        dirty = false;
        YamlConfiguration y = new YamlConfiguration();
        y.set("clean-shutdown", clean);
        y.set("test-mode", testMode);
        for (MythicState m : states.values()) {
            ConfigurationSection s = y.createSection("weapons." + m.type.id);
            s.set("status", m.status.name());
            s.set("locked", m.locked);
            s.set("id", str(m.id));
            s.set("stamp", m.stamp);
            s.set("recovering", m.recovering);
            s.set("owner", str(m.owner));
            s.set("owner-name", m.ownerName);
            s.set("holder", str(m.holder));
            s.set("kills", m.kills);
            s.set("last-seen", m.lastSeen);
            m.victims.forEach((k, v) -> s.set("victims." + k, v));
            m.readyAt.forEach((k, v) -> s.set("ready-at." + k.id, v));
        }
        deposits.forEach((p, m) -> m.forEach((t, l) -> { if (!l.isEmpty()) y.set("deposits." + p + "." + t.id, bytes(l)); }));
        binds.forEach((p, m) -> m.forEach((k, v) -> y.set("binds." + p + "." + k, v)));
        if (ritual != null) {
            ConfigurationSection r = y.createSection("ritual");
            r.set("type", ritual.type.id);
            r.set("starter", str(ritual.starter));
            r.set("starter-name", ritual.starterName);
            r.set("world", ritual.world);
            r.set("x", ritual.x); r.set("y", ritual.y); r.set("z", ritual.z);
            r.set("elapsed", ritual.elapsed);
            r.set("total", ritual.total);
            r.set("leaks", ritual.leaks);
            r.set("items", bytes(ritual.items));
        }
        try {
            Path tmp = file.resolveSibling("data.yml.tmp");
            Files.write(tmp, y.saveToString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            dirty = true;
            plugin.getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }

    private static UUID uuid(String s) { return s == null || s.isEmpty() ? null : UUID.fromString(s); }

    private static String str(UUID u) { return u == null ? null : u.toString(); }

    private static String bytes(List<ItemStack> l) { return Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(l)); }

    private static List<ItemStack> items(String s) {
        List<ItemStack> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (ItemStack i : ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(s))) if (i != null && !i.isEmpty()) out.add(i);
        return out;
    }
}
