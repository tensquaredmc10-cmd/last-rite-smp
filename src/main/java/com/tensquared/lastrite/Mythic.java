package com.tensquared.lastrite;

import net.minecraft.world.item.ItemStack;

/** Marks the six weapon items, whatever vanilla class they extend. */
public interface Mythic {
    MythicType mythicType();

    static MythicType of(ItemStack s) { return !s.isEmpty() && s.getItem() instanceof Mythic m ? m.mythicType() : null; }
}
