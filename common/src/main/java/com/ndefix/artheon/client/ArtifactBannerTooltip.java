package com.ndefix.artheon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactBanner;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Client-only. Divider under the item name: a tinted gem with a fading line and a light streak that
 * periodically travels along it. Vanilla places this component right after the first tooltip line.
 * Never reference from server-side code.
 */
public final class ArtifactBannerTooltip implements ClientTooltipComponent {

    private static final ResourceLocation DIVIDER = Constants.id("textures/gui/tooltip/divider.png");
    private static final ResourceLocation SHINE = Constants.id("textures/gui/tooltip/shine.png");

    /** Also the minimum width of every tooltip that has a banner. */
    private static final int WIDTH = 128;
    private static final int TEXTURE_HEIGHT = 8;
    /** Row of the divider texture that holds the bright line. */
    private static final int LINE_ROW = 3;
    /** Height reserved in the tooltip (the texture is drawn 1 px lower, so it is centered). */
    private static final int HEIGHT = 10;

    private static final int SHINE_WIDTH = 16;
    private static final int SHINE_HEIGHT = 2;
    private static final int SHINE_START_X = 10;
    private static final long SHINE_TRAVEL_MS = 1400L;
    private static final long SHINE_PERIOD_MS = 3600L;

    private final float red;
    private final float green;
    private final float blue;

    public ArtifactBannerTooltip(ArtifactBanner banner) {
        int rgb = banner.rgb();
        this.red = ((rgb >> 16) & 0xFF) / 255.0F;
        this.green = ((rgb >> 8) & 0xFF) / 255.0F;
        this.blue = (rgb & 0xFF) / 255.0F;
    }

    float red() {
        return red;
    }

    float green() {
        return green;
    }

    float blue() {
        return blue;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public int getWidth(Font font) {
        return WIDTH;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        RenderSystem.enableBlend();
        int top = y + (HEIGHT - TEXTURE_HEIGHT) / 2;

        graphics.setColor(red, green, blue, 1.0F);
        graphics.blit(DIVIDER, x, top, 0, 0, WIDTH, TEXTURE_HEIGHT, WIDTH, TEXTURE_HEIGHT);

        // All banners on screen share the same clock, so the streak runs in sync.
        float cycle = (Util.getMillis() % SHINE_PERIOD_MS) / (float) SHINE_TRAVEL_MS;
        if (cycle < 1.0F) {
            int travel = WIDTH - SHINE_START_X - SHINE_WIDTH;
            int shineX = x + SHINE_START_X + (int) (cycle * travel);
            float alpha = Mth.sin(cycle * Mth.PI) * 0.85F * (1.0F - 0.6F * cycle);
            graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
            graphics.blit(SHINE, shineX, top + LINE_ROW, 0, 0, SHINE_WIDTH, SHINE_HEIGHT, SHINE_WIDTH, SHINE_HEIGHT);
        }
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}