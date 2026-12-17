package com.ndefix.artheon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ndefix.artheon.Constants;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector2ic;

import java.util.List;

/**
 * Client-only. Draws a tinted 9-slice frame and four corner ornaments around the tooltips of artifacts
 * (recognised by the ArtifactBannerTooltip component). Called from MixinGuiGraphics after vanilla has drawn the
 * tooltip, and only paints the 4 px padding ring around the text, so it never covers any text.
 * Never reference from server-side code.
 */
public final class ArtifactTooltipFrame {

    private static final ResourceLocation FRAME = Constants.id("textures/gui/tooltip/frame.png");
    private static final ResourceLocation CORNERS = Constants.id("textures/gui/tooltip/corners.png");

    /** Size of frame.png and of its fixed border (the middle 8x8 part of every edge is stretched). */
    private static final int FRAME_SIZE = 16;
    private static final int BORDER = 4;
    private static final int EDGE = FRAME_SIZE - 2 * BORDER;

    /** Vanilla draws its background this far (px) outside the tooltip content. */
    private static final int PADDING = 4;

    /** corners.png: 12x12, quadrants TL, TR / BL, BR of 6x6 px. They stick out 2 px beyond the frame. */
    private static final int ORNAMENT = 6;
    private static final int ORNAMENT_ATLAS = 12;
    private static final int ORNAMENT_OVERHANG = 2;
    /** How much the ornaments are brightened towards white compared to the frame. */
    private static final float ORNAMENT_LIGHTEN = 0.35F;

    /** Same z as the tooltip text, so the frame is drawn on top of the vanilla background. */
    private static final float Z = 400.0F;

    private ArtifactTooltipFrame() {
    }

    public static void render(GuiGraphics graphics, Font font, List<ClientTooltipComponent> components,
                              int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        ArtifactBannerTooltip banner = findBanner(components);
        if (banner == null) {
            return;
        }

        // Same size calculation as vanilla's GuiGraphics#renderTooltipInternal.
        int contentWidth = 0;
        int contentHeight = components.size() == 1 ? -2 : 0;
        for (ClientTooltipComponent component : components) {
            contentWidth = Math.max(contentWidth, component.getWidth(font));
            contentHeight += component.getHeight();
        }
        Vector2ic origin = positioner.positionTooltip(graphics.guiWidth(), graphics.guiHeight(),
                mouseX, mouseY, contentWidth, contentHeight);

        int left = origin.x() - PADDING;
        int top = origin.y() - PADDING;
        int width = contentWidth + 2 * PADDING;
        int height = contentHeight + 2 * PADDING;

        // Slow pulse of the frame brightness (period about 6.3 s).
        float pulse = 0.88F + 0.12F * Mth.sin((Util.getMillis() % 6283L) / 1000.0F);

        RenderSystem.enableBlend();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Z);

        graphics.setColor(banner.red() * pulse, banner.green() * pulse, banner.blue() * pulse, 1.0F);
        drawRing(graphics, left, top, width, height);

        graphics.setColor(lighten(banner.red()) * pulse, lighten(banner.green()) * pulse,
                lighten(banner.blue()) * pulse, 1.0F);
        drawOrnaments(graphics, left, top, width, height);

        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().popPose();
    }

    private static ArtifactBannerTooltip findBanner(List<ClientTooltipComponent> components) {
        for (ClientTooltipComponent component : components) {
            if (component instanceof ArtifactBannerTooltip banner) {
                return banner;
            }
        }
        return null;
    }

    private static float lighten(float channel) {
        return channel + (1.0F - channel) * ORNAMENT_LIGHTEN;
    }

    /** 9-slice without the centre: the vanilla background stays visible inside. */
    private static void drawRing(GuiGraphics g, int left, int top, int width, int height) {
        int right = left + width - BORDER;
        int bottom = top + height - BORDER;
        int far = FRAME_SIZE - BORDER;

        // Corners.
        g.blit(FRAME, left, top, 0, 0, BORDER, BORDER, FRAME_SIZE, FRAME_SIZE);
        g.blit(FRAME, right, top, far, 0, BORDER, BORDER, FRAME_SIZE, FRAME_SIZE);
        g.blit(FRAME, left, bottom, 0, far, BORDER, BORDER, FRAME_SIZE, FRAME_SIZE);
        g.blit(FRAME, right, bottom, far, far, BORDER, BORDER, FRAME_SIZE, FRAME_SIZE);

        // Edges, stretched.
        int spanX = width - 2 * BORDER;
        int spanY = height - 2 * BORDER;
        g.blit(FRAME, left + BORDER, top, spanX, BORDER, BORDER, 0, EDGE, BORDER, FRAME_SIZE, FRAME_SIZE);
        g.blit(FRAME, left + BORDER, bottom, spanX, BORDER, BORDER, far, EDGE, BORDER, FRAME_SIZE, FRAME_SIZE);
        g.blit(FRAME, left, top + BORDER, BORDER, spanY, 0, BORDER, BORDER, EDGE, FRAME_SIZE, FRAME_SIZE);
        g.blit(FRAME, right, top + BORDER, BORDER, spanY, far, BORDER, BORDER, EDGE, FRAME_SIZE, FRAME_SIZE);
    }

    private static void drawOrnaments(GuiGraphics g, int left, int top, int width, int height) {
        int farX = left + width - ORNAMENT + ORNAMENT_OVERHANG;
        int farY = top + height - ORNAMENT + ORNAMENT_OVERHANG;
        int nearX = left - ORNAMENT_OVERHANG;
        int nearY = top - ORNAMENT_OVERHANG;

        g.blit(CORNERS, nearX, nearY, 0, 0, ORNAMENT, ORNAMENT, ORNAMENT_ATLAS, ORNAMENT_ATLAS);
        g.blit(CORNERS, farX, nearY, ORNAMENT, 0, ORNAMENT, ORNAMENT, ORNAMENT_ATLAS, ORNAMENT_ATLAS);
        g.blit(CORNERS, nearX, farY, 0, ORNAMENT, ORNAMENT, ORNAMENT, ORNAMENT_ATLAS, ORNAMENT_ATLAS);
        g.blit(CORNERS, farX, farY, ORNAMENT, ORNAMENT, ORNAMENT, ORNAMENT, ORNAMENT_ATLAS, ORNAMENT_ATLAS);
    }
}