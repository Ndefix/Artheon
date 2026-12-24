package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ndefix.artheon.client.VeinHighlights;
import com.ndefix.artheon.vein.VeinStats;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Client-only. Draws the Veinseeker's Eye pulse in world space, through walls:
 * three expanding rings (one per axis plane) that sweep out to the scan radius, and for every ore a translucent box
 * with a thin frame that lights up at the moment the wave passes it, then breathes and fades out at the end.
 * Immediate mode with explicit GL state: position+colour quads, depth test and depth write OFF, culling OFF, so
 * nothing hides the highlights (they are visible through blocks).
 * Called from the loader-specific render events (Fabric: WorldRenderEvents, NeoForge: RenderLevelStageEvent),
 * with the level pose stack (camera NOT subtracted) and the camera position. Render thread only.
 * Never reference from server-side code.
 */
public final class VeinHighlightRenderer {

    private static final int BASE_R = 90;
    private static final int BASE_G = 255;
    private static final int BASE_B = 170;

    private static final float RING_THICKNESS = 0.45F;
    /** How far the highlight box sticks out of the block, and the thickness of its frame (blocks). */
    private static final float GROW = 0.03F;
    private static final float FRAME = 0.045F;
    private static final float REVEAL_FLASH_MS = 350.0F;

    private VeinHighlightRenderer() {
    }

    public static void render(PoseStack poseStack, Vec3 camera) {
        VeinHighlights.Pulse pulse = VeinHighlights.current();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (pulse == null || level == null) {
            return;
        }

        long now = Util.getMillis();
        float elapsed = now - pulse.startMillis;
        float waveMs = VeinStats.WAVE_TICKS * (float) VeinHighlights.TICK_MS;
        float totalMs = pulse.durationTicks * (float) VeinHighlights.TICK_MS;
        float fadeMs = VeinStats.FADE_TICKS * (float) VeinHighlights.TICK_MS;

        float waveProgress = Mth.clamp(elapsed / waveMs, 0.0F, 1.0F);
        float waveRadius = pulse.radius * easeOut(waveProgress);
        float life = 1.0F - Mth.clamp((elapsed - (totalMs - fadeMs)) / fadeMs, 0.0F, 1.0F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder vc = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        if (waveProgress < 1.0F) {
            float ox = (float) (pulse.x - camera.x);
            float oy = (float) (pulse.y - camera.y);
            float oz = (float) (pulse.z - camera.z);
            drawWave(vc, poseStack, ox, oy, oz, waveRadius, waveProgress);
        }
        drawOres(vc, poseStack.last().pose(), level, pulse, camera, elapsed, waveMs, waveProgress, waveRadius, life, now);

        // build() returns null when nothing was drawn.
        MeshData mesh = vc.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void drawWave(VertexConsumer vc, PoseStack poseStack, float ox, float oy, float oz,
                                 float radius, float progress) {
        float inner = Math.max(0.0F, radius - RING_THICKNESS);
        float alpha = 0.9F * (1.0F - progress);

        poseStack.pushPose();
        poseStack.translate(ox, oy, oz);
        Matrix4f m = poseStack.last().pose();
        // Horizontal ring, then the two vertical ones crossing at right angles: the wave goes in all six directions.
        SingularityMesh.ring(vc, m, inner, radius, 0.0F, 0.0F, 120, 255, 190, 0.0F, alpha, 0, 0.0F);
        SingularityMesh.ring(vc, m, inner, radius, Mth.HALF_PI, 0.0F, 120, 255, 190, 0.0F, alpha, 0, 0.0F);
        SingularityMesh.ring(vc, m, inner, radius, Mth.HALF_PI, Mth.HALF_PI, 120, 255, 190, 0.0F, alpha, 0, 0.0F);
        poseStack.popPose();
    }

    private static void drawOres(VertexConsumer vc, Matrix4f pose, ClientLevel level, VeinHighlights.Pulse pulse,
                                 Vec3 camera, float elapsed, float waveMs, float waveProgress, float waveRadius,
                                 float life, long now) {
        float time = (now % 100_000L) * 0.006F;

        for (int i = 0; i < pulse.positions.length; i++) {
            float distance = pulse.distances[i];
            // The ore lights up when the wave reaches it.
            if (waveProgress < 1.0F && distance > waveRadius) {
                continue;
            }
            BlockPos pos = pulse.positions[i];
            // Mined or replaced: no highlight any more.
            if (level.getBlockState(pos).getBlock() != pulse.blocks[i]) {
                continue;
            }

            // Moment at which the wave passed this ore (inverse of easeOut).
            float revealAt = (1.0F - Mth.sqrt(1.0F - Mth.clamp(distance / pulse.radius, 0.0F, 1.0F))) * waveMs;
            float flash = Mth.clamp(1.0F - (elapsed - revealAt) / REVEAL_FLASH_MS, 0.0F, 1.0F);
            float breathe = 0.5F + 0.5F * Mth.sin(time + i * 0.9F);

            // Ascended pulses are golden instead of green.
            int baseR = pulse.ascended ? 255 : BASE_R;
            int baseG = pulse.ascended ? 200 : BASE_G;
            int baseB = pulse.ascended ? 60 : BASE_B;
            int r = (int) (baseR + (255 - baseR) * flash);
            int g = (int) (baseG + (255 - baseG) * flash);
            int b = (int) (baseB + (255 - baseB) * flash);
            int fillAlpha = alpha(life * (0.12F + 0.12F * breathe) + 0.4F * flash);
            int frameAlpha = alpha(life * (0.65F + 0.3F * breathe) + 0.35F * flash);

            float x0 = (float) (pos.getX() - camera.x) - GROW;
            float y0 = (float) (pos.getY() - camera.y) - GROW;
            float z0 = (float) (pos.getZ() - camera.z) - GROW;
            float x1 = x0 + 1.0F + 2.0F * GROW;
            float y1 = y0 + 1.0F + 2.0F * GROW;
            float z1 = z0 + 1.0F + 2.0F * GROW;

            BoxMesh.box(vc, pose, x0, y0, z0, x1, y1, z1, r, g, b, fillAlpha);
            BoxMesh.outline(vc, pose, x0, y0, z0, x1, y1, z1, FRAME, r, g, b, frameAlpha);
        }
    }

    private static float easeOut(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv;
    }

    private static int alpha(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}