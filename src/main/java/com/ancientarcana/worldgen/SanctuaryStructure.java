package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.registry.ModStructures;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import java.util.Arrays;
import java.util.Optional;

/** Looks for dry and fairly level ground, away from the places other structures of the surface may take. */
public final class SanctuaryStructure extends Structure {
    public static final Codec<SanctuaryStructure> CODEC = simpleCodec(SanctuaryStructure::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, AncientArcana.id("ruined_sanctuary"));
    /** Over the floor the hill is cut away; under it the foundations reach this far. */
    private static final int MAX_CUT = 9, MAX_DEPTH = 15, MAX_PONDS = 4;
    /** Not farther than structures may reach from their chunk. */
    private static final int[][] MOVES = {{0, 0}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}};
    /** Chunks between the middle of this building and the start of another. */
    private static final int DISTANCE = 5;

    public SanctuaryStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Rotation rotation = Rotation.getRandom(context.random());
        long seed = context.random().nextLong();
        // So large a building seldom fits; it may move a little to find level ground.
        for (int[] move : MOVES) {
            Optional<GenerationStub> found = at(context, context.chunkPos().getMiddleBlockX() + move[0], context.chunkPos().getMiddleBlockZ() + move[1], rotation, seed);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    private static Optional<GenerationStub> at(GenerationContext context, int x, int z, Rotation rotation, long seed) {
        SanctuaryLayout flat = new SanctuaryLayout(new BlockPos(x, 0, z), rotation, seed);
        int[] heights = new int[25];
        // Rivers and oceans are no place for it, and asking for the biome is cheap.
        for (int lx = -44; lx <= 44; lx += 44) for (int lz = -50; lz <= 54; lz += 52) {
            BlockPos p = flat.at(lx, 0, lz);
            var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(p.getX()), QuartPos.fromBlock(64), QuartPos.fromBlock(p.getZ()), context.randomState().sampler());
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) return Optional.empty();
        }
        int i = 0, ponds = 0, min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int lx = -44; lx <= 44; lx += 22) for (int lz = -50; lz <= 54; lz += 26) {
            BlockPos p = flat.at(lx, 0, lz);
            int ground = height(context, p, Heightmap.Types.OCEAN_FLOOR_WG);
            min = Math.min(min, ground);
            max = Math.max(max, ground);
            if (max - min > MAX_CUT + MAX_DEPTH + 1) return Optional.empty();
            if (height(context, p, Heightmap.Types.WORLD_SURFACE_WG) != ground && ++ponds > MAX_PONDS) return Optional.empty();
            heights[i++] = ground;
        }
        Arrays.sort(heights);
        // The door must open to the ground outside.
        int floor = heights[12] - 1, door = height(context, flat.at(0, 0, 56), Heightmap.Types.OCEAN_FLOOR_WG) - 1;
        if (heights[24] - 1 - floor > MAX_CUT || floor - heights[0] > MAX_DEPTH || Math.abs(door - floor) > 4 || floor + SanctuaryPiece.TOP >= context.heightAccessor().getMaxBuildHeight() || isCrowded(context, new ChunkPos(new BlockPos(x, 0, z)))) return Optional.empty();
        SanctuaryLayout layout = new SanctuaryLayout(new BlockPos(x, floor, z), rotation, seed);
        return Optional.of(new GenerationStub(layout.origin(), pieces -> SanctuaryPiece.all(layout).forEach(pieces::addPiece)));
    }

    /** Asks the placement of every other structure, those of other mods included, without generating any. */
    private static boolean isCrowded(GenerationContext context, ChunkPos here) {
        for (StructureSet set : context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET)) {
            if (!(set.placement() instanceof RandomSpreadStructurePlacement placement)) continue;
            var others = set.structures().stream().map(s -> s.structure().value()).filter(s -> !(s instanceof SanctuaryStructure) && s.step() == GenerationStep.Decoration.SURFACE_STRUCTURES).toList();
            if (others.isEmpty()) continue;
            for (int dx = -DISTANCE; dx <= DISTANCE; dx += DISTANCE) for (int dz = -DISTANCE; dz <= DISTANCE; dz += DISTANCE) {
                ChunkPos there = placement.getPotentialStructureChunk(context.seed(), here.x + dx, here.z + dz);
                if (there.getChessboardDistance(here) > DISTANCE) continue;
                var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(there.getMiddleBlockX()), QuartPos.fromBlock(64), QuartPos.fromBlock(there.getMiddleBlockZ()), context.randomState().sampler());
                if (others.stream().anyMatch(s -> s.biomes().contains(biome))) return true;
            }
        }
        return false;
    }

    private static int height(GenerationContext context, BlockPos at, Heightmap.Types type) {
        return context.chunkGenerator().getBaseHeight(at.getX(), at.getZ(), type, context.heightAccessor(), context.randomState());
    }

    @Override public StructureType<?> type() { return ModStructures.RUINED_SANCTUARY.get(); }
}
