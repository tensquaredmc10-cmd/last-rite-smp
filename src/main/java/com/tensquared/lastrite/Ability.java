package com.tensquared.lastrite;

public enum Ability {
    WINDY_DASH(MythicType.BREEZE_BLADE, "windy-dash", "Windy Dash", "Dash where you look"),
    HE_CAN_FLY(MythicType.BREEZE_BLADE, "he-can-fly", "He Can Fly!!!", "Launch up, press again in the air to dash"),
    TORNADO(MythicType.BREEZE_BLADE, "tornado", "Tornado", "Trap and lift everyone nearby, then drop them"),

    ENCHANT_SLAM(MythicType.VOID_FALL, "enchant-slam", "Enchant Slam", "Your next smash deals double final damage"),
    VOID_PULL(MythicType.VOID_FALL, "void-pull", "Void Pull", "Pull yourself to what you look at"),
    BLACK_HOLE(MythicType.VOID_FALL, "black-hole", "Black Hole", "Pull everything in, then explode"),

    MJOLNIR(MythicType.THUNDER, "mjolnir", "Mjolnir", "Throw the spear, press again to recall it"),
    WORTHY_ONE(MythicType.THUNDER, "worthy-one", "Worthy One", "Lightning where you look, ignores armor"),
    GOD_OF_THUNDER(MythicType.THUNDER, "god-of-thunder", "God of Thunder", "Lock on and launch at your target"),
    ODIN_FORCE(MythicType.THUNDER, "odin-force", "Odin Force", "Become the storm"),

    AUTOMATION(MythicType.IGNIS, "automation", "Automation", "The bow shoots by itself where you aim"),
    EXPLOSIVE_SHOT(MythicType.IGNIS, "explosive-shot", "Explosive Shot", "Your next arrow explodes"),
    DIVINE_FLAME(MythicType.IGNIS, "divine-flame", "Divine Flame", "Fire a bolt of flame"),

    IRON_MAN(MythicType.WAR_LORD, "i-am-iron-man", "I Am Iron Man", "Resistance for a short time"),
    EXECUTOR(MythicType.WAR_LORD, "executor", "Executor", "Automatic: finish off weak enemies"),
    AXE_SMASH(MythicType.WAR_LORD, "axe-smash", "Axe Smash!", "Smash and launch everyone nearby"),

    DOOM_BEAM(MythicType.DOOM, "doom-beam", "Doom", "Green beam that ignores armor"),
    HELL_ANSWER(MythicType.DOOM, "hell-answer-to-me", "Hell, Answer to Me", "Two clones hunt the nearest players"),
    DOOMSDAY(MythicType.DOOM, "doomsday", "Doomsday", "Call down a world");

    public final MythicType type;
    public final String id;
    public final String display;
    public final String description;

    Ability(MythicType type, String id, String display, String description) {
        this.type = type;
        this.id = id;
        this.display = display;
        this.description = description;
    }

    /** Executor triggers by itself and cannot be put on a key. */
    public boolean bindable() { return this != EXECUTOR; }

    public String path() { return "weapons." + type.id + "." + id; }
}
