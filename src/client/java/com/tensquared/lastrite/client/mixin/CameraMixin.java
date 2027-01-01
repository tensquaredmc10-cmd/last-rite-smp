package com.tensquared.lastrite.client.mixin;

import com.tensquared.lastrite.client.FilmCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(Vec3 at);

    @Inject(method = "setup", at = @At("TAIL"))
    private void lastrite$film(CallbackInfo ci) {
        if (!FilmCamera.on) return;
        setRotation(FilmCamera.yaw, FilmCamera.pitch);
        setPosition(FilmCamera.at);
    }
}
