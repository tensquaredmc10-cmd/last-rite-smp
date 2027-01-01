package com.tensquared.lastrite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

import java.util.Random;

/** Draws simple 3D shapes. Every color is 0xAARRGGBB; for effects made of light, fade dims the color instead of the alpha. */
final class Mesh {
    interface Path { Vector3f at(float f); }
    interface Shade { int at(float u, float v); }

    final VertexConsumer out;
    final PoseStack.Pose pose;
    private final boolean light;

    Mesh(VertexConsumer out, PoseStack.Pose pose, boolean light) { this.out = out; this.pose = pose; this.light = light; }

    static int fade(int rgb, float a) { return Math.round(255 * Math.clamp(a, 0f, 1f)) << 24 | rgb & 0xFFFFFF; }

    static int mix(int a, int b, float t) {
        t = Math.clamp(t, 0f, 1f);
        int r = Math.round(((a >> 16 & 255) * (1 - t)) + (b >> 16 & 255) * t), g = Math.round(((a >> 8 & 255) * (1 - t)) + (b >> 8 & 255) * t), c = Math.round(((a & 255) * (1 - t)) + (b & 255) * t);
        return r << 16 | g << 8 | c;
    }

    static Vector3f v(double x, double y, double z) { return new Vector3f((float) x, (float) y, (float) z); }

