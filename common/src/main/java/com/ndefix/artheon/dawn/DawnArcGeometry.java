package com.ndefix.artheon.dawn;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Where the bow floats relative to its owner. Shared by the renderer (client, interpolated with the partial tick),
 * the particles and the server (partialTick = 1.0), so the arrow leaves exactly where the bow was drawn.
 */
public final class DawnArcGeometry {

    /** Distance of the string line in front of the eye, to the right of it and below it (blocks). */
    public static final double FORWARD = 1.6;
    public static final double SIDE = 0.6;
    public static final double LIFT = -0.35;

    private DawnArcGeometry() {
    }

    /** How far the string is pulled back from the string line at the given charge (0..1). */
    public static float drawDistance(float fraction) {
        return 0.06F + 0.42F * fraction;
    }

    /** All vectors are unit vectors, except eye and center, which are positions. */
    public record Frame(Vec3 eye, Vec3 look, Vec3 right, Vec3 up, Vec3 center) {

        /** The point where the string is pulled to; the arrow starts there. */
        public Vec3 nock(float fraction) {
            return center.subtract(look.scale(drawDistance(fraction)));
        }
    }

    public static Frame frame(Player owner, float partialTick) {
        Vec3 eye = owner.getEyePosition(partialTick);
        Vec3 look = owner.getViewVector(partialTick);
        // Built from the yaw (not from look x up) so the bow does not flip when looking straight up or down.
        float yaw = owner.getViewYRot(partialTick) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        Vec3 up = right.cross(look).normalize();
        Vec3 center = eye.add(look.scale(FORWARD)).add(right.scale(SIDE)).add(up.scale(LIFT));
        return new Frame(eye, look, right, up, center);
    }
}