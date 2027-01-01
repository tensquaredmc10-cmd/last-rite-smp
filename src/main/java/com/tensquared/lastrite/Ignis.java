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
            double power = DamageMath.explosiveShotPower(speed, Cfg.d(P + "explosive-shot.divisor"), Cfg.d(P + "explosive-shot.max-power"));
            FxEntity.spawn(l, at, FxEntity.Kind.FIRE_BLAST, 20, power, 0xFF7A1F);
            Hurt.explode(l, at, power, Cfg.b(P + "explosive-shot.break-blocks"),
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
        FxEntity wings = FxEntity.spawn(p.level(), p.position(), FxEntity.Kind.FIRE_WINGS, Cfg.ticks(P + "automation.duration"), 1, 0xFF7A1F).on(p);
        int every = Math.max(1, Cfg.ticks(P + "automation.seconds-per-arrow"));
        Sched.repeat(Cfg.ticks(P + "automation.duration"), () -> p.isAlive() && !p.hasDisconnected() && Guardian.holding(p, MythicType.IGNIS), t -> {
            if (t % every == 0) autoShot(p, Guardian.held(p, MythicType.IGNIS));
        }, wings::discard);
        return true;
    }

    public static boolean explosiveShot(ServerPlayer p) {
        ARMED.add(p.getUUID());
        FxEntity.spawn(p.level(), p.position(), FxEntity.Kind.FIRE_ARMED, 30, 1, 0xFF7A1F).on(p);
        Fx.sound(p.level(), p.position(), SoundEvents.FIRECHARGE_USE, 1, 0.7f);
        Txt.bar(p, "Your next arrow explodes", MythicType.IGNIS.color);
        return true;
    }

    public static boolean divineFlame(ServerPlayer p) {
        ServerLevel l = p.level();
        Aim.Hit h = Aim.look(p, Cfg.d(P + "divine-flame.range"), 0.4);
        ItemStack bow = Guardian.held(p, MythicType.IGNIS);
        Fx.sound(l, p.position(), SoundEvents.BLAZE_SHOOT, 1.5f, 0.6f);
        FxEntity.spawn(l, p.getEyePosition().add(p.getLookAngle().scale(1.2)).subtract(0, 0.35, 0), FxEntity.Kind.FIRE_LANCE, 18, 1, 0xFF7A1F).to(h.at());
        if (!h.hit()) return true;
        if (h.entity() != null) {
            double arrow = DamageMath.arrowDamage(2, level(p, bow, Enchantments.POWER), Cfg.d(P + "automation.arrow-speed"));
            double dmg = DamageMath.divineFlame(arrow, Cfg.d(P + "divine-flame.multiplier"), level(p, bow, Enchantments.FLAME) > 0, Cfg.d(P + "passive.flame-multiplier"));
            Hurt.deal(h.entity(), dmg, new MythicDamage(DamageTypes.ARROW, p, MythicType.IGNIS, "Divine Flame"));
            h.entity().igniteForSeconds((float) Cfg.d(P + "divine-flame.burn-seconds"));
            Kills.tag(h.entity(), p, MythicType.IGNIS, "Divine Flame");
        }
        FxEntity.spawn(l, h.at(), FxEntity.Kind.FIRE_BLAST, 22, Cfg.d(P + "divine-flame.power"), 0xFF7A1F);
        Hurt.explode(l, h.at(), Cfg.d(P + "divine-flame.power"), Cfg.b(P + "divine-flame.break-blocks"), !Cfg.b(P + "explosions-hurt-user"),
                new MythicDamage(DamageTypes.PLAYER_EXPLOSION, p, MythicType.IGNIS, "Divine Flame"));
        return true;
    }
}
