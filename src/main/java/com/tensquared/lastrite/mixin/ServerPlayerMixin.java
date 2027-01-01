package com.tensquared.lastrite.mixin;

import com.tensquared.lastrite.Guardian;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "openMenu", at = @At("RETURN"))
    private void lastrite$open(MenuProvider m, CallbackInfoReturnable<OptionalInt> ci) { ServerPlayer p = (ServerPlayer) (Object) this; if (ci.getReturnValue().isPresent()) Guardian.checkMenu(p, p.containerMenu); }

    @Inject(method = "doCloseContainer", at = @At("HEAD"))
    private void lastrite$close(CallbackInfo ci) { ServerPlayer p = (ServerPlayer) (Object) this; Guardian.checkMenu(p, p.containerMenu); }
}
