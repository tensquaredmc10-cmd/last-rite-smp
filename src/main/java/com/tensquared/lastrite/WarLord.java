package com.tensquared.lastrite;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class WarLord implements Listener {
    private static final String P = "weapons.war-lord.";
    private final LastRite plugin;

    public WarLord(LastRite plugin) { this.plugin = plugin; }

    public double multiplier(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.ARMOR), t = p.getAttribute(Attribute.ARMOR_TOUGHNESS);
        return DamageMath.warLordMultiplier(p.getHealth(), a == null ? 0 : a.getValue(), t == null ? 0 : t.getValue(),
                plugin.cfg.d(P + "passive.divisor"), plugin.cfg.d(P + "passive.minimum"));
    }

    private boolean ownHit(EntityDamageByEntityEvent e) {
        return Hurt.current() == null && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && e.getDamager() instanceof Player p && plugin.guardian.mainHand(p) == MythicType.WAR_LORD;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void passive(EntityDamageByEntityEvent e) { if (ownHit(e)) e.setDamage(e.getDamage() * multiplier((Player) e.getDamager())); }

    public boolean ironMan(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, plugin.cfg.ticks(P + "i-am-iron-man.duration"), plugin.cfg.i(P + "i-am-iron-man.resistance-level") - 1));
        Fx.sound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 2, 0.5f);
        Fx.puff(p.getLocation().add(0, 1, 0), Particle.ENCHANTED_HIT, 40, 0.5, 0.2);
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void executor(EntityDamageByEntityEvent e) {
        if (!ownHit(e) || !(e.getEntity() instanceof LivingEntity v)) return;
        Player p = (Player) e.getDamager();
        if (!(v instanceof Player) && !plugin.cfg.b(P + "executor.works-on-mobs")) return;
        double limit = plugin.cfg.d(P + "executor.health"), left = v.getHealth() - e.getFinalDamage();
        if (left <= 0 || left > limit || !plugin.abilities.ready(p, Ability.EXECUTOR)) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (v.isDead() || !v.isValid() || v.getHealth() > limit || !plugin.abilities.ready(p, Ability.EXECUTOR)) return;
            Hurt.pierce(v, 100_000, new Hurt.Source(p, MythicType.WAR_LORD, "Executor"));
            // A totem saves them, and then the cooldown is not spent.
            if (!v.isDead()) return;
            plugin.abilities.startCooldown(Ability.EXECUTOR);
            Fx.sound(v.getLocation(), Sound.ENTITY_IRON_GOLEM_DEATH, 1.5f, 0.6f);
            Fx.dust(v.getLocation().add(0, 1, 0), 0x8A0F14, 2, 50, 0.5);
        });
    }

    public boolean smash(Player p) {
        ItemStack axe = plugin.guardian.held(p, MythicType.WAR_LORD);
        int sharp = axe == null ? 0 : axe.getEnchantmentLevel(Enchantment.SHARPNESS);
        PotionEffect str = p.getPotionEffect(PotionEffectType.STRENGTH);
        double dmg = DamageMath.axeSmash(plugin.cfg.d(P + "axe-smash.damage"), DamageMath.sharpnessBonus(sharp),
                DamageMath.strengthBonus(str == null ? 0 : str.getAmplifier() + 1), multiplier(p));
        double radius = plugin.cfg.d(P + "axe-smash.radius");
        for (LivingEntity v : Hurt.near(p.getLocation(), radius, p)) {
            Hurt.deal(v, dmg, DamageType.PLAYER_ATTACK, new Hurt.Source(p, MythicType.WAR_LORD, "Axe Smash!").max(plugin.cfg.d(P + "axe-smash.max-damage")).noKnockback());
            if (v.isDead()) continue;
            Move.launchUp(v, plugin.cfg.d(P + "axe-smash.launch-height"));
            plugin.kills.tag(v, p, MythicType.WAR_LORD, "Axe Smash!");
        }
        Location l = p.getLocation();
        Fx.sound(l, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2, 0.6f);
        Fx.puff(l, Particle.EXPLOSION, 6, 1.5, 0);
        for (double r = 1; r <= radius; r++) Fx.ring(l.clone().add(0, 0.2, 0), r, 20, x -> Fx.dust(x, 0x9A1B22, 1.6f, 1, 0.05));
        return true;
    }
}
