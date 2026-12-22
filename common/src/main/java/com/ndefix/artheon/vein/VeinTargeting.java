package com.ndefix.artheon.vein;

import com.ndefix.artheon.tag.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * What counts as an ore for the Veinseeker's Eye. Server side only.
 * Order of the checks:
 * 1. artheon:vein_ignored  - always excluded (fix for false positives of step 3).
 * 2. artheon:vein_detectable - always included. It contains #c:ores (the convention tag that Fabric API and NeoForge
 *    provide and that nearly every modded ore uses) and a list of all vanilla ores as a safety net.
 * 3. Name heuristic: the block id contains the WORD "ore"/"ores" (separated by _ / . or -), and the block has no
 *    block entity. A plain contains("ore") would also match core, forest, storage_block, score...
 */
public final class VeinTargeting {

    private static final Pattern WORD_SEPARATOR = Pattern.compile("[_/.\\-]");
    /** Block ids never change at runtime, so the name check is cached. Tags are NOT cached (datapack reload). */
    private static final Map<Block, Boolean> NAME_CACHE = new ConcurrentHashMap<>();

    private VeinTargeting() {
    }

    public static boolean isOre(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        if (state.is(ModTags.VEIN_IGNORED)) {
            return false;
        }
        if (state.is(ModTags.VEIN_DETECTABLE)) {
            return true;
        }
        return NAME_CACHE.computeIfAbsent(state.getBlock(), VeinTargeting::nameLooksLikeOre);
    }

    private static boolean nameLooksLikeOre(Block block) {
        // Machines such as "ore_washer" have a block entity; real ores practically never do.
        if (block instanceof EntityBlock) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        for (String word : WORD_SEPARATOR.split(id.getPath())) {
            if (word.equals("ore") || word.equals("ores")) {
                return true;
            }
        }
        return false;
    }
}
