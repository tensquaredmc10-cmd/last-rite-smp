package com.tensquared.lastrite;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

public final class Doom {
    private static final String P = "weapons.doom.";
    /** Damage of the current sword hit before armor. */
    public static float lastHit;
    private static Incursion incursion;

    private Doom() {}

    public static void clear() { incursion = null; }

    /** Called after a normal hit with the Doom sword that did not kill. */
    public static void onHit(ServerPlayer p, LivingEntity v) {
        double damage = lastHit;
        boolean mine = incursion != null && incursion.user == p;
        if (mine && incursion.crashed) return;
        // Next tick, so the first hit is fully finished. It is not an attack and cannot start itself.
        Sched.later(1, () -> {
            if (!v.isAlive()) return;
            if (mine) FxEntity.spawn(p.level(), Aim.center(v), FxEntity.Kind.VOID_NOVA, 14, 3, 0x2BFF55);
            if (mine) Hurt.explode(p.level(), Aim.center(v), DamageMath.doomsdayHitPower(damage, Cfg.d(P + "doomsday.hit-power-divisor")), false, true,
                    new MythicDamage(DamageTypes.PLAYER_EXPLOSION, p, MythicType.DOOM, "Doomsday").protectThings());
            else {
                Hurt.deal(v, damage, new MythicDamage(DamageTypes.PLAYER_ATTACK, p, MythicType.DOOM, "After Hit").noKnockback());
                FxEntity.spawn(p.level(), v.position(), FxEntity.Kind.SLASH, 9, 1, 0x2BFF55).on(v);
            }
        });
    }

    public static boolean beam(ServerPlayer p) {
        ServerLevel l = p.level();
        Aim.Hit h = Aim.look(p, Cfg.d(P + "doom-beam.range"), 0.4);
        Fx.sound(l, p.position(), SoundEvents.WARDEN_SONIC_BOOM, 1, 1.5f);
        FxEntity.spawn(l, p.getEyePosition().add(p.getLookAngle().scale(1.1)).subtract(0, 0.35, 0), FxEntity.Kind.DOOM_BEAM, 20, 1, 0x2BFF55).to(h.at());
        if (h.entity() != null) Hurt.pierce(h.entity(), Cfg.d(P + "doom-beam.damage"), p, MythicType.DOOM, "Doom");
        return true;
    }

    public static boolean clones(ServerPlayer p) {
        ServerLevel l = p.level();
        int n = Cfg.i(P + "hell-answer-to-me.clones");
        double damage = Cfg.d(P + "hell-answer-to-me.damage") + DamageMath.sharpnessBonus(Ignis.level(p, Guardian.held(p, MythicType.DOOM), Enchantments.SHARPNESS));
        double yaw = Math.toRadians(p.getYRot());
        for (int i = 0; i < n; i++) {
            double side = (i - (n - 1) / 2.0) * 2.2;
            CloneEntity c = new CloneEntity(Registry.CLONE, l);
            Vec3 at = p.position().add(Math.cos(yaw) * side, 0, Math.sin(yaw) * side);
            c.snapTo(at.x, at.y, at.z, p.getYRot(), 0);
            if (!l.noCollision(c)) c.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            c.setup(p, i, Cfg.ticks(P + "hell-answer-to-me.duration"), damage);
            l.addFreshEntity(c);
            FxEntity.spawn(l, c.position(), FxEntity.Kind.DOOM_PORTAL, 32, 1.5, 0x2BFF55);
        }
        Fx.sound(l, p.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.5f);
        return true;
    }

    // ---- Doomsday ----

    public static boolean doomsday(ServerPlayer p) {
        if (incursion != null) { Txt.bar(p, "A Doomsday is already happening", Txt.RED); return false; }
        incursion = new Incursion(p);
        return true;
    }

    public static String phase() { return incursion == null ? "none" : incursion.crashed ? "crashed" : incursion.planet != null ? "planet" : "first"; }

    /** For test mode: jump to this many seconds after the start. */
    public static void skipTo(int seconds) { if (incursion != null) incursion.t = Math.max(incursion.t, seconds * 20); }

    public static void tick() { if (incursion != null && incursion.tick()) incursion = null; }

    public static void cancel(String why) {
        if (incursion == null) return;
        incursion.stop(why);
        incursion = null;
    }

    public static void lost(ServerPlayer p, String how) {
        if (incursion != null && incursion.user == p) cancel(incursion.crashed ? null : p.getScoreboardName() + " " + how + ". The incursion is cancelled.");
    }

    private static final class Incursion {
        final ServerPlayer user;
        final ServerLevel level;
        final Vec3 at;
        final int appear = Cfg.ticks(P + "doomsday.planet-after"), crash = Cfg.ticks(P + "doomsday.crash-after"), after = Cfg.ticks(P + "doomsday.final-duration");
        final double height = Cfg.d(P + "doomsday.planet-height");
        ServerBossEvent bar;
        FxEntity planet;
        boolean crashed;
        int t;

