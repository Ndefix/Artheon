package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.storm.StormArcEntity;
import com.ndefix.artheon.storm.StormcallerDamage;
import com.ndefix.artheon.storm.StormcallerStats;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws one arc with the additive "lightning" render type, so it needs no texture and no custom shader:
 * a jagged, forking bolt (see LightningBoltMesh), a flat shock ring and a blocky flash at the impact point.
 * The bolt re-rolls its shape every two ticks (crackle), flickers and fades out; later jumps are thinner.
 * The first bolt fades in from above, so it looks like it comes out of the sky, or out of the ceiling indoors.
 */
public class StormArcRenderer extends EntityRenderer<StormArcEntity> {

    /** Required by EntityRenderer, never sampled: this renderer draws untextured geometry only. */
    private static final ResourceLocation UNUSED_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public StormArcRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(StormArcEntity entity) {
        return UNUSED_TEXTURE;
    }

    @Override
    public void render(StormArcEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        Vec3 offset = entity.getOffset();
        if (offset.lengthSqr() > 1.0E-4) {
            float time = entity.tickCount + partialTick;
            float progress = Mth.clamp(time / (float) StormcallerStats.ARC_LIFETIME_TICKS, 0.0F, 1.0F);
            float fade = 1.0F - progress * progress;
            float flicker = (entity.tickCount & 1) == 0 ? 1.0F : 0.75F;
            int hop = entity.getHop();

            // The poseStack origin is the entity position (the dispatcher already subtracted the camera).
            Vec3 camera = this.entityRenderDispatcher.camera.getPosition();
            Vec3 position = entity.getPosition(partialTick);
            float camX = (float) (camera.x - position.x);
            float camY = (float) (camera.y - position.y);
            float camZ = (float) (camera.z - position.z);

            VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
            Matrix4f pose = poseStack.last().pose();

            long seed = entity.getId() * 341873128712L + (entity.tickCount / 2) * 132897987541L;
            if (entity.isPixelStrike()) {
                PixelStormMesh.bolt(vc, pose, offset, seed, 1.2F, fade * flicker);
                PixelStormMesh.impact(vc, pose, offset, progress);
            } else {
                float width = (0.6F + 0.4F * StormcallerDamage.falloff(hop)) * (hop == 0 ? 1.4F : 1.0F);
                float startAlpha = hop == 0 ? 0.0F : 1.0F;
                LightningBoltMesh.draw(vc, pose, (float) offset.x, (float) offset.y, (float) offset.z,
                        camX, camY, camZ, seed, width, startAlpha, fade * flicker);
                renderImpact(vc, poseStack, offset, progress, time);
            }
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void renderImpact(VertexConsumer vc, PoseStack poseStack, Vec3 offset, float progress, float time) {
        poseStack.pushPose();
        poseStack.translate(offset.x, offset.y, offset.z);

        // Shock ring: a flat annulus whose bright edge travels outwards.
        float inv = 1.0F - progress;
        float radius = 0.3F + 2.0F * (1.0F - inv * inv);
        SingularityMesh.ring(vc, poseStack.last().pose(), radius * 0.6F, radius, 0.0F, 0.0F,
                160, 190, 255, 0.0F, 0.85F * inv, 0, 0.0F);

        // Flash: two nested tumbling cubes during the first part of the arc's life.
        float impact = Math.max(0.0F, 1.0F - progress * 2.5F);
        if (impact > 0.02F) {
            poseStack.mulPose(Axis.YP.rotation(time * 0.5F));
            poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
            Matrix4f rotated = poseStack.last().pose();
            float half = 0.12F + 0.28F * impact;
            CubeMesh.colored(vc, rotated, half, 230, 240, 255, alpha(0.9F * impact));
            CubeMesh.colored(vc, rotated, half * 2.2F, 140, 110, 255, alpha(0.3F * impact));
        }
        poseStack.popPose();
    }

    private static int alpha(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}
