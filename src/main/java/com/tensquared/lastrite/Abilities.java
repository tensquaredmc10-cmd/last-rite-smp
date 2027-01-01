package com.tensquared.lastrite;

import net.minecraft.server.level.ServerPlayer;

public final class Abilities {
    private Abilities() {}

    public static boolean unlocked(Ability a) { return LastRite.store().testMode || LastRite.store().state(a.type).kills >= Cfg.i(a.path() + ".unlock-kills"); }

    public static double remaining(Ability a) {
        if (LastRite.store().testMode) return 0;
        return Math.max(0, (LastRite.store().state(a.type).readyAt.getOrDefault(a, 0L) - System.currentTimeMillis()) / 1000.0);
    }

    public static boolean ready(ServerPlayer p, Ability a) { return !p.isSpectator() && !LastRite.store().state(a.type).locked && unlocked(a) && remaining(a) <= 0; }

    public static void startCooldown(Ability a) {
        double seconds = Cfg.d(a.path() + ".cooldown");
        // Automation's cooldown begins when the shooting stops.
        if (a == Ability.AUTOMATION) seconds += Cfg.d(a.path() + ".duration");
        LastRite.store().state(a.type).readyAt.put(a, System.currentTimeMillis() + (long) (seconds * 1000));
        LastRite.store().save(false);
    }

    public static boolean use(ServerPlayer p, Ability a) {
        if (!p.isAlive() || p.isSpectator() || a == Ability.EXECUTOR) return false;
        Guardian.scan(p);
        if (!Guardian.holding(p, a.type)) return false;
        if (LastRite.store().state(a.type).locked) { Txt.bar(p, a.type.display + " is locked by an admin", Txt.RED); return false; }
        if (!unlocked(a)) { Txt.bar(p, a.display + " unlocks at " + Cfg.i(a.path() + ".unlock-kills") + " kills", Txt.RED); return false; }
        // Second presses work during the cooldown.
        if (a == Ability.MJOLNIR && Thunder.inFlight(p)) { Thunder.mjolnir(p); return true; }
        if (a == Ability.HE_CAN_FLY && BreezeBlade.canAirDash(p)) { BreezeBlade.airDash(p); return true; }
        double left = remaining(a);
        if (left > 0) { Txt.bar(p, a.display + " is ready in " + Txt.clock(left), Txt.RED); return false; }
        boolean used = switch (a) {
            case WINDY_DASH -> BreezeBlade.dash(p);
            case HE_CAN_FLY -> BreezeBlade.fly(p);
            case TORNADO -> BreezeBlade.tornado(p);
            case ENCHANT_SLAM -> VoidFall.slam(p);
            case VOID_PULL -> VoidFall.pull(p);
            case BLACK_HOLE -> VoidFall.blackHole(p);
            case MJOLNIR -> { Thunder.mjolnir(p); yield true; }
            case WORTHY_ONE -> Thunder.worthyOne(p);
            case GOD_OF_THUNDER -> Thunder.godOfThunder(p);
            case ODIN_FORCE -> Thunder.odinForce(p);
            case AUTOMATION -> Ignis.automation(p);
            case EXPLOSIVE_SHOT -> Ignis.explosiveShot(p);
            case DIVINE_FLAME -> Ignis.divineFlame(p);
            case IRON_MAN -> WarLord.ironMan(p);
            case EXECUTOR -> false;
            case AXE_SMASH -> WarLord.smash(p);
            case DOOM_BEAM -> Doom.beam(p);
            case HELL_ANSWER -> Doom.clones(p);
            case DOOMSDAY -> Doom.doomsday(p);
        };
        // Mjolnir's cooldown starts when the spear is caught.
        if (used && a != Ability.MJOLNIR) startCooldown(a);
        return used;
    }
}
