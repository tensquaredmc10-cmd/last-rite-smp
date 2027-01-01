package com.tensquared.lastrite;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Damage dealt by an ability. It knows who used what, so credit is always right and it can never trigger itself. */
public final class MythicDamage extends DamageSource {
    public final ServerPlayer user;
    public final MythicType type;
    public final String label;
    public double maxFinal = Double.MAX_VALUE;
    public double ignoreArmor;
    public boolean knockback = true;
    public boolean protectThings;
    public boolean respectFrames;

    public MythicDamage(ResourceKey<DamageType> kind, ServerPlayer user, Entity direct, MythicType type, String label) {
        super(user.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(kind), direct, user);
        this.user = user;
        this.type = type;
        this.label = label;
    }

    public MythicDamage(ResourceKey<DamageType> kind, ServerPlayer user, MythicType type, String label) { this(kind, user, user, type, label); }

    public MythicDamage max(double m) { maxFinal = m; return this; }
    public MythicDamage ignoreArmor(double f) { ignoreArmor = f; return this; }
    public MythicDamage noKnockback() { knockback = false; return this; }
    public MythicDamage protectThings() { protectThings = true; return this; }
    public MythicDamage respectFrames() { respectFrames = true; return this; }

    @Override public Component getLocalizedDeathMessage(LivingEntity victim) {
        return Component.empty().append(victim.getDisplayName()).append(" was slain by ").append(user.getDisplayName()).append(" using ")
                .append(Txt.name(type)).append(label == null ? Component.empty() : Txt.of(" (" + label + ")", Txt.GRAY));
    }
}
