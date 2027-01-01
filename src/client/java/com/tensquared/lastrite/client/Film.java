package com.tensquared.lastrite.client;

import com.tensquared.lastrite.Ability;
import com.tensquared.lastrite.MythicType;
import com.tensquared.lastrite.PropEntity;
import com.tensquared.lastrite.Registry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Screenshot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/** Records the trailer: every weapon up close, then its abilities, used for real in the game. 40 pictures per second. */
final class Film {
    private record Moment(float part) implements DeltaTracker {
        @Override public float getGameTimeDeltaTicks() { return 1; }
        @Override public float getGameTimeDeltaPartialTick(boolean frozen) { return part; }
        @Override public float getRealtimeDeltaTicks() { return .5f; }
    }

    private interface Shot { Vec3[] at(double t); }
    private final GameTest g;
    private final ClientGameTestContext ctx;
    private final Path dir = Path.of("film").toAbsolutePath();
    private final List<String> cuts = new ArrayList<>();
    private int frame;

    Film(GameTest g, ClientGameTestContext ctx) { this.g = g; this.ctx = ctx; }

    private static Vec3 v(double x, double y, double z) { return new Vec3(x, y, z); }

    /** Circles around a point. */
    private static Shot orbit(double from, double to, double r0, double r1, double h0, double h1, double lookY, double cz) {
        return t -> { double e = t * t * (3 - 2 * t), a = Math.toRadians(from + (to - from) * t), r = r0 + (r1 - r0) * e; return new Vec3[]{v(.5 + Math.sin(a) * r, -60 + h0 + (h1 - h0) * e, .5 + cz - Math.cos(a) * r), v(.5, -60 + lookY, .5 + cz)}; };
    }

    private static Shot slide(Vec3 a, Vec3 b, Vec3 la, Vec3 lb) { return t -> { double e = t * t * (3 - 2 * t); return new Vec3[]{a.lerp(b, e), la.lerp(lb, e)}; }; }

