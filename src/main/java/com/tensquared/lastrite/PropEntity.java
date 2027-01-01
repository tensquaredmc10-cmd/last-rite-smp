package com.tensquared.lastrite;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A model in the world: the ritual weapon, the table preview, Mjolnir in flight and the Doomsday planet. */
public class PropEntity extends Entity {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPIN = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BEAM = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.BOOLEAN);
    public float angle, lastAngle;

    public PropEntity(EntityType<? extends PropEntity> t, Level l) { super(t, l); noPhysics = true; setNoGravity(true); }

    public static PropEntity spawn(ServerLevel l, Vec3 at, ItemStack item, float scale, int color) {
        PropEntity p = new PropEntity(Registry.PROP, l);
        p.setPos(at);
        p.entityData.set(ITEM, item);
        p.entityData.set(SCALE, scale);
        p.entityData.set(COLOR, color);
        l.addFreshEntity(p);
        return p;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(ITEM, ItemStack.EMPTY).define(SCALE, 1f).define(SPIN, 4f).define(COLOR, 0xFFFFFF).define(FLYING, false).define(BEAM, false);
    }

    public ItemStack item() { return entityData.get(ITEM); }
    public float scale() { return entityData.get(SCALE); }
    public int color() { return entityData.get(COLOR); }
    public boolean flying() { return entityData.get(FLYING); }
    public boolean beam() { return entityData.get(BEAM); }
    public void scale(float s) { entityData.set(SCALE, s); }
    public void spin(float s) { entityData.set(SPIN, s); }
    public void beam(boolean b) { entityData.set(BEAM, b); }

    public void fly(Vec3 at, Vec3 dir) {
        entityData.set(FLYING, true);
        setPos(at);
        setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
        setXRot((float) -Math.toDegrees(Math.asin(Math.clamp(dir.y / Math.max(1e-6, dir.length()), -1, 1))));
    }

    @Override public void tick() {
        super.tick();
        lastAngle = angle;
        angle += entityData.get(SPIN);
    }

    @Override public int getTeamColor() { return color(); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override public boolean hurtServer(ServerLevel l, DamageSource s, float a) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput in) {}
    @Override protected void addAdditionalSaveData(ValueOutput out) {}
}
