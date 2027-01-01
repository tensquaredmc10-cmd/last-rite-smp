package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Kills implements Listener {
    /** Remembers who threw, launched or burned a player, so the fall or fire afterwards still counts. */
    private record Tag(UUID user, MythicType type, String label, long until) {}

    private final LastRite plugin;
    private final Map<UUID, Tag> tags = new HashMap<>();

    public Kills(LastRite plugin) { this.plugin = plugin; }

    public void tag(LivingEntity victim, Player user, MythicType type, String label) {
        if (victim instanceof Player && !victim.equals(user))
            tags.put(victim.getUniqueId(), new Tag(user.getUniqueId(), type, label, System.currentTimeMillis() + (long) (plugin.cfg.d("rules.indirect-kill-seconds") * 1000)));
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Tag tag = tags.remove(victim.getUniqueId());
        Player user = null;
        MythicType type = null;
        String label = null;
        Hurt.Source src = Hurt.current();
        EntityDamageEvent last = victim.getLastDamageCause();
        if (src != null) {
            user = src.user; type = src.type; label = src.label;
        } else if (last instanceof EntityDamageByEntityEvent by) {
            if (by.getDamager() instanceof Player p && (by.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK || by.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK)) {
                user = p; type = plugin.guardian.mainHand(p);
            } else if (by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p && plugin.ignis.isIgnisArrow(pr)) {
                user = p; type = MythicType.IGNIS;
            }
        } else if (tag != null && tag.until > System.currentTimeMillis()) {
            user = plugin.getServer().getPlayer(tag.user); type = tag.type; label = tag.label;
        }
        if (user == null || type == null || user.equals(victim)) return;
        e.deathMessage(Txt.of(victim.getName() + " was slain by " + user.getName() + " using ", NamedTextColor.WHITE).append(Txt.name(type))
                .append(Txt.of(label == null ? "" : " (" + label + ")", NamedTextColor.GRAY)));
        MythicState s = plugin.store.state(type);
        if (!s.alive() || !user.getUniqueId().equals(s.owner)) return;
        int before = s.kills;
        if (!s.countKill(victim.getUniqueId(), System.currentTimeMillis(), (long) (plugin.cfg.d("rules.repeat-kill-minutes") * 60_000))) {
            user.sendMessage(Txt.tag().append(Txt.gray("You killed " + victim.getName() + " too recently, so this one doesn't count.")));
            return;
        }
        plugin.store.save(false);
        user.sendMessage(Txt.tag().append(Txt.name(type)).append(Txt.of(" kills: " + s.kills, NamedTextColor.YELLOW)));
        for (Ability a : type.abilities()) {
            int need = plugin.cfg.i(a.path() + ".unlock-kills");
            if (need > before && need <= s.kills) {
                user.sendMessage(Txt.tag().append(Txt.of("Unlocked " + a.display + "!", type.color)));
                user.playSound(user, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
            }
        }
    }
}
