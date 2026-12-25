package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.component.ArtifactUpgrades;
import com.ndefix.artheon.registry.ModDataComponents;
import com.ndefix.artheon.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The special upgrade that unlocks once every branch of an artifact is maxed. It is stored as an extra
 * entry of the existing ArtifactUpgrades map, so the item data format does not change.
 */
public final class Ascension {

    /** Stored in item data: never rename. */
    public static final String BRANCH_ID = "ascension";
    public static final int COST = 25;

    private Ascension() {
    }

    /** Ability id of the artifact, or null when the item cannot ascend. */
    public static String abilityId(Item item) {
        if (item == ModItems.WAYFARERS_ANCHOR) return "rift_echo";
        if (item == ModItems.HEART_OF_SINGULARITY) return "supernova";
        if (item == ModItems.SEAL_OF_A_HUNDRED_BLADES) return "judgement";
        if (item == ModItems.AEGIS_OF_THE_UNBROKEN) return "solar_retribution";
        if (item == ModItems.STORMCALLERS_SIGIL) return "tempest";
        if (item == ModItems.ARC_OF_THE_DAWN) return "sunburst";
        if (item == ModItems.EYE_OF_THE_ABYSS) return "abyssal_trinity";
        if (item == ModItems.VEINSEEKERS_EYE) return "all_seeing";
        return null;
    }

    public static ResourceLocation icon(Item item) {
        return Constants.id("textures/gui/upgrade/ascension_" + abilityId(item) + ".png");
    }

    public static boolean isAscended(ItemStack stack) {
        ArtifactUpgrades upgrades = stack.get(ModDataComponents.ARTIFACT_UPGRADES);
        return upgrades != null && upgrades.level(BRANCH_ID) > 0;
    }

    public static boolean isEquippedAscended(Player player, Item item) {
        return isAscended(UpgradeEffects.equipped(player, item));
    }

    public static int totalLevels(ItemStack stack) {
        int total = 0;
        for (UpgradeBranch branch : UpgradeTrees.branchesOf(stack.getItem())) {
            total += branch.maxLevel();
        }
        return total;
    }

    public static int boughtLevels(ItemStack stack) {
        ArtifactUpgrades upgrades = stack.getOrDefault(ModDataComponents.ARTIFACT_UPGRADES, ArtifactUpgrades.EMPTY);
        int bought = 0;
        for (UpgradeBranch branch : UpgradeTrees.branchesOf(stack.getItem())) {
            bought += Math.min(upgrades.level(branch.id()), branch.maxLevel());
        }
        return bought;
    }

    /** True when every branch is maxed and the artifact has not ascended yet. */
    public static boolean isReady(ItemStack stack) {
        int total = totalLevels(stack);
        return total > 0 && abilityId(stack.getItem()) != null && !isAscended(stack) && boughtLevels(stack) == total;
    }
}
