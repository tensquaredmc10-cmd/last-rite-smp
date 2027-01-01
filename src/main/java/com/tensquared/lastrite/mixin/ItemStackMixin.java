package com.tensquared.lastrite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tensquared.lastrite.Guardian;
import com.tensquared.lastrite.MythicType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @WrapMethod(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V")
    private void lastrite$wear(int n, ServerLevel l, ServerPlayer p, Consumer<Item> broke, Operation<Void> original) {
        ItemStack s = (ItemStack) (Object) this;
        MythicType t = Guardian.typeOf(s);
        int was = s.getDamageValue();
        original.call(n, l, p, broke);
        if (t != null && (s.isEmpty() || s.getDamageValue() != was)) Guardian.wore(p, t, s);
    }
}
