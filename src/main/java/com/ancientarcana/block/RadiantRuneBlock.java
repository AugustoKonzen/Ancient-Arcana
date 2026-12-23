package com.ancientarcana.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Rune of light. Those of a sanctuary that answer to its bell burn brighter once it has rung. */
public final class RadiantRuneBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public RadiantRuneBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LIT); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(state.getValue(LIT) ? 2 : 10) != 0) return;
        Direction side = Direction.getRandom(random);
        BlockPos next = pos.relative(side);
        if (level.getBlockState(next).isCollisionShapeFullBlock(level, next)) return;
        double x = pos.getX() + 0.5 + side.getStepX() * 0.6 + (side.getStepX() == 0 ? random.nextDouble() - 0.5 : 0);
        double y = pos.getY() + 0.5 + side.getStepY() * 0.6 + (side.getStepY() == 0 ? random.nextDouble() - 0.5 : 0);
        double z = pos.getZ() + 0.5 + side.getStepZ() * 0.6 + (side.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0);
        level.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.02, 0);
    }
}
