package com.tensquared.lastrite;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Combat tag, damage caps for abilities, and the crystal and anchor rule. */
public final class Combat implements Listener {
    private final LastRite plugin;
    private final Map<UUID, Long> tagged = new HashMap<>();

    public Combat(LastRite plugin) { this.plugin = plugin; }

    public boolean isTagged(Player p) { return tagged.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    private void tag(Player p) {
        if (!isTagged(p)) p.sendMessage(Txt.tag().append(Txt.of("You are in combat. Logging out will kill you.", NamedTextColor.RED)));
        tagged.put(p.getUniqueId(), System.currentTimeMillis() + (long) (plugin.cfg.d("combat-tag.seconds") * 1000));
    }

    public void tick() {
        tagged.entrySet().removeIf(e -> {
            if (e.getValue() > System.currentTimeMillis()) return false;
            Player p = plugin.getServer().getPlayer(e.getKey());
            if (p != null) p.sendMessage(Txt.tag().append(Txt.of("You are no longer in combat.", NamedTextColor.GREEN)));
            return true;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        if (!plugin.cfg.b("combat-tag.enabled") || !(e.getEntity() instanceof Player v)) return;
        Player a = null;
        if (Hurt.current() != null) a = Hurt.current().user;
        else if (e.getDamager() instanceof Player p) a = p;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p) a = p;
        else if (e.getDamageSource().getCausingEntity() instanceof Player p) a = p;
        if (a == null || a.equals(v)) return;
        tag(a);
        tag(v);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        boolean in = isTagged(p);
        tagged.remove(p.getUniqueId());
        if (!in || p.isDead() || plugin.getServer().isStopping()) return;
        PlayerQuitEvent.QuitReason r = e.getReason();
        if (r == PlayerQuitEvent.QuitReason.DISCONNECTED || r == PlayerQuitEvent.QuitReason.TIMED_OUT && plugin.cfg.b("combat-tag.kill-on-lost-connection")) {
            Txt.broadcast(Txt.of(p.getName() + " logged out during combat.", NamedTextColor.RED));
            p.setHealth(0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) { tagged.remove(e.getEntity().getUniqueId()); }

    // ---- crystals and anchors ----

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onExplosive(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player) || Hurt.current() != null) return;
        if (plugin.cfg.b("rules.end-crystals-safe") && e instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof EnderCrystal) e.setCancelled(true);
        if (plugin.cfg.b("rules.respawn-anchors-safe") && e instanceof EntityDamageByBlockEvent by
                && (by.getDamagerBlockState() != null && by.getDamagerBlockState().getType() == Material.RESPAWN_ANCHOR
                || by.getDamager() != null && by.getDamager().getType() == Material.RESPAWN_ANCHOR)) e.setCancelled(true);
    }

    // ---- rules for ability damage ----

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void cap(EntityDamageEvent e) {
        Hurt.Source s = Hurt.current();
        if (s != null && Hurt.finalBeforeAbsorption(e) > s.maxFinal) Hurt.setFinal(e, s.maxFinal);
    }

    @EventHandler(ignoreCancelled = true)
    public void knock(EntityKnockbackEvent e) {
        Hurt.Source s = Hurt.current();
        if (s != null && !s.knockback) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void protectHanging(HangingBreakEvent e) { if (Hurt.current() != null && Hurt.current().protectThings) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void protectThings(EntityDamageEvent e) {
        Hurt.Source s = Hurt.current();
        if (s != null && s.protectThings && !(e.getEntity() instanceof LivingEntity l && !(l instanceof ArmorStand))) e.setCancelled(true);
    }
}
