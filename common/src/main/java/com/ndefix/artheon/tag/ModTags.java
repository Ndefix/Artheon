package com.ndefix.artheon.tag;

import com.ndefix.artheon.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModTags {

    /** Blocks the Wayfarer's Anchor refuses to save or teleport onto. Extendable by datapacks. */
    public static final TagKey<Block> UNSAFE_TELEPORT_BLOCKS =
            TagKey.create(Registries.BLOCK, Constants.id("unsafe_teleport_blocks"));

    /** Items that may be placed in the artifact slot. Extendable by datapacks. */
    public static final TagKey<Item> ARTIFACTS =
            TagKey.create(Registries.ITEM, Constants.id("artifacts"));

    /** Entities the Heart of Singularity never pulls or damages (bosses). Extendable by datapacks. */
    public static final TagKey<EntityType<?>> SINGULARITY_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Constants.id("singularity_immune"));

    private ModTags() {
    }
}