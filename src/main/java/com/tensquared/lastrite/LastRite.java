package com.tensquared.lastrite;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public final class LastRite implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Last Rite SMP");
    private static MinecraftServer server;
    private static Store store;

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath("lastrite", path); }

    public static MinecraftServer server() { return server; }

    /** Null while no world is open. */
    public static Store store() { return store; }

    public static boolean admin(ServerPlayer p) { return p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER); }

    @Override public void onInitialize() {
        Cfg.load();
        Registry.init();
        Net.init();
        CommandRegistrationCallback.EVENT.register((d, r, e) -> AdminCommands.register(d));
        ServerLifecycleEvents.SERVER_STARTING.register(LastRite::open);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { Thunder.endAll(); Doom.cancel(null); Ritual.hide(); });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> close());
        ServerTickEvents.END_SERVER_TICK.register(LastRite::tick);
        ServerEntityEvents.ENTITY_LOAD.register((e, l) -> { if (e instanceof ItemEntity i) Guardian.guard(i); });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((v, src, amount) -> Combat.allow(v, src));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((v, src, base, taken, blocked) -> Combat.after(v, src, taken, blocked));
        // Before the drops fall, so a thrown Mjolnir is back in the inventory and lands at the body.
        ServerLivingEntityEvents.ALLOW_DEATH.register((v, src, amount) -> { if (v instanceof ServerPlayer p) Thunder.end(p); return true; });
        ServerLivingEntityEvents.AFTER_DEATH.register((v, src) -> { if (v instanceof ServerPlayer p) { Kills.onDeath(p, src); Doom.lost(p, "fell"); } });
        PlayerBlockBreakEvents.BEFORE.register((l, p, pos, st, be) -> !Ritual.isTable(l, pos));
        UseBlockCallback.EVENT.register((p, l, hand, hit) -> {
            if (!l.getBlockState(hit.getBlockPos()).is(Blocks.CRAFTING_TABLE) || p.isSpectator()) return InteractionResult.PASS;
            // Sneaking with something in hand still places blocks against the table.
            if (p.isShiftKeyDown() && !(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty())) return InteractionResult.PASS;
            if (hand == InteractionHand.MAIN_HAND && p instanceof ServerPlayer sp) Net.sendRecipes(sp, true, hit.getBlockPos());
            return InteractionResult.SUCCESS;
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> {
            Net.changed();
            if (admin(h.player)) for (MythicState m : store.states.values())
                if (m.recovering) Txt.tell(h.player, Txt.of(m.type.display + " has not been seen since the last crash. Last seen: " + m.lastSeen, Txt.RED));
        });
    }

    private static void open(MinecraftServer s) {
        server = s;
        Store st = new Store(s);
        try {
            st.load();
        } catch (IOException | RuntimeException e) {
            // Starting empty would let every weapon be forged a second time.
            throw new IllegalStateException("lastrite.dat in this world cannot be read. The game stops here so weapons are not duplicated.", e);
        }
        store = st;
        if (st.crashed) LOG.warn("This world did not close cleanly. Each mythic is checked again the next time it is seen.");
    }

    private static void close() {
        if (store != null) store.save(true);
        store = null;
        server = null;
        Sched.clear(); Guardian.clear(); BreezeBlade.clear(); VoidFall.clear(); Ignis.clear(); Doom.clear(); Kills.clear(); Combat.clear(); Net.clear();
    }

    private static void tick(MinecraftServer s) {
        if (store == null) return;
        int t = s.getTickCount();
        Move.track(s.getPlayerList().getPlayers());
        Sched.tick();
        Thunder.tick();
        Doom.tick();
        Ritual.tick();
        if (t % 5 == 0) Guardian.scanAll();
        if (t % 20 == 0) Combat.tick();
        if (t % 100 == 0) store.flushIfDirty();
        Net.tick(t);
    }
}
