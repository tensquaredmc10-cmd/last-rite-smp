package com.tensquared.lastrite;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class Aim {
    /** entity is null when only a block, or nothing, was found. hit is false when nothing was in range. */
    public record Hit(LivingEntity entity, Location at, boolean hit) {}

    private Aim() {}

    public static Hit look(Player p, double range, double width) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult r = p.getWorld().rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, width,
                e -> !e.equals(p) && Hurt.hittable(e) && !Clones.ownedBy(e, p));
        if (r == null) return new Hit(null, eye.clone().add(dir.multiply(range)), false);
        Location at = r.getHitPosition().toLocation(p.getWorld());
        return new Hit(r.getHitEntity() instanceof LivingEntity l ? l : null, at, true);
    }

    public static Location center(LivingEntity e) { return e.getBoundingBox().getCenter().toLocation(e.getWorld()); }
}
