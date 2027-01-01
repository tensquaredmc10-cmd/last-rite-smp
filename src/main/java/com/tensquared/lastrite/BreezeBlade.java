package com.tensquared.lastrite;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class BreezeBlade {
    private static final String P = "weapons.breeze-blade.";
    private static final Set<UUID> AIR_DASH = new HashSet<>();

    private BreezeBlade() {}

    public static void clear() { AIR_DASH.clear(); }

    private static void wind(ServerPlayer p) {
        ServerLevel l = p.level();
        Vec3 c = p.position().add(0, 1, 0);
        Fx.sound(l, c, SoundEvents.BREEZE_SHOOT, 1, 1.2f);
        Fx.puff(l, c, ParticleTypes.CLOUD, 6, 0.3, 0.05);
    }

    public static boolean dash(ServerPlayer p) {
        Move.dash(p, p.getLookAngle(), Cfg.d(P + "windy-dash.distance"), Cfg.d(P + "windy-dash.speed"));
        trail(p, Cfg.d(P + "windy-dash.distance"));
        return true;
    }

    public static boolean canAirDash(ServerPlayer p) { return AIR_DASH.contains(p.getUUID()); }

    public static boolean fly(ServerPlayer p) {
        Move.launchUp(p, Cfg.d(P + "he-can-fly.height"));
        p.resetFallDistance();
        wind(p);
        FxEntity.spawn(p.level(), p.position(), FxEntity.Kind.WIND_BURST, 24, 1, 0xBFE9FF);
        UUID id = p.getUUID();
        AIR_DASH.add(id);
        Net.changed();
        // The second press works until the player lands.
        Sched.repeat(200, () -> AIR_DASH.contains(id) && p.isAlive() && !p.hasDisconnected(), t -> { if (t > 8 && p.onGround()) AIR_DASH.remove(id); },
                () -> { AIR_DASH.remove(id); Net.changed(); });
        return true;
    }

    public static void airDash(ServerPlayer p) {
        AIR_DASH.remove(p.getUUID());
        Move.dash(p, p.getLookAngle(), Cfg.d(P + "he-can-fly.dash-distance"), Cfg.d(P + "windy-dash.speed"));
        trail(p, Cfg.d(P + "he-can-fly.dash-distance"));
    }

    private static void trail(ServerPlayer p, double blocks) {
        wind(p);
        FxEntity.spawn(p.level(), p.position(), FxEntity.Kind.WIND_DASH, 16, 1, 0xBFE9FF).to(p.position().add(p.getLookAngle().scale(blocks + 1)));
    }

    public static boolean tornado(ServerPlayer p) {
        ServerLevel l = p.level();
        Vec3 c = p.position();
        double radius = Cfg.d(P + "tornado.radius"), height = Cfg.d(P + "tornado.height");
        int ticks = Cfg.ticks(P + "tornado.duration");
        Map<LivingEntity, Double> caught = new LinkedHashMap<>();
        Map<LivingEntity, Vec3> last = new HashMap<>();
        for (LivingEntity e : Hurt.near(l, c, radius, Guardian.holding(p, MythicType.BREEZE_BLADE) ? p : null)) {
            caught.put(e, Math.atan2(e.getZ() - c.z, e.getX() - c.x));
            last.put(e, e.position());
            // Levitation stops the server from kicking lifted players for flying.
            e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, ticks, 0, true, false, false));
        }
        Fx.sound(l, c, SoundEvents.BREEZE_WIND_CHARGE_BURST, 2, 0.6f);
        FxEntity.spawn(l, c, FxEntity.Kind.TORNADO, ticks + 8, height, 0xBFE9FF);
        Sched.repeat(ticks, () -> true, t -> {
            double f = (t + 1.0) / ticks;
            caught.entrySet().removeIf(en -> {
                LivingEntity e = en.getKey();
                // A pearl, chorus fruit or any other teleport gets you out.
                boolean out = !e.isAlive() || e.isRemoved() || e.level() != l || e.position().distanceToSqr(last.get(e)) > 36;
                if (out) { e.removeEffect(MobEffects.LEVITATION); return true; }
                last.put(e, e.position());
                double a = en.getValue() + t * 0.25, r = 1.5 + 2.5 * f;
                Move.pullTo(e, c.add(Math.cos(a) * r, height * Math.min(1, f * 1.15), Math.sin(a) * r), 0.35, 1.4);
                e.resetFallDistance();
                return false;
            });
            if (t % 10 == 0) Fx.sound(l, c, SoundEvents.BREEZE_WHIRL, 2, 0.8f);
        }, () -> {
            for (LivingEntity e : caught.keySet()) {
                e.removeEffect(MobEffects.LEVITATION);
                Move.push(e, new Vec3(0, -0.1, 0));
                e.resetFallDistance();
                Kills.tag(e, p, MythicType.BREEZE_BLADE, "Tornado");
            }
        });
        return true;
    }
}
