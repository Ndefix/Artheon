package com.ndefix.artheon.artifact;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * An artifact that is charged while the activation key is held: activateFromSlot is called when the key goes down,
 * releaseFromSlot when it goes up or the hold was interrupted. Always called on the server.
 */
public interface HoldActivatable extends SlotActivatable {

    /**
     * @param cancelled true when the key was not released on purpose (a screen opened, the player died...)
     */
    void releaseFromSlot(ServerLevel level, ServerPlayer player, ItemStack stack, boolean cancelled);
}