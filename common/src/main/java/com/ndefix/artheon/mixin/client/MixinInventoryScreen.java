package com.ndefix.artheon.mixin.client;

import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class MixinInventoryScreen {

    private static final int COLOR_DARK = 0xFF373737;
    private static final int COLOR_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_FACE = 0xFF8B8B8B;

    /** Draws a vanilla-looking 18x18 slot frame; the background texture has no room for our slot. */
    @Inject(method = "renderBg", at = @At("TAIL"))
    private void artheon$renderArtifactSlotFrames(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
        for (int i = 0; i < ArtifactSlotLayout.SLOT_COUNT; i++) {
            int x = screen.artheon$getLeftPos() + ArtifactSlotLayout.slotX(i) - 1;
            int y = screen.artheon$getTopPos() + ArtifactSlotLayout.slotY(i) - 1;
            graphics.fill(x, y, x + 18, y + 18, COLOR_FACE);
            graphics.fill(x, y, x + 17, y + 1, COLOR_DARK);
            graphics.fill(x, y, x + 1, y + 17, COLOR_DARK);
            graphics.fill(x + 1, y + 17, x + 18, y + 18, COLOR_LIGHT);
            graphics.fill(x + 17, y + 1, x + 18, y + 18, COLOR_LIGHT);
        }
    }
}