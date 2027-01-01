package com.tensquared.lastrite.mixin;

import com.tensquared.lastrite.Ignis;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
public abstract class ProjectileMixin {
    @Inject(method = "onHit", at = @At("HEAD"))
    private void lastrite$hit(HitResult h, CallbackInfo ci) { if (h.getType() != HitResult.Type.MISS) Ignis.landed((Projectile) (Object) this, h.getLocation()); }
}
