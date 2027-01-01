package com.tensquared.lastrite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.tensquared.lastrite.Hurt;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float lastrite$before(float amount, @Local(argsOnly = true) DamageSource src) { return Hurt.before((LivingEntity) (Object) this, src, amount); }

    @ModifyReturnValue(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
    private float lastrite$after(float amount, @Local(argsOnly = true) DamageSource src) { return Hurt.after((LivingEntity) (Object) this, src, amount); }

    @Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
    private void lastrite$knockback(double s, double x, double z, CallbackInfo ci) { if (Hurt.noKnockback && !((LivingEntity) (Object) this).level().isClientSide()) ci.cancel(); }
}
