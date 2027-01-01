package com.tensquared.lastrite;

import com.tensquared.lastrite.mixin.LivingEntityAccessor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The only place abilities deal damage, plus the rules that change normal hits. */
public final class Hurt {
    /** The player whose own left-click hit is being worked out right now. Sweep damage clears it. */
    public static ServerPlayer attacking;
    public static boolean noKnockback;
    private static final net.minecraft.resources.Identifier IGNORE = LastRite.id("ignore_armor");

    private Hurt() {}

    public static boolean hittable(Entity e) {
        if (!(e instanceof LivingEntity l) || !l.isAlive() || l.isDeadOrDying() || l instanceof ArmorStand) return false;
        return !(e instanceof Player p) || !p.isCreative() && !p.isSpectator();
    }

    public static boolean deal(LivingEntity victim, double amount, MythicDamage src) {
        if (!hittable(victim) || amount <= 0 || !(victim.level() instanceof ServerLevel level)) return false;
        int frames = victim.invulnerableTime;
        LivingEntityAccessor acc = (LivingEntityAccessor) victim;
        float last = acc.lastrite$getLastHurt();
        if (!src.respectFrames) victim.invulnerableTime = 0;
        AttributeInstance armor = src.ignoreArmor > 0 ? victim.getAttribute(Attributes.ARMOR) : null;
        if (armor != null) armor.addOrUpdateTransientModifier(new AttributeModifier(IGNORE, -src.ignoreArmor, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        boolean was = noKnockback;
        noKnockback = !src.knockback;
        ServerPlayer att = attacking;
        attacking = null;
        try {
            return victim.hurtServer(level, src, (float) amount);
        } finally {
            noKnockback = was;
            attacking = att;
            if (armor != null) armor.removeModifier(IGNORE);
            if (!src.respectFrames && !victim.isDeadOrDying()) {
                victim.invulnerableTime = frames;
                acc.lastrite$setLastHurt(last);
            }
        }
    }

    /** Sonic boom damage skips armor and enchantments. Resistance, absorption and totems still work. */
    public static boolean pierce(LivingEntity victim, double amount, ServerPlayer user, MythicType type, String label) {
        return deal(victim, amount, new MythicDamage(DamageTypes.SONIC_BOOM, user, type, label).noKnockback());
    }

    public static void explode(ServerLevel level, Vec3 at, double power, boolean breakBlocks, boolean userImmune, MythicDamage src) {
        if (power <= 0) return;
        for (LivingEntity e : near(level, at, power * 2 + 1, null)) e.invulnerableTime = 0;
        ExplosionDamageCalculator rules = new ExplosionDamageCalculator() {
            private boolean thing(Entity e) { return !(e instanceof LivingEntity) || e instanceof ArmorStand; }
            @Override public boolean shouldDamageEntity(Explosion x, Entity e) { return !(src.protectThings && thing(e)) && super.shouldDamageEntity(x, e); }
            @Override public float getKnockbackMultiplier(Entity e) { return src.protectThings && thing(e) ? 0 : super.getKnockbackMultiplier(e); }
        };
        // The game never hurts or pushes the entity an explosion comes from.
        level.explode(userImmune ? src.user : null, src, rules, at, (float) power, false, breakBlocks ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }

    /** Living things within a radius. skip is the user, whose own clones are skipped too. */
    public static List<LivingEntity> near(ServerLevel level, Vec3 c, double radius, Player skip) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, AABB.ofSize(c, radius * 2, radius * 2, radius * 2), Hurt::hittable)) {
            if (skip != null && (e == skip || CloneEntity.ownedBy(e, skip))) continue;
            if (e.getBoundingBox().distanceToSqr(c) <= radius * radius) out.add((LivingEntity) e);
        }
        return out;
    }

    public static ResourceKey<DamageType> kind(String s) { return s.equals("lightning") ? DamageTypes.LIGHTNING_BOLT : DamageTypes.PLAYER_ATTACK; }

    /** A real left-click hit by a player, not a sweep and not an ability. */
    public static ServerPlayer meleeBy(DamageSource src) {
        return !(src instanceof MythicDamage) && attacking != null && src.getEntity() == attacking && src.getDirectEntity() == attacking ? attacking : null;
    }

    // ---- called from the mixins ----

    /** Before armor. */
    public static float before(LivingEntity victim, DamageSource src, float amount) {
        if (!(victim.level() instanceof ServerLevel)) return amount;
        ServerPlayer p = meleeBy(src);
        if (p != null) {
            MythicType t = Guardian.mainHand(p);
            if (t == MythicType.WAR_LORD) amount *= (float) WarLord.multiplier(p);
            if (t == MythicType.THUNDER && Thunder.inFlight(p)) amount = 1;
            Doom.lastHit = amount;
        } else if (Ignis.hasFlame(src.getDirectEntity()) && !(src instanceof MythicDamage)) {
            amount *= (float) Cfg.d("weapons.ignis.passive.flame-multiplier");
        }
        return amount;
    }

    /** After armor, enchantments and effects, before absorption. */
    public static float after(LivingEntity victim, DamageSource src, float amount) {
        if (!(victim.level() instanceof ServerLevel)) return amount;
        if (src instanceof MythicDamage m) return (float) Math.min(amount, m.maxFinal);
        ServerPlayer p = meleeBy(src);
        return p != null ? VoidFall.smash(p, victim, src, amount) : amount;
    }
}
