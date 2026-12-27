package com.ancientarcana.beyond;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Frame of the portal. Those the magic itself puts in place are bound to it and drop nothing, so that repairs are not a source of blocks. */
public final class ConvergenceStoneBlock extends Block {
    public static final BooleanProperty BOUND = BooleanProperty.create("bound");

    public ConvergenceStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BOUND, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BOUND); }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        ConvergenceParts.removed(state, level, pos, next);
    }
}
