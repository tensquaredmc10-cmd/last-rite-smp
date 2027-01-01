package com.tensquared.lastrite;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public final class Fx {
    private Fx() {}

    public static void dust(ServerLevel l, Vec3 p, int rgb, double size, int count, double spread) { puff(l, p, new DustParticleOptions(rgb, (float) Math.min(4, size)), count, spread, 0); }

    public static void puff(ServerLevel l, Vec3 p, ParticleOptions o, int count, double spread, double speed) {
        l.sendParticles(o, true, false, p.x, p.y, p.z, count, spread, spread, spread, speed);
    }

    public static void line(Vec3 a, Vec3 b, double step, Consumer<Vec3> at) {
        double len = a.distanceTo(b);
        Vec3 d = b.subtract(a).normalize();
        for (double x = 0; x < len; x += step) at.accept(a.add(d.scale(x)));
    }

    public static void ring(Vec3 c, double r, int points, Consumer<Vec3> at) {
        for (int i = 0; i < points; i++) { double a = Math.PI * 2 * i / points; at.accept(c.add(Math.cos(a) * r, 0, Math.sin(a) * r)); }
    }

    public static void sound(ServerLevel l, Vec3 p, SoundEvent s, float vol, float pitch) { l.playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, pitch); }

    public static void sound(ServerLevel l, Vec3 p, Holder<SoundEvent> s, float vol, float pitch) { sound(l, p, s.value(), vol, pitch); }

    /** Only this player hears it, wherever they are. */
    public static void toPlayer(ServerPlayer p, SoundEvent s, float vol, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), vol, pitch, p.getRandom().nextLong()));
    }

    public static void toAll(SoundEvent s, float vol, float pitch) { for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers()) toPlayer(p, s, vol, pitch); }

    /** Looks and sounds like lightning but does no damage and starts no fire. */
    public static void bolt(ServerLevel l, Vec3 p) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
        if (b == null) return;
        b.snapTo(p.x, p.y, p.z);
        b.setVisualOnly(true);
        l.addFreshEntity(b);
    }
}
