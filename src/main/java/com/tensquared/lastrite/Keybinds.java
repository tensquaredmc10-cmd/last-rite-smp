package com.tensquared.lastrite;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.*;

public final class Keybinds implements Listener {
    public enum Key {
        F("F"), SNEAK_F("Sneak+F"), RIGHT("Right-click"), SNEAK_RIGHT("Sneak+Right-click"), Q("Q"), SNEAK_Q("Sneak+Q"), NONE("Not set");
        public final String label;
        Key(String label) { this.label = label; }
    }

    public enum Hand { MAIN, OFF }

    private final LastRite plugin;
    private final Map<UUID, Integer> lastRight = new HashMap<>();
    private final Map<UUID, Integer> menuDrop = new HashMap<>();

    public Keybinds(LastRite plugin) { this.plugin = plugin; }

    public static boolean allowed(MythicType t, Key k) { return k != Key.RIGHT || t != MythicType.THUNDER && t != MythicType.IGNIS; }

    private static String id(Hand h, Ability a) { return a.type.id + "/" + h.name().toLowerCase() + "/" + a.id; }

    public static Key fallback(Ability a) {
        int i = a.type.abilities().stream().filter(Ability::bindable).toList().indexOf(a);
        boolean bowOrSpear = a.type == MythicType.THUNDER || a.type == MythicType.IGNIS;
        return switch (i) {
            case 0 -> Key.F;
            case 1 -> Key.SNEAK_F;
            case 2 -> bowOrSpear ? Key.Q : Key.SNEAK_RIGHT;
            case 3 -> Key.SNEAK_Q;
            default -> Key.NONE;
        };
    }

    public Key keyOf(UUID p, Hand h, Ability a) {
        if (!a.bindable()) return Key.NONE;
        String s = plugin.store.binds.getOrDefault(p, Map.of()).get(id(h, a));
        if (s == null) return fallback(a);
        try { return Key.valueOf(s); } catch (IllegalArgumentException e) { return fallback(a); }
    }

    /** Puts an ability on a key. If another ability had that key, the two swap. */
    public void bind(UUID p, Hand h, Ability a, Key k) {
        if (!a.bindable() || !allowed(a.type, k)) return;
        Map<String, String> m = plugin.store.binds.computeIfAbsent(p, x -> new HashMap<>());
        Key old = keyOf(p, h, a);
        if (k != Key.NONE) for (Ability o : a.type.abilities()) if (o != a && keyOf(p, h, o) == k) m.put(id(h, o), old.name());
        m.put(id(h, a), k.name());
        plugin.store.save(false);
    }

    private Ability find(Player p, MythicType t, Hand h, Key k) {
        if (t == null) return null;
        for (Ability a : t.abilities()) if (a.bindable() && keyOf(p.getUniqueId(), h, a) == k) return a;
        return null;
    }

    private Ability find(Player p, Key k, MythicType main, MythicType off) {
        Ability a = find(p, main, Hand.MAIN, k);
        if (a == null) a = find(p, off, Hand.OFF, k);
        // A thrown Mjolnir still counts as held, even after switching to another slot.
        if (a == null && plugin.thunder.inFlight(p)) a = find(p, MythicType.THUNDER, Hand.MAIN, k);
        return a;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onF(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Ability a = find(p, p.isSneaking() ? Key.SNEAK_F : Key.F, plugin.guardian.mainHand(p), plugin.guardian.offHand(p));
        if (a == null) return;
        e.setCancelled(true);
        plugin.abilities.use(p, a);
    }

    /** Dropping from inside a menu is a normal drop, not the Q key. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onMenuDrop(InventoryClickEvent e) {
        ClickType c = e.getClick();
        if (c == ClickType.DROP || c == ClickType.CONTROL_DROP || e.getSlotType() == org.bukkit.event.inventory.InventoryType.SlotType.OUTSIDE || c == ClickType.CREATIVE)
            menuDrop.put(e.getWhoClicked().getUniqueId(), Bukkit.getCurrentTick());
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQ(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (menuDrop.getOrDefault(p.getUniqueId(), -1) == Bukkit.getCurrentTick()) return;
        if (!p.getItemOnCursor().isEmpty() || p.getOpenInventory().getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING) return;
        // The main hand item has already left the hand at this point, so read it from the drop.
        MythicType main = plugin.guardian.typeOf(e.getItemDrop().getItemStack());
        Ability a = find(p, p.isSneaking() ? Key.SNEAK_Q : Key.Q, main, plugin.guardian.offHand(p));
        if (a == null) return;
        e.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) plugin.abilities.use(p, a); });
    }

    private boolean right(Player p, EquipmentSlot slot) {
        int now = Bukkit.getCurrentTick();
        MythicType t = slot == EquipmentSlot.OFF_HAND ? plugin.guardian.offHand(p) : plugin.guardian.mainHand(p);
        Ability a = find(p, t, slot == EquipmentSlot.OFF_HAND ? Hand.OFF : Hand.MAIN, p.isSneaking() ? Key.SNEAK_RIGHT : Key.RIGHT);
        if (a == null && slot == EquipmentSlot.HAND && plugin.thunder.inFlight(p)) a = find(p, MythicType.THUNDER, Hand.MAIN, p.isSneaking() ? Key.SNEAK_RIGHT : Key.RIGHT);
        if (a == null) return false;
        // One click reaches the server as several events. Only the first one counts, and the main hand comes first.
        if (now - lastRight.getOrDefault(p.getUniqueId(), -100) < 4) return true;
        lastRight.put(p.getUniqueId(), now);
        plugin.abilities.use(p, a);
        return true;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onRight(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() == null) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable() && !e.getPlayer().isSneaking()) return;
        if (right(e.getPlayer(), e.getHand())) { e.setUseItemInHand(Event.Result.DENY); e.setUseInteractedBlock(Event.Result.DENY); }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRightEntity(PlayerInteractEntityEvent e) { if (right(e.getPlayer(), e.getHand())) e.setCancelled(true); }

    public void forget(UUID id) { lastRight.remove(id); menuDrop.remove(id); }
}
