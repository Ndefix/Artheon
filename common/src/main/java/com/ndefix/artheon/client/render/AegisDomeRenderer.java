package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.aegis.AegisDomeEntity;
import com.ndefix.artheon.aegis.AegisPhase;
import com.ndefix.artheon.aegis.AegisStats;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Draws the dome as a hemisphere tiled with pixel-art glass panels, plus a rune ring on the ground and an expanding
 * shock ring while it opens. Everything uses the additive "eyes" render type (glowing, full bright, no depth write),
 * so the layers need no sorting and never hide mobs behind the dome. Panels get a light wave that climbs the dome
 * and an occasional glint. Both windings are written because the render type culls back faces.
 * Ending: the dome flickers shortly before it ends, then its panels break one by one (mostly from the top down),
 * flying outwards and sinking while they fade, and the ground ring contracts.
 */
public class AegisDomeRenderer extends EntityRenderer<AegisDomeEntity> {

    private static final ResourceLocation PANEL_TEXTURE = Constants.id("textures/entity/aegis_panel.png");
    private static final ResourceLocation RING_TEXTURE = Constants.id("textures/entity/aegis_ring.png");

    /** Bands from the base to the pole and segments around; every cell shows the whole panel texture. */
    private static final int LAT = 6;
    private static final int LON = 20;

    /** Tiny lift of the ground ring above the base, so it does not flicker against the block below. */
    private static final float GROUND_LIFT = 0.03F;

    /** Share of the ACTIVE phase after which the warning flicker starts. */
    private static final float WARNING_START = 0.85F;
    /** How strongly the breaking order follows the height: 1 = strictly from the top down, 0 = fully random. */
    private static final float BREAK_ORDER = 0.55F;
    /** Part of the FADE phase over which one panel breaks; the rest is the spread of the panels' start times. */
    private static final float BREAK_SPAN = 0.4F;
    /** How far (blocks) a broken panel flies outwards and how far it sinks by the end of its breaking. */
    private static final float SHARD_PUSH = 1.5F;
    private static final float SHARD_FALL = 2.5F;

    private static final float[] UX = new float[(LAT + 1) * (LON + 1)];
    private static final float[] UY = new float[(LAT + 1) * (LON + 1)];
    private static final float[] UZ = new float[(LAT + 1) * (LON + 1)];

    static {
        for (int i = 0; i <= LAT; i++) {
            float phi = (float) (Math.PI / 2.0) * i / LAT;
            float y = Mth.sin(phi);
            float ringRadius = Mth.cos(phi);
            for (int j = 0; j <= LON; j++) {
                float theta = (float) (Math.PI * 2.0) * j / LON;
                int index = i * (LON + 1) + j;
                UX[index] = ringRadius * Mth.cos(theta);
                UY[index] = y;
                UZ[index] = ringRadius * Mth.sin(theta);
            }
        }
    }

    public AegisDomeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(AegisDomeEntity entity) {
        return RING_TEXTURE;
    }

