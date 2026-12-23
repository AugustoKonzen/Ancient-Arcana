package com.ancientarcana.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Its golden fire is harmless. */
public final class SacredBrazierBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(box(5, 0, 5, 11, 7, 11), box(2, 7, 2, 14, 12, 14));

    public SacredBrazierBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.3 + random.nextDouble() * 0.4, y = pos.getY() + 0.9 + random.nextDouble() * 0.4, z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
        level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.WAX_ON, x, y, z, 0, 0.03, 0);
    }
}
