package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.seal.FallingBladeEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws a blade as two crossed vertical quads, full bright. The entity origin is the blade tip.
 * Texture: tip at the BOTTOM, hilt at the top, transparent background, recommended size 16x64
 * (aspect 1:4 = WIDTH:HEIGHT below; if your texture has another aspect, change the two constants).
 */
public class FallingBladeRenderer extends EntityRenderer<FallingBladeEntity> {

    private static final ResourceLocation TEXTURE = Constants.id("textures/entity/falling_blade.png");

    private static final float WIDTH = 0.5F;
    private static final float HEIGHT = 2.0F;

    public FallingBladeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(FallingBladeEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(FallingBladeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        // A different but stable angle per blade, so the rain does not look uniform.
        poseStack.mulPose(Axis.YP.rotationDegrees((entity.getId() * 47) % 360));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        float half = WIDTH * 0.5F;
        // Plane 1 (XY).
        vertex(vc, pose, -half, 0.0F, 0.0F, 0.0F, 1.0F);
        vertex(vc, pose, half, 0.0F, 0.0F, 1.0F, 1.0F);
        vertex(vc, pose, half, HEIGHT, 0.0F, 1.0F, 0.0F);
        vertex(vc, pose, -half, HEIGHT, 0.0F, 0.0F, 0.0F);
        // Plane 2 (ZY).
        vertex(vc, pose, 0.0F, 0.0F, -half, 0.0F, 1.0F);
        vertex(vc, pose, 0.0F, 0.0F, half, 1.0F, 1.0F);
        vertex(vc, pose, 0.0F, HEIGHT, half, 1.0F, 0.0F);
        vertex(vc, pose, 0.0F, HEIGHT, -half, 0.0F, 0.0F);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}