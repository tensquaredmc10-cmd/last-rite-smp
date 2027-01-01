package com.tensquared.lastrite;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;

/** The base weapon is always first. Config lines look like "BREEZE_ROD 64" or "ENCHANTED_BOOK{channeling} 1". */
public record Recipe(List<Part> parts) {
    public record Part(Item item, int amount, ResourceKey<Enchantment> book) {
        public boolean matches(ItemStack s) {
            if (s.isEmpty() || !s.is(item) || s.has(Registry.IDENTITY)) return false;
            if (book == null) return true;
            ItemEnchantments e = s.get(DataComponents.STORED_ENCHANTMENTS);
            return e != null && e.keySet().stream().anyMatch(h -> h.is(book));
        }

        public String label() {
            String n = new ItemStack(item).getHoverName().getString();
            if (book == null) return n;
            String b = book.identifier().getPath();
            return n + " (" + Character.toUpperCase(b.charAt(0)) + b.substring(1).replace('_', ' ') + ")";
        }

        public int have(List<ItemStack> in) { return in.stream().filter(this::matches).mapToInt(ItemStack::getCount).sum(); }
    }

    public static Recipe of(MythicType t) {
        List<Part> out = new ArrayList<>();
        out.add(new Part(t.base(), 1, null));
        for (String line : Cfg.list("recipes." + t.id)) {
            try {
                String[] w = line.trim().toLowerCase().split("\\s+");
                int b = w[0].indexOf('{');
                String name = b < 0 ? w[0] : w[0].substring(0, b);
                ResourceKey<Enchantment> ench = b < 0 ? null : ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(w[0].substring(b + 1, w[0].length() - 1)));
                int n = w.length > 1 ? Integer.parseInt(w[1]) : 1;
                Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(name)).orElseThrow();
                if (n < 1) throw new IllegalArgumentException();
                out.add(new Part(item, n, ench));
            } catch (RuntimeException e) {
                LastRite.LOG.error("Bad recipe line for {}: {}. Its ritual is off until this is fixed.", t.display, line);
                return new Recipe(List.of());
            }
        }
        return new Recipe(List.copyOf(out));
    }

    public boolean complete(List<ItemStack> in) { return !parts.isEmpty() && parts.stream().allMatch(p -> p.have(in) >= p.amount); }
}
