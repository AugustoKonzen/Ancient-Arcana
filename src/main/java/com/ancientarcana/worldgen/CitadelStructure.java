package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.registry.ModStructures;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** Looks for a continent of the Arcane Beyond large and even enough to carry the citadel, from which its bridge can be reached on foot. */
public final class CitadelStructure extends Structure {
    public static final Codec<CitadelStructure> CODEC = simpleCodec(CitadelStructure::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, AncientArcana.id("arcane_citadel"));

    /** Lowest pavement, how far the ground may be over and under it, and how even it must be before the bridge. */
    private static final int LOWEST = 70, OVER = 22, UNDER = 36, UNEVEN = 5;
    /** Corners of the building that may stand over the edge of the island, out of those measured. */
    private static final int LOOSE = 5;
    /** As far as structures may reach from their chunk with a building of this size. */
    private static final int[][] MOVES = {{0, 0}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}, {40, 40}, {-40, 40}, {40, -40}, {-40, -40}};

    public CitadelStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Rotation first = Rotation.getRandom(context.random());
        long seed = context.random().nextLong();
        for (int[] move : MOVES) {
            int x = context.chunkPos().getMiddleBlockX() + move[0], z = context.chunkPos().getMiddleBlockZ() + move[1];
            // Most places are not even land in the middle and at both ends.
            if (StructureSites.height(context, new BlockPos(x, 0, z), Heightmap.Types.OCEAN_FLOOR_WG) < LOWEST) continue;
            for (int i = 0; i < 4; i++) {
                Optional<GenerationStub> found = at(context, x, z, first.getRotated(Rotation.values()[i]), seed);
                if (found.isPresent()) return found;
            }
        }
        return Optional.empty();
    }

    private static Optional<GenerationStub> at(GenerationContext context, int x, int z, Rotation rotation, long seed) {
        CitadelLayout flat = new CitadelLayout(new BlockPos(x, 0, z), rotation, seed);
        int floor = ground(context, flat, 0, CitadelLayout.SOUTH + 1);
        if (floor < LOWEST || floor + CitadelLayout.TOP >= context.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        // Whoever comes must find the bridge on solid ground, and dry.
        for (int[] spot : new int[][]{{-9, 79}, {9, 79}, {0, 88}, {-6, 84}, {6, 84}}) if (Math.abs(ground(context, flat, spot[0], spot[1]) - floor) > UNEVEN) return Optional.empty();
        BlockPos gate = flat.at(0, 0, CitadelLayout.SOUTH + 1);
        if (StructureSites.height(context, gate, Heightmap.Types.WORLD_SURFACE_WG) - 1 != floor) return Optional.empty();
        int loose = 0;
        for (int lx = -60; lx <= 60; lx += 20) for (int lz = -74; lz <= 70; lz += 18) {
            int height = ground(context, flat, lx, lz);
            if (height > floor + OVER) return Optional.empty();
            if (height < floor - UNDER && ++loose > LOOSE) return Optional.empty();
        }
        CitadelLayout layout = new CitadelLayout(new BlockPos(x, floor, z), rotation, seed);
        return Optional.of(new GenerationStub(layout.entrance(), pieces -> pieces.addPiece(new CitadelPiece(layout))));
    }

    private static int ground(GenerationContext context, CitadelLayout flat, int x, int z) { return StructureSites.height(context, flat.at(x, 0, z), Heightmap.Types.OCEAN_FLOOR_WG) - 1; }

    @Override public StructureType<?> type() { return ModStructures.ARCANE_CITADEL.get(); }
}
