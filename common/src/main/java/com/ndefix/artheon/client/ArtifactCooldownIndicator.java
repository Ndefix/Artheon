package com.ndefix.artheon.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import com.ndefix.artheon.artifact.SlotActivatable;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.Locale;

/**
 * Client-only. Cooldown indicator drawn over the item in the HUD artifact slot:
 * a clock wipe (dark wedge that uncovers the icon clockwise from 12 o'clock, with an accent coloured hand),
 * the remaining seconds, and a short flash when the artifact becomes ready.
 * Procedural, no textures. The time comes from the persistent READY_AT_TICK component, so it survives relog.
 * Render thread only. Never reference from server-side code.
 */
public final class ArtifactCooldownIndicator {

    /** The item is drawn 3 px inside the 22 px frame. */
    private static final int ITEM_OFFSET = 3;
    private static final int ITEM_SIZE = 16;
    private static final float HALF = ITEM_SIZE / 2.0F;

    /** Above the item model; the text goes above the wedge. */
    private static final float Z_OVERLAY = 200.0F;
    private static final float Z_TEXT = 300.0F;

    /** Corners of the item square in clockwise order, starting at the top right (45, 135, 225, 315 degrees). */
    private static final int[] CORNER_X = {1, 1, -1, -1};
    private static final int[] CORNER_Y = {-1, 1, 1, -1};

    private static final float SHADE_DARKNESS = 0.18F;
    private static final int SHADE_ALPHA = 184;
    private static final float HAND_HALF_WIDTH = 0.5F;
    /** Below this many remaining ticks the time is shown with one decimal. */
    private static final float DECIMAL_BELOW_TICKS = 200.0F;

    private static final long FLASH_MS = 550L;
    private static final float FLASH_GROWTH = 5.0F;
    private static final float FLASH_WHITE_ALPHA = 0.55F;
    /** A flash is shown only if the last frame before "ready" was this close to the end (not after a swap or relog). */
    private static final float FLASH_TRIGGER_TICKS = 15.0F;

    private static final float[] WEDGE_X = new float[8];
    private static final float[] WEDGE_Y = new float[8];

    /** Per artifact slot, to detect the moment a cooldown ends. */
    private static final class SlotState {
        private Item item;
        private float lastRemaining;
        private long flashStart = -1L;
    }

    private static final SlotState[] STATES = new SlotState[ArtifactSlotLayout.SLOT_COUNT];

    static {
        for (int i = 0; i < STATES.length; i++) {
            STATES[i] = new SlotState();
        }
    }

    private ArtifactCooldownIndicator() {
    }

    /**
     * @param frameX,frameY top-left of the 22x22 slot frame
     * @param now           client game time plus partial tick
     */
    public static void render(GuiGraphics graphics, Font font, int slot, ItemStack stack, SlotActivatable artifact,
                              int frameX, int frameY, float now) {
        if (slot < 0 || slot >= STATES.length) {
            return;
        }
        SlotState state = STATES[slot];
        Item item = stack.getItem();
        if (state.item != item) {
            state.item = item;
            state.lastRemaining = 0.0F;
            state.flashStart = -1L;
        }

        int baseTotal = artifact.cooldownTicks();
        int total = ArtifactCooldown.effectiveTotal(stack, baseTotal);
        float remaining = baseTotal > 0 ? ArtifactCooldown.remainingSmooth(stack, now, baseTotal) : 0.0F;
        Integer color = artifact.accent().getColor();
        int rgb = color != null ? color : 0xFFFFFF;

        int itemX = frameX + ITEM_OFFSET;
        int itemY = frameY + ITEM_OFFSET;

        if (remaining > 0.0F) {
            drawCooldown(graphics, font, itemX, itemY, remaining, total, rgb);
        } else if (state.lastRemaining > 0.0F && state.lastRemaining <= FLASH_TRIGGER_TICKS) {
            state.flashStart = Util.getMillis();
        }
        state.lastRemaining = remaining;

        if (state.flashStart >= 0L) {
            long elapsed = Util.getMillis() - state.flashStart;
            if (elapsed >= FLASH_MS) {
                state.flashStart = -1L;
            } else {
                drawReadyFlash(graphics, itemX, itemY, elapsed / (float) FLASH_MS, rgb);
            }
        }
    }

