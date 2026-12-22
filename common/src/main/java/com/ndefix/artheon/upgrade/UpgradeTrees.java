package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every artifact's upgrade tree. To add a level, append a cost; to add a branch, append a UpgradeBranch. */
public final class UpgradeTrees {

    private static final Map<Item, List<UpgradeBranch>> TREES = new HashMap<>();

    static {
        register(ModItems.WAYFARERS_ANCHOR, recharge());
        register(ModItems.HEART_OF_SINGULARITY, recharge(), overcharge(Items.ENDER_EYE));
        register(ModItems.SEAL_OF_A_HUNDRED_BLADES, recharge(), overcharge(Items.NETHERITE_SWORD));
        register(ModItems.AEGIS_OF_THE_UNBROKEN, recharge(),
                UpgradeBranch.of("bulwark", UpgradeStat.ABSORPTION, 1.0, Items.SHIELD, 4, 6, 9));
        register(ModItems.STORMCALLERS_SIGIL, recharge(), overcharge(Items.LIGHTNING_ROD));
        register(ModItems.ARC_OF_THE_DAWN, recharge(), overcharge(Items.SPECTRAL_ARROW));
        register(ModItems.VEINSEEKERS_EYE, recharge());
    }

    private UpgradeTrees() {
    }

    /** Empty when the item has no tree (for example an item added to the artifacts tag by a datapack). */
    public static List<UpgradeBranch> branchesOf(Item item) {
        return TREES.getOrDefault(item, List.of());
    }

    private static UpgradeBranch recharge() {
        return UpgradeBranch.of("rapid_recharge", UpgradeStat.COOLDOWN, 0.10, Items.CLOCK, 3, 5, 8);
    }

    private static UpgradeBranch overcharge(Item icon) {
        return UpgradeBranch.of("overcharge", UpgradeStat.DAMAGE, 0.15, icon, 3, 5, 8);
    }

    private static void register(Item item, UpgradeBranch... branches) {
        TREES.put(item, List.of(branches));
    }
}