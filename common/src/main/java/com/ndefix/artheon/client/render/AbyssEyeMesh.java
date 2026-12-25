package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Voxel geometry of the Eye of the Abyss: an eyeball and a slightly larger lid shell built from small cubes,
 * plus waving tentacles. Local +Z is the direction of the gaze. Uses an entity render type with a noise texture.
 */
final class AbyssEyeMesh {

    private static final int BALL_RADIUS = 6;
    private static final int LID_RADIUS = 7;

    private static final int TOP = 1;
    private static final int BOTTOM = 2;
    private static final int NORTH = 4;
    private static final int SOUTH = 8;
    private static final int WEST = 16;
    private static final int EAST = 32;
    private static final int ALL = 63;

    private record Voxel(int x, int y, int z, int faces) {
    }

    private static final List<Voxel> BALL = shell(BALL_RADIUS);
    private static final List<Voxel> LID = shell(LID_RADIUS);

    private AbyssEyeMesh() {
    }

    /** Turns the pose so that local +Z points along the given yaw and pitch (radians). */
    static void orient(PoseStack poseStack, float yaw, float pitch) {
        poseStack.mulPose(Axis.YP.rotation(yaw));
        poseStack.mulPose(Axis.XP.rotation(pitch));
    }

    /**
     * @param pupilHalf half width of the slit pupil in voxels (0..2)
     * @param iris      main iris colour
     * @param core      colour of the iris around the pupil
     */
    static void eyeball(VertexConsumer vc, PoseStack.Pose pose, float size, int pupilHalf, int iris, int core) {
        for (Voxel v : BALL) {
            cube(vc, pose, v.x * size, v.y * size, v.z * size, size * 0.5F, ballColor(v, pupilHalf, iris, core),
                    v.faces, hash(v.x, v.y, v.z));
        }
    }

    private static int ballColor(Voxel v, int pupilHalf, int iris, int core) {
        float r = Mth.sqrt(v.x * v.x + v.y * v.y);
        int noise = hash(v.x, v.y, v.z);
        if (v.z > 0) {
            if (v.z >= 4 && Math.abs(v.x) <= pupilHalf && Math.abs(v.y) <= 3 - Math.abs(v.x)) {
                return 0x0C0018;
            }
            if (v.x == -2 && v.y == 2) {
                return 0xFFFFFF;
            }
            if (r <= 2.3F) {
                return core;
            }
            if (r <= 3.8F) {
                return (noise & 3) == 0 ? mix(iris, core, 0.45F) : iris;
            }
            if (r <= 4.6F) {
                return mix(iris, 0x10001C, 0.6F);
            }
        }
        // Pale sclera with veins.
        return (noise & 7) == 0 ? 0x96285A : (noise & 1) == 0 ? 0xD6C8E8 : 0xC4B2DC;
    }

    /**
     * The lids: a shell with an almond shaped opening at the front. openness 0 = closed, 1 = fully open.
     */
    static void lids(VertexConsumer vc, PoseStack.Pose pose, float size, float openness, int glow, float time) {
        for (Voxel v : LID) {
            if (cut(v.x, v.y, v.z, openness)) {
                continue;
            }
            // Neighbours removed by the opening expose new faces.
            int faces = v.faces;
            boolean rim = false;
            if (cut(v.x, v.y + 1, v.z, openness)) {
                faces |= TOP;
                rim = true;
            }
            if (cut(v.x, v.y - 1, v.z, openness)) {
                faces |= BOTTOM;
                rim = true;
            }
            if (cut(v.x - 1, v.y, v.z, openness)) {
                faces |= WEST;
                rim = true;
            }
            if (cut(v.x + 1, v.y, v.z, openness)) {
                faces |= EAST;
                rim = true;
            }
            if (cut(v.x, v.y, v.z - 1, openness)) {
                faces |= NORTH;
            }
            if (cut(v.x, v.y, v.z + 1, openness)) {
                faces |= SOUTH;
            }

            int noise = hash(v.x, v.y, v.z);
            int color;
            if (rim) {
                color = glow;
            } else if (openness <= 0.0F && v.y == 0 && v.z > 1) {
                // The glowing seam of the closed eye.
                color = glow;
            } else if ((noise & 15) == 0) {
                // Runes pulsing over the shell.
                float pulse = 0.5F + 0.5F * Mth.sin(time * 0.2F + (noise >> 4 & 31));
                color = mix(0x2A0F48, glow, pulse);
            } else {
                color = (noise & 3) == 0 ? 0x3B1A5E : (noise & 1) == 0 ? 0x24103F : 0x1A0A30;
            }
            cube(vc, pose, v.x * size, v.y * size, v.z * size, size * 0.5F, color, faces, noise);
        }
    }

