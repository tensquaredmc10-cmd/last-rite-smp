package com.tensquared.lastrite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tensquared.lastrite.Hurt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @WrapMethod(method = "attack")
    private void lastrite$attack(Entity target, Operation<Void> original) {
        if (!((Object) this instanceof ServerPlayer p)) { original.call(target); return; }
        ServerPlayer was = Hurt.attacking;
        Hurt.attacking = p;
        try { original.call(target); } finally { Hurt.attacking = was; }
    }

    @WrapMethod(method = "doSweepAttack")
    private void lastrite$sweep(Entity target, float damage, DamageSource src, float scale, Operation<Void> original) {
        if (!((Object) this instanceof ServerPlayer)) { original.call(target, damage, src, scale); return; }
        ServerPlayer was = Hurt.attacking;
        Hurt.attacking = null;
        try { original.call(target, damage, src, scale); } finally { Hurt.attacking = was; }
    }
}
