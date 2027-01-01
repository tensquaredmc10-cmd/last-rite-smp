package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Container;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.*;

/** Makes sure exactly one real copy of each mythic exists, and decides what can destroy it. */
public final class Guardian implements Listener {
    private final LastRite plugin;
    private final Map<MythicType, Entity> onGround = new EnumMap<>(MythicType.class);
    private final Set<UUID> removing = new HashSet<>();

    public Guardian(LastRite plugin) { this.plugin = plugin; }

    public CopyJudge.Verdict judge(MythicItems.Ref r) {
        MythicState s = plugin.store.state(r.type());
        return CopyJudge.judge(s.alive(), s.id, s.stamp, s.recovering, r.id(), r.stamp());
    }

    public boolean real(MythicItems.Ref r) { return r != null && judge(r) != CopyJudge.Verdict.FAKE; }

    /** The real mythic in this stack, or null. */
    public MythicType typeOf(ItemStack s) {
        MythicItems.Ref r = plugin.items.read(s);
        return real(r) ? r.type() : null;
    }

    public MythicType mainHand(Player p) { return typeOf(p.getInventory().getItemInMainHand()); }

    public MythicType offHand(Player p) { return typeOf(p.getInventory().getItemInOffHand()); }

    /** Main hand and offhand both count. A thrown Mjolnir still counts for its thrower. */
    public boolean holding(Player p, MythicType t) {
        return mainHand(p) == t || offHand(p) == t || (t == MythicType.THUNDER && plugin.thunder.inFlight(p));
    }

    public ItemStack held(Player p, MythicType t) {
        if (mainHand(p) == t) return p.getInventory().getItemInMainHand();
        if (offHand(p) == t) return p.getInventory().getItemInOffHand();
        for (ItemStack i : p.getInventory().getContents()) if (typeOf(i) == t) return i;
        return null;
    }

    // ---- forging and destroying ----

    public ItemStack create(MythicType t, ItemStack base) {
        MythicState s = plugin.store.state(t);
        int stamp = s.stamp + 1;
        boolean locked = s.locked;
        s.clear();
        s.locked = locked;
        s.stamp = stamp;
        s.id = UUID.randomUUID();
        s.status = MythicState.Status.ALIVE;
        plugin.store.save(false);
        return plugin.items.forge(t, base, s.id, stamp);
    }

