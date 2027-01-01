package com.tensquared.lastrite;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** One 3D ability effect. The server only says what, where and how big; each player's game draws it. */
public class FxEntity extends Entity {
    public enum Kind {
        WIND_DASH, WIND_BURST, TORNADO, VOID_ARMED, VOID_IMPACT, TENDRIL, BLACK_HOLE, VOID_NOVA, BOLT, COMET, ODIN, FIRE_WINGS, FIRE_ARMED, FIRE_BLAST, FIRE_LANCE,
        IRON, SMASH, EXECUTOR, SLASH, DOOM_BEAM, DOOM_PORTAL, DOOM_RISE, PLANET, DOOM_IMPACT, RITUAL
    }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> END = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.VECTOR3);
    private Entity follow;

    public FxEntity(EntityType<? extends FxEntity> t, Level l) { super(t, l); noPhysics = true; setNoGravity(true); }

    /** life is in ticks; -1 stays until it is removed. */
    public static FxEntity spawn(ServerLevel l, Vec3 at, Kind k, int life, double size, int color) {
        FxEntity e = new FxEntity(Registry.FX, l);
        e.setPos(at);
        e.entityData.set(KIND, k.ordinal());
        e.entityData.set(LIFE, life);
        e.entityData.set(SIZE, (float) size);
        e.entityData.set(COLOR, color);
        l.addFreshEntity(e);
        return e;
    }

    /** Sticks to a player or mob. */
    public FxEntity on(Entity e) { follow = e; entityData.set(HOST, e.getId()); return this; }

    /** Where it reaches to, or which way it points. */
    public FxEntity to(Vec3 v) { Vec3 d = v.subtract(position()); entityData.set(END, new Vector3f((float) d.x, (float) d.y, (float) d.z)); return this; }

    public void size(double s) { entityData.set(SIZE, (float) s); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(KIND, 0).define(LIFE, 20).define(SIZE, 1f).define(COLOR, 0xFFFFFF).define(HOST, -1).define(END, new Vector3f()); }

    public Kind kind() { return Kind.values()[Math.floorMod(entityData.get(KIND), Kind.values().length)]; }
    public int life() { return entityData.get(LIFE); }
    public float size() { return entityData.get(SIZE); }
    public int color() { return entityData.get(COLOR); }
    public int host() { return entityData.get(HOST); }
    public Vector3fc end() { return entityData.get(END); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (life() >= 0 && tickCount >= life() || follow != null && (follow.isRemoved() || follow.level() != level())) { discard(); return; }
        if (follow != null) setPos(follow.position());
    }

    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override public boolean hurtServer(ServerLevel l, DamageSource s, float a) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput in) {}
    @Override protected void addAdditionalSaveData(ValueOutput out) {}
}
