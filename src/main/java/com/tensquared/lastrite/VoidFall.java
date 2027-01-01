package com.tensquared.lastrite;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class VoidFall {
    private static final String P = "weapons.void-fall.";
    private static final Map<UUID, Integer> SLAM = new HashMap<>();

    private VoidFall() {}

    public static void clear() { SLAM.clear(); }

    public static void slow(ServerPlayer p, LivingEntity v) {
        if (Guardian.holding(p, MythicType.VOID_FALL))
            v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Cfg.ticks(P + "passive.slowness-seconds"), Cfg.i(P + "passive.slowness-level") - 1), p);
    }

    public static boolean slam(ServerPlayer p) {
        SLAM.put(p.getUUID(), LastRite.server().getTickCount() + Cfg.ticks(P + "enchant-slam.window"));
        Fx.sound(p.level(), p.position(), SoundEvents.ENCHANTMENT_TABLE_USE, 1, 0.5f);
        FxEntity.spawn(p.level(), p.position(), FxEntity.Kind.VOID_ARMED, Cfg.ticks(P + "enchant-slam.window"), 1, 0xA04BFF).on(p);
        return true;
    }

    /** Called with the damage left after armor and enchantments. */
    public static float smash(ServerPlayer p, LivingEntity v, DamageSource src, float amount) {
        Integer until = SLAM.get(p.getUUID());
        if (until == null || !src.is(DamageTypes.MACE_SMASH) || Guardian.mainHand(p) != MythicType.VOID_FALL) return amount;
        SLAM.remove(p.getUUID());
        if (until < LastRite.server().getTickCount()) return amount;
        Fx.sound(p.level(), v.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.5f);
        FxEntity.spawn(p.level(), v.position(), FxEntity.Kind.VOID_IMPACT, 26, 1, 0xA04BFF);
        return amount * (float) Cfg.d(P + "enchant-slam.multiplier");
    }

    public static boolean pull(ServerPlayer p) {
        Aim.Hit h = Aim.look(p, Cfg.d(P + "void-pull.range"), 0.4);
        if (!h.hit()) { Txt.bar(p, "Nothing in range", Txt.RED); return false; }
        ServerLevel l = p.level();
        Fx.sound(l, p.position(), SoundEvents.ENDERMAN_TELEPORT, 1, 0.6f);
        FxEntity.spawn(l, p.position(), FxEntity.Kind.TENDRIL, 24, 1, 0xA04BFF).on(p).to(h.at());
        double speed = Cfg.d(P + "void-pull.speed");
        boolean[] done = new boolean[1];
        Sched.repeat(40, () -> !done[0] && p.isAlive() && !p.hasDisconnected() && p.level() == l, t -> {
            Vec3 goal = h.entity() != null && h.entity().isAlive() ? Aim.center(h.entity()) : h.at();
            Vec3 d = goal.subtract(p.position().add(0, 0.9, 0));
            if (d.length() < 1.8 || t > 5 && Move.speed(p).length() < 0.08) { done[0] = true; return; }
            Move.push(p, d.normalize().scale(speed));
            Fx.puff(l, p.position().add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 4, 0.2, 0.02);
        }, () -> { Vec3 v = p.getDeltaMovement(); Move.push(p, new Vec3(v.x * 0.3, 0.25, v.z * 0.3)); });
        return true;
    }

    public static boolean blackHole(ServerPlayer p) {
        ServerLevel l = p.level();
        Vec3 c = p.position().add(0, 1.5, 0);
        double radius = Cfg.d(P + "black-hole.radius"), strength = Cfg.d(P + "black-hole.pull");
        Fx.sound(l, c, SoundEvents.END_PORTAL_SPAWN, 2, 0.5f);
        FxEntity.spawn(l, c.add(0, 4, 0), FxEntity.Kind.BLACK_HOLE, Cfg.ticks(P + "black-hole.duration") + 1, 2.3, 0xA04BFF);
        Sched.repeat(Cfg.ticks(P + "black-hole.duration"), () -> true, t -> {
            boolean immune = Guardian.holding(p, MythicType.VOID_FALL);
            for (Entity e : l.getEntities((Entity) null, AABB.ofSize(c, radius * 2, radius * 2, radius * 2), x -> x.isAlive())) {
                if (e == p && immune || e instanceof ThrownEnderpearl || e instanceof PropEntity || e instanceof HangingEntity) continue;
                if (e instanceof Player && !Hurt.hittable(e)) continue;
                Vec3 d = c.subtract(e.position());
                if (d.length() > radius || d.length() < 0.6) continue;
                Move.push(e, e.getDeltaMovement().scale(0.6).add(d.normalize().scale(strength)));
                if (e instanceof LivingEntity v) Kills.tag(v, p, MythicType.VOID_FALL, "Black Hole");
            }
            if (t % 15 == 0) Fx.sound(l, c, SoundEvents.BEACON_AMBIENT, 3, 0.5f);
        }, () -> {
            FxEntity.spawn(l, c.add(0, 2, 0), FxEntity.Kind.VOID_NOVA, 30, 16, 0xA04BFF);
            Hurt.explode(l, c, Cfg.d(P + "black-hole.power"), Cfg.b(P + "black-hole.break-blocks"), Guardian.holding(p, MythicType.VOID_FALL),
                new MythicDamage(DamageTypes.PLAYER_EXPLOSION, p, MythicType.VOID_FALL, "Black Hole"));
        });
        return true;
    }
}
