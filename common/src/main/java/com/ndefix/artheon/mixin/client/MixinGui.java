package com.ndefix.artheon.mixin.client;

import com.ndefix.artheon.client.ArtifactHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class MixinGui {

    /** Runs right after the vanilla hotbar, so the artifact slot is drawn in the same HUD pass. */
    @Inject(method = "renderItemHotbar", at = @At("TAIL"))
    private void artheon$renderArtifactSlots(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        ArtifactHud.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false));
    }
}