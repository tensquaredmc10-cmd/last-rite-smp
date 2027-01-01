package com.tensquared.lastrite;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class Thunder {
    private static final String P = "weapons.thunder.";
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    private Thunder() {}

    /**
     * The real item never leaves the thrower's inventory. It is only hidden there, and a model flies instead.
     * So nobody can steal it, logging out returns it, and dying drops it at the body.
     */
    private static final class Flight {
        final ServerPlayer user;
        final ServerLevel level;
        final PropEntity model;
        Vec3 pos, dir;
        double speed, travelled;
        boolean returning, stuck;
        final Set<UUID> hit = new HashSet<>();

        Flight(ServerPlayer p) {
            user = p;
            level = p.level();
            pos = p.getEyePosition();
            dir = p.getLookAngle();
            speed = Cfg.d(P + "mjolnir.throw-speed") + Math.max(0, Move.speed(p).dot(dir));
            model = PropEntity.spawn(level, pos, Registry.picture(MythicType.THUNDER), 1.6f, MythicType.THUNDER.color);
            model.fly(pos, dir);
        }

        void recall() {
            returning = true;
            stuck = false;
            speed = Cfg.d(P + "mjolnir.throw-speed");
            hit.clear();
            Fx.sound(level, user.position(), SoundEvents.TRIDENT_RETURN, 1, 0.8f);
            Net.changed();
        }

        /** Returns true when the flight is over. */
        boolean tick() {
            if (user.hasDisconnected() || !user.isAlive() || user.level() != level || !model.isAlive() || !Guardian.carries(user, MythicType.THUNDER)) return true;
            if (stuck) { if (user.tickCount % 4 == 0) Fx.puff(level, pos, ParticleTypes.ELECTRIC_SPARK, 3, 0.3, 0.05); return false; }
            if (returning) {
                Vec3 to = user.position().add(0, 1.1, 0).subtract(pos);
                if (to.length() <= Math.max(1.2, speed)) { sweep(to.length()); return true; }
                dir = to.normalize();
            }
            sweep(speed);
            speed = Math.min(Cfg.d(P + "mjolnir.top-speed"), speed + Cfg.d(P + "mjolnir.acceleration"));
            model.fly(pos, dir);
            Fx.puff(level, pos, ParticleTypes.ELECTRIC_SPARK, 6, 0.15, 0.05);
            if (!returning && !stuck && travelled >= Cfg.d(P + "mjolnir.range")) recall();
            return false;
        }

        void sweep(double length) {
            if (length < 0.01) return;
            Vec3 end = pos.add(dir.scale(length));
            if (!returning) {
                if (!level.isLoaded(net.minecraft.core.BlockPos.containing(end))) { recall(); return; }
                BlockHitResult b = Aim.block(level, pos, end, user);
                if (b.getType() != HitResult.Type.MISS) {
                    end = b.getLocation().subtract(dir.scale(0.2));
                    stuck = true;
                    Fx.sound(level, end, SoundEvents.TRIDENT_HIT_GROUND, 1.5f, 0.7f);
                }
            }
            double amount = DamageMath.speedDamage(speed, Cfg.d(P + "mjolnir.throw-speed"), Cfg.d(P + "mjolnir.full-speed"), Cfg.d(P + "mjolnir.min-damage"), Cfg.d(P + "mjolnir.max-damage"));
            for (int i = 0; i < 30; i++) {
                Aim.Hit h = Aim.entity(level, pos, end, 0.35, e -> e != user && !hit.contains(e.getUUID()) && !CloneEntity.ownedBy(e, user));
                if (h == null) break;
                hit.add(h.entity().getUUID());
                Hurt.deal(h.entity(), amount, new MythicDamage(DamageTypes.TRIDENT, user, MythicType.THUNDER, "Mjolnir"));
                Fx.sound(level, h.at(), SoundEvents.TRIDENT_THUNDER, 0.5f, 1.6f);
            }
            travelled += pos.distanceTo(end);
            pos = end;
            if (stuck) model.fly(pos, dir);
        }
    }

    public static boolean inFlight(ServerPlayer p) { return FLIGHTS.containsKey(p.getUUID()); }

    public static Vec3 flightPos(ServerPlayer p) { Flight f = FLIGHTS.get(p.getUUID()); return f == null ? null : f.pos; }

    public static void mjolnir(ServerPlayer p) {
        Flight f = FLIGHTS.get(p.getUUID());
        if (f != null) { if (!f.returning) f.recall(); return; }
        FLIGHTS.put(p.getUUID(), new Flight(p));
        Guardian.scan(p);
        Fx.sound(p.level(), p.position(), SoundEvents.TRIDENT_THROW, 1, 0.7f);
        Net.changed();
    }

    public static void tick() {
        for (Flight f : List.copyOf(FLIGHTS.values())) if (f.tick()) end(f.user);
    }

    public static void end(ServerPlayer p) {
        Flight f = FLIGHTS.remove(p.getUUID());
        if (f == null) return;
        f.model.discard();
        Abilities.startCooldown(Ability.MJOLNIR);
        Guardian.scan(p);
        if (p.isAlive()) Fx.sound(f.level, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE, 1, 1.2f);
    }

    public static void endAll() { for (Flight f : List.copyOf(FLIGHTS.values())) end(f.user); FLIGHTS.clear(); }

    // ---- lightning ----

    public static boolean worthyOne(ServerPlayer p) {
        Aim.Hit h = Aim.look(p, Cfg.d(P + "worthy-one.range"), 0.5);
        if (!h.hit()) { Txt.bar(p, "Nothing in range", Txt.RED); return false; }
        Fx.bolt(p.level(), h.at(), 0x6FC4FF, 1.5);
        Set<LivingEntity> hit = new LinkedHashSet<>();
        if (h.entity() != null) hit.add(h.entity());
        hit.addAll(Hurt.near(p.level(), h.at(), Cfg.d(P + "worthy-one.splash"), p));
        for (LivingEntity e : hit) Hurt.pierce(e, Cfg.d(P + "worthy-one.damage"), p, MythicType.THUNDER, "Worthy One");
        return true;
    }

    public static boolean godOfThunder(ServerPlayer p) {
        LivingEntity v = Aim.look(p, Cfg.d(P + "god-of-thunder.range"), 1.2).entity();
        if (v == null) { Txt.bar(p, "No target to lock on to", Txt.RED); return false; }
        ServerLevel l = p.level();
        v.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false, false));
        Fx.sound(l, p.position(), SoundEvents.TRIDENT_RIPTIDE_3, 1, 0.8f);
        FxEntity comet = FxEntity.spawn(l, p.position(), FxEntity.Kind.COMET, 52, 1, 0x5FB8FF).on(p).to(Aim.center(v));
        boolean[] done = new boolean[1];
        Sched.repeat(50, () -> !done[0] && p.isAlive() && !p.hasDisconnected() && v.isAlive() && v.level() == p.level(), t -> {
            Vec3 d = Aim.center(v).subtract(p.position().add(0, 0.9, 0));
            p.resetFallDistance();
            if (d.length() > 2.2) {
                Move.push(p, d.normalize().scale(Cfg.d(P + "god-of-thunder.speed")));
                comet.to(comet.position().add(d));
                return;
            }
            done[0] = true;
            Move.push(p, new Vec3(0, 0.2, 0));
            v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Cfg.ticks(P + "god-of-thunder.slowness-seconds"), Cfg.i(P + "god-of-thunder.slowness-level") - 1), p);
            storm(p, "god-of-thunder", "God of Thunder", v);
        }, comet::discard);
        return true;
    }

    private static void storm(ServerPlayer p, String cfg, String label, LivingEntity also) {
        ServerLevel l = p.level();
        Vec3 c = p.position();
        double radius = Cfg.d(P + cfg + ".radius");
        Set<LivingEntity> hit = new LinkedHashSet<>(Hurt.near(l, c, radius, p));
        if (also != null) hit.add(also);
        Fx.ring(c, Math.min(3, radius), 3, x -> Fx.bolt(l, x, 0x5FB8FF, 0.6));
        for (LivingEntity e : hit) { Fx.bolt(l, e.position(), 0x6FC4FF, 0.9); zap(p, e, cfg, label); }
    }

    private static void zap(ServerPlayer p, LivingEntity e, String cfg, String label) {
        Hurt.deal(e, Cfg.d(P + cfg + ".damage"), new MythicDamage(DamageTypes.LIGHTNING_BOLT, p, MythicType.THUNDER, label).ignoreArmor(Cfg.d(P + cfg + ".ignore-armor")).noKnockback());
    }

    public static boolean odinForce(ServerPlayer p) {
        int ticks = Cfg.ticks(P + "odin-force.duration");
        p.addEffect(new MobEffectInstance(MobEffects.SPEED, ticks, Cfg.i(P + "odin-force.speed-level") - 1));
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, ticks, Cfg.i(P + "odin-force.strength-level") - 1));
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, ticks, Cfg.i(P + "odin-force.resistance-level") - 1));
        Fx.sound(p.level(), p.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 0.6f);
        FxEntity.spawn(p.level(), p.position(), FxEntity.Kind.ODIN, ticks, Cfg.d(P + "odin-force.radius"), 0x5FB8FF).on(p);
        Sched.repeat(ticks, () -> p.isAlive() && !p.hasDisconnected(), t -> {
            if (t % 20 != 0) return;
            storm(p, "odin-force", "Odin Force", null);
            if (!Guardian.holding(p, MythicType.THUNDER)) zap(p, p, "odin-force", "Odin Force");
        }, () -> { });
        return true;
    }
}
