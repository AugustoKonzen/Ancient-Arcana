package com.ancientarcana.beyond.worldgen;

import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModTags;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** Crystals on any face of the ground: a few clusters, or a spire of rock covered by them. */
public final class CrystalFeature extends Feature<CrystalFeature.Config> {
    public record Config(boolean large) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = Codec.BOOL.fieldOf("large").xmap(Config::new, Config::large).codec();
    }

    public CrystalFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        return context.config().large ? spire(level, context.origin(), random) : clusters(level, context.origin(), random, 1 + random.nextInt(4), 3);
    }

    private static boolean clusters(WorldGenLevel level, BlockPos center, RandomSource random, int wanted, int reach) {
        int placed = 0;
        for (int i = 0; i < 40 && placed < wanted; i++) {
            BlockPos pos = center.offset(random.nextInt(reach * 2 + 1) - reach, random.nextInt(reach * 2 + 1) - reach, random.nextInt(reach * 2 + 1) - reach);
            if (!level.isEmptyBlock(pos)) continue;
            Direction side = Direction.getRandom(random);
            BlockState behind = level.getBlockState(pos.relative(side.getOpposite()));
            if (!behind.is(ModTags.BEYOND_TERRAIN) && !behind.is(BeyondBlocks.ARCANE_CRYSTAL_BLOCK.get())) continue;
            level.setBlock(pos, BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, side), Block.UPDATE_CLIENTS);
            placed++;
        }
        return placed > 0;
    }

    private static boolean spire(WorldGenLevel level, BlockPos origin, RandomSource random) {
        if (!level.getBlockState(origin.below()).is(ModTags.BEYOND_TERRAIN)) return false;
        int height = 5 + random.nextInt(8), leanX = random.nextInt(3) - 1, leanZ = random.nextInt(3) - 1;
        BlockState rock = level.getBlockState(origin.below(4)).is(BeyondBlocks.VOIDSTONE.get()) ? BeyondBlocks.VOIDSTONE.get().defaultBlockState() : BeyondBlocks.ARCANE_STONE.get().defaultBlockState();
        for (int y = -3; y < height; y++) {
            double radius = 2.4 * (1 - (double) Math.max(0, y) / height) + 0.35;
            BlockPos core = origin.offset(leanX * y / 4, y, leanZ * y / 4);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                if (Math.hypot(x, z) > radius + random.nextDouble() * 0.3) continue;
                BlockPos pos = core.offset(x, 0, z);
                if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, rock, Block.UPDATE_CLIENTS);
            }
            // Just the heart of the spire is solid crystal.
            if (y >= height - 2) level.setBlock(core, BeyondBlocks.ARCANE_CRYSTAL_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos tip = origin.offset(leanX * (height - 1) / 4, height, leanZ * (height - 1) / 4);
        if (level.isEmptyBlock(tip)) level.setBlock(tip, BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        clusters(level, origin.above(height / 2), random, 4 + random.nextInt(4), 4);
        return true;
    }
}
