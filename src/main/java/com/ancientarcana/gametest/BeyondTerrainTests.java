package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.registry.BeyondBlocks;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.*;

import static com.ancientarcana.gametest.AncientArcanaTests.check;

/** Measures the terrain of The Arcane Beyond over several seeds, and what is really generated in it. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BeyondTerrainTests {
    private static final String ARENA = "gametest/arena";
    private static final long[] SEEDS = {1, 42, -7304111, 987654321987L, 20261226, -1};
    /** Columns measured: a square of this many, this far apart. */
    private static final int SIDE = 128, STEP = 12;

    private BeyondTerrainTests() {}

    private static NoiseBasedChunkGenerator generator(MinecraftServer server) { return (NoiseBasedChunkGenerator) BeyondTests.beyond(server).getChunkSource().getGenerator(); }

    @GameTest(template = ARENA, batch = "beyond_shape", timeoutTicks = 4000)
    public static void terrainShape(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel level = BeyondTests.beyond(server);
        NoiseBasedChunkGenerator generator = generator(server);
        LevelHeightAccessor heights = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
        double[] shares = new double[4];
        for (long seed : SEEDS) {
            RandomState random = RandomState.create(generator.generatorSettings().value(), server.registryAccess().lookupOrThrow(Registries.NOISE), seed);
            int[][] top = new int[SIDE][SIDE], bottom = new int[SIDE][SIDE];
            double[] region = new double[4];
            int[] caves = {0};
            java.util.stream.IntStream.range(0, SIDE).parallel().forEach(i -> {
                for (int j = 0; j < SIDE; j++) {
                    int x = (i - SIDE / 2) * STEP, z = (j - SIDE / 2) * STEP;
                    NoiseColumn column = generator.getBaseColumn(x, z, heights, random);
                    int high = Integer.MIN_VALUE, low = 0;
                    boolean hollow = false, gap = false;
                    for (int y = heights.getMaxBuildHeight() - 1; y >= heights.getMinBuildHeight(); y--) {
                        boolean solid = !column.getBlock(y).isAir();
                        if (solid && high == Integer.MIN_VALUE) high = y;
                        if (solid) {
                            hollow |= gap;
                            low = y;
                        } else if (high != Integer.MIN_VALUE) gap = true;
                    }
                    top[i][j] = high;
                    bottom[i][j] = low;
                    double value = random.router().temperature().compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z));
                    synchronized (region) {
                        if (high != Integer.MIN_VALUE) region[value < -0.5 ? 0 : value < 0 ? 1 : value < 0.5 ? 2 : 3]++;
                        if (hollow) caves[0]++;
                    }
                }
            });
            // Masses of land, joined by their neighbours.
            boolean[][] seen = new boolean[SIDE][SIDE];
            int land = 0, peak = Integer.MIN_VALUE, lowest = Integer.MAX_VALUE, floor = Integer.MAX_VALUE, continents = 0, islets = 0;
            List<Integer> tops = new ArrayList<>(), thick = new ArrayList<>(), widths = new ArrayList<>();
            boolean[][] near = new boolean[3][3]; // squares of 512 blocks with a continent
            for (int i = 0; i < SIDE; i++) for (int j = 0; j < SIDE; j++) {
                if (top[i][j] == Integer.MIN_VALUE) continue;
                land++;
                peak = Math.max(peak, top[i][j]);
                lowest = Math.min(lowest, top[i][j]);
                floor = Math.min(floor, bottom[i][j]);
                tops.add(top[i][j]);
                thick.add(top[i][j] - bottom[i][j]);
                if (seen[i][j]) continue;
                Deque<int[]> open = new ArrayDeque<>(List.of(new int[]{i, j}));
                seen[i][j] = true;
                List<int[]> cells = new ArrayList<>();
                while (!open.isEmpty()) {
                    int[] c = open.pop();
                    cells.add(c);
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int a = c[0] + d[0], b = c[1] + d[1];
                        if (a < 0 || b < 0 || a >= SIDE || b >= SIDE || seen[a][b] || top[a][b] == Integer.MIN_VALUE) continue;
                        seen[a][b] = true;
                        open.push(new int[]{a, b});
                    }
                }
                double width = 2 * Math.sqrt(cells.size() * STEP * STEP / Math.PI);
                if (width < 130) islets++;
                else {
                    continents++;
                    widths.add((int) width);
                    for (int[] c : cells) near[c[0] * 3 / SIDE][c[1] * 3 / SIDE] = true;
                }
            }
            Collections.sort(tops);
            Collections.sort(thick);
            Collections.sort(widths);
            double total = region[0] + region[1] + region[2] + region[3];
            for (int k = 0; k < 4; k++) shares[k] += region[k] / total / SEEDS.length;
            double landShare = (double) land / SIDE / SIDE, caveShare = (double) caves[0] / land;
            LogUtils.getLogger().info("BEYOND seed {}: land {}%, continents {} widths {}, islets {}, tops p5/p50/p95 {}/{}/{} peak {}, thickness p25/p50/p95 {}/{}/{}, lowest ground {}, columns with hollows {}%, biomes {}",
                    seed, Math.round(landShare * 100), continents, widths, islets, tops.get(land / 20), tops.get(land / 2), tops.get(land * 19 / 20), peak,
                    thick.get(land / 4), thick.get(land / 2), thick.get(land * 19 / 20), floor, Math.round(caveShare * 100), Arrays.toString(Arrays.stream(region).mapToLong(r -> Math.round(r * 100 / total)).toArray()));
            check(landShare > 0.2 && landShare < 0.75, "land covers " + landShare + " with the seed " + seed);
            check(peak <= 261, "a peak reaches " + peak);
            check(floor > -40, "the ground goes down to " + floor);
            for (boolean[] row : near) for (boolean square : row) check(square, "a square of 512 blocks has no continent with the seed " + seed);
            check(caveShare > 0.05, "there are hardly any caves with the seed " + seed);
        }
        LogUtils.getLogger().info("BEYOND biome shares {}", Arrays.toString(shares));
        double[] wanted = {0.35, 0.25, 0.25, 0.15};
        for (int k = 0; k < 4; k++) check(Math.abs(shares[k] - wanted[k]) < 0.08, "share of the biome " + k + " is " + shares[k]);
        helper.succeed();
    }

    /** Whole chunks, with ores, plants and trees. */
    @GameTest(template = ARENA, batch = "beyond_chunks", timeoutTicks = 4000)
    public static void terrainChunks(GameTestHelper helper) {
        ServerLevel level = BeyondTests.beyond(helper.getLevel().getServer());
        Map<Block, Integer> counts = new HashMap<>();
        Map<String, Integer> biomes = new TreeMap<>(), arcaniumBy = new TreeMap<>();
        int withLand = 0, chunks = 0;
        long start = System.nanoTime();
        for (int patch = 0; patch < 6; patch++) for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) {
            ChunkAccess chunk = level.getChunk(200 + patch * 37 + x, -300 + patch * 61 + z, ChunkStatus.FULL, true);
            chunks++;
            boolean land = false;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int s = 0; s < chunk.getSectionsCount(); s++) {
                var section = chunk.getSection(s);
                if (section.hasOnlyAir()) continue;
                int base = chunk.getSectionYFromSectionIndex(s) * 16;
                for (int i = 0; i < 4096; i++) {
                    BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                    if (state.isAir()) continue;
                    land = true;
                    counts.merge(state.getBlock(), 1, Integer::sum);
                    int y = base + (i >> 8);
                    pos.set(chunk.getPos().getMinBlockX() + (i & 15), y, chunk.getPos().getMinBlockZ() + (i >> 4 & 15));
                    if (state.is(BeyondBlocks.ARCANIUM_ORE.get())) {
                        check(y >= 30 && y <= 210, "arcanium at " + y);
                        arcaniumBy.merge(name(level, pos), 1, Integer::sum);
                    }
                    if (state.is(BeyondBlocks.AETHERIUM_ORE.get())) check(y >= 12 && y <= 153, "aetherium at " + y);
                }
            }
            if (!land) continue;
            withLand++;
            biomes.merge(name(level, pos), 1, Integer::sum);
        }
        double ms = (System.nanoTime() - start) / 1e6 / chunks;
        Map<String, Integer> sorted = new TreeMap<>();
        counts.forEach((block, n) -> sorted.put(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).getPath(), n));
        LogUtils.getLogger().info("BEYOND chunks {} with land {}, {} ms each, biomes {}, arcanium by biome {}, blocks {}", chunks, withLand, Math.round(ms * 10) / 10.0, biomes, arcaniumBy, sorted);
        int arcanium = counts.getOrDefault(BeyondBlocks.ARCANIUM_ORE.get(), 0), aetherium = counts.getOrDefault(BeyondBlocks.AETHERIUM_ORE.get(), 0);
        check(arcanium > withLand && aetherium > 0 && aetherium * 4 < arcanium, "arcanium " + arcanium + ", aetherium " + aetherium + " in " + withLand + " chunks");
        for (Block block : List.of(BeyondBlocks.ARCANE_GRASS_BLOCK.get(), BeyondBlocks.ASTRAL_LOG.get(), BeyondBlocks.ASTRAL_LEAVES.get(), BeyondBlocks.VOIDSTONE.get(), BeyondBlocks.STARBLOOM.get(), BeyondBlocks.TWILIGHT_FERN.get(),
                BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get(), net.minecraft.world.level.block.Blocks.WATER)) check(counts.containsKey(block), "no " + block + " was generated");
        for (Block block : counts.keySet()) check(!block.getDescriptionId().matches("block\\.minecraft\\.(stone|bedrock|deepslate|lava|grass_block|dirt)"), "found " + block);
        helper.succeed();
    }

    private static String name(ServerLevel level, BlockPos pos) { return level.getBiome(pos).unwrapKey().map(k -> k.location().getPath()).orElse("?"); }
}
