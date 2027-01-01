package com.tensquared.lastrite;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public abstract class Menu implements InventoryHolder {
    protected final LastRite plugin;
    protected final Player player;
    private final Inventory inv;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

    protected Menu(LastRite plugin, Player player, int rows, Component title) {
        this.plugin = plugin;
        this.player = player;
        this.inv = Bukkit.createInventory(this, rows * 9, title);
    }

    protected abstract void draw();

    protected void closed() {}

    public void open() { refresh(); player.openInventory(inv); }

    public void refresh() { inv.clear(); actions.clear(); draw(); }

    protected void set(int slot, ItemStack s, Consumer<InventoryClickEvent> action) {
        inv.setItem(slot, s);
        if (action != null) actions.put(slot, action);
    }

    public static ItemStack icon(Material m, int amount, Component name, Component... lore) { return icon(new ItemStack(m, Math.clamp(amount, 1, 64)), name, Arrays.asList(lore)); }

    public static ItemStack icon(ItemStack s, Component name, List<Component> lore) {
        var m = s.getItemMeta();
        m.displayName(name);
        m.lore(lore);
        m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        s.setItemMeta(m);
        return s;
    }

    @Override public Inventory getInventory() { return inv; }

    public static final class Clicks implements Listener {
        @EventHandler(priority = EventPriority.LOW)
        public void click(InventoryClickEvent e) {
            if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu m)) return;
            e.setCancelled(true);
            if (e.getClickedInventory() == m.inv) {
                Consumer<InventoryClickEvent> a = m.actions.get(e.getSlot());
                if (a != null) Bukkit.getScheduler().runTask(m.plugin, () -> {
                    if (m.player.isOnline() && m.player.getOpenInventory().getTopInventory().getHolder(false) == m) a.accept(e);
                });
            }
        }

        @EventHandler(priority = EventPriority.LOW)
        public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder(false) instanceof Menu) e.setCancelled(true); }

        @EventHandler
        public void close(InventoryCloseEvent e) { if (e.getInventory().getHolder(false) instanceof Menu m) m.closed(); }
    }
}
