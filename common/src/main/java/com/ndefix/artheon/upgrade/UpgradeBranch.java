package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.Constants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Arrays;
import java.util.List;

/**
 * One linear branch of an artifact's tree. The number of costs is the number of levels, so a longer branch
 * is just a longer cost list. The id is stored in item data: do not rename it once worlds exist.
 */
public record UpgradeBranch(String id, UpgradeStat stat, double perLevel, List<Integer> costs) {

    public static UpgradeBranch of(String id, UpgradeStat stat, double perLevel, int... costs) {
        return new UpgradeBranch(id, stat, perLevel, Arrays.stream(costs).boxed().toList());
    }

    /** 16x16 GUI texture named after the branch id. */
    public ResourceLocation icon() {
        return Constants.id("textures/gui/upgrade/" + id + ".png");
    }

    public int maxLevel() {
        return costs.size();
    }

    /** Cost of reaching the given level (1-based). */
    public int costOf(int level) {
        return costs.get(level - 1);
    }

    /** Total stat value at the given level. */
    public double valueAt(int level) {
        return perLevel * Mth.clamp(level, 0, maxLevel());
    }

    public MutableComponent name() {
        return Component.translatable("upgrade." + Constants.MOD_ID + ".branch." + id);
    }

    /** E.g. "Cooldown -20%". */
    public MutableComponent describe(int level) {
        return Component.translatable(stat.translationKey(), stat.formatValue(valueAt(level)));
    }
}
