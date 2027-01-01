package com.tensquared.lastrite;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** Makes sure exactly one real copy of each mythic exists, and decides what can destroy it. */
public final class Guardian {
    private static final Map<MythicType, ItemEntity> ON_GROUND = new EnumMap<>(MythicType.class);

    private Guardian() {}

    private static Store store() { return LastRite.store(); }

    public static void clear() { ON_GROUND.clear(); }

    /** An item without a mark, such as one from /give, is never real. */
    public static CopyJudge.Verdict judge(ItemStack s) {
        MythicType t = Mythic.of(s);
        Identity i = s.get(Registry.IDENTITY);
        if (t == null || i == null || store() == null) return CopyJudge.Verdict.FAKE;
        MythicState st = store().state(t);
        return CopyJudge.judge(st.alive(), st.id, st.stamp, st.recovering, i.id(), i.stamp());
    }

    public static boolean real(ItemStack s) { return judge(s) != CopyJudge.Verdict.FAKE; }

    public static MythicType typeOf(ItemStack s) { return Mythic.of(s) != null && real(s) ? Mythic.of(s) : null; }

    public static MythicType mainHand(Player p) { return typeOf(p.getMainHandItem()); }

    public static MythicType offHand(Player p) { return typeOf(p.getOffhandItem()); }

    /** Main hand and offhand both count. A thrown Mjolnir still counts for its thrower. */
    public static boolean holding(ServerPlayer p, MythicType t) { return mainHand(p) == t || offHand(p) == t || t == MythicType.THUNDER && Thunder.inFlight(p); }

    public static ItemStack held(ServerPlayer p, MythicType t) {
        if (mainHand(p) == t) return p.getMainHandItem();
        if (offHand(p) == t) return p.getOffhandItem();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (typeOf(p.getInventory().getItem(i)) == t) return p.getInventory().getItem(i);
        return ItemStack.EMPTY;
    }

    // ---- looking inside stacks ----

