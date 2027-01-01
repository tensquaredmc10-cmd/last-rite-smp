package com.tensquared.lastrite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class Ritual {
    private static ServerBossEvent bar;
    private static PropEntity weapon;
    private static FxEntity circle;
    private static boolean forced;

    private Ritual() {}

    public static Store.RitualData data() { return LastRite.store() == null ? null : LastRite.store().ritual; }

    private static ServerLevel level() {
        for (ServerLevel l : LastRite.server().getAllLevels()) if (l.dimension().identifier().toString().equals(data().world)) return l;
        return null;
    }

    public static boolean isTable(Level l, BlockPos p) {
        Store.RitualData d = l.isClientSide() ? null : data();
        return d != null && p.getX() == d.x && p.getY() == d.y && p.getZ() == d.z && l.dimension().identifier().toString().equals(d.world);
    }

    public static String problem(MythicType t) {
        MythicState s = LastRite.store().state(t);
        if (data() != null) return "Another ritual is already running";
        if (s.locked) return t.display + " is locked by an admin";
        return switch (s.status) { case DESTROYED -> t.display + " was destroyed and is gone forever"; case NOT_FORGED -> null; default -> t.display + " already exists"; };
    }

    /** Returns null when the ritual started, or the reason it could not. */
    public static String start(MythicType t, ServerLevel l, BlockPos table, String name, List<ItemStack> items) {
        String why = problem(t);
        if (why != null) return why;
        if (!l.getBlockState(table).is(Blocks.CRAFTING_TABLE)) return "The crafting table is gone";
        Store.RitualData d = new Store.RitualData();
        d.type = t;
        d.starterName = name;
        d.world = l.dimension().identifier().toString();
        d.x = table.getX(); d.y = table.getY(); d.z = table.getZ();
        d.total = Math.max(20, Math.round(Cfg.d("ritual.minutes." + t.id) * 1200));
        for (ItemStack i : items) d.items.add(i.copy());
        LastRite.store().state(t).status = MythicState.Status.RITUAL;
        LastRite.store().ritual = d;
        LastRite.store().save(false);
        String dim = switch (l.dimension().identifier().getPath()) { case "the_nether" -> "the Nether"; case "the_end" -> "the End"; case "overworld" -> "the Overworld"; default -> l.dimension().identifier().toString(); };
        Txt.broadcast(Txt.of(name + " has started the ritual of ", Txt.YELLOW).append(Txt.name(t)).append(Txt.of(" in " + dim + "!", Txt.YELLOW)));
        Fx.toAll(SoundEvents.ENDER_DRAGON_GROWL, 0.7f, 0.7f);
        return null;
    }

    /** Works the same right after a restart: everything it needs is in the saved data. */
    public static void tick() {
        Store.RitualData d = data();
        if (d == null) return;
        ServerLevel l = level();
        if (l == null) return;
        if (!forced) { l.setChunkForced(d.x >> 4, d.z >> 4, true); forced = true; }
        if (bar == null) bar = new ServerBossEvent(Txt.name(d.type), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        d.elapsed++;
        double f = Math.min(1, (double) d.elapsed / d.total);
        if (d.elapsed % 20 == 0) {
            bar.setName(Txt.name(d.type).append(Txt.of("  " + Txt.time((d.total - d.elapsed) / 20), Txt.WHITE)));
            bar.setProgress((float) (1 - f));
            for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers()) bar.addPlayer(p);
            BlockPos table = new BlockPos(d.x, d.y, d.z);
            if (!l.getBlockState(table).is(Blocks.CRAFTING_TABLE)) l.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            LastRite.store().touch();
        }
        leaks(d, l, f);
        Vec3 c = new Vec3(d.x + 0.5, d.y + 1.5 + f * Cfg.d("ritual.rise"), d.z + 0.5);
        if (weapon == null || weapon.isRemoved()) weapon = PropEntity.spawn(l, c, Registry.picture(d.type), 1, d.type.color);
        weapon.setPos(c);
        if (circle == null || circle.isRemoved()) circle = FxEntity.spawn(l, new Vec3(d.x + 0.5, d.y + 0.02, d.z + 0.5), FxEntity.Kind.RITUAL, -1, 0, d.type.color);
        if (d.elapsed % 10 == 1) circle.size(f);
        weapon.beam(d.leaks >= 3);
        if (d.elapsed % 10 == 1) {
            weapon.spin((float) (2 + 26 * f));
            weapon.scale((float) (1 + 0.6 * f));
            weapon.setGlowingTag(f > 0.3);
        }
        if (d.elapsed % 60 == 0) Fx.sound(l, c, SoundEvents.BEACON_AMBIENT, 1 + (float) f * 2, 0.5f + (float) f);
        if (d.elapsed >= d.total) finish(d, l);
    }

    private static void leaks(Store.RitualData d, ServerLevel l, double f) {
        int stage = f >= 0.75 ? 3 : f >= 0.5 ? 2 : f >= 0.25 ? 1 : 0;
        while (d.leaks < stage) {
            d.leaks++;
            BlockPos s = l.getRespawnData().pos();
            String text = switch (d.leaks) {
                case 1 -> " is " + DamageMath.compass(d.x - s.getX(), d.z - s.getZ()) + " of spawn.";
                case 2 -> " is at X " + d.x + ".";
                default -> " is at X " + d.x + ", Z " + d.z + ". Look for the light.";
            };
            Txt.broadcast(Txt.of("The ritual of ", Txt.YELLOW).append(Txt.name(d.type)).append(Txt.of(text, Txt.YELLOW)));
            Fx.toAll(SoundEvents.BELL_RESONATE, 1, 0.7f);
            LastRite.store().save(false);
        }
    }

    private static void finish(Store.RitualData d, ServerLevel l) {
        ItemStack base = d.items.stream().filter(i -> i.is(d.type.base())).findFirst().orElse(ItemStack.EMPTY);
        Vec3 c = new Vec3(d.x + 0.5, d.y + 1.5, d.z + 0.5);
        hide();
        // One save removes the ritual and creates the weapon together, so a crash cannot leave both.
        LastRite.store().ritual = null;
        ItemStack mythic = Guardian.create(d.type, base);
        Fx.bolt(l, new Vec3(d.x + 0.5, d.y + 1, d.z + 0.5), d.type.color, 2.2);
        FxEntity.spawn(l, c, FxEntity.Kind.VOID_NOVA, 30, 9, d.type.color);
        Fx.puff(l, c, ParticleTypes.EXPLOSION_EMITTER, 1, 0, 0);
        Fx.toAll(SoundEvents.LIGHTNING_BOLT_THUNDER, 1, 0.8f);
        Fx.toAll(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 0.7f);
        ItemEntity e = new ItemEntity(l, c.x, c.y, c.z, mythic, 0, Cfg.d("ritual.pop-up-speed"), 0);
        e.setPickUpDelay(20);
        l.addFreshEntity(e);
        Txt.broadcast(Txt.name(d.type).append(Txt.of(" has been forged. First to grab it owns it!", Txt.GOLD)));
    }

    /** Admin stop: the ingredients drop at the table. */
    public static boolean stop() {
        Store.RitualData d = data();
        if (d == null) return false;
        ServerLevel l = level();
        hide();
        LastRite.store().ritual = null;
        LastRite.store().state(d.type).status = MythicState.Status.NOT_FORGED;
        LastRite.store().save(false);
        if (l != null) for (ItemStack i : d.items) l.addFreshEntity(new ItemEntity(l, d.x + 0.5, d.y + 1.2, d.z + 0.5, i));
        Txt.broadcast(Txt.of("The ritual of ", Txt.YELLOW).append(Txt.name(d.type)).append(Txt.of(" was stopped.", Txt.YELLOW)));
        return true;
    }

    public static void hide() {
        if (bar != null) bar.removeAllPlayers();
        if (weapon != null) weapon.discard();
        if (circle != null) circle.discard();
        circle = null;
        Store.RitualData d = data();
        if (forced && d != null && level() != null) level().setChunkForced(d.x >> 4, d.z >> 4, false);
        bar = null;
        weapon = null;
        forced = false;
    }
}
