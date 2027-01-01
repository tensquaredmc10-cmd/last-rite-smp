package com.tensquared.lastrite;

import org.junit.jupiter.api.Test;

import static com.tensquared.lastrite.DamageMath.*;
import static org.junit.jupiter.api.Assertions.*;

class DamageMathTest {
    private static final double E = 1e-6;

    @Test void warLordFullNetheriteIsDouble() { assertEquals(2.0, warLordMultiplier(20, 20, 12, 320, 0.5), E); }
    @Test void warLordFullDiamond() { assertEquals(1.75, warLordMultiplier(20, 20, 8, 320, 0.5), E); }
    @Test void warLordNeverBelowHalf() {
        assertEquals(0.5, warLordMultiplier(20, 0, 0, 320, 0.5), E);
        assertEquals(0.5, warLordMultiplier(1, 20, 12, 320, 0.5), E);
    }
    @Test void warLordDropsWithHealth() { assertEquals(1.0, warLordMultiplier(10, 20, 12, 320, 0.5), E); }

    @Test void axeSmashAddsBonusesThenMultiplies() {
        assertEquals((25 + 3 + 6) * 2.0, axeSmash(25, sharpnessBonus(5), strengthBonus(2), 2.0), E);
    }

    @Test void mjolnirRunsFromThreeToSevenHearts() {
        assertEquals(6, speedDamage(1.0, 1.0, 2.5, 6, 14), E);
        assertEquals(10, speedDamage(1.75, 1.0, 2.5, 6, 14), E);
        assertEquals(14, speedDamage(2.5, 1.0, 2.5, 6, 14), E);
        assertEquals(14, speedDamage(9, 1.0, 2.5, 6, 14), E);
        assertEquals(6, speedDamage(0.2, 1.0, 2.5, 6, 14), E);
    }

    @Test void explosiveShotIsHalfSpeedCappedAtFour() {
        assertEquals(1.5, explosiveShotPower(3, 2, 4), E);
        assertEquals(4, explosiveShotPower(20, 2, 4), E);
    }

    @Test void doomsdayHits() { assertEquals(3.75, doomsdayHitPower(37.5, 10), E); }

    @Test void divineFlameStacksWithFlame() {
        double arrow = arrowDamage(2, 5, 3);
        assertEquals(15, arrow, E);
        assertEquals(30, divineFlame(arrow, 2, false, 2), E);
        assertEquals(60, divineFlame(arrow, 2, true, 2), E);
    }

    @Test void enchantBonuses() {
        assertEquals(3, sharpnessBonus(5), E);
        assertEquals(0, sharpnessBonus(0), E);
        assertEquals(30, strengthBonus(10), E);
    }

    @Test void ignoringArmorHurtsMore() { assertTrue(afterArmor(6, 20 * 0.8, 12) > afterArmor(6, 20, 12)); }

    @Test void launchReachesTheHeight() {
        for (double h : new double[]{5, 10, 12}) assertEquals(h, apex(launchSpeed(h)), 0.01);
    }

    @Test void compassDirections() {
        assertEquals("east", DamageMath.compass(100, 0));
        assertEquals("west", DamageMath.compass(-100, 0));
        assertEquals("south", DamageMath.compass(0, 100));
        assertEquals("north", DamageMath.compass(0, -100));
        assertEquals("north-east", DamageMath.compass(100, -100));
        assertEquals("south-west", DamageMath.compass(-100, 100));
    }
}
