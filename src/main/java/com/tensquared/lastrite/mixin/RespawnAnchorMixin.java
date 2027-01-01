package com.tensquared.lastrite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tensquared.lastrite.Combat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RespawnAnchorBlock.class)
public abstract class RespawnAnchorMixin {
    @WrapMethod(method = "explode")
    private void lastrite$explode(BlockState s, ServerLevel l, BlockPos p, Operation<Void> original) {
        Combat.anchor = true;
        try { original.call(s, l, p); } finally { Combat.anchor = false; }
    }
}
