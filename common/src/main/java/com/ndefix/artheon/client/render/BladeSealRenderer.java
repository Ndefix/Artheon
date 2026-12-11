package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.seal.BladeSealEntity;
import com.ndefix.artheon.seal.BladeSealPhase;
import com.ndefix.artheon.seal.BladeSealStats;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the seal as two flat, full-bright pixel-art quads lying in the XZ plane:
 * a static golden ring and a rune layer above it. Entity textures are sampled with nearest filtering,
 * so the pixels stay sharp. The quad half-size equals the seal radius (the texture edge is the ring's edge).
 */
public class BladeSealRenderer extends EntityRenderer<BladeSealEntity> {

    private static final ResourceLocation RING_TEXTURE = Constants.id("textures/entity/blade_seal_ring.png");
    private static final ResourceLocation RUNES_TEXTURE = Constants.id("textures/entity/blade_seal_runes.png");

    /** Tiny height gap between the layers to avoid z-fighting. */
    private static final float LAYER_GAP = 0.04F;

    public BladeSealRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(BladeSealEntity entity) {
        return RING_TEXTURE;
    }

    @Override
    public void render(BladeSealEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        BladeSealPhase phase = entity.getPhase();
        float progress = entity.getClientPhaseProgress(partialTick);
        float fade = alpha(phase, progress);
        float time = entity.tickCount + partialTick;

        if (fade > 0.01F) {
            poseStack.pushPose();
            // Entities are drawn relative to their feet; the visual center is half a block higher.
            poseStack.translate(0.0, entity.getBbHeight() * 0.5, 0.0);
            float half = (float) BladeSealStats.RADIUS * scale(phase, progress);

            int ringAlpha = Mth.clamp((int) (255.0F * fade), 0, 255);
            quad(bufferSource.getBuffer(RenderType.entityTranslucent(RING_TEXTURE)), poseStack.last(), half, ringAlpha);

            // Runes breathe slowly while the seal is open.
            float pulse = 0.8F + 0.2F * Mth.sin(time * 0.15F);
            int runesAlpha = Mth.clamp((int) (255.0F * fade * pulse), 0, 255);
            poseStack.translate(0.0, LAYER_GAP, 0.0);
            quad(bufferSource.getBuffer(RenderType.entityTranslucent(RUNES_TEXTURE)), poseStack.last(), half, runesAlpha);

            poseStack.popPose();
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    /** One horizontal square centered on the origin. The render type does not cull, so the winding is irrelevant. */
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float half, int alpha) {
        vertex(vc, pose, -half, -half, 0.0F, 0.0F, alpha);
        vertex(vc, pose, -half, half, 0.0F, 1.0F, alpha);
        vertex(vc, pose, half, half, 1.0F, 1.0F, alpha);
        vertex(vc, pose, half, -half, 1.0F, 0.0F, alpha);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float z, float u, float v, int alpha) {
        vc.addVertex(pose, x, 0.0F, z)
                .setColor(255, 255, 255, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private static float scale(BladeSealPhase phase, float progress) {
        return switch (phase) {
            case APPEAR -> 1.0F - (1.0F - progress) * (1.0F - progress);
            case ACTIVE -> 1.0F;
            case FADE -> 1.0F + 0.08F * progress;
        };
    }

    private static float alpha(BladeSealPhase phase, float progress) {
        return switch (phase) {
            case APPEAR -> progress;
            case ACTIVE -> 1.0F;
            case FADE -> 1.0F - progress;
        };
    }
}