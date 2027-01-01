package com.tensquared.lastrite;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MythicState {
    public enum Status { NOT_FORGED, RITUAL, ALIVE, DESTROYED }

    public final MythicType type;
    public Status status = Status.NOT_FORGED;
    public boolean locked;
    public UUID id;
    public int stamp;
    /** True after a crash until the weapon has been seen again. */
    public boolean recovering;
    /** Last player who picked it up. Kills belong to this player. */
    public UUID owner;
    public String ownerName;
    /** Player carrying it right now, or null while it is stored or on the ground. */
    public UUID holder;
    public int kills;
    public String lastSeen = "never";
    public final Map<UUID, Long> victims = new HashMap<>();
    public final Map<Ability, Long> readyAt = new EnumMap<>(Ability.class);

    public MythicState(MythicType type) { this.type = type; }

    public boolean alive() { return status == Status.ALIVE; }

    public void clear() {
        status = Status.NOT_FORGED;
        id = null;
        recovering = false;
        owner = null;
        ownerName = null;
        holder = null;
        kills = 0;
        lastSeen = "never";
        victims.clear();
        readyAt.clear();
    }

    /** Progress resets only when a different player takes the weapon. */
    public boolean takeOwnership(UUID player, String name) {
        ownerName = name;
        if (player.equals(owner)) return false;
        owner = player;
        kills = 0;
        victims.clear();
        return true;
    }

    /** Returns true if the kill counted. */
    public boolean countKill(UUID victim, long now, long repeatMillis) {
        Long last = victims.get(victim);
        if (last != null && now - last < repeatMillis) return false;
        victims.put(victim, now);
        kills++;
        return true;
    }
}
