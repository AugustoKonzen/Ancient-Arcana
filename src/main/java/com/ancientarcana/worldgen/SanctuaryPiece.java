package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.SanctuaryBlockEntity;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.common.world.PieceBeardifierModifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static com.ancientarcana.worldgen.SanctuaryLayout.*;

/**
 * One part of the Ruined Sanctuary. As in the temple, {@link #postProcess} runs once per chunk, so blocks only depend on the
 * stored layout and on their position. Everything is described in the local coordinates of {@link SanctuaryLayout}.
 */
public final class SanctuaryPiece extends StructurePiece implements PieceBeardifierModifier {
    /** In the order in which they are built: the nave comes last and opens its doors in the walls of the others. */
    public enum Part {
        MERCY(-45, -1, -3, -13, 13, 37), PURITY(13, -1, 12, 45, 20, 47), CATACOMBS(13, CRYPT - 1, 12, 45, -2, 47),
        RESOLVE(14, -1, -52, 45, 22, 10), BELL_TOWER(-41, -1, -24, -21, TOP, -4), ARENA(-22, -1, -50, 22, 27, -2),
        NAVE(-13, -1, -1, 13, 30, 61), FRONT_TOWER(-21, -1, 39, -13, 30, 47);

        private final int[] box;
        Part(int... box) { this.box = box; }
    }

    /** Highest block above the floor. */
    static final int TOP = 58;
    private static final int CRYPT = -9, GALLERY = 12;
    private static final int NAVE = 12, NAVE_END = 46;
    private static final int[][] TREES = {{-36, 8}, {-22, 9}, {-36, 26}, {-22, 25}};
    /** How far trees reach out of their chunk; no more than a chunk may be written outside of the one being generated. */
    private static final int OVERHANG = 7;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final SanctuaryLayout layout;
    private final Part part;

    // Only valid during postProcess.
    private WorldGenLevel level;
    private BoundingBox box;
    private RandomSource random;
    /** The chunk being generated, in local coordinates. */
    private int minX, maxX, minZ, maxZ;

    private SanctuaryPiece(SanctuaryLayout layout, Part part) {
        super(ModStructures.SANCTUARY_PIECE.get(), 0, BoundingBox.fromCorners(layout.at(part.box[0], part.box[1], part.box[2]), layout.at(part.box[3], part.box[4], part.box[5])));
        this.layout = layout;
        this.part = part;
    }

