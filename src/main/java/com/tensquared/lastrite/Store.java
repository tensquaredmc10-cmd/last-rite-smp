package com.tensquared.lastrite;

import net.minecraft.nbt.*;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Everything that must survive a restart or crash, one file per world. Written to a temp file first, then swapped in. */
public final class Store {
    private final MinecraftServer server;
    private final Path file;
    public final Map<MythicType, MythicState> states = new EnumMap<>(MythicType.class);
    public final Map<UUID, Map<MythicType, List<ItemStack>>> deposits = new HashMap<>();
    public RitualData ritual;
    public boolean testMode;
    public boolean crashed;
    private boolean dirty;

    public static final class RitualData {
        public MythicType type;
        public String starterName = "?";
        public String world = "";
        public int x, y, z;
        public long elapsed, total;
        public int leaks;
        public List<ItemStack> items = new ArrayList<>();
    }

    public Store(MinecraftServer server) { this(server, server.getWorldPath(LevelResource.ROOT).resolve("lastrite.dat")); }

    public Store(MinecraftServer server, Path file) {
        this.server = server;
        this.file = file;
        for (MythicType t : MythicType.values()) states.put(t, new MythicState(t));
    }

    public MythicState state(MythicType t) { return states.get(t); }

    public void touch() { dirty = true; }

    public void flushIfDirty() { if (dirty) save(false); }

    private ListTag items(List<ItemStack> l) {
        ListTag out = new ListTag();
        RegistryOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (ItemStack s : l) if (!s.isEmpty()) out.add(ItemStack.CODEC.encodeStart(ops, s).getOrThrow());
        return out;
    }

    private List<ItemStack> items(ListTag l) {
        List<ItemStack> out = new ArrayList<>();
        RegistryOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (Tag t : l) ItemStack.CODEC.parse(ops, t).resultOrPartial(e -> LastRite.LOG.error("Lost a saved item: {}", e)).ifPresent(out::add);
        return out;
    }

    private static UUID uuid(CompoundTag t, String k) { String s = t.getStringOr(k, ""); return s.isEmpty() ? null : UUID.fromString(s); }

    private static void put(CompoundTag t, String k, Object v) { if (v != null) t.putString(k, v.toString()); }

    public void load() throws IOException {
        if (!Files.exists(file)) { save(false); return; }
        CompoundTag y = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        crashed = !y.getBooleanOr("clean", false);
        testMode = y.getBooleanOr("testMode", false);
        for (MythicType t : MythicType.values()) {
            CompoundTag s = y.getCompoundOrEmpty("weapons").getCompoundOrEmpty(t.id);
            if (s.isEmpty()) continue;
            MythicState m = states.get(t);
            m.status = MythicState.Status.valueOf(s.getStringOr("status", "NOT_FORGED"));
            m.locked = s.getBooleanOr("locked", false);
            m.id = uuid(s, "id");
            m.stamp = s.getIntOr("stamp", 0);
            m.recovering = m.alive() && (crashed || s.getBooleanOr("recovering", false));
            m.owner = uuid(s, "owner");
            m.ownerName = s.getString("ownerName").orElse(null);
            m.holder = uuid(s, "holder");
            m.kills = s.getIntOr("kills", 0);
            m.lastSeen = s.getStringOr("lastSeen", "never");
            CompoundTag v = s.getCompoundOrEmpty("victims");
            for (String k : v.keySet()) m.victims.put(UUID.fromString(k), v.getLongOr(k, 0));
            CompoundTag c = s.getCompoundOrEmpty("readyAt");
            for (Ability a : t.abilities()) if (c.contains(a.id)) m.readyAt.put(a, c.getLongOr(a.id, 0));
        }
        CompoundTag d = y.getCompoundOrEmpty("deposits");
        for (String p : d.keySet()) for (String w : d.getCompoundOrEmpty(p).keySet())
            deposits.computeIfAbsent(UUID.fromString(p), u -> new EnumMap<>(MythicType.class)).put(MythicType.byId(w), items(d.getCompoundOrEmpty(p).getListOrEmpty(w)));
        if (y.contains("ritual")) {
            CompoundTag r = y.getCompoundOrEmpty("ritual");
            ritual = new RitualData();
            ritual.type = MythicType.byId(r.getStringOr("type", ""));
            ritual.starterName = r.getStringOr("starterName", "?");
            ritual.world = r.getStringOr("world", "");
            ritual.x = r.getIntOr("x", 0); ritual.y = r.getIntOr("y", 0); ritual.z = r.getIntOr("z", 0);
            ritual.elapsed = r.getLongOr("elapsed", 0);
            ritual.total = r.getLongOr("total", 24000);
            ritual.leaks = r.getIntOr("leaks", 0);
            ritual.items = items(r.getListOrEmpty("items"));
            if (ritual.type == null) ritual = null;
        }
        for (MythicState m : states.values())
            if (m.status == MythicState.Status.RITUAL && (ritual == null || ritual.type != m.type)) m.status = MythicState.Status.NOT_FORGED;
        save(false);
    }

    /** clean is true only when the world closes normally, so a missing flag on the next start means a crash. */
    public void save(boolean clean) {
        dirty = false;
        CompoundTag y = new CompoundTag(), ws = new CompoundTag(), ds = new CompoundTag();
        y.putBoolean("clean", clean);
        y.putBoolean("testMode", testMode);
        for (MythicState m : states.values()) {
            CompoundTag s = new CompoundTag(), v = new CompoundTag(), c = new CompoundTag();
            s.putString("status", m.status.name());
            s.putBoolean("locked", m.locked);
            put(s, "id", m.id);
            s.putInt("stamp", m.stamp);
            s.putBoolean("recovering", m.recovering);
            put(s, "owner", m.owner);
            put(s, "ownerName", m.ownerName);
            put(s, "holder", m.holder);
            s.putInt("kills", m.kills);
            s.putString("lastSeen", m.lastSeen);
            m.victims.forEach((k, x) -> v.putLong(k.toString(), x));
            m.readyAt.forEach((k, x) -> c.putLong(k.id, x));
            s.put("victims", v);
            s.put("readyAt", c);
            ws.put(m.type.id, s);
        }
        y.put("weapons", ws);
        deposits.forEach((p, m) -> {
            CompoundTag ps = new CompoundTag();
            m.forEach((t, l) -> { if (!l.isEmpty()) ps.put(t.id, items(l)); });
            if (!ps.isEmpty()) ds.put(p.toString(), ps);
        });
        y.put("deposits", ds);
        if (ritual != null) {
            CompoundTag r = new CompoundTag();
            r.putString("type", ritual.type.id);
            r.putString("starterName", ritual.starterName);
            r.putString("world", ritual.world);
            r.putInt("x", ritual.x); r.putInt("y", ritual.y); r.putInt("z", ritual.z);
            r.putLong("elapsed", ritual.elapsed);
            r.putLong("total", ritual.total);
            r.putInt("leaks", ritual.leaks);
            r.put("items", items(ritual.items));
            y.put("ritual", r);
        }
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            NbtIo.writeCompressed(y, tmp);
            try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) {
            dirty = true;
            LastRite.LOG.error("Could not save {}", file, e);
        }
        Net.changed();
    }
}
