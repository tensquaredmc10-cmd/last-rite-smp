package com.tensquared.lastrite;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/** The only place abilities deal damage, so credit, immunity and "can't trigger itself" are always known. */
public final class Hurt {
    /** What is causing damage right now. Null means a normal hit from the game itself. */
    public static final class Source {
        public final Player user;
        public final MythicType type;
        public final String label;
        public double maxFinal = Double.MAX_VALUE;
        public boolean knockback = true;
        public boolean protectThings;
        public double ignoreArmor;
        public boolean respectIFrames;
        public Entity direct;

        public Source(Player user, MythicType type, String label) { this.user = user; this.type = type; this.label = label; }
        public Source max(double m) { maxFinal = m; return this; }
        public Source noKnockback() { knockback = false; return this; }
        public Source protectThings() { protectThings = true; return this; }
        public Source ignoreArmor(double f) { ignoreArmor = f; return this; }
        public Source respectIFrames() { respectIFrames = true; return this; }
        public Source direct(Entity e) { direct = e; return this; }
    }

    private static Source current;
    private static final NamespacedKey IGNORE = new NamespacedKey("lastrite", "ignore_armor");

    private Hurt() {}

    public static Source current() { return current; }

    public static void deal(LivingEntity victim, double amount, DamageType type, Source src) {
        if (!hittable(victim) || amount <= 0) return;
        int frames = victim.getNoDamageTicks();
        double last = victim.getLastDamage();
        if (!src.respectIFrames) victim.setNoDamageTicks(0);
        AttributeInstance armor = src.ignoreArmor > 0 ? victim.getAttribute(Attribute.ARMOR) : null;
        if (armor != null) {
            armor.removeModifier(IGNORE);
            armor.addTransientModifier(new AttributeModifier(IGNORE, -src.ignoreArmor, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
        Source before = current;
        current = src;
        try {
            victim.damage(amount, DamageSource.builder(type).withCausingEntity(src.user)
                    .withDirectEntity(src.direct == null ? src.user : src.direct).build());
        } finally {
            current = before;
            if (armor != null) armor.removeModifier(IGNORE);
            if (!src.respectIFrames && !victim.isDead()) {
                victim.setNoDamageTicks(frames);
                victim.setLastDamage(last);
            }
        }
    }

    /** Sonic boom damage skips armor and enchantments. Resistance, absorption and totems still work. */
    public static void pierce(LivingEntity victim, double amount, Source src) { deal(victim, amount, DamageType.SONIC_BOOM, src.noKnockback()); }

    public static void explode(Location at, double power, boolean breakBlocks, boolean userImmune, Source src) {
        if (power <= 0) return;
        for (LivingEntity e : near(at, power * 2 + 1, null)) e.setNoDamageTicks(0);
        Source before = current;
        current = src;
        try {
            at.getWorld().createExplosion(src.user, at, (float) power, false, breakBlocks, userImmune);
        } finally {
            current = before;
        }
    }

    public static boolean hittable(Entity e) {
        if (!(e instanceof LivingEntity l) || l.isDead() || l instanceof ArmorStand || !e.isValid()) return false;
        return !(e instanceof Player p) || p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    /** Living things within a radius. skip is the user, whose own clones are skipped too. */
    public static List<LivingEntity> near(Location c, double radius, Player skip) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : c.getWorld().getNearbyEntities(BoundingBox.of(c, radius, radius, radius))) {
            if (!hittable(e) || e.equals(skip) || (skip != null && Clones.ownedBy(e, skip))) continue;
            if (e.getBoundingBox().getCenter().distanceSquared(c.toVector()) <= radius * radius
                    || e.getLocation().distanceSquared(c) <= radius * radius) out.add((LivingEntity) e);
        }
        return out;
    }

    /** Sets the damage after armor and effects, before absorption. Absorption is then worked out again. */
    @SuppressWarnings("deprecation")
    public static void setFinal(EntityDamageEvent e, double wanted) {
        double absorbed = e.isApplicable(DamageModifier.ABSORPTION) ? e.getDamage(DamageModifier.ABSORPTION) : 0;
        double now = e.getFinalDamage() - absorbed;
        e.setDamage(DamageModifier.BASE, e.getDamage(DamageModifier.BASE) + wanted - now);
        if (e.isApplicable(DamageModifier.ABSORPTION) && e.getEntity() instanceof LivingEntity l)
            e.setDamage(DamageModifier.ABSORPTION, -Math.min(l.getAbsorptionAmount(), Math.max(0, wanted)));
    }

    @SuppressWarnings("deprecation")
    public static double finalBeforeAbsorption(EntityDamageEvent e) {
        return e.getFinalDamage() - (e.isApplicable(DamageModifier.ABSORPTION) ? e.getDamage(DamageModifier.ABSORPTION) : 0);
    }
}
