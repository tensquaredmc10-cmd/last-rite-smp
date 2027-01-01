package com.tensquared.lastrite;

import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Combat {
    private static final Map<UUID, Long> TAGGED = new HashMap<>();
    /** True while a respawn anchor is exploding. Beds use the same damage type, so this tells them apart. */
    public static boolean anchor;

    private Combat() {}

    public static void clear() { TAGGED.clear(); }

    public static boolean tagged(ServerPlayer p) { return TAGGED.getOrDefault(p.getUUID(), 0L) > System.currentTimeMillis(); }

    private static void tag(ServerPlayer p) {
        if (!tagged(p)) Txt.tell(p, Txt.of("You are in combat. Logging out will kill you.", Txt.RED));
        TAGGED.put(p.getUUID(), System.currentTimeMillis() + (long) (Cfg.d("combat-tag.seconds") * 1000));
    }

    public static void tick() {
        TAGGED.entrySet().removeIf(e -> {
            if (e.getValue() > System.currentTimeMillis()) return false;
            ServerPlayer p = LastRite.server().getPlayerList().getPlayer(e.getKey());
            if (p != null) Txt.tell(p, Txt.of("You are no longer in combat.", Txt.GREEN));
            return true;
        });
    }

    public static boolean allow(LivingEntity v, DamageSource src) {
        if (!(v instanceof Player)) return true;
        if (src.getDirectEntity() instanceof EndCrystal && Cfg.b("rules.end-crystals-safe")) return false;
        if (anchor && src.is(DamageTypes.BAD_RESPAWN_POINT) && Cfg.b("rules.respawn-anchors-safe")) return false;
        return !(src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && v instanceof ServerPlayer p && Guardian.holding(p, MythicType.BREEZE_BLADE));
    }

    /** After any damage that was not fatal. */
    public static void after(LivingEntity v, DamageSource src, float taken, boolean blocked) {
        if (src.getEntity() instanceof ServerPlayer a && v instanceof ServerPlayer b && a != b && Cfg.b("combat-tag.enabled")) { tag(a); tag(b); }
        if (Ignis.isIgnisArrow(src.getDirectEntity()) && src.getEntity() instanceof ServerPlayer a) Kills.tag(v, a, MythicType.IGNIS, "burned");
        ServerPlayer p = Hurt.meleeBy(src);
        if (p == null || blocked) return;
        VoidFall.slow(p, v);
        MythicType t = Guardian.mainHand(p);
        if (t == MythicType.DOOM) Doom.onHit(p, v);
        if (t == MythicType.WAR_LORD) WarLord.executor(p, v);
    }

    /** Runs before the player is saved and removed. */
    public static void quit(ServerPlayer p, DisconnectionDetails why) {
        Thunder.end(p);
        boolean in = tagged(p);
        TAGGED.remove(p.getUUID());
        Doom.lost(p, "left");
        if (!in || !p.isAlive() || !LastRite.server().isRunning()) return;
        String key = why.reason().getContents() instanceof TranslatableContents t ? t.getKey() : "";
        // Kicks, bans and restarts use these messages. Leaving and losing the connection do not.
        if (key.startsWith("multiplayer.disconnect.")) return;
        if (key.equals("disconnect.timeout") && !Cfg.b("combat-tag.kill-on-lost-connection")) return;
        Txt.broadcast(Txt.of(p.getScoreboardName() + " logged out during combat.", Txt.RED));
        p.kill(p.level());
    }
}
