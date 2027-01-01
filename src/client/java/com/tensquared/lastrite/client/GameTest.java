package com.tensquared.lastrite.client;

import com.tensquared.lastrite.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Function;

/** Runs only on GitHub: plays a real world, tries everything, and writes result.txt and screenshots. */
public final class GameTest implements FabricClientGameTest {
    private final StringBuilder out = new StringBuilder();
    private int failed;
    private ClientGameTestContext ctx;
    private TestServerContext s;
    private static final int Y = -60;

    private void check(String name, boolean ok, Object detail) { out.append(ok ? "ok    " : "FAIL  ").append(name).append("  (").append(detail).append(")\n"); if (!ok) failed++; flush("RUNNING"); }

    private void flush(String end) { try { Files.writeString(Path.of("result.txt"), out + "RESULT=" + end + "\n"); } catch (Exception ignored) { } }

    private <T> T on(Function<ServerPlayer, T> f) { return s.computeOnServer(v -> f.apply(v.getPlayerList().getPlayers().getFirst())); }

    void run(java.util.function.Consumer<ServerPlayer> f) { on(p -> { f.accept(p); return 0; }); }

    void cmd(String c) { s.runCommand(c); }

    boolean use(Ability a) { return on(p -> Abilities.use(p, a)); }

    /** Clean arena, player in the middle looking south, holding one weapon. */
    void arena(MythicType t) {
        cmd("kill @e[type=!player]");
        cmd("effect clear @a");
        for (int y = -60; y < -36; y += 12) cmd("fill -24 " + y + " -24 24 " + (y + 11) + " 24 air");
        cmd("fill -24 -61 -24 24 -61 24 grass_block");
        cmd("tp @p 0.5 " + Y + " 0.5 0 0");
        cmd("clear @p");
        run(p -> { p.setHealth(20); p.getFoodData().setFoodLevel(20); p.getInventory().setSelectedSlot(0); p.setDeltaMovement(Vec3.ZERO); });
        if (t != null) { cmd("lastrite reset " + t.id); cmd("lastrite give " + t.id + " @p"); }
        ctx.waitTicks(12);
    }

    <T extends LivingEntity> UUID mob(EntityType<T> type, double x, double y, double z, double hp, boolean still) {
        return on(p -> {
            T m = type.create(p.level(), EntitySpawnReason.COMMAND);
            m.snapTo(x, y, z, 180, 0);
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
            m.setHealth((float) hp);
            if (m instanceof Mob b) { b.setNoAi(still); b.setPersistenceRequired(); }
            m.setSilent(true);
            p.level().addFreshEntity(m);
            return m.getUUID();
        });
    }

    private LivingEntity get(ServerPlayer p, UUID id) { return (LivingEntity) p.level().getEntity(id); }

    private double hp(UUID id) { return on(p -> { LivingEntity e = get(p, id); return e == null ? 0.0 : (double) e.getHealth(); }); }

    private void shot(String n) { ctx.takeScreenshot(n); }

    private void attack(UUID id) { run(p -> p.attack(get(p, id))); }

    private static boolean near(double a, double b, double tol) { return Math.abs(a - b) <= tol; }

    private interface Job { void run() throws Exception; }

    private void section(String name, Job r) {
        try { r.run(); } catch (Throwable t) { check(name + " ran without errors", false, t); LastRite.LOG.error("Play test failed in {}", name, t); }
    }

