package com.tensquared.lastrite.client;

import net.minecraft.world.phys.Vec3;

/** Lets the trailer recorder place the camera freely. Never switched on in normal play. */
public final class FilmCamera {
    public static boolean on;
    public static Vec3 at = Vec3.ZERO;
    public static float yaw, pitch;

    private FilmCamera() {}

    static void look(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from); at = from;
        yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
    }
}
