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

@Mixin(GuiGraphics.class)
public abstract class MixinGuiGraphics {

    /** Every tooltip of the game ends up in this method, on Fabric and on NeoForge. TAIL = after text and images. */
    @Inject(method = "renderTooltipInternal", at = @At("TAIL"))
    private void artheon$renderTooltipFrame(Font font, List<ClientTooltipComponent> components, int mouseX,
                                            int mouseY, ClientTooltipPositioner positioner, CallbackInfo ci) {
        ArtifactTooltipFrame.render((GuiGraphics) (Object) this, font, components, mouseX, mouseY, positioner);
    }
}