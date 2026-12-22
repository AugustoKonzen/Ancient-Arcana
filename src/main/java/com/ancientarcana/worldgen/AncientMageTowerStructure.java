package com.ancientarcana.worldgen;

import com.ancientarcana.registry.ModStructures;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public final class AncientMageTowerStructure extends Structure {
    public static final Codec<AncientMageTowerStructure> CODEC = simpleCodec(AncientMageTowerStructure::new);

    public AncientMageTowerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        // Average of the footprint, so slopes neither bury the door nor leave the tower hanging.
        int sum = 0;
        int[][] samples = {{0, 0}, {-4, -4}, {4, -4}, {-4, 4}, {4, 4}};
        for (int[] s : samples) {
            sum += context.chunkGenerator().getFirstOccupiedHeight(x + s[0], z + s[1], Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        }
        BlockPos base = new BlockPos(x, Math.round((float) sum / samples.length), z);
        if (base.getY() + AncientMageTowerPiece.TOTAL_HEIGHT >= context.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(base, pieces -> pieces.addPiece(new AncientMageTowerPiece(base, seed))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.ANCIENT_MAGE_TOWER.get();
    }
}
