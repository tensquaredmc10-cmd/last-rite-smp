package com.tensquared.lastrite.mixin;

import com.tensquared.lastrite.Guardian;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "onBelowWorld", at = @At("HEAD"))
    private void lastrite$void(CallbackInfo ci) { Entity e = (Entity) (Object) this; if (!e.level().isClientSide()) Guardian.fellIntoVoid(e); }
}