    private static boolean cut(int x, int y, int z, float openness) {
        if (openness <= 0.0F || z <= 1 || !inside(x, y, z, LID_RADIUS)) {
            return false;
        }
        float edge = x / (LID_RADIUS - 0.2F);
        float half = openness * 4.3F * Mth.sqrt(Math.max(0.0F, 1.0F - edge * edge));
        return Math.abs(y) < half;
    }

    /** Six tentacles trailing from the back of the eye, waving slowly. */
    static void tentacles(VertexConsumer vc, PoseStack.Pose pose, float size, float time, int glow, float length) {
        for (int t = 0; t < 6; t++) {
            float base = t * Mth.TWO_PI / 6.0F + 0.4F;
            int segments = Math.round(9 * length);
            for (int s = 1; s <= segments; s++) {
                float spread = 2.5F + s * 0.28F;
                float x = Mth.cos(base) * spread + Mth.sin(time * 0.18F + s * 0.6F + t) * s * 0.2F;
                float y = Mth.sin(base) * spread + Mth.cos(time * 0.15F + s * 0.5F + t) * s * 0.2F - s * s * 0.06F;
                float z = -5.5F - s * 0.85F;
                int color = s == segments ? glow : (s & 1) == 0 ? 0x3B1A5E : 0x24103F;
                cube(vc, pose, x * size, y * size, z * size, size * (1.15F - s * 0.07F), color, ALL, t * 31 + s);
            }
        }
    }

    /** One cube with the fixed per-face shading of vanilla blocks. */
    private static void cube(VertexConsumer vc, PoseStack.Pose pose, float cx, float cy, float cz, float half,
                             int rgb, int faces, int noise) {
        float x0 = cx - half;
        float x1 = cx + half;
        float y0 = cy - half;
        float y1 = cy + half;
        float z0 = cz - half;
        float z1 = cz + half;
        float u = ((noise >> 2) & 3) * 0.25F;
        float v = ((noise >> 4) & 3) * 0.25F;
        if ((faces & TOP) != 0) {
            face(vc, pose, rgb, 1.0F, u, v, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        }
        if ((faces & BOTTOM) != 0) {
            face(vc, pose, rgb, 0.6F, u, v, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        }
        if ((faces & NORTH) != 0) {
            face(vc, pose, rgb, 0.85F, u, v, x0, y1, z0, x0, y0, z0, x1, y0, z0, x1, y1, z0);
        }
        if ((faces & SOUTH) != 0) {
            face(vc, pose, rgb, 0.95F, u, v, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        }
        if ((faces & WEST) != 0) {
            face(vc, pose, rgb, 0.75F, u, v, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        }
        if ((faces & EAST) != 0) {
            face(vc, pose, rgb, 0.75F, u, v, x1, y1, z0, x1, y0, z0, x1, y0, z1, x1, y1, z1);
        }
    }

    private static void face(VertexConsumer vc, PoseStack.Pose pose, int rgb, float shade, float u, float v,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        int r = (int) (((rgb >> 16) & 0xFF) * shade);
        int g = (int) (((rgb >> 8) & 0xFF) * shade);
        int b = (int) ((rgb & 0xFF) * shade);
        vertex(vc, pose, ax, ay, az, u, v, r, g, b);
        vertex(vc, pose, bx, by, bz, u, v + 0.25F, r, g, b);
        vertex(vc, pose, cx, cy, cz, u + 0.25F, v + 0.25F, r, g, b);
        vertex(vc, pose, dx, dy, dz, u + 0.25F, v, r, g, b);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int r, int g, int b) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static boolean inside(int x, int y, int z, int radius) {
        float limit = radius + 0.5F;
        return x * x + y * y + z * z <= limit * limit;
    }

    /** The surface voxels of a ball with the faces that look outwards. */
    private static List<Voxel> shell(int radius) {
        List<Voxel> voxels = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (!inside(x, y, z, radius)) {
                        continue;
                    }
                    int faces = 0;
                    if (!inside(x, y + 1, z, radius)) faces |= TOP;
                    if (!inside(x, y - 1, z, radius)) faces |= BOTTOM;
                    if (!inside(x, y, z - 1, radius)) faces |= NORTH;
                    if (!inside(x, y, z + 1, radius)) faces |= SOUTH;
                    if (!inside(x - 1, y, z, radius)) faces |= WEST;
                    if (!inside(x + 1, y, z, radius)) faces |= EAST;
                    if (faces != 0) {
                        voxels.add(new Voxel(x, y, z, faces));
                    }
                }
            }
        }
        return List.copyOf(voxels);
    }

    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1103515245;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
    }
}
