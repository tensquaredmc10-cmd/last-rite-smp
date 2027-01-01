package com.tensquared.lastrite.client;

import com.tensquared.lastrite.LastRite;
import com.tensquared.lastrite.Net;
import com.tensquared.lastrite.Registry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

public final class LastRiteClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        Glow.init();
        EntityRendererRegistry.register(Registry.PROP, PropRenderer::new);
        EntityRendererRegistry.register(Registry.FX, FxRenderer::new);
        EntityRendererRegistry.register(Registry.CLONE, CloneRenderer::new);
        Binds.init();
        ClientTickEvents.START_CLIENT_TICK.register(mc -> { ClientState.tick(mc); Binds.tick(mc); });
        HudElementRegistry.addLast(LastRite.id("abilities"), AbilityHud::render);
        ClientPlayNetworking.registerGlobalReceiver(Net.Msg.TYPE, (m, c) -> c.client().execute(() -> {
            CompoundTag d = m.data();
            switch (m.kind()) {
                case "state" -> ClientState.state(d);
                case "recipes" -> {
                    ClientState.recipes = d;
                    if (!d.getBooleanOr("open", false)) return;
                    BlockPos table = d.getLong("table").map(BlockPos::of).orElse(null);
                    c.client().setScreen(table == null ? new MythicScreen(null) : new TableScreen(table));
                }
                case "keys" -> c.client().setScreen(new KeysScreen());
                default -> { }
            }
        }));
    }

    public static void send(String kind, CompoundTag d) { if (ClientPlayNetworking.canSend(Net.Msg.TYPE)) ClientPlayNetworking.send(new Net.Msg(kind, d)); }
}