    @Override public void runTest(ClientGameTestContext c) {
        ctx = c;
        ctx.runOnClient(mc -> { mc.options.renderDistance().set(6); mc.options.simulationDistance().set(6); });
        try (TestSingleplayerContext sp = ctx.worldBuilder().adjustSettings(x -> { x.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE); x.setAllowCommands(true); }).create()) {
            s = sp.getServer();
            sp.getClientWorld().waitForChunksRender();
            cmd("gamemode survival @p"); cmd("time set noon"); cmd("gamerule send_command_feedback false"); cmd("gamerule show_advancement_messages false"); cmd("gamerule advance_time false"); cmd("gamerule spawn_mobs false"); cmd("gamerule natural_health_regeneration false"); cmd("lastrite testmode true");
            if (System.getenv("LASTRITE_FILM") != null) { section("film", () -> new Film(this, ctx).record()); flush(failed == 0 ? "OK" : failed + " FAILED"); return; }
            section("models", this::models);
            section("effects", this::effects);
            section("ownership", this::ownership);
            section("storage", this::storage);
            section("breeze", this::breeze);
            section("void", this::voidFall);
            section("thunder", this::thunder);
            section("ignis", this::ignis);
            section("warlord", this::warLord);
            section("doom", this::doom);
            section("screens and ritual", this::ritual);
            section("destroying", this::destroying);
            section("saving", this::saving);
        } catch (Throwable t) { check("the world ran and closed without errors", false, t); }
        flush(failed == 0 ? "OK" : failed + " FAILED");
        if (failed > 0) throw new AssertionError(failed + " play test checks failed");
    }

    /** Photographs every finished model from all sides and in every place it can be seen. */
    private void models() {
        for (MythicType t : MythicType.values()) {
            String n = "model_" + t.path() + "_";
            arena(t);
            cmd("fill -12 -60 9 12 -44 9 gray_concrete"); cmd("fill -12 -61 -6 12 -61 9 gray_concrete");
            ctx.runOnClient(mc -> mc.options.hideGui = true);
            run(p -> p.getInventory().setSelectedSlot(4)); ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(4));
            String[] side = {"front", "side", "back"};
            for (int i = 0; i < 3; i++) {
                int yaw = i * 90;
                run(p -> { PropEntity e = PropEntity.spawn(p.level(), new Vec3(0.5, Y + 1.62, 2.9), com.tensquared.lastrite.Registry.picture(t), 2f, t.color); e.spin(0); e.setYRot(yaw); });
                ctx.waitTicks(12); shot(n + side[i]); cmd("kill @e[type=!player]"); ctx.waitTicks(3);
            }
            for (int i = 0; i < 3; i++) {
                cmd("summon mannequin 0.5 -60 2.9 {Rotation:[" + new int[]{180, 90, 235}[i] + "f,0f],hide_description:1b,equipment:{mainhand:{id:\"lastrite:" + t.path() + "\",count:1}}}");
                ctx.waitTicks(12); shot(n + new String[]{"worn_front", "worn_side", "worn_angle"}[i]); cmd("kill @e[type=!player]"); ctx.waitTicks(25);
            }
            run(p -> p.getInventory().setSelectedSlot(0)); ctx.runOnClient(mc -> { mc.options.hideGui = false; mc.gui.getChat().clearMessages(true); mc.player.getInventory().setSelectedSlot(0); });
            ctx.waitTicks(50); shot(n + "first_person");
            if (t == MythicType.IGNIS) {  // every drawing stage, from the player's eyes and from the front
                cmd("give @p arrow 8"); ctx.waitTicks(5);
                for (var cam : new net.minecraft.client.CameraType[]{net.minecraft.client.CameraType.FIRST_PERSON, net.minecraft.client.CameraType.THIRD_PERSON_FRONT}) {
                    ctx.runOnClient(mc -> mc.options.setCameraType(cam)); ctx.waitTicks(3); ctx.getInput().holdKey(o -> o.keyUse);
                    int[] wait = {6, 9, 12}; for (int i = 0; i < 3; i++) { ctx.waitTicks(wait[i]); shot(n + "draw_" + i + (cam.isFirstPerson() ? "_eyes" : "_front")); }
                    ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(7)); ctx.waitTicks(3); ctx.getInput().releaseKey(o -> o.keyUse); ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0)); ctx.waitTicks(20);
                }
            }
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)); ctx.waitTicks(8); shot(n + "third_person_back");
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)); ctx.waitTicks(8); shot(n + "third_person_front");
            run(p -> { p.setItemSlot(EquipmentSlot.OFFHAND, p.getMainHandItem().copy()); p.getInventory().setItem(0, ItemStack.EMPTY); });
            ctx.waitTicks(40); shot(n + "offhand_third_person");
            ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)); ctx.waitTicks(8); shot(n + "offhand_first_person");
            ctx.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player))); ctx.waitTicks(5); shot(n + "inventory"); ctx.runOnClient(mc -> mc.setScreen(null));
            run(p -> { ItemEntity e = new ItemEntity(p.level(), 0.5, Y, 3, p.getOffhandItem().copy(), 0, 0, 0); e.setPickUpDelay(32767); p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY); p.level().addFreshEntity(e); });
            cmd("tp @p 0.5 -60 0.5 0 25"); ctx.waitTicks(15); shot(n + "ground");
        }
    }

    private FxEntity fx(ServerPlayer p, FxEntity.Kind k, double x, double y, double z, int life, double size, int color) { return FxEntity.spawn(p.level(), new Vec3(x, Y + y, z), k, life, size, color); }

    /** Photographs every ability effect at its best moment, at dusk and at noon. */
    private void effects() { effects("13000", "fx_"); effects("noon", "day_"); }

    private void effects(String time, String name) {
        arena(null);
        cmd("time set " + time); cmd("gamemode creative @p"); cmd("fill -24 -61 -24 24 -61 24 stone");
        ctx.runOnClient(mc -> mc.options.hideGui = true);
        record Shot(FxEntity.Kind k, double y, int life, double size, int color, int pause, double back, double up, float pitch, double ex, double ey, double ez, boolean host) {}
        Shot[] all = {
            new Shot(FxEntity.Kind.WIND_DASH, 0, 16, 1, 0xBFE9FF, 6, 5, 0, 5, 6, 0, 0, false), new Shot(FxEntity.Kind.WIND_BURST, 0, 24, 1, 0xBFE9FF, 7, 9, 0, -5, 0, 0, 0, false),
            new Shot(FxEntity.Kind.TORNADO, 0, 90, 12, 0xBFE9FF, 40, 15, 0, -16, 0, 0, 0, false), new Shot(FxEntity.Kind.VOID_ARMED, 0, 40, 1, 0xA04BFF, 12, 4, 0, 10, 0, 0, 0, true),
            new Shot(FxEntity.Kind.VOID_IMPACT, 0, 26, 1, 0xA04BFF, 7, 7, 1, 12, 0, 0, 0, false), new Shot(FxEntity.Kind.TENDRIL, 0, 24, 1, 0xA04BFF, 6, 6, 0, 5, 8, 2, 2, true),
            new Shot(FxEntity.Kind.BLACK_HOLE, 5.5, 61, 2.3, 0xA04BFF, 35, 15, 0, -12, 0, 0, 0, false), new Shot(FxEntity.Kind.VOID_NOVA, 3.5, 30, 14, 0xA04BFF, 7, 20, 0, -5, 0, 0, 0, false),
            new Shot(FxEntity.Kind.BOLT, 0, 14, 1.5, 0x6FC4FF, 2, 12, 0, -22, 0, 0, 0, false), new Shot(FxEntity.Kind.COMET, 0, 52, 1, 0x5FB8FF, 12, 6, 0, 3, 10, 0, 0, true),
            new Shot(FxEntity.Kind.ODIN, 0, 200, 8, 0x5FB8FF, 45, 16, 0, -8, 0, 0, 0, true), new Shot(FxEntity.Kind.FIRE_WINGS, 0, 200, 1, 0xFF7A1F, 30, 5, 0, 0, 0, 0, 0, true),
            new Shot(FxEntity.Kind.FIRE_LANCE, 1.5, 18, 1, 0xFF7A1F, 7, 8, 0, 3, 11, 0, 0, false), new Shot(FxEntity.Kind.FIRE_BLAST, 1, 22, 2, 0xFF7A1F, 7, 10, 0, 0, 0, 0, 0, false),
            new Shot(FxEntity.Kind.IRON, 0, 200, 1, 0xD8404A, 18, 4, 0, 10, 0, 0, 0, true), new Shot(FxEntity.Kind.SMASH, 0, 34, 5, 0xD8404A, 9, 10, 3, 20, 0, 0, 0, false),
            new Shot(FxEntity.Kind.EXECUTOR, 0, 22, 1, 0xD8404A, 9, 7, 0, -12, 0, 0, 0, false), new Shot(FxEntity.Kind.SLASH, 0, 9, 1, 0x2BFF55, 3, 4, 0, 5, 0, 0, 0, true),
            new Shot(FxEntity.Kind.DOOM_BEAM, 1.5, 20, 1, 0x2BFF55, 8, 8, 0, 3, 11, 0, 0, false), new Shot(FxEntity.Kind.DOOM_PORTAL, 0, 32, 1.5, 0x2BFF55, 14, 5, 0, 5, 0, 0, 0, true),
            new Shot(FxEntity.Kind.DOOM_RISE, 0, 90, 1, 0x2BFF55, 30, 13, 0, -15, 0, 0, 0, true), new Shot(FxEntity.Kind.PLANET, 45, -1, 30, 0x2BFF55, 70, 42, 0, -38, 0, 0, 0, false),
            new Shot(FxEntity.Kind.PLANET, 34, -1, 30, 0x2BFF55, 70, 40, 0, -38, 0, 0.9, 0, false), new Shot(FxEntity.Kind.DOOM_IMPACT, 0, 70, 42, 0x2BFF55, 14, 38, 2, -10, 0, 0, 0, false),
            new Shot(FxEntity.Kind.RITUAL, 0, -1, 0.85, 0xBFE9FF, 45, 7, 1, 8, 0, 0, 0, false)};
        int n = 0;
        for (Shot a : all) {
            cmd("kill @e[type=!player]"); double x = a.ex != 0 ? -a.ex / 2 : 0;
            cmd("tp @p 0.5 " + (Y + a.up) + " " + (0.5 - a.back) + " 0 " + a.pitch);
            run(p -> { p.getAbilities().flying = true; p.onUpdateAbilities(); });
            if (a.host) cmd("summon mannequin " + (0.5 + x) + " -60 0.5 {Rotation:[" + (a.k == FxEntity.Kind.FIRE_WINGS ? 20 : 160) + "f,0f],hide_description:1b}");
            ctx.waitTicks(25);
            run(p -> { FxEntity e = fx(p, a.k, 0.5 + x, a.y, 0.5, a.life, a.size, a.color); if (a.ex != 0 || a.ey != 0 || a.ez != 0) e.to(e.position().add(a.ex, a.ey, a.ez)); if (a.host) e.on(p.level().getEntities(p, p.getBoundingBox().inflate(40), q -> q instanceof LivingEntity).getFirst()); });
            ctx.waitTicks(a.pause); shot(name + a.k.name().toLowerCase() + (a.ey == 0.9 ? "_falling" : ""));
        }
        ctx.runOnClient(mc -> mc.options.hideGui = false);
        cmd("time set noon"); cmd("gamemode survival @p"); cmd("kill @e[type=!player]");
        run(p -> { p.getAbilities().flying = false; p.onUpdateAbilities(); });
    }

    private int count(MythicType t) {
        return on(p -> { int n = 0; for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (Mythic.of(p.getInventory().getItem(i)) == t) n++; return n; });
    }

    private void ownership() {
        arena(MythicType.DOOM);
        check("give creates the weapon", count(MythicType.DOOM) == 1, count(MythicType.DOOM));
        ItemStack old = on(p -> p.getInventory().getItem(0).copy());
        run(p -> p.getInventory().setItem(5, p.getInventory().getItem(0).copy()));
        ctx.waitTicks(8);
        check("a second copy is removed", count(MythicType.DOOM) == 1, count(MythicType.DOOM));
        cmd("give @p lastrite:ignis");
        ctx.waitTicks(8);
        check("an unmarked /give weapon is removed", count(MythicType.IGNIS) == 0, count(MythicType.IGNIS));
        run(p -> p.drop(true));
        ctx.waitTicks(4);
        check("dropping leaves none in the inventory", count(MythicType.DOOM) == 0, count(MythicType.DOOM));
        ctx.waitTicks(50);
        cmd("tp @e[type=item] @p");
        ctx.waitTicks(20);
        check("picking it up again works", count(MythicType.DOOM) == 1, count(MythicType.DOOM));
        run(p -> p.getInventory().setItem(7, old.copy()));
        ctx.waitTicks(8);
        check("an old copy from before the drop is removed", count(MythicType.DOOM) == 1, count(MythicType.DOOM));
        run(p -> { var st = LastRite.store().state(MythicType.DOOM); st.kills = 3; });
        run(p -> p.drop(true)); ctx.waitTicks(50); cmd("tp @e[type=item] @p"); ctx.waitTicks(20);
        check("the same owner keeps kills", on(p -> LastRite.store().state(MythicType.DOOM).kills) == 3, on(p -> LastRite.store().state(MythicType.DOOM).kills));
        boolean once = on(p -> { UUID v = UUID.randomUUID(); return Kills.credit(p, MythicType.DOOM, v, "Victim") && !Kills.credit(p, MythicType.DOOM, v, "Victim"); });
        check("a repeat kill within an hour does not count", once, on(p -> LastRite.store().state(MythicType.DOOM).kills) + " kills");
        cmd("lastrite testmode false"); cmd("lastrite setkills doom 1");
        check("locked until enough kills", !use(Ability.HELL_ANSWER), "1 kill");
        check("unlocked ability works", use(Ability.DOOM_BEAM), "0 kills needed");
        check("cooldown blocks a second use", !use(Ability.DOOM_BEAM), on(p -> Abilities.remaining(Ability.DOOM_BEAM)) + "s left");
        ctx.waitTicks(10); shot("hud_cooldown");
        cmd("lastrite testmode true");
    }

    /** Changes one value in the config file and reloads it. */
    private void config(String from, String to) {
        try { Path f = Path.of("config/lastrite.json5"); String t = Files.readString(f); check("config has " + from, t.contains(from), "file"); Files.writeString(f, t.replace(from, to)); }
        catch (java.io.IOException e) { throw new RuntimeException(e); }
        cmd("lastrite reload");
    }

    private int inChest() {
        return on(p -> { var c = (net.minecraft.world.Container) p.level().getBlockEntity(new BlockPos(2, Y, 2)); int[] n = {0}; for (int i = 0; i < c.getContainerSize(); i++) Guardian.find(c.getItem(i), x -> n[0]++); return n[0]; });
    }

    private void storage() {
        arena(MythicType.DOOM);
        cmd("setblock 2 -60 2 chest"); ctx.waitTicks(2);
        java.util.function.Consumer<ServerPlayer> open = p -> p.openMenu(p.level().getBlockState(new BlockPos(2, Y, 2)).getMenuProvider(p.level(), new BlockPos(2, Y, 2)));
        run(p -> ((net.minecraft.world.Container) p.level().getBlockEntity(new BlockPos(2, Y, 2))).setItem(0, p.getInventory().getItem(0).copy()));
        run(open); ctx.waitTicks(3);
        check("a copy in a chest is removed when opened", inChest() == 0 && count(MythicType.DOOM) == 1, inChest());
        run(ServerPlayer::closeContainer);
        run(p -> { ItemStack box = new ItemStack(Items.SHULKER_BOX); box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(p.getInventory().getItem(0).copy())));
            ((net.minecraft.world.Container) p.level().getBlockEntity(new BlockPos(2, Y, 2))).setItem(1, box); });
        run(open); ctx.waitTicks(3);
        check("a copy inside a shulker box is removed too", inChest() == 0, inChest());
        run(ServerPlayer::closeContainer);
        run(p -> ((net.minecraft.world.Container) p.level().getBlockEntity(new BlockPos(2, Y, 2))).setItem(0, p.getInventory().removeItemNoUpdate(0)));
        ctx.waitTicks(8); run(open); ctx.waitTicks(3);
        check("the real one stays in the chest", inChest() == 1 && count(MythicType.DOOM) == 0, on(p -> LastRite.store().state(MythicType.DOOM).lastSeen));
        run(p -> p.getInventory().setItem(0, ((net.minecraft.world.Container) p.level().getBlockEntity(new BlockPos(2, Y, 2))).removeItemNoUpdate(0)));
        run(ServerPlayer::closeContainer); ctx.waitTicks(8);
        check("and can be taken out again", count(MythicType.DOOM) == 1, count(MythicType.DOOM));
        ench(Enchantments.VANISHING_CURSE, 1); ctx.waitTicks(8);
        check("Curse of Vanishing cannot delete it", on(p -> Ignis.level(p, p.getMainHandItem(), Enchantments.VANISHING_CURSE)) == 0, "removed");
    }

    private void breeze() {
        arena(MythicType.BREEZE_BLADE);
        Vec3 a = on(ServerPlayer::position);
        use(Ability.WINDY_DASH); ctx.waitTicks(25);
        double d = on(p -> p.position().distanceTo(a));
        check("Windy Dash goes about 5 blocks", near(d, 5, 1.2), d);
        arena(null); cmd("lastrite reset breeze-blade"); cmd("lastrite give breeze-blade @p"); ctx.waitTicks(10);
        use(Ability.HE_CAN_FLY);
        double top = 0;
        for (int i = 0; i < 40; i++) { ctx.waitTick(); top = Math.max(top, on(Entity::getY) - Y); if (i == 14) check("the second press is ready in the air", on(BreezeBlade::canAirDash), "tick 14"); }
        check("He Can Fly rises about 10 blocks", near(top, 10, 1.5), top);
        ctx.waitTicks(30);
        cmd("tp @p 0.5 -35 0.5 0 0"); ctx.waitTicks(60);
        check("Windwalker stops fall damage", on(p -> p.getHealth()) == 20f, on(p -> p.getHealth()));
        arena(MythicType.BREEZE_BLADE);
        UUID h = mob(EntityType.HUSK, 4, Y, 4, 100, false), h2 = mob(EntityType.HUSK, -3, Y, 5, 100, false);
        double y0 = on(Entity::getY);
        use(Ability.TORNADO);
        top = 0;
        for (int i = 0; i < 82; i++) { ctx.waitTick(); top = Math.max(top, on(p -> get(p, h).getY()) - Y); if (i == 50) { cmd("tp @p 0.5 -60 -9 0 -25"); } if (i == 60) shot("tornado"); }
        check("Tornado lifts to about 12 blocks", near(top, 12, 2), top);
        ctx.waitTicks(50);
        check("the drop hurts", hp(h) < 97, hp(h));
        check("the user stays on the ground", near(on(Entity::getY), y0, 0.6), on(Entity::getY));
        check("everyone nearby was caught", hp(h2) < 97, hp(h2));
    }

    private void voidFall() {
        arena(MythicType.VOID_FALL);
        UUID g = mob(EntityType.IRON_GOLEM, 0.5, Y, 2.8, 500, true);
        ctx.waitTicks(30);
        run(p -> { p.fallDistance = 6; p.attack(get(p, g)); });
        double one = 500 - hp(g);
        ctx.waitTicks(40);
        check("hits give Slowness", on(p -> get(p, g).hasEffect(MobEffects.SLOWNESS)), "3s");
        double before = hp(g);
        use(Ability.ENCHANT_SLAM);
        run(p -> { p.fallDistance = 6; p.attack(get(p, g)); });
        double two = before - hp(g);
        check("Enchant Slam doubles final damage", one > 5 && near(two, one * 2, 0.6), one + " then " + two);
        arena(MythicType.VOID_FALL);
        UUID t = mob(EntityType.IRON_GOLEM, 0.5, Y, 16, 500, true);
        ctx.waitTicks(10);
        use(Ability.VOID_PULL); ctx.waitTicks(25);
        double d = on(p -> (double) p.distanceTo(get(p, t)));
        check("Void Pull brings you to the target", d < 5, d + " blocks away");
        arena(MythicType.VOID_FALL);
        UUID far = mob(EntityType.PIG, 12, Y, 12, 1000, false);
        use(Ability.BLACK_HOLE); ctx.waitTicks(40); shot("black_hole");
        double pulled = on(p -> (double) p.distanceTo(get(p, far)));
        ctx.waitTicks(30);
        check("Black Hole pulls from 17 blocks", pulled < 10, pulled);
        check("Black Hole breaks blocks", on(p -> p.level().getBlockState(new BlockPos(1, -61, 1)).isAir()), "floor");
        check("Black Hole spares its user", on(p -> p.getHealth()) == 20f, on(p -> p.getHealth()));
        check("Black Hole hurts others", hp(far) < 980, hp(far));
        cmd("fill -24 -63 -24 24 -62 24 dirt");
    }

    private ItemStack armor(ServerPlayer p, Item i) { return new ItemStack(i); }

    private void iron(UUID id) {
        run(p -> { LivingEntity e = get(p, id); e.setItemSlot(EquipmentSlot.HEAD, armor(p, Items.DIAMOND_HELMET)); e.setItemSlot(EquipmentSlot.CHEST, armor(p, Items.DIAMOND_CHESTPLATE));
            e.setItemSlot(EquipmentSlot.LEGS, armor(p, Items.DIAMOND_LEGGINGS)); e.setItemSlot(EquipmentSlot.FEET, armor(p, Items.DIAMOND_BOOTS)); });
        ctx.waitTicks(3);
    }

    private void thunder() {
        arena(MythicType.THUNDER);
        UUID m = mob(EntityType.VILLAGER, 0.5, Y, 12, 200, true);
        ctx.waitTicks(5); shot("thunder_in_hand");
        use(Ability.MJOLNIR); ctx.waitTicks(3); shot("mjolnir_flying");
        check("the spear is hidden in the hand", on(p -> p.getMainHandItem().has(com.tensquared.lastrite.Registry.THROWN)), "thrown");
        ctx.waitTicks(8);
        double out1 = 200 - hp(m);
        check("Mjolnir hits for 3 to 7 hearts", out1 >= 6 && out1 <= 14.1, out1);
        use(Ability.MJOLNIR); ctx.waitTicks(40);
        check("Mjolnir hits again on the way back", 200 - hp(m) > out1 + 5.9, 200 - hp(m));
        check("Mjolnir returns", on(p -> !Thunder.inFlight(p) && !p.getMainHandItem().has(com.tensquared.lastrite.Registry.THROWN)), count(MythicType.THUNDER) + " spear");
        use(Ability.MJOLNIR); ctx.waitTicks(70);
        check("Mjolnir comes back by itself after 50 blocks", on(p -> !Thunder.inFlight(p)) && count(MythicType.THUNDER) == 1, count(MythicType.THUNDER) + " spear");
        arena(MythicType.THUNDER);
        UUID a = mob(EntityType.HUSK, 0.5, Y, 10, 100, true); iron(a);
        use(Ability.WORTHY_ONE); ctx.waitTicks(3); shot("worthy_one");
        check("Worthy One does exactly 4 hearts through diamond armor", near(100 - hp(a), 8, 0.05), 100 - hp(a));
        use(Ability.GOD_OF_THUNDER); ctx.waitTicks(25);
        check("God of Thunder reaches the target", on(p -> (double) p.distanceTo(get(p, a))) < 4.5, on(p -> (double) p.distanceTo(get(p, a))));
        double god = 92 - hp(a), expect = DamageMath.afterArmor(6, 20 * 0.8, 8);
        check("God of Thunder ignores 20% of armor", near(god, expect, 0.3), god + ", expected " + expect);
        check("God of Thunder gives Slowness 4", on(p -> { var e = get(p, a).getEffect(MobEffects.SLOWNESS); return e != null && e.getAmplifier() == 3; }), "level");
        arena(MythicType.THUNDER);
        UUID b = mob(EntityType.VILLAGER, 4, Y, 4, 200, true);
        use(Ability.ODIN_FORCE); ctx.waitTicks(5); shot("odin_force");
        check("Odin Force gives Speed 5, Strength 3, Resistance 1", on(p -> p.getEffect(MobEffects.SPEED).getAmplifier() == 4 && p.getEffect(MobEffects.STRENGTH).getAmplifier() == 2 && p.getEffect(MobEffects.RESISTANCE).getAmplifier() == 0), "levels");
        ctx.waitTicks(205);
        check("Odin Force strikes 10 times for 2 hearts", near(200 - hp(b), 40, 0.5), 200 - hp(b));
        check("Odin Force spares its user", on(p -> p.getHealth()) == 20f, on(p -> p.getHealth()));
    }

    private void ench(net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> e, int lvl) {
        run(p -> p.getMainHandItem().enchant(p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(e), lvl));
    }

    private int arrows() { return on(p -> p.getInventory().countItem(Items.ARROW)); }

    private void ignis() {
        arena(MythicType.IGNIS);
        cmd("give @p arrow 64");
        UUID g = mob(EntityType.VILLAGER, 0.5, Y, 8, 1000, true);
        run(p -> get(p, g).addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 9999)));
        ctx.waitTicks(5);
        use(Ability.AUTOMATION); ctx.waitTicks(30); shot("ignis_automation"); ctx.waitTicks(185);
        double plain = 1000 - hp(g);
        check("Automation uses 10 arrows in 10 seconds", arrows() == 54, 64 - arrows());
        check("Automation arrows hit", plain > 50, plain + " damage");
        ench(Enchantments.FLAME, 1);
        double b = hp(g);
        use(Ability.AUTOMATION); ctx.waitTicks(215);
        double flame = b - hp(g);
        check("Flame doubles arrow damage", flame / plain > 1.6 && flame / plain < 2.4, plain + " then " + flame + " (crits are random)");
        arena(MythicType.IGNIS); cmd("give @p arrow 8");
        cmd("fill -3 -60 8 3 -56 10 oak_planks"); cmd("tp @p 0.5 -60 0.5 0 0"); ctx.waitTicks(5);
        use(Ability.EXPLOSIVE_SHOT);
        run(p -> p.getMainHandItem().getItem().releaseUsing(p.getMainHandItem(), p.level(), p, 72000 - 30));
        ctx.waitTicks(25);
        int holes = on(p -> { int n = 0; for (int x = -3; x <= 3; x++) for (int y = -60; y <= -56; y++) if (p.level().getBlockState(new BlockPos(x, y, 8)).isAir()) n++; return n; });
        check("Explosive Shot breaks blocks", holes > 0, holes + " planks");
        arena(MythicType.IGNIS);
        UUID v = mob(EntityType.VILLAGER, 0.5, Y, 10, 500, true);
        ctx.waitTicks(5); use(Ability.DIVINE_FLAME); ctx.waitTicks(2); shot("divine_flame");
        check("Divine Flame hits", 500 - hp(v) >= 12, 500 - hp(v));
        check("Divine Flame spares its user", on(p -> p.getHealth()) == 20f, on(p -> p.getHealth()));
    }

    private void warLord() {
        arena(MythicType.WAR_LORD);
        UUID g = mob(EntityType.VILLAGER, 0.5, Y, 2.8, 500, true);
        ctx.waitTicks(40); attack(g);
        check("no armor means half damage", near(500 - hp(g), 5, 0.1), 500 - hp(g));
        run(p -> { p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET)); p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS)); p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS)); });
        ctx.waitTicks(40);
        double b = hp(g); attack(g);
        check("full netherite means double damage", near(b - hp(g), 20, 0.1), b - hp(g));
        check("swings take 1.5 seconds", near(on(p -> 1 / p.getAttributeValue(Attributes.ATTACK_SPEED)), 1.5, 0.01), on(p -> 1 / p.getAttributeValue(Attributes.ATTACK_SPEED)));
        b = hp(g);
        use(Ability.AXE_SMASH);
        double smash = b - hp(g);
        check("Axe Smash is capped at 5 hearts", near(smash, 10, 0.05), smash);
        UUID h = mob(EntityType.HUSK, 3, Y, 1, 100, false);
        use(Ability.AXE_SMASH); double top = 0;
        for (int i = 0; i < 30; i++) { ctx.waitTick(); top = Math.max(top, on(p -> get(p, h).getY()) - Y); if (i == 10) shot("axe_smash"); }
        check("Axe Smash launches about 10 blocks", near(top, 10, 1.5), top);
        use(Ability.IRON_MAN);
        check("I Am Iron Man gives Resistance 3", on(p -> p.getEffect(MobEffects.RESISTANCE).getAmplifier()) == 2, "level");
        arena(MythicType.WAR_LORD);
        ctx.waitTicks(30);
        UUID k = mob(EntityType.VILLAGER, 0.5, Y, 2.8, 8, true);
        attack(k); ctx.waitTicks(4);
        check("Executor ignores mobs by default", hp(k) > 0, hp(k) + " HP left");
        config("\"works-on-mobs\": false", "\"works-on-mobs\": true");
        cmd("lastrite testmode false"); cmd("lastrite setkills war-lord 5");
        UUID t = mob(EntityType.VILLAGER, 0.5, Y, 2.8, 8, true);
        run(p -> get(p, k).discard()); run(p -> get(p, t).setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING)));
        ctx.waitTicks(35); attack(t); ctx.waitTicks(4);
        check("a totem beats Executor and saves its cooldown", hp(t) > 0 && on(p -> Abilities.remaining(Ability.EXECUTOR)) == 0, hp(t) + " HP left");
        run(p -> get(p, t).discard());
        UUID w = mob(EntityType.VILLAGER, 0.5, Y, 2.8, 8, true);
        ctx.waitTicks(35); attack(w); ctx.waitTicks(4);
        check("Executor finishes a target at 2 hearts or less", hp(w) == 0 && on(p -> Abilities.remaining(Ability.EXECUTOR)) > 100, hp(w) + " HP left");
        config("\"works-on-mobs\": true", "\"works-on-mobs\": false");
        cmd("lastrite testmode true");
    }

    private void doom() {
        arena(MythicType.DOOM);
        UUID g = mob(EntityType.VILLAGER, 0.5, Y, 2.8, 500, true);
        ctx.waitTicks(30); shot("doom_in_hand"); attack(g);
        double one = 500 - hp(g); ctx.waitTicks(4);
        double two = 500 - hp(g);
        check("After Hit lands once more for the same damage", one > 5 && near(two, one * 2, 0.05), one + " then " + two);
        ctx.waitTicks(20);
        check("After Hit does not repeat itself", near(500 - hp(g), two, 0.05), 500 - hp(g));
        arena(MythicType.DOOM);
        UUID a = mob(EntityType.HUSK, 0.5, Y, 12, 100, true); iron(a);
        use(Ability.DOOM_BEAM); ctx.waitTicks(2); shot("doom_beam");
        check("the beam does exactly 3 hearts through diamond armor", near(100 - hp(a), 6, 0.05), 100 - hp(a));
        use(Ability.HELL_ANSWER); ctx.waitTicks(4);
        Vec3 c0 = on(p -> p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true).getFirst().position());
        cmd("tp @p 0.5 -60 -4 0 10"); ctx.waitTicks(4); shot("clones"); ctx.waitTicks(6);
        double ran = on(p -> p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true).getFirst().position().distanceTo(c0));
        check("clones run about as fast as a sprinting player", ran > 2 && ran < 5, ran * 2 + " blocks per second");
        check("two clones appear", on(p -> p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true).size()) == 2, on(p -> p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true).size()));
        run(p -> { for (var e : p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true)) e.hurtServer(p.level(), p.damageSources().magic(), 1000); });
        ctx.waitTicks(70);
        check("clones cannot be killed", on(p -> p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true).size()) == 2, "after 1000 damage");
        check("clones walk over and fight", hp(a) < 90, hp(a));
        ctx.waitTicks(125);
        check("clones leave after 10 seconds", on(p -> p.level().getEntities(com.tensquared.lastrite.Registry.CLONE, x -> true).size()) == 0, "gone");
        arena(MythicType.DOOM);
        UUID w = mob(EntityType.VILLAGER, 0.5, Y, 2.8, 2000, true);
        cmd("summon item 5 -60 5 {Item:{id:\"minecraft:diamond\",count:1}}");
        ctx.waitTicks(15);
        use(Ability.DOOMSDAY); ctx.waitTicks(20);
        check("Doomsday starts with Strength 5 and Speed 3", on(p -> p.getEffect(MobEffects.STRENGTH).getAmplifier() == 4 && p.getEffect(MobEffects.SPEED).getAmplifier() == 2), "levels");
        attack(w); double first = 2000 - hp(w); ctx.waitTicks(4);
        check("hits explode", 2000 - hp(w) > first + 3, first + " then " + (2000 - hp(w)));
        check("hit explosions break nothing", on(p -> p.level().getBlockState(new BlockPos(0, -61, 2)).is(Blocks.GRASS_BLOCK)), "floor");
        cmd("lastrite doomsday skip 60"); ctx.waitTicks(25);
        cmd("tp @p 0.5 -60 -40 0 -58"); ctx.waitTicks(25); shot("planet");
        cmd("lastrite doomsday skip 117"); ctx.waitTicks(45); cmd("tp @p 0.5 -60 -22 0 -15"); ctx.waitTicks(10); shot("planet_falling"); ctx.waitTicks(10); shot("doomsday_crash");
        ctx.waitTicks(15);
        check("the crash happened", on(p -> Doom.phase()).equals("crashed"), on(p -> Doom.phase()));
        check("the crash breaks nothing", on(p -> p.level().getBlockState(new BlockPos(0, -61, 0)).is(Blocks.GRASS_BLOCK)), "floor");
        check("the crash leaves items alone", on(p -> p.level().getEntities(EntityType.ITEM, x -> x.getItem().is(Items.DIAMOND)).size()) == 1, "diamond");
        check("the crash spares its user", on(p -> p.getHealth()) == 20f, on(p -> p.getHealth()));
        check("the crash hits everyone else", 2000 - hp(w) > 150, 2000 - hp(w));
        check("then Strength 10, Speed 3, Resistance 2", on(p -> p.getEffect(MobEffects.STRENGTH).getAmplifier() == 9 && p.getEffect(MobEffects.SPEED).getAmplifier() == 2 && p.getEffect(MobEffects.RESISTANCE).getAmplifier() == 1), "levels");
        cmd("lastrite doomsday skip 149"); ctx.waitTicks(30);
        check("it ends", on(p -> Doom.phase()).equals("none") && !on(p -> p.hasEffect(MobEffects.STRENGTH)), on(p -> Doom.phase()));
    }

    private CompoundTag at(String weapon) { CompoundTag t = new CompoundTag(); t.putLong("table", new BlockPos(0, Y, 3).asLong()); t.putString("weapon", weapon); return t; }

    private void ritual() {
        arena(null);
        cmd("lastrite reset breeze-blade");
        cmd("setblock 0 -60 3 crafting_table");
        cmd("give @p netherite_sword[enchantments={\"minecraft:sharpness\":4}]"); cmd("give @p breeze_rod 64"); cmd("give @p phantom_membrane 16"); cmd("give @p diamond 40");
        cmd("tp @p 0.5 -60 0.5 0 25"); ctx.waitTicks(10);
        ctx.getInput().pressKey(o -> o.keyUse); ctx.waitTicks(10);
        check("right-clicking a table opens the menu", ctx.computeOnClient(mc -> mc.screen instanceof TableScreen), ctx.computeOnClient(mc -> String.valueOf(mc.screen)));
        shot("screen_table");
        ctx.runOnClient(mc -> mc.setScreen(new MythicScreen(new BlockPos(0, Y, 3)))); ctx.waitTicks(10); shot("screen_mythic_empty");
        ctx.runOnClient(mc -> LastRiteClient.send("deposit", at("breeze-blade"))); ctx.waitTicks(10); shot("screen_mythic_full");
        check("deposit takes only what is needed", on(p -> p.getInventory().countItem(Items.DIAMOND)) == 8, on(p -> p.getInventory().countItem(Items.DIAMOND)) + " diamonds left");
        ctx.runOnClient(mc -> { LastRiteClient.send("start", at("breeze-blade")); mc.setScreen(null); }); ctx.waitTicks(30);
        check("the ritual starts", on(p -> Ritual.data() != null), "running");
        cmd("tp @p 0.5 -60 -16 0 0"); ctx.waitTicks(3); cmd("summon tnt 1 -60 3 {fuse:1}"); ctx.waitTicks(10);
        check("the table survives TNT", on(p -> p.level().getBlockState(new BlockPos(0, Y, 3)).is(Blocks.CRAFTING_TABLE)), "table");
        run(p -> p.setHealth(20));
        cmd("lastrite ritual skip 290"); cmd("tp @p 0.5 -60 -5 0 -5"); ctx.waitTicks(40); shot("ritual_beam");
        check("all four leaks were sent", on(p -> Ritual.data().leaks) == 3, on(p -> Ritual.data().leaks));
        cmd("lastrite ritual skip 2"); ctx.waitTicks(46); shot("ritual_end");
        check("the ritual ends", on(p -> Ritual.data() == null), "done");
        cmd("tp @p 0.5 -60 2 0 0"); ctx.waitTicks(40); cmd("tp @e[type=item] @p"); ctx.waitTicks(20);
        check("the weapon drops and can be picked up", count(MythicType.BREEZE_BLADE) == 1, count(MythicType.BREEZE_BLADE));
        int sharp = on(p -> Ignis.level(p, Guardian.held(p, MythicType.BREEZE_BLADE), Enchantments.SHARPNESS));
        check("it keeps the base weapon's enchantments", sharp == 4, "Sharpness " + sharp);
        check("it cannot be forged twice", on(p -> Ritual.start(MythicType.BREEZE_BLADE, p.level(), new BlockPos(0, Y, 3), "x", java.util.List.of())) != null, "refused");
        ctx.runOnClient(mc -> mc.setScreen(new KeysScreen())); ctx.waitTicks(5); shot("screen_keys"); ctx.runOnClient(mc -> mc.setScreen(null));
        cmd("tp @p 0.5 -60 0.5 0 0"); ctx.waitTicks(5);
        Vec3 a = on(ServerPlayer::position);
        run(p -> p.getInventory().setSelectedSlot(0)); ctx.waitTicks(3);
        int slot = on(p -> { for (int i = 0; i < 9; i++) if (Mythic.of(p.getInventory().getItem(i)) != null) return i; return 0; });
        ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot)); ctx.waitTicks(5);
        ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R); ctx.waitTicks(20);
        check("pressing R uses the first ability", on(p -> p.position().distanceTo(a)) > 2, on(p -> p.position().distanceTo(a)) + " blocks");
    }

    private void destroying() {
        arena(MythicType.DOOM);
        cmd("tp @p 0.5 -60 -14 0 0"); ctx.waitTicks(3);
        cmd("summon tnt 0 -60 6 {fuse:60}");
        run(p -> { ItemEntity e = new ItemEntity(p.level(), 0.5, Y, 6.5, p.getInventory().removeItemNoUpdate(0)); e.setPickUpDelay(32767); p.level().addFreshEntity(e); });
        ctx.waitTicks(80); run(p -> p.setHealth(20));
        check("explosions do not destroy it", on(p -> LastRite.store().state(MythicType.DOOM).alive() && p.level().getEntities(EntityType.ITEM, x -> Mythic.of(x.getItem()) == MythicType.DOOM).size() == 1), "on the ground");
        cmd("execute at @e[type=item] run setblock ~ ~ ~ lava"); ctx.waitTicks(60);
        check("lava destroys it forever", on(p -> LastRite.store().state(MythicType.DOOM).status) == MythicState.Status.DESTROYED, on(p -> LastRite.store().state(MythicType.DOOM).status + ", " + LastRite.store().state(MythicType.DOOM).lastSeen));
        check("a destroyed weapon cannot be forged", on(p -> Ritual.problem(MythicType.DOOM)) != null, on(p -> Ritual.problem(MythicType.DOOM)));
        arena(MythicType.IGNIS);
        run(p -> p.level().addFreshEntity(new ItemEntity(p.level(), 0.5, -140, 6.5, p.getInventory().removeItemNoUpdate(0))));
        ctx.waitTicks(20);
        check("the void destroys it forever", on(p -> LastRite.store().state(MythicType.IGNIS).status) == MythicState.Status.DESTROYED, on(p -> LastRite.store().state(MythicType.IGNIS).lastSeen));
        arena(MythicType.BREEZE_BLADE);
        run(p -> { ItemStack i = p.getMainHandItem(); i.setDamageValue(i.getMaxDamage() - 1); i.hurtAndBreak(5, p, EquipmentSlot.MAINHAND); });
        ctx.waitTicks(5);
        check("wearing out destroys it forever", on(p -> LastRite.store().state(MythicType.BREEZE_BLADE).status) == MythicState.Status.DESTROYED, on(p -> LastRite.store().state(MythicType.BREEZE_BLADE).lastSeen));
        arena(MythicType.THUNDER);
        use(Ability.MJOLNIR); ctx.waitTicks(3); run(p -> p.kill(p.level())); ctx.waitTicks(5);
        check("dying mid-throw drops the spear at the body", on(p -> p.level().getEntities(EntityType.ITEM, x -> Mythic.of(x.getItem()) == MythicType.THUNDER && !x.getItem().has(com.tensquared.lastrite.Registry.THROWN)).size()) == 1, "one spear");
        ctx.runOnClient(mc -> { mc.player.respawn(); mc.setScreen(null); }); ctx.waitTicks(20);
    }

    private void saving() throws java.io.IOException {
        arena(MythicType.WAR_LORD); cmd("lastrite setkills war-lord 4");
        String r = s.computeOnServer(v -> {
            Store a = LastRite.store();
            a.save(true);
            Store b = new Store(v);
            b.load();
            MythicState x = a.state(MythicType.WAR_LORD), y = b.state(MythicType.WAR_LORD);
            a.save(false);
            return x.kills == y.kills && x.stamp == y.stamp && x.id.equals(y.id) && x.owner.equals(y.owner) && y.alive() && !b.crashed && b.state(MythicType.DOOM).status == MythicState.Status.DESTROYED ? "" : "different after loading";
        });
        check("saved data loads back the same", r.isEmpty(), r);
        boolean crash = s.computeOnServer(v -> { LastRite.store().save(false); Store b = new Store(v); b.load(); boolean c = b.crashed && b.state(MythicType.WAR_LORD).recovering; LastRite.store().save(false); return c; });
        check("a crash is noticed on the next start", crash, "recovering");
    }
}