    public void destroyed(MythicType t, String how) {
        MythicState s = plugin.store.state(t);
        if (!s.alive()) return;
        s.status = MythicState.Status.DESTROYED;
        s.holder = null;
        s.recovering = false;
        s.lastSeen = how;
        onGround.remove(t);
        plugin.store.save(false);
        Txt.broadcast(Txt.name(t).append(Txt.of(" " + how + ". It is gone forever.", NamedTextColor.RED)));
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, Sound.ENTITY_WITHER_DEATH, 0.6f, 0.6f);
    }

    private void fake(MythicItems.Ref r, String where) {
        plugin.getLogger().warning("Removed a copy of " + r.type().display + " that is not the real one: " + where);
        Txt.admins(Txt.of("Removed a fake copy of " + r.type().display + " (" + where + ")", NamedTextColor.RED));
    }

    // ---- scanning ----

    /** Runs 4 times a second over everyone online. */
    public void scanAll() {
        Set<MythicType> seen = EnumSet.noneOf(MythicType.class);
        List<Player> order = new ArrayList<>(Bukkit.getOnlinePlayers());
        Set<UUID> holders = new HashSet<>();
        for (MythicState s : plugin.store.states.values()) if (s.holder != null) holders.add(s.holder);
        order.sort(Comparator.comparing(p -> !holders.contains(p.getUniqueId())));
        for (Player p : order) scan(p, seen);
        for (MythicState s : plugin.store.states.values()) {
            if (s.holder == null || seen.contains(s.type)) continue;
            if (Bukkit.getPlayer(s.holder) != null) { s.holder = null; plugin.store.touch(); }
        }
    }

    public void scan(Player p) { scan(p, EnumSet.noneOf(MythicType.class)); }

    private void scan(Player p, Set<MythicType> seen) {
        if (p.isDead()) {
            // Drops are handled by the item on the ground.
            return;
        }
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack[] r = plugin.items.visit(inv.getItem(i), s -> carried(p, s, seen));
            if (r != null) inv.setItem(i, r[0]);
        }
        ItemStack[] c = plugin.items.visit(p.getItemOnCursor(), s -> carried(p, s, seen));
        if (c != null) p.setItemOnCursor(c[0]);
        Inventory top = p.getOpenInventory().getTopInventory();
        InventoryType tt = top.getType();
        // Crafting, anvil, enchanting and similar screens hand their items back to the player.
        if (tt == InventoryType.CRAFTING || tt == InventoryType.WORKBENCH || tt == InventoryType.ANVIL || tt == InventoryType.ENCHANTING
                || tt == InventoryType.GRINDSTONE || tt == InventoryType.SMITHING || tt == InventoryType.CARTOGRAPHY || tt == InventoryType.LOOM
                || tt == InventoryType.STONECUTTER || tt == InventoryType.MERCHANT) {
            int result = top instanceof org.bukkit.inventory.CraftingInventory ? 0 : tt == InventoryType.ENCHANTING || tt == InventoryType.LOOM ? -1 : top.getSize() - 1;
            for (int i = 0; i < top.getSize(); i++) {
                if (i == result) continue;
                ItemStack[] r = plugin.items.visit(top.getItem(i), s -> carried(p, s, seen));
                if (r != null) top.setItem(i, r[0]);
            }
        }
    }

    private ItemStack carried(Player p, ItemStack s, Set<MythicType> seen) {
        MythicItems.Ref r = plugin.items.read(s);
        if (judge(r) == CopyJudge.Verdict.FAKE) { fake(r, "carried by " + p.getName()); return null; }
        if (!seen.add(r.type())) { fake(r, "second copy carried by " + p.getName()); return null; }
        MythicState st = plugin.store.state(r.type());
        boolean wrongLook = s.getAmount() != 1;
        ItemStack out = s;
        if (!p.getUniqueId().equals(st.holder) || st.recovering) {
            st.stamp++;
            st.recovering = false;
            st.holder = p.getUniqueId();
            if (st.takeOwnership(p.getUniqueId(), p.getName()))
                Txt.broadcast(Txt.of(p.getName() + " now owns ", NamedTextColor.YELLOW).append(Txt.name(r.type())));
            st.lastSeen = "carried by " + p.getName();
            out = plugin.items.stamp(s, st.stamp);
            wrongLook = false;
            plugin.store.save(false);
            // Keep the player file in step with ours, so a crash cannot bring an old copy back.
            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) p.saveData(); });
        }
        if (wrongLook) out = plugin.items.stamp(s, st.stamp);
        boolean hidden = r.type() == MythicType.THUNDER && plugin.thunder.inFlight(p);
        ItemStack look = out == s ? s.clone() : out;
        plugin.items.look(r.type(), look, hidden);
        return out == s && look.equals(s) ? s : look;
    }

    private boolean stillCarried(MythicType t) {
        UUID h = plugin.store.state(t).holder;
        Player p = h == null ? null : Bukkit.getPlayer(h);
        if (p == null || p.isDead()) return false;
        for (ItemStack i : p.getInventory().getContents())
            for (MythicItems.Ref r : plugin.items.find(i)) if (r.type() == t && real(r)) return true;
        return plugin.items.find(p.getItemOnCursor()).stream().anyMatch(r -> r.type() == t && real(r));
    }

    private void checkContainer(Inventory inv, String where) {
        if (inv.getHolder(false) instanceof Menu) return;
        Set<MythicType> seen = EnumSet.noneOf(MythicType.class);
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack[] r = plugin.items.visit(inv.getItem(i), s -> {
                MythicItems.Ref ref = plugin.items.read(s);
                if (judge(ref) == CopyJudge.Verdict.FAKE || stillCarried(ref.type()) || !seen.add(ref.type())) { fake(ref, where); return null; }
                MythicState st = plugin.store.state(ref.type());
                st.lastSeen = where;
                if (!st.recovering) { plugin.store.touch(); return s; }
                st.recovering = false;
                st.stamp++;
                plugin.store.save(false);
                return plugin.items.stamp(s, st.stamp);
            });
            if (r != null) inv.setItem(i, r[0]);
        }
    }

    private static String describe(Inventory inv) {
        Location l = inv.getLocation();
        String at = l == null ? "" : " at " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + " in " + l.getWorld().getName();
        return "stored in " + Txt.pretty(inv.getType().name()) + at;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) { checkContainer(e.getInventory(), describe(e.getInventory())); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        InventoryType t = e.getInventory().getType();
        if (t == InventoryType.CRAFTING || t == InventoryType.CREATIVE || t == InventoryType.PLAYER) return;
        scan((Player) e.getPlayer());
        boolean gives = t == InventoryType.WORKBENCH || t == InventoryType.ANVIL || t == InventoryType.ENCHANTING || t == InventoryType.GRINDSTONE
                || t == InventoryType.SMITHING || t == InventoryType.CARTOGRAPHY || t == InventoryType.LOOM || t == InventoryType.STONECUTTER || t == InventoryType.MERCHANT;
        if (!gives) checkContainer(e.getInventory(), describe(e.getInventory()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        scan(e.getPlayer());
        if (!e.getPlayer().hasPermission("lastrite.admin")) return;
        for (MythicState s : plugin.store.states.values())
            if (s.recovering) e.getPlayer().sendMessage(Txt.tag().append(Txt.of(s.type.display + " has not been seen since the last crash. Last seen: " + s.lastSeen, NamedTextColor.RED)));
    }

    // ---- on the ground ----

    private void guardItem(Item item) {
        ItemStack[] changed = plugin.items.visit(item.getItemStack(), s -> {
            MythicItems.Ref r = plugin.items.read(s);
            if (judge(r) == CopyJudge.Verdict.FAKE) { fake(r, "on the ground"); return null; }
            ItemStack c = s.clone();
            c.setAmount(1);
            plugin.items.look(r.type(), c, false);
            return c.equals(s) ? s : c;
        });
        if (changed != null) {
            if (changed[0] == null) { discard(item); return; }
            item.setItemStack(changed[0]);
        }
        List<MythicItems.Ref> refs = plugin.items.find(item.getItemStack());
        if (refs.isEmpty()) return;
        item.setUnlimitedLifetime(true);
        item.setPersistent(true);
        item.setCanMobPickup(false);
        Location l = item.getLocation();
        for (MythicItems.Ref r : refs)
            plugin.store.state(r.type()).lastSeen = "on the ground at " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + " in " + l.getWorld().getName();
        plugin.store.touch();
        // Wait until the game has finished moving the item out of the inventory, then look for a second copy.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!item.isValid()) return;
            for (MythicItems.Ref r : refs) {
                Entity other = onGround.get(r.type());
                if (stillCarried(r.type()) || (other != null && !other.equals(item) && other.isValid())) {
                    fake(r, "extra copy on the ground");
                    discard(item);
                    return;
                }
                onGround.put(r.type(), item);
            }
        }, 2);
    }

    private void discard(Entity e) { removing.add(e.getUniqueId()); e.remove(); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent e) { guardItem(e.getEntity()); }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) { for (Entity x : e.getEntities()) if (x instanceof Item i) guardItem(i); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDespawn(ItemDespawnEvent e) { if (plugin.items.contains(e.getEntity().getItemStack())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemHurt(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Item i)) return;
        Hurt.Source s = Hurt.current();
        if (s != null && s.protectThings) { e.setCancelled(true); return; }
        if (!plugin.items.contains(i.getItemStack())) return;
        switch (e.getCause()) {
            case FIRE, FIRE_TICK, LAVA, VOID, KILL -> { }
            default -> e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent e) {
        Entity x = e.getEntity();
        if (x instanceof Player || removing.remove(x.getUniqueId())) return;
        EntityRemoveEvent.Cause c = e.getCause();
        if (c == EntityRemoveEvent.Cause.UNLOAD || c == EntityRemoveEvent.Cause.PICKUP) return;
        boolean voided = c == EntityRemoveEvent.Cause.OUT_OF_WORLD;
        if (x instanceof Item i) {
            MythicItems.Ref direct = plugin.items.read(i.getItemStack());
            if (direct != null && real(direct)) {
                if (voided) destroyed(direct.type(), "fell into the void");
                else if (c == EntityRemoveEvent.Cause.DEATH) destroyed(direct.type(), "burned away");
                else Txt.admins(Txt.of(direct.type().display + " was removed from the ground by something else (" + c + ")", NamedTextColor.RED));
            } else if (voided) {
                // A shulker box or bundle takes its contents into the void with it. In fire it spills them out instead.
                for (MythicItems.Ref r : plugin.items.find(i.getItemStack())) if (real(r)) destroyed(r.type(), "fell into the void");
            }
            return;
        }
        if (!voided) return;
        List<ItemStack> inside = new ArrayList<>();
        if (x instanceof ItemFrame f) inside.add(f.getItem());
        if (x instanceof LivingEntity l && l.getEquipment() != null) {
            inside.add(l.getEquipment().getItemInMainHand());
            inside.add(l.getEquipment().getItemInOffHand());
        }
        if (x instanceof InventoryHolder h) inside.addAll(Arrays.asList(h.getInventory().getContents()));
        for (ItemStack s : inside) for (MythicItems.Ref r : plugin.items.find(s)) if (real(r)) destroyed(r.type(), "fell into the void");
    }

    @EventHandler(ignoreCancelled = true)
    public void onMobPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player) && plugin.items.contains(e.getItem().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerPickup(EntityPickupItemEvent e) {
        if (!e.isCancelled() && e.getEntity() instanceof Player p && plugin.items.contains(e.getItem().getItemStack()))
            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) scan(p); });
    }

    // ---- wearing out ----

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBreak(PlayerItemBreakEvent e) {
        MythicType t = typeOf(e.getBrokenItem());
        if (t != null) destroyed(t, "was worn out by " + e.getPlayer().getName());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent e) {
        MythicType t = typeOf(e.getItem());
        if (t == null || !(e.getItem().getItemMeta() instanceof Damageable d)) return;
        int max = e.getItem().getType().getMaxDurability();
        int left = max - d.getDamage() - e.getDamage();
        int warn = (int) (max * plugin.cfg.d("rules.durability-warning"));
        if (left > warn || left <= 0 || left % 10 != 0 && left > 10) return;
        e.getPlayer().sendMessage(Txt.tag().append(Txt.name(t)).append(Txt.of(" is about to break forever. " + left + " uses left.", NamedTextColor.RED)));
        e.getPlayer().playSound(e.getPlayer(), Sound.BLOCK_ANVIL_LAND, 0.5f, 0.6f);
    }

    // ---- ways the game would quietly eat a mythic ----

    private boolean any(ItemStack... items) {
        for (ItemStack i : items) if (plugin.items.contains(i)) return true;
        return false;
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) { if (any(e.getInventory().getMatrix())) e.getInventory().setResult(null); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent e) { if (any(e.getInventory().getItem(1))) e.setResult(null); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGrind(PrepareGrindstoneEvent e) {
        ItemStack a = e.getInventory().getItem(0), b = e.getInventory().getItem(1);
        if (a != null && b != null && !a.isEmpty() && !b.isEmpty() && any(a, b)) e.setResult(null);
    }

    @EventHandler
    public void onFuel(FurnaceBurnEvent e) { if (any(e.getFuel())) e.setCancelled(true); }

    @EventHandler
    public void onCrafter(CrafterCraftEvent e) {
        if (e.getBlock().getState(false) instanceof Container c && any(c.getInventory().getContents())) e.setCancelled(true);
    }
}
