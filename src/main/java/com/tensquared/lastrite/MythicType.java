package com.tensquared.lastrite;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public enum MythicType {
    BREEZE_BLADE("breeze-blade", "Breeze Blade", () -> Items.NETHERITE_SWORD, 0xBFE9FF, "Windwalker: no fall damage while holding"),
    VOID_FALL("void-fall", "Void Fall", () -> Items.MACE, 0xA04BFF, "The Void: hits slow the target"),
    THUNDER("thunder", "Thunder", () -> Items.NETHERITE_SPEAR, 0x5FB8FF, "No passive. Mjolnir takes its place"),
    IGNIS("ignis", "Ignis", () -> Items.BOW, 0xFF7A1F, "Every arrow burns. Flame doubles arrow damage"),
    WAR_LORD("war-lord", "War Lord", () -> Items.NETHERITE_AXE, 0xD8404A, "Damage grows with your health and armor"),
    DOOM("doom", "Doom", () -> Items.NETHERITE_SWORD, 0x3BE05A, "After Hit: every sword hit lands twice");

    public final String id;
    public final String display;
    private final Supplier<Item> base;
    public final int color;
    public final String passive;

    MythicType(String id, String display, Supplier<Item> base, int color, String passive) {
        this.id = id;
        this.display = display;
        this.base = base;
        this.color = color;
        this.passive = passive;
    }

    /** The normal weapon the ritual needs. */
    public Item base() { return base.get(); }

    public String path() { return id.replace('-', '_'); }

    public List<Ability> abilities() { return Arrays.stream(Ability.values()).filter(a -> a.type == this).toList(); }

    public static MythicType byId(String s) {
        if (s == null) return null;
        String n = s.toLowerCase().replace('_', '-');
        for (MythicType t : values()) if (t.id.equals(n)) return t;
        return null;
    }
}
