package com.ancientarcana.block;

import com.ancientarcana.elemental.Affinity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Decorative stone with a glowing rune; it lets go of a mote of its element now and then. */
public final class RuneBlock extends Block {
    private final Affinity affinity;

    public RuneBlock(Affinity affinity, Properties properties) {
        super(properties);
        this.affinity = affinity;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) != 0) return;
        Direction side = Direction.getRandom(random);
        BlockPos next = pos.relative(side);
        if (level.getBlockState(next).isCollisionShapeFullBlock(level, next)) return;
        double x = pos.getX() + 0.5 + side.getStepX() * 0.6 + (side.getStepX() == 0 ? random.nextDouble() - 0.5 : 0);
        double y = pos.getY() + 0.5 + side.getStepY() * 0.6 + (side.getStepY() == 0 ? random.nextDouble() - 0.5 : 0);
        double z = pos.getZ() + 0.5 + side.getStepZ() * 0.6 + (side.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0);
        level.addParticle(affinity.particle, x, y, z, 0, 0.02, 0);
    }
}
