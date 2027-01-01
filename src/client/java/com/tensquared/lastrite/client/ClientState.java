package com.tensquared.lastrite.client;

import com.tensquared.lastrite.Ability;
import com.tensquared.lastrite.Mythic;
import com.tensquared.lastrite.MythicType;
import com.tensquared.lastrite.Registry;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The latest news from the server. Cooldowns count down here in between. */
public final class ClientState {
    private static CompoundTag state = new CompoundTag();
    public static CompoundTag recipes = new CompoundTag();
    private static int age;

    private ClientState() {}

    public static void state(CompoundTag t) { state = t; age = 0; }

    public static void tick(Minecraft mc) {
        if (mc.level == null) { state = new CompoundTag(); recipes = new CompoundTag(); }
        else if (!mc.isPaused()) age++;
    }

    public static CompoundTag weapon(MythicType t) { return state.getCompoundOrEmpty(t.id); }

    public static CompoundTag ability(Ability a) { return weapon(a.type).getCompoundOrEmpty(a.id); }

    public static int left(Ability a) { return Math.max(0, ability(a).getIntOr("left", 0) - age); }

    public static boolean open(Ability a) { return ability(a).getBooleanOr("open", false); }

    public static boolean again(Ability a) { return ability(a).getBooleanOr("again", false); }

    private static MythicType real(ItemStack s) { return s.has(Registry.IDENTITY) ? Mythic.of(s) : null; }

    public static MythicType main(Player p) {
        MythicType t = real(p.getMainHandItem());
        // A thrown Mjolnir still counts as held, even after switching to another slot.
        return t == null && real(p.getOffhandItem()) != MythicType.THUNDER && again(Ability.MJOLNIR) ? MythicType.THUNDER : t;
    }

    public static MythicType off(Player p) { return real(p.getOffhandItem()); }
}
