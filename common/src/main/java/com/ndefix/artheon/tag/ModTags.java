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

    /** Entities the Seal of a Hundred Blades never strikes (bosses). Extendable by datapacks. */
    public static final TagKey<EntityType<?>> BLADE_SEAL_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Constants.id("blade_seal_immune"));

    /** Entities the Aegis of the Unbroken never repels (bosses). Its projectile destruction ignores this tag. */
    public static final TagKey<EntityType<?>> AEGIS_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Constants.id("aegis_immune"));

    /** Entities the Stormcaller's Sigil never targets (bosses). Extendable by datapacks. */
    public static final TagKey<EntityType<?>> STORMCALLER_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Constants.id("stormcaller_immune"));

    /** Entities the Arc of the Dawn never hits (bosses). Extendable by datapacks. */
    public static final TagKey<EntityType<?>> DAWN_ARC_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Constants.id("dawn_arc_immune"));

    /** Blocks the Veinseeker's Eye always highlights (contains #c:ores and all vanilla ores). Extendable by datapacks. */
    public static final TagKey<Block> VEIN_DETECTABLE =
            TagKey.create(Registries.BLOCK, Constants.id("vein_detectable"));

    /** Blocks the Veinseeker's Eye never highlights, even if their name contains "ore". Extendable by datapacks. */
    public static final TagKey<Block> VEIN_IGNORED =
            TagKey.create(Registries.BLOCK, Constants.id("vein_ignored"));

    /** Entities the Eye of the Abyss never burns (bosses). Extendable by datapacks. */
    public static final TagKey<EntityType<?>> ABYSS_EYE_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Constants.id("abyss_eye_immune"));

    private ModTags() {
    }
}