        Incursion(ServerPlayer p) {
            user = p;
            level = p.level();
            at = p.position();
            effects(crash, "doomsday.first");
            FxEntity.spawn(level, at, FxEntity.Kind.DOOM_RISE, 90, 1, 0x2BFF55).on(p);
            Fx.sound(level, at, SoundEvents.WITHER_SPAWN, 4, 0.5f);
            Txt.broadcast(Txt.of(p.getScoreboardName() + " has called Doomsday.", MythicType.DOOM.color));
        }

        void effects(int ticks, String path) {
            give(MobEffects.STRENGTH, ticks, Cfg.i(P + path + ".strength-level"));
            give(MobEffects.SPEED, ticks, Cfg.i(P + path + ".speed-level"));
            give(MobEffects.RESISTANCE, ticks, Cfg.i(P + path + ".resistance-level"));
        }

        void give(Holder<MobEffect> e, int ticks, int lvl) { user.removeEffect(e); if (lvl > 0) user.addEffect(new MobEffectInstance(e, ticks, lvl - 1)); }

        Vec3 planetPos() {
            int fall = Math.max(1, Cfg.ticks(P + "doomsday.fall-seconds")), left = crash - t;
            double f = left >= fall ? 1 : Math.max(0, (double) left / fall);
            return at.add(0, height * f * f, 0);
        }

        boolean tick() {
            t++;
            if (crashed) { if (t < crash + after) return false; stop(null); return true; }
            if (t >= appear) {
                int left = Math.max(0, crash - t);
                if (bar == null) {
                    bar = new ServerBossEvent(Txt.of("Doomsday", MythicType.DOOM.color), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_20);
                    Txt.broadcast(Txt.of("A dying world appears above " + (int) Math.floor(at.x) + " " + (int) Math.floor(at.y) + " " + (int) Math.floor(at.z) + " in " + level.dimension().identifier().getPath() + ".", Txt.RED));
                    for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers()) {
                        p.connection.send(new ClientboundSetSubtitleTextPacket(Txt.of("A world is falling", Txt.GRAY)));
                        p.connection.send(new ClientboundSetTitleTextPacket(Txt.of("DOOMSDAY", MythicType.DOOM.color)));
                    }
                    Fx.toAll(SoundEvents.ENDER_DRAGON_GROWL, 1, 0.5f);
                }
                if (t % 20 == 0) {
                    bar.setName(Txt.of("Doomsday in " + Txt.time(left / 20), MythicType.DOOM.color));
                    for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers()) bar.addPlayer(p);
                    if (left <= 200) Fx.toAll(SoundEvents.BELL_BLOCK, 1, 0.5f);
                }
                bar.setProgress(Math.clamp((float) left / Math.max(1, crash - appear), 0, 1));
                if (planet == null || planet.isRemoved()) {
                    planet = FxEntity.spawn(level, planetPos(), FxEntity.Kind.PLANET, -1, Cfg.d(P + "doomsday.planet-size"), MythicType.DOOM.color);
                }
                planet.setPos(planetPos());
                // Fire builds up around it as it falls.
                planet.to(planet.position().add(0, Math.clamp(1 - (crash - t) / (Cfg.d(P + "doomsday.fall-seconds") * 20), 0, 1), 0));
            }
            if (t >= crash) impact();
            return false;
        }

        void impact() {
            crashed = true;
            clearSky();
            Vec3 c = at.add(0, 1, 0);
            FxEntity.spawn(level, at, FxEntity.Kind.DOOM_IMPACT, 70, 42, 0x2BFF55);
            Fx.puff(level, c, ParticleTypes.EXPLOSION_EMITTER, 8, 6, 0);
            Fx.toAll(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.5f);
            for (int i = 0; i < 6; i++) Fx.bolt(level, at.add(Math.cos(i * 1.047) * 12, 0, Math.sin(i * 1.047) * 12), 0x46FF6A, 1.6);
            Hurt.explode(level, c, Cfg.d(P + "doomsday.crash-power"), false, true, new MythicDamage(DamageTypes.PLAYER_EXPLOSION, user, MythicType.DOOM, "Doomsday").protectThings());
            effects(after, "doomsday.final");
            Txt.tell(user, Txt.of("The world has ended. You have " + after / 20 + " seconds.", MythicType.DOOM.color));
        }

        void clearSky() {
            if (planet != null) planet.discard();
            planet = null;
            if (bar != null) bar.removeAllPlayers();
            bar = null;
        }

        void stop(String why) {
            clearSky();
            user.removeEffect(MobEffects.STRENGTH);
            user.removeEffect(MobEffects.SPEED);
            user.removeEffect(MobEffects.RESISTANCE);
            if (why != null) Txt.broadcast(Txt.of(why, Txt.GREEN));
        }
    }
}
