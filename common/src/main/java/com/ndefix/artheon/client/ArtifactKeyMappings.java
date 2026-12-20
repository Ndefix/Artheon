package com.ndefix.artheon.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.artifact.ArtifactContainer;
import com.ndefix.artheon.artifact.ArtifactHolder;
import com.ndefix.artheon.artifact.HoldActivatable;
import com.ndefix.artheon.network.ReleaseArtifactPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/** Client-only. Never reference this class from server-side code. */
public final class ArtifactKeyMappings {

    public static final KeyMapping ACTIVATE = new KeyMapping(
            ArtifactActivation.KEY_TRANSLATION,
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_G,
            "key.categories." + Constants.MOD_ID);

    /** True from a sent press of a hold artifact until its release was sent. */
    private static boolean holding;

    private ArtifactKeyMappings() {
    }

    /**
     * Call once per client tick. Returns true when the activation packet should be sent.
     * Presses are always drained, so keys pressed in a menu do not trigger later.
     */
    public static boolean pollActivation(Minecraft minecraft) {
        boolean pressed = false;
        while (ACTIVATE.consumeClick()) {
            pressed = true;
        }
        // While a hold artifact is being held, extra presses (key repeat) must not start it again.
        if (!pressed || holding) {
            return false;
        }
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null || player.isSpectator()) {
            return false;
        }
        holding = holdsHoldArtifact(player);
        return true;
    }

    /**
     * Call once per client tick, right after pollActivation. Returns the packet to send when a held key went up,
     * otherwise null. A tap shorter than a tick still produces press and release, in that order.
     * Opening a screen (which releases all keys), dying or becoming a spectator cancels instead of releasing.
     */
    public static ReleaseArtifactPayload pollRelease(Minecraft minecraft) {
        if (!holding) {
            return null;
        }
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            holding = false;
            return null;
        }
        boolean interrupted = minecraft.screen != null || !player.isAlive() || player.isSpectator();
        if (!interrupted && ACTIVATE.isDown()) {
            return null;
        }
        holding = false;
        return interrupted ? ReleaseArtifactPayload.CANCELLED : ReleaseArtifactPayload.RELEASED;
    }

    private static boolean holdsHoldArtifact(Player player) {
        ArtifactContainer container = ArtifactHolder.containerOf(player);
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).getItem() instanceof HoldActivatable) {
                return true;
            }
        }
        return false;
    }
}