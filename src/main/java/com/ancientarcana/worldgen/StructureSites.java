package com.ancientarcana.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import java.util.function.Predicate;

/** Questions about the ground where a large structure could stand. */
final class StructureSites {
    /** Where a large building may go, seen from the middle of its chunk. Not farther than structures may reach from it. */
    static final int[][] MOVES = {{0, 0}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}};

    private StructureSites() {}

    /** Whether one of those structures may start within some chunks. Asks the placement of each, those of other mods included, without generating any. */
    static boolean isCrowded(Structure.GenerationContext context, ChunkPos here, int distance, Predicate<Structure> avoided) {
        for (StructureSet set : context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET)) {
            if (!(set.placement() instanceof RandomSpreadStructurePlacement placement)) continue;
            var others = set.structures().stream().map(s -> s.structure().value()).filter(avoided).toList();
            if (others.isEmpty()) continue;
            for (int dx = -distance; dx <= distance; dx += distance) for (int dz = -distance; dz <= distance; dz += distance) {
                ChunkPos there = placement.getPotentialStructureChunk(context.seed(), here.x + dx, here.z + dz);
                if (there.getChessboardDistance(here) > distance) continue;
                var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(there.getMiddleBlockX()), QuartPos.fromBlock(64), QuartPos.fromBlock(there.getMiddleBlockZ()), context.randomState().sampler());
                if (others.stream().anyMatch(s -> s.biomes().contains(biome))) return true;
            }
        }
        return false;
    }

    static int height(Structure.GenerationContext context, BlockPos at, Heightmap.Types type) {
        return context.chunkGenerator().getBaseHeight(at.getX(), at.getZ(), type, context.heightAccessor(), context.randomState());
    }
}
