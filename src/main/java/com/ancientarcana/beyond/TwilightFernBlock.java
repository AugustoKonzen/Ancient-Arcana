package com.ancientarcana.beyond;

import com.ancientarcana.registry.BeyondBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Also grows on the bare Voidstone of its basins. */
public final class TwilightFernBlock extends BushBlock {
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 13, 14);

    public TwilightFernBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) { return state.is(BeyondBlocks.VOIDSTONE.get()) || super.mayPlaceOn(state, level, pos); }
}
