package com.ndefix.artheon.artifact;

import com.ndefix.artheon.registry.ModDataComponents;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Shared cooldown handling: persistent value on the stack plus the vanilla icon overlay.
 * Every "baseTicks" argument is the BASE cooldown of the artifact; upgrades stored on the stack are applied here.
 */
public final class ArtifactCooldown {

    /**
     * The client clock can run slightly behind the server clock (it is only resynchronised periodically), which would
     * make a fresh cooldown look longer than its total. The HUD tolerates this much before treating a value as stale.
     */
    private static final float HUD_SLACK_TICKS = 40.0F;

    private ArtifactCooldown() {
    }

    /** Cooldown of this stack after upgrades. */
    public static int effectiveTotal(ItemStack stack, int baseTicks) {
        return UpgradeEffects.cooldownTicks(stack, baseTicks);
    }

    /** Remaining ticks, 0 if ready. Values further away than one full cooldown are treated as stale. */
    public static int remaining(ItemStack stack, long now, int baseTicks) {
        Long readyAt = stack.get(ModDataComponents.READY_AT_TICK);
        if (readyAt == null) {
            return 0;
        }
        long remaining = readyAt - now;
        if (remaining <= 0 || remaining > effectiveTotal(stack, baseTicks)) {
            return 0;
        }
        return (int) remaining;
    }

    /**
     * Client side, for smooth animation: remaining ticks as a float (pass gameTime + partialTick), 0 if ready.
     * The result never exceeds the effective total.
     */
    public static float remainingSmooth(ItemStack stack, float now, int baseTicks) {
        Long readyAt = stack.get(ModDataComponents.READY_AT_TICK);
        if (readyAt == null) {
            return 0.0F;
        }
        int total = effectiveTotal(stack, baseTicks);
        float remaining = readyAt - now;
        if (remaining <= 0.0F || remaining > total + HUD_SLACK_TICKS) {
            return 0.0F;
        }
        return Math.min(remaining, total);
    }

    public static void start(ServerPlayer player, Item item, ItemStack stack, long now, int baseTicks) {
        int total = effectiveTotal(stack, baseTicks);
        stack.set(ModDataComponents.READY_AT_TICK, now + total);
        player.getCooldowns().addCooldown(item, total);
    }

    /**
     * Call right after the stack's upgrades changed, with the remaining ticks measured BEFORE the change:
     * a running cooldown is shortened to the new total, never lengthened.
     */
    public static void capRunning(ServerPlayer player, Item item, ItemStack stack, long now,
                                  int remainingBefore, int baseTicks) {
        int capped = Math.min(remainingBefore, effectiveTotal(stack, baseTicks));
        if (capped < remainingBefore) {
            stack.set(ModDataComponents.READY_AT_TICK, now + capped);
            player.getCooldowns().removeCooldown(item);
            player.getCooldowns().addCooldown(item, capped);
        }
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