    private static void drawCooldown(GuiGraphics graphics, Font font, int itemX, int itemY, float remaining,
                                     int total, int rgb) {
        float fraction = Mth.clamp(remaining / total, 0.0F, 1.0F);
        float cx = itemX + HALF;
        float cy = itemY + HALF;
        // Angle already elapsed, clockwise from 12 o'clock. The dark wedge covers the rest.
        float theta = Mth.TWO_PI * (1.0F - fraction);

        // Point where the ray at angle theta leaves the item square.
        float dirX = Mth.sin(theta);
        float dirY = -Mth.cos(theta);
        float reach = HALF / Math.max(Math.abs(dirX), Math.abs(dirY));
        float edgeX = dirX * reach;
        float edgeY = dirY * reach;

        // Wedge outline: that point, every corner after it (clockwise), and the top centre (angle 360).
        int count = 0;
        WEDGE_X[count] = edgeX;
        WEDGE_Y[count] = edgeY;
        count++;
        for (int k = 0; k < CORNER_X.length; k++) {
            if ((2 * k + 1) * Mth.PI / 4.0F > theta) {
                WEDGE_X[count] = CORNER_X[k] * HALF;
                WEDGE_Y[count] = CORNER_Y[k] * HALF;
                count++;
            }
        }
        WEDGE_X[count] = 0.0F;
        WEDGE_Y[count] = -HALF;
        count++;

        int shadeR = (int) (((rgb >> 16) & 0xFF) * SHADE_DARKNESS);
        int shadeG = (int) (((rgb >> 8) & 0xFF) * SHADE_DARKNESS);
        int shadeB = (int) ((rgb & 0xFF) * SHADE_DARKNESS);

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Z_OVERLAY);
        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer vc = graphics.bufferSource().getBuffer(RenderType.gui());

        for (int i = 0; i < count - 1; i++) {
            triangle(vc, pose, cx, cy, cx + WEDGE_X[i], cy + WEDGE_Y[i], cx + WEDGE_X[i + 1], cy + WEDGE_Y[i + 1],
                    shadeR, shadeG, shadeB, SHADE_ALPHA);
        }
        hand(vc, pose, cx, cy, cx + edgeX, cy + edgeY, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
        // Drawn in call order (depth test is off while flushing), so the text below ends up on top.
        graphics.flush();

        graphics.pose().translate(0.0F, 0.0F, Z_TEXT - Z_OVERLAY);
        String text = remaining < DECIMAL_BELOW_TICKS
                ? String.format(Locale.ROOT, "%.1f", remaining / 20.0F)
                : Integer.toString(Mth.ceil(remaining / 20.0F));
        graphics.drawCenteredString(font, text, Math.round(cx), Math.round(cy) - font.lineHeight / 2 + 1, 0xFFFFFF);
        graphics.pose().popPose();
    }

    /** White flash over the item plus an accent coloured outline that grows and fades. */
    private static void drawReadyFlash(GuiGraphics graphics, int itemX, int itemY, float progress, int rgb) {
        float inverse = 1.0F - progress;
        int growth = Math.round(FLASH_GROWTH * (1.0F - inverse * inverse));
        int outline = argb(inverse, rgb);
        int white = argb(FLASH_WHITE_ALPHA * inverse * inverse, 0xFFFFFF);

        int x1 = itemX - growth;
        int y1 = itemY - growth;
        int x2 = itemX + ITEM_SIZE + growth;
        int y2 = itemY + ITEM_SIZE + growth;

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Z_OVERLAY);
        graphics.fill(itemX, itemY, itemX + ITEM_SIZE, itemY + ITEM_SIZE, white);
        graphics.fill(x1, y1, x2, y1 + 1, outline);
        graphics.fill(x1, y2 - 1, x2, y2, outline);
        graphics.fill(x1, y1 + 1, x1 + 1, y2 - 1, outline);
        graphics.fill(x2 - 1, y1 + 1, x2, y2 - 1, outline);
        graphics.pose().popPose();
    }

    private static int argb(float alpha, int rgb) {
        return (Mth.clamp((int) (alpha * 255.0F + 0.5F), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    /** Both windings, because the render type may cull back faces; the fourth vertex repeats the third. */
    private static void triangle(VertexConsumer vc, Matrix4f m, float ax, float ay, float bx, float by,
                                 float cx, float cy, int r, int g, int b, int a) {
        vertex(vc, m, ax, ay, r, g, b, a);
        vertex(vc, m, bx, by, r, g, b, a);
        vertex(vc, m, cx, cy, r, g, b, a);
        vertex(vc, m, cx, cy, r, g, b, a);

        vertex(vc, m, cx, cy, r, g, b, a);
        vertex(vc, m, bx, by, r, g, b, a);
        vertex(vc, m, ax, ay, r, g, b, a);
        vertex(vc, m, ax, ay, r, g, b, a);
    }

    /** A 1 px wide line from the centre to the edge of the wedge. */
    private static void hand(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1,
                             int r, int g, int b) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 1.0E-3F) {
            return;
        }
        float nx = -dy / length * HAND_HALF_WIDTH;
        float ny = dx / length * HAND_HALF_WIDTH;
        int a = 230;

        vertex(vc, m, x0 + nx, y0 + ny, r, g, b, a);
        vertex(vc, m, x1 + nx, y1 + ny, r, g, b, a);
        vertex(vc, m, x1 - nx, y1 - ny, r, g, b, a);
        vertex(vc, m, x0 - nx, y0 - ny, r, g, b, a);

        vertex(vc, m, x0 - nx, y0 - ny, r, g, b, a);
        vertex(vc, m, x1 - nx, y1 - ny, r, g, b, a);
        vertex(vc, m, x1 + nx, y1 + ny, r, g, b, a);
        vertex(vc, m, x0 + nx, y0 + ny, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, int r, int g, int b, int a) {
        vc.addVertex(m, x, y, 0.0F).setColor(r, g, b, a);
    }
}