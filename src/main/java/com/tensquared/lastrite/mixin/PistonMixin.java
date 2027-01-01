package com.tensquared.lastrite.mixin;

import com.tensquared.lastrite.Ritual;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
public abstract class PistonMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private static void lastrite$table(BlockState s, Level l, BlockPos p, Direction a, boolean b, Direction c, CallbackInfoReturnable<Boolean> ci) { if (Ritual.isTable(l, p)) ci.setReturnValue(false); }
}
