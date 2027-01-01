package com.tensquared.lastrite;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

public final class WarLord {
    private static final String P = "weapons.war-lord.";

    private WarLord() {}

    /** Damage and swing speed come from the config. */
    public static void attributes(ItemStack s) {
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, Cfg.d(P + "attack-damage") - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, 1 / Cfg.d(P + "seconds-per-swing") - 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
    }

    public static double multiplier(ServerPlayer p) {
        return DamageMath.warLordMultiplier(p.getHealth(), p.getAttributeValue(Attributes.ARMOR), p.getAttributeValue(Attributes.ARMOR_TOUGHNESS), Cfg.d(P + "passive.divisor"), Cfg.d(P + "passive.minimum"));
    }

    public static boolean ironMan(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, Cfg.ticks(P + "i-am-iron-man.duration"), Cfg.i(P + "i-am-iron-man.resistance-level") - 1));
        Fx.sound(p.level(), p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE, 2, 0.5f);
        Fx.puff(p.level(), p.position().add(0, 1, 0), ParticleTypes.ENCHANTED_HIT, 40, 0.5, 0.2);
        return true;
    }

    /** Called after a normal axe hit that did not kill. */
    public static void executor(ServerPlayer p, LivingEntity v) {
        double limit = Cfg.d(P + "executor.health");
        if (v instanceof CloneEntity || !(v instanceof Player) && !Cfg.b(P + "executor.works-on-mobs") || v.getHealth() > limit || !Abilities.ready(p, Ability.EXECUTOR)) return;
        Sched.later(1, () -> {
            if (!v.isAlive() || v.getHealth() > limit || !Abilities.ready(p, Ability.EXECUTOR)) return;
            Hurt.pierce(v, 100_000, p, MythicType.WAR_LORD, "Executor");
            // A totem saves them, and then the cooldown is not spent.
            if (v.isAlive()) return;
            Abilities.startCooldown(Ability.EXECUTOR);
            Fx.sound(p.level(), v.position(), SoundEvents.IRON_GOLEM_DEATH, 1.5f, 0.6f);
            Fx.dust(p.level(), v.position().add(0, 1, 0), 0x8A0F14, 2, 50, 0.5);
        });
    }

    public static boolean smash(ServerPlayer p) {
        ServerLevel l = p.level();
        MobEffectInstance str = p.getEffect(MobEffects.STRENGTH);
        double dmg = DamageMath.axeSmash(Cfg.d(P + "axe-smash.damage"), DamageMath.sharpnessBonus(Ignis.level(p, Guardian.held(p, MythicType.WAR_LORD), Enchantments.SHARPNESS)),
                DamageMath.strengthBonus(str == null ? 0 : str.getAmplifier() + 1), multiplier(p));
        double radius = Cfg.d(P + "axe-smash.radius");
        for (LivingEntity v : Hurt.near(l, p.position(), radius, p)) {
            Hurt.deal(v, dmg, new MythicDamage(DamageTypes.PLAYER_ATTACK, p, MythicType.WAR_LORD, "Axe Smash!").max(Cfg.d(P + "axe-smash.max-damage")).noKnockback());
            if (!v.isAlive()) continue;
            Move.launchUp(v, Cfg.d(P + "axe-smash.launch-height"));
            Kills.tag(v, p, MythicType.WAR_LORD, "Axe Smash!");
        }
        Vec3 c = p.position().add(0, 0.2, 0);
        Fx.sound(l, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6f);
        Fx.puff(l, c, ParticleTypes.EXPLOSION, 6, 1.5, 0);
        for (double r = 1; r <= radius; r++) Fx.ring(c, r, 20, x -> Fx.dust(l, x, 0x9A1B22, 1.6, 1, 0.05));
        return true;
    }
}
