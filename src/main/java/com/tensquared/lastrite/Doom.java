package com.tensquared.lastrite;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

public final class Doom implements Listener {
    private static final String P = "weapons.doom.";
    private final LastRite plugin;
    private Incursion incursion;

    public Doom(LastRite plugin) { this.plugin = plugin; }

    // ---- After Hit and exploding hits ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (Hurt.current() != null || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || e.getFinalDamage() <= 0) return;
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity v) || plugin.guardian.mainHand(p) != MythicType.DOOM) return;
        double damage = e.getDamage();
        boolean mine = incursion != null && incursion.user.equals(p);
        if (mine && incursion.crashed) return;
        // Next tick, so the first hit is fully finished. No cooldown, no attack, and it cannot start itself.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!v.isValid() || v.isDead()) return;
            if (mine) Hurt.explode(Aim.center(v), DamageMath.doomsdayHitPower(damage, plugin.cfg.d(P + "doomsday.hit-power-divisor")), false, true,
                    new Hurt.Source(p, MythicType.DOOM, "Doomsday").protectThings());
            else {
                Hurt.deal(v, damage, DamageType.PLAYER_ATTACK, new Hurt.Source(p, MythicType.DOOM, "After Hit").noKnockback());
                Fx.dust(v.getLocation().add(0, 1, 0), 0x3BE05A, 1.2f, 12, 0.3);
            }
        });
    }

    public boolean beam(Player p) {
        Aim.Hit h = Aim.look(p, plugin.cfg.d(P + "doom-beam.range"), 0.4);
        Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1, 1.5f);
        Fx.line(p.getEyeLocation().subtract(0, 0.25, 0), h.at(), 0.2, l -> Fx.dust(l, 0x2BFF55, 1.6f, 2, 0.04));
        if (h.entity() != null) Hurt.pierce(h.entity(), plugin.cfg.d(P + "doom-beam.damage"), new Hurt.Source(p, MythicType.DOOM, "Doom"));
        return true;
    }

    // ---- Doomsday ----

    public boolean running() { return incursion != null; }

    public boolean doomsday(Player p) {
        if (incursion != null) { p.sendActionBar(Txt.of("A Doomsday is already happening", NamedTextColor.RED)); return false; }
        incursion = new Incursion(p);
        return true;
    }

    public void tick() { if (incursion != null && incursion.tick()) incursion = null; }

    public void cancel(String why) {
        if (incursion == null) return;
        incursion.stop(why);
        incursion = null;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) { lost(e.getEntity(), "fell"); }

    @EventHandler(priority = EventPriority.LOW)
    public void onQuit(PlayerQuitEvent e) { lost(e.getPlayer(), "left"); }

    private void lost(Player p, String how) {
        if (incursion == null || !incursion.user.equals(p)) return;
        cancel(incursion.crashed ? null : p.getName() + " " + how + ". The incursion is cancelled.");
    }

    private final class Incursion {
        final Player user;
        final Location at;
        final int appear = plugin.cfg.ticks(P + "doomsday.planet-after"), crash = plugin.cfg.ticks(P + "doomsday.crash-after"),
                after = plugin.cfg.ticks(P + "doomsday.final-duration");
        final double height = plugin.cfg.d(P + "doomsday.planet-height");
        final float size = (float) plugin.cfg.d(P + "doomsday.planet-size");
        BossBar bar;
        ItemDisplay planet;
        boolean crashed;
        int t;

        Incursion(Player p) {
            user = p;
            at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
            effects(crash, "doomsday.first");
            at.getWorld().addPluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, plugin);
            Fx.sound(at, Sound.ENTITY_WITHER_SPAWN, 4, 0.5f);
            Txt.broadcast(Txt.of(p.getName() + " has called Doomsday.", MythicType.DOOM.color));
        }

        void effects(int ticks, String path) {
            give(PotionEffectType.STRENGTH, ticks, plugin.cfg.i(P + path + ".strength-level"));
            give(PotionEffectType.SPEED, ticks, plugin.cfg.i(P + path + ".speed-level"));
            give(PotionEffectType.RESISTANCE, ticks, plugin.cfg.i(P + path + ".resistance-level"));
        }

        void give(PotionEffectType type, int ticks, int level) {
            user.removePotionEffect(type);
            if (level > 0) user.addPotionEffect(new PotionEffect(type, ticks, level - 1));
        }

        double planetY() {
            int fall = plugin.cfg.ticks(P + "doomsday.fall-seconds"), left = crash - t;
            double f = left >= fall ? 1 : Math.max(0, (double) left / fall);
            return at.getY() + height * f * f;
        }

        void movePlanet() {
            if (planet == null || !planet.isValid()) {
                planet = at.getWorld().spawn(at.clone().add(0, planetY() - at.getY(), 0), ItemDisplay.class, d -> {
                    ItemStack s = new ItemStack(Material.MAGMA_BLOCK);
                    if (plugin.cfg.b("resource-pack.enabled")) {
                        var m = s.getItemMeta();
                        m.setItemModel(new NamespacedKey("lastrite", "doomsday_planet"));
                        s.setItemMeta(m);
                    }
                    d.setItemStack(s);
                    d.setPersistent(false);
                    d.setViewRange(20);
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setTeleportDuration(2);
                    d.setInterpolationDuration(20);
                });
            }
            Location l = at.clone();
            l.setY(planetY());
            planet.teleport(l);
            if (t % 20 == 0) {
                planet.setInterpolationDelay(0);
                planet.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(t * 0.6)).rotateX(0.3f), new Vector3f(size), new Quaternionf()));
            }
        }

        boolean tick() {
            t++;
            if (!crashed) {
                if (t >= appear) {
                    if (bar == null) {
                        bar = BossBar.bossBar(Txt.of("Doomsday", MythicType.DOOM.color), 1, BossBar.Color.GREEN, BossBar.Overlay.NOTCHED_20);
                        Txt.broadcast(Txt.of("A dying world appears above " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + " in " + at.getWorld().getName() + ".", NamedTextColor.RED));
                        for (Player p : Bukkit.getOnlinePlayers()) {
                            p.showTitle(Title.title(Txt.of("DOOMSDAY", MythicType.DOOM.color), Txt.gray("A world is falling")));
                            p.playSound(p, Sound.ENTITY_ENDER_DRAGON_GROWL, 1, 0.5f);
                        }
                    }
                    int left = Math.max(0, crash - t);
                    if (t % 20 == 0) {
                        bar.name(Txt.of("Doomsday in " + Txt.time(left / 20), MythicType.DOOM.color));
                        for (Player p : Bukkit.getOnlinePlayers()) { p.showBossBar(bar); if (left <= 200) p.playSound(p, Sound.BLOCK_BELL_USE, 1, 0.5f); }
                    }
                    bar.progress(Math.clamp((float) left / (crash - appear), 0f, 1f));
                    movePlanet();
                }
                if (t >= crash) impact();
                return false;
            }
            if (t < crash + after) return false;
            stop(null);
            return true;
        }

        void impact() {
            crashed = true;
            clearSky();
            World w = at.getWorld();
            Location c = at.clone().add(0, 1, 0);
            Fx.puff(c, Particle.EXPLOSION_EMITTER, 30, 8, 0);
            for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, Sound.ENTITY_GENERIC_EXPLODE, 2, 0.5f);
            w.strikeLightningEffect(c);
            Move.repeat(plugin, 40, () -> true, k -> {
                double r = k * 1.2;
                Fx.ring(c, r, (int) (24 + r * 3), l -> {
                    Fx.dust(l, 0x46FF6A, 3, 1, 0.1);
                    if (k % 3 == 0) Fx.puff(l, Particle.LARGE_SMOKE, 1, 0.2, 0.02);
                });
            }, () -> { });
            debris(c);
            Hurt.explode(c, plugin.cfg.d(P + "doomsday.crash-power"), false, true, new Hurt.Source(user, MythicType.DOOM, "Doomsday").protectThings());
            effects(after, "doomsday.final");
            user.sendMessage(Txt.tag().append(Txt.of("The world has ended. You have " + after / 20 + " seconds.", MythicType.DOOM.color)));
        }

        void debris(Location c) {
            Material[] kinds = {Material.MAGMA_BLOCK, Material.CRYING_OBSIDIAN, Material.BLACKSTONE, Material.VERDANT_FROGLIGHT};
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 40; i++) {
                Material m = kinds[i % kinds.length];
                float s = 0.6f + r.nextFloat() * 1.6f;
                BlockDisplay b = c.getWorld().spawn(c, BlockDisplay.class, d -> {
                    d.setBlock(m.createBlockData());
                    d.setPersistent(false);
                    d.setTeleportDuration(1);
                    d.setViewRange(4);
                    d.setTransformation(new Transformation(new Vector3f(-s / 2), new Quaternionf().rotateXYZ(r.nextFloat() * 6, r.nextFloat() * 6, 0), new Vector3f(s), new Quaternionf()));
                });
                double a = r.nextDouble() * Math.PI * 2, sp = 0.4 + r.nextDouble() * 1.1;
                Vector v = new Vector(Math.cos(a) * sp, 0.7 + r.nextDouble() * 0.9, Math.sin(a) * sp);
                Move.repeat(plugin, 60, b::isValid, k -> { b.teleport(b.getLocation().add(v)); v.setY(v.getY() - 0.06); }, b::remove);
            }
        }

        void clearSky() {
            if (planet != null) planet.remove();
            planet = null;
            if (bar != null) for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
            bar = null;
        }

        void stop(String why) {
            clearSky();
            at.getWorld().removePluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, plugin);
            user.removePotionEffect(PotionEffectType.STRENGTH);
            user.removePotionEffect(PotionEffectType.SPEED);
            user.removePotionEffect(PotionEffectType.RESISTANCE);
            if (why != null) Txt.broadcast(Txt.of(why, NamedTextColor.GREEN));
        }
    }
}
