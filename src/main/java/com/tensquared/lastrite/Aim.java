package com.tensquared.lastrite;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;

public final class Aim {
    /** entity is null when only a block, or nothing, was found. hit is false when nothing was in range. */
    public record Hit(LivingEntity entity, Vec3 at, boolean hit) {}

    private Aim() {}

    public static Hit look(ServerPlayer p, double range, double width) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        BlockHitResult b = block(p.level(), eye, end, p);
        boolean wall = b.getType() != HitResult.Type.MISS;
        if (wall) end = b.getLocation();
        Hit e = entity(p.level(), eye, end, width, x -> x != p && !CloneEntity.ownedBy(x, p));
        return e != null ? e : new Hit(null, end, wall);
    }

    public static BlockHitResult block(Level l, Vec3 a, Vec3 b, Entity who) { return l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who)); }

    /** The closest living thing on a line, or null. */
    public static Hit entity(Level l, Vec3 a, Vec3 b, double width, Predicate<Entity> ok) {
        LivingEntity best = null;
        Vec3 at = null;
        double dist = Double.MAX_VALUE;
        for (Entity e : l.getEntities((Entity) null, new AABB(a, b).inflate(width + 1), x -> Hurt.hittable(x) && ok.test(x))) {
            AABB box = e.getBoundingBox().inflate(width);
            Optional<Vec3> h = box.contains(a) ? Optional.of(a) : box.clip(a, b);
            if (h.isPresent() && h.get().distanceToSqr(a) < dist) { dist = h.get().distanceToSqr(a); best = (LivingEntity) e; at = h.get(); }
        }
        return best == null ? null : new Hit(best, at, true);
    }

    public static Vec3 center(Entity e) { return e.getBoundingBox().getCenter(); }
}
