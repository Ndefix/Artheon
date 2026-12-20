package com.ndefix.artheon.block;

import com.mojang.serialization.MapCodec;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.altar.AltarMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Right-click opens the AltarMenu. Server logic only; the screen is registered by the loaders. */
public class AscensionAltarBlock extends Block {

    public static final MapCodec<AscensionAltarBlock> CODEC = simpleCodec(AscensionAltarBlock::new);

    private static final Component TITLE = Component.translatable("container." + Constants.MOD_ID + ".ascension_altar");
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0);

    public AscensionAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        MenuProvider provider = state.getMenuProvider(level, pos);
        if (provider != null) {
            player.openMenu(provider);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
                (id, inventory, player) -> new AltarMenu(id, inventory, ContainerLevelAccess.create(level, pos)), TITLE);
    }

    /** Light vanilla particles only; addParticle honours the player's particle setting. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;
        double top = pos.getY() + 1.0;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.END_ROD,
                    cx + (random.nextDouble() - 0.5) * 0.7, top + 0.05, cz + (random.nextDouble() - 0.5) * 0.7,
                    0.0, 0.025, 0.0);
        }
        if (random.nextInt(8) == 0) {
            // ENCHANT particles fly from the spawn point by the given offset: these sink onto the altar.
            level.addParticle(ParticleTypes.ENCHANT, cx, top + 1.4, cz,
                    (random.nextDouble() - 0.5) * 1.2, -1.2, (random.nextDouble() - 0.5) * 1.2);
        }
    }
}