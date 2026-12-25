package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.eye.AbyssBeamEntity;
import com.ndefix.artheon.eye.AbyssEyeEntity;
import com.ndefix.artheon.eye.AbyssEyeGeometry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.UUID;

/** A blocky layered beam with a helix of pixel cubes and a square burst at the impact point. */
public class AbyssBeamRenderer extends EntityRenderer<AbyssBeamEntity> {

    /** Required by EntityRenderer, never sampled. */
    private static final ResourceLocation UNUSED = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public AbyssBeamRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssBeamEntity entity) {
        return UNUSED;
    }

    @Override
    public void render(AbyssBeamEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        Vec3 offset = entity.getOffset();
        if (offset.lengthSqr() > 1.0E-4) {
            draw(entity, offset, partialTick, poseStack, bufferSource);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void draw(AbyssBeamEntity entity, Vec3 end, float partialTick, PoseStack poseStack,
                      MultiBufferSource bufferSource) {
        float time = entity.tickCount + partialTick;
        float progress = Mth.clamp(time / entity.getLifetime(), 0.0F, 1.0F);
        float fade = 1.0F - progress * progress;
        boolean finale = entity.isFinale();

        Vec3 start = startOf(entity, end, partialTick);
        Vec3 delta = end.subtract(start);
        float length = (float) delta.length();
        if (length < 0.1F) {
            return;
        }
        // Snaps to full width quickly, then thins out.
        float width = (finale ? 1.8F : entity.getSourceIndex() == 0 ? 1.0F : 0.55F)
                * Math.min(1.0F, time / 1.5F) * (1.0F - progress * 0.8F);
        int outer = finale ? 0xE0183C : 0x7A28E0;
        int inner = finale ? 0xFF8A30 : 0xFF70E8;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(start.x, start.y, start.z);
        AbyssEyeMesh.orient(poseStack, (float) Math.atan2(delta.x, delta.z),
                (float) Math.atan2(-delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));
        Matrix4f m = poseStack.last().pose();

        layer(vc, m, 0.045F * width, length, 0xFFFFFF, fade);
        layer(vc, m, 0.11F * width, length, inner, 0.55F * fade);
        layer(vc, m, 0.2F * width, length, outer, 0.3F * fade);

        // Two strands of cubes twisting around the beam.
        int cubes = Mth.clamp((int) (length / 0.45F), 2, 48);
        for (int i = 0; i < cubes; i++) {
            float z = (i + (time * 0.6F) % 1.0F) * length / cubes;
            float angle = z * 2.2F - time * 1.3F;
            float radius = 0.33F * width;
            for (int strand = 0; strand < 2; strand++) {
                float a = angle + strand * Mth.PI;
                AbyssEyeRenderer.spark(vc, poseStack, Mth.cos(a) * radius, Mth.sin(a) * radius, z,
                        0.05F * width, time, strand == 0 ? inner : outer, fade);
            }
        }
        // Muzzle flash.
        AbyssEyeRenderer.spark(vc, poseStack, 0.0F, 0.0F, 0.0F, 0.22F * width, time * 3.0F, inner, 0.6F * fade);
        poseStack.popPose();

        impact(vc, poseStack, end, progress, finale ? 1.7F : 1.0F, time, inner, outer);
    }

    private static Vec3 startOf(AbyssBeamEntity entity, Vec3 end, float partialTick) {
        if (!(entity.level().getEntity(entity.getSourceId()) instanceof AbyssEyeEntity eye) || !eye.isPlaced()) {
            return Vec3.ZERO;
        }
        UUID ownerId = eye.getOwnerId();
        Player owner = ownerId == null ? null : eye.level().getPlayerByUUID(ownerId);
        if (owner == null) {
            return Vec3.ZERO;
        }
        Vec3 center = eye.center(owner, partialTick).subtract(entity.getPosition(partialTick));
        int index = entity.getSourceIndex();
        if (index > 0) {
            return center.add(AbyssEyeGeometry.satelliteOffset(index, eye.tickCount + partialTick));
        }
        if (entity.isFinale()) {
            return center;
        }
        return center.add(end.subtract(center).normalize().scale(AbyssEyeGeometry.PUPIL_DISTANCE));
    }

    private static void layer(VertexConsumer vc, Matrix4f m, float half, float length, int rgb, float alpha) {
        BoxMesh.box(vc, m, -half, -half, 0.0F, half, half, length,
                (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, Mth.clamp((int) (alpha * 255.0F), 0, 255));
    }

    private static void impact(VertexConsumer vc, PoseStack poseStack, Vec3 at, float progress, float scale,
                               float time, int inner, int outer) {
        float inverse = 1.0F - progress;
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        AbyssEyeRenderer.spark(vc, poseStack, 0.0F, 0.0F, 0.0F, (0.15F + 0.4F * progress) * scale, time * 3.0F,
                inner, inverse);
        for (int i = 0; i < 10; i++) {
            float angle = i * Mth.TWO_PI / 10.0F;
            float radius = (0.3F + 1.3F * progress) * scale;
            AbyssEyeRenderer.spark(vc, poseStack, Mth.cos(angle) * radius,
                    ((i % 3) - 1) * 0.5F * progress * scale, Mth.sin(angle) * radius,
                    0.11F * inverse * scale, time, (i & 1) == 0 ? inner : outer, inverse);
        }
        SingularityMesh.ring(vc, poseStack.last().pose(), 0.6F * progress * scale, (0.2F + 1.6F * progress) * scale,
                0.0F, 0.0F, (outer >> 16) & 0xFF, (outer >> 8) & 0xFF, outer & 0xFF, 0.0F, inverse, 0, 0.0F);
        poseStack.popPose();
    }
}
