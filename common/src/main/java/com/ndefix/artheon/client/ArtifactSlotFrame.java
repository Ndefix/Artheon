package com.ndefix.artheon.client;

import net.minecraft.client.gui.GuiGraphics;

/** Client-only. Draws a vanilla-looking 18x18 slot frame. */
public final class ArtifactSlotFrame {

    private static final int COLOR_DARK = 0xFF373737;
    private static final int COLOR_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_FACE = 0xFF8B8B8B;

    private ArtifactSlotFrame() {
    }

    /** x, y = top-left corner of the frame, one pixel outside the item area. */
    public static void draw(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, COLOR_FACE);
        graphics.fill(x, y, x + 17, y + 1, COLOR_DARK);
        graphics.fill(x, y, x + 1, y + 17, COLOR_DARK);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, COLOR_LIGHT);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, COLOR_LIGHT);
    }
}