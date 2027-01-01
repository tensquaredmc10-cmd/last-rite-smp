package com.tensquared.lastrite;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** A clone from Hell, Answer to Me. It wears the user's skin and armor, hunts players and cannot die. */
public class CloneEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> OWNER = SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.STRING);
    private ServerPlayer user;
    private int index, life, wait = 10;
    private double damage;

    public CloneEntity(EntityType<? extends CloneEntity> t, Level l) { super(t, l); }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.STEP_HEIGHT, 1.1);
    }

    public static boolean ownedBy(Entity e, Entity p) { return e instanceof CloneEntity c && c.owner().equals(p.getUUID().toString()); }

    public String owner() { return entityData.get(OWNER); }

    public UUID ownerId() { try { return UUID.fromString(owner()); } catch (IllegalArgumentException e) { return null; } }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(OWNER, ""); }

    public void setup(ServerPlayer p, int index, int life, double damage) {
        user = p;
        this.index = index;
        this.life = life;
        this.damage = damage;
        entityData.set(OWNER, p.getUUID().toString());
        setCustomName(p.getName());
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack armor = p.getItemBySlot(s);
            setItemSlot(s, armor.copy());
            setDropChance(s, 0);
        }
        setItemSlot(EquipmentSlot.MAINHAND, Registry.picture(MythicType.DOOM));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Cfg.d("weapons.doom.hell-answer-to-me.speed"));
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (user == null || --life <= 0 || user.hasDisconnected() || !user.isAlive() || user.level() != l) { vanish(); return; }
        double range = Cfg.d("weapons.doom.hell-answer-to-me.range");
        List<ServerPlayer> near = l.players().stream().filter(x -> x != user && Hurt.hittable(x) && x.distanceToSqr(user) <= range * range)
                .sorted(Comparator.comparingDouble(x -> x.distanceToSqr(user))).toList();
        LivingEntity target = near.isEmpty() ? practice(l) : near.get(Math.min(index, near.size() - 1));
        if (target == null) { getNavigation().stop(); return; }
        getLookControl().setLookAt(target, 60, 60);
        if (tickCount % 5 == 0) getNavigation().moveTo(target, 1.0);
        // No way to walk there: step through the shadows to keep hunting.
        if (getNavigation().isDone() && distanceToSqr(target) > 16 && tickCount % 40 == 0) {
            Fx.dust(l, position().add(0, 1, 0), MythicType.DOOM.color, 1.5, 30, 0.4);
            teleportTo(target.getX(), target.getY(), target.getZ());
        }
        double reach = Cfg.d("weapons.doom.hell-answer-to-me.reach");
        if (--wait > 0 || distanceToSqr(target) > reach * reach || !hasLineOfSight(target)) return;
        wait = Math.max(1, Cfg.ticks("weapons.doom.hell-answer-to-me.seconds-per-hit"));
        swing(InteractionHand.MAIN_HAND);
        Hurt.deal(target, damage, new MythicDamage(DamageTypes.PLAYER_ATTACK, user, this, MythicType.DOOM, "Hell, Answer to Me").respectFrames());
    }

    /** With test mode on and nobody else nearby, clones fight mobs so they can be tried alone. */
    private LivingEntity practice(ServerLevel l) {
        if (!LastRite.store().testMode) return null;
        return Hurt.near(l, user.position(), 24, user).stream().filter(e -> !(e instanceof CloneEntity)).min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
    }

    public void vanish() {
        if (level() instanceof ServerLevel l) FxEntity.spawn(l, position(), FxEntity.Kind.DOOM_PORTAL, 20, 1.2, 0x2BFF55);
        discard();
    }

    @Override public boolean hurtServer(ServerLevel l, DamageSource s, float amount) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) { discard(); return true; }
        boolean hit = super.hurtServer(l, s, 0.001f);
        setHealth(getMaxHealth());
        return hit;
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canPickUpLoot() { return false; }
}