    public SanctuaryPiece(CompoundTag tag) {
        super(ModStructures.SANCTUARY_PIECE.get(), tag);
        layout = SanctuaryLayout.load(tag.getCompound("Layout"));
        part = Part.valueOf(tag.getString("Part"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.put("Layout", layout.save());
        tag.putString("Part", part.name());
    }

    public static List<SanctuaryPiece> all(SanctuaryLayout layout) { return Arrays.stream(Part.values()).map(p -> new SanctuaryPiece(layout, p)).toList(); }

    public SanctuaryLayout layout() { return layout; }
    public Part part() { return part; }

    /** Creatures appear indoors and in the garden, but neither on the roofs nor where the boss waits. */
    boolean isInhabited(LevelReader level, BlockPos pos) {
        if (part == Part.ARENA) return false;
        BlockPos p = layout.local(pos);
        boolean garden = part == Part.MERCY && p.getY() <= 2;
        return p.getZ() < NAVE_END + 1 && (garden || !level.canSeeSky(pos));
    }

    // ------------------------------------------------------------------ terrain

    /** The ground is levelled under the walls and cleared above them. */
    @Override
    public BoundingBox getBeardifierBox() {
        BoundingBox b = getBoundingBox();
        return new BoundingBox(b.minX(), layout.origin().getY() + 1, b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    @Override public TerrainAdjustment getTerrainAdjustment() { return part == Part.CATACOMBS ? TerrainAdjustment.NONE : TerrainAdjustment.BEARD_BOX; }
    @Override public int getGroundLevelDelta() { return 0; }

    /** Masonry from the floor down to firm ground. */
    private void foundations(int x0, int z0, int x1, int z1) {
        for (int x = Math.max(x0, minX); x <= Math.min(x1, maxX); x++) for (int z = Math.max(z0, minZ); z <= Math.min(z1, maxZ); z++) foundation(x, -1, z);
    }

    private void foundation(int x, int y, int z) {
        BlockPos.MutableBlockPos pos = layout.at(x, y, z).mutable();
        if (!box.isInside(pos)) return;
        for (int i = 0; i < 20 && pos.getY() > level.getMinBuildHeight() + 1; i++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            if (!isReplaceableByStructures(state) && !state.canBeReplaced() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) return;
            level.setBlock(pos, masonry(x, y - i, z), 2);
        }
    }

    // ------------------------------------------------------------------ primitives

    private interface Painter {
        /** Null leaves the block alone. */
        BlockState at(int x, int y, int z);
    }

    private void set(int x, int y, int z, BlockState state) {
        BlockPos pos = layout.at(x, y, z);
        if (!box.isInside(pos)) return;
        level.setBlock(pos, state.rotate(layout.rotation()), 2);
        // Bars and fences join their neighbors when the chunk is loaded.
        if (state.getBlock() instanceof CrossCollisionBlock && level.getChunk(pos) instanceof net.minecraft.world.level.chunk.ProtoChunk chunk) chunk.markPosForPostprocessing(pos);
    }

    private void set(int x, int y, int z, Block block) { set(x, y, z, block.defaultBlockState()); }

    /** Fills a cuboid, visiting only the chunk being generated. */
    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Painter painter) {
        for (int x = Math.max(x0, minX); x <= Math.min(x1, maxX); x++) for (int z = Math.max(z0, minZ); z <= Math.min(z1, maxZ); z++) for (int y = y0; y <= y1; y++) {
            BlockState state = painter.at(x, y, z);
            if (state != null) set(x, y, z, state);
        }
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) { fill(x0, y0, z0, x1, y1, z1, (x, y, z) -> state); }
    private void clear(int x0, int y0, int z0, int x1, int y1, int z1) { fill(x0, y0, z0, x1, y1, z1, AIR); }

    private float noise(int x, int y, int z, int salt) { return layout.noise(x, y, z, salt); }
    /** The same value for whole groups of blocks, for holes and stains. */
    private float patch(int x, int y, int z, int salt) { return layout.noise(Math.floorDiv(x, 3), Math.floorDiv(y, 3), Math.floorDiv(z, 3), salt); }

    private static BlockState bricks() { return ModBlocks.SANCTIFIED_BRICKS.get().defaultBlockState(); }
    private static BlockState stone() { return ModBlocks.SANCTIFIED_STONE.get().defaultBlockState(); }
    private static BlockState rune() { return ModBlocks.RADIANT_RUNE.get().defaultBlockState(); }
    private static BlockState brazier() { return ModBlocks.SACRED_BRAZIER.get().defaultBlockState(); }
    private static BlockState pillar() { return Blocks.QUARTZ_PILLAR.defaultBlockState(); }
    private static BlockState stairs(Block block, Direction up) { return block.defaultBlockState().setValue(StairBlock.FACING, up); }

    /** Worn walls; moss climbs from the ground. */
    private BlockState masonry(int x, int y, int z) {
        float n = noise(x, y, z, 1);
        if (y < 5 && patch(x, y, z, 2) < 0.3f && n < 0.5f) return (n < 0.35f ? Blocks.MOSSY_STONE_BRICKS : Blocks.MOSS_BLOCK).defaultBlockState();
        if (n < 0.6f) return bricks();
        if (n < 0.78f) return ModBlocks.CRACKED_SANCTIFIED_BRICKS.get().defaultBlockState();
        return n < 0.88f ? stone() : (n < 0.95f ? Blocks.CALCITE : Blocks.STONE_BRICKS).defaultBlockState();
    }

    private BlockState floor(int x, int y, int z) {
        float n = noise(x, y, z, 3);
        if (n < 0.08f) return Blocks.MOSS_BLOCK.defaultBlockState();
        if (n < 0.18f) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return (x + z & 1) == 0 ? stone() : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    }

    private BlockState glass(int x, int y, int z) {
        float n = noise(x, y, z, 4);
        return (n < 0.3f ? Blocks.YELLOW_STAINED_GLASS : n < 0.55f ? Blocks.WHITE_STAINED_GLASS : n < 0.75f ? Blocks.LIGHT_BLUE_STAINED_GLASS : n < 0.9f ? Blocks.ORANGE_STAINED_GLASS : Blocks.RED_STAINED_GLASS).defaultBlockState();
    }

    /** What is left of a stained window. */
    private BlockState brokenGlass(int x, int y, int z) { return noise(x, y, z, 5) < 0.35f ? AIR : glass(x, y, z); }

    /** A closed room: walls on the border, floor and a roof with a few holes if it is ruined. */
    private void room(int x0, int z0, int x1, int z1, int ceiling, float ruin) {
        fill(x0, 0, z0, x1, ceiling, z1, (x, y, z) -> {
            boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
            if (wall) return masonry(x, y, z);
            if (y == 0) return floor(x, y, z);
            return y == ceiling && patch(x, y, z, 6) >= ruin ? masonry(x, y, z) : AIR;
        });
    }

    private void column(int x, int z, int height) {
        int top = noise(x, 0, z, 7) < 0.2f ? 2 + (int) (noise(x, 1, z, 7) * 4) : height;
        for (int y = 1; y <= top; y++) set(x, y, z, y == 1 || y == height ? stone() : pillar());
    }

    private void light(int x, int y, int z) {
        set(x, y, z, stone());
        set(x, y + 1, z, brazier());
    }

    private void candles(int x, int y, int z) {
        set(x, y, z, Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + (int) (noise(x, y, z, 8) * 4)).setValue(CandleBlock.LIT, true));
    }

    private void chest(int x, int y, int z, Direction facing, String loot) {
        createChest(level, box, random, layout.at(x, y, z), loot(loot), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, layout.rotation().rotate(facing)));
    }

    public static ResourceLocation loot(String name) { return AncientArcana.id("chests/ruined_sanctuary/" + name); }

    /** The first inhabitants; how many depends on the config. Later ones come as {@link SanctuarySpawns} says. */
    private void mob(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos pos = layout.at(x, y, z);
        if (!box.isInside(pos)) return;
        int count = (int) (AAConfig.SANCTUARY_DENSITY.get() + noise(x, y, z, 9));
        for (int i = 0; i < count; i++) {
            Mob mob = type.create(level.getLevel());
            if (mob == null) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextInt(360), 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
            mob.setPersistenceRequired();
            level.addFreshEntityWithPassengers(mob);
        }
    }

    private void spirit(int x, int y, int z) { mob(ModEntities.RADIANT_SPIRIT.get(), x, y, z); }
    private void guardian(int x, int y, int z) { mob(ModEntities.FALLEN_GUARDIAN.get(), x, y, z); }
    private void sentinel(int x, int y, int z) { mob(ModEntities.CATHEDRAL_SENTINEL.get(), x, y, z); }
    private void acolyte(int x, int y, int z) { mob(ModEntities.LOST_ACOLYTE.get(), x, y, z); }

    /** Blocks that remember which sanctuary they belong to. */
    private void linked(BlockPos pos, Block block) {
        if (!box.isInside(pos)) return;
        level.setBlock(pos, block.defaultBlockState(), 2);
        if (level.getBlockEntity(pos) instanceof SanctuaryBlockEntity entity) entity.link(layout);
    }

    /**
     * Square staircase around a solid core, two blocks wide, inside walls nine blocks across. Corners are numbered clockwise from
     * the north-west; each flight rises three blocks to the next corner, so four of them end above where they began.
     */
    private void staircase(int cx, int cz, int bottom, int flights, int corner, int ceiling) {
        int top = bottom + flights * 3;
        fill(cx - 4, bottom, cz - 4, cx + 4, ceiling, cz + 4, (x, y, z) -> {
            int r = Math.max(Math.abs(x - cx), Math.abs(z - cz));
            return y == bottom || y == ceiling || r == 4 || r <= 1 && y <= top ? masonry(x, y, z) : AIR;
        });
        for (int flight = 0; flight < flights; flight++) {
            int side = (corner + flight) % 4, base = bottom + flight * 3;
            Direction up = Direction.from2DDataValue(side + 3); // side 0 climbs east, then south, west and north
            for (int along = -3; along <= 1; along++) for (int across = -3; across <= -2; across++) {
                int x = along, z = across;
                for (int turn = 0; turn < side; turn++) {
                    int old = x;
                    x = -z;
                    z = old;
                }
                boolean step = along >= -1;
                set(cx + x, step ? base + along + 2 : base, cz + z, step ? stairs(Blocks.STONE_BRICK_STAIRS, up) : stone());
            }
            // One light on the core for each flight
            int[] out = {0, -1, 1, 0, 0, 1, -1, 0};
            set(cx + out[side * 2], base + 4, cz + out[side * 2 + 1], base + 4 <= top ? rune() : AIR);
        }
        if (ceiling > top) {
            int last = (corner + flights) % 4;
            int sx = last == 1 || last == 2 ? 2 : -3, sz = last >= 2 ? 2 : -3;
            fill(cx + sx, top, cz + sz, cx + sx + 1, top, cz + sz + 1, stone());
        }
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.box = box;
        this.random = random;
        BlockPos a = layout.local(new BlockPos(box.minX(), 0, box.minZ())), b = layout.local(new BlockPos(box.maxX(), 0, box.maxZ()));
        minX = Math.min(a.getX(), b.getX());
        maxX = Math.max(a.getX(), b.getX());
        minZ = Math.min(a.getZ(), b.getZ());
        maxZ = Math.max(a.getZ(), b.getZ());
        switch (part) {
            case MERCY -> mercy();
            case PURITY -> purity();
            case CATACOMBS -> catacombs();
            case RESOLVE -> resolve();
            case BELL_TOWER -> bellTower();
            case ARENA -> arena();
            case NAVE -> nave();
            case FRONT_TOWER -> frontTower();
        }
        clearOvergrowth();
        this.level = null;
        this.random = null;
    }

    /** Chunks decorated later let their trees lean into those already built; each one tidies up what it left beyond its border. */
    private void clearOvergrowth() {
        BoundingBox own = getBoundingBox();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(own.minX(), box.minX() - OVERHANG); x <= Math.min(own.maxX(), box.maxX() + OVERHANG); x++) for (int z = Math.max(own.minZ(), box.minZ() - OVERHANG); z <= Math.min(own.maxZ(), box.maxZ() + OVERHANG); z++) {
            if (box.isInside(pos.set(x, box.minY(), z))) continue;
            for (int y = Math.max(own.minY(), layout.origin().getY() + 1); y <= own.maxY(); y++) {
                BlockState state = level.getBlockState(pos.setY(y));
                boolean leaves = state.is(BlockTags.LEAVES) && !(state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT));
                boolean wood = state.is(BlockTags.LOGS) && !(part == Part.MERCY && isTrunk(layout.local(pos))) || state.getBlock() instanceof HugeMushroomBlock || state.is(Blocks.VINE);
                if (leaves || wood) level.setBlock(pos, AIR, 2);
            }
        }
    }

    private static boolean isTrunk(BlockPos local) { return Arrays.stream(TREES).anyMatch(t -> t[0] == local.getX() && t[1] == local.getZ()); }

    // ------------------------------------------------------------------ nave

    private static int vault(int x) { return 18 + (NAVE - Math.abs(x)) * 2 / 3; }

    private void nave() {
        int wall = NAVE + 1, front = NAVE_END + 1;
        foundations(-wall, GATE_Z, wall, 55);
        fill(-wall, 0, GATE_Z, wall, 30, front, (x, y, z) -> {
            int vault = vault(Math.min(NAVE, Math.abs(x)));
            boolean end = z == GATE_Z || z == front;
            if (Math.abs(x) == wall || end) {
                int top = end ? vault + 3 - (z == front ? (int) (noise(x, 0, z, 10) * 4) : 0) : 18;
                return y <= top ? masonry(x, y, z) : AIR;
            }
            if (y == 0) return Math.abs(x) <= 1 ? (noise(x, 0, z, 11) < 0.15f ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState()) : floor(x, y, z);
            boolean roof = y > vault && y <= vault + 1 && patch(x, 0, z, 12) >= 0.25f;
            return roof ? masonry(x, y, z) : AIR;
        });
        for (int z = 6; z <= 44; z += 6) for (int side : new int[]{-1, 1}) {
            column(side * 9, z, vault(9));
            column(side * 8, z, vault(8));
        }
        // Windows above the wings, and the rose over the entrance
        for (int z : new int[]{6, 14, 22, 30}) for (int side : new int[]{-1, 1}) fill(side * wall, 13, z - 1, side * wall, 17, z + 1, this::brokenGlass);
        fill(-4, 10, front, 4, 18, front, (x, y, z) -> {
            int d = x * x + (y - 14) * (y - 14);
            return d > 18 ? null : d > 11 || x == 0 && y == 14 ? stone() : brokenGlass(x, y, z);
        });
        fill(-2, 1, front, 2, 6, front, (x, y, z) -> y == 6 && Math.abs(x) == 2 ? null : AIR);
        for (int side : new int[]{-3, 3}) set(side, 4, front, rune());

        for (int z = 12; z <= 38; z += 3) for (int side : new int[]{-1, 1}) for (int i = 3; i <= 6; i++) {
            if (noise(side * i, 0, z, 13) > 0.35f) set(side * i, 1, z, stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
        }
        fill(-NAVE, 1, 1, NAVE, 1, 45, (x, y, z) -> {
            if (Math.abs(x) <= 2 || Math.abs(x) > 6 && z > 1 && z < 45 && Math.abs(x) != 7) return null;
            float n = noise(x, 0, z, 14);
            boolean bench = z >= 12 && z <= 38 && z % 3 == 0;
            return bench ? null : n < 0.05f ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : n < 0.12f ? Blocks.MOSS_CARPET.defaultBlockState() : null;
        });
        // The altar everybody sees from the entrance
        fill(-1, 1, 5, 1, 1, 5, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        candles(-1, 2, 5);
        candles(1, 2, 5);
        for (int side : new int[]{-1, 1}) {
            light(side * 5, 1, 4);
            light(side * 5, 1, 43);
        }

        // Closed door of the sanctum
        for (BlockPos pos : layout.gate()) if (box.isInside(pos)) level.setBlock(pos, ModBlocks.SANCTUM_GATE.get().defaultBlockState(), 2);

        // Gallery over the west side, on the way to the bell. Two blocks of its floor are missing.
        int gap = 14 + (int) (noise(0, 0, 0, 15) * 16);
        fill(-12, GALLERY, 1, -10, GALLERY, 42, (x, y, z) -> z == gap || z == gap + 1 ? AIR : floor(x, y, z));
        fill(-10, GALLERY + 1, 1, -10, GALLERY + 1, 42, (x, y, z) -> noise(x, 0, z, 16) < 0.25f || z >= gap - 1 && z <= gap + 2 ? null : Blocks.STONE_BRICK_WALL.defaultBlockState());

        // Doors: Garden of Mercy, Halls of Purity, Bastion of Resolve, the stairs and the roof
        for (int[] door : new int[][]{{-wall, 16}, {-wall, 28}, {wall, 20}, {wall, 34}, {wall, 3}}) {
            clear(door[0], 1, door[1], door[0], 4, door[1] + 2);
            set(door[0], 5, door[1] + 1, rune());
        }
        clear(-wall, 1, 40, -wall, 3, 41);
        clear(-wall, GALLERY + 1, 40, -wall, GALLERY + 3, 41);
        clear(-wall, GALLERY + 1, 1, -wall, GALLERY + 3, 2);

        // Forecourt, and steps down to lower ground
        fill(-12, 0, front + 1, 12, 20, 55, (x, y, z) -> y > 0 ? AIR : Math.abs(x) > 3 && noise(x, 0, z, 17) < 0.45f ? Blocks.GRASS_BLOCK.defaultBlockState() : floor(x, y, z));
        for (int z : new int[]{50, 54}) for (int side : new int[]{-1, 1}) column(side * 5, z, 5);
        for (int i = 1; i <= 6; i++) for (int x = -3; x <= 3; x++) {
            BlockPos pos = layout.at(x, -i, 55 + i);
            if (!box.isInside(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!isReplaceableByStructures(state) && !state.canBeReplaced()) continue;
            set(x, -i, 55 + i, stairs(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
            foundation(x, -i - 1, 55 + i);
        }
        linkedRunes();
        guardian(0, 1, 24);
        spirit(-4, 3, 11);
        spirit(5, 3, 31);
        spirit(-11, GALLERY + 2, 8);
        guardian(-11, GALLERY + 1, 34);
    }

    private void linkedRunes() {
        for (BlockPos pos : layout.runes()) if (box.isInside(pos) && getBoundingBox().isInside(pos)) level.setBlock(pos, rune(), 2);
    }

    /** Stairs from the nave to the gallery, under what remains of the west tower of the front. */
    private void frontTower() {
        foundations(-21, 39, -13, 47);
        fill(-21, 13, 39, -13, 30, 47, (x, y, z) -> Math.max(Math.abs(x + 17), Math.abs(z - 43)) == 4 && y <= 20 + layout.noise(Math.floorDiv(x, 2), 0, Math.floorDiv(z, 2), 18) * 10 ? masonry(x, y, z) : AIR);
        staircase(-17, 43, 0, 4, 1, 17);
        clear(-13, 1, 40, -13, 3, 41);
        clear(-13, 13, 40, -13, 15, 41);
        spirit(-15, 14, 40);
    }

    // ------------------------------------------------------------------ Garden of Mercy

    private void mercy() {
        foundations(-45, -3, -13, 37);
        // Open ground with its paths and two channels
        fill(-45, 0, -3, -13, 13, 37, (x, y, z) -> {
            if (y > 0) return AIR;
            boolean path = Math.abs(x + 29) <= 1 || Math.abs(z - 17) <= 1 || Math.hypot(x + 29, z - 17) < 5.5;
            boolean court = x >= -38 && x <= -20 && z >= 4 && z <= 30;
            if (!court || path) return floor(x, y, z);
            if (isChannel(x)) return Blocks.WATER.defaultBlockState();
            return (patch(x, 0, z, 20) < 0.4f ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState();
        });
        fill(-38, -1, 4, -20, -1, 30, (x, y, z) -> isChannel(x) ? stone() : null);
        fill(-37, 1, 5, -21, 1, 29, (x, y, z) -> {
            if (Math.abs(x + 29) <= 1 || Math.abs(z - 17) <= 1 || Math.hypot(x + 29, z - 17) < 5.5 || isChannel(x)) return null;
            float n = noise(x, 0, z, 21);
            return (n < 0.05f ? Blocks.LILY_OF_THE_VALLEY : n < 0.1f ? Blocks.OXEYE_DAISY : n < 0.14f ? Blocks.WHITE_TULIP : n < 0.28f ? Blocks.GRASS : Blocks.AIR).defaultBlockState();
        });
        // The bridges rise a little over the water
        for (int x : new int[]{-35, -34, -33, -25, -24, -23}) for (int z = 16; z <= 18; z++) {
            set(x, 0, z, x == -34 || x == -24 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : stone());
            set(x, 1, z, Blocks.SMOOTH_QUARTZ_SLAB);
        }
        // Great fountain, with a way around it
        fill(-31, 1, 15, -27, 1, 19, (x, y, z) -> Math.max(Math.abs(x + 29), Math.abs(z - 17)) == 2 ? stone() : Blocks.WATER.defaultBlockState());
        for (int y = 1; y <= 3; y++) set(-29, y, 17, pillar());
        set(-29, 4, 17, rune());
        set(-29, 5, 17, brazier());
        for (int[] tree : TREES) tree(tree[0], tree[1]);

        // Cloisters to the west, south and east
        cloister(-45, 4, -39, 37);
        cloister(-45, 31, -13, 37);
        cloister(-19, 4, -13, 37);
        for (int i = 4; i <= 30; i++) for (int x : new int[]{-39, -19}) arcade(x, i, i);
        for (int i = -38; i <= -20; i++) arcade(i, 31, i);
        clear(-44, 1, 31, -40, 4, 31);
        clear(-18, 1, 31, -14, 4, 31);
        for (int z : new int[]{10, 24}) {
            set(-45, 3, z, rune());
            light(-14, 1, z);
        }
        for (int x : new int[]{-36, -29, -22}) set(x, 3, 37, rune());

        northRange();
        chest(-44, 1, 30, Direction.EAST, "mercy");
        chest(-29, 1, 36, Direction.NORTH, "mercy");
        spirit(-34, 3, 12);
        spirit(-24, 3, 22);
        spirit(-29, 3, 27);
        guardian(-29, 1, 9);
        guardian(-42, 1, 20);
        guardian(-16, 1, 33);
        spirit(-42, 3, 34);
    }

    private static boolean isChannel(int x) { return x == -34 || x == -24; }

    /** Low covered walk; {@link #arcade} opens the side that faces the garden. */
    private void cloister(int x0, int z0, int x1, int z1) {
        fill(x0, 1, z0, x1, 6, z1, (x, y, z) -> {
            boolean wall = x == -45 || z == 37 || x == -13;
            if (wall) return masonry(x, y, z);
            return y == 6 ? patch(x, 6, z, 22) < 0.15f ? AIR : masonry(x, y, z) : AIR;
        });
        fill(x0, 7, z0, x1, 9, z1, (x, y, z) -> (x == -45 || z == 37) && noise(x, 7, z, 23) < (10 - y) * 0.25f ? masonry(x, y, z) : AIR);
    }

    private void arcade(int x, int z, int along) {
        boolean support = Math.floorMod(along, 4) == 3;
        for (int y = 1; y <= 4; y++) set(x, y, z, support ? pillar() : AIR);
        set(x, 5, z, masonry(x, 5, z));
    }

    private void tree(int x, int z) {
        BlockState leaves = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), birch = Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        fill(x - 2, 4, z - 2, x + 2, 7, z + 2, (lx, y, lz) -> {
            int d = Math.abs(lx - x) + Math.abs(lz - z) + Math.abs(y - 5);
            return d > 3 ? null : noise(lx, y, lz, 24) < 0.3f ? leaves : birch;
        });
        set(x, 0, z, Blocks.ROOTED_DIRT);
        for (int y = 1; y <= 5; y++) set(x, y, z, Blocks.BIRCH_LOG);
    }

    /** Two floors of rooms under the terrace that leads to the bell tower. */
    private void northRange() {
        fill(-45, 0, -3, -13, GALLERY, 3, (x, y, z) -> {
            boolean wall = x == -45 || x == -13 || z == -3 || z == 3;
            if (y == GALLERY) return z == 2 && noise(x, y, z, 25) < 0.2f ? AIR : floor(x, y, z);
            if (wall) return masonry(x, y, z);
            boolean partition = y < 6 && (x == -36 || x == -28) || y > 6 && x == -31;
            if (y == 0 || y == 6) return floor(x, y, z);
            return partition && (Math.abs(z) > 1 || y % 6 > 3) ? masonry(x, y, z) : AIR;
        });
        for (int i = -44; i <= -14; i++) if (Math.floorMod(i, 4) != 3 && i != -36 && i != -28) clear(i, 1, 3, i, 3, 3);
        for (int x : new int[]{-41, -26, -18}) clear(x, 8, 3, x + 1, 9, 3);
        // Stairs to the upper rooms
        clear(-25, 6, -2, -21, 6, -1);
        for (int i = 0; i < 6; i++) for (int z = -2; z <= -1; z++) {
            if (i > 0) fill(-20 - i, 1, z, -20 - i, i, z, stone());
            set(-20 - i, 1 + i, z, stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
        }
        // Parapets of the terrace, open in front of the tower
        fill(-45, GALLERY + 1, -3, -14, GALLERY + 1, -3, (x, y, z) -> x >= -37 && x <= -33 || noise(x, y, z, 26) < 0.2f ? AIR : Blocks.STONE_BRICK_WALL.defaultBlockState());
        fill(-45, GALLERY + 1, 3, -14, GALLERY + 1, 3, (x, y, z) -> noise(x, y, z, 26) < 0.2f ? AIR : Blocks.STONE_BRICK_WALL.defaultBlockState());
        for (int x : new int[]{-41, -20}) light(x, GALLERY + 1, -2);

        // Hidden room under the bell tower
        for (int y = 1; y <= 2; y++) set(-32, y, -3, ModBlocks.CRACKED_SANCTIFIED_BRICKS.get().defaultBlockState());
        set(-32, 3, -3, rune());
        light(-44, 1, -2);
        light(-29, 1, -2);
        candles(-14, 1, -2);
        candles(-40, 7, -2);
        chest(-44, 1, 1, Direction.EAST, "mercy");
        chest(-44, 7, 0, Direction.EAST, "treasure");
        set(-44, 10, 0, rune());
        guardian(-38, 7, 0);
        spirit(-25, 9, 1);
        guardian(-20, 1, 1);
        spirit(-24, GALLERY + 2, 0);
    }

    // ------------------------------------------------------------------ Halls of Purity

    private void purity() {
        foundations(13, 12, 45, 47);
        fill(13, 0, 12, 45, 20, 47, AIR);
        room(13, 12, 19, 47, 7, 0.12f);
        room(19, 12, 45, 29, 11, 0.15f);
        room(19, 29, 33, 47, 10, 0.15f);
        room(33, 29, 45, 47, 10, 0.1f);
        // Broken east tower of the front, over the end of the corridor
        fill(13, 8, 39, 21, 20, 47, (x, y, z) -> Math.max(Math.abs(x - 17), Math.abs(z - 43)) == 4 && y <= 10 + layout.noise(Math.floorDiv(x, 2), 0, Math.floorDiv(z, 2), 30) * 10 ? masonry(x, y, z) : null);
        for (int[] d : new int[][]{{19, 22, 19, 24}, {19, 34, 19, 36}, {33, 36, 33, 38}, {25, 29, 27, 29}, {38, 29, 40, 29}}) clear(d[0], 1, d[1], d[2], 3, d[3]);

        // Library
        fill(20, 1, 13, 44, 4, 28, (x, y, z) -> {
            boolean shelf = (z == 16 || z == 20 || z == 24) && (x >= 23 && x <= 28 || x >= 32 && x <= 37);
            return shelf && noise(x, y, z, 31) > y * 0.12f ? (noise(x, y, z, 32) < 0.1f ? Blocks.COBWEB : Blocks.BOOKSHELF).defaultBlockState() : null;
        });
        fill(20, 1, 13, 38, 5, 13, (x, y, z) -> x % 5 == 0 ? pillar() : noise(x, y, z, 31) < 0.2f ? null : Blocks.BOOKSHELF.defaultBlockState());
        for (int x : new int[]{30, 42}) {
            set(x, 1, 22, Blocks.LECTERN);
            candles(x, 1, 26);
        }
        light(30, 1, 18);
        light(43, 1, 27);
        // Hidden study in the corner of the library
        fill(39, 1, 12, 45, 6, 18, (x, y, z) -> x == 39 || x == 45 || z == 12 || z == 18 || y == 6 ? masonry(x, y, z) : AIR);
        for (int y = 1; y <= 2; y++) set(39, y, 15, ModBlocks.CRACKED_SANCTIFIED_BRICKS.get().defaultBlockState());
        set(39, 3, 15, rune());
        candles(43, 1, 13);
        set(41, 1, 13, Blocks.LECTERN);
        chest(44, 1, 15, Direction.WEST, "purity");

        // Chapels
        chapel(20, 32, 31, 45);
        chapel(34, 44, 31, 45);
        for (int z = 33; z <= 43; z += 5) fill(45, 3, z, 45, 7, z + 1, this::brokenGlass);
        for (int x : new int[]{24, 27, 37, 41}) fill(x, 3, 47, x + 1, 8, 47, this::brokenGlass);
        for (int z : new int[]{14, 28}) light(14, 1, z);
        set(13, 4, 45, rune());

        chest(20, 1, 27, Direction.EAST, "purity");
        chest(32, 1, 30, Direction.WEST, "purity");
        chest(44, 1, 30, Direction.WEST, "purity");
        acolyte(17, 1, 18);
        acolyte(17, 1, 31);
        acolyte(30, 1, 15);
        acolyte(40, 1, 21);
        guardian(30, 1, 27);
        acolyte(26, 1, 40);
        acolyte(23, 1, 33);
        guardian(41, 1, 33);
    }

    private void chapel(int x0, int x1, int z0, int z1) {
        int middle = (x0 + x1) / 2;
        // The faithful sat in front of an altar against the south wall.
        fill(x0 + 1, 1, z0 + 3, x1 - 1, 1, z1 - 4, (x, y, z) -> (z - z0) % 3 != 0 || Math.abs(x - middle) <= 1 || noise(x, y, z, 33) < 0.3f || x0 == 34 && (x <= 40 || z >= 39) ? null : stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
        if (x0 == 34) {
            light(42, 1, 30);
            return;
        }
        fill(middle - 1, 1, z1, middle + 1, 1, z1, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        candles(middle - 1, 2, z1);
        candles(middle + 1, 2, z1);
        set(middle, 5, z1 + 2, rune());
        light(x0, 1, z1);
        light(x1, 1, z1);
    }

    // --- catacombs: nine crypts joined by passages, two of them with stairs to the halls

    private static final int[] CRYPT_X = {17, 29, 41}, CRYPT_Z = {17, 30, 43};
    private static final int WEST_STAIRS = 6, EAST_STAIRS = 8, TREASURE = 2;

    /** Pairs of crypts with a passage between them. All of them can be reached; the rest changes with the seed. */
    private List<int[]> passages() {
        List<int[]> all = new ArrayList<>();
        for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) {
            int crypt = r * 3 + c;
            // The first steps of the west stairs are against that wall.
            if (c < 2 && crypt != WEST_STAIRS) all.add(new int[]{crypt, crypt + 1});
            if (r < 2) all.add(new int[]{crypt, crypt + 3});
        }
        all.sort(Comparator.comparing(p -> noise(p[0], 0, p[1], 34)));
        int[] group = {0, 1, 2, 3, 4, 5, 6, 7, 8};
        List<int[]> open = new ArrayList<>();
        for (int[] p : all) {
            int a = group[p[0]], b = group[p[1]];
            if (a == b && noise(p[0], 1, p[1], 34) > 0.4f) continue;
            open.add(p);
            for (int i = 0; i < group.length; i++) if (group[i] == b) group[i] = a;
        }
        return open;
    }

    private void catacombs() {
        List<int[]> passages = passages();
        fill(13, CRYPT - 1, 12, 45, CRYPT + 5, 47, (x, y, z) -> {
            if (y >= CRYPT) for (int i = 0; i < 9; i++) {
                if (Math.abs(x - CRYPT_X[i % 3]) <= 3 && Math.abs(z - CRYPT_Z[i / 3]) <= 3) return y == CRYPT ? floor(x, y, z) : y <= CRYPT + 4 ? AIR : masonry(x, y, z);
            }
            return masonry(x, y, z);
        });
        staircase(17, 43, CRYPT, 3, 1, 0);
        staircase(41, 43, CRYPT, 3, 1, 0);
        for (int cx : new int[]{17, 41}) clear(cx - 3, 0, 43, cx - 2, 0, 46);
        for (int[] p : passages) {
            int ax = CRYPT_X[p[0] % 3], az = CRYPT_Z[p[0] / 3], bx = CRYPT_X[p[1] % 3], bz = CRYPT_Z[p[1] / 3];
            boolean across = az == bz;
            // Up to the stairs, whose walls are one block farther from the center
            fill(across ? ax + 4 : ax - 1, CRYPT, across ? az - 1 : az + 4, across ? bx - 4 : bx + 1, CRYPT + 3, across ? bz + 1 : bz - 4, (x, y, z) -> y == CRYPT ? floor(x, y, z) : AIR);
        }
        for (int i = 0; i < 9; i++) if (i != WEST_STAIRS && i != EAST_STAIRS) crypt(i, CRYPT_X[i % 3], CRYPT_Z[i / 3]);
        chest(29, CRYPT + 1, 14, Direction.SOUTH, "purity");
        chest(41, CRYPT + 1, 14, Direction.SOUTH, "treasure");
        acolyte(29, CRYPT + 1, 30);
        acolyte(17, CRYPT + 1, 17);
        acolyte(40, CRYPT + 1, 17);
        guardian(42, CRYPT + 1, 17);
        acolyte(30, CRYPT + 1, 42);
    }

    /** Tombs in the corners, out of the way. */
    private void crypt(int index, int cx, int cz) {
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            float n = noise(index, sx, sz, 35);
            int x = cx + sx * 3, z = cz + sz * 3;
            if (n < 0.55f) {
                set(x, CRYPT + 1, z, Blocks.CHISELED_QUARTZ_BLOCK);
                set(x, CRYPT + 1, z - sz, Blocks.SMOOTH_QUARTZ);
                if (n < 0.3f) candles(x, CRYPT + 2, z);
            } else if (n < 0.75f) {
                set(x, CRYPT + 1, z, Blocks.BONE_BLOCK);
            } else {
                set(x, CRYPT + 4, z, Blocks.COBWEB);
            }
        }
        set(cx, CRYPT + 5, cz, index == TREASURE || noise(index, 0, 0, 36) < 0.6f ? rune() : bricks());
    }

    // ------------------------------------------------------------------ Bastion of Resolve

    private void resolve() {
        foundations(14, 1, 45, 7);
        foundations(23, -52, 45, 10);
        fill(23, 0, -52, 45, 22, 10, AIR);
        fill(14, 0, 1, 23, 6, 7, (x, y, z) -> z == 1 || z == 7 || y == 6 ? masonry(x, y, z) : y == 0 ? floor(x, y, z) : AIR);
        clear(14, 7, 1, 22, 20, 7);
        room(23, -8, 45, 10, 9, 0.1f);
        room(23, -30, 45, -8, 14, 0.15f);
        room(23, -52, 45, -30, 12, 0.08f);
        clear(23, 1, 3, 23, 4, 5);
        clear(33, 1, -8, 35, 4, -8);
        clear(33, 1, -30, 35, 4, -30);
        for (int z : new int[]{-8, -30}) for (int x : new int[]{32, 36}) set(x, 3, z, rune());
        // Battlements
        for (int x = 23; x <= 45; x += 2) for (int z : new int[]{-52, -30}) set(x, 15, z, x % 4 == 1 ? masonry(x, 15, z) : AIR);

        // Armory
        for (int z = -5; z <= 7; z += 4) {
            set(44, 1, z, noise(44, 0, z, 40) < 0.5f ? Blocks.DAMAGED_ANVIL : Blocks.SMITHING_TABLE);
            set(44, 1, z + 1, Blocks.STONE_BRICK_WALL);
            set(44, 2, z + 1, Blocks.IRON_BARS);
        }
        for (int x : new int[]{27, 31, 37, 41}) {
            column(x, 7, 8);
            column(x, -5, 8);
        }
        fill(33, 1, 0, 36, 1, 2, (x, y, z) -> noise(x, 0, z, 41) < 0.3f ? null : Blocks.HAY_BLOCK.defaultBlockState());
        set(29, 1, 9, Blocks.TARGET);
        set(39, 1, 9, Blocks.TARGET);
        light(24, 1, 9);
        light(24, 1, -7);
        light(44, 1, 9);

        // Hall of defense, with a walk along its walls and a bridge between them
        int walk = 7;
        fill(24, walk, -29, 44, walk, -9, (x, y, z) -> x <= 25 && z <= -16 || x >= 43 || z <= -28 || z == -19 || z == -18 ? floor(x, y, z) : null);
        for (int i = 0; i < walk; i++) for (int x = 24; x <= 25; x++) {
            if (i > 0) fill(x, 1, -10 - i, x, i, -10 - i, stone());
            set(x, 1 + i, -10 - i, stairs(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
        }
        for (int x : new int[]{30, 38}) for (int z : new int[]{-24, -13}) fill(x, 1, z, x + 1, noise(x, 0, z, 42) < 0.3f ? 5 : 13, z + 1, this::masonry);
        for (int z : new int[]{-26, -21, -13}) {
            fill(45, 9, z, 45, 11, z + 1, AIR);
            set(45, 3, z, rune());
        }
        light(44, 1, -9);
        light(29, 1, -29);
        light(39, 1, -29);

        // Keep, with a tower in its corner
        for (int x : new int[]{27, 33}) for (int z : new int[]{-47, -36}) column(x, z, 11);
        column(41, -36, 11);
        staircase(40, -47, 0, 4, 0, 17);
        clear(36, 1, -50, 36, 3, -49);
        clear(36, 13, -50, 36, 15, -49);
        fill(29, 1, -51, 31, 1, -49, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        fill(29, 1, -51, 31, 1, -51, stone());
        set(30, 5, -52, rune());
        light(24, 1, -51);
        light(24, 1, -31);
        light(44, 1, -31);

        chest(44, 1, -6, Direction.WEST, "resolve");
        chest(44, walk + 1, -9, Direction.WEST, "resolve");
        chest(34, 13, -51, Direction.SOUTH, "resolve");
        fill(34, 12, -51, 35, 12, -49, (x, y, z) -> masonry(x, y, z)); // firm under the chest and the door
        chest(30, 2, -51, Direction.SOUTH, "treasure");
        guardian(18, 1, 4);
        guardian(29, 1, 3);
        guardian(38, 1, 5);
        guardian(40, 1, -2);
        guardian(34, 1, -12);
        guardian(34, walk + 1, -19);
        sentinel(35, 1, -22);
        guardian(27, 1, -20);
        sentinel(30, 1, -41);
        guardian(36, 1, -38);
        spirit(39, 3, -40);
    }

    // ------------------------------------------------------------------ way to the bell

    /** Rooms stacked in the tower, joined by stairs in two annexes, so that the way up crosses all of them. */
    private void bellTower() {
        int x0 = TOWER_X - 6, x1 = TOWER_X + 6, z0 = TOWER_Z - 6, z1 = TOWER_Z + 6, second = GALLERY + 12, third = second + 12;
        foundations(x0, z0, x1, z1);
        foundations(-29, -14, -21, -6);
        foundations(-39, -24, -31, -16);
        // Annexes: hollow below their stairs
        annex(-25, -10, GALLERY, 29);
        annex(-35, -20, second, 41);
        staircase(-25, -10, GALLERY, 4, 0, 29);
        staircase(-35, -20, second, 4, 2, 41);

        fill(x0, 0, z0, x1, TOP, z1, (x, y, z) -> {
            int dx = x - TOWER_X, dz = z - TOWER_Z, r = Math.max(Math.abs(dx), Math.abs(dz));
            if (y > 52) return r <= 58 - y && noise(x, y, z, 50) > 0.08f ? masonry(x, y, z) : AIR;
            if (y == 52) return masonry(x, y, z);
            if (y > BELFRY) {
                // Open on the four sides, above a low wall
                boolean open = Math.min(Math.abs(dx), Math.abs(dz)) <= 3 && y > BELFRY + 1 && y < 51;
                return r == 6 && !open ? masonry(x, y, z) : AIR;
            }
            if (r == 6) return masonry(x, y, z);
            if (y == 0 || y == 6 || y == GALLERY || y == second || y == third || y == BELFRY) return y == second && isPit(dx, dz) ? AIR : floor(x, y, z);
            // The second room keeps only a bridge over the vault of the first.
            if (y >= 20 && y < second) return y > 20 && Math.abs(dx) <= 3 && Math.abs(dz) <= 3 ? AIR : masonry(x, y, z);
            return AIR;
        });
        for (int dz : new int[]{-2, 2}) for (int y = 21; y <= second; y++) set(TOWER_X - 3, y, TOWER_Z + dz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));

        clear(-36, GALLERY + 1, z1, -34, GALLERY + 3, z1);
        for (int x : new int[]{-37, -33}) set(x, GALLERY + 3, z1, rune());
        for (int y : new int[]{GALLERY, second}) clear(x1, y + 1, -13, x1, y + 3, -12);
        for (int y : new int[]{second, third}) clear(-33, y + 1, z0, -32, y + 3, z0);
        // Slits for light, and runes where no slit fits
        for (int y : new int[]{GALLERY + 3, second + 4, third + 3}) {
            fill(x0, y, TOWER_Z, x0, y + 2, TOWER_Z, this::brokenGlass);
            set(x0, y, TOWER_Z + 3, rune());
        }
        for (int y : new int[]{second + 4, third + 3}) fill(TOWER_X, y, z1, TOWER_X, y + 2, z1, this::brokenGlass);

        // Last stairs, along the west wall
        clear(TOWER_X - 5, BELFRY, TOWER_Z - 3, TOWER_X - 4, BELFRY, TOWER_Z + 1);
        for (int i = 0; i < 8; i++) for (int x = TOWER_X - 5; x <= TOWER_X - 4; x++) {
            set(x, third + i, TOWER_Z + 4 - i, stone());
            set(x, third + 1 + i, TOWER_Z + 4 - i, stairs(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
        }

        for (int y = BELFRY + 3; y < 52; y++) set(TOWER_X, y, TOWER_Z, Blocks.CHAIN);
        linked(layout.bell(), ModBlocks.BELL_OF_DAWN.get());
        linkedRunes();
        for (int side : new int[]{-5, 5}) light(TOWER_X + 5, BELFRY + 1, TOWER_Z + side);

        // Behind the cracked wall of the garden
        clear(-32, 1, z1, -32, 2, z1);
        light(-40, 1, -15);
        chest(-35, 1, -15, Direction.SOUTH, "mercy");

        light(-40, GALLERY + 1, -15);
        light(-30, GALLERY + 1, -5);
        light(-30, second + 1, -5);
        light(-30, third + 1, -5);
        candles(-40, third + 1, -15);
        guardian(-37, GALLERY + 1, -12);
        spirit(-33, GALLERY + 3, -8);
        guardian(-39, second + 1, -14);
        spirit(-35, second + 4, -10);
        sentinel(-35, third + 1, -10);
    }

    private static boolean isPit(int dx, int dz) { return Math.abs(dx) <= 3 && Math.abs(dz) <= 3 && Math.abs(dz) > 1; }

    private void annex(int cx, int cz, int stairs, int top) {
        fill(cx - 4, 0, cz - 4, cx + 4, stairs, cz + 4, (x, y, z) -> Math.max(Math.abs(x - cx), Math.abs(z - cz)) == 4 || y == 0 ? masonry(x, y, z) : AIR);
        fill(cx - 4, top + 1, cz - 4, cx + 4, top + 4, cz + 4, (x, y, z) -> Math.max(Math.abs(x - cx), Math.abs(z - cz)) <= 4 - (y - top) ? masonry(x, y, z) : AIR);
    }

    // ------------------------------------------------------------------ Sanctum of Dawn

    private void arena() {
        int outer = ARENA_RADIUS + 2;
        for (int x = Math.max(-outer, minX); x <= Math.min(outer, maxX); x++) for (int z = Math.max(ARENA_Z - outer, minZ); z <= Math.min(GATE_Z - 1, maxZ); z++) {
            if (Math.hypot(x, z - ARENA_Z) <= outer + 0.5 || Math.abs(x) <= 5 && z > ARENA_Z) foundation(x, -1, z);
        }
        fill(-outer, 0, ARENA_Z - outer, outer, 27, ARENA_Z + outer, (x, y, z) -> {
            double r = Math.hypot(x, z - ARENA_Z);
            if (r > outer + 0.5) return null;
            if (y == 0) return Math.abs(r - 4) < 0.5 || Math.abs(r - 11) < 0.5 || Math.abs(r - 19) < 0.5 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : r < 4 ? stone() : floor(x, y, z);
            if (r <= ARENA_RADIUS + 0.3 && y <= 12 + 11 * Math.sqrt(Math.max(0, 1 - r * r / 420))) return AIR;
            if (y > 14 + 12 * Math.sqrt(Math.max(0, 1 - r * r / 511))) return AIR;
            // Tall windows between the pillars; the way in is to the south.
            double turn = Math.toDegrees(Math.atan2(z - ARENA_Z, x));
            double off = Math.abs(Math.floorMod((int) Math.round(turn), 30) - 15);
            boolean window = r > ARENA_RADIUS - 1 && y >= 4 && y <= 11 && off <= 4 && Math.abs(turn - 90) > 20;
            if (window) return r > ARENA_RADIUS + 1.2 ? AIR : glass(x, y, z);
            return y > 21 && r < 5 ? glass(x, y, z) : masonry(x, y, z);
        });
        // Hall between the door and the arena
        fill(-5, 0, ARENA_Z + ARENA_RADIUS - 1, 5, 11, GATE_Z - 1, (x, y, z) -> {
            if (Math.abs(x) == 5 || y == 11) return z < ARENA_Z + ARENA_RADIUS ? null : masonry(x, y, z);
            return y == 0 ? floor(x, y, z) : AIR;
        });
        for (int side : new int[]{-5, 5}) set(side, 4, -4, rune());

        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * (2 * i + 1) / 8;
            int px = (int) Math.round(Math.cos(angle) * 13), pz = ARENA_Z + (int) Math.round(Math.sin(angle) * 13);
            boolean broken = noise(i, 0, 0, 60) < 0.25f;
            fill(px - 1, 1, pz - 1, px + 1, broken ? 5 : 20, pz + 1, (x, y, z) -> {
                boolean core = x == px && z == pz;
                if (!core && x != px && z != pz) return null;
                return y == 3 && !core ? rune() : core ? pillar() : masonry(x, y + 10, z);
            });
            int bx = (int) Math.round(Math.cos(angle) * 18), bz = ARENA_Z + (int) Math.round(Math.sin(angle) * 18);
            light(bx, 1, bz);
        }
        for (int i = 0; i < 8; i++) set((int) Math.round(Math.cos(Math.PI * i / 4) * 11), 0, ARENA_Z + (int) Math.round(Math.sin(Math.PI * i / 4) * 11), rune());
        linked(layout.altar(), ModBlocks.RADIANT_ALTAR.get());
    }
}
