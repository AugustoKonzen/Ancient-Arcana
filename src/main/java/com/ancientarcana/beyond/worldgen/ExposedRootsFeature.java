package com.ancientarcana.beyond.worldgen;

import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A root of an Astral Tree that comes out of the ground and goes back into it. */
public final class ExposedRootsFeature extends Feature<NoneFeatureConfiguration> {
    public ExposedRootsFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Direction way = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        BlockState root = BeyondBlocks.ASTRAL_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis());
        BlockPos.MutableBlockPos pos = context.origin().mutable();
        int length = 3 + random.nextInt(4), placed = 0;
        for (int i = 0; i < length; i++) {
            if (level.getBlockState(pos.below()).isAir()) pos.move(Direction.DOWN);
            else if (level.getBlockState(pos).is(ModTags.BEYOND_TERRAIN)) pos.move(Direction.UP);
            if (!level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty() || !level.getBlockState(pos.below()).is(ModTags.BEYOND_TERRAIN)) break;
            level.setBlock(pos, root, Block.UPDATE_CLIENTS);
            placed++;
            pos.move(way);
            if (random.nextInt(3) == 0) pos.move(way.getClockWise());
        }
        return placed > 0;
    }
}
