package com.ancientarcana.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Ornament that lets a spark of soul out now and then. */
public final class SoulRuneBlock extends Block {
    public SoulRuneBlock(Properties properties) { super(properties); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(14) != 0) return;
        Direction side = Direction.getRandom(random);
        BlockPos next = pos.relative(side);
        if (level.getBlockState(next).isCollisionShapeFullBlock(level, next)) return;
        level.addParticle(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5 + side.getStepX() * 0.65, pos.getY() + 0.5 + side.getStepY() * 0.65, pos.getZ() + 0.5 + side.getStepZ() * 0.65, 0, 0.03, 0);
    }
}
