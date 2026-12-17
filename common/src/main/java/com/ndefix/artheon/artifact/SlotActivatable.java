package com.ndefix.artheon.artifact;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Implemented by items that act when activated from the artifact slot. Always called on the server. */
public interface SlotActivatable {

    /**
     * @param stack the stack inside the artifact slot (may be modified in place)
     * @return true if the activation was handled (successfully or not)
     */
    boolean activateFromSlot(ServerLevel level, ServerPlayer player, ItemStack stack);

    /** Total cooldown after a use, in ticks (0 = the item has none). Read by the HUD indicator. */
    int cooldownTicks();

    /** Accent colour of the item. Read by the HUD indicator. */
    ChatFormatting accent();
}