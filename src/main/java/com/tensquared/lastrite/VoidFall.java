package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class VoidFall implements Listener {
    private static final String P = "weapons.void-fall.";
    private final LastRite plugin;
    private final Map<UUID, Long> slamUntil = new HashMap<>();

    public VoidFall(LastRite plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void slow(EntityDamageByEntityEvent e) {
        if (Hurt.current() != null || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (e.getDamager() instanceof Player p && e.getEntity() instanceof LivingEntity v && plugin.guardian.holding(p, MythicType.VOID_FALL))
            v.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, plugin.cfg.ticks(P + "passive.slowness-seconds"), plugin.cfg.i(P + "passive.slowness-level") - 1));
    }

    public boolean slam(Player p) {
        slamUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (plugin.cfg.d(P + "enchant-slam.window") * 1000));
        Fx.sound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1, 0.5f);
        Fx.puff(p.getLocation().add(0, 1, 0), Particle.REVERSE_PORTAL, 40, 0.5, 0.1);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSmash(EntityDamageByEntityEvent e) {
        if (Hurt.current() != null || !(e.getDamager() instanceof Player p) || e.getDamageSource().getDamageType() != DamageType.MACE_SMASH) return;
        Long until = slamUntil.get(p.getUniqueId());
        if (until == null || until < System.currentTimeMillis() || plugin.guardian.mainHand(p) != MythicType.VOID_FALL) return;
        slamUntil.remove(p.getUniqueId());
        Hurt.setFinal(e, Hurt.finalBeforeAbsorption(e) * plugin.cfg.d(P + "enchant-slam.multiplier"));
        Fx.sound(e.getEntity().getLocation(), Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2, 0.5f);
        Fx.dust(e.getEntity().getLocation().add(0, 1, 0), 0xA04BFF, 2, 60, 0.8);
    }

    public boolean pull(Player p) {
        Aim.Hit h = Aim.look(p, plugin.cfg.d(P + "void-pull.range"), 0.4);
        if (!h.hit()) { p.sendActionBar(Txt.of("Nothing in range", NamedTextColor.RED)); return false; }
        Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1, 0.6f);
        Fx.line(p.getEyeLocation().subtract(0, 0.3, 0), h.at(), 0.4, l -> Fx.dust(l, 0x7A2BE0, 1, 1, 0.02));
        double speed = plugin.cfg.d(P + "void-pull.speed");
        boolean[] done = new boolean[1];
        Move.repeat(plugin, 40, () -> !done[0] && p.isOnline() && !p.isDead(), t -> {
            Location goal = h.entity() != null && h.entity().isValid() && h.entity().getWorld() == p.getWorld() ? Aim.center(h.entity()) : h.at();
            if (goal.getWorld() != p.getWorld()) { done[0] = true; return; }
            Vector d = goal.toVector().subtract(p.getLocation().add(0, 0.9, 0).toVector());
            if (d.length() < 1.8 || (t > 5 && Move.speed(p).length() < 0.08)) { done[0] = true; return; }
            p.setVelocity(d.normalize().multiply(speed));
            Fx.puff(p.getLocation().add(0, 1, 0), Particle.REVERSE_PORTAL, 4, 0.2, 0.02);
        }, () -> { if (p.isOnline()) p.setVelocity(p.getVelocity().multiply(0.3).setY(0.25)); });
        return true;
    }

    public boolean blackHole(Player p) {
        Location c = p.getLocation().add(0, 1.5, 0);
        double radius = plugin.cfg.d(P + "black-hole.radius"), strength = plugin.cfg.d(P + "black-hole.pull");
        int ticks = plugin.cfg.ticks(P + "black-hole.duration");
        Fx.sound(c, Sound.BLOCK_END_PORTAL_SPAWN, 2, 0.5f);
        Move.repeat(plugin, ticks, () -> true, t -> {
            boolean immune = plugin.guardian.holding(p, MythicType.VOID_FALL);
            for (Entity e : c.getWorld().getNearbyEntities(c, radius, radius, radius)) {
                if (e.equals(p) && immune || e instanceof EnderPearl || e instanceof Display || e instanceof Interaction || e instanceof Hanging || e instanceof Marker) continue;
                if (e instanceof Player && !Hurt.hittable(e)) continue;
                Vector d = c.toVector().subtract(e.getLocation().toVector());
                double dist = d.length();
                if (dist > radius || dist < 0.6) continue;
                e.setVelocity(e.getVelocity().multiply(0.6).add(d.normalize().multiply(strength)));
                if (e instanceof LivingEntity l && !e.equals(p)) plugin.kills.tag(l, p, MythicType.VOID_FALL, "Black Hole");
            }
            Fx.dust(c, 0x0A0014, 4, 12, 0.5);
            for (int i = 0; i < 3; i++) {
                double r = radius * (1 - ((t * 0.04 + i / 3.0) % 1));
                int turn = t;
                Fx.ring(c, r, 24, l -> Fx.dust(l.add(0, Math.sin(turn * 0.2) * 0.5, 0), 0x8A35FF, 1.3f, 1, 0.05));
            }
            if (t % 15 == 0) Fx.sound(c, Sound.BLOCK_BEACON_AMBIENT, 3, 0.5f);
        }, () -> {
            Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 4, 0.5f);
            Hurt.explode(c, plugin.cfg.d(P + "black-hole.power"), plugin.cfg.b(P + "black-hole.break-blocks"),
                    plugin.guardian.holding(p, MythicType.VOID_FALL), new Hurt.Source(p, MythicType.VOID_FALL, "Black Hole"));
        });
        return true;
    }
}
