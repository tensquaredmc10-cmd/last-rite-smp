package com.tensquared.lastrite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tensquared.lastrite.Ritual;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ServerExplosion.class)
public abstract class ExplosionMixin {
    @ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
    private List<BlockPos> lastrite$table(List<BlockPos> blocks) {
        ServerExplosion x = (ServerExplosion) (Object) this;
        return Ritual.data() == null ? blocks : new java.util.ArrayList<>(blocks.stream().filter(p -> !Ritual.isTable(x.level(), p)).toList());
    }
}
