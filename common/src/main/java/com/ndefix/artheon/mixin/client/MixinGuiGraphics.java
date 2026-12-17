package com.ndefix.artheon.mixin.client;

import com.ndefix.artheon.client.ArtifactTooltipFrame;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Every tooltip of the game ends up in renderTooltipInternal, on Fabric and on NeoForge.
 * Vanilla order: background, translate(0, 0, 400), text, images.
 */
@Mixin(GuiGraphics.class)
public abstract class MixinGuiGraphics {

    /** Right after the background and right before the text: the first translate() call of the method. */
    @Inject(method = "renderTooltipInternal",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0))
    private void artheon$renderTooltipInterior(Font font, List<ClientTooltipComponent> components, int mouseX,
                                               int mouseY, ClientTooltipPositioner positioner, CallbackInfo ci) {
        ArtifactTooltipFrame.renderInterior((GuiGraphics) (Object) this, font, components, mouseX, mouseY, positioner);
    }

    /** After text and images. */
    @Inject(method = "renderTooltipInternal", at = @At("TAIL"))
    private void artheon$renderTooltipFrame(Font font, List<ClientTooltipComponent> components, int mouseX,
                                            int mouseY, ClientTooltipPositioner positioner, CallbackInfo ci) {
        ArtifactTooltipFrame.renderFrame((GuiGraphics) (Object) this, font, components, mouseX, mouseY, positioner);
    }
}