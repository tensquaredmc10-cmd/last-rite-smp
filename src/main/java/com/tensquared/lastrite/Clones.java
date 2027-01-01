package com.tensquared.lastrite;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.*;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.*;

/** Mannequins have no brain of their own, so walking, jumping and attacking are driven from here. */
public final class Clones implements Listener {
    private static final String P = "weapons.doom.hell-answer-to-me.";
    private static final NamespacedKey OWNER = new NamespacedKey("lastrite", "clone_owner");
    private final LastRite plugin;
    private final Set<Mannequin> alive = new HashSet<>();

    public Clones(LastRite plugin) { this.plugin = plugin; }

    public static boolean isClone(Entity e) { return e instanceof Mannequin && e.getPersistentDataContainer().has(OWNER, PersistentDataType.STRING); }

    public static boolean ownedBy(Entity e, Player p) {
        return e instanceof Mannequin && p.getUniqueId().toString().equals(e.getPersistentDataContainer().get(OWNER, PersistentDataType.STRING));
    }

    private List<Player> targets(Player user, double range) {
        return user.getWorld().getPlayers().stream().filter(x -> !x.equals(user) && Hurt.hittable(x) && x.getLocation().distanceSquared(user.getLocation()) <= range * range)
                .sorted(Comparator.comparingDouble(x -> x.getLocation().distanceSquared(user.getLocation()))).toList();
    }

    public boolean summon(Player user) {
        int count = plugin.cfg.i(P + "clones"), ticks = plugin.cfg.ticks(P + "duration");
        ItemStack real = plugin.guardian.held(user, MythicType.DOOM);
        int sharp = real == null ? 0 : real.getEnchantmentLevel(Enchantment.SHARPNESS);
        double damage = plugin.cfg.d(P + "damage") + DamageMath.sharpnessBonus(sharp);
        for (int i = 0; i < count; i++) {
            double side = (i - (count - 1) / 2.0) * 2.2;
            Location l = user.getLocation().add(new Vector(-Math.sin(Math.toRadians(user.getYaw() + 90)), 0, Math.cos(Math.toRadians(user.getYaw() + 90))).multiply(side));
            if (!l.getBlock().isPassable()) l = user.getLocation();
            int index = i;
            Mannequin m = user.getWorld().spawn(l, Mannequin.class, x -> {
                x.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, user.getUniqueId().toString());
                x.setProfile(ResolvableProfile.resolvableProfile(user.getPlayerProfile()));
                x.setDescription(null);
                x.customName(Txt.of(user.getName(), MythicType.DOOM.color));
                x.setPersistent(false);
                x.setImmovable(false);
                EntityEquipment eq = x.getEquipment();
                for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                    eq.setItem(s, user.getInventory().getItem(s).clone());
                eq.setItemInMainHand(plugin.items.display(MythicType.DOOM));
            });
            alive.add(m);
            Fx.dust(l.clone().add(0, 1, 0), 0x3BE05A, 2, 60, 0.6);
            int[] wait = {10};
            Move.repeat(plugin, ticks, () -> m.isValid() && user.isOnline() && !user.isDead() && user.getWorld() == m.getWorld(), t -> {
                List<Player> near = targets(user, plugin.cfg.d(P + "range"));
                if (near.isEmpty()) return;
                drive(m, near.get(Math.min(index, near.size() - 1)), user, damage, wait);
            }, () -> remove(m));
        }
        Fx.sound(user.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 2, 0.5f);
        return true;
    }

    private void drive(Mannequin m, Player target, Player user, double damage, int[] wait) {
        Location at = m.getLocation(), to = target.getLocation();
        Vector d = to.toVector().subtract(at.toVector());
        double flat = Math.hypot(d.getX(), d.getZ());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
        m.setRotation(yaw, (float) Math.clamp(-Math.toDegrees(Math.atan2(d.getY(), Math.max(0.1, flat))), -60, 60));
        m.setBodyYaw(yaw);
        double reach = plugin.cfg.d(P + "reach");
        if (flat > 1.8) {
            double speed = plugin.cfg.d(P + "speed");
            Vector v = new Vector(d.getX() / flat * speed, m.getVelocity().getY(), d.getZ() / flat * speed);
            Location ahead = at.clone().add(d.getX() / flat * 0.8, 0.1, d.getZ() / flat * 0.8);
            boolean wall = !ahead.getBlock().isPassable();
            if (m.isOnGround() && (wall || d.getY() > 1.2 && flat < 4)) v.setY(0.46);
            if (m.isInWater()) v.setY(0.15);
            m.setVelocity(v);
            // Stuck behind something: step through the shadows to keep hunting.
            if (wall && !ahead.clone().add(0, 1.1, 0).getBlock().isPassable() && m.getTicksLived() % 30 == 0 || Math.abs(d.getY()) > 6 && m.getTicksLived() % 40 == 0) {
                Location behind = to.clone().subtract(to.getDirection().setY(0).multiply(1.5));
                if (!behind.getBlock().isPassable() || !behind.clone().add(0, 1, 0).getBlock().isPassable()) behind = to;
                Fx.dust(at.clone().add(0, 1, 0), 0x3BE05A, 1.5f, 30, 0.4);
                m.teleport(behind);
            }
        }
        if (--wait[0] > 0 || d.length() > reach || !m.hasLineOfSight(target)) return;
        wait[0] = Math.max(1, plugin.cfg.ticks(P + "seconds-per-hit"));
        m.swingMainHand();
        Hurt.deal(target, damage, DamageType.PLAYER_ATTACK, new Hurt.Source(user, MythicType.DOOM, "Hell, Answer to Me").respectIFrames().direct(m));
    }

    private void remove(Mannequin m) {
        alive.remove(m);
        if (!m.isValid()) return;
        Fx.dust(m.getLocation().add(0, 1, 0), 0x1C6B2A, 2, 40, 0.5);
        m.remove();
    }

    public void removeAll() { for (Mannequin m : List.copyOf(alive)) remove(m); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void unkillable(EntityDamageEvent e) {
        if (!isClone(e.getEntity())) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) { e.getEntity().remove(); return; }
        e.setDamage(0);
    }

    @EventHandler
    public void noTaking(PlayerInteractEntityEvent e) { if (isClone(e.getRightClicked())) e.setCancelled(true); }
}
