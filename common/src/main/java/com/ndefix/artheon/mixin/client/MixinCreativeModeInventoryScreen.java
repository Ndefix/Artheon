package com.ndefix.artheon.mixin.client;

import com.ndefix.artheon.artifact.ArtifactSlot;
import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import com.ndefix.artheon.client.ArtifactSlotFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class MixinCreativeModeInventoryScreen {

    /** Mirrors the offhand slot on the other side of the player preview. */
    @Unique
    private static final int ARTHEON$SLOT_X = 127;
    @Unique
    private static final int ARTHEON$SLOT_Y = 20;

    /** selectTab() would place our slot on the hotbar row, so it is moved afterwards. */
    @Inject(method = "selectTab", at = @At("TAIL"))
    private void artheon$positionArtifactSlots(CreativeModeTab tab, CallbackInfo ci) {
        CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) (Object) this;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !screen.isInventoryOpen()) {
            return;
        }

        // The creative menu wraps the inventory slots in the same order.
        int artifactIndex = 0;
        for (int i = 0; i < player.inventoryMenu.slots.size(); i++) {
            if (player.inventoryMenu.slots.get(i) instanceof ArtifactSlot) {
                Slot wrapper = screen.getMenu().slots.get(i);
                ((SlotAccessor) wrapper).artheon$setX(ARTHEON$SLOT_X);
                ((SlotAccessor) wrapper).artheon$setY(ARTHEON$SLOT_Y + artifactIndex * 18);
                artifactIndex++;
            }
        }
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void artheon$renderArtifactSlotFrames(GuiGraphics graphics, float partialTick, int mouseX, int mouseY,
                                                  CallbackInfo ci) {
        if (!((CreativeModeInventoryScreen) (Object) this).isInventoryOpen()) {
            return;
        }
        AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
        for (int i = 0; i < ArtifactSlotLayout.SLOT_COUNT; i++) {
            ArtifactSlotFrame.draw(graphics,
                    screen.artheon$getLeftPos() + ARTHEON$SLOT_X - 1,
                    screen.artheon$getTopPos() + ARTHEON$SLOT_Y + i * 18 - 1);
        }
    }
}