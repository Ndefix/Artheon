package com.ndefix.artheon.artifact;

import com.ndefix.artheon.Constants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server-side handling of the "activate artifact" key press (and release, for hold artifacts). */
public final class ArtifactActivation {

    /** Translation key of the keybinding. Kept here, not in client code, so the server can reference it safely. */
    public static final String KEY_TRANSLATION = "key." + Constants.MOD_ID + ".activate_artifact";

    private ArtifactActivation() {
    }

    /** Activates the first activatable artifact found in the artifact slots. */
    public static void handle(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        ArtifactContainer container = ArtifactHolder.containerOf(player);
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.getItem() instanceof SlotActivatable activatable) {
                activatable.activateFromSlot(player.serverLevel(), player, stack);
                container.setChanged();
                // Make sure changed components reach the client even if another menu is open on the server.
                player.inventoryMenu.broadcastChanges();
                return;
            }
        }
    }

    /**
     * The activation key went up. Only artifacts that are HoldActivatable care; a release without a matching
     * press (for example the item was taken out of the slot meanwhile) is simply ignored by them.
     */
    public static void handleRelease(ServerPlayer player, boolean cancelled) {
        ArtifactContainer container = ArtifactHolder.containerOf(player);
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.getItem() instanceof HoldActivatable hold) {
                hold.releaseFromSlot(player.serverLevel(), player, stack, cancelled);
                container.setChanged();
                player.inventoryMenu.broadcastChanges();
                return;
            }
        }
    }
}