package com.tensquared.lastrite;

/** All damage and motion formulas. No server classes, so every rule here is unit tested. */
public final class DamageMath {
    private DamageMath() {}

    public static double warLordMultiplier(double health, double armor, double toughness, double divisor, double minimum) {
        if (divisor <= 0) return minimum;
        return Math.max(minimum, health * (armor + toughness) / divisor);
    }

    /** Damage of Axe Smash before armor. */
    public static double axeSmash(double base, double enchantBonus, double strengthBonus, double multiplier) {
        return (base + enchantBonus + strengthBonus) * multiplier;
    }

    public static double sharpnessBonus(int level) { return level <= 0 ? 0 : 0.5 * level + 0.5; }

    public static double powerBonus(int level) { return level <= 0 ? 0 : 0.5 * level + 0.5; }

    public static double strengthBonus(int level) { return 3.0 * Math.max(0, level); }

    /** Spear-like scaling: min damage at throw speed, max damage at full speed. */
    public static double speedDamage(double speed, double minSpeed, double maxSpeed, double minDamage, double maxDamage) {
        if (maxSpeed <= minSpeed) return maxDamage;
        double f = Math.clamp((speed - minSpeed) / (maxSpeed - minSpeed), 0.0, 1.0);
        return minDamage + (maxDamage - minDamage) * f;
    }

    public static double explosiveShotPower(double arrowSpeed, double divisor, double max) {
        return Math.min(max, arrowSpeed / divisor);
    }

    public static double doomsdayHitPower(double damageBeforeArmor, double divisor) { return damageBeforeArmor / divisor; }

    /** Average damage of one fully drawn arrow before armor. */
    public static double arrowDamage(double baseDamage, int power, double speed) {
        return Math.ceil((baseDamage + powerBonus(power)) * speed);
    }

    public static double divineFlame(double arrowDamage, double multiplier, boolean flame, double flameMultiplier) {
        return arrowDamage * multiplier * (flame ? flameMultiplier : 1.0);
    }

    /** Vanilla armor reduction, used by tests to check real outcomes. */
    public static double afterArmor(double damage, double armor, double toughness) {
        double effective = Math.clamp(armor - damage / (2.0 + toughness / 4.0), armor * 0.2, 20.0);
        return damage * (1.0 - effective / 25.0);
    }

    /** Height reached by a player launched with this upward speed. */
    public static double apex(double v) {
        double y = 0;
        while (v > 0) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }

    /** Upward speed needed to rise the given number of blocks. */
    public static double launchSpeed(double blocks) {
        double lo = 0, hi = 10;
        for (int i = 0; i < 50; i++) {
            double mid = (lo + hi) / 2;
            if (apex(mid) < blocks) lo = mid; else hi = mid;
        }
        return hi;
    }

    public static String compass(double dx, double dz) {
        String[] n = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return n[(int) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8L)];
    }
}
