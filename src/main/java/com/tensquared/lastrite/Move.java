package com.tensquared.lastrite;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Move {
    private static final Map<UUID, Vec3> LAST = new HashMap<>(), STEP = new HashMap<>();

    private Move() {}

    /** The server does not know a player's real walking speed, so it is measured from tick to tick. */
    public static void track(Iterable<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            Vec3 now = p.position(), was = LAST.put(p.getUUID(), now);
            STEP.put(p.getUUID(), was != null && was.distanceToSqr(now) < 100 ? now.subtract(was) : Vec3.ZERO);
        }
    }

    public static Vec3 speed(ServerPlayer p) { return STEP.getOrDefault(p.getUUID(), Vec3.ZERO); }

    public static void push(Entity e, Vec3 v) { e.setDeltaMovement(v); e.hurtMarked = true; e.needsSync = true; }

    public static void dash(ServerPlayer p, Vec3 dir, double blocks, double speed) {
        int ticks = Math.max(1, (int) Math.round(blocks / speed));
        Vec3 v = dir.normalize().scale(blocks / ticks);
        Sched.repeat(ticks, () -> p.isAlive() && !p.hasDisconnected(), t -> { push(p, v); p.resetFallDistance(); }, () -> push(p, v.scale(0.15)));
    }

    public static void launchUp(LivingEntity e, double blocks) {
        Vec3 v = e.getDeltaMovement();
        push(e, new Vec3(v.x * 0.3, DamageMath.launchSpeed(blocks), v.z * 0.3));
    }

    public static void pullTo(Entity e, Vec3 target, double strength, double max) {
        Vec3 v = target.subtract(e.position()).scale(strength);
        push(e, v.lengthSqr() > max * max ? v.normalize().scale(max) : v);
    }
}
