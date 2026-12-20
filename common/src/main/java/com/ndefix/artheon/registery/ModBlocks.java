package com.ndefix.artheon.registry;

import com.ndefix.artheon.block.AscensionAltarBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {

    public static final Block ASCENSION_ALTAR = new AscensionAltarBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLUE)
            .strength(5.0F, 1200.0F)
            .requiresCorrectToolForDrops()
            .lightLevel(state -> 9)
            .noOcclusion()
            .sound(SoundType.AMETHYST));

    private ModBlocks() {
    }
}