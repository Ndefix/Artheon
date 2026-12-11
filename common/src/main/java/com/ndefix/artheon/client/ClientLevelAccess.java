package com.ndefix.artheon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/**
 * Client-only helper. Must only be called from code that runs on the client (tooltips).
 * Kept in its own class so that the server never loads net.minecraft.client.Minecraft
 * through WayfarersAnchorItem.
 */
public final class ClientLevelAccess {

    private ClientLevelAccess() {
    }

    /** The current client level, or null when no world is loaded. */
    public static Level get() {
        return Minecraft.getInstance().level;
    }
}