    @Override
    public void render(AegisDomeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        AegisPhase phase = entity.getPhase();
        float progress = entity.getClientPhaseProgress(partialTick);
        float time = entity.tickCount + partialTick;
        // The panels fade on their own while breaking, so the dome as a whole stays at full strength in FADE.
        float fade = phase == AegisPhase.APPEAR ? Math.min(1.0F, progress * 2.0F) : 1.0F;

        if (fade > 0.01F) {
            float flicker = flicker(phase, progress, time);
            float breakProgress = phase == AegisPhase.FADE ? progress : 0.0F;

            poseStack.pushPose();
            // The entity origin is the center of the dome's base.
            float radius = (float) AegisStats.RADIUS * scale(phase, progress, time);
            drawDome(bufferSource.getBuffer(RenderType.eyes(PANEL_TEXTURE)), poseStack.last().pose(), radius,
                    fade * flicker, time, breakProgress);

            poseStack.translate(0.0, GROUND_LIFT, 0.0);
            Matrix4f groundPose = poseStack.last().pose();
            VertexConsumer ring = bufferSource.getBuffer(RenderType.eyes(RING_TEXTURE));
            float pulse = 0.7F + 0.3F * Mth.sin(time * 0.12F);
            if (phase == AegisPhase.FADE) {
                // The ring contracts into the center and fades out in the second half.
                float ringHalf = radius * (1.0F - progress * progress);
                float ringFade = Math.min(1.0F, (1.0F - progress) * 2.0F);
                if (ringHalf > 0.05F) {
                    flatQuad(ring, groundPose, ringHalf, byteOf(ringFade * pulse));
                }
            } else {
                flatQuad(ring, groundPose, radius, byteOf(fade * pulse * flicker));
            }

            if (phase == AegisPhase.APPEAR) {
                // Shock ring: leaves the dome and fades out, matching the burst that throws mobs away.
                float shock = (float) AegisStats.RADIUS * (0.2F + 1.3F * easeOut(progress));
                flatQuad(ring, groundPose, shock, byteOf(1.0F - progress));
            }
            poseStack.popPose();
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void drawDome(VertexConsumer vc, Matrix4f m, float radius, float fade, float time,
                                 float breakProgress) {
        int glintStep = (int) (time * 0.2F);
        for (int i = 0; i < LAT; i++) {
            float height = (i + 0.5F) / LAT;
            // Slightly warmer-white towards the top; kept close to white so the golden stud keeps its colour.
            int r = (int) (205.0F + 50.0F * height);
            int g = (int) (235.0F + 20.0F * height);
            int b = 255;
            // A band of light climbing up the dome.
            float wave = 0.5F + 0.5F * Mth.sin(time * 0.15F - i * 0.8F);

            for (int j = 0; j < LON; j++) {
                float local = breakProgress > 0.0F ? breakFraction(i, j, height, breakProgress) : 0.0F;
                if (local >= 1.0F) {
                    continue;
                }

                float brightness = 0.55F + 0.35F * wave;
                if (glint(i, j, glintStep)) {
                    brightness += 0.4F;
                }
                if (local > 0.0F) {
                    // Bright flash as the panel starts to break.
                    brightness += 0.8F * Math.max(0.0F, 1.0F - local * 4.0F);
                }
                int a = byteOf(fade * Math.min(1.0F, brightness) * (1.0F - local * local));

                int i0 = i * (LON + 1) + j;
                int i1 = i0 + 1;
                int i2 = (i + 1) * (LON + 1) + j + 1;
                int i3 = (i + 1) * (LON + 1) + j;

                // Center of the panel and its motion while breaking: shrink, fly outwards, sink.
                float cx = (UX[i0] + UX[i1] + UX[i2] + UX[i3]) * 0.25F * radius;
                float cy = (UY[i0] + UY[i1] + UY[i2] + UY[i3]) * 0.25F * radius;
                float cz = (UZ[i0] + UZ[i1] + UZ[i2] + UZ[i3]) * 0.25F * radius;
                float s = 1.0F - local;
                float ox = 0.0F;
                float oy = 0.0F;
                float oz = 0.0F;
                if (local > 0.0F) {
                    float length = Mth.sqrt(cx * cx + cy * cy + cz * cz);
                    float push = local * local * SHARD_PUSH;
                    ox = cx / length * push;
                    oy = cy / length * push - local * local * SHARD_FALL;
                    oz = cz / length * push;
                }

                shardVertex(vc, m, i0, radius, cx, cy, cz, s, ox, oy, oz, 0.0F, 1.0F, r, g, b, a);
                shardVertex(vc, m, i1, radius, cx, cy, cz, s, ox, oy, oz, 1.0F, 1.0F, r, g, b, a);
                shardVertex(vc, m, i2, radius, cx, cy, cz, s, ox, oy, oz, 1.0F, 0.0F, r, g, b, a);
                shardVertex(vc, m, i3, radius, cx, cy, cz, s, ox, oy, oz, 0.0F, 0.0F, r, g, b, a);

                shardVertex(vc, m, i3, radius, cx, cy, cz, s, ox, oy, oz, 0.0F, 0.0F, r, g, b, a);
                shardVertex(vc, m, i2, radius, cx, cy, cz, s, ox, oy, oz, 1.0F, 0.0F, r, g, b, a);
                shardVertex(vc, m, i1, radius, cx, cy, cz, s, ox, oy, oz, 1.0F, 1.0F, r, g, b, a);
                shardVertex(vc, m, i0, radius, cx, cy, cz, s, ox, oy, oz, 0.0F, 1.0F, r, g, b, a);
            }
        }
    }

    /** 0 = the panel is intact, 1 = it is gone. Higher panels start earlier, with a random spread. */
    private static float breakFraction(int i, int j, float height, float breakProgress) {
        float threshold = BREAK_ORDER * (1.0F - height) + (1.0F - BREAK_ORDER) * hash01(i, j);
        float start = threshold * (1.0F - BREAK_SPAN);
        return Mth.clamp((breakProgress - start) / BREAK_SPAN, 0.0F, 1.0F);
    }

    /** Blinking in the last moments of the ACTIVE phase; 1 = full strength. */
    private static float flicker(AegisPhase phase, float progress, float time) {
        if (phase != AegisPhase.ACTIVE || progress < WARNING_START) {
            return 1.0F;
        }
        float k = (progress - WARNING_START) / (1.0F - WARNING_START);
        float blink = 0.5F + 0.5F * Mth.sin(time * 1.8F);
        return 1.0F - 0.6F * k * (1.0F - blink);
    }

    /** Roughly one panel in thirty glints at a time, re-rolled every five ticks. */
    private static boolean glint(int i, int j, int step) {
        int hash = i * 73856093 ^ j * 19349663 ^ step * 83492791;
        return (hash & 31) == 0;
    }

    /** Stable pseudo-random value in [0, 1) for a panel. */
    private static float hash01(int i, int j) {
        int h = i * 374761393 + j * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65536.0F;
    }

    /** Vertex of a panel: scaled around the panel's center by s, then moved by the offset. */
    private static void shardVertex(VertexConsumer vc, Matrix4f m, int index, float radius,
                                    float cx, float cy, float cz, float s, float ox, float oy, float oz,
                                    float u, float v, int r, int g, int b, int a) {
        float x = cx + (UX[index] * radius - cx) * s + ox;
        float y = cy + (UY[index] * radius - cy) * s + oy;
        float z = cz + (UZ[index] * radius - cz) * s + oz;
        vc.addVertex(m, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    /** One horizontal square centered on the origin, written with both windings. */
    private static void flatQuad(VertexConsumer vc, Matrix4f m, float half, int alpha) {
        flatVertex(vc, m, -half, -half, 0.0F, 0.0F, alpha);
        flatVertex(vc, m, -half, half, 0.0F, 1.0F, alpha);
        flatVertex(vc, m, half, half, 1.0F, 1.0F, alpha);
        flatVertex(vc, m, half, -half, 1.0F, 0.0F, alpha);

        flatVertex(vc, m, half, -half, 1.0F, 0.0F, alpha);
        flatVertex(vc, m, half, half, 1.0F, 1.0F, alpha);
        flatVertex(vc, m, -half, half, 0.0F, 1.0F, alpha);
        flatVertex(vc, m, -half, -half, 0.0F, 0.0F, alpha);
    }

    private static void flatVertex(VertexConsumer vc, Matrix4f m, float x, float z, float u, float v, int alpha) {
        vc.addVertex(m, x, 0.0F, z)
                .setColor(255, 255, 255, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    private static float scale(AegisPhase phase, float progress, float time) {
        return switch (phase) {
            case APPEAR -> easeOut(progress);
            case ACTIVE -> 1.0F + 0.012F * Mth.sin(time * 0.2F);
            case FADE -> 1.0F;
        };
    }

    private static float easeOut(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv;
    }

    private static int byteOf(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}