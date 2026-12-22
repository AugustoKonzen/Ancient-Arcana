package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural ruined tower. {@link #postProcess} runs once per chunk touched by the tower, so every decision is derived
 * from the stored seed and the block position, never from the random source handed in by the generator.
 */
public final class AncientMageTowerPiece extends StructurePiece {
    /** Outer wall ring; the interior spans -4..4. */
    private static final int WALL = 5;
    private static final int STAIR_RING = 4;
    /** Level of the top floor, relative to the ground floor. */
    public static final int TOP = 22;
    public static final int TOTAL_HEIGHT = TOP + 8;
    public static final ResourceLocation LOOT = AncientArcana.id("chests/ancient_mage_tower");

    /** One cell of the spiral staircase, relative to the tower base. */
    public record Step(int x, int y, int z, boolean missing) {}

    private final BlockPos base;
    private final long seed;

    public AncientMageTowerPiece(BlockPos base, long seed) {
        super(ModStructures.TOWER_PIECE.get(), 0, new BoundingBox(base.getX() - WALL - 1, base.getY() - 1, base.getZ() - WALL - 1,
                base.getX() + WALL + 1, base.getY() + TOTAL_HEIGHT, base.getZ() + WALL + 1));
        this.base = base;
        this.seed = seed;
    }

    public AncientMageTowerPiece(CompoundTag tag) {
        super(ModStructures.TOWER_PIECE.get(), tag);
        this.base = new BlockPos(tag.getInt("BX"), tag.getInt("BY"), tag.getInt("BZ"));
        this.seed = tag.getLong("TowerSeed");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("BX", base.getX());
        tag.putInt("BY", base.getY());
        tag.putInt("BZ", base.getZ());
        tag.putLong("TowerSeed", seed);
    }

    // ------------------------------------------------------------------ layout

    /** Deterministic value in [0, 1) for a position; salt separates independent decisions. */
    private float noise(int x, int y, int z, int salt) {
        long h = seed ^ (x * 341873128712L + z * 132897987541L + y * 42317861L + salt * 9176201L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) >>> 40) / (float) (1 << 24);
    }

    /**
     * Staircase cells from the ground to the top floor. It rises one block every two cells and a missing cell always has
     * at least two intact cells on each side, so a plain jump (one-block gap, at most one block up) is always enough.
     */
    public static List<Step> staircase(long seed) {
        List<int[]> ring = new ArrayList<>();
        int r = STAIR_RING;
        // Clockwise from just beside the doorway (which is in the middle of the +Z side).
        for (int x = -2; x > -r; x--) ring.add(new int[]{x, r});
        for (int z = r; z > -r; z--) ring.add(new int[]{-r, z});
        for (int x = -r; x < r; x++) ring.add(new int[]{x, -r});
        for (int z = -r; z < r; z++) ring.add(new int[]{r, z});
        for (int x = r; x > -2; x--) ring.add(new int[]{x, r});

        RandomSource random = RandomSource.create(seed);
        List<Step> steps = new ArrayList<>();
        int total = TOP * 2;
        int sinceGap = 0;
        for (int i = 0; i < total; i++) {
            int[] cell = ring.get(i % ring.size());
            boolean missing = i > 4 && i < total - 4 && sinceGap >= 2 && random.nextFloat() < 0.3f;
            sinceGap = missing ? 0 : sinceGap + 1;
            steps.add(new Step(cell[0], 1 + i / 2, cell[1], missing));
        }
        return steps;
    }

    private BlockState masonry(int x, int y, int z) {
        float n = noise(x, y, z, 1);
        if (n < 0.30f) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        if (n < 0.50f) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (n < 0.60f) return Blocks.COBBLESTONE.defaultBlockState();
        if (n < 0.66f) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    private static boolean isCorner(int x, int z) {
        return Math.abs(x) == WALL && Math.abs(z) == WALL;
    }

    // ------------------------------------------------------------------ generation

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        for (int x = -WALL; x <= WALL; x++) {
            for (int z = -WALL; z <= WALL; z++) {
                if (isCorner(x, z) || !box.isInside(new BlockPos(base.getX() + x, base.getY(), base.getZ() + z))) continue;
                foundation(level, box, x, z);
                put(level, box, x, 0, z, masonry(x, 0, z));
                for (int y = 1; y <= TOTAL_HEIGHT; y++) {
                    boolean wall = Math.abs(x) == WALL || Math.abs(z) == WALL;
                    if (wall) wall(level, box, x, y, z);
                    else put(level, box, x, y, z, Blocks.CAVE_AIR.defaultBlockState());
                }
            }
        }
        topFloor(level, box);
        stairs(level, box);
        decorate(level, box, random);
    }

    private void put(WorldGenLevel level, BoundingBox box, int x, int y, int z, BlockState state) {
        BlockPos pos = base.offset(x, y, z);
        if (box.isInside(pos)) level.setBlock(pos, state, 2);
    }

    /** Extends the base down to solid ground, through water, plants and slopes. */
    private void foundation(WorldGenLevel level, BoundingBox box, int x, int z) {
        BlockPos.MutableBlockPos pos = base.offset(x, -1, z).mutable();
        while (pos.getY() > level.getMinBuildHeight() + 1) {
            BlockState state = level.getBlockState(pos);
            if (!isReplaceableByStructures(state) && !state.canBeReplaced() && !state.is(net.minecraft.tags.BlockTags.LEAVES)) break;
            level.setBlock(pos, masonry(x, pos.getY(), z), 2);
            pos.move(Direction.DOWN);
        }
    }

    private void wall(WorldGenLevel level, BoundingBox box, int x, int y, int z) {
        boolean door = z == WALL && Math.abs(x) <= 1 && y <= 3;
        boolean window = (x == 0 || z == 0) && (y % 7 == 5 || y % 7 == 6) && y < TOP;
        // Decay grows with height and appears in patches of 2x2x2.
        float decay = 0.03f + 0.10f * y / TOP;
        boolean hole = y > 1 && y <= TOP && noise(x >> 1, y >> 1, z >> 1, 2) < decay;
        boolean above = y > TOP;
        // Above the top floor only a jagged parapet and some taller remains survive.
        boolean ruined = above && y - TOP > 1 + (int) (noise(x >> 1, 0, z >> 1, 3) * 6);
        boolean empty = door || window || hole || ruined || above && noise(x, y, z, 4) < 0.12f;
        put(level, box, x, y, z, empty ? Blocks.CAVE_AIR.defaultBlockState() : masonry(x, y, z));
    }

    private void topFloor(WorldGenLevel level, BoundingBox box) {
        List<Step> steps = staircase(seed);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean stairwell = false;
                // Leave headroom over the last steps (standing height plus a jump).
                for (Step s : steps.subList(steps.size() - 12, steps.size())) stairwell |= s.x() == x && s.z() == z;
                if (stairwell) continue;
                // Crumbled spots stay away from the arrival edge and from the chest in the center.
                boolean crumbled = Math.abs(x) <= 2 && Math.abs(z) <= 2 && (x != 0 || z != 0) && noise(x, TOP, z, 5) < 0.12f;
                if (!crumbled) put(level, box, x, TOP, z, noise(x, TOP, z, 6) < 0.25f ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : masonry(x, TOP, z));
            }
        }
    }

    private void stairs(WorldGenLevel level, BoundingBox box) {
        for (Step s : staircase(seed)) {
            if (!s.missing()) put(level, box, s.x(), s.y(), s.z(), masonry(s.x(), s.y(), s.z()));
        }
    }

    private void decorate(WorldGenLevel level, BoundingBox box, RandomSource random) {
        BlockPos chest = base.offset(0, TOP + 1, 0);
        createChest(level, box, random, chest, LOOT, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));

        // Remains of the mage's study on the ground floor
        put(level, box, 0, 1, -2, Blocks.LECTERN.defaultBlockState());
        put(level, box, 2, 1, -2, Blocks.BOOKSHELF.defaultBlockState());
        put(level, box, -2, 1, -2, Blocks.BOOKSHELF.defaultBlockState());
        put(level, box, -2, 2, -2, Blocks.CANDLE.defaultBlockState());
        put(level, box, 2, 1, 1, Blocks.COBWEB.defaultBlockState());
        // Soul lanterns light the climb, hanging from the top floor
        for (int[] c : new int[][]{{-1, 3}, {1, -3}}) {
            put(level, box, c[0], TOP, c[1], Blocks.STONE_BRICKS.defaultBlockState());
            put(level, box, c[0], TOP - 1, c[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // Vines outside, only where the supporting wall block exists
        for (int y = 2; y <= TOP; y++) {
            for (int i = -4; i <= 4; i++) {
                vine(level, box, i, y, -WALL - 1, Direction.SOUTH);
                vine(level, box, -WALL - 1, y, i, Direction.EAST);
                vine(level, box, WALL + 1, y, i, Direction.WEST);
            }
        }
    }

    private void vine(WorldGenLevel level, BoundingBox box, int x, int y, int z, Direction toWall) {
        if (noise(x, y >> 2, z, 7) > 0.18f) return;
        BlockPos pos = base.offset(x, y, z);
        BlockPos support = pos.relative(toWall);
        // The support may belong to a neighbouring chunk; reading it is safe inside the generation region.
        if (!box.isInside(pos) || !level.isEmptyBlock(pos) || !level.getBlockState(support).isFaceSturdy(level, support, toWall.getOpposite())) return;
        level.setBlock(pos, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(toWall), true), 2);
    }
}
