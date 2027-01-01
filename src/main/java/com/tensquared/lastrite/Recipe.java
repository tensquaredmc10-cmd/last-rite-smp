package com.tensquared.lastrite;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/** The base weapon is always first. Config lines look like "BREEZE_ROD 64" or "ENCHANTED_BOOK{channeling} 1". */
public record Recipe(List<Part> parts) {
    public record Part(Material material, int amount, Enchantment book) {
        public boolean matches(ItemStack s) {
            if (s == null || s.getType() != material) return false;
            return book == null || s.getItemMeta() instanceof EnchantmentStorageMeta m && m.hasStoredEnchant(book);
        }

        public String label() { return Txt.pretty(material.name()) + (book == null ? "" : " (" + Txt.pretty(book.getKey().getKey()) + ")"); }

        public int have(List<ItemStack> items) { return items.stream().filter(this::matches).mapToInt(ItemStack::getAmount).sum(); }
    }

    public static Recipe load(LastRite plugin, MythicType t) {
        List<Part> out = new ArrayList<>();
        out.add(new Part(t.base, 1, null));
        Logger log = plugin.getLogger();
        for (String line : plugin.cfg.list("recipes." + t.id)) {
            String[] w = line.trim().split("\\s+");
            String name = w[0], ench = null;
            int b = name.indexOf('{');
            if (b > 0 && name.endsWith("}")) { ench = name.substring(b + 1, name.length() - 1).toLowerCase(); name = name.substring(0, b); }
            Material m = Material.matchMaterial(name);
            Enchantment e = ench == null ? null : Registry.ENCHANTMENT.get(NamespacedKey.minecraft(ench));
            int n = 1;
            try { if (w.length > 1) n = Integer.parseInt(w[1]); } catch (NumberFormatException x) { m = null; }
            if (m == null || n < 1 || ench != null && e == null) { log.severe("Bad recipe line for " + t.display + ": " + line); return new Recipe(List.of()); }
            out.add(new Part(m, n, e));
        }
        return new Recipe(List.copyOf(out));
    }

    public boolean complete(List<ItemStack> items) { return !parts.isEmpty() && parts.stream().allMatch(p -> p.have(items) >= p.amount); }
}
