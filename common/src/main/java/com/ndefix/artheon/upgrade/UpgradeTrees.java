package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.registry.ModItems;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every artifact's upgrade tree. To add a level, append a cost; to add a branch, append a UpgradeBranch. */
public final class UpgradeTrees {

    private static final Map<Item, List<UpgradeBranch>> TREES = new HashMap<>();

    static {
        register(ModItems.WAYFARERS_ANCHOR, recharge(),
                branch("safe_arrival", UpgradeStat.WARD, 3.0), branch("momentum", UpgradeStat.SPEED, 4.0));
        register(ModItems.HEART_OF_SINGULARITY, recharge(), overcharge(),
                branch("event_horizon", UpgradeStat.RADIUS, 1.0));
        register(ModItems.SEAL_OF_A_HUNDRED_BLADES, recharge(), overcharge(),
                branch("binding_steel", UpgradeStat.SLOW, 1.0));
        register(ModItems.AEGIS_OF_THE_UNBROKEN, recharge(),
                UpgradeBranch.of("bulwark", UpgradeStat.ABSORPTION, 1.0, 4, 6, 9),
                branch("restoration", UpgradeStat.REGENERATION, 1.0));
        register(ModItems.STORMCALLERS_SIGIL, recharge(), overcharge(),
                branch("conduction", UpgradeStat.TARGETS, 2.0));
        register(ModItems.ARC_OF_THE_DAWN, recharge(), overcharge(),
                branch("piercing_light", UpgradeStat.PIERCE, 2.0));
        register(ModItems.VEINSEEKERS_EYE, recharge(),
                branch("far_sight", UpgradeStat.RADIUS, 3.0), branch("lingering_vision", UpgradeStat.DURATION, 4.0));
        register(ModItems.EYE_OF_THE_ABYSS, recharge(), overcharge(),
                branch("unblinking", UpgradeStat.DURATION, 2.0));

    }

    private UpgradeTrees() {
    }

    /** Empty when the item has no tree (for example an item added to the artifacts tag by a datapack). */
    public static List<UpgradeBranch> branchesOf(Item item) {
        return TREES.getOrDefault(item, List.of());
    }

    private static UpgradeBranch branch(String id, UpgradeStat stat, double perLevel) {
        return UpgradeBranch.of(id, stat, perLevel, 3, 5, 8);
    }

    private static UpgradeBranch recharge() {
        return branch("rapid_recharge", UpgradeStat.COOLDOWN, 0.10);
    }

    private static UpgradeBranch overcharge() {
        return branch("overcharge", UpgradeStat.DAMAGE, 0.15);
    }

    private static void register(Item item, UpgradeBranch... branches) {
        TREES.put(item, List.of(branches));
    }
}
