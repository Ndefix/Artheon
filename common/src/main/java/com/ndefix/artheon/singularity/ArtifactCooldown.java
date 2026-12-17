package com.ndefix.artheon.artifact;

import com.ndefix.artheon.registry.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Shared cooldown handling: persistent value on the stack plus the vanilla icon overlay. */
public final class ArtifactCooldown {

    /**
     * The client clock can run slightly behind the server clock (it is only resynchronised periodically), which would
     * make a fresh cooldown look longer than its total. The HUD tolerates this much before treating a value as stale.
     */
    private static final float HUD_SLACK_TICKS = 40.0F;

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

    /**
     * Client side, for smooth animation: remaining ticks as a float (pass gameTime + partialTick), 0 if ready.
     * The result never exceeds totalTicks.
     */
    public static float remainingSmooth(ItemStack stack, float now, int totalTicks) {
        Long readyAt = stack.get(ModDataComponents.READY_AT_TICK);
        if (readyAt == null) {
            return 0.0F;
        }
        float remaining = readyAt - now;
        if (remaining <= 0.0F || remaining > totalTicks + HUD_SLACK_TICKS) {
            return 0.0F;
        }
        return Math.min(remaining, totalTicks);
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