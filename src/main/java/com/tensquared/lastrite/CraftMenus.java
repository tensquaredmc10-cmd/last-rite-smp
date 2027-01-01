package com.tensquared.lastrite;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

public final class CraftMenus implements Listener {
    private final LastRite plugin;

    public CraftMenus(LastRite plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onTable(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || b == null || b.getType() != Material.CRAFTING_TABLE || e.useInteractedBlock() == Event.Result.DENY) return;
        Player p = e.getPlayer();
        // Sneaking with something in hand still places blocks against the table.
        if (p.isSneaking() && (!p.getInventory().getItemInMainHand().isEmpty() || !p.getInventory().getItemInOffHand().isEmpty())) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND) new Hub(plugin, p, b).open();
    }

    private static final class Hub extends Menu {
        final Block table;

        Hub(LastRite plugin, Player p, Block table) { super(plugin, p, 3, Txt.of("Crafting Table", NamedTextColor.DARK_GRAY)); this.table = table; }

        @Override protected void draw() {
            set(11, icon(Material.CRAFTING_TABLE, 1, Txt.of("Normal crafting", NamedTextColor.WHITE)), e -> player.openWorkbench(table.getLocation(), true));
            set(15, icon(Material.NETHER_STAR, 1, Txt.of("Mythic weapons", NamedTextColor.GOLD), Txt.gray("Six weapons. Only one of each can exist.")),
                    e -> new Mythic(plugin, player, table).open());
        }
    }

    private static final class Mythic extends Menu {
        final Block table;
        MythicType selected = MythicType.BREEZE_BLADE;
        ItemDisplay preview;
        BukkitTask spinner;
        float angle;

        Mythic(LastRite plugin, Player p, Block table) { super(plugin, p, 6, Txt.of("Mythic Weapons", NamedTextColor.DARK_GRAY)); this.table = table; }

        @Override public void open() { super.open(); show(); }

        private void show() {
            hide();
            if (plugin.ritual.isTable(table)) return;
            Location c = table.getLocation().add(0.5, 1.7, 0.5);
            preview = Ritual.spawnWeapon(plugin, selected, c);
            preview.setVisibleByDefault(false);
            player.showEntity(plugin, preview);
            spinner = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                if (!preview.isValid() || !player.isOnline()) { hide(); return; }
                angle += 0.12f;
                preview.setInterpolationDelay(0);
                preview.setTransformation(Ritual.spin(angle, 1));
            }, 2, 2);
        }

        private void hide() {
            if (spinner != null) spinner.cancel();
            if (preview != null) preview.remove();
            spinner = null;
            preview = null;
        }

        @Override protected void closed() { hide(); }

        private List<ItemStack> deposit() {
            return plugin.store.deposits.computeIfAbsent(player.getUniqueId(), x -> new EnumMap<>(MythicType.class)).computeIfAbsent(selected, x -> new ArrayList<>());
        }

        @Override protected void draw() {
            int i = 0;
            for (MythicType t : MythicType.values()) {
                int slot = i < 3 ? 1 + i : 2 + i;
                i++;
                ItemStack s = plugin.items.display(t);
                if (t == selected) { var m = s.getItemMeta(); m.setEnchantmentGlintOverride(true); s.setItemMeta(m); }
                set(slot, s, e -> { selected = t; refresh(); show(); player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1); });
            }
            Recipe r = plugin.recipes.get(selected);
            List<ItemStack> in = deposit();
            int slot = 19;
            for (Recipe.Part p : r.parts()) {
                int have = p.have(in);
                boolean done = have >= p.amount();
                set(slot, icon(p.material(), p.amount(), Txt.of(p.label(), done ? NamedTextColor.GREEN : NamedTextColor.RED),
                        Txt.gray("Deposited: " + Math.min(have, p.amount()) + " / " + p.amount())), null);
                slot++;
                if (slot % 9 == 8) slot += 2;
            }
            set(47, icon(Material.HOPPER, 1, Txt.of("Deposit", NamedTextColor.YELLOW), Txt.gray("Takes the needed items from your inventory."),
                    Txt.gray("The weapon in your main hand is used first."), Txt.gray("Its enchantments stay on the mythic.")), e -> { take(r, in); refresh(); });
            set(48, icon(Material.CHEST, 1, Txt.of("Take everything back", NamedTextColor.YELLOW)), e -> { giveBack(in); refresh(); });
            MythicState s = plugin.store.state(selected);
            String why = plugin.store.ritual != null ? "Another ritual is running" : s.locked ? "Locked by an admin"
                    : s.status == MythicState.Status.DESTROYED ? "Destroyed. Gone forever" : s.status != MythicState.Status.NOT_FORGED ? "Already exists"
                    : !r.complete(in) ? "Deposit all ingredients first" : null;
            set(51, icon(why == null ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE, 1, Txt.of("Start the ritual", why == null ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                    Txt.gray(why == null ? "The whole server will be told." : why)), e -> start(r, in));
        }

        private void take(Recipe r, List<ItemStack> in) {
            var inv = player.getInventory();
            List<Integer> order = new ArrayList<>();
            order.add(inv.getHeldItemSlot());
            for (int i = 0; i < 36; i++) if (i != inv.getHeldItemSlot()) order.add(i);
            order.add(40);
            for (Recipe.Part p : r.parts()) {
                int need = p.amount() - p.have(in);
                for (int i : order) {
                    if (need <= 0) break;
                    ItemStack s = inv.getItem(i);
                    if (!p.matches(s) || plugin.items.contains(s) || plugin.items.read(s) != null) continue;
                    int n = Math.min(need, s.getAmount());
                    in.add(s.asQuantity(n));
                    s.subtract(n);
                    inv.setItem(i, s);
                    need -= n;
                }
            }
            sync();
        }

        private void giveBack(List<ItemStack> in) {
            List<ItemStack> all = new ArrayList<>(in);
            in.clear();
            sync();
            for (ItemStack s : all) player.getInventory().addItem(s).values().forEach(x -> player.getWorld().dropItem(player.getLocation(), x));
            player.saveData();
        }

        private void sync() { plugin.store.save(false); player.saveData(); }

        private void start(Recipe r, List<ItemStack> in) {
            if (!r.complete(in)) return;
            List<ItemStack> items = new ArrayList<>(in);
            in.clear();
            String why = plugin.ritual.start(selected, table, player.getUniqueId(), player.getName(), items);
            if (why != null) {
                in.addAll(items);
                player.sendMessage(Txt.tag().append(Txt.of(why, NamedTextColor.RED)));
                refresh();
                return;
            }
            player.closeInventory();
        }
    }
}
