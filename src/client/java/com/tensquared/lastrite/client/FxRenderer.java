package com.tensquared.lastrite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tensquared.lastrite.FxEntity;
import com.tensquared.lastrite.LastRite;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import static com.tensquared.lastrite.client.Mesh.*;

/** Draws every ability effect as real 3D shapes with our own pixel textures. */
public final class FxRenderer extends EntityRenderer<FxEntity, FxRenderer.State> {
    public static final class State extends EntityRenderState {
        FxEntity.Kind kind;
        float age, life, size, yaw, height;
        int color;
        long seed;
        Vector3f end = new Vector3f(), shift = new Vector3f();
        /** True when the player is looking out of the body this effect is on, so it must not cover their view. */
        boolean own;
    }

    private enum Ink { LIGHT, SEE_THROUGH, SOLID }

    private static final Map<String, RenderType> TYPES = new HashMap<>();

    private static RenderType type(String tex, Ink ink) {
        return TYPES.computeIfAbsent(tex + ink, k -> {
            var id = LastRite.id("textures/fx/" + tex + ".png");
            return switch (ink) { case LIGHT -> Glow.type(id); case SEE_THROUGH -> RenderTypes.entityTranslucentEmissive(id); case SOLID -> RenderTypes.entityCutoutNoCull(id); };
        });
    }

    static void light(SubmitNodeCollector o, PoseStack p, String tex, Consumer<Mesh> m) { o.order(2).submitCustomGeometry(p, type(tex, Ink.LIGHT), (q, v) -> m.accept(new Mesh(v, q, true))); }

    static void sheer(SubmitNodeCollector o, PoseStack p, String tex, Consumer<Mesh> m) { o.order(1).submitCustomGeometry(p, type(tex, Ink.SEE_THROUGH), (q, v) -> m.accept(new Mesh(v, q, false))); }

    static void solid(SubmitNodeCollector o, PoseStack p, String tex, Consumer<Mesh> m) { o.submitCustomGeometry(p, type(tex, Ink.SOLID), (q, v) -> m.accept(new Mesh(v, q, false))); }

    public FxRenderer(EntityRendererProvider.Context c) { super(c); }

    @Override public State createRenderState() { return new State(); }
    @Override protected boolean affectedByCulling(FxEntity e) { return false; }

