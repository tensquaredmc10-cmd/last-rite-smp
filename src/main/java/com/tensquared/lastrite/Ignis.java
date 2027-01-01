package com.tensquared.lastrite;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class Ignis {
    private static final String P = "weapons.ignis.", ARROW = "lastrite_ignis", FLAME = "lastrite_flame", BLAST = "lastrite_blast", SPEED = "lastrite_speed:";
    private static final Set<UUID> ARMED = new HashSet<>();

    private Ignis() {}

    public static void clear() { ARMED.clear(); }

    public static int level(ServerPlayer p, ItemStack s, ResourceKey<Enchantment> e) {
        Holder<Enchantment> h = p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(e);
        return EnchantmentHelper.getItemEnchantmentLevel(h, s);
    }

    /** Called for every arrow that leaves the bow. */
    public static void prepare(ServerPlayer p, Projectile a, ItemStack bow) {
        if (Guardian.typeOf(bow) != MythicType.IGNIS) return;
        a.addTag(ARROW);
        if (level(p, bow, Enchantments.FLAME) > 0) a.addTag(FLAME);
        if (ARMED.remove(p.getUUID())) a.addTag(BLAST);
        a.setRemainingFireTicks(2000);
    }

    /** Remembers the launch speed, which decides how big Explosive Shot is. */
    public static void launched(Projectile a) { if (a.getTags().contains(BLAST)) a.addTag(SPEED + a.getDeltaMovement().length()); }

    public static boolean isIgnisArrow(Entity e) { return e instanceof AbstractArrow && e.getTags().contains(ARROW); }

    public static boolean hasFlame(Entity e) { return e instanceof AbstractArrow && e.getTags().contains(FLAME); }

    public static void landed(Projectile a, Vec3 at) {
        if (!(a.level() instanceof ServerLevel l) || !(a.getOwner() instanceof ServerPlayer p) || !a.getTags().contains(BLAST)) return;
        a.removeTag(BLAST);
        double speed = a.getTags().stream().filter(t -> t.startsWith(SPEED)).mapToDouble(t -> Double.parseDouble(t.substring(SPEED.length()))).findFirst().orElse(3);
        // One tick later, so the arrow itself lands first.
        Sched.later(1, () -> {
            Hurt.explode(l, at, DamageMath.explosiveShotPower(speed, Cfg.d(P + "explosive-shot.divisor"), Cfg.d(P + "explosive-shot.max-power")), Cfg.b(P + "explosive-shot.break-blocks"),
                    !Cfg.b(P + "explosions-hurt-user"), new MythicDamage(DamageTypes.PLAYER_EXPLOSION, p, MythicType.IGNIS, "Explosive Shot"));
            a.discard();
        });
    }

    private static ItemStack ammo(ServerPlayer p) {
        if (p.getOffhandItem().is(ItemTags.ARROWS)) return p.getOffhandItem();
        for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(ItemTags.ARROWS)) return p.getInventory().getItem(i);
        return ItemStack.EMPTY;
    }

    private static void autoShot(ServerPlayer p, ItemStack bow) {
        ItemStack stack = ammo(p);
        if (stack.isEmpty() && !p.isCreative()) { Txt.bar(p, "Out of arrows", Txt.RED); return; }
        ItemStack one = stack.isEmpty() ? new ItemStack(Items.ARROW) : stack.copyWithCount(1);
        boolean free = p.isCreative() || one.is(Items.ARROW) && level(p, bow, Enchantments.INFINITY) > 0;
        ServerLevel l = p.level();
        AbstractArrow a = ((ArrowItem) one.getItem()).createArrow(l, one, p, bow);
        a.setCritArrow(true);
        a.pickup = free ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
        prepare(p, a, bow);
        Vec3 d = p.getLookAngle();
        Projectile.spawnProjectileUsingShoot(a, l, one, d.x, d.y, d.z, (float) Cfg.d(P + "automation.arrow-speed"), 0);
        launched(a);
        if (!free) stack.shrink(1);
        bow.hurtAndBreak(1, p, Guardian.mainHand(p) == MythicType.IGNIS ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        Fx.sound(l, p.position(), SoundEvents.ARROW_SHOOT, 1, 1);
    }

    public static boolean automation(ServerPlayer p) {
        int every = Math.max(1, Cfg.ticks(P + "automation.seconds-per-arrow"));
        Sched.repeat(Cfg.ticks(P + "automation.duration"), () -> p.isAlive() && !p.hasDisconnected() && Guardian.holding(p, MythicType.IGNIS), t -> {
            if (t % every == 0) autoShot(p, Guardian.held(p, MythicType.IGNIS));
            Fx.puff(p.level(), p.position().add(0, 1, 0), ParticleTypes.FLAME, 1, 0.4, 0.01);
        }, () -> { });
        return true;
    }

    public static boolean explosiveShot(ServerPlayer p) {
        ARMED.add(p.getUUID());
        Fx.sound(p.level(), p.position(), SoundEvents.FIRECHARGE_USE, 1, 0.7f);
        Txt.bar(p, "Your next arrow explodes", MythicType.IGNIS.color);
        return true;
    }

    public static boolean divineFlame(ServerPlayer p) {
        ServerLevel l = p.level();
        Aim.Hit h = Aim.look(p, Cfg.d(P + "divine-flame.range"), 0.4);
        ItemStack bow = Guardian.held(p, MythicType.IGNIS);
        Fx.sound(l, p.position(), SoundEvents.BLAZE_SHOOT, 1.5f, 0.6f);
        Fx.line(p.getEyePosition().add(p.getLookAngle()), h.at(), 0.3, x -> { Fx.puff(l, x, ParticleTypes.FLAME, 3, 0.08, 0.01); Fx.dust(l, x, 0xFF5A00, 1.4, 1, 0.05); });
        if (!h.hit()) return true;
        if (h.entity() != null) {
            double arrow = DamageMath.arrowDamage(2, level(p, bow, Enchantments.POWER), Cfg.d(P + "automation.arrow-speed"));
            double dmg = DamageMath.divineFlame(arrow, Cfg.d(P + "divine-flame.multiplier"), level(p, bow, Enchantments.FLAME) > 0, Cfg.d(P + "passive.flame-multiplier"));
            Hurt.deal(h.entity(), dmg, new MythicDamage(DamageTypes.ARROW, p, MythicType.IGNIS, "Divine Flame"));
            h.entity().igniteForSeconds((float) Cfg.d(P + "divine-flame.burn-seconds"));
            Kills.tag(h.entity(), p, MythicType.IGNIS, "Divine Flame");
        }
        Hurt.explode(l, h.at(), Cfg.d(P + "divine-flame.power"), Cfg.b(P + "divine-flame.break-blocks"), !Cfg.b(P + "explosions-hurt-user"),
                new MythicDamage(DamageTypes.PLAYER_EXPLOSION, p, MythicType.IGNIS, "Divine Flame"));
        return true;
    }
}
