package com.ndefix.artheon.artifact;

import com.ndefix.artheon.registry.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Shared cooldown handling: persistent value on the stack plus the vanilla icon overlay. */
public final class ArtifactCooldown {

    private ArtifactCooldown() {
    }

    /** Remaining ticks, 0 if ready. Values further away than one full cooldown are treated as stale. */
    public static int remaining(ItemStack stack, long now, int totalTicks) {
        Long readyAt = stack.get(ModDataComponents.READY_AT_TICK);
        if (readyAt == null) {
            return 0;
        }
        long remaining = readyAt - now;
        if (remaining <= 0 || remaining > totalTicks) {
            return 0;
        }
        return (int) remaining;
    }

    public static void start(ServerPlayer player, Item item, ItemStack stack, long now, int totalTicks) {
        stack.set(ModDataComponents.READY_AT_TICK, now + totalTicks);
        player.getCooldowns().addCooldown(item, totalTicks);
    }

    /** The vanilla overlay is lost on relog; restore it from the persistent value. */
    public static void restoreOverlay(ServerPlayer player, Item item, int remainingTicks) {
        player.getCooldowns().addCooldown(item, remainingTicks);
    }

    public static String format(int ticks) {
        int seconds = (ticks + 19) / 20;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}