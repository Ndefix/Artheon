package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.singularity.SingularityEntity;
import com.ndefix.artheon.singularity.SingularityPhase;
import com.ndefix.artheon.singularity.SingularityStats;
import com.ndefix.artheon.singularity.SingularityVisuals;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Draws the singularity in a blocky, pixel-art style:
 * a tumbling cube with the End Portal texture as the core (opaque, depth-writing), three flat pixel-art accretion
 * disks that animate by switching frames, small orbiting cubes, a translucent halo cube and cube-shaped flashes.
 * The shock wave is made of pixel-art rings. No custom shaders; the only texture-less part is the End Portal render type.
 * Disks and the wave are full bright and use the same raw normal on every vertex, so they are not shaded by orientation.
 */
public class SingularityRenderer extends EntityRenderer<SingularityEntity> {

    private static final ResourceLocation DISK_TEXTURE = Constants.id("textures/entity/singularity_disk.png");
    private static final ResourceLocation WAVE_TEXTURE = Constants.id("textures/entity/singularity_wave.png");
    private static final ResourceLocation SHARD_TEXTURE = Constants.id("textures/entity/singularity_shard.png");

    /** Frames stacked vertically in singularity_disk.png. Must be a power of two (the index is masked). */
    private static final int DISK_FRAMES = 8;
    /** Disk frames per tick (0.5 = one frame every two ticks). */
    private static final float DISK_FRAME_RATE = 0.5F;

    private static final int SHARD_COUNT = 14;
    private static final float[] SHARD_RADIUS = new float[SHARD_COUNT];
    private static final float[] SHARD_TILT = new float[SHARD_COUNT];
    private static final float[] SHARD_YAW = new float[SHARD_COUNT];
    private static final float[] SHARD_PHASE = new float[SHARD_COUNT];
    private static final float[] SHARD_SPEED = new float[SHARD_COUNT];
    private static final float[] SHARD_HALF = new float[SHARD_COUNT];

    static {
        // Fixed seed: every shard keeps the same orbit on every client and between sessions.
        Random random = new Random(0x5EED5L);
        float twoPi = (float) (Math.PI * 2.0);
        for (int i = 0; i < SHARD_COUNT; i++) {
            SHARD_RADIUS[i] = 1.3F + random.nextFloat() * 1.6F;
            SHARD_TILT[i] = (random.nextFloat() - 0.5F) * 1.6F;
            SHARD_YAW[i] = random.nextFloat() * twoPi;
            SHARD_PHASE[i] = random.nextFloat() * twoPi;
            SHARD_SPEED[i] = (0.06F + random.nextFloat() * 0.07F) * (random.nextBoolean() ? 1.0F : -1.0F);
            SHARD_HALF[i] = 0.07F + random.nextFloat() * 0.05F;
        }
    }

