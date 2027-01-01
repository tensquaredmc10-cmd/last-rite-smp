package com.tensquared.lastrite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tensquared.lastrite.Guardian;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A mob holding a mythic could despawn with it, so mobs leave them alone. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;wantsToPickUp(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean lastrite$pickup(Mob m, ServerLevel l, ItemStack s, Operation<Boolean> original) { return !Guardian.contains(s) && original.call(m, l, s); }
}
