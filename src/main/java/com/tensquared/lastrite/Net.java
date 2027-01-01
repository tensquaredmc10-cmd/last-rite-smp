package com.tensquared.lastrite;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Messages between the server and the mod on each player's computer. The server never trusts what it is sent. */
public final class Net {
    public record Msg(String kind, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Msg> TYPE = new Type<>(LastRite.id("msg"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Msg> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Msg::kind, ByteBufCodecs.COMPOUND_TAG, Msg::data, Msg::new);
        @Override public Type<Msg> type() { return TYPE; }
    }

    private record Preview(PropEntity model, BlockPos table) {}

    private static final Map<UUID, Preview> PREVIEWS = new HashMap<>();
    private static boolean changed;

    private Net() {}

    public static void clear() { PREVIEWS.clear(); }

    public static void changed() { changed = true; }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(Msg.TYPE, Msg.CODEC);
        PayloadTypeRegistry.playS2C().register(Msg.TYPE, Msg.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Msg.TYPE, (m, c) -> c.server().execute(() -> receive(c.player(), m.kind(), m.data())));
    }

    public static void send(ServerPlayer p, String kind, CompoundTag data) { if (ServerPlayNetworking.canSend(p, Msg.TYPE)) ServerPlayNetworking.send(p, new Msg(kind, data)); }

    public static void tick(int t) {
        boolean all = changed || t % 100 == 0;
        changed = false;
        for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers())
            if (all || t % 20 == 0 && (Guardian.mainHand(p) != null || Guardian.offHand(p) != null)) send(p, "state", state(p));
        PREVIEWS.entrySet().removeIf(e -> {
            ServerPlayer p = LastRite.server().getPlayerList().getPlayer(e.getKey());
            if (p != null && p.level() == e.getValue().model.level() && p.distanceToSqr(Vec3.atCenterOf(e.getValue().table)) < 100) return false;
            e.getValue().model.discard();
            return true;
        });
    }

    private static CompoundTag state(ServerPlayer p) {
        CompoundTag out = new CompoundTag();
        for (MythicState s : LastRite.store().states.values()) {
            CompoundTag w = new CompoundTag();
            w.putString("status", s.status.name());
            w.putString("owner", s.ownerName == null ? "" : s.ownerName);
            w.putInt("kills", s.kills);
            w.putBoolean("locked", s.locked);
            for (Ability a : s.type.abilities()) {
                CompoundTag x = new CompoundTag();
                x.putInt("left", (int) Math.ceil(Abilities.remaining(a) * 20));
                x.putInt("total", Cfg.ticks(a.path() + ".cooldown"));
                x.putInt("need", Cfg.i(a.path() + ".unlock-kills"));
                x.putBoolean("open", Abilities.unlocked(a));
                x.putBoolean("again", a == Ability.MJOLNIR && Thunder.inFlight(p) || a == Ability.HE_CAN_FLY && BreezeBlade.canAirDash(p));
                w.put(a.id, x);
            }
            out.put(s.type.id, w);
        }
        return out;
    }

    private static List<ItemStack> deposit(ServerPlayer p, MythicType t) {
        return LastRite.store().deposits.computeIfAbsent(p.getUUID(), u -> new EnumMap<>(MythicType.class)).computeIfAbsent(t, u -> new ArrayList<>());
    }

    /** Recipes live in the server's config, so the screen always shows what the server sends. */
    public static void sendRecipes(ServerPlayer p, boolean open, BlockPos table) {
        CompoundTag out = new CompoundTag();
        for (MythicType t : MythicType.values()) {
            List<ItemStack> in = deposit(p, t);
            Recipe r = Recipe.of(t);
            ListTag parts = new ListTag();
            for (Recipe.Part x : r.parts()) {
                CompoundTag c = new CompoundTag();
                c.putString("item", BuiltInRegistries.ITEM.getKey(x.item()).toString());
                c.putString("label", x.label());
                c.putInt("need", x.amount());
                c.putInt("have", Math.min(x.amount(), x.have(in)));
                parts.add(c);
            }
            CompoundTag w = new CompoundTag();
            w.put("parts", parts);
            String why = Ritual.problem(t);
            w.putString("why", why != null ? why : r.parts().isEmpty() ? "The recipe in the config is broken" : r.complete(in) ? "" : "Deposit all ingredients first");
            out.put(t.id, w);
        }
        out.putBoolean("open", open);
        if (table != null) out.putLong("table", table.asLong());
        send(p, "state", state(p));
        send(p, "recipes", out);
    }

    private static void receive(ServerPlayer p, String kind, CompoundTag d) {
        if (LastRite.store() == null || !p.isAlive()) return;
        if (kind.equals("use")) {
            int i = d.getIntOr("ability", -1);
            if (i >= 0 && i < Ability.values().length) Abilities.use(p, Ability.values()[i]);
            return;
        }
        if (kind.equals("close")) { Preview v = PREVIEWS.remove(p.getUUID()); if (v != null) v.model.discard(); return; }
        BlockPos table = BlockPos.of(d.getLongOr("table", 0));
        if (p.isSpectator() || p.distanceToSqr(Vec3.atCenterOf(table)) > 64 || !p.level().isLoaded(table) || !p.level().getBlockState(table).is(Blocks.CRAFTING_TABLE)) return;
        if (kind.equals("craft")) { p.openMenu(p.level().getBlockState(table).getMenuProvider(p.level(), table)); return; }
        MythicType t = MythicType.byId(d.getStringOr("weapon", ""));
        if (t == null) return;
        switch (kind) {
            case "preview" -> {
                Preview v = PREVIEWS.remove(p.getUUID());
                if (v != null) v.model.discard();
                if (!Ritual.isTable(p.level(), table)) PREVIEWS.put(p.getUUID(), new Preview(PropEntity.spawn(p.level(), Vec3.atBottomCenterOf(table).add(0, 1.6, 0), Registry.picture(t), 1, t.color), table));
            }
            case "deposit" -> { take(p, t); sendRecipes(p, false, table); }
            case "back" -> {
                List<ItemStack> in = deposit(p, t), all = new ArrayList<>(in);
                in.clear();
                LastRite.store().save(false);
                for (ItemStack s : all) p.getInventory().placeItemBackInInventory(s);
                sendRecipes(p, false, table);
            }
            case "start" -> {
                List<ItemStack> in = deposit(p, t);
                if (!Recipe.of(t).complete(in)) return;
                List<ItemStack> items = new ArrayList<>(in);
                in.clear();
                String why = Ritual.start(t, p.level(), table, p.getScoreboardName(), items);
                if (why != null) { in.addAll(items); Txt.tell(p, Txt.of(why, Txt.RED)); }
                sendRecipes(p, false, table);
            }
            default -> { }
        }
    }

    private static void take(ServerPlayer p, MythicType t) {
        Inventory inv = p.getInventory();
        List<ItemStack> in = deposit(p, t);
        List<Integer> order = new ArrayList<>();
        order.add(inv.getSelectedSlot());
        for (int i = 0; i < 36; i++) if (i != inv.getSelectedSlot()) order.add(i);
        order.add(Inventory.SLOT_OFFHAND);
        for (Recipe.Part x : Recipe.of(t).parts()) {
            int need = x.amount() - x.have(in);
            for (int i : order) {
                if (need <= 0) break;
                ItemStack s = inv.getItem(i);
                if (!x.matches(s)) continue;
                ItemStack part = s.split(Math.min(need, s.getCount()));
                need -= part.getCount();
                in.add(part);
            }
        }
        inv.setChanged();
        LastRite.store().save(false);
    }
}
