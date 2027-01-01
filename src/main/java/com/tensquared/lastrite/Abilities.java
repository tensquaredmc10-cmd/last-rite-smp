package com.tensquared.lastrite;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

public final class Abilities {
    private final LastRite plugin;

    public Abilities(LastRite plugin) { this.plugin = plugin; }

    public boolean unlocked(Ability a) { return plugin.store.testMode || plugin.store.state(a.type).kills >= plugin.cfg.i(a.path() + ".unlock-kills"); }

    public double remaining(Ability a) {
        if (plugin.store.testMode) return 0;
        long at = plugin.store.state(a.type).readyAt.getOrDefault(a, 0L);
        return Math.max(0, (at - System.currentTimeMillis()) / 1000.0);
    }

    public boolean ready(Player p, Ability a) {
        return p.getGameMode() != GameMode.SPECTATOR && !plugin.store.state(a.type).locked && unlocked(a) && remaining(a) <= 0;
    }

    public void startCooldown(Ability a) {
        double seconds = plugin.cfg.d(a.path() + ".cooldown");
        // Automation's cooldown begins when the shooting stops.
        if (a == Ability.AUTOMATION) seconds += plugin.cfg.d(a.path() + ".duration");
        plugin.store.state(a.type).readyAt.put(a, System.currentTimeMillis() + (long) (seconds * 1000));
        plugin.store.save(false);
    }

    public void use(Player p, Ability a) {
        if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return;
        plugin.guardian.scan(p);
        if (!plugin.guardian.holding(p, a.type)) return;
        if (plugin.store.state(a.type).locked) { say(p, a.type.display + " is locked by an admin"); return; }
        if (!unlocked(a)) {
            say(p, a.display + " unlocks at " + plugin.cfg.i(a.path() + ".unlock-kills") + " kills");
            return;
        }
        // Second presses work during the cooldown.
        if (a == Ability.MJOLNIR && plugin.thunder.inFlight(p)) { plugin.thunder.mjolnir(p); return; }
        if (a == Ability.HE_CAN_FLY && plugin.breeze.canAirDash(p)) { plugin.breeze.airDash(p); return; }
        double left = remaining(a);
        if (left > 0) { say(p, a.display + " is ready in " + clock(left)); return; }
        boolean used = switch (a) {
            case WINDY_DASH -> plugin.breeze.dash(p);
            case HE_CAN_FLY -> plugin.breeze.fly(p);
            case TORNADO -> plugin.breeze.tornado(p);
            case ENCHANT_SLAM -> plugin.voidFall.slam(p);
            case VOID_PULL -> plugin.voidFall.pull(p);
            case BLACK_HOLE -> plugin.voidFall.blackHole(p);
            // Its cooldown starts when the spear is caught.
            case MJOLNIR -> { plugin.thunder.mjolnir(p); yield false; }
            case WORTHY_ONE -> plugin.thunder.worthyOne(p);
            case GOD_OF_THUNDER -> plugin.thunder.godOfThunder(p);
            case ODIN_FORCE -> plugin.thunder.odinForce(p);
            case AUTOMATION -> plugin.ignis.automation(p);
            case EXPLOSIVE_SHOT -> plugin.ignis.explosiveShot(p);
            case DIVINE_FLAME -> plugin.ignis.divineFlame(p);
            case IRON_MAN -> plugin.warLord.ironMan(p);
            case EXECUTOR -> false;
            case AXE_SMASH -> plugin.warLord.smash(p);
            case DOOM_BEAM -> plugin.doom.beam(p);
            case HELL_ANSWER -> plugin.clones.summon(p);
            case DOOMSDAY -> plugin.doom.doomsday(p);
        };
        if (used) startCooldown(a);
    }

    private static void say(Player p, String s) { p.sendActionBar(Txt.of(s, NamedTextColor.RED)); plugin(p); }

    private static void plugin(Player p) { Hud.pause(p); }

    public static String clock(double seconds) { return seconds >= 60 ? Txt.time((long) Math.ceil(seconds)) : seconds >= 10 ? (int) Math.ceil(seconds) + "s" : String.format("%.1fs", seconds); }

    public Component status(Player p, Ability a, String key) {
        String k = key == null ? "" : " [" + key + "]";
        if (!unlocked(a)) return Txt.of(a.display + " " + plugin.store.state(a.type).kills + "/" + plugin.cfg.i(a.path() + ".unlock-kills") + " kills", NamedTextColor.DARK_GRAY);
        if (a == Ability.MJOLNIR && plugin.thunder.inFlight(p)) return Txt.of(a.display + k + " recall", NamedTextColor.AQUA);
        if (a == Ability.HE_CAN_FLY && plugin.breeze.canAirDash(p)) return Txt.of(a.display + k + " dash", NamedTextColor.AQUA);
        double left = remaining(a);
        return left > 0 ? Txt.of(a.display + " " + clock(left), NamedTextColor.GRAY) : Txt.of(a.display + k, a.type.color);
    }
}
