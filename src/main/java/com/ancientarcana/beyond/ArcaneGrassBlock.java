package com.ancientarcana.beyond;

import com.ancientarcana.registry.BeyondBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;

/** Spreads over Astral Soil and dies under solid blocks, like grass, but its own light is enough for it. */
public final class ArcaneGrassBlock extends AstralSoilBlock {
    public ArcaneGrassBlock(Properties properties) { super(properties); }

    private boolean survives(LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockState cover = level.getBlockState(above);
        return cover.getFluidState().isEmpty() && LightEngine.getLightBlockInto(level, defaultBlockState(), pos, cover, above, Direction.UP, cover.getLightBlock(level, above)) < level.getMaxLightLevel();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, 2)) return;
        if (!survives(level, pos)) {
            level.setBlockAndUpdate(pos, BeyondBlocks.ASTRAL_SOIL.get().defaultBlockState());
            return;
        }
        for (int i = 0; i < 3; i++) {
            BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(4) - 2, random.nextInt(3) - 1);
            if (level.getBlockState(target).is(BeyondBlocks.ASTRAL_SOIL.get()) && survives(level, target)) level.setBlockAndUpdate(target, defaultBlockState());
        }
    }
}
