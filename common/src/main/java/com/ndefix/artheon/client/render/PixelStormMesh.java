package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Random;

/** Blocky, Minecraft-style geometry of the Tempest: voxel cloud, rain, stepped bolts and square markers. */
final class PixelStormMesh {

    private static final ResourceLocation WOOL = ResourceLocation.withDefaultNamespace("textures/block/white_wool.png");

    /** Cloud layers from bottom to top, seen from above. */
    private static final String[][] LAYERS = {
            {
                    "....#####....",
                    "..########...",
                    ".###########.",
                    "############.",
                    "#############",
                    ".############",
                    ".##########..",
                    "...######....",
                    ".....###....."
            },
            {
                    ".............",
                    "....####.....",
                    "..#######....",
                    "..#########..",
                    ".##########..",
                    "...########..",
                    "....#####....",
                    ".............",
                    "............."
            },
            {
                    ".............",
                    ".............",
                    "....###......",
                    "...#####.....",
                    "...######....",
                    "......###....",
                    ".............",
                    ".............",
                    "............."
            }
    };
    private static final int[] LAYER_COLOR = {0x3A3452, 0x524978, 0x756BA8};
    private static final int FLASH_COLOR = 0xE8E0FF;
    private static final float CELL = 0.75F;
    private static final float LAYER_HEIGHT = 0.5F;

    private static final int TOP = 1;
    private static final int BOTTOM = 2;
    private static final int NORTH = 4;
    private static final int SOUTH = 8;
    private static final int WEST = 16;
    private static final int EAST = 32;
    private static final int ALL = 63;

    private PixelStormMesh() {
    }

    static void cloud(PoseStack poseStack, MultiBufferSource buffers, AscensionEffectEntity entity, float time,
                      float radius, float fade) {
        float ground = (float) entity.getOffset().y;

        // Asking for another render type ends this batch, so all textured parts are drawn first.
        VertexConsumer solid = buffers.getBuffer(RenderType.entityTranslucent(WOOL));
        voxelCloud(solid, poseStack.last(), time, fade);
        rain(solid, poseStack.last(), time, radius, ground, fade);

        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        int frame = (int) (time / 3.0F);
        float x = (hash01(frame, 1, 3) - 0.5F) * radius;
        float z = (hash01(frame, 2, 3) - 0.5F) * radius;
        poseStack.pushPose();
        poseStack.translate(x, -0.5F, z);
        bolt(glow, poseStack.last().pose(), new Vec3(0.0, -2.0, 0.0), entity.getId() * 31L + frame, 0.7F, fade);
        poseStack.popPose();

        // The square marks the area the storm strikes.
        Matrix4f m = poseStack.last().pose();
        marker(glow, m, radius + 1.0F, ground + 0.05F, time, alpha(0.7F * fade));
    }

