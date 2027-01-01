package com.tensquared.lastrite.mixin;

import com.tensquared.lastrite.Guardian;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void lastrite$hurt(ServerLevel l, DamageSource s, float a, CallbackInfoReturnable<Boolean> ci) { if (Guardian.itemSafeFrom((ItemEntity) (Object) this, s)) ci.setReturnValue(false); }

    @Inject(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;onDestroyed(Lnet/minecraft/world/entity/item/ItemEntity;)V"))
    private void lastrite$burned(ServerLevel l, DamageSource s, float a, CallbackInfoReturnable<Boolean> ci) { Guardian.burned((ItemEntity) (Object) this); }

    @Inject(method = "ignoreExplosion", at = @At("HEAD"), cancellable = true)
    private void lastrite$explosion(Explosion x, CallbackInfoReturnable<Boolean> ci) { if (Guardian.contains(((ItemEntity) (Object) this).getItem())) ci.setReturnValue(true); }
}