    void p(Vector3f a, float u, float w, int c) {
        if (light) { int k = c >>> 24, top = Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255)); c = k * top / 255 << 24 | (c >> 16 & 255) * k / 255 << 16 | (c >> 8 & 255) * k / 255 << 8 | (c & 255) * k / 255; }
        out.addVertex(pose, a.x, a.y, a.z).setColor(c).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
    }

    void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float v0, float u1, float v1, int top, int bottom) {
        p(a, u0, v0, top); p(b, u1, v0, top); p(c, u1, v1, bottom); p(d, u0, v1, bottom);
    }

    /** A wall of rings: radius and height change from f=0 to f=1. */
    void spin(int rings, int sides, Path profile, float uRepeat, float uShift, float v0, float v1, Shade shade) {
        for (int j = 0; j < rings; j++) {
            float f0 = j / (float) rings, f1 = (j + 1f) / rings;
            Vector3f a = profile.at(f0), b = profile.at(f1);  // x = radius, y = height, z = sideways sway angle
            for (int i = 0; i < sides; i++) {
                float s0 = i / (float) sides, s1 = (i + 1f) / sides;
                quad(ring(b, s0), ring(b, s1), ring(a, s1), ring(a, s0), s0 * uRepeat + uShift, v0 + (v1 - v0) * f1, s1 * uRepeat + uShift, v0 + (v1 - v0) * f0, shade.at(s0, f1), shade.at(s0, f0));
            }
        }
    }

    private static Vector3f ring(Vector3f p, float s) { double a = s * Math.PI * 2; return v(Math.cos(a) * p.x + Math.sin(p.z) * p.y * 0.07, p.y, Math.sin(a) * p.x + Math.cos(p.z) * p.y * 0.07); }

    /** Flat ring, texture running around it. */
    void disk(float r0, float r1, int sides, float y, float uRepeat, float uShift, int inner, int outer) {
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
            quad(v(Math.cos(a) * r0, y, Math.sin(a) * r0), v(Math.cos(b) * r0, y, Math.sin(b) * r0), v(Math.cos(b) * r1, y, Math.sin(b) * r1), v(Math.cos(a) * r1, y, Math.sin(a) * r1),
                    i / (float) sides * uRepeat + uShift, 0, (i + 1f) / sides * uRepeat + uShift, 1, inner, outer);
        }
    }

    /** A picture lying flat, such as a sigil. */
    void flat(float size, float y, float turn, int c) {
        Vector3f[] q = new Vector3f[4];
        for (int i = 0; i < 4; i++) { double a = turn + Math.PI / 4 + i * Math.PI / 2; q[i] = v(Math.cos(a) * size * 1.4142, y, Math.sin(a) * size * 1.4142); }
        quad(q[0], q[1], q[2], q[3], 0, 0, 1, 1, c, c);
    }

    /** A picture facing up in the current pose's x-y plane. */
    private float depth;

    /** How far forward the next cards sit, for stacking them into something thick. */
    void at(float z) { depth = z; }

    void card(float w, float h, float y, int c) { float z = depth; quad(v(-w, y + h, z), v(w, y + h, z), v(w, y - h, z), v(-w, y - h, z), 0, 0, 1, 1, c, c); }

    void sphere(float r, int n, float uRepeat, float vRepeat, float uShift, float vShift, Shade shade) {
        for (int j = 0; j < n; j++) for (int i = 0; i < n * 2; i++) {
            float a0 = i / (n * 2f), a1 = (i + 1f) / (n * 2), b0 = j / (float) n, b1 = (j + 1f) / n;
            p(ball(r, a0, b0), a0 * uRepeat + uShift, b0 * vRepeat + vShift, shade.at(a0, b0)); p(ball(r, a1, b0), a1 * uRepeat + uShift, b0 * vRepeat + vShift, shade.at(a1, b0));
            p(ball(r, a1, b1), a1 * uRepeat + uShift, b1 * vRepeat + vShift, shade.at(a1, b1)); p(ball(r, a0, b1), a0 * uRepeat + uShift, b1 * vRepeat + vShift, shade.at(a0, b1));
        }
    }

    static Vector3f ball(float r, float u, float w) { double a = u * Math.PI * 2, b = w * Math.PI; return v(Math.cos(a) * Math.sin(b) * r, Math.cos(b) * r, Math.sin(a) * Math.sin(b) * r); }

    /** A tube along a path. radius and shade take the distance along the path, 0 to 1. */
    void tube(Path path, int steps, int sides, java.util.function.DoubleUnaryOperator radius, float vRepeat, float vShift, Shade shade) {
        Vector3f[] last = null;
        for (int j = 0; j <= steps; j++) {
            float f = j / (float) steps;
            Vector3f c = path.at(f), d = path.at(Math.min(1, f + 0.01f)).sub(path.at(Math.max(0, f - 0.01f)), new Vector3f());
            if (d.lengthSquared() < 1e-9) d.set(0, 1, 0);
            d.normalize();
            Vector3f x = (Math.abs(d.y) > 0.95 ? v(1, 0, 0) : v(0, 1, 0)).cross(d).normalize(), y = d.cross(x, new Vector3f());
            Vector3f[] now = new Vector3f[sides];
            float r = (float) radius.applyAsDouble(f);
            for (int i = 0; i < sides; i++) { double a = Math.PI * 2 * i / sides; now[i] = new Vector3f(c).fma((float) Math.cos(a) * r, x).fma((float) Math.sin(a) * r, y); }
            if (last != null) for (int i = 0; i < sides; i++) {
                int k = (i + 1) % sides; float g = (j - 1f) / steps;
                p(last[i], g * vRepeat + vShift, i / (float) sides, shade.at(i, g)); p(last[k], g * vRepeat + vShift, (i + 1f) / sides, shade.at(i, g));
                p(now[k], f * vRepeat + vShift, (i + 1f) / sides, shade.at(i, f)); p(now[i], f * vRepeat + vShift, i / (float) sides, shade.at(i, f));
            }
            last = now;
        }
    }

    /** A flat band along a path, width measured along side. */
    void ribbon(Path path, Path side, int steps, float uRepeat, float uShift, Shade shade) {
        for (int j = 0; j < steps; j++) {
            float f = j / (float) steps, g = (j + 1f) / steps;
            Vector3f a = path.at(f), b = path.at(g), x = side.at(f), y = side.at(g);
            p(new Vector3f(a).add(x), f * uRepeat + uShift, 0, shade.at(f, 0)); p(new Vector3f(b).add(y), g * uRepeat + uShift, 0, shade.at(g, 0));
            p(new Vector3f(b).sub(y), g * uRepeat + uShift, 1, shade.at(g, 1)); p(new Vector3f(a).sub(x), f * uRepeat + uShift, 1, shade.at(f, 1));
        }
    }

    /** Jagged lightning with side branches. */
    void bolt(long seed, Vector3f a, Vector3f b, float jag, float width, int branches, int c) {
        Random r = new Random(seed);
        int n = Math.max(4, Math.min(22, Math.round(a.distance(b) / 1.8f) + 3));
        Vector3f[] pts = new Vector3f[n + 1];
        for (int i = 0; i <= n; i++) { float e = i == 0 || i == n ? 0 : jag; pts[i] = new Vector3f(a).lerp(b, i / (float) n).add((r.nextFloat() - .5f) * 2 * e, (r.nextFloat() - .5f) * e, (r.nextFloat() - .5f) * 2 * e); }
        for (int i = 0; i < n; i++) { Vector3f p0 = pts[i], p1 = pts[i + 1]; tube(f -> new Vector3f(p0).lerp(p1, f), 1, 4, f -> width, 1, 0, (u, w) -> c); }
        for (int k = 0; k < branches; k++) {
            Vector3f s = pts[1 + r.nextInt(n - 1)], d = new Vector3f(b).sub(a).mul(0.12f + r.nextFloat() * .12f).add((r.nextFloat() - .5f) * jag * 7, 0, (r.nextFloat() - .5f) * jag * 7);
            bolt(r.nextLong(), s, new Vector3f(s).add(d), jag * .6f, width * .5f, 0, c);
        }
    }

    /** A leaning wedge of stone or crystal. */
    void shard(Vector3f base, Vector3f tip, float w, int dark, int lit) {
        Vector3f d = new Vector3f(tip).sub(base).normalize(), x = (Math.abs(d.y) > .95 ? v(1, 0, 0) : v(0, 1, 0)).cross(d).normalize(), y = d.cross(x, new Vector3f());
        float len = tip.distance(base);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i, b = a + Math.PI / 2; int c = i % 2 == 0 ? dark : lit;
            Vector3f p = new Vector3f(base).fma((float) Math.cos(a) * w, x).fma((float) Math.sin(a) * w, y), q = new Vector3f(base).fma((float) Math.cos(b) * w, x).fma((float) Math.sin(b) * w, y);
            quad(new Vector3f(tip).fma(.18f, new Vector3f(p).sub(base)), new Vector3f(tip).fma(.18f, new Vector3f(q).sub(base)), q, p, 0, 0, Math.min(1, w * 2), Math.min(1, len / 2), c, c);
        }
    }

    void cube(Vector3f c, float s, float turn, int lit, int mid, int dark) {
        float k = (float) Math.cos(turn) * s, l = (float) Math.sin(turn) * s;
        Vector3f x = v(k, 0, l), y = v(0, s, 0), z = v(-l, 0, k);
        Vector3f[][] f = {{y, x, z}, {new Vector3f(y).negate(), x, z}, {x, y, z}, {new Vector3f(x).negate(), y, z}, {z, x, y}, {new Vector3f(z).negate(), x, y}};
        int[] col = {lit, dark, mid, dark, mid, dark};
        for (int i = 0; i < 6; i++) {
            Vector3f n = new Vector3f(c).add(f[i][0]), a = f[i][1], b = f[i][2];
            quad(new Vector3f(n).sub(a).add(b), new Vector3f(n).add(a).add(b), new Vector3f(n).add(a).sub(b), new Vector3f(n).sub(a).sub(b), 0, 0, .5f, .5f, col[i], col[i]);
        }
    }
}
