package com.ancientarcana.worldgen;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.registry.ModStructures;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** Chooses a dry and fairly level entrance, and a depth at which no part of the temple shows above the ground. */
public final class ElementalTempleStructure extends Structure {
    public static final Codec<ElementalTempleStructure> CODEC = simpleCodec(ElementalTempleStructure::new);
    /** From the floor of the hall to the lowest ground above the temple; the air wing is the tallest part. */
    private static final int COVER = 24;
    private static final int MAX_FLIGHTS = 32;

    public ElementalTempleStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0;
        int[][] corners = {{0, 0}, {-5, -5}, {5, -5}, {-5, 5}, {5, 5}};
        for (int[] c : corners) {
            int ground = height(context, x + c[0], z + c[1], Heightmap.Types.OCEAN_FLOOR_WG);
            min = Math.min(min, ground);
            max = Math.max(max, ground);
            sum += ground;
        }
        if (max - min > 6 || height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG) != height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty();
        int surface = Math.round((float) sum / corners.length);

        for (TempleLayout.Wing wing : TempleLayout.WINGS) {
            for (int[] at : new int[][]{{0, 12}, {0, 42}, {0, TempleLayout.ROOM_C_END}, {-12, 30}, {wing.affinity() == Affinity.AIR ? 12 : 24, 12}, {wing.affinity() == Affinity.AIR ? 12 : 24, 42}}) {
                BlockPos p = wing.at(at[0], 0, at[1]);
                min = Math.min(min, height(context, x + p.getX(), z - TempleLayout.SHAFT + p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG));
            }
        }
        int flights = -Math.floorDiv(min - COVER - surface, TempleLayout.FLIGHT);
        int floor = surface - flights * TempleLayout.FLIGHT;
        if (flights > MAX_FLIGHTS || floor + TempleLayout.ARENA_FLOOR < context.heightAccessor().getMinBuildHeight() + 6) return Optional.empty();

        TempleLayout layout = new TempleLayout(new BlockPos(x, floor, z - TempleLayout.SHAFT), flights, context.random().nextLong());
        return Optional.of(new GenerationStub(new BlockPos(x, surface, z), pieces -> ElementalTemplePiece.all(layout).forEach(pieces::addPiece)));
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, type, context.heightAccessor(), context.randomState());
    }

    @Override public StructureType<?> type() { return ModStructures.ELEMENTAL_TEMPLE.get(); }
}
