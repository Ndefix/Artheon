package com.ndefix.artheon.mixin.client;

import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class MixinCreativeModeInventoryScreen {

    /**
     * selectTab() wraps every InventoryMenu slot for the creative "inventory" tab and places indices >= 36
     * on the hotbar row, so our slot would overlap the hotbar. Limiting the loop hides it in creative.
     * The item stays untouched in the player's artifact container.
     */
    @Redirect(method = "selectTab",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/NonNullList;size()I"))
    private int artheon$hideArtifactSlots(NonNullList<Slot> slots) {
        return Math.min(slots.size(), ArtifactSlotLayout.FIRST_MENU_INDEX);
    }
}