package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

public final class Thunder implements Listener {
    private static final String P = "weapons.thunder.";
    private final LastRite plugin;
    private final Map<UUID, Flight> flights = new HashMap<>();

    public Thunder(LastRite plugin) { this.plugin = plugin; }

    /**
     * The real item never leaves the thrower's inventory. It is only hidden and locked there, and a model flies instead.
     * So nobody can steal it, logging out returns it, and dying drops it at the body.
     */
    private final class Flight {
        final Player user;
        final ItemDisplay model;
        Location pos;
        Vector dir;
        double speed;
        double travelled;
        boolean returning, stuck;
        final Set<UUID> hit = new HashSet<>();

        Flight(Player p) {
            user = p;
            pos = p.getEyeLocation();
            dir = pos.getDirection();
            speed = plugin.cfg.d(P + "mjolnir.throw-speed") + Math.max(0, Move.speed(p).dot(dir));
            model = p.getWorld().spawn(pos, ItemDisplay.class, d -> {
                d.setItemStack(plugin.items.display(MythicType.THUNDER));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setPersistent(false);
                d.setTeleportDuration(1);
                d.setViewRange(3);
                d.setBrightness(new Display.Brightness(15, 15));
            });
            aim();
        }

        void aim() {
            // Item models point up and right at 45 degrees. Turn that line into the flight direction.
            Quaternionf q = new Quaternionf().rotationTo(new Vector3f(1, 1, 0).normalize(), new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ()).normalize());
            model.setTransformation(new Transformation(new Vector3f(), q, new Vector3f(1.6f), new Quaternionf(new AxisAngle4f())));
        }

        void recall() {
            returning = true;
            stuck = false;
            speed = plugin.cfg.d(P + "mjolnir.throw-speed");
            hit.clear();
            Fx.sound(user.getLocation(), Sound.ITEM_TRIDENT_RETURN, 1, 0.8f);
        }

        /** Returns true when the flight is over. */
        boolean tick() {
            if (!user.isOnline() || user.isDead() || user.getWorld() != pos.getWorld() || !model.isValid()) return true;
            if (stuck) {
                if (user.getTicksLived() % 4 == 0) Fx.puff(pos, Particle.ELECTRIC_SPARK, 3, 0.3, 0.05);
                return false;
            }
            if (returning) {
                Vector to = user.getLocation().add(0, 1.1, 0).toVector().subtract(pos.toVector());
                if (to.length() <= Math.max(1.2, speed)) { sweep(to.length()); return true; }
                dir = to.normalize();
            }
            sweep(speed);
            speed = Math.min(plugin.cfg.d(P + "mjolnir.top-speed"), speed + plugin.cfg.d(P + "mjolnir.acceleration"));
            aim();
            model.teleport(new Location(pos.getWorld(), pos.getX(), pos.getY(), pos.getZ(), 0, 0));
            Fx.puff(pos, Particle.ELECTRIC_SPARK, 6, 0.15, 0.05);
            if (!returning && travelled >= plugin.cfg.d(P + "mjolnir.range")) recall();
            return false;
        }

