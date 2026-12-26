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
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** Looks for ground that hides the whole crypt, with a level and dry spot for the mausoleum over it. */
public final class CryptStructure extends Structure {
    public static final Codec<CryptStructure> CODEC = simpleCodec(CryptStructure::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, AncientArcana.id("forgotten_crypt"));
    /** How far the ground may sink over the highest rooms, and how uneven it may be around the door. */
    private static final int COVER = 6, UNEVEN = 6;
    /** Chunks to the start of another structure; the sanctuary is as large as this one, and may move. */
    private static final int DISTANCE = 6, SANCTUARY_DISTANCE = 9;

    public CryptStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Rotation rotation = Rotation.getRandom(context.random());
        long seed = context.random().nextLong();
        for (int[] move : StructureSites.MOVES) {
            Optional<GenerationStub> found = at(context, context.chunkPos().getMiddleBlockX() + move[0], context.chunkPos().getMiddleBlockZ() + move[1], rotation, seed);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    private static Optional<GenerationStub> at(GenerationContext context, int x, int z, Rotation rotation, long seed) {
        CryptLayout flat = new CryptLayout(new BlockPos(x, 0, z), rotation, seed);
        // It may pass under a river that is shallow enough, but not under the sea.
        for (int lx = -48; lx <= 48; lx += 48) for (int lz = -44; lz <= 60; lz += 52) {
            BlockPos p = flat.at(lx, 0, lz);
            var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(p.getX()), QuartPos.fromBlock(64), QuartPos.fromBlock(p.getZ()), context.randomState().sampler());
            if (biome.is(BiomeTags.IS_OCEAN)) return Optional.empty();
        }
        // Around the mausoleum
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0;
        int[][] spots = {{0, 36}, {-9, 27}, {9, 27}, {-9, 47}, {9, 47}, {0, 52}};
        for (int[] spot : spots) {
            BlockPos p = flat.at(spot[0], 0, spot[1]);
            int ground = StructureSites.height(context, p, Heightmap.Types.OCEAN_FLOOR_WG);
            if (StructureSites.height(context, p, Heightmap.Types.WORLD_SURFACE_WG) != ground) return Optional.empty();
            min = Math.min(min, ground);
            max = Math.max(max, ground);
            sum += ground;
        }
        int floor = Math.round((float) sum / spots.length) - 1;
        if (max - min > UNEVEN || floor + CryptLayout.DEEPEST < context.heightAccessor().getMinBuildHeight() + 6 || floor + CryptPiece.TOP >= context.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        for (int lx = -48; lx <= 48; lx += 24) for (int lz = -44; lz <= 20; lz += 16) {
            if (StructureSites.height(context, flat.at(lx, 0, lz), Heightmap.Types.OCEAN_FLOOR_WG) - 1 < floor - COVER) return Optional.empty();
        }
        ChunkPos here = new ChunkPos(new BlockPos(x, 0, z));
        if (StructureSites.isCrowded(context, here, DISTANCE, s -> s.step() == GenerationStep.Decoration.SURFACE_STRUCTURES)
                || StructureSites.isCrowded(context, here, SANCTUARY_DISTANCE, s -> s instanceof SanctuaryStructure)) return Optional.empty();
        CryptLayout layout = new CryptLayout(new BlockPos(x, floor, z), flat.rotation(), flat.seed());
        return Optional.of(new GenerationStub(layout.at(0, 0, 47), pieces -> CryptPiece.all(layout).forEach(pieces::addPiece)));
    }

    @Override public StructureType<?> type() { return ModStructures.FORGOTTEN_CRYPT.get(); }
}
