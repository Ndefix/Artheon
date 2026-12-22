package com.ndefix.artheon.mixin.client;

import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.ndefix.artheon.client.ArtifactSlotFrame;

@Mixin(InventoryScreen.class)
public abstract class MixinInventoryScreen {



    /** Draws a vanilla-looking 18x18 slot frame; the background texture has no room for our slot. */
    @Inject(method = "renderBg", at = @At("TAIL"))
    private void artheon$renderArtifactSlotFrames(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
        for (int i = 0; i < ArtifactSlotLayout.SLOT_COUNT; i++) {
            int x = screen.artheon$getLeftPos() + ArtifactSlotLayout.slotX(i) - 1;
            int y = screen.artheon$getTopPos() + ArtifactSlotLayout.slotY(i) - 1;
            ArtifactSlotFrame.draw(graphics, x, y);
        }
    }
}