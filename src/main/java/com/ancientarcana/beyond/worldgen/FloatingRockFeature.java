package com.ancientarcana.beyond.worldgen;

import com.ancientarcana.registry.BeyondBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A small rock hanging well above the ground, where there is nothing else. */
public final class FloatingRockFeature extends Feature<NoneFeatureConfiguration> {
    public FloatingRockFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos center = context.origin().above(12 + random.nextInt(16));
        int radius = 2 + random.nextInt(3);
        if (center.getY() + radius >= level.getMaxBuildHeight() - 16) return false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius * 2, -radius), center.offset(radius, 2, radius))) if (!level.isEmptyBlock(pos)) return false;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            double edge = 1 - Math.hypot(x, z) / (radius + 0.4);
            if (edge <= 0) continue;
            int depth = (int) Math.round(edge * radius * 1.8 + random.nextDouble());
            for (int y = 0; y >= -depth; y--) level.setBlock(center.offset(x, y, z), BeyondBlocks.ARCANE_STONE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            if (edge > 0.3) level.setBlock(center.offset(x, 1, z), BeyondBlocks.ARCANE_GRASS_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (random.nextInt(3) == 0) level.setBlock(center.above(2), BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }
}
