package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.artifact.ArtifactContainer;
import com.ndefix.artheon.artifact.ArtifactHolder;
import com.ndefix.artheon.component.ArtifactUpgrades;
import com.ndefix.artheon.registry.ModDataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The only place that turns purchased levels into numbers. Server-side effects read the owner's
 * artifact slot at the moment of the effect, so nothing has to be stored on the spawned entities.
 */
public final class UpgradeEffects {

    private static final double MAX_COOLDOWN_REDUCTION = 0.75;
    private static final int MIN_COOLDOWN_TICKS = 20;

    private UpgradeEffects() {
    }

    /** Sum of the stat over all branches of the stack's tree, at the levels stored on the stack. */
    public static double total(ItemStack stack, UpgradeStat stat) {
        if (stack.isEmpty()) {
            return 0.0;
        }
        ArtifactUpgrades upgrades = stack.get(ModDataComponents.ARTIFACT_UPGRADES);
        if (upgrades == null || upgrades.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (UpgradeBranch branch : UpgradeTrees.branchesOf(stack.getItem())) {
            if (branch.stat() == stat) {
                sum += branch.valueAt(upgrades.level(branch.id()));
            }
        }
        return sum;
    }

    /** Cooldown after upgrades: at most 75% shorter, never below one second (and never above the base). */
    public static int cooldownTicks(ItemStack stack, int baseTicks) {
        if (baseTicks <= 0) {
            return baseTicks;
        }
        double cut = Math.min(MAX_COOLDOWN_REDUCTION, total(stack, UpgradeStat.COOLDOWN));
        if (cut <= 0.0) {
            return baseTicks;
        }
        int reduced = (int) Math.round(baseTicks * (1.0 - cut));
        return Math.min(baseTicks, Math.max(MIN_COOLDOWN_TICKS, reduced));
    }

    /** The given artifact in one of the player's artifact slots, or EMPTY. */
    public static ItemStack equipped(Player player, Item item) {
        ArtifactContainer container = ArtifactHolder.containerOf(player);
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.is(item)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 1.0 without upgrades. */
    public static float damageMultiplier(Player owner, Item item) {
        return 1.0F + (float) total(equipped(owner, item), UpgradeStat.DAMAGE);
    }

    public static int bonusLevels(Player owner, Item item, UpgradeStat stat) {
        return (int) Math.round(total(equipped(owner, item), stat));
    }
}