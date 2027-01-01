package com.tensquared.lastrite;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Container;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public final class MythicItems {
    public record Ref(MythicType type, UUID id, int stamp) {}

    private final LastRite plugin;
    private final NamespacedKey typeKey, idKey, stampKey;

    public MythicItems(LastRite plugin) {
        this.plugin = plugin;
        typeKey = new NamespacedKey(plugin, "type");
        idKey = new NamespacedKey(plugin, "id");
        stampKey = new NamespacedKey(plugin, "stamp");
    }

    /** Reads the hidden identity. Says nothing about whether the copy is the real one. */
    public Ref read(ItemStack s) {
        if (s == null || s.isEmpty() || !isBase(s.getType())) return null;
        var pdc = s.getPersistentDataContainer();
        MythicType t = MythicType.byId(pdc.get(typeKey, PersistentDataType.STRING));
        String id = pdc.get(idKey, PersistentDataType.STRING);
        Integer stamp = pdc.get(stampKey, PersistentDataType.INTEGER);
        if (t == null || id == null || stamp == null) return null;
        try {
            return new Ref(t, UUID.fromString(id), stamp);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean isBase(Material m) {
        for (MythicType t : MythicType.values()) if (t.base == m) return true;
        return false;
    }

    public ItemStack stamp(ItemStack s, int stamp) {
        ItemStack c = s.clone();
        c.setAmount(1);
        c.editPersistentDataContainer(p -> p.set(stampKey, PersistentDataType.INTEGER, stamp));
        return c;
    }

    /** Turns the base weapon into the mythic. Enchantments of the base weapon stay on it. */
    public ItemStack forge(MythicType type, ItemStack base, UUID id, int stamp) {
        ItemStack s = base != null && base.getType() == type.base ? base.clone() : new ItemStack(type.base);
        s.setAmount(1);
        dress(type, s);
        s.editPersistentDataContainer(p -> {
            p.set(typeKey, PersistentDataType.STRING, type.id);
            p.set(idKey, PersistentDataType.STRING, id.toString());
            p.set(stampKey, PersistentDataType.INTEGER, stamp);
        });
        return s;
    }

    /** A picture of the weapon for menus, the ritual and clones. It has no identity and no value. */
    public ItemStack display(MythicType type) {
        ItemStack s = new ItemStack(type.base);
        dress(type, s);
        return s;
    }

    private void dress(MythicType type, ItemStack s) {
        ItemMeta m = s.getItemMeta();
        m.displayName(Txt.name(type));
        List<Component> lore = new ArrayList<>();
        lore.add(Txt.of("Mythic. Only one exists.", NamedTextColor.GOLD));
        lore.add(Component.empty());
        lore.add(Txt.gray(type.passive));
        for (Ability a : type.abilities()) {
            lore.add(Txt.of(a.display, type.color).append(Txt.of("  " + plugin.cfg.i(a.path() + ".unlock-kills") + " kills", NamedTextColor.DARK_GRAY)));
            lore.add(Txt.gray("  " + a.description));
        }
        lore.add(Component.empty());
        lore.add(Txt.of("Void, lava, fire and wear destroy it forever.", NamedTextColor.RED));
        m.lore(lore);
        if (m instanceof Damageable d) d.setDamage(0);
        if (type == MythicType.WAR_LORD) {
            double seconds = plugin.cfg.d("weapons.war-lord.seconds-per-swing");
            m.removeAttributeModifier(Attribute.ATTACK_DAMAGE);
            m.removeAttributeModifier(Attribute.ATTACK_SPEED);
            m.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(NamespacedKey.minecraft("base_attack_damage"),
                    plugin.cfg.d("weapons.war-lord.attack-damage") - 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            m.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(NamespacedKey.minecraft("base_attack_speed"),
                    1.0 / seconds - 4.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }
        s.setItemMeta(m);
        // Netherite normally survives lava. Mythics must not.
        s.unsetData(DataComponentTypes.DAMAGE_RESISTANT);
        look(type, s, false);
    }

    /** Sets which model is shown. Hidden is used while Mjolnir is in the air. */
    public void look(MythicType type, ItemStack s, boolean hidden) {
        NamespacedKey model = hidden ? NamespacedKey.minecraft("air")
                : plugin.cfg.b("resource-pack.enabled") ? new NamespacedKey("lastrite", type.id.replace('-', '_')) : null;
        ItemMeta m = s.getItemMeta();
        NamespacedKey now = m.hasItemModel() ? m.getItemModel() : null;
        if (java.util.Objects.equals(now, model)) return;
        m.setItemModel(model);
        s.setItemMeta(m);
    }

    /**
     * Runs fn on every mythic in this stack, including inside shulker boxes and bundles.
     * fn returns the stack to keep, or null to delete it. Returns null if nothing changed.
     */
    public ItemStack[] visit(ItemStack s, Function<ItemStack, ItemStack> fn) {
        if (s == null || s.isEmpty()) return null;
        if (read(s) != null) {
            ItemStack r = fn.apply(s);
            return r == s ? null : new ItemStack[]{r};
        }
        Material mat = s.getType();
        if (mat.name().endsWith("SHULKER_BOX") && s.hasItemMeta() && s.getItemMeta() instanceof BlockStateMeta bm
                && bm.hasBlockState() && bm.getBlockState() instanceof Container c) {
            boolean changed = false;
            Inventory inv = c.getSnapshotInventory();
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack[] r = visit(inv.getItem(i), fn);
                if (r != null) { inv.setItem(i, r[0]); changed = true; }
            }
            if (!changed) return null;
            bm.setBlockState(c);
            ItemStack out = s.clone();
            out.setItemMeta(bm);
            return new ItemStack[]{out};
        }
        if (mat.name().endsWith("BUNDLE") && s.hasItemMeta() && s.getItemMeta() instanceof BundleMeta bm && bm.hasItems()) {
            boolean changed = false;
            List<ItemStack> out = new ArrayList<>();
            for (ItemStack i : bm.getItems()) {
                ItemStack[] r = visit(i, fn);
                if (r == null) { out.add(i); continue; }
                changed = true;
                if (r[0] != null) out.add(r[0]);
            }
            if (!changed) return null;
            bm.setItems(out);
            ItemStack o = s.clone();
            o.setItemMeta(bm);
            return new ItemStack[]{o};
        }
        return null;
    }

    public List<Ref> find(ItemStack s) {
        List<Ref> out = new ArrayList<>();
        visit(s, i -> { out.add(read(i)); return i; });
        return out;
    }

    public boolean contains(ItemStack s) { return !find(s).isEmpty(); }
}
