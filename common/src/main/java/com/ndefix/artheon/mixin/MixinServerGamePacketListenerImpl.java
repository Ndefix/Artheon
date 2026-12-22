package com.ndefix.artheon.mixin;

import com.ndefix.artheon.artifact.ArtifactSlot;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla only accepts creative slot updates for menu slots 1-45, so artifact slots are handled here. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinServerGamePacketListenerImpl {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
    private void artheon$setCreativeArtifactSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        // The first call runs on the network thread; vanilla reschedules it and we handle the second one.
        if (!this.player.server.isSameThread() || !this.player.gameMode.isCreative()) {
            return;
        }

        int index = packet.slotNum();
        if (index < 0 || index >= this.player.inventoryMenu.slots.size()) {
            return;
        }
        Slot slot = this.player.inventoryMenu.getSlot(index);
        if (!(slot instanceof ArtifactSlot)) {
            return;
        }

        ItemStack stack = packet.itemStack();
        boolean valid = stack.isEmpty()
                || (slot.mayPlace(stack) && stack.getCount() <= slot.getMaxStackSize(stack));
        if (valid) {
            slot.setByPlayer(stack);
            this.player.inventoryMenu.broadcastChanges();
        }
        ci.cancel();
    }
}