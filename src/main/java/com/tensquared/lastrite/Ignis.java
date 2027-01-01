package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class Ignis implements Listener {
    private static final String P = "weapons.ignis.";
    private final LastRite plugin;
    private final NamespacedKey arrowKey, flameKey, blastKey;
    private final Set<UUID> explosiveReady = new HashSet<>();

    public Ignis(LastRite plugin) {
        this.plugin = plugin;
        arrowKey = new NamespacedKey(plugin, "ignis_arrow");
        flameKey = new NamespacedKey(plugin, "ignis_flame");
        blastKey = new NamespacedKey(plugin, "ignis_blast");
    }

    public boolean isIgnisArrow(Projectile p) { return p.getPersistentDataContainer().has(arrowKey, PersistentDataType.BYTE); }

    public boolean explosiveReady(Player p) { return explosiveReady.contains(p.getUniqueId()); }

    private void prepare(Player p, AbstractArrow a, ItemStack bow, double speed) {
        var d = a.getPersistentDataContainer();
        d.set(arrowKey, PersistentDataType.BYTE, (byte) 1);
        if (bow.containsEnchantment(Enchantment.FLAME)) d.set(flameKey, PersistentDataType.BYTE, (byte) 1);
        a.setFireTicks(2000);
        if (explosiveReady.remove(p.getUniqueId())) d.set(blastKey, PersistentDataType.DOUBLE, speed);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p && e.getProjectile() instanceof AbstractArrow a && plugin.guardian.typeOf(e.getBow()) == MythicType.IGNIS)
            prepare(p, a, e.getBow(), a.getVelocity().length());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArrowDamage(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof AbstractArrow a && isIgnisArrow(a) && a.getPersistentDataContainer().has(flameKey, PersistentDataType.BYTE))
            e.setDamage(e.getDamage() * plugin.cfg.d(P + "passive.flame-multiplier"));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof AbstractArrow a && isIgnisArrow(a) && a.getShooter() instanceof Player p && e.getEntity() instanceof LivingEntity v)
            plugin.kills.tag(v, p, MythicType.IGNIS, "burned");
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow a) || !(a.getShooter() instanceof Player p)) return;
        Double speed = a.getPersistentDataContainer().get(blastKey, PersistentDataType.DOUBLE);
        if (speed == null) return;
        a.getPersistentDataContainer().remove(blastKey);
        Location at = a.getLocation();
        // One tick later, so the arrow itself lands first.
        Bukkit.getScheduler().runTask(plugin, () -> {
            Hurt.explode(at, DamageMath.explosiveShotPower(speed, plugin.cfg.d(P + "explosive-shot.divisor"), plugin.cfg.d(P + "explosive-shot.max-power")),
                    plugin.cfg.b(P + "explosive-shot.break-blocks"), !plugin.cfg.b(P + "explosions-hurt-user"), new Hurt.Source(p, MythicType.IGNIS, "Explosive Shot"));
            if (a.isValid()) a.remove();
        });
    }

    private int findArrow(Player p) {
        ItemStack off = p.getInventory().getItemInOffHand();
        if (Tag.ITEMS_ARROWS.isTagged(off.getType())) return 40;
        for (int i = 0; i < 36; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s != null && Tag.ITEMS_ARROWS.isTagged(s.getType())) return i;
        }
        return -1;
    }

    private boolean autoShot(Player p, ItemStack bow) {
        boolean creative = p.getGameMode() == GameMode.CREATIVE;
        int slot = findArrow(p);
        if (slot < 0 && !creative) { p.sendActionBar(Txt.of("Out of arrows", NamedTextColor.RED)); return false; }
        ItemStack ammo = slot < 0 ? new ItemStack(Material.ARROW) : p.getInventory().getItem(slot).asQuantity(1);
        boolean free = creative || (bow.containsEnchantment(Enchantment.INFINITY) && ammo.getType() == Material.ARROW);
        Vector v = p.getEyeLocation().getDirection().multiply(plugin.cfg.d(P + "automation.arrow-speed"));
        Class<? extends AbstractArrow> kind = ammo.getType() == Material.SPECTRAL_ARROW ? SpectralArrow.class : Arrow.class;
        AbstractArrow a = p.launchProjectile(kind, v, x -> {
            x.setItemStack(ammo);
            x.setWeapon(bow.clone());
            x.setCritical(true);
            x.setPickupStatus(free ? AbstractArrow.PickupStatus.CREATIVE_ONLY : AbstractArrow.PickupStatus.ALLOWED);
        });
        prepare(p, a, bow, v.length());
        if (!free) {
            ItemStack s = p.getInventory().getItem(slot);
            s.subtract();
            p.getInventory().setItem(slot, s);
        }
        p.damageItemStack(plugin.guardian.mainHand(p) == MythicType.IGNIS ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND, 1);
        Fx.sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1, 1);
        return true;
    }

    public boolean automation(Player p) {
        int ticks = plugin.cfg.ticks(P + "automation.duration"), every = Math.max(1, plugin.cfg.ticks(P + "automation.seconds-per-arrow"));
        Move.repeat(plugin, ticks, () -> p.isOnline() && !p.isDead() && plugin.guardian.holding(p, MythicType.IGNIS), t -> {
            if (t % every == 0) autoShot(p, plugin.guardian.held(p, MythicType.IGNIS));
            Fx.puff(p.getLocation().add(0, 1, 0), Particle.FLAME, 1, 0.4, 0.01);
        }, () -> { });
        return true;
    }

    public boolean explosiveShot(Player p) {
        explosiveReady.add(p.getUniqueId());
        Fx.sound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1, 0.7f);
        p.sendActionBar(Txt.of("Your next arrow explodes", MythicType.IGNIS.color));
        return true;
    }

    public boolean divineFlame(Player p) {
        Aim.Hit h = Aim.look(p, plugin.cfg.d(P + "divine-flame.range"), 0.4);
        ItemStack bow = plugin.guardian.held(p, MythicType.IGNIS);
        Fx.sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
        Fx.line(p.getEyeLocation().add(p.getEyeLocation().getDirection()), h.at(), 0.3, l -> {
            Fx.puff(l, Particle.FLAME, 3, 0.08, 0.01);
            Fx.dust(l, 0xFF5A00, 1.4f, 1, 0.05);
        });
        if (!h.hit()) return true;
        if (h.entity() != null && bow != null) {
            double arrow = DamageMath.arrowDamage(2.0, bow.getEnchantmentLevel(Enchantment.POWER), plugin.cfg.d(P + "automation.arrow-speed"));
            double dmg = DamageMath.divineFlame(arrow, plugin.cfg.d(P + "divine-flame.multiplier"), bow.containsEnchantment(Enchantment.FLAME), plugin.cfg.d(P + "passive.flame-multiplier"));
            Hurt.deal(h.entity(), dmg, DamageType.ARROW, new Hurt.Source(p, MythicType.IGNIS, "Divine Flame"));
            h.entity().setFireTicks(Math.max(h.entity().getFireTicks(), plugin.cfg.ticks(P + "divine-flame.burn-seconds")));
            plugin.kills.tag(h.entity(), p, MythicType.IGNIS, "Divine Flame");
        }
        Hurt.explode(h.at(), plugin.cfg.d(P + "divine-flame.power"), plugin.cfg.b(P + "divine-flame.break-blocks"),
                !plugin.cfg.b(P + "explosions-hurt-user"), new Hurt.Source(p, MythicType.IGNIS, "Divine Flame"));
        return true;
    }
}