    /** A stair-stepped bolt from the origin to end, built only from axis-aligned blocks. */
    static void bolt(VertexConsumer vc, Matrix4f m, Vec3 end, long seed, float size, float alpha) {
        Random random = new Random(seed);
        int steps = Mth.clamp((int) (end.length() / 0.7), 3, 24);
        float px = 0.0F;
        float py = 0.0F;
        float pz = 0.0F;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            float x = (float) (end.x * t);
            float y = (float) (end.y * t);
            float z = (float) (end.z * t);
            if (i < steps) {
                x += snap(random.nextFloat() - 0.5F);
                z += snap(random.nextFloat() - 0.5F);
            }
            // X, then Z, then Y: no diagonal pieces.
            segment(vc, m, px, py, pz, x, py, pz, size, alpha);
            segment(vc, m, x, py, pz, x, py, z, size, alpha);
            segment(vc, m, x, py, z, x, y, z, size, alpha);
            px = x;
            py = y;
            pz = z;
        }
    }

    /** Square shock frame and flying blocks at the point that was struck. */
    static void impact(VertexConsumer vc, Matrix4f m, Vec3 at, float progress) {
        float inverse = 1.0F - progress;
        float x = (float) at.x;
        float y = (float) at.y;
        float z = (float) at.z;
        float half = snap(0.3F + 1.5F * progress);
        frame(vc, m, x, y, z, half, 0.08F, 0x9FB8FF, alpha(inverse));

        float size = 0.12F * inverse;
        for (int i = 0; i < 8; i++) {
            int dx = i < 3 ? 1 : i == 3 || i == 7 ? 0 : -1;
            int dz = i == 0 || i == 6 || i == 7 ? -1 : i == 1 || i == 5 ? 0 : 1;
            float bx = x + dx * half * 0.8F;
            float by = y + progress * inverse * 3.0F;
            float bz = z + dz * half * 0.8F;
            BoxMesh.box(vc, m, bx - size, by - size, bz - size, bx + size, by + size, bz + size,
                    230, 235, 255, alpha(inverse));
        }
    }

    private static void voxelCloud(VertexConsumer vc, PoseStack.Pose pose, float time, float fade) {
        int width = LAYERS[0][0].length();
        int depth = LAYERS[0].length;
        int frame = (int) (time / 3.0F);
        // Bobs in whole texture pixels.
        float bob = Math.round(Mth.sin(time * 0.1F) * 2.0F) / 16.0F;

        for (int layer = 0; layer < LAYERS.length; layer++) {
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < width; x++) {
                    if (!filled(x, layer, z, fade)) {
                        continue;
                    }
                    // Faces between two cells are skipped.
                    int faces = 0;
                    if (!filled(x, layer + 1, z, fade)) faces |= TOP;
                    if (!filled(x, layer - 1, z, fade)) faces |= BOTTOM;
                    if (!filled(x, layer, z - 1, fade)) faces |= NORTH;
                    if (!filled(x, layer, z + 1, fade)) faces |= SOUTH;
                    if (!filled(x - 1, layer, z, fade)) faces |= WEST;
                    if (!filled(x + 1, layer, z, fade)) faces |= EAST;

                    boolean flash = hash01(x + layer * 31, z, frame) < 0.04F;
                    float x0 = (x - width / 2.0F) * CELL;
                    float y0 = bob + (layer - 1) * LAYER_HEIGHT;
                    float z0 = (z - depth / 2.0F) * CELL;
                    box(vc, pose, x0, y0, z0, x0 + CELL, y0 + LAYER_HEIGHT, z0 + CELL,
                            flash ? FLASH_COLOR : LAYER_COLOR[layer], 240, faces);
                }
            }
        }
    }

    /** Cells pop in and out one by one while the effect fades. */
    private static boolean filled(int x, int layer, int z, float fade) {
        return layer >= 0 && layer < LAYERS.length
                && z >= 0 && z < LAYERS[layer].length
                && x >= 0 && x < LAYERS[layer][z].length()
                && LAYERS[layer][z].charAt(x) == '#'
                && hash01(x, z, layer) < fade;
    }

    private static void rain(VertexConsumer vc, PoseStack.Pose pose, float time, float radius, float ground,
                             float fade) {
        float span = -ground - 0.9F;
        if (span < 0.5F) {
            return;
        }
        for (int i = 0; i < 48; i++) {
            float x = (hash01(i, 1, 7) - 0.5F) * radius * 1.6F;
            float z = (hash01(i, 2, 7) - 0.5F) * radius * 1.6F;
            float y = -0.5F - (time * 0.7F + hash01(i, 3, 7) * span) % span;
            box(vc, pose, x, y - 0.4F, z, x + 0.07F, y, z + 0.07F, 0x7FA8FF, alpha(0.7F * fade), ALL);
        }
    }

    private static void marker(VertexConsumer vc, Matrix4f m, float half, float y, float time, int alpha) {
        float shift = (time * 0.05F) % 1.0F;
        for (float p = -half + shift; p < half; p += 1.0F) {
            float q = Math.min(p + 0.5F, half);
            flat(vc, m, p, y, -half - 0.1F, q, -half + 0.1F, 0xA070FF, alpha);
            flat(vc, m, p, y, half - 0.1F, q, half + 0.1F, 0xA070FF, alpha);
            flat(vc, m, -half - 0.1F, y, p, -half + 0.1F, q, 0xA070FF, alpha);
            flat(vc, m, half - 0.1F, y, p, half + 0.1F, q, 0xA070FF, alpha);
        }
    }

    private static void frame(VertexConsumer vc, Matrix4f m, float x, float y, float z, float half, float t,
                              int rgb, int alpha) {
        flat(vc, m, x - half, y, z - half - t, x + half, z - half + t, rgb, alpha);
        flat(vc, m, x - half, y, z + half - t, x + half, z + half + t, rgb, alpha);
        flat(vc, m, x - half - t, y, z - half, x - half + t, z + half, rgb, alpha);
        flat(vc, m, x + half - t, y, z - half, x + half + t, z + half, rgb, alpha);
    }

    private static void flat(VertexConsumer vc, Matrix4f m, float x0, float y, float z0, float x1, float z1,
                             int rgb, int alpha) {
        BoxMesh.box(vc, m, x0, y, z0, x1, y + 0.06F, z1,
                (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha);
    }

    /** White core inside a violet halo. */
    private static void segment(VertexConsumer vc, Matrix4f m, float ax, float ay, float az,
                                float bx, float by, float bz, float size, float alpha) {
        if (ax == bx && ay == by && az == bz) {
            return;
        }
        float core = 0.06F * size;
        BoxMesh.box(vc, m, Math.min(ax, bx) - core, Math.min(ay, by) - core, Math.min(az, bz) - core,
                Math.max(ax, bx) + core, Math.max(ay, by) + core, Math.max(az, bz) + core,
                255, 255, 255, alpha(alpha));
        float halo = 0.14F * size;
        BoxMesh.box(vc, m, Math.min(ax, bx) - halo, Math.min(ay, by) - halo, Math.min(az, bz) - halo,
                Math.max(ax, bx) + halo, Math.max(ay, by) + halo, Math.max(az, bz) + halo,
                130, 100, 255, alpha(0.4F * alpha));
    }

    /** Textured box with the fixed per-face shading of vanilla blocks. */
    private static void box(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0,
                            float x1, float y1, float z1, int rgb, int alpha, int faces) {
        if ((faces & TOP) != 0) {
            face(vc, pose, rgb, 1.0F, alpha, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        }
        if ((faces & BOTTOM) != 0) {
            face(vc, pose, rgb, 0.55F, alpha, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        }
        if ((faces & NORTH) != 0) {
            face(vc, pose, rgb, 0.8F, alpha, x0, y1, z0, x0, y0, z0, x1, y0, z0, x1, y1, z0);
        }
        if ((faces & SOUTH) != 0) {
            face(vc, pose, rgb, 0.8F, alpha, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        }
        if ((faces & WEST) != 0) {
            face(vc, pose, rgb, 0.65F, alpha, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        }
        if ((faces & EAST) != 0) {
            face(vc, pose, rgb, 0.65F, alpha, x1, y1, z0, x1, y0, z0, x1, y0, z1, x1, y1, z1);
        }
    }

    private static void face(VertexConsumer vc, PoseStack.Pose pose, int rgb, float shade, int alpha,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        int r = (int) (((rgb >> 16) & 0xFF) * shade);
        int g = (int) (((rgb >> 8) & 0xFF) * shade);
        int b = (int) ((rgb & 0xFF) * shade);
        vertex(vc, pose, ax, ay, az, 0.0F, 0.0F, r, g, b, alpha);
        vertex(vc, pose, bx, by, bz, 0.0F, 1.0F, r, g, b, alpha);
        vertex(vc, pose, cx, cy, cz, 1.0F, 1.0F, r, g, b, alpha);
        vertex(vc, pose, dx, dy, dz, 1.0F, 0.0F, r, g, b, alpha);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int r, int g, int b, int a) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    /** Rounds to quarters of a block. */
    private static float snap(float value) {
        return Math.round(value * 4.0F) / 4.0F;
    }

    /** Stable pseudo-random value in [0, 1). */
    private static float hash01(int a, int b, int c) {
        int h = a * 374761393 + b * 668265263 + c * 1274126177;
        h = (h ^ (h >>> 13)) * 1103515245;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65536.0F;
    }

    private static int alpha(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}