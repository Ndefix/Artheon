package com.ndefix.artheon.client;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactContainer;
import com.ndefix.artheon.artifact.ArtifactHolder;
import com.ndefix.artheon.artifact.SlotActivatable;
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

    private static void drawFrame(GuiGraphics graphics, int x, int y) {
        graphics.blit(SLOT_TEXTURE, x, y, 0, 0, FRAME, FRAME, FRAME, FRAME);
    }
}