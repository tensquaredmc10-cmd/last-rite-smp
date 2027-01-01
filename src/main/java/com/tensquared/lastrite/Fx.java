package com.tensquared.lastrite;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.util.Vector;

public final class Fx {
    private Fx() {}

    public static void dust(Location l, int rgb, float size, int count, double spread) {
        l.getWorld().spawnParticle(Particle.DUST, l, count, spread, spread, spread, 0, new Particle.DustOptions(Color.fromRGB(rgb), size), true);
    }

    public static void puff(Location l, Particle p, int count, double spread, double speed) {
        l.getWorld().spawnParticle(p, l, count, spread, spread, spread, speed, null, true);
    }

    public static void line(Location a, Location b, double step, java.util.function.Consumer<Location> at) {
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 0.01) return;
        d.normalize().multiply(step);
        Location l = a.clone();
        for (double x = 0; x < len; x += step) { at.accept(l); l.add(d); }
    }

    public static void ring(Location c, double r, int points, java.util.function.Consumer<Location> at) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            at.accept(c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r));
        }
    }

    public static void sound(Location l, Sound s, float vol, float pitch) { l.getWorld().playSound(l, s, vol, pitch); }
}
