package com.tensquared.lastrite;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

import java.util.Arrays;
import java.util.List;

public enum MythicType {
    BREEZE_BLADE("breeze-blade", "Breeze Blade", Material.NETHERITE_SWORD, 0xBFE9FF, "Windwalker: no fall damage while holding"),
    VOID_FALL("void-fall", "Void Fall", Material.MACE, 0xA04BFF, "The Void: hits slow the target"),
    THUNDER("thunder", "Thunder", Material.NETHERITE_SPEAR, 0x5FB8FF, "No passive. Mjolnir takes its place"),
    IGNIS("ignis", "Ignis", Material.BOW, 0xFF7A1F, "Every arrow burns. Flame doubles arrow damage"),
    WAR_LORD("war-lord", "War Lord", Material.NETHERITE_AXE, 0xB3262E, "Damage grows with your health and armor"),
    DOOM("doom", "Doom", Material.NETHERITE_SWORD, 0x3BE05A, "After Hit: every sword hit lands twice");

    public final String id;
    public final String display;
    public final Material base;
    public final TextColor color;
    public final String passive;

    MythicType(String id, String display, Material base, int color, String passive) {
        this.id = id;
        this.display = display;
        this.base = base;
        this.color = TextColor.color(color);
        this.passive = passive;
    }

    public List<Ability> abilities() {
        return Arrays.stream(Ability.values()).filter(a -> a.type == this).toList();
    }

    public static MythicType byId(String s) {
        if (s == null) return null;
        String n = s.toLowerCase().replace('_', '-');
        for (MythicType t : values()) if (t.id.equals(n)) return t;
        return null;
    }
}
