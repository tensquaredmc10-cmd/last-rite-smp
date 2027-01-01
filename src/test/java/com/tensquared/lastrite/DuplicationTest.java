package com.tensquared.lastrite;

import com.tensquared.lastrite.CopyJudge.Verdict;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DuplicationTest {
    private record Copy(UUID id, int stamp) {}

    private static Verdict judge(MythicState s, Copy c) { return CopyJudge.judge(s.alive(), s.id, s.stamp, s.recovering, c.id, c.stamp); }

    private static MythicState forged() {
        MythicState s = new MythicState(MythicType.DOOM);
        s.status = MythicState.Status.ALIVE;
        s.id = UUID.randomUUID();
        s.stamp = 1;
        return s;
    }

    /** What the plugin does when a copy reaches a new player. Null means the copy is deleted. */
    private static Copy pickUp(MythicState s, Copy c) {
        if (judge(s, c) == Verdict.FAKE) return null;
        s.recovering = false;
        s.stamp++;
        return new Copy(s.id, s.stamp);
    }

    @Test void copiedChestStopsWorkingOnceOneIsTaken() {
        MythicState s = forged();
        Copy a = new Copy(s.id, 1), b = new Copy(s.id, 1);
        assertNotNull(pickUp(s, a));
        assertNull(pickUp(s, b));
    }

    @Test void rollbackAfterCrashIsAcceptedOnce() {
        MythicState s = forged();
        s.stamp = 7;
        s.recovering = true;
        assertNotNull(pickUp(s, new Copy(s.id, 5)));
        assertNull(pickUp(s, new Copy(s.id, 7)));
        assertNull(pickUp(s, new Copy(s.id, 5)));
    }

    @Test void oldStampIsFakeWithoutACrash() {
        MythicState s = forged();
        s.stamp = 7;
        assertEquals(Verdict.FAKE, judge(s, new Copy(s.id, 6)));
    }

    @Test void destroyedAndResetWeaponsNeverComeBack() {
        MythicState s = forged();
        Copy old = new Copy(s.id, 1);
        s.status = MythicState.Status.DESTROYED;
        assertEquals(Verdict.FAKE, judge(s, old));
        s.clear();
        s.status = MythicState.Status.ALIVE;
        s.id = UUID.randomUUID();
        assertEquals(Verdict.FAKE, judge(s, old));
    }

    @Test void randomCopyingNeverLeavesTwoUsableWeapons() {
        Random r = new Random(42);
        for (int round = 0; round < 500; round++) {
            MythicState s = forged();
            List<Copy> world = new ArrayList<>(List.of(new Copy(s.id, 1)));
            for (int step = 0; step < 60; step++) {
                int i = r.nextInt(world.size());
                switch (r.nextInt(4)) {
                    case 0 -> world.add(world.get(i));
                    case 1 -> s.recovering = true;
                    default -> {
                        Copy got = pickUp(s, world.get(i));
                        if (got == null) { if (world.size() > 1) world.remove(i); break; }
                        world.set(i, got);
                        assertEquals(1, world.stream().filter(c -> judge(s, c) == Verdict.REAL).count());
                    }
                }
            }
        }
    }

    @Test void killsResetOnlyForADifferentOwner() {
        MythicState s = forged();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertTrue(s.takeOwnership(a, "A"));
        s.countKill(b, 0, 3_600_000);
        assertFalse(s.takeOwnership(a, "A"));
        assertEquals(1, s.kills);
        assertTrue(s.takeOwnership(b, "B"));
        assertEquals(0, s.kills);
    }

    @Test void sameVictimCountsOncePerHour() {
        MythicState s = forged();
        UUID v = UUID.randomUUID();
        assertTrue(s.countKill(v, 1_000, 3_600_000));
        assertFalse(s.countKill(v, 3_600_000, 3_600_000));
        assertTrue(s.countKill(v, 3_601_000, 3_600_000));
        assertEquals(2, s.kills);
    }
}