    public SingularityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SingularityEntity entity) {
        return DISK_TEXTURE;
    }

    @Override
    public void render(SingularityEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        SingularityPhase phase = entity.getPhase();
        float progress = entity.getClientPhaseProgress(partialTick);
        float time = entity.tickCount + partialTick;
        float pulse = SingularityVisuals.pulseFlash(entity.tickCount, partialTick);
        float flash = SingularityVisuals.flash(phase, progress);

        poseStack.pushPose();
        // Entities are drawn relative to their feet; the visual center is half a block higher.
        poseStack.translate(0.0, entity.getBbHeight() * 0.5, 0.0);

        if (phase == SingularityPhase.DONE) {
            renderWave(bufferSource, poseStack, progress, flash, time);
        } else {
            renderCore(bufferSource, poseStack, phase, progress, time, pulse, flash);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void renderCore(MultiBufferSource bufferSource, PoseStack poseStack, SingularityPhase phase,
                            float progress, float time, float pulse, float flash) {
        float core = SingularityVisuals.coreRadius(phase, progress, time);
        float energy = SingularityVisuals.ringEnergy(phase, progress);
        float brightness = energy * (1.0F + 0.6F * pulse);
        float spin = SingularityVisuals.extraSpin(phase, progress);

        // Each getBuffer() call with a different render type draws the previous batch, so the order below is
        // the draw order: opaque core first, then textured parts, then the additive glow.

        // 1. Core: a tumbling cube showing the End Portal effect. Opaque, so it hides what is behind it.
        if (core > 0.01F) {
            poseStack.pushPose();
            applyCubeOrientation(poseStack, time);
            CubeMesh.positionOnly(bufferSource.getBuffer(RenderType.endPortal()), poseStack.last().pose(), core);
            poseStack.popPose();
        }

        if (energy > 0.01F) {
            // The structure breathes slightly while the singularity is stable.
            float breathe = phase == SingularityPhase.ACTIVE ? 1.0F + 0.03F * Mth.sin(time * 0.3F) : 1.0F;
            float size = (0.3F + 0.7F * energy) * breathe;

            // 2. Accretion disks: pixel art, animated by frames; the extra spin of the collapse skips frames faster.
            int frame = Mth.floor(time * DISK_FRAME_RATE + spin * 1.5F) & (DISK_FRAMES - 1);
            int reverse = (-frame) & (DISK_FRAMES - 1);
            VertexConsumer disks = bufferSource.getBuffer(RenderType.entityTranslucent(DISK_TEXTURE));
            disk(disks, poseStack, 2.8F * size, 0.12F, 0.0F, frame, 190, 110, 255, alpha(0.85F * brightness));
            disk(disks, poseStack, 2.2F * size, -0.7F, 1.9F, reverse, 60, 140, 255, alpha(0.85F * brightness));
            disk(disks, poseStack, 1.7F * size, 0.45F, 4.0F, frame, 165, 60, 255, alpha(0.9F * brightness));

            // 3. Orbiting shards: small textured cubes that follow the same size as the disks.
            renderShards(bufferSource.getBuffer(RenderType.entityTranslucent(SHARD_TEXTURE)), poseStack,
                    time, spin, size, alpha(energy * 3.0F));
        }

        // 4. Additive glow: a faint cube halo around the core.
        if (core > 0.01F) {
            poseStack.pushPose();
            applyCubeOrientation(poseStack, time);
            float halo = core * (1.25F + 0.08F * pulse);
            CubeMesh.colored(bufferSource.getBuffer(RenderType.lightning()), poseStack.last().pose(), halo,
                    150, 60, 255, alpha(0.22F * brightness));
            poseStack.popPose();
        }

        renderFlash(bufferSource, poseStack, flash, time);
    }

    private void renderWave(MultiBufferSource bufferSource, PoseStack poseStack, float progress, float flash, float time) {
        float radius = SingularityVisuals.waveRadius(progress);
        float fade = SingularityVisuals.waveAlpha(progress);
        if (radius >= 0.05F && fade > 0.01F) {
            VertexConsumer wave = bufferSource.getBuffer(RenderType.entityTranslucent(WAVE_TEXTURE));
            int horizontalAlpha = alpha(0.9F * fade);
            int verticalAlpha = alpha(0.7F * fade);

            // One horizontal ring and two vertical ones crossing at right angles.
            quad(wave, poseStack.last().pose(), radius, 0.0F, 1.0F, 190, 210, 255, horizontalAlpha);

            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            quad(wave, poseStack.last().pose(), radius, 0.0F, 1.0F, 170, 120, 255, verticalAlpha);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            quad(wave, poseStack.last().pose(), radius, 0.0F, 1.0F, 170, 120, 255, verticalAlpha);
            poseStack.popPose();
        }

        renderFlash(bufferSource, poseStack, flash, time);
    }

    /** White-blue cube burst at the moment the singularity collapses and releases the wave. */
    private void renderFlash(MultiBufferSource bufferSource, PoseStack poseStack, float flash, float time) {
        if (flash <= 0.01F) {
            return;
        }
        float radius = 0.5F + 1.5F * flash;
        VertexConsumer glow = bufferSource.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        applyCubeOrientation(poseStack, time);
        Matrix4f pose = poseStack.last().pose();
        CubeMesh.colored(glow, pose, radius, 200, 220, 255, alpha(0.67F * flash));
        CubeMesh.colored(glow, pose, radius * 1.6F, 150, 90, 255, alpha(0.2F * flash));
        poseStack.popPose();
    }

    private void renderShards(VertexConsumer vc, PoseStack poseStack, float time, float spin, float size, int alpha) {
        for (int i = 0; i < SHARD_COUNT; i++) {
            float orbit = SHARD_PHASE[i] + time * SHARD_SPEED[i] + spin * Math.signum(SHARD_SPEED[i]);
            float radius = SHARD_RADIUS[i] * size;
            float localX = radius * Mth.cos(orbit);
            float localZ = radius * Mth.sin(orbit);

            // Same convention as the disks: tilt around X first, then turn around Y.
            float cosT = Mth.cos(SHARD_TILT[i]);
            float sinT = Mth.sin(SHARD_TILT[i]);
            float cosY = Mth.cos(SHARD_YAW[i]);
            float sinY = Mth.sin(SHARD_YAW[i]);
            float tiltedY = -localZ * sinT;
            float tiltedZ = localZ * cosT;
            float x = localX * cosY + tiltedZ * sinY;
            float z = -localX * sinY + tiltedZ * cosY;

            poseStack.pushPose();
            poseStack.translate(x, tiltedY, z);
            // Each shard tumbles on its own.
            poseStack.mulPose(Axis.YP.rotation(orbit * 2.0F));
            poseStack.mulPose(Axis.XP.rotation(SHARD_TILT[i] + time * 0.1F));
            if ((i & 1) == 0) {
                CubeMesh.textured(vc, poseStack.last(), SHARD_HALF[i], 180, 100, 255, alpha);
            } else {
                CubeMesh.textured(vc, poseStack.last(), SHARD_HALF[i], 90, 160, 255, alpha);
            }
            poseStack.popPose();
        }
    }

    /** Cube standing on a vertex (body diagonal vertical), turning around that diagonal. */
    private static void applyCubeOrientation(PoseStack poseStack, float time) {
        poseStack.mulPose(Axis.YP.rotation(time * 0.06F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(54.7356F));
        poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
    }

    /** One disk frame in a tilted plane. Tilt around X first, then yaw around Y (the same convention as the shards). */
    private static void disk(VertexConsumer vc, PoseStack poseStack, float half, float tilt, float yaw, int frame,
                             int r, int g, int b, int a) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotation(yaw));
        poseStack.mulPose(Axis.XP.rotation(tilt));
        quad(vc, poseStack.last().pose(), half, frame / (float) DISK_FRAMES, (frame + 1) / (float) DISK_FRAMES,
                r, g, b, a);
        poseStack.popPose();
    }

    /**
     * Horizontal square centered on the origin. The entity-translucent render type does not cull, so the winding is
     * irrelevant. The normal is raw (not transformed by the pose), which keeps the brightness the same in every orientation.
     */
    private static void quad(VertexConsumer vc, Matrix4f pose, float half, float v0, float v1,
                             int r, int g, int b, int a) {
        vertex(vc, pose, -half, -half, 0.0F, v0, r, g, b, a);
        vertex(vc, pose, -half, half, 0.0F, v1, r, g, b, a);
        vertex(vc, pose, half, half, 1.0F, v1, r, g, b, a);
        vertex(vc, pose, half, -half, 1.0F, v0, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pose, float x, float z, float u, float v,
                               int r, int g, int b, int a) {
        vc.addVertex(pose, x, 0.0F, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    private static int alpha(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}