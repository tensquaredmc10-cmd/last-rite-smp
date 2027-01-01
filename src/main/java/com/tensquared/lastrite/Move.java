package com.tensquared.lastrite;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

public final class Move {
    private static final Map<UUID, Location> LAST = new HashMap<>();
    private static final Map<UUID, Vector> STEP = new HashMap<>();

    private Move() {}

    /** The server does not know a player's real walking speed, so it is measured from tick to tick. */
    public static void track(Iterable<? extends Player> players) {
        for (Player p : players) {
            Location now = p.getLocation(), was = LAST.put(p.getUniqueId(), now);
            boolean same = was != null && was.getWorld() == now.getWorld() && was.distanceSquared(now) < 100;
            STEP.put(p.getUniqueId(), same ? now.toVector().subtract(was.toVector()) : new Vector());
        }
    }

    public static void forget(UUID id) { LAST.remove(id); STEP.remove(id); }

    public static Vector speed(Player p) { return STEP.getOrDefault(p.getUniqueId(), new Vector()).clone(); }

    /** Moves a player an exact distance along a line, then lets go. */
    public static void dash(LastRite plugin, Player p, Vector dir, double blocks, double speed) {
        int ticks = Math.max(1, (int) Math.round(blocks / speed));
        Vector v = dir.clone().normalize().multiply(blocks / ticks);
        repeat(plugin, ticks, p::isOnline, t -> {
            p.setVelocity(v);
            p.setFallDistance(0);
        }, () -> { if (p.isOnline()) p.setVelocity(v.clone().multiply(0.15)); });
    }

    public static void launchUp(LivingEntity e, double blocks) {
        Vector v = e.getVelocity();
        e.setVelocity(new Vector(v.getX() * 0.3, DamageMath.launchSpeed(blocks), v.getZ() * 0.3));
    }

    public static void pullTo(Entity e, Vector target, double strength, double max) {
        Vector v = target.clone().subtract(e.getLocation().toVector()).multiply(strength);
        if (v.lengthSquared() > max * max) v.normalize().multiply(max);
        e.setVelocity(v);
    }

    public static void repeat(LastRite plugin, int ticks, BooleanSupplier keep, IntConsumer step, Runnable end) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= ticks || !keep.getAsBoolean()) { cancel(); end.run(); return; }
                step.accept(t++);
            }
        }.runTaskTimer(plugin, 0, 1);
    }
}
