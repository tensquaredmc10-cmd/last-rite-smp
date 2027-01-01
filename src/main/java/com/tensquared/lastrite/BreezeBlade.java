package com.tensquared.lastrite;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

public final class BreezeBlade implements Listener {
    private static final String P = "weapons.breeze-blade.";
    private final LastRite plugin;
    private final Set<UUID> canAirDash = new HashSet<>();
    private final Set<UUID> trapped = new HashSet<>();

    public BreezeBlade(LastRite plugin) { this.plugin = plugin; }

    @EventHandler(ignoreCancelled = true)
    public void windwalker(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p && plugin.guardian.holding(p, MythicType.BREEZE_BLADE))
            e.setCancelled(true);
    }

    public boolean dash(Player p) {
        Move.dash(plugin, p, p.getEyeLocation().getDirection(), plugin.cfg.d(P + "windy-dash.distance"), plugin.cfg.d(P + "windy-dash.speed"));
        wind(p);
        return true;
    }

    private void wind(Player p) {
        Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1, 1.2f);
        Fx.puff(p.getLocation().add(0, 1, 0), Particle.GUST, 1, 0, 0);
        Fx.puff(p.getLocation().add(0, 1, 0), Particle.CLOUD, 20, 0.4, 0.05);
    }

    public boolean canAirDash(Player p) { return canAirDash.contains(p.getUniqueId()); }

    public boolean fly(Player p) {
        Move.launchUp(p, plugin.cfg.d(P + "he-can-fly.height"));
        p.setFallDistance(0);
        wind(p);
        UUID id = p.getUniqueId();
        canAirDash.add(id);
        // The second press works until the player lands.
        Move.repeat(plugin, 200, () -> canAirDash.contains(id) && p.isOnline() && !p.isDead(), t -> {
            if (t > 8 && p.isOnGround()) canAirDash.remove(id);
        }, () -> canAirDash.remove(id));
        return true;
    }

    public void airDash(Player p) {
        canAirDash.remove(p.getUniqueId());
        Move.dash(plugin, p, p.getEyeLocation().getDirection(), plugin.cfg.d(P + "he-can-fly.dash-distance"), plugin.cfg.d(P + "windy-dash.speed"));
        wind(p);
    }

    public boolean tornado(Player p) {
        Location c = p.getLocation();
        double radius = plugin.cfg.d(P + "tornado.radius"), height = plugin.cfg.d(P + "tornado.height");
        int ticks = plugin.cfg.ticks(P + "tornado.duration");
        Map<LivingEntity, Double> caught = new HashMap<>();
        for (LivingEntity e : Hurt.near(c, radius, plugin.guardian.holding(p, MythicType.BREEZE_BLADE) ? p : null)) {
            caught.put(e, Math.atan2(e.getLocation().getZ() - c.getZ(), e.getLocation().getX() - c.getX()));
            trapped.add(e.getUniqueId());
            // Levitation stops the server from kicking lifted players for flying.
            e.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, ticks, 0, true, false, false));
        }
        Fx.sound(c, Sound.ENTITY_BREEZE_WIND_BURST, 2, 0.6f);
        Runnable[] finish = new Runnable[1];
        finish[0] = () -> {
            for (LivingEntity e : caught.keySet()) {
                if (!trapped.remove(e.getUniqueId()) || e.isDead()) continue;
                e.removePotionEffect(PotionEffectType.LEVITATION);
                e.setVelocity(new Vector(0, -0.1, 0));
                e.setFallDistance(0);
                if (!e.equals(p)) plugin.kills.tag(e, p, MythicType.BREEZE_BLADE, "Tornado");
            }
        };
        Move.repeat(plugin, ticks, () -> true, t -> {
            double f = (t + 1.0) / ticks;
            for (Map.Entry<LivingEntity, Double> en : caught.entrySet()) {
                LivingEntity e = en.getKey();
                if (!trapped.contains(e.getUniqueId())) continue;
                if (e.isDead() || !e.isValid() || e.getWorld() != c.getWorld()) { trapped.remove(e.getUniqueId()); continue; }
                double a = en.getValue() + t * 0.25, r = 1.5 + 2.5 * f;
                Move.pullTo(e, c.toVector().add(new Vector(Math.cos(a) * r, height * Math.min(1, f * 1.1), Math.sin(a) * r)), 0.35, 1.4);
                e.setFallDistance(0);
            }
            for (int i = 0; i < 14; i++) {
                double h = height * i / 14.0, a = t * 0.5 + i * 0.9, r = 1 + h * 0.3;
                Location l = c.clone().add(Math.cos(a) * r, h, Math.sin(a) * r);
                Fx.puff(l, Particle.CLOUD, 1, 0.05, 0);
                if (i % 4 == 0) Fx.puff(l, Particle.SMALL_GUST, 1, 0, 0);
            }
            if (t % 10 == 0) Fx.sound(c, Sound.ENTITY_BREEZE_WHIRL, 2, 0.8f);
        }, finish[0]);
        return true;
    }

    /** A pearl, chorus fruit or any other teleport gets you out. */
    @EventHandler(ignoreCancelled = true)
    public void escape(PlayerTeleportEvent e) {
        if (trapped.remove(e.getPlayer().getUniqueId())) e.getPlayer().removePotionEffect(PotionEffectType.LEVITATION);
    }
}
