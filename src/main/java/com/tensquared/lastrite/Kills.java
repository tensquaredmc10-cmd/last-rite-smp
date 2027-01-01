package com.tensquared.lastrite;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Kills {
    /** Remembers who threw, launched or burned a player, so the fall or fire afterwards still counts. */
    private record Tag(UUID user, MythicType type, long until) {}

    private static final Map<UUID, Tag> TAGS = new HashMap<>();

    private Kills() {}

    public static void clear() { TAGS.clear(); }

    public static void tag(LivingEntity victim, ServerPlayer user, MythicType type, String label) {
        if (victim instanceof Player && victim != user) TAGS.put(victim.getUUID(), new Tag(user.getUUID(), type, System.currentTimeMillis() + (long) (Cfg.d("rules.indirect-kill-seconds") * 1000)));
    }

    public static void onDeath(ServerPlayer victim, DamageSource src) {
        Tag tag = TAGS.remove(victim.getUUID());
        ServerPlayer user = null;
        MythicType type = null;
        if (src instanceof MythicDamage m) { user = m.user; type = m.type; }
        else if (src.getEntity() instanceof ServerPlayer p) {
            user = p;
            if (src.getDirectEntity() == p) type = Guardian.mainHand(p);
            else if (Ignis.isIgnisArrow(src.getDirectEntity())) type = MythicType.IGNIS;
        } else if (src.getEntity() == null && tag != null && tag.until > System.currentTimeMillis()) {
            user = LastRite.server().getPlayerList().getPlayer(tag.user);
            type = tag.type;
        }
        if (user != null && type != null && user != victim) credit(user, type, victim.getUUID(), victim.getScoreboardName());
    }

    /** Returns true if the kill counted. */
    public static boolean credit(ServerPlayer user, MythicType type, UUID victim, String name) {
        MythicState s = LastRite.store().state(type);
        if (!s.alive() || !user.getUUID().equals(s.owner)) return false;
        int before = s.kills;
        if (!s.countKill(victim, System.currentTimeMillis(), (long) (Cfg.d("rules.repeat-kill-minutes") * 60_000))) {
            Txt.tell(user, Txt.of("You killed " + name + " too recently, so this one doesn't count.", Txt.GRAY));
            return false;
        }
        LastRite.store().save(false);
        Txt.tell(user, Txt.name(type).append(Txt.of(" kills: " + s.kills, Txt.YELLOW)));
        for (Ability a : type.abilities()) {
            int need = Cfg.i(a.path() + ".unlock-kills");
            if (need <= before || need > s.kills) continue;
            Txt.tell(user, Txt.of("Unlocked " + a.display + "!", type.color));
            Fx.toPlayer(user, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
        }
        return true;
    }
}