        void sweep(double length) {
            if (length < 0.01) return;
            World w = pos.getWorld();
            if (!returning) {
                Location end = pos.clone().add(dir.clone().multiply(length));
                if (!w.isChunkLoaded(end.getBlockX() >> 4, end.getBlockZ() >> 4)) { recall(); return; }
                RayTraceResult b = w.rayTraceBlocks(pos, dir, length, FluidCollisionMode.NEVER, true);
                if (b != null) {
                    length = b.getHitPosition().distance(pos.toVector());
                    stuck = true;
                    Fx.sound(b.getHitPosition().toLocation(w), Sound.ITEM_TRIDENT_HIT_GROUND, 1.5f, 0.7f);
                }
            }
            double amount = DamageMath.speedDamage(speed, plugin.cfg.d(P + "mjolnir.throw-speed"), plugin.cfg.d(P + "mjolnir.full-speed"),
                    plugin.cfg.d(P + "mjolnir.min-damage"), plugin.cfg.d(P + "mjolnir.max-damage"));
            Location from = pos.clone();
            for (int i = 0; i < 30; i++) {
                RayTraceResult r = length < 0.01 ? null : w.rayTraceEntities(from, dir, length, 0.6,
                        e -> !e.equals(user) && !hit.contains(e.getUniqueId()) && Hurt.hittable(e) && !Clones.ownedBy(e, user));
                if (r == null || !(r.getHitEntity() instanceof LivingEntity v)) break;
                hit.add(v.getUniqueId());
                Hurt.deal(v, amount, DamageType.TRIDENT, new Hurt.Source(user, MythicType.THUNDER, "Mjolnir"));
                Fx.sound(v.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.5f, 1.6f);
            }
            pos.add(dir.clone().multiply(Math.max(0, stuck ? length - 0.2 : length)));
            travelled += length;
            if (stuck) model.teleport(new Location(w, pos.getX(), pos.getY(), pos.getZ(), 0, 0));
        }
    }

    public boolean inFlight(Player p) { return flights.containsKey(p.getUniqueId()); }

    public void mjolnir(Player p) {
        Flight f = flights.get(p.getUniqueId());
        if (f != null) { if (!f.returning) f.recall(); return; }
        flights.put(p.getUniqueId(), new Flight(p));
        plugin.guardian.scan(p);
        Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1, 0.7f);
    }

    public void tick() {
        for (Iterator<Map.Entry<UUID, Flight>> it = flights.entrySet().iterator(); it.hasNext(); ) {
            Flight f = it.next().getValue();
            if (!f.tick()) continue;
            it.remove();
            f.model.remove();
            if (!f.user.isOnline() || f.user.isDead()) continue;
            plugin.guardian.scan(f.user);
            plugin.abilities.startCooldown(Ability.MJOLNIR);
            Fx.sound(f.user.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1, 1.2f);
        }
    }

    public void end(Player p) {
        Flight f = flights.remove(p.getUniqueId());
        if (f == null) return;
        f.model.remove();
        plugin.abilities.startCooldown(Ability.MJOLNIR);
        for (ItemStack i : p.getInventory().getContents())
            if (plugin.guardian.typeOf(i) == MythicType.THUNDER) plugin.items.look(MythicType.THUNDER, i, false);
    }

    public void endAll() { for (Flight f : List.copyOf(flights.values())) end(f.user); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        end(e.getEntity());
        for (ItemStack i : e.getDrops()) if (plugin.guardian.typeOf(i) == MythicType.THUNDER) plugin.items.look(MythicType.THUNDER, i, false);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) { end(e.getPlayer()); }

    private boolean lockedItem(Player p, ItemStack i) { return inFlight(p) && plugin.guardian.typeOf(i) == MythicType.THUNDER; }

    @EventHandler(priority = EventPriority.LOW)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !inFlight(p)) return;
        ItemStack hot = e.getHotbarButton() >= 0 ? p.getInventory().getItem(e.getHotbarButton()) : null;
        ItemStack off = e.getClick() == org.bukkit.event.inventory.ClickType.SWAP_OFFHAND ? p.getInventory().getItemInOffHand() : null;
        if (lockedItem(p, e.getCurrentItem()) || lockedItem(p, e.getCursor()) || lockedItem(p, hot) || lockedItem(p, off)) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player p && lockedItem(p, e.getOldCursor())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrop(PlayerDropItemEvent e) { if (lockedItem(e.getPlayer(), e.getItemDrop().getItemStack())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOW)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (lockedItem(e.getPlayer(), e.getMainHandItem()) || lockedItem(e.getPlayer(), e.getOffHandItem())) e.setCancelled(true);
    }

    /** An empty hand does not hit like a spear. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent e) {
        if (Hurt.current() == null && e.getDamager() instanceof Player p && inFlight(p) && plugin.guardian.mainHand(p) == MythicType.THUNDER) e.setDamage(1);
    }

    // ---- lightning ----

    private void bolt(Location l) { l.getWorld().strikeLightningEffect(l); }

    public boolean worthyOne(Player p) {
        Aim.Hit h = Aim.look(p, plugin.cfg.d(P + "worthy-one.range"), 0.5);
        if (!h.hit()) { p.sendActionBar(Txt.of("Nothing in range", NamedTextColor.RED)); return false; }
        bolt(h.at());
        double dmg = plugin.cfg.d(P + "worthy-one.damage");
        Set<LivingEntity> hit = new LinkedHashSet<>();
        if (h.entity() != null) hit.add(h.entity());
        hit.addAll(Hurt.near(h.at(), plugin.cfg.d(P + "worthy-one.splash"), p));
        for (LivingEntity e : hit) Hurt.pierce(e, dmg, new Hurt.Source(p, MythicType.THUNDER, "Worthy One"));
        return true;
    }

    public boolean godOfThunder(Player p) {
        Aim.Hit h = Aim.look(p, plugin.cfg.d(P + "god-of-thunder.range"), 1.2);
        LivingEntity v = h.entity();
        if (v == null) { p.sendActionBar(Txt.of("No target to lock on to", NamedTextColor.RED)); return false; }
        v.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 40, 0, true, false, false));
        Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1, 0.8f);
        double speed = plugin.cfg.d(P + "god-of-thunder.speed");
        boolean[] done = new boolean[1];
        Move.repeat(plugin, 50, () -> !done[0] && p.isOnline() && !p.isDead() && v.isValid() && !v.isDead() && v.getWorld() == p.getWorld(), t -> {
            Vector d = Aim.center(v).toVector().subtract(p.getLocation().add(0, 0.9, 0).toVector());
            p.setFallDistance(0);
            if (d.length() > 2.2) {
                p.setVelocity(d.normalize().multiply(speed));
                Fx.puff(p.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 15, 0.4, 0.1);
                return;
            }
            done[0] = true;
            p.setVelocity(new Vector(0, 0.2, 0));
            v.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, plugin.cfg.ticks(P + "god-of-thunder.slowness-seconds"), plugin.cfg.i(P + "god-of-thunder.slowness-level") - 1));
            storm(p, p.getLocation(), plugin.cfg.d(P + "god-of-thunder.radius"), plugin.cfg.d(P + "god-of-thunder.damage"),
                    plugin.cfg.d(P + "god-of-thunder.ignore-armor"), "God of Thunder", v);
        }, () -> { });
        return true;
    }

    private void storm(Player p, Location c, double radius, double damage, double ignore, String label, LivingEntity also) {
        Set<LivingEntity> hit = new LinkedHashSet<>(Hurt.near(c, radius, p));
        if (also != null) hit.add(also);
        Fx.ring(c, Math.min(3, radius), 3, this::bolt);
        for (LivingEntity e : hit) {
            bolt(e.getLocation());
            Hurt.deal(e, damage, DamageType.LIGHTNING_BOLT, new Hurt.Source(p, MythicType.THUNDER, label).ignoreArmor(ignore).noKnockback());
        }
    }

    public boolean odinForce(Player p) {
        int ticks = plugin.cfg.ticks(P + "odin-force.duration");
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, plugin.cfg.i(P + "odin-force.speed-level") - 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, plugin.cfg.i(P + "odin-force.strength-level") - 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, ticks, plugin.cfg.i(P + "odin-force.resistance-level") - 1));
        Fx.sound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 3, 0.6f);
        Move.repeat(plugin, ticks, () -> p.isOnline() && !p.isDead(), t -> {
            Fx.puff(p.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 6, 0.6, 0.2);
            if (t % 20 != 0) return;
            double dmg = plugin.cfg.d(P + "odin-force.damage"), ignore = plugin.cfg.d(P + "odin-force.ignore-armor");
            storm(p, p.getLocation(), plugin.cfg.d(P + "odin-force.radius"), dmg, ignore, "Odin Force", null);
            if (!plugin.guardian.holding(p, MythicType.THUNDER))
                Hurt.deal(p, dmg, DamageType.LIGHTNING_BOLT, new Hurt.Source(p, MythicType.THUNDER, "Odin Force").ignoreArmor(ignore).noKnockback());
        }, () -> { });
        return true;
    }
}
