package com.ndefix.artheon.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactActivation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Client-only. Never reference this class from server-side code. */
public final class ArtifactKeyMappings {

    public static final KeyMapping ACTIVATE = new KeyMapping(
            ArtifactActivation.KEY_TRANSLATION,
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_G,
            "key.categories." + Constants.MOD_ID);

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
        return pressed
                && minecraft.player != null
                && minecraft.level != null
                && minecraft.screen == null
                && !minecraft.player.isSpectator();
    }
}