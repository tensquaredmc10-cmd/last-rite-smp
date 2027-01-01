package com.tensquared.lastrite.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.tensquared.lastrite.Ability;
import com.tensquared.lastrite.LastRite;
import com.tensquared.lastrite.MythicType;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Which key does what, for each weapon and each hand. Saved on this computer, so it is the same on every server. */
public final class Binds {
    public enum Hand { MAIN, OFF }

    public enum Key { K1, K2, K3, K4, F, SNEAK_F, RIGHT, SNEAK_RIGHT, Q, SNEAK_Q, NONE }

    private static final KeyMapping[] MAIN = new KeyMapping[4], OFF = new KeyMapping[4];
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("lastrite-keys.json");
    private static JsonObject saved = new JsonObject();

    private Binds() {}

    public static void init() {
        KeyMapping.Category cat = KeyMapping.Category.register(LastRite.id("abilities"));
        int[] m = {GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_B}, o = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_H, GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_K};
        for (int i = 0; i < 4; i++) MAIN[i] = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.lastrite.main" + (i + 1), InputConstants.Type.KEYSYM, m[i], cat));
        for (int i = 0; i < 4; i++) OFF[i] = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.lastrite.off" + (i + 1), InputConstants.Type.KEYSYM, o[i], cat));
        try { if (Files.exists(FILE)) saved = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject(); }
        catch (Exception e) { LastRite.LOG.warn("lastrite-keys.json could not be read, so keys are back to default"); }
    }

    public static boolean allowed(MythicType t, Key k) { return k != Key.RIGHT || t != MythicType.THUNDER && t != MythicType.IGNIS; }

    private static String id(Hand h, Ability a) { return a.type.id + "/" + h.name().toLowerCase() + "/" + a.id; }

    public static Key keyOf(Hand h, Ability a) {
        if (!a.bindable()) return Key.NONE;
        if (saved.has(id(h, a))) try { return Key.valueOf(saved.get(id(h, a)).getAsString()); } catch (RuntimeException ignored) { }
        int i = a.type.abilities().stream().filter(Ability::bindable).toList().indexOf(a);
        return Key.values()[i];
    }

    /** Puts an ability on a key. If another ability had that key, the two swap. */
    public static void bind(Hand h, Ability a, Key k) {
        if (!a.bindable() || !allowed(a.type, k)) return;
        Key old = keyOf(h, a);
        if (k != Key.NONE) for (Ability x : a.type.abilities()) if (x != a && x.bindable() && keyOf(h, x) == k) saved.addProperty(id(h, x), old.name());
        saved.addProperty(id(h, a), k.name());
        try { Files.createDirectories(FILE.getParent()); Files.writeString(FILE, saved.toString()); }
        catch (Exception e) { LastRite.LOG.warn("Could not save lastrite-keys.json", e); }
    }

    public static void cycle(Hand h, Ability a, int step) {
        List<Key> all = Arrays.stream(Key.values()).filter(k -> allowed(a.type, k)).toList();
        bind(h, a, all.get(Math.floorMod(all.indexOf(keyOf(h, a)) + step, all.size())));
    }

    public static String label(Hand h, Key k) {
        var o = Minecraft.getInstance().options;
        KeyMapping m = switch (k) {
            case K1, K2, K3, K4 -> (h == Hand.MAIN ? MAIN : OFF)[k.ordinal()];
            case F, SNEAK_F -> o.keySwapOffhand;
            case RIGHT, SNEAK_RIGHT -> o.keyUse;
            case Q, SNEAK_Q -> o.keyDrop;
            case NONE -> null;
        };
        if (m == null) return "Not set";
        String n = m.isUnbound() ? "?" : m == o.keyUse && m.isDefault() ? "Right-click" : m.getTranslatedKeyMessage().getString();
        return (k == Key.SNEAK_F || k == Key.SNEAK_RIGHT || k == Key.SNEAK_Q ? "Sneak+" : "") + n;
    }

    private static Ability find(MythicType t, Hand h, Key k) {
        if (t != null) for (Ability a : t.abilities()) if (a.bindable() && keyOf(h, a) == k) return a;
        return null;
    }

    private static void use(Ability a) {
        CompoundTag t = new CompoundTag();
        t.putInt("ability", a.ordinal());
        LastRiteClient.send("use", t);
    }

    /** Runs just before the game looks at its own keys, so a key used for an ability does nothing else. */
    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.screen != null || mc.player.isSpectator()) return;
        MythicType main = ClientState.main(mc.player), off = ClientState.off(mc.player);
        for (int i = 0; i < 4; i++) {
            Key k = Key.values()[i];
            Ability a = find(main, Hand.MAIN, k), b = find(off, Hand.OFF, k);
            while (MAIN[i].consumeClick()) if (a != null) { use(a); break; }
            while (OFF[i].consumeClick()) if (b != null) { use(b); break; }
        }
        boolean sneak = mc.player.isShiftKeyDown();
        vanilla(mc.options.keySwapOffhand, sneak ? Key.SNEAK_F : Key.F, main, off);
        vanilla(mc.options.keyDrop, sneak ? Key.SNEAK_Q : Key.Q, main, off);
        if (sneak || !opensSomething(mc)) if (vanilla(mc.options.keyUse, sneak ? Key.SNEAK_RIGHT : Key.RIGHT, main, off)) mc.options.keyUse.setDown(false);
    }

    private static boolean vanilla(KeyMapping key, Key k, MythicType main, MythicType off) {
        Ability a = find(main, Hand.MAIN, k);
        if (a == null) a = find(off, Hand.OFF, k);
        if (a == null || !key.consumeClick()) return false;
        while (key.consumeClick()) { }
        use(a);
        return true;
    }

    /** Right-clicking a door, chest or button opens it as usual. */
    private static boolean opensSomething(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return false;
        BlockState s = mc.level.getBlockState(h.getBlockPos());
        return s.getMenuProvider(mc.level, h.getBlockPos()) != null || s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.BUTTONS)
                || s.is(BlockTags.BEDS) || s.is(net.minecraft.world.level.block.Blocks.LEVER);
    }
}
