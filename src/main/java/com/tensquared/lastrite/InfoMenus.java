package com.tensquared.lastrite;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class InfoMenus {
    private InfoMenus() {}

    public static final class Mythics extends Menu {
        private MythicType open;

        public Mythics(LastRite plugin, Player p) { super(plugin, p, 3, Txt.of("Mythics", NamedTextColor.DARK_GRAY)); }

        @Override protected void draw() {
            if (open != null) { recipe(); return; }
            int slot = 10;
            for (MythicType t : MythicType.values()) {
                MythicState s = plugin.store.state(t);
                List<Component> lore = new ArrayList<>();
                lore.add(switch (s.status) {
                    case NOT_FORGED -> Txt.of("Not forged yet", NamedTextColor.GREEN);
                    case RITUAL -> Txt.of("Ritual in progress", NamedTextColor.LIGHT_PURPLE);
                    case DESTROYED -> Txt.of("Destroyed. Gone forever", NamedTextColor.RED);
                    case ALIVE -> Txt.of("Owner: " + (s.ownerName == null ? "nobody yet" : s.ownerName), NamedTextColor.GOLD);
                });
                if (s.alive()) lore.add(Txt.gray("Kills: " + s.kills));
                if (s.locked) lore.add(Txt.of("Locked by an admin", NamedTextColor.RED));
                lore.add(Component.empty());
                lore.add(Txt.gray(t.passive));
                for (Ability a : t.abilities()) {
                    lore.add(Txt.of(a.display, t.color).append(Txt.of("  " + plugin.cfg.i(a.path() + ".unlock-kills") + " kills, "
                            + Abilities.clock(plugin.cfg.d(a.path() + ".cooldown")) + " cooldown", NamedTextColor.DARK_GRAY)));
                    lore.add(Txt.gray("  " + a.description));
                }
                lore.add(Component.empty());
                lore.add(Txt.of("Click for the recipe", NamedTextColor.YELLOW));
                set(slot, icon(plugin.items.display(t), Txt.name(t), lore), e -> { open = t; refresh(); });
                slot += slot == 12 ? 2 : 1;
            }
        }

        private void recipe() {
            int slot = 0;
            for (Recipe.Part p : plugin.recipes.get(open).parts())
                set(slot++, icon(p.material(), p.amount(), Txt.of(p.amount() + "x " + p.label(), open.color)), null);
            set(22, icon(Material.ARROW, 1, Txt.of("Back", NamedTextColor.WHITE)), e -> { open = null; refresh(); });
        }
    }

    public static final class Keys extends Menu {
        private MythicType type;
        private Keybinds.Hand hand = Keybinds.Hand.MAIN;

        public Keys(LastRite plugin, Player p) {
            super(plugin, p, 4, Txt.of("Keybinds", NamedTextColor.DARK_GRAY));
            MythicType m = plugin.guardian.mainHand(p), o = plugin.guardian.offHand(p);
            type = m != null ? m : o != null ? o : MythicType.BREEZE_BLADE;
            if (m == null && o != null) hand = Keybinds.Hand.OFF;
        }

        @Override protected void draw() {
            int slot = 1;
            for (MythicType t : MythicType.values()) {
                var s = plugin.items.display(t);
                var m = s.getItemMeta();
                m.lore(List.of());
                if (t == type) m.setEnchantmentGlintOverride(true);
                s.setItemMeta(m);
                set(slot, s, e -> { type = t; refresh(); });
                slot += slot == 3 ? 2 : 1;
            }
            List<Ability> list = type.abilities().stream().filter(Ability::bindable).toList();
            slot = 19;
            for (Ability a : list) {
                Keybinds.Key k = plugin.keybinds.keyOf(player.getUniqueId(), hand, a);
                set(slot, icon(k == Keybinds.Key.NONE ? Material.GRAY_DYE : Material.TRIPWIRE_HOOK, 1, Txt.of(a.display, type.color),
                        Txt.of("Key: " + k.label, NamedTextColor.WHITE), Txt.gray(a.description), Component.empty(),
                        Txt.of("Left-click: next key", NamedTextColor.YELLOW), Txt.of("Right-click: previous key", NamedTextColor.YELLOW)), e -> cycle(a, e.getClick()));
                slot += 2;
            }
            set(31, icon(hand == Keybinds.Hand.MAIN ? Material.IRON_SWORD : Material.SHIELD, 1,
                    Txt.of("Editing: " + (hand == Keybinds.Hand.MAIN ? "main hand" : "offhand"), NamedTextColor.WHITE), Txt.gray("Click to switch."),
                    Txt.gray("If both hands use the same key, the main hand wins."), Txt.gray("Q needs an item in your main hand to work."),
                    Txt.gray("If Q is used, drop the weapon from your inventory.")), e -> {
                hand = hand == Keybinds.Hand.MAIN ? Keybinds.Hand.OFF : Keybinds.Hand.MAIN;
                refresh();
            });
        }

        private void cycle(Ability a, ClickType c) {
            List<Keybinds.Key> keys = Arrays.stream(Keybinds.Key.values()).filter(k -> Keybinds.allowed(type, k)).toList();
            int i = keys.indexOf(plugin.keybinds.keyOf(player.getUniqueId(), hand, a));
            plugin.keybinds.bind(player.getUniqueId(), hand, a, keys.get(Math.floorMod(i + (c.isRightClick() ? -1 : 1), keys.size())));
            refresh();
        }
    }
}