    /**
     * Runs fn on every mythic in this stack, including inside shulker boxes and bundles. fn returns the stack to keep,
     * or an empty one to delete it. Returns the same object if nothing changed.
     */
    public static ItemStack visit(ItemStack s, UnaryOperator<ItemStack> fn) {
        if (s.isEmpty()) return s;
        if (Mythic.of(s) != null) return fn.apply(s);
        ItemContainerContents box = s.get(DataComponents.CONTAINER);
        if (box != null) {
            List<ItemStack> in = box.stream().map(ItemStack::copy).toList(), out = new ArrayList<>();
            if (each(in, out, fn)) { ItemStack c = s.copy(); c.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(out)); return c; }
        }
        BundleContents bag = s.get(DataComponents.BUNDLE_CONTENTS);
        if (bag != null && !bag.isEmpty()) {
            List<ItemStack> in = bag.itemCopyStream().toList(), out = new ArrayList<>();
            if (each(in, out, fn)) { ItemStack c = s.copy(); out.removeIf(ItemStack::isEmpty); c.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(out)); return c; }
        }
        return s;
    }

    private static boolean each(List<ItemStack> in, List<ItemStack> out, UnaryOperator<ItemStack> fn) {
        boolean changed = false;
        for (ItemStack i : in) { ItemStack r = visit(i, fn); changed |= r != i; out.add(r); }
        return changed;
    }

    public static void find(ItemStack s, Consumer<ItemStack> fn) { visit(s, i -> { fn.accept(i); return i; }); }

    public static boolean contains(ItemStack s) { boolean[] b = new boolean[1]; find(s, i -> b[0] = true); return b[0]; }

    // ---- forging and destroying ----

    public static ItemStack create(MythicType t, ItemStack base) {
        MythicState s = store().state(t);
        int stamp = s.stamp + 1;
        s.clear();
        s.stamp = stamp;
        s.id = UUID.randomUUID();
        s.status = MythicState.Status.ALIVE;
        store().save(false);
        ItemStack out = new ItemStack(Registry.item(t));
        if (!base.isEmpty()) out.set(DataComponents.ENCHANTMENTS, base.getEnchantments());
        if (t == MythicType.WAR_LORD) WarLord.attributes(out);
        out.set(Registry.IDENTITY, new Identity(s.id, stamp));
        return out;
    }

    public static void destroyed(MythicType t, String how) {
        MythicState s = store().state(t);
        if (!s.alive()) return;
        s.status = MythicState.Status.DESTROYED;
        s.holder = null;
        s.recovering = false;
        s.lastSeen = how;
        ON_GROUND.remove(t);
        store().save(false);
        Txt.broadcast(Txt.name(t).append(Txt.of(" " + how + ". It is gone forever.", Txt.RED)));
        for (ServerPlayer p : LastRite.server().getPlayerList().getPlayers()) Fx.toPlayer(p, SoundEvents.WITHER_DEATH, 0.6f, 0.6f);
    }

    private static ItemStack fake(ItemStack s, String where) {
        MythicType t = Mythic.of(s);
        Txt.admins(Txt.of(s.has(Registry.IDENTITY) ? "Removed a fake copy of " + t.display + " (" + where + ")"
                : "Removed an unmarked " + t.display + " (" + where + "). Use /lastrite give instead.", Txt.RED));
        return ItemStack.EMPTY;
    }

    private static ItemStack stamped(ItemStack s, MythicState st) {
        ItemStack c = s.copyWithCount(1);
        c.set(Registry.IDENTITY, new Identity(st.id, st.stamp));
        return c;
    }

    // ---- scanning ----

    public static void scanAll() {
        Set<MythicType> seen = EnumSet.noneOf(MythicType.class);
        List<ServerPlayer> order = new ArrayList<>(LastRite.server().getPlayerList().getPlayers());
        Set<UUID> holders = new HashSet<>();
        for (MythicState s : store().states.values()) if (s.holder != null) holders.add(s.holder);
        order.sort(Comparator.comparing(p -> !holders.contains(p.getUUID())));
        for (ServerPlayer p : order) scan(p, seen);
        for (MythicState s : store().states.values())
            if (s.holder != null && !seen.contains(s.type) && LastRite.server().getPlayerList().getPlayer(s.holder) != null) { s.holder = null; store().touch(); }
    }

    public static void scan(ServerPlayer p) { scan(p, EnumSet.noneOf(MythicType.class)); }

    private static void scan(ServerPlayer p, Set<MythicType> seen) {
        if (!p.isAlive()) return;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack a = inv.getItem(i), b = visit(a, s -> carried(p, s, seen));
            if (a != b) inv.setItem(i, b);
        }
        ItemStack a = p.containerMenu.getCarried(), b = visit(a, s -> carried(p, s, seen));
        if (a != b) p.containerMenu.setCarried(b);
    }

    private static ItemStack carried(ServerPlayer p, ItemStack s, Set<MythicType> seen) {
        if (judge(s) == CopyJudge.Verdict.FAKE) return fake(s, "carried by " + p.getScoreboardName());
        MythicType t = Mythic.of(s);
        if (!seen.add(t)) return fake(s, "second copy carried by " + p.getScoreboardName());
        MythicState st = store().state(t);
        ItemStack out = s;
        if (!p.getUUID().equals(st.holder) || st.recovering) {
            st.stamp++;
            st.recovering = false;
            st.holder = p.getUUID();
            if (st.takeOwnership(p.getUUID(), p.getScoreboardName())) Txt.broadcast(Txt.of(p.getScoreboardName() + " now owns ", Txt.YELLOW).append(Txt.name(t)));
            st.lastSeen = "carried by " + p.getScoreboardName();
            out = stamped(s, st);
            store().save(false);
        }
        boolean thrown = t == MythicType.THUNDER && Thunder.inFlight(p);
        if (thrown != out.has(Registry.THROWN)) {
            if (out == s) out = s.copy();
            if (thrown) out.set(Registry.THROWN, true); else out.remove(Registry.THROWN);
        }
        // Curse of Vanishing would delete the weapon on death, which is not one of the allowed ways to lose it.
        var curse = p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE);
        if (out.getEnchantments().getLevel(curse) > 0) {
            if (out == s) out = s.copy();
            EnchantmentHelper.updateEnchantments(out, e -> e.removeIf(h -> h.is(Enchantments.VANISHING_CURSE)));
        }
        return out;
    }

    public static boolean carries(ServerPlayer p, MythicType t) {
        if (p == null || !p.isAlive()) return false;
        boolean[] b = new boolean[1];
        Consumer<ItemStack> look = i -> b[0] |= typeOf(i) == t;
        for (int i = 0; i < p.getInventory().getContainerSize() && !b[0]; i++) find(p.getInventory().getItem(i), look);
        find(p.containerMenu.getCarried(), look);
        return b[0];
    }

    private static boolean stillCarried(MythicType t) {
        UUID h = store().state(t).holder;
        return h != null && carries(LastRite.server().getPlayerList().getPlayer(h), t);
    }

    /** Runs when a player opens or closes a chest or any other storage. */
    public static void checkMenu(ServerPlayer p, AbstractContainerMenu menu) {
        if (store() == null || menu == p.inventoryMenu) return;
        scan(p);
        Set<MythicType> seen = EnumSet.noneOf(MythicType.class);
        String where = "stored at " + p.blockPosition().toShortString() + " in " + p.level().dimension().identifier().getPath();
        for (Slot slot : menu.slots) {
            if (slot.container instanceof Inventory) continue;
            ItemStack a = slot.getItem(), b = visit(a, s -> {
                MythicType t = Mythic.of(s);
                if (judge(s) == CopyJudge.Verdict.FAKE || stillCarried(t) || !seen.add(t)) return fake(s, where);
                MythicState st = store().state(t);
                st.lastSeen = where;
                store().touch();
                ItemStack out = s;
                if (st.recovering) { st.recovering = false; st.stamp++; out = stamped(s, st); store().save(false); }
                if (out.has(Registry.THROWN)) { if (out == s) out = s.copy(); out.remove(Registry.THROWN); }
                return out;
            });
            if (a != b) slot.set(b);
        }
    }

    // ---- on the ground ----

    public static void guard(ItemEntity item) {
        ItemStack a = item.getItem();
        if (store() == null || !contains(a)) return;
        ItemStack b = visit(a, s -> {
            if (!real(s)) return fake(s, "on the ground");
            if (!s.has(Registry.THROWN) && s.getCount() == 1) return s;
            ItemStack c = s.copyWithCount(1);
            c.remove(Registry.THROWN);
            return c;
        });
        if (b.isEmpty()) { item.discard(); return; }
        if (a != b) item.setItem(b);
        item.setUnlimitedLifetime();
        find(b, s -> store().state(Mythic.of(s)).lastSeen = "on the ground at " + item.blockPosition().toShortString() + " in " + item.level().dimension().identifier().getPath());
        store().touch();
        // Wait until the game has finished moving the item out of the inventory, then look for a second copy.
        Sched.later(2, () -> {
            if (!item.isAlive()) return;
            find(item.getItem(), s -> {
                MythicType t = Mythic.of(s);
                ItemEntity other = ON_GROUND.get(t);
                if (stillCarried(t) || other != null && other != item && other.isAlive() && !other.isRemoved()) { fake(s, "extra copy on the ground"); item.discard(); }
                else ON_GROUND.put(t, item);
            });
        });
    }

    /** Only fire, lava, the void and /kill can hurt a mythic on the ground. */
    public static boolean itemSafeFrom(ItemEntity item, DamageSource src) {
        return contains(item.getItem()) && !(src.is(DamageTypes.IN_FIRE) || src.is(DamageTypes.ON_FIRE) || src.is(DamageTypes.LAVA) || src.is(DamageTypes.GENERIC_KILL));
    }

    /** Burned. A shulker box or bundle spills its contents instead, and those then burn on their own. */
    public static void burned(ItemEntity item) { MythicType t = typeOf(item.getItem()); if (t != null) destroyed(t, "burned away"); }

    public static void fellIntoVoid(Entity e) {
        if (store() == null) return;
        Consumer<ItemStack> gone = s -> { if (real(s)) destroyed(Mythic.of(s), "fell into the void"); };
        if (e instanceof ItemEntity i) find(i.getItem(), gone);
        else if (e instanceof ItemFrame f) find(f.getItem(), gone);
        else if (e instanceof Container c && !(e instanceof Player)) for (int i = 0; i < c.getContainerSize(); i++) find(c.getItem(i), gone);
        else if (e instanceof ArmorStand a) { find(a.getMainHandItem(), gone); find(a.getOffhandItem(), gone); }
    }

    public static void wore(ServerPlayer p, MythicType t, ItemStack after) {
        if (after.isEmpty()) { destroyed(t, "was worn out by " + (p == null ? "someone" : p.getScoreboardName())); return; }
        int max = after.getMaxDamage(), left = max - after.getDamageValue();
        if (p == null || left > max * Cfg.d("rules.durability-warning") || left % 10 != 0 && left > 10) return;
        Txt.tell(p, Txt.name(t).append(Txt.of(" is about to break forever. " + left + " uses left.", Txt.RED)));
        Fx.toPlayer(p, SoundEvents.ANVIL_LAND, 0.5f, 0.6f);
    }
}
