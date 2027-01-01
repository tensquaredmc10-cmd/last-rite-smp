package com.tensquared.lastrite;

import java.util.UUID;

/**
 * Decides whether an item is the one real copy of a mythic.
 * Each time the weapon changes hands its stamp goes up, so an older copy can never be valid again.
 */
public final class CopyJudge {
    private CopyJudge() {}

    public enum Verdict { REAL, RECOVERED, FAKE }

    public static Verdict judge(boolean alive, UUID realId, int realStamp, boolean recovering, UUID itemId, int itemStamp) {
        if (!alive || realId == null || !realId.equals(itemId)) return Verdict.FAKE;
        if (itemStamp == realStamp) return Verdict.REAL;
        // After a crash the world may have rolled back to an older stamp. The first copy found is accepted.
        if (recovering && itemStamp < realStamp) return Verdict.RECOVERED;
        return Verdict.FAKE;
    }
}
