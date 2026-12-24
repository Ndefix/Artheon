package com.ndefix.artheon.client;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactContainer;
import com.ndefix.artheon.artifact.ArtifactHolder;
import com.ndefix.artheon.artifact.SlotActivatable;
import com.ndefix.artheon.upgrade.Ascension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Client-only. Draws occupied artifact slot(s) next to the hotbar. Never reference from server-side code. */
public final class ArtifactHud {

    /** Size of a hotbar slot frame in pixels (the vanilla hotbar sprite is 22 px high). */
    private static final int FRAME = 22;
    /** Distance between the right edge of the hotbar and our first frame. */
    private static final int GAP_FROM_HOTBAR = 8;
    /** Distance between two artifact frames, used only when SLOT_COUNT > 1. */
    private static final int GAP_BETWEEN = 2;
    /** Half of the hotbar width (182 px / 2). */
    private static final int HOTBAR_HALF_WIDTH = 91;

    private static final ResourceLocation SLOT_TEXTURE = Constants.id("textures/gui/artifact_slot.png");

    private ArtifactHud() {
    }

    public static void render(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui) {
            return;
        }

        float now = minecraft.level.getGameTime() + partialTick;
        ArtifactContainer container = ArtifactHolder.containerOf(player);
        int baseX = graphics.guiWidth() / 2 + HOTBAR_HALF_WIDTH + GAP_FROM_HOTBAR;
        int y = graphics.guiHeight() - FRAME;

        // Only occupied slots are drawn, packed next to each other.
        int drawn = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }

            int x = baseX + drawn * (FRAME + GAP_BETWEEN);
            drawFrame(graphics, x, y);
            if (Ascension.isAscended(stack)) {
                drawAscendedFrame(graphics, x, y, now);
            }
            // Same 3 px inset the vanilla hotbar uses for its items.
            graphics.renderItem(stack, x + 3, y + 3);
            if (stack.getItem() instanceof SlotActivatable artifact) {
                // Replaces the vanilla overlay, which is lost on relog and cannot show the remaining time.
                ArtifactCooldownIndicator.render(graphics, minecraft.font, i, stack, artifact, x, y, now);
            } else {
                graphics.renderItemDecorations(minecraft.font, stack, x + 3, y + 3);
            }
            drawn++;
        }
    }

    /** Pulsing violet-gold border with two sparks running around it. */
    private static void drawAscendedFrame(GuiGraphics graphics, int x, int y, float now) {
        int alpha = 150 + (int) (100.0F * (0.5F + 0.5F * (float) Math.sin(now * 0.15F)));
        int color = (alpha << 24) | 0xFFC640;
        graphics.fill(x - 1, y - 1, x + FRAME + 1, y, color);
        graphics.fill(x - 1, y + FRAME, x + FRAME + 1, y + FRAME + 1, color);
        graphics.fill(x - 1, y, x, y + FRAME, color);
        graphics.fill(x + FRAME, y, x + FRAME + 1, y + FRAME, color);
        graphics.fill(x - 2, y - 2, x + FRAME + 2, y - 1, 0x60B070FF);
        for (int i = 0; i < 2; i++) {
            int step = ((int) now + i * 2 * FRAME) % (4 * FRAME);
            int along = step % FRAME;
            int side = step / FRAME;
            int sx = side == 0 ? x + along : side == 1 ? x + FRAME : side == 2 ? x + FRAME - along : x - 1;
            int sy = side == 0 ? y - 1 : side == 1 ? y + along : side == 2 ? y + FRAME : y + FRAME - along;
            graphics.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFFFFF4C0);
        }
    }

    private static void drawFrame(GuiGraphics graphics, int x, int y) {
        graphics.blit(SLOT_TEXTURE, x, y, 0, 0, FRAME, FRAME, FRAME, FRAME);
    }
}