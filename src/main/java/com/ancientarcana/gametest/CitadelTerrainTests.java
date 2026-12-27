package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.worldgen.CitadelData;
import com.ancientarcana.worldgen.CitadelLayout;
import com.ancientarcana.worldgen.CitadelPiece;
import com.ancientarcana.worldgen.CitadelStructure;
import com.mojang.logging.LogUtils;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.ancientarcana.gametest.AncientArcanaTests.check;

/** Where the Arcane Citadel is found, over several seeds, and one of them on real terrain. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CitadelTerrainTests {
    private static final String ARENA = "gametest/arena";
    private static final long[] SEEDS = {1, 42, -7304111, 987654321987L, 20261226, -1};
    /** Candidates on each side of the center. */
    private static final int AROUND = 5;

    private CitadelTerrainTests() {}

    @GameTest(template = ARENA, batch = "citadel_places", timeoutTicks = 4000)
    public static void citadelFindsPlaces(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel level = BeyondTests.beyond(server);
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(CitadelStructure.KEY);
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(AncientArcana.id("arcane_citadels"));
        check(set != null && set.placement() instanceof RandomSpreadStructurePlacement, "No structure set");
        var placement = (RandomSpreadStructurePlacement) set.placement();
        AtomicReference<String> wrong = new AtomicReference<>();
        List<String> lines = Collections.synchronizedList(new ArrayList<>());
        java.util.Arrays.stream(SEEDS).parallel().forEach(seed -> {
            RandomState random = RandomState.create(generator.generatorSettings().value(), server.registryAccess().lookupOrThrow(Registries.NOISE), seed);
            int found = 0, tried = 0;
            double nearest = Double.MAX_VALUE;
            Map<String, Integer> biomes = new TreeMap<>();
            int low = 999, high = 0;
            for (int i = -AROUND; i < AROUND; i++) for (int j = -AROUND; j < AROUND; j++) {
                ChunkPos chunk = placement.getPotentialStructureChunk(seed, i * placement.spacing(), j * placement.spacing());
                tried++;
                var start = structure.generate(server.registryAccess(), generator, generator.getBiomeSource(), random, level.getStructureManager(), seed, chunk, 0, level, structure.biomes()::contains);
                if (!start.isValid()) continue;
                found++;
                CitadelLayout layout = ((CitadelPiece) start.getPieces().get(0)).layout();
                nearest = Math.min(nearest, Math.sqrt(layout.origin().distSqr(BlockPos.ZERO.atY(layout.origin().getY()))));
                low = Math.min(low, layout.origin().getY());
                high = Math.max(high, layout.origin().getY());
                biomes.merge(generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(layout.origin().getX()), QuartPos.fromBlock(layout.origin().getY()), QuartPos.fromBlock(layout.origin().getZ()), random.sampler()).unwrapKey().orElseThrow().location().getPath(), 1, Integer::sum);
                BoundingBox box = start.getBoundingBox();
                for (int c : new int[]{SectionPos.blockToSectionCoord(box.minX()) - chunk.x, SectionPos.blockToSectionCoord(box.maxX()) - chunk.x, SectionPos.blockToSectionCoord(box.minZ()) - chunk.z, SectionPos.blockToSectionCoord(box.maxZ()) - chunk.z})
                    if (Math.abs(c) > 8) wrong.set("farther than structures may reach: " + c + " chunks");
            }
            lines.add("seed " + seed + ": " + found + " of " + tried + " candidates, nearest to the center " + Math.round(nearest) + ", pavement " + low + ".." + high + ", " + biomes);
            if (found < tried / 8) wrong.set("only " + found + " of " + tried + " places with the seed " + seed);
            if (nearest > 3200) wrong.set("the nearest one is at " + nearest + " with the seed " + seed);
        });
        lines.forEach(line -> LogUtils.getLogger().info("CITADEL {}", line));
        check(wrong.get() == null, "" + wrong.get());
        helper.succeed();
    }

    /** The one /locate finds in the Beyond of the test, generated by the game itself. */
    @GameTest(template = ARENA, batch = "citadel_real", timeoutTicks = 4000)
    public static void citadelStandsOnRealGround(GameTestHelper helper) {
        ServerLevel level = BeyondTests.beyond(helper.getLevel().getServer());
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        long before = System.nanoTime();
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(registry.getHolderOrThrow(CitadelStructure.KEY)), BlockPos.ZERO, 10, false);
        check(found != null, "Nothing to locate");
        double located = (System.nanoTime() - before) / 1e6;
        var start = level.structureManager().getStructureAt(found.getFirst(), registry.getOrThrow(CitadelStructure.KEY));
        ChunkPos at = new ChunkPos(found.getFirst());
        for (int dx = -10; dx <= 10 && !start.isValid(); dx++) for (int dz = -10; dz <= 10 && !start.isValid(); dz++) {
            var s = level.getChunk(at.x + dx, at.z + dz, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(registry.getOrThrow(CitadelStructure.KEY));
            if (s != null) start = s;
        }
        check(start.isValid(), "No start near " + found.getFirst());
        CitadelLayout layout = ((CitadelPiece) start.getPieces().get(0)).layout();
        AABB area = AABB.of(start.getBoundingBox());
        before = System.nanoTime();
        List<ChunkPos> chunks = TempleTests.hold(level, area.inflate(12), true);
        LogUtils.getLogger().info("CITADEL located in {} ms at {} {}, {} chunks in {} ms", Math.round(located), layout.origin(), layout.rotation(), chunks.size(), (System.nanoTime() - before) / 1000000);
        try {
            CitadelTests.inspect(level, layout, area, ", real ground at " + layout.origin().toShortString());
            // From outside: the island around the bridge
            BlockPos outside = layout.at(0, 0, 88);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, outside.getX(), outside.getZ());
            check(Math.abs(y - layout.origin().getY() - 1) <= 8, "The bridge ends " + (y - layout.origin().getY()) + " blocks from the ground");
            check(CitadelTests.walk(level, new BlockPos(outside.getX(), y, outside.getZ()), area.inflate(12)).contains(layout.entrance()), "The bridge cannot be reached from the island");
            int floating = 0, feet = 0;
            for (int x = -60; x <= 60; x += 4) for (int z = -74; z <= 70; z += 4) {
                BlockPos.MutableBlockPos p = layout.at(x, 0, z).mutable();
                if (level.getBlockState(p).isAir()) continue;
                feet++;
                int depth = 0;
                while (depth < 40 && !level.getBlockState(p).isAir()) {
                    p.move(Direction.DOWN);
                    depth++;
                }
                if (depth < 3) floating++;
            }
            LogUtils.getLogger().info("CITADEL ground: {} of {} columns with less than 3 blocks under the pavement", floating, feet);
        } catch (RuntimeException e) {
            TempleTests.hold(level, area.inflate(12), false);
            throw e;
        }
        helper.runAfterDelay(30, () -> {
            try {
                // Its throne is only asked to write it down on the tick after it is loaded.
                check(CitadelData.get(level).byThrone(layout.throne()) != null, "The citadel was not written down");
                CitadelTests.master(level, layout);
            } finally {
                TempleTests.hold(level, area.inflate(12), false);
            }
            helper.succeed();
        });
    }
}