    @Override public void extractRenderState(FxEntity e, State s, float pt) {
        super.extractRenderState(e, s, pt);
        s.kind = e.kind(); s.age = e.tickCount + pt; s.life = e.life(); s.size = e.size(); s.color = e.color(); s.seed = e.getId() * 7919L;
        s.end = new Vector3f(e.end());
        s.shift.set(0); s.own = false; s.yaw = 0; s.height = 1.8f;
        Entity h = e.host() < 0 ? null : e.level().getEntity(e.host());
        if (h == null) return;
        Vec3 d = h.getPosition(pt).subtract(e.getPosition(pt));
        s.shift.set((float) d.x, (float) d.y, (float) d.z);
        s.yaw = h instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : h.getYRot();
        s.height = h.getBbHeight();
        var mc = Minecraft.getInstance();
        s.own = h == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    private static float out(float x) { x = Math.clamp(x, 0f, 1f); return 1 - (1 - x) * (1 - x) * (1 - x); }
    private static float bump(float x) { return (float) Math.sin(Math.clamp(x, 0f, 1f) * Math.PI); }

    @Override public void submit(State s, PoseStack p, SubmitNodeCollector o, CameraRenderState cam) {
        p.pushPose();
        p.translate(s.shift.x, s.shift.y, s.shift.z);
        float t = s.age, f = s.life > 0 ? Math.min(1, t / s.life) : 0;
        float near = (float) cam.pos.distanceTo(new Vec3(s.x + s.shift.x, cam.pos.y, s.z + s.shift.z));
        switch (s.kind) {
            case WIND_DASH -> dash(s, p, o, f);
            case WIND_BURST -> windBurst(p, o, t, f);
            case TORNADO -> tornado(s, p, o, t, near);
            case VOID_ARMED -> armed(s, p, o, t, f, "sigil_void", 0xA04BFF);
            case VOID_IMPACT -> voidImpact(s, p, o, t, f);
            case TENDRIL -> tendril(s, p, o, t, f);
            case BLACK_HOLE -> blackHole(s, p, o, t, cam);
            case VOID_NOVA -> nova(s, p, o, t, f, 0xA04BFF, "void");
            case BOLT -> skyBolt(s, p, o, t, f);
            case COMET -> comet(s, p, o, t, 0x5FB8FF);
            case ODIN -> odin(s, p, o, t, f);
            case FIRE_WINGS -> wings(s, p, o, t, f);
            case FIRE_ARMED -> armed(s, p, o, t, f, "sigil_war", 0xFF7A1F);
            case FIRE_BLAST -> fireBlast(s, p, o, t, f);
            case FIRE_LANCE -> lance(s, p, o, t, f);
            case IRON -> iron(s, p, o, t, f);
            case SMASH -> smash(s, p, o, t, f);
            case EXECUTOR -> executor(s, p, o, t, f, cam);
            case SLASH -> slash(s, p, o, f);
            case DOOM_BEAM -> beam(s, p, o, t, f);
            case DOOM_PORTAL -> portal(s, p, o, t, f);
            case DOOM_RISE -> rise(s, p, o, t, f);
            case PLANET -> planet(s, p, o, t, cam);
            case DOOM_IMPACT -> doomImpact(s, p, o, t, f);
            case RITUAL -> ritual(s, p, o, t);
        }
        p.popPose();
    }

    /** Points the z axis along a direction. */
    private static void face(PoseStack p, Vector3f d) { if (d.lengthSquared() > 1e-6) p.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), new Vector3f(d).normalize())); }

    private static Vector3f helix(float f, float len, double turns, double start, double r) { double a = start + f * turns * Math.PI * 2; return v(Math.cos(a) * r, Math.sin(a) * r, f * len); }

    // ---- Breeze Blade ----

    private static void dash(State s, PoseStack p, SubmitNodeCollector o, float f) {
        float L = s.end.length(), head = out(f * 1.8f), a = 1 - f * f;
        p.pushPose(); p.translate(0, .95, 0); face(p, s.end);
        // a cone of torn air behind the player, a spear of wind in front, and streaks along the way
        sheer(o, p, "wind", m -> {
            for (int k = 0; k < 3; k++) { float kk = k; m.tube(g -> v(0, 0, L * head - g * (L * .95 + kk)), 14, 14, g -> (.12 + Math.sqrt(g) * (.85 + kk * .42)) * (1 + f * .6), 2, f * (3 + kk), (u, w) -> fade(mix(0xFFFFFF, 0xA9DDF7, w), a * (1 - w) * (.95f - kk * .2f))); }
        });
        light(o, p, "energy", m -> {
            m.tube(g -> v(0, 0, L * head + .5 - g * L * .8), 12, 8, g -> .05 + g * .32, 2, f * 5, (u, w) -> fade(0x8FD8FF, a * (1 - w)));
            Random r = new Random(s.seed); for (int i = 0; i < 12; i++) { double q = r.nextDouble() * 6.28, d = .5 + r.nextDouble() * 1.1; float z = r.nextFloat() * L, l = 1.2f + r.nextFloat() * 2; m.tube(g -> v(Math.cos(q) * d, Math.sin(q) * d, z + l * g - l + head * 1.5), 2, 3, g -> .035 * Math.sin(Math.min(1, g + .02) * Math.PI), 1, 0, (u, w) -> fade(0xE8F8FF, a)); }
        });
        for (int k = 0; k < 3; k++) {
            float q = Math.clamp(f * 1.8f - k * .22f, 0f, 1f); int kk = k; if (q <= 0) continue;
            p.pushPose(); p.translate(0, 0, L * (.08 + .34 * kk)); p.mulPose(Axis.XP.rotationDegrees(90));
            light(o, p, "energy", m -> { float e = (.5f + out(q) * 1.5f) * (1 - kk * .2f); m.disk(e, e + .4f, 32, 0, 3, q + kk, fade(0xD8F4FF, 1 - q), fade(0x6FC4F0, 0)); });
            p.popPose();
        }
        p.popPose();
    }

    private static void windBurst(PoseStack p, SubmitNodeCollector o, float t, float f) {
        sheer(o, p, "wind", m -> {
            for (int k = 0; k < 3; k++) { float q = out(f * 1.3f - k * .12f), r = .5f + q * (4.5f - k); m.disk(r * .55f, r, 32, .08f + k * .12f, 4, t * .05f * (k + 1), fade(0xFFFFFF, 0), fade(0xDDF5FF, (1 - f) * .9f)); }
            for (int k = 0; k < 2; k++) { float q = k; m.spin(8, 20, g -> v(.7 + g * 1.2 + q * .5, g * 9 * out(f * 1.5f), g * 3 + t * .1), 2, -t * .09f, 0, 2, (u, w) -> fade(0xE8F8FF, (1 - f) * (1 - w) * .8f)); }
        });
        light(o, p, "star", m -> m.flat(3 * out(f * 2), .05f, 0, fade(0x9FDCFF, 1 - f)));
    }

    private static void tornado(State s, PoseStack p, SubmitNodeCollector o, float t, float near) {
        float H = s.size + 2, in = out(t / 10), end = Math.clamp((s.life - t) / 8f, 0f, 1f), view = Math.clamp((near - 1.5f) / 5f, .16f, 1f), a = in * end * view;
        sheer(o, p, "wind", m -> {
            for (int k = 0; k < 4; k++) {
                float kk = k, al = a * (.95f - k * .2f);
                m.spin(12, 26, g -> v((.6 + kk * .4) + Math.pow(g, 1.4) * (3.2 + kk * 1.2), g * H * in, g * 2.6 + t * .11), 3, -t * (.05f + .018f * k), g(t, k), g(t, k) + 2.5f, (u, w) -> fade(mix(0xB4DCF0, 0xFFFFFF, w), al * (float) Math.min(1, (1 - w) * 4)));
            }
            for (int k = 0; k < 3; k++) { float r = 3.5f + k * 3.2f; m.disk(r - 2.6f, r, 40, .07f + k * .03f, 5, -t * (.03f - k * .006f), fade(0xFFFFFF, a * .8f), fade(0xCFEFFF, a * .15f)); }
            m.spin(3, 26, g -> v(1.2 + g * 4.2, g * 1.7 * in, 0), 4, -t * .07f, 0, 1, (u, w) -> fade(0xE6DCC8, a * .8f * (1 - w)));
        });
        light(o, p, "energy", m -> m.spin(10, 14, g -> v(.35 + g * g * 1.8, g * H * in, g * 2.6 + t * .11), 2, -t * .12f, t * .05f, t * .05f + 2, (u, w) -> fade(0x7CCBF5, a * .5f * (1 - w))));
        solid(o, p, "rock", m -> {
            Random r = new Random(s.seed);
            for (int i = 0; i < 26; i++) {
                float h = (r.nextFloat() + t * .012f * (.5f + r.nextFloat())) % 1, rad = .9f + (float) Math.pow(h, 1.4) * 5, sz = .1f + r.nextFloat() * .22f; double an = r.nextFloat() * 6.28 - t * (.32 - h * .12);
                if (view > .5f) m.cube(v(Math.cos(an) * rad, h * H * .95 * in, Math.sin(an) * rad), sz * in * end, t * .2f + i, 0xFFFFFFFF, 0xFFC8C8C8, 0xFFB0B0B0);
            }
        });
    }

    private static float g(float t, int k) { return -t * (.03f + .01f * k); }

    // ---- shared: a power that is armed and waiting ----

    private static void armed(State s, PoseStack p, SubmitNodeCollector o, float t, float f, String sigil, int c) {
        float a = Math.min(1, t / 4) * (1 - f * f);
        light(o, p, sigil, m -> { m.flat(1.9f, .06f, t * .09f, fade(c, a)); m.flat(1.1f, .09f, -t * .14f, fade(c, a * .8f)); });
        light(o, p, "star", m -> m.flat(2.6f, .04f, 0, fade(c, a * .5f)));
        if (s.own) return;
        light(o, p, "runes", m -> m.spin(1, 24, g -> v(.95, .55 + g * .42 + Math.sin(t * .15) * .1, 0), 1, t * .03f, 1, 0, (u, w) -> fade(c, a)));
        light(o, p, "runes", m -> m.spin(1, 24, g -> v(.75, 1.35 + g * .32 - Math.sin(t * .15) * .1, 0), 1, -t * .04f, 1, 0, (u, w) -> fade(c, a * .8f)));
        sheer(o, p, c == 0xA04BFF ? "void" : "fire", m -> { for (int i = 0; i < 6; i++) { double q = i * Math.PI / 3 + t * .18; Vector3f b = v(Math.cos(q) * 1.25, .75 + Math.sin(t * .2 + i) * .3, Math.sin(q) * 1.25); m.shard(b, new Vector3f(b).add(0, .55f, 0), .12f, fade(0xFFFFFF, a), fade(0xD0B0FF, a)); } });
    }

    // ---- Void Fall ----

    private static void voidImpact(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float up = out(t / 4) * (1 - Math.max(0, f - .55f) / .45f);
        sheer(o, p, "void", m -> {
            Random r = new Random(s.seed);
            for (int i = 0; i < 22; i++) { double a = i * 2.399; float d = .5f + i * .13f, h = (2.6f - i * .08f) * up * (.7f + r.nextFloat() * .5f); Vector3f b = v(Math.cos(a) * d, -.1, Math.sin(a) * d); m.shard(b, v(Math.cos(a) * (d + h * .5), h, Math.sin(a) * (d + h * .5)), .2f + r.nextFloat() * .12f, fade(0xFFFFFF, .95f), fade(0xC89CFF, .95f)); }
        });
        rings(p, o, f, 6, 0xA04BFF, 2);
        light(o, p, "crack", m -> m.flat(4.5f, .05f, 0, fade(0xB060FF, 1 - f)));
        light(o, p, "sigil_void", m -> m.flat(3.2f * out(f * 3), .08f, t * .05f, fade(0xC080FF, 1 - f)));
    }

    private static void rings(PoseStack p, SubmitNodeCollector o, float f, float r, int c, int n) {
        light(o, p, "energy", m -> { for (int k = 0; k < n; k++) { float q = Math.clamp(f * 1.35f - k * .16f, 0f, 1f), e = out(q) * r; m.disk(e * .72f, e, 48, .12f + k * .1f, 6, k * .3f, fade(c, 0), fade(c, (1 - q) * 1.0f)); m.spin(1, 48, g -> v(e, g * .9 * (1 - q), 0), 8, 0, 0, 1, (u, w) -> fade(c, (1 - q) * (1 - w))); } });
    }

    private static void tendril(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float len = s.end.length(), a = 1 - f * f * f, r = .32f * (1 - f * .6f);
        Vector3f dir = new Vector3f(s.end);
        p.pushPose(); p.translate(0, 1.15, 0); dir.sub(0, 1.15f, 0); float L = dir.length(); face(p, dir);
        if (s.own) p.translate(0, -.35, .6);
        sheer(o, p, "void", m -> { for (int k = 0; k < 3; k++) { double st = k * 2.094 + t * .5; m.tube(g -> helix(g, L, L * .16, st, r * (.35 + Math.sin(g * Math.PI))), 30, 5, g -> .085 * (1.2 - g * .5), L * .5f, -t * .14f, (u, w) -> fade(0xFFFFFF, a)); } });
        light(o, p, "energy", m -> m.tube(g -> v(Math.sin(g * 9 + t) * .05, Math.cos(g * 7 + t) * .05, g * L), 14, 6, g -> .1, L * .3f, -t * .2f, (u, w) -> fade(0x9A4AF0, a)));
        p.translate(0, 0, L);
        for (int k = 0; k < 2; k++) { p.pushPose(); p.mulPose(Axis.XP.rotationDegrees(90)); int kk = k; light(o, p, "sigil_void", m -> m.flat(.9f + kk * .5f, -.1f, t * (.15f - .3f * kk), fade(0xB060FF, a))); p.popPose(); }
        p.popPose();
    }

    private static void blackHole(State s, PoseStack p, SubmitNodeCollector o, float t, CameraRenderState cam) {
        float left = s.life - t, k = out(t / 12) * Math.min(1, left / 5f + .25f), R = s.size * k;
        // arms of dust dragged in from the whole radius
        sheer(o, p, "void", m -> { for (int i = 0; i < 6; i++) { double st = i * Math.PI / 3, wob = i; m.ribbon(g -> { double r = R * 1.2 + (13 - R) * (1 - g) * (1 - g), an = st + g * 5.2 + t * .1; return v(Math.cos(an) * r, -2.6 * (1 - g) * (1 - g) + Math.sin(g * 9 + wob) * .25, Math.sin(an) * r); }, g -> v(0, .5 * (1 - g) + .1, 0), 40, 5, -t * .06f, (u, w) -> fade(0xFFFFFF, k * u * .8f)); } });
        light(o, p, "star", m -> m.flat(20 * k, -3.9f, 0, fade(0x4A14A0, .6f * k)));
        light(o, p, "sigil_void", m -> m.flat(9 * k, -3.85f, -t * .03f, fade(0x8A35FF, .8f * k)));
        solid(o, p, "white", m -> m.sphere(R, 14, 1, 1, 0, 0, (u, w) -> 0xFF000000));
        p.pushPose(); p.mulPose(cam.orientation); p.mulPose(Axis.ZP.rotationDegrees(14)); p.mulPose(Axis.XP.rotationDegrees(17));
        light(o, p, "disk", m -> { for (int i = 0; i < 3; i++) { m.disk(R * 1.16f, R * (2.3f + i * .75f), 56, (i - 1) * .05f * R, 3, t * (.05f - i * .012f), fade(0xFFFFFF, k), fade(0xC080FF, k * .7f)); } });
        light(o, p, "white", m -> { m.disk(R * 1.14f, R * 2.1f, 56, 0, 1, 0, fade(0xFFD9C8, k * .85f), fade(0x6A20C0, 0)); m.disk(R * 1.5f, R * 4.2f, 56, 0, 1, 0, fade(0x7A30D8, k * .5f), fade(0x200050, 0)); });
        p.popPose();
        // light bent over the top of it, always facing you
        p.pushPose(); p.mulPose(cam.orientation); p.mulPose(Axis.XP.rotationDegrees(90));
        light(o, p, "disk", m -> m.disk(R * 1.03f, R * 1.75f, 56, 0, 3, -t * .05f, fade(0xFFFFFF, k), fade(0x9A4AF0, k * .5f)));
        light(o, p, "white", m -> m.disk(R * 1.01f, R * 1.09f, 56, 0, 1, 0, fade(0xF4E4FF, k), fade(0xA060FF, k * .3f)));
        p.popPose();
        light(o, p, "energy", m -> { Random r = new Random((long) (t / 2) + s.seed); for (int i = 0; i < 3; i++) { Vector3f d = ball(1, r.nextFloat(), .25f + r.nextFloat() * .5f); m.bolt(r.nextLong(), new Vector3f(d).mul(R), new Vector3f(d).mul(R * 2.4f), .25f, .03f, 1, fade(0xD8A8FF, k)); } });
    }

    private static void nova(State s, PoseStack p, SubmitNodeCollector o, float t, float f, int c, String tex) {
        float r = s.size * out(f * 1.2f);
        light(o, p, "energy", m -> m.sphere(r, 14, 4, 3, t * .03f, 0, (u, w) -> fade(c, (1 - f) * .55f)));
        light(o, p, "white", m -> m.sphere(s.size * .45f * (1 - out(f * 2.5f)), 10, 1, 1, 0, 0, (u, w) -> fade(0xF0E0FF, 1 - f)));
        for (int k = 0; k < 3; k++) { int kk = k; p.pushPose(); p.mulPose(Axis.XP.rotationDegrees(k * 55)); p.mulPose(Axis.ZP.rotationDegrees(k * 35)); light(o, p, "disk", m -> m.disk(r * .8f, r * (1.25f + kk * .1f), 56, 0, 4, t * .05f, fade(0xFFFFFF, 1 - f), fade(c, 0))); p.popPose(); }
        sheer(o, p, tex, m -> { Random q = new Random(s.seed); for (int i = 0; i < 34; i++) { Vector3f d = ball(1, q.nextFloat(), q.nextFloat()); float l = r * (.8f + q.nextFloat() * .6f); m.shard(new Vector3f(d).mul(l), new Vector3f(d).mul(l + 1.8f * (1 - f)), .22f * (1 - f) + .02f, fade(0xFFFFFF, 1 - f), fade(0xD0B0FF, 1 - f)); } });
    }

    // ---- Thunder ----

    private static void skyBolt(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        boolean on = t < 4 || t > 5 && t < 8; float a = on ? 1 : .25f * (1 - f), w = s.size; Vector3f top = v(4, 46, 3), zero = v(0, 0, 0);
        light(o, p, "white", m -> { long sd = s.seed + (t > 5 ? 1 : 0); m.bolt(sd, top, zero, 1.5f, .5f * w, 5, fade(s.color, a * .28f)); m.bolt(sd, top, zero, 1.5f, .24f * w, 5, fade(s.color, a * .6f)); m.bolt(sd, top, zero, 1.5f, .1f * w, 5, fade(0xFFFFFF, a)); });
        light(o, p, "white", m -> { Random r = new Random(s.seed + (long) (t / 2)); for (int i = 0; i < 7; i++) { double an = r.nextDouble() * 6.28, d = (1.2 + r.nextDouble() * 2) * w; m.bolt(r.nextLong(), v(0, .15, 0), v(Math.cos(an) * d, .1, Math.sin(an) * d), .3f, .035f, 1, fade(mix(s.color, 0xFFFFFF, .4f), 1 - f)); } });
        light(o, p, "star", m -> m.flat(4 * w * out(f * 4), .05f, 0, fade(s.color, 1 - f)));
        light(o, p, "crack", m -> m.flat(2.4f * w, .06f, s.seed, fade(s.color, 1 - f)));
        p.scale(w, w, w); rings(p, o, f, 3.2f, s.color, 1);
    }

    private static void comet(State s, PoseStack p, SubmitNodeCollector o, float t, int c) {
        p.pushPose(); p.translate(0, s.height / 2, 0); face(p, s.end);
        float a = Math.min(1, t / 3) * (s.own ? .35f : 1);
        light(o, p, "energy", m -> { for (int k = 0; k < 3; k++) { float kk = k; m.tube(g -> v(0, 0, 1.6 - g * (5 + kk * 1.5)), 12, 12, g -> (.35 + kk * .28) * Math.sqrt(Math.sin(Math.min(1, g * 1.15 + .02) * Math.PI) + .02) * 1.7, 2, t * (.12f + k * .05f), (u, w) -> fade(mix(0xFFFFFF, c, w * 1.6f), a * (1 - w) * (.55f - kk * .14f))); } });
        light(o, p, "white", m -> { Random r = new Random((long) (t) + s.seed); for (int i = 0; i < 5; i++) { double q = r.nextDouble() * 6.28; m.bolt(r.nextLong(), v(Math.cos(q) * .7, Math.sin(q) * .7, .8), v(Math.cos(q + 1) * 1.1, Math.sin(q + 1) * 1.1, -4), .35f, .03f, 1, fade(0xD8F0FF, a)); } });
        p.popPose();
    }

    private static void odin(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float a = Math.min(1, t / 10) * Math.min(1, (s.life - t) / 10), R = s.size; int c = 0x5FB8FF;
        light(o, p, "sigil_thunder", m -> { m.flat(R * out(t / 14), .06f, t * .02f, fade(c, a * .9f)); m.flat(R * .5f * out(t / 14), .09f, -t * .035f, fade(0xFFE08A, a * .8f)); });
        light(o, p, "star", m -> m.flat(R * 1.2f, .04f, 0, fade(0x2A6CC0, a * .5f)));
        // a storm turning overhead
        sheer(o, p, "cloud", m -> { for (int k = 0; k < 4; k++) m.disk(.3f, R * (1.25f - k * .17f), 40, 8.2f - k * .45f, 3, t * (.008f + k * .004f), fade(0xFFFFFF, a * .95f), fade(0xBFD4F0, a * .25f)); });
        float flash = (int) (t / 3) % 5 == 0 ? 1 : .25f;
        light(o, p, "cloud", m -> m.disk(.3f, R, 40, 7f, 3, t * .02f, fade(0xA8D8FF, a * flash), fade(c, 0)));
        light(o, p, "white", m -> { Random r = new Random((long) (t / 3) * 31 + s.seed); for (int i = 0; i < 5; i++) { double q = r.nextDouble() * 6.28, d = 2.5 + r.nextDouble() * (R - 2.5); Vector3f g = v(Math.cos(q) * d, .1, Math.sin(q) * d), h = v(Math.cos(q + .6) * d * .7, 7.2, Math.sin(q + .6) * d * .7); m.bolt(r.nextLong(), h, g, .7f, .11f, 3, fade(c, a * .5f)); } r = new Random((long) (t / 3) * 31 + s.seed); for (int i = 0; i < 5; i++) { double q = r.nextDouble() * 6.28, d = 2.5 + r.nextDouble() * (R - 2.5); Vector3f g = v(Math.cos(q) * d, .1, Math.sin(q) * d), h = v(Math.cos(q + .6) * d * .7, 7.2, Math.sin(q + .6) * d * .7); m.bolt(r.nextLong(), h, g, .7f, .045f, 3, fade(0xFFFFFF, a)); } });
        if (s.own) return;
        for (int k = 0; k < 2; k++) { int kk = k; p.pushPose(); p.translate(0, 1, 0); p.mulPose(Axis.ZP.rotationDegrees(k == 0 ? 24 : -24)); p.mulPose(Axis.YP.rotationDegrees(t * (k == 0 ? 5 : -5))); light(o, p, "runes", m -> m.spin(1, 28, g -> v(1.25 + kk * .25, g * .42 - .21, 0), 1, 0, 1, 0, (u, w) -> fade(kk == 0 ? 0xFFE08A : c, a))); p.popPose(); }
        light(o, p, "white", m -> { Random r = new Random((long) (t / 2) + s.seed); for (int i = 0; i < 5; i++) { Vector3f d = ball(1, r.nextFloat(), .15f + r.nextFloat() * .7f); m.bolt(r.nextLong(), v(d.x * .35, 1 + d.y * .7, d.z * .35), v(d.x * 1.5, 1 + d.y * 1.4, d.z * 1.5), .22f, .025f, 1, fade(0xE0F4FF, a)); } });
    }

    // ---- Ignis ----

    private static void wings(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float a = Math.min(1, t / 8) * Math.min(1, (s.life - t) / 8);
        light(o, p, "star", m -> m.flat(2.4f, .05f, 0, fade(0xFF6A14, a * .7f)));
        light(o, p, "sigil_war", m -> m.flat(1.7f, .07f, t * .05f, fade(0xFF8A2A, a)));
        if (s.own) return;
        p.pushPose(); p.translate(0, s.height * .72, 0); p.mulPose(Axis.YP.rotationDegrees(-s.yaw)); p.translate(0, 0, -.28);
        float flap = (float) Math.sin(t * .22) * .16f;
        for (int layer = 0; layer < 2; layer++) {
            int ly = layer;
            Consumer<Mesh> w = m -> { for (int side = -1; side <= 1; side += 2) for (int k = 0; k < 7; k++) {
                float sd = side, kk = k; double an = 1.15 - k * .3 + flap * (1 + k * .2); float len = (2.9f - k * .24f) * out(t / 10) * (ly == 0 ? 1 : .86f);
                m.ribbon(g -> v(sd * Math.cos(an - g * .35) * len * g, Math.sin(an - g * .35) * len * g + Math.sin(t * .3 + g * 5 + kk) * .05 * g, -.25 * g - kk * .035 - g * g * .5), g -> v(0, .42 * (1 - g * g) + .03, 0), 10, 1, -t * .07f - kk * .3f, (u, x) -> fade(mix(0xFFFFFF, 0xFFB070, u), a * (1 - u * u) * (ly == 0 ? .95f : .7f)));
            } };
            if (layer == 0) sheer(o, p, "fire", w); else light(o, p, "fire_glow", w);
        }
        p.popPose();
    }

    private static void fireBlast(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float r = (1.2f + s.size * 1.5f) * out(f * 1.5f), a = 1 - f;
        light(o, p, "fire_glow", m -> m.sphere(r * .75f, 10, 3, 2, -t * .05f, t * .09f, (u, w) -> fade(0xFFE0A0, a)));
        light(o, p, "fire_glow", m -> m.sphere(r, 10, 4, 2, t * .02f, t * .06f, (u, w) -> fade(0xFFFFFF, a)));
        sheer(o, p, "fire", m -> { m.sphere(r * 1.12f, 10, 3, 2, -t * .02f, t * .08f, (u, w) -> fade(0xFFFFFF, a * .8f)); Random q = new Random(s.seed); for (int i = 0; i < 18; i++) { Vector3f d = ball(1, q.nextFloat(), q.nextFloat() * .7f); m.shard(new Vector3f(d).mul(r * .8f), new Vector3f(d).mul(r * (1.3f + q.nextFloat() * .7f)), .2f * a + .03f, fade(0xFFFFFF, a), fade(0xFFC080, a)); } });
        rings(p, o, f, r * 2, 0xFF7A1F, 2);
    }

    private static void lance(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        Vector3f d = new Vector3f(s.end); float L = d.length(), head = out(f * 2.4f), a = 1 - f * f;
        p.pushPose(); face(p, d);
        light(o, p, "white", m -> m.tube(g -> v(0, 0, g * L * head), 6, 8, g -> .11 * a + .01, 1, 0, (u, w) -> fade(0xFFF2C0, a)));
        light(o, p, "fire_glow", m -> m.tube(g -> v(0, 0, g * L * head), 16, 10, g -> (.22 + .34 * g) * (1.1 - f * .5), L * .25f, -t * .2f, (u, w) -> fade(0xFFFFFF, a)));
        sheer(o, p, "fire", m -> { for (int k = 0; k < 3; k++) { double st = k * 2.094 - t * .6; m.ribbon(g -> helix(g, L * head, L * .11, st, .35 + .4 * g), g -> { Vector3f h = helix(g, L, L * .11, st, 1); return v(h.x * .26, h.y * .26, 0); }, 28, L * .2f, -t * .16f, (u, w) -> fade(0xFFFFFF, a * .95f)); } });
        // a phoenix rides the front of the flame
        p.translate(0, 0, L * head); float flap = (float) Math.sin(t * 1.1) * .5f, k = 1.7f;
        light(o, p, "star", m -> m.card(1.5f, 1.5f, .1f, fade(0xFF9A3C, a)));
        for (int pass = 0; pass < 2; pass++) (pass == 0 ? (Inker) FxRenderer::sheer : (Inker) FxRenderer::light).draw(o, p, pass == 0 ? "fire" : "fire_glow", m -> { for (int sd = -1; sd <= 1; sd += 2) for (int i = 0; i < 5; i++) { float q = i, side = sd; m.ribbon(g -> v(side * g * (2.1 - q * .22) * k, g * (.9 - q * .2) * k + flap * g * g, -.25 - q * .28 - g * (.5 + q * .25)), g -> v(0, 0, .26 * (1 - g) + .03), 7, 1, t * .05f, (u, w) -> fade(0xFFFFFF, a * (1 - u * .6f))); } m.shard(v(0, .05, -.9), v(0, .22, .75), .3f, fade(0xFFFFFF, a), fade(0xFFE0A0, a)); for (int i = -1; i <= 1; i++) { float q = i; m.ribbon(g -> v(q * .3 * g, Math.sin(g * 4 + t * .5) * .12, -.9 - g * 2.4), g -> v(.12 * (1 - g) + .02, 0, 0), 8, 1, -t * .1f, (u, w) -> fade(0xFFD8A0, a * (1 - u))); } });
        p.popPose();
    }

    // ---- War Lord ----

    private static void iron(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float end = Math.min(1, (s.life - t) / 8); int c = 0xE03A40;
        light(o, p, "sigil_war", m -> m.flat(1.6f, .06f, t * .03f, fade(c, end * .9f)));
        if (s.own) return;
        float settle = Math.clamp((t - 22) / 20, 0f, 1f), pulse = .82f + .18f * (float) Math.sin(t * .25);
        sheer(o, p, "plate", m -> { for (int row = 0; row < 3; row++) for (int i = 0; i < 6; i++) {
            float q = out((t - row * 3 - i * 1.2f) / 9), r = 3.2f - 2.38f * q + (1 - end) * 2, a = q * end * (1 - settle * .45f) * pulse; double an = i * Math.PI / 3 + row * .52 + (1 - q) * 2.5 + t * .012 * (row % 2 == 0 ? 1 : -1), w = .36; float y = .12f + row * .66f + (1 - q) * .8f;
            Vector3f x = v(-Math.sin(an) * w, 0, Math.cos(an) * w), n = v(Math.cos(an) * r, y, Math.sin(an) * r), in = v(Math.cos(an) * .09, 0, Math.sin(an) * .09);
            m.quad(new Vector3f(n).sub(x).add(0, .58f, 0).sub(in), new Vector3f(n).add(x).add(0, .58f, 0).sub(in), new Vector3f(n).add(x).add(in), new Vector3f(n).sub(x).add(in), 0, 0, 1, 1, fade(0xFFFFFF, a), fade(0xC8B0B0, a)); } });
        if (t < 26) rings(p, o, (t - 6) / 20, 3.4f, c, 2);
    }

    private static void smash(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float R = s.size, back = 1 - Math.max(0, f - .6f) / .4f;
        solid(o, p, "rock", m -> { Random r = new Random(s.seed); for (int ring = 0; ring < 3; ring++) { int n = 7 + ring * 4; float q = out((t - ring * 2) / 5) * back; for (int i = 0; i < n; i++) { double a = i * 2 * Math.PI / n + ring * .3 + r.nextDouble() * .25; float d = R * (.34f + ring * .3f), h = (1.1f + ring * .55f + r.nextFloat() * .7f) * q; m.shard(v(Math.cos(a) * d, -.25, Math.sin(a) * d), v(Math.cos(a) * (d + h * .6), h - .2, Math.sin(a) * (d + h * .6)), .28f + r.nextFloat() * .2f, 0xFFA89C94, 0xFFFFFFFF); } } });
        light(o, p, "crack", m -> { m.flat(R * 1.35f * out(t / 4), .06f, 0, fade(0xFF3A2A, 1 - f)); m.flat(R * 1.1f * out(t / 4), .07f, 1.9f, fade(0xFF8A4A, (1 - f) * .8f)); });
        rings(p, o, f * 1.2f, R * 1.7f, 0xE03030, 3);
        light(o, p, "sigil_war", m -> m.flat(R * out(t / 5), .09f, t * .02f, fade(0xFF4040, 1 - f)));
        solid(o, p, "rock", m -> { Random r = new Random(s.seed + 5); for (int i = 0; i < 24; i++) { double a = r.nextDouble() * 6.28; float sp = .12f + r.nextFloat() * .2f, up = .45f + r.nextFloat() * .35f, y = up * t - .04f * t * t; if (y > 0) m.cube(v(Math.cos(a) * (1.5 + sp * t), y, Math.sin(a) * (1.5 + sp * t)), .1f + r.nextFloat() * .16f, t * .3f + i, 0xFFFFFFFF, 0xFFC0C0C0, 0xFFB0B0B0); } });
    }

    private static void executor(State s, PoseStack p, SubmitNodeCollector o, float t, float f, CameraRenderState cam) {
        float fall = Math.clamp((t - 4) / 3, 0f, 1f), sw = fall * fall, a = Math.min(1, t / 3) * (1 - Math.max(0, f - .6f) / .4f);
        p.pushPose(); Vector3f e = cam.orientation.getEulerAnglesYXZ(new Vector3f()); p.mulPose(Axis.YP.rotation(e.y)); p.translate(-3.1, 1.9, 0); p.scale(a, a, a);
        // a solid headsman's axe chopping down, with the swing burning behind it
        for (int k = 0; k < 7; k++) {
            float turn = 38 - 124 * Math.max(0, sw - k * .07f * fall); int kk = k; p.pushPose(); p.mulPose(Axis.ZP.rotationDegrees(turn));
            if (k == 0) { solid(o, p, "axe", m -> { for (int i = -4; i <= 4; i++) { m.at(i * .025f); m.card(2.1f, 2.1f, 2f, 0xFFFFFFFF); } m.at(0); }); light(o, p, "axe_glow", m -> { m.at(.13f); m.card(2.1f, 2.1f, 2f, fade(0xFFFFFF, a)); m.at(-.13f); m.card(2.1f, 2.1f, 2f, fade(0xFFFFFF, a)); m.at(0); }); }
            else if (fall > 0 && fall < 1 || t < 10) light(o, p, "axe_glow", m -> m.card(2.1f, 2.1f, 2f, fade(0xFF5040, a * (1 - kk / 7f) * fall)));
            p.popPose();
        }
        p.popPose();
        if (fall >= 1) { rings(p, o, (t - 7) / (s.life - 7), 4, 0xFF3030, 2); light(o, p, "crack", m -> m.flat(2.6f, .06f, 0, fade(0xFF3A2A, a))); }
    }

    // ---- Doom ----

    private static void slash(State s, PoseStack p, SubmitNodeCollector o, float f) {
        Random r = new Random(s.seed); p.pushPose(); p.translate(0, s.height * .58, 0); p.mulPose(Axis.YP.rotationDegrees(r.nextFloat() * 360)); p.mulPose(Axis.ZP.rotationDegrees((r.nextBoolean() ? 1 : -1) * (35 + r.nextFloat() * 30)));
        float head = out(f * 1.8f), tail = out(f * 1.8f - .7f), a = 1 - f * f;
        for (int k = 0; k < 3; k++) {
            int kk = k; float wide = new float[]{.62f, .34f, .1f}[k];
            light(o, p, k == 2 ? "white" : "energy", m -> m.ribbon(g -> { double q = (tail + (head - tail) * g) * 4.4 - .4; return v(Math.cos(q) * 1.3, 0, Math.sin(q) * 1.3); }, g -> { double q = (tail + (head - tail) * g) * 4.4 - .4; float w = wide * bump(g); return v(Math.cos(q) * w * .7, w * .7, Math.sin(q) * w * .7); }, 22, 1, f, (u, w) -> fade(kk == 2 ? 0xF0FFF2 : kk == 1 ? 0x9CFFAE : s.color, a)));
        }
        light(o, p, "star", m -> { p(m, .9f * (1 - f), a); });
        p.popPose();
    }

    private static void p(Mesh m, float r, float a) { m.card(r, r, 0, fade(0x9CFFAE, a)); }

    private static void beam(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        Vector3f d = new Vector3f(s.end); float L = d.length(), head = out(f * 3.5f), a = f < .6f ? 1 : 1 - (f - .6f) / .4f, th = (1.1f - f * .5f) * (.9f + .1f * (float) Math.sin(t * 3)); int c = 0x2BFF55;
        p.pushPose(); face(p, d);
        light(o, p, "white", m -> m.tube(g -> v(0, 0, g * L * head), 4, 8, g -> .13 * th, 1, 0, (u, w) -> fade(0xF0FFF0, a)));
        light(o, p, "energy", m -> { m.tube(g -> v(0, 0, g * L * head), 10, 10, g -> .3 * th, L * .2f, -t * .3f, (u, w) -> fade(c, a)); m.tube(g -> v(0, 0, g * L * head), 10, 12, g -> .5 * th, L * .12f, -t * .18f, (u, w) -> fade(0x0E8A2A, a)); });
        light(o, p, "white", m -> { for (int k = 0; k < 2; k++) { double st = k * Math.PI + t * .7; m.tube(g -> helix(g, L * head, L * .13, st, .52), 40, 4, g -> .035, 1, 0, (u, w) -> fade(0x9CFFAE, a)); } Random r = new Random((long) t + s.seed); for (int i = 0; i < 4; i++) { float z = r.nextFloat() * L * head; double q = r.nextDouble() * 6.28; m.bolt(r.nextLong(), v(0, 0, z), v(Math.cos(q) * 1.1, Math.sin(q) * 1.1, z + 1.2), .25f, .022f, 0, fade(0xB8FFC4, a)); } });
        for (int k = 0; k < 7; k++) { float z = .7f + k * L / 7.5f; if (z > L * head) break; float q = Math.clamp(f * 2.2f - z / L * .6f, 0f, 1f); int kk = k; p.pushPose(); p.translate(0, 0, z); p.mulPose(Axis.XP.rotationDegrees(90)); light(o, p, k == 0 ? "sigil_doom" : "runes", m -> { if (kk == 0) m.flat(1.15f, 0, t * .2f, fade(0x46FF6A, a)); else m.disk(.55f + q * .5f, .95f + q * .7f, 24, 0, 1, t * .03f, fade(c, a * (1 - q * .7f)), fade(c, a * (1 - q * .7f))); }); p.popPose(); }
        p.popPose();
        if (head > .95f) { p.pushPose(); p.translate(d.x, d.y, d.z); light(o, p, "energy", m -> m.sphere(.5f + f * 1.3f, 8, 3, 2, t * .05f, 0, (u, w) -> fade(c, a))); light(o, p, "white", m -> m.sphere(.45f * (1 - f), 8, 1, 1, 0, 0, (u, w) -> fade(0xE8FFE8, a))); p.popPose(); }
    }

    private static void portal(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float a = bump(Math.min(1, f * 1.1f)), R = s.size; int c = 0x2BFF55;
        light(o, p, "sigil_doom", m -> { m.flat(R, .05f, t * .08f, fade(c, a)); m.flat(R, 2.4f * out(f * 1.6f), -t * .08f, fade(c, a * .8f)); });
        light(o, p, "runes", m -> { for (int k = 0; k < 3; k++) { float y = (f * 2.4f + k * .8f) % 2.4f; m.spin(1, 24, g -> v(R * .8, y + g * .4, 0), 1, t * .02f * (y > 1 ? 1 : -1), 1, 0, (u, w) -> fade(c, a)); } });
        light(o, p, "energy", m -> m.spin(4, 24, g -> v(R * .75, g * 2.4, 0), 3, t * .02f, -t * .06f, 1 - t * .06f, (u, w) -> fade(0x1FBF3E, a * (1 - w * .7f))));
    }

    private static void rise(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float a = Math.min(1, t / 6) * (1 - f * f); int c = 0x2BFF55;
        light(o, p, "sigil_doom", m -> { m.flat(6 * out(t / 15), .06f, t * .03f, fade(c, a)); m.flat(3 * out(t / 15), .1f, -t * .05f, fade(0xB0FFBC, a)); });
        light(o, p, "star", m -> m.flat(8, .04f, 0, fade(0x128A2C, a)));
        light(o, p, "energy", m -> { for (int k = 0; k < 2; k++) { float kk = k; m.spin(6, 20, g -> v((1.1 + kk * .9) * (1 - f * .6), g * 70 * out(t / 10), 0), 3, t * .03f, -t * .1f * (1 + k), 9 - t * .1f * (1 + k), (u, w) -> fade(kk == 0 ? 0x8CFFA0 : c, a * (s.own ? .3f : .8f) * (1 - w))); } });
        light(o, p, "runes", m -> { for (int k = 0; k < 4; k++) { float y = (t * .09f + k * 1.5f) % 6; m.spin(1, 30, g -> v(2.6, y + g * .6, 0), 1, t * .015f, 1, 0, (u, w) -> fade(c, a * (1 - y / 6))); } });
    }

    private static void planet(State s, PoseStack p, SubmitNodeCollector o, float t, CameraRenderState cam) {
        float R = s.size / 2 * out(t / 50), fall = Math.clamp(s.end.y, 0f, 1f), pulse = .75f + .25f * (float) Math.sin(t * .12); int c = 0x46FF6A;
        p.pushPose(); p.mulPose(Axis.ZP.rotationDegrees(18)); p.mulPose(Axis.YP.rotationDegrees(t * .35f));
        Shade3 sun = (u, w) -> { Vector3f n = ball(1, u, w); double a = Math.toRadians(t * .35); double x = n.x * Math.cos(a) + n.z * Math.sin(a); float l = Math.clamp((float) (x * .62 - n.y * .35 + .42), .1f, 1f); l = (float) Math.ceil(l * 6) / 6; int k = Math.round(255 * l); return 0xFF000000 | k << 16 | Math.min(255, k + 10) << 8 | k; };
        solid(o, p, "planet", m -> m.sphere(R, 22, 4, 2, 0, 0, sun::at));
        light(o, p, "planet_glow", m -> { m.sphere(R * 1.006f, 22, 4, 2, 0, 0, (u, w) -> fade(0xFFFFFF, pulse)); m.sphere(R * 1.02f, 22, 4, 2, 0, 0, (u, w) -> fade(0x60FF80, pulse * .35f)); });
        // pieces already torn off it
        solid(o, p, "planet", m -> { Random r = new Random(77); for (int i = 0; i < 90; i++) { double a = r.nextDouble() * 6.28 + t * .004 * (1 + r.nextDouble()); float d = R * (1.35f + r.nextFloat() * .75f); m.cube(v(Math.cos(a) * d, (r.nextFloat() - .5) * R * .16, Math.sin(a) * d), R * (.012f + r.nextFloat() * .035f), t * .03f + i, 0xFFE0E8E0, 0xFF909890, 0xFF6A706A); } });
        light(o, p, "energy", m -> m.disk(R * 1.3f, R * 2.15f, 64, 0, 5, t * .002f, fade(0x1C7A30, .8f), fade(0x1C7A30, 0)));
        p.popPose();
        p.pushPose(); p.mulPose(cam.orientation); p.mulPose(Axis.XP.rotationDegrees(90));
        light(o, p, "white", m -> { m.disk(R * .97f, R * 1.22f, 64, 0, 1, 0, fade(0x2FBF50, .75f), fade(0x0A3A14, 0)); m.disk(R * .97f, R * 1.05f, 64, 0, 1, 0, fade(0xA0FFB0, .7f), fade(c, 0)); });
        p.popPose();
        if (fall <= 0) return;
        sheer(o, p, "fire", m -> { for (int k = 0; k < 2; k++) { float kk = k; m.spin(10, 30, g -> v(R * (1.06 + kk * .1) * Math.sqrt(1 - Math.pow(Math.max(0, g - .0), 1.6)), -R * .35 + g * R * (3.4 + kk), 0), 5, t * .01f * (k == 0 ? 1 : -1), t * .07f, 3 + t * .07f, (u, w) -> fade(mix(0xFFFFFF, 0x9CFF9C, w), fall * (1 - w) * .9f)); } });
        light(o, p, "fire_glow", m -> m.sphere(R * 1.1f, 16, 6, 3, 0, t * .08f, (u, w) -> fade(0xFFFFFF, fall * Math.clamp(w * 1.6f - .5f, 0f, 1f))));
    }

    private interface Inker { void draw(SubmitNodeCollector o, PoseStack p, String tex, Consumer<Mesh> m); }

    private interface Shade3 { int at(float u, float w); }

    private static void doomImpact(State s, PoseStack p, SubmitNodeCollector o, float t, float f) {
        float R = s.size; int c = 0x2BFF55;
        light(o, p, "energy", m -> { float r = R * out(f * 1.3f); m.sphere(r, 18, 8, 5, t * .01f, 0, (u, w) -> fade(0x2FD24E, (1 - f) * .6f)); m.sphere(r * .8f, 18, 8, 5, -t * .01f, 0, (u, w) -> fade(0x9CFFAE, (1 - f) * .35f)); });
        light(o, p, "white", m -> m.sphere(R * .4f * (1 - out(f * 2.6f)), 12, 1, 1, 0, 0, (u, w) -> fade(0xF4FFF4, 1 - f)));
        light(o, p, "energy", m -> { for (int k = 0; k < 2; k++) { float kk = k; m.spin(8, 24, g -> v((3.2 + kk * 2.6) * (1 - f) * (1 + g * g * 1.5), g * 90 * out(f * 5), 0), 4, t * .02f, -t * .12f, 9 - t * .12f, (u, w) -> fade(kk == 0 ? 0xD8FFE0 : c, (1 - f) * (1 - w) * .9f)); } });
        rings(p, o, f, R * 1.25f, c, 4);
        light(o, p, "crack", m -> { m.flat(R * .7f * out(t / 8), .07f, 0, fade(0x46FF6A, 1 - f)); m.flat(R * .55f * out(t / 8), .08f, 2.1f, fade(0xC8FFCE, 1 - f)); });
        light(o, p, "sigil_doom", m -> m.flat(R * .5f * out(t / 10), .1f, t * .01f, fade(c, 1 - f)));
        solid(o, p, "planet", m -> { Random r = new Random(s.seed); float up = out(t / 6) * (1 - Math.max(0, f - .7f) / .3f); for (int i = 0; i < 46; i++) { double a = i * 2.399; float d = 3 + i * .3f, h = (7.5f - i * .1f) * up * (.5f + r.nextFloat() * .7f); m.shard(v(Math.cos(a) * d, -.4, Math.sin(a) * d), v(Math.cos(a) * (d + h * .55), h, Math.sin(a) * (d + h * .55)), .5f + r.nextFloat() * .5f, 0xFF8A948A, 0xFFF0FFF0); } });
        solid(o, p, "planet", m -> { Random r = new Random(s.seed + 9); for (int i = 0; i < 70; i++) { double a = r.nextDouble() * 6.28; float sp = .25f + r.nextFloat() * .75f, up = .7f + r.nextFloat() * 1.1f, y = up * t - .03f * t * t; if (y > -1) m.cube(v(Math.cos(a) * (2 + sp * t), y, Math.sin(a) * (2 + sp * t)), .2f + r.nextFloat() * .8f, t * .15f + i, 0xFFE8F0E8, 0xFFA0A8A0, 0xFF586058); } });
    }

    // ---- ritual ----

    private static void ritual(State s, PoseStack p, SubmitNodeCollector o, float t) {
        float k = s.size; int c = s.color; float in = Math.min(1, t / 30);
        light(o, p, "sigil_void", m -> m.flat((2.4f + k * 1.6f) * in, .04f, t * (.01f + k * .03f), fade(c, .55f + k * .45f)));
        light(o, p, "sigil_war", m -> m.flat((1.5f + k) * in, .07f, -t * (.015f + k * .04f), fade(c, .5f + k * .4f)));
        light(o, p, "star", m -> m.flat(3 + k * 3, .03f, 0, fade(c, .25f + k * .4f)));
        light(o, p, "energy", m -> { for (int i = 0; i < 4; i++) { double st = i * Math.PI / 2 + t * (.02 + k * .08); m.ribbon(g -> { double a = st + g * 4, r = (1.9 + k) * (1 - g) + .25; return v(Math.cos(a) * r, .1 + g * (1.6 + k * 3), Math.sin(a) * r); }, g -> v(0, .1 + k * .1, 0), 22, 2, -t * .04f, (u, w) -> fade(c, in * (.35f + k * .65f) * bump(u))); } });
        if (k > .25f) light(o, p, "runes", m -> m.spin(1, 30, g -> v(1.5, 1.2 + g * .4 + Math.sin(t * .05) * .1, 0), 1, t * .006f, 1, 0, (u, w) -> fade(c, k)));
        if (k > .6f) light(o, p, "white", m -> { Random r = new Random((long) (t / 3)); for (int i = 0; i < 3; i++) { double a = r.nextDouble() * 6.28; m.bolt(r.nextLong(), v(0, 1.6 + k * 3, 0), v(Math.cos(a) * 3, .1, Math.sin(a) * 3), .35f, .03f, 1, fade(mix(c, 0xFFFFFF, .5f), k)); } });
    }

    /** Drawn around Mjolnir while it flies. The pose already points z along the flight. */
    static void mjolnir(PoseStack p, SubmitNodeCollector o, float t) {
        State s = new State(); s.seed = 99; s.end.set(0, 0, 1); s.height = 0;
        comet(s, p, o, t + 5, 0x5FB8FF);
        light(o, p, "runes", m -> m.tube(g -> v(0, 0, -.5 - g * .5), 1, 20, g -> .7, 1, t * .04f, (u, w) -> fade(0xFFE08A, .9f)));
    }
}
