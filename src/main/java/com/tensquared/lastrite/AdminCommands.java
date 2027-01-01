package com.tensquared.lastrite;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntBiFunction;

import static net.minecraft.commands.Commands.*;

public final class AdminCommands {
    private AdminCommands() {}

    private static int ok(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendSuccess(() -> Txt.tag().append(Txt.of(s, Txt.GREEN)), true); return 1; }

    private static int no(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendFailure(Txt.tag().append(Txt.of(s, Txt.RED))); return 0; }

    private static RequiredArgumentBuilder<CommandSourceStack, String> weapon(ToIntBiFunction<CommandContext<CommandSourceStack>, MythicType> run) {
        return argument("weapon", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(MythicType.values()).map(t -> t.id), b))
                .executes(c -> { MythicType t = type(c); return t == null ? no(c, "No weapon called that") : run.applyAsInt(c, t); });
    }

    private static MythicType type(CommandContext<CommandSourceStack> c) { return MythicType.byId(StringArgumentType.getString(c, "weapon")); }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(literal("mythics").executes(c -> { Net.sendRecipes(c.getSource().getPlayerOrException(), true, null); return 1; }));
        d.register(literal("keybinds").executes(c -> { Net.send(c.getSource().getPlayerOrException(), "keys", new CompoundTag()); return 1; }));
        d.register(literal("lastrite").requires(hasPermission(LEVEL_GAMEMASTERS))
                .then(literal("give").then(weapon((c, t) -> c.getSource().getPlayer() == null ? no(c, "Name a player") : give(c, t, c.getSource().getPlayer()))
                        .then(argument("player", EntityArgument.player()).executes(c -> give(c, type(c), EntityArgument.getPlayer(c, "player"))))))
                .then(literal("reset").then(weapon(AdminCommands::reset)))
                .then(literal("lock").then(weapon((c, t) -> lock(c, t, true))))
                .then(literal("release").then(weapon((c, t) -> lock(c, t, false))))
                .then(literal("ritual")
                        .then(literal("start").then(weapon((c, t) -> {
                            ServerPlayer p = c.getSource().getPlayer();
                            HitResult h = p == null ? null : p.pick(6, 1, false);
                            return h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK ? ritual(c, t, b.getBlockPos()) : no(c, "Look at a crafting table");
                        }).then(argument("table", BlockPosArgument.blockPos()).executes(c -> type(c) == null ? no(c, "No weapon called that") : ritual(c, type(c), BlockPosArgument.getLoadedBlockPos(c, "table"))))))
                        .then(literal("stop").executes(c -> Ritual.stop() ? ok(c, "Ritual stopped. The ingredients dropped at the table.") : no(c, "No ritual is running")))
                        .then(literal("skip").executes(c -> skip(c, 10)).then(argument("seconds_left", IntegerArgumentType.integer(1)).executes(c -> skip(c, IntegerArgumentType.getInteger(c, "seconds_left"))))))
                .then(literal("doomsday").then(literal("skip").then(argument("seconds_after_start", IntegerArgumentType.integer(1)).executes(c -> {
                    Doom.skipTo(IntegerArgumentType.getInteger(c, "seconds_after_start"));
                    return ok(c, "Doomsday phase: " + Doom.phase());
                }))))
                .then(literal("testmode").executes(c -> test(c, !LastRite.store().testMode)).then(argument("on", BoolArgumentType.bool()).executes(c -> test(c, BoolArgumentType.getBool(c, "on")))))
                .then(literal("setkills").then(weapon((c, t) -> no(c, "Add a number")).then(argument("kills", IntegerArgumentType.integer(0)).executes(c -> {
                    if (type(c) == null) return no(c, "No weapon called that");
                    LastRite.store().state(type(c)).kills = IntegerArgumentType.getInteger(c, "kills");
                    LastRite.store().save(false);
                    return ok(c, type(c).display + " now has " + IntegerArgumentType.getInteger(c, "kills") + " kills");
                }))))
                .then(literal("info").executes(c -> {
                    for (MythicState m : LastRite.store().states.values())
                        c.getSource().sendSuccess(() -> Txt.name(m.type).append(Txt.of("  " + m.status + (m.locked ? " (locked)" : "") + ", owner " + m.ownerName + ", " + m.kills + " kills, " + m.lastSeen
                                + (m.recovering ? ", NOT SEEN SINCE THE LAST CRASH" : ""), Txt.GRAY)), false);
                    return 1;
                }))
                .then(literal("reload").executes(c -> { String e = Cfg.load(); return e == null ? ok(c, "Config reloaded") : no(c, "The config has a mistake, so defaults are in use: " + e); })));
    }

    private static int give(CommandContext<CommandSourceStack> c, MythicType t, ServerPlayer p) {
        if (t == null) return no(c, "No weapon called that");
        MythicState m = LastRite.store().state(t);
        if (m.status != MythicState.Status.NOT_FORGED) return no(c, t.display + " is " + m.status + ". Use /lastrite reset " + t.id + " first.");
        if (p.getInventory().getFreeSlot() < 0) return no(c, p.getScoreboardName() + " has no free slot");
        p.getInventory().add(Guardian.create(t, net.minecraft.world.item.ItemStack.EMPTY));
        Guardian.scan(p);
        return ok(c, "Gave " + t.display + " to " + p.getScoreboardName());
    }

    private static int reset(CommandContext<CommandSourceStack> c, MythicType t) {
        MythicState m = LastRite.store().state(t);
        if (m.status == MythicState.Status.RITUAL) return no(c, "Stop the ritual first: /lastrite ritual stop");
        if (t == MythicType.THUNDER) Thunder.endAll();
        m.clear();
        LastRite.store().save(false);
        Guardian.scanAll();
        return ok(c, t.display + " was reset. Any old copy stops working and it can be forged again.");
    }

    private static int lock(CommandContext<CommandSourceStack> c, MythicType t, boolean on) {
        LastRite.store().state(t).locked = on;
        LastRite.store().save(false);
        return ok(c, t.display + (on ? " is locked. It can't be forged and its abilities are off." : " is released."));
    }

    private static int ritual(CommandContext<CommandSourceStack> c, MythicType t, BlockPos at) {
        String why = Ritual.start(t, c.getSource().getLevel(), at, c.getSource().getTextName(), List.of());
        return why == null ? ok(c, "Ritual started") : no(c, why);
    }

    private static int skip(CommandContext<CommandSourceStack> c, int left) {
        Store.RitualData d = Ritual.data();
        if (d == null) return no(c, "No ritual is running");
        d.elapsed = Math.max(0, d.total - left * 20L);
        return ok(c, "The ritual ends in " + left + " seconds");
    }

    private static int test(CommandContext<CommandSourceStack> c, boolean on) {
        LastRite.store().testMode = on;
        LastRite.store().save(false);
        return ok(c, "Test mode is " + (on ? "ON: no cooldowns and every ability is unlocked" : "off"));
    }
}
