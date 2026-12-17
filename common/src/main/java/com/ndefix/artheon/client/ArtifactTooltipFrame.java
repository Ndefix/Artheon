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
 * Client-only. Draws the custom look of artifact tooltips (recognised by the ArtifactBannerTooltip component):
 * the interior (accent gradients + tiled pattern) before the text, and the frame (9-slice ring + corner ornaments)
 * after everything else. Both are called from MixinGuiGraphics. Never reference from server-side code.
 */
public final class ArtifactTooltipFrame {

    private static final ResourceLocation FRAME = Constants.id("textures/gui/tooltip/frame.png");
    private static final ResourceLocation CORNERS = Constants.id("textures/gui/tooltip/corners.png");
    private static final ResourceLocation PATTERN = Constants.id("textures/gui/tooltip/background.png");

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
    /** How much the ornaments and the pattern are brightened towards white compared to the frame. */
    private static final float LIGHTEN = 0.35F;

    /** background.png is 32x32 and tileable. */
    private static final int PATTERN_SIZE = 32;
    private static final float PATTERN_ALPHA = 0.55F;

    /** Accent gradients: opacity at the outer edge, and which part of the height they cover (0..1 from the top). */
    private static final float TOP_GLOW_ALPHA = 0.26F;
    private static final float TOP_GLOW_END = 0.45F;
    private static final float BOTTOM_GLOW_ALPHA = 0.14F;
    private static final float BOTTOM_GLOW_START = 0.60F;

    /** Same z as the tooltip text, so everything is drawn on top of the vanilla background. */
    private static final float Z = 400.0F;

    private ArtifactTooltipFrame() {
    }

    /** Position and size of the vanilla background; null when the tooltip is not an artifact tooltip. */
    private record Layout(ArtifactBannerTooltip banner, int left, int top, int width, int height) {
    }

    private static Layout layout(GuiGraphics graphics, Font font, List<ClientTooltipComponent> components,
                                 int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        ArtifactBannerTooltip banner = null;
        for (ClientTooltipComponent component : components) {
            if (component instanceof ArtifactBannerTooltip found) {
                banner = found;
                break;
            }
        }
        if (banner == null) {
            return null;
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

        return new Layout(banner, origin.x() - PADDING, origin.y() - PADDING,
                contentWidth + 2 * PADDING, contentHeight + 2 * PADDING);
    }

    /** Slow pulse of the brightness (period about 6.3 s), shared by the interior and the frame. */
    private static float pulse() {
        return 0.88F + 0.12F * Mth.sin((Util.getMillis() % 6283L) / 1000.0F);
    }

    // ---------------------------------------------------------------------------------------------------------
    // Interior: after the vanilla background, before the text.
    // ---------------------------------------------------------------------------------------------------------

    public static void renderInterior(GuiGraphics graphics, Font font, List<ClientTooltipComponent> components,
                                      int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        Layout layout = layout(graphics, font, components, mouseX, mouseY, positioner);
        if (layout == null) {
            return;
        }
        ArtifactBannerTooltip banner = layout.banner();
        float pulse = pulse();

        // One pixel inside the vanilla background, so nothing leaks into its notched corners.
        int x0 = layout.left() + 1;
        int y0 = layout.top() + 1;
        int x1 = layout.left() + layout.width() - 1;
        int y1 = layout.top() + layout.height() - 1;
        int topGlowEnd = y0 + Math.round((y1 - y0) * TOP_GLOW_END);
        int bottomGlowStart = y0 + Math.round((y1 - y0) * BOTTOM_GLOW_START);

        RenderSystem.enableBlend();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Z);

        // Gradients first: they use vertex colours and must not be modulated by setColor below.
        graphics.fillGradient(x0, y0, x1, topGlowEnd,
                argb(banner, TOP_GLOW_ALPHA * pulse), argb(banner, 0.0F));
        graphics.fillGradient(x0, bottomGlowStart, x1, y1,
                argb(banner, 0.0F), argb(banner, BOTTOM_GLOW_ALPHA * pulse));

        graphics.setColor(lighten(banner.red()), lighten(banner.green()), lighten(banner.blue()),
                PATTERN_ALPHA * pulse);
        for (int y = y0; y < y1; y += PATTERN_SIZE) {
            int tileHeight = Math.min(PATTERN_SIZE, y1 - y);
            for (int x = x0; x < x1; x += PATTERN_SIZE) {
                int tileWidth = Math.min(PATTERN_SIZE, x1 - x);
                // A partial tile at the right/bottom edge shows only the matching part of the texture.
                graphics.blit(PATTERN, x, y, 0, 0, tileWidth, tileHeight, PATTERN_SIZE, PATTERN_SIZE);
            }
        }

        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().popPose();
    }

    // ---------------------------------------------------------------------------------------------------------
    // Frame: after everything else.
    // ---------------------------------------------------------------------------------------------------------

    public static void renderFrame(GuiGraphics graphics, Font font, List<ClientTooltipComponent> components,
                                   int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        Layout layout = layout(graphics, font, components, mouseX, mouseY, positioner);
        if (layout == null) {
            return;
        }
        ArtifactBannerTooltip banner = layout.banner();
        float pulse = pulse();

        RenderSystem.enableBlend();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Z);

        graphics.setColor(banner.red() * pulse, banner.green() * pulse, banner.blue() * pulse, 1.0F);
        drawRing(graphics, layout.left(), layout.top(), layout.width(), layout.height());

        graphics.setColor(lighten(banner.red()) * pulse, lighten(banner.green()) * pulse,
                lighten(banner.blue()) * pulse, 1.0F);
        drawOrnaments(graphics, layout.left(), layout.top(), layout.width(), layout.height());

        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().popPose();
    }

    private static float lighten(float channel) {
        return channel + (1.0F - channel) * LIGHTEN;
    }

    /** ARGB with the accent colour of the banner and the given opacity (0..1). */
    private static int argb(ArtifactBannerTooltip banner, float alpha) {
        int a = Mth.clamp((int) (alpha * 255.0F + 0.5F), 0, 255);
        int r = Mth.clamp((int) (banner.red() * 255.0F + 0.5F), 0, 255);
        int g = Mth.clamp((int) (banner.green() * 255.0F + 0.5F), 0, 255);
        int b = Mth.clamp((int) (banner.blue() * 255.0F + 0.5F), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** 9-slice without the centre: the interior stays visible. */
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