    private void roll(String title, int ticks, Shot cam, int when, Runnable then) {
        cuts.add(frame + "|" + title);
        for (int i = 0; i < ticks; i++) {
            if (i == when) then.run();
            for (int h = 0; h < 2; h++) {
                Vec3[] c = cam.at((i + h * .5) / ticks);
                float part = h * .5f; Path to = dir.resolve(String.format(Locale.ROOT, "f%05d.png", frame++));
                ctx.runOnClient(mc -> {
                    FilmCamera.look(c[0], c[1]);
                    mc.gameRenderer.render(new Moment(part), true);
                    // the picture arrives a little later; waiting for it here would let the game run on between frames
                    Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> { try (image) { image.writeToFile(to); } catch (Exception e) { throw new RuntimeException(e); } });
                });
            }
            ctx.waitTick();
        }
    }

    private void roll(String title, int ticks, Shot cam) { roll(title, ticks, cam, -1, () -> {}); }

    private void set(MythicType t) {
        g.arena(t);
        g.cmd("fill -24 -63 -24 24 -62 24 dirt");
        for (int z = -22; z <= 22; z++) { int w = (int) Math.sqrt(22.5 * 22.5 - z * z); g.cmd("fill " + -w + " -61 " + z + " " + w + " -61 " + z + " " + (z % 7 == 0 ? "polished_blackstone" : "deepslate_tiles")); }
        for (int k = 0; k < 10; k++) {
            int x = (int) Math.round(Math.cos(k * .6283 + .31) * 20), z = (int) Math.round(Math.sin(k * .6283 + .31) * 20), h = 5 + k * 7 % 6;
            g.cmd("fill " + (x - 1) + " -60 " + (z - 1) + " " + (x + 1) + " -60 " + (z + 1) + " polished_blackstone_bricks"); g.cmd("fill " + x + " -59 " + z + " " + x + " " + (-60 + h) + " " + z + " polished_blackstone_bricks"); g.cmd("setblock " + x + " " + (-59 + h) + " " + z + " soul_lantern");
        }
        g.cmd("effect give @p resistance infinite 4 true"); g.cmd("effect give @p fire_resistance infinite 0 true");
        ctx.runOnClient(mc -> { mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        ctx.waitTicks(45);
    }

    private void use(Ability a) { ctx.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND)); g.use(a); }

    void record() {
        try { Files.createDirectories(dir); } catch (Exception e) { throw new RuntimeException(e); }
        g.cmd("time set 12650"); FilmCamera.on = true;
        int[] was = ctx.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight()}); size(1280, 720);
        ctx.runOnClient(mc -> FilmCamera.look(v(.5, -57, -9), v(.5, -58, .5)));
        for (MythicType t : MythicType.values()) scene(t);
        ctx.waitTicks(40); size(was[0], was[1]); FilmCamera.on = false;
        try { Files.write(dir.resolve("cuts.txt"), cuts); } catch (Exception e) { throw new RuntimeException(e); }
    }

    private void size(int w, int h) { ctx.runOnClient(mc -> { mc.getWindow().setWidth(w); mc.getWindow().setHeight(h); mc.getMainRenderTarget().resize(w, h); }); }

    private void scene(MythicType t) {
        set(t); g.cmd("tp @p 0.5 -60 -20 0 0"); ctx.waitTicks(4);
        g.run(p -> { PropEntity e = PropEntity.spawn(p.level(), v(.5, -58, .5), Registry.picture(t), 2.2f, t.color); e.spin(5); });
        ctx.waitTicks(6);
        roll("#" + t.path(), 54, slide(v(1.5, -58.7, -2.0), v(-.2, -57.8, -2.45), v(.5, -57.8, .5), v(.5, -58, .5)));
        set(t);
        switch (t) {
            case BREEZE_BLADE -> {
                g.cmd("tp @p 0.5 -60 -6 0 0"); ctx.waitTicks(4);
                roll("Windy Dash", 26, slide(v(-7, -58.4, -2), v(-7, -58.2, 1), v(.5, -59, -5), v(.5, -59, 1)), 5, () -> use(Ability.WINDY_DASH));
                set(t); for (int k = 0; k < 5; k++) g.mob(EntityType.HUSK, .5 + Math.cos(k * 1.25) * 6, -60, .5 + Math.sin(k * 1.25) * 6, 200, false);
                roll("Tornado", 92, orbit(-35, 55, 12, 17, 2, 7, 5, 0), 3, () -> use(Ability.TORNADO));
            }
            case VOID_FALL -> {
                g.mob(EntityType.IRON_GOLEM, .5, -60, 13, 500, true); g.cmd("tp @p 0.5 -60 -5 0 0"); ctx.waitTicks(4);
                roll("Void Pull", 26, slide(v(-9, -57.5, 0), v(-8, -57.5, 6), v(.5, -58.8, 1), v(.5, -58.8, 7)), 5, () -> use(Ability.VOID_PULL));
                set(t); for (int k = 0; k < 6; k++) g.mob(EntityType.HUSK, .5 + Math.cos(k * 1.05) * 9, -60, .5 + Math.sin(k * 1.05) * 9, 300, false);
                roll("Black Hole", 92, orbit(-50, 45, 17, 13, 3, 6.5, 5, 0), 3, () -> use(Ability.BLACK_HOLE));
            }
            case THUNDER -> {
                g.mob(EntityType.HUSK, .5, -60, 12, 300, true); ctx.waitTicks(4);
                roll("Mjolnir", 44, slide(v(-3.2, -57.8, -3), v(-6, -57.6, 2), v(.5, -58.6, 5), v(.5, -58.6, 6)), 5, () -> use(Ability.MJOLNIR));
                set(t); g.mob(EntityType.HUSK, .5, -60, 10, 300, true); ctx.waitTicks(4);
                roll("Worthy One", 26, slide(v(-5, -58.5, 2), v(-5.5, -58, 3), v(.5, -57, 9), v(.5, -56.5, 9)), 5, () -> use(Ability.WORTHY_ONE));
                set(t); for (int k = 0; k < 4; k++) g.mob(EntityType.HUSK, .5 + Math.cos(k * 1.57 + .5) * 5, -60, .5 + Math.sin(k * 1.57 + .5) * 5, 300, true);
                roll("Odin Force", 84, orbit(150, 220, 13, 10, 2, 4, 3.5, 0), 3, () -> use(Ability.ODIN_FORCE));
            }
            case IGNIS -> {
                g.cmd("give @p arrow 32"); g.mob(EntityType.IRON_GOLEM, .5, -60, 15, 500, true); g.use(Ability.EXPLOSIVE_SHOT); ctx.waitTicks(4);
                ctx.getInput().holdKey(o -> o.keyUse);
                roll("Explosive Shot", 52, slide(v(-1.9, -58.2, 2.6), v(-5.5, -57, -3), v(.5, -58.7, .7), v(.5, -58.5, 9)), 26, () -> ctx.getInput().releaseKey(o -> o.keyUse));
                set(t); g.cmd("give @p arrow 32"); g.mob(EntityType.IRON_GOLEM, .5, -60, 13, 900, true); ctx.waitTicks(4);
                roll("Automation", 46, orbit(-28, 24, 5, 6.5, 2.2, 3, 1.6, 0), 3, () -> use(Ability.AUTOMATION));
                set(t); g.mob(EntityType.HUSK, .5, -60, 12, 500, true); ctx.waitTicks(4);
                roll("Divine Flame", 32, slide(v(-8, -57.5, 2), v(-9, -57, 5), v(.5, -58.7, 6), v(.5, -58.5, 9)), 5, () -> use(Ability.DIVINE_FLAME));
            }
            case WAR_LORD -> {
                roll("I Am Iron Man", 36, orbit(145, 205, 4.5, 4, 1.2, 2.2, 1.2, 0), 4, () -> use(Ability.IRON_MAN));
                set(t); for (int k = 0; k < 6; k++) g.mob(EntityType.HUSK, .5 + Math.cos(k * 1.05) * 4, -60, .5 + Math.sin(k * 1.05) * 4, 300, false);
                roll("Axe Smash!", 52, orbit(140, 180, 10, 12, 3, 4.5, 3, 0), 5, () -> use(Ability.AXE_SMASH));
            }
            case DOOM -> {
                g.mob(EntityType.HUSK, .5, -60, 13, 500, true); ctx.waitTicks(4);
                roll("Doom", 28, slide(v(-7, -57.5, 2), v(-8, -57, 4), v(.5, -58.6, 6), v(.5, -58.6, 7)), 5, () -> use(Ability.DOOM_BEAM));
                set(t); g.mob(EntityType.HUSK, .5, -60, 9, 500, true); ctx.waitTicks(4);
                roll("Hell, Answer to Me", 60, orbit(-40, 30, 7, 8, 2.5, 3.5, 1.2, 1.5), 4, () -> use(Ability.HELL_ANSWER));
                set(t);
                roll("Doomsday", 44, orbit(160, 205, 7, 15, 1.5, 4, 3.5, 0), 4, () -> use(Ability.DOOMSDAY));
                g.cmd("lastrite doomsday skip 60"); ctx.waitTicks(40);
                roll("", 64, slide(v(-8, -58, -26), v(7, -57.5, -30), v(.5, -14, 0), v(.5, 4, 0)));
                g.cmd("lastrite doomsday skip 117"); 
                roll("", 110, t2 -> new Vec3[]{v(8 - 12 * t2, -55 + 3 * t2, -46), v(.5, Math.max(-46, 2 - 50 * Math.pow(t2 * 1.75, 2)), 0)});
            }
        }
    }
}
