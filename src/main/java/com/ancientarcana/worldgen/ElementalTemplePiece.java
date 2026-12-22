package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.BrazierBlock;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.entity.ElementalConstruct;
import com.ancientarcana.entity.ThePrimordial;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModStructures;
import com.ancientarcana.worldgen.TempleLayout.Wing;
import com.ancientarcana.worldgen.TempleMaze.Cell;
import com.ancientarcana.worldgen.TempleMaze.Room;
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
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.ancientarcana.worldgen.TempleLayout.*;

/**
 * One part of the temple: entrance, hall, chamber of the boss or one of the wings. As with the tower,
 * {@link #postProcess} runs once per chunk, so blocks only depend on the stored seed and their position.
 */
public final class ElementalTemplePiece extends StructurePiece {
    private static final int ENTRANCE_PART = 0, HALL_PART = 1, ARENA_PART = 2, FIRST_WING = 3;
    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();

    private final TempleLayout layout;
    private final int part;

    @Nullable private TempleMaze maze;

    // Only valid during postProcess.
    private WorldGenLevel level;
    private BoundingBox box;
    private RandomSource random;

    private ElementalTemplePiece(TempleLayout layout, int part) {
        super(ModStructures.TEMPLE_PIECE.get(), 0, bounds(layout, part));
        this.layout = layout;
        this.part = part;
    }

    public ElementalTemplePiece(CompoundTag tag) {
        super(ModStructures.TEMPLE_PIECE.get(), tag);
        layout = new TempleLayout(new BlockPos(tag.getInt("HX"), tag.getInt("HY"), tag.getInt("HZ")), tag.getInt("Flights"), tag.getLong("TempleSeed"));
        part = tag.getInt("Part");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("HX", layout.hall().getX());
        tag.putInt("HY", layout.hall().getY());
        tag.putInt("HZ", layout.hall().getZ());
        tag.putInt("Flights", layout.flights());
        tag.putLong("TempleSeed", layout.seed());
        tag.putInt("Part", part);
    }

    public static List<ElementalTemplePiece> all(TempleLayout layout) {
        List<ElementalTemplePiece> pieces = new ArrayList<>();
        // The wings come last: they open their doors in the walls of the hall.
        for (int part = 0; part < FIRST_WING + WINGS.size(); part++) pieces.add(new ElementalTemplePiece(layout, part));
        return pieces;
    }

    public TempleLayout layout() { return layout; }
    public boolean isArena() { return part == ARENA_PART; }
    public boolean isEntrance() { return part == ENTRANCE_PART; }
    /** Whether a position is inside the walls, and not in the ground between the rooms of a wing. */
    boolean isRoom(BlockPos pos) {
        Wing wing = wing();
        if (wing == null) return true;
        BlockPos p = pos.subtract(layout.hall());
        int s = (p.getX() - wing.offset()) * wing.side().getStepX() + p.getZ() * wing.side().getStepZ();
        int d = p.getX() * wing.forward().getStepX() + p.getZ() * wing.forward().getStepZ() - HALL - 1;
        if (d >= MAZE_END) return Math.abs(s) < WALL_C;
        if (maze == null) maze = new TempleMaze(layout, wing.affinity());
        return maze.kind(new Cell(Math.floorDiv(s + 3, TempleMaze.CELL), Math.floorDiv(d, TempleMaze.CELL))) != '_';
    }

    /** The wing this piece is, if it is one. */
    @Nullable public Wing wing() { return part < FIRST_WING ? null : WINGS.get(part - FIRST_WING); }

    private static BoundingBox bounds(TempleLayout layout, int part) {
        int top = layout.flights() * FLIGHT;
        BlockPos a, b;
        switch (part) {
            case ENTRANCE_PART -> {
                a = new BlockPos(-6, 0, SHAFT - 6);
                b = new BlockPos(6, top + 6, SHAFT + 6);
            }
            case HALL_PART -> {
                a = new BlockPos(-HALL - 1, -1, -HALL - 1);
                b = new BlockPos(HALL + 1, HALL_HEIGHT + 1, HALL + 1);
            }
            case ARENA_PART -> {
                a = new BlockPos(-ARENA_RADIUS - 2, ARENA_FLOOR - 1, -ARENA_RADIUS - 2);
                b = new BlockPos(ARENA_RADIUS + 2, -1, SHAFT + 4);
            }
            default -> {
                Wing wing = WINGS.get(part - FIRST_WING);
                boolean air = wing.affinity() == Affinity.AIR;
                a = wing.at(-MAZE_LEFT, air ? PIT - 1 : -1, 0);
                b = wing.at(air ? MAZE_LEFT : MAZE_RIGHT, air ? 15 : 13, ROOM_C_END);
            }
        }
        return BoundingBox.fromCorners(layout.hall().offset(a), layout.hall().offset(b));
    }

    // ------------------------------------------------------------------ primitives, all relative to the hall

    private interface Painter {
        BlockState at(int x, int y, int z);
    }

    private void put(BlockPos p, BlockState state) {
        BlockPos pos = layout.hall().offset(p);
        if (box.isInside(pos)) level.setBlock(pos, state, 2);
    }

    private void put(int x, int y, int z, BlockState state) { put(new BlockPos(x, y, z), state); }

    /** Fills the cuboid between two corners, visiting only the chunk being generated. A null state leaves the block alone. */
    private void fill(BlockPos a, BlockPos b, Painter painter) {
        BlockPos hall = layout.hall();
        int x0 = Math.max(Math.min(a.getX(), b.getX()), box.minX() - hall.getX()), x1 = Math.min(Math.max(a.getX(), b.getX()), box.maxX() - hall.getX());
        int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.max(Math.min(a.getZ(), b.getZ()), box.minZ() - hall.getZ()), z1 = Math.min(Math.max(a.getZ(), b.getZ()), box.maxZ() - hall.getZ());
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
            BlockState state = painter.at(x, y, z);
            if (state != null) put(x, y, z, state);
        }
    }

    private void fill(BlockPos a, BlockPos b, BlockState state) { fill(a, b, (x, y, z) -> state); }

    private static BlockPos p(int x, int y, int z) { return new BlockPos(x, y, z); }

    /** Worn masonry of the whole temple. */
    private BlockState masonry(int x, int y, int z) {
        float n = layout.noise(x, y, z, 1);
        return (n < 0.62f ? ModBlocks.ARCANE_BRICKS : n < 0.84f ? ModBlocks.CRACKED_ARCANE_BRICKS : ModBlocks.ARCANE_STONE).get().defaultBlockState();
    }

    private static BlockState tiles() { return ModBlocks.ARCANE_TILES.get().defaultBlockState(); }
    private static BlockState primordial() { return ModBlocks.PRIMORDIAL_STONE.get().defaultBlockState(); }
    private static BlockState rune(Affinity affinity) { return ModBlocks.RUNES.get(affinity).get().defaultBlockState(); }
    private static BlockState brazier(Affinity affinity) { return ModBlocks.ELEMENTAL_BRAZIER.get().defaultBlockState().setValue(BrazierBlock.AFFINITY, affinity); }

    private void mob(EntityType<? extends Mob> type, BlockPos at, Affinity affinity) {
        BlockPos pos = layout.hall().offset(at);
        if (!box.isInside(pos)) return;
        Mob mob = type.create(level.getLevel());
        if (mob == null) return;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextInt(360), 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
        if (mob instanceof ElementalConstruct construct) construct.setAffinity(affinity);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
    }

    private void boss(Affinity affinity) {
        BlockPos throne = layout.throne();
        if (!box.isInside(throne)) return;
        ThePrimordial boss = ModEntities.PRIMORDIAL.get().create(level.getLevel());
        if (boss == null) return;
        boss.settle(throne);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(throne), MobSpawnType.STRUCTURE, null, null);
        boss.setAffinity(affinity);
        level.addFreshEntityWithPassengers(boss);
    }

    private void chest(BlockPos at, Direction facing, String loot) {
        createChest(level, box, random, layout.hall().offset(at), loot(loot), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
    }

    public static ResourceLocation loot(String name) { return AncientArcana.id("chests/elemental_temple/" + name); }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.box = box;
        this.random = random;
        switch (part) {
            case ENTRANCE_PART -> entrance();
            case HALL_PART -> hall();
            case ARENA_PART -> arena();
            default -> new WingBuilder(WINGS.get(part - FIRST_WING)).build();
        }
        this.level = null;
        this.random = null;
    }

    // ------------------------------------------------------------------ staircases and entrance

    /**
     * Square staircase around a solid core, two blocks wide, in a 7x7 shaft centered on (0, SHAFT). It starts in the
     * north-east corner, and since a turn rises 12 blocks there is always room to walk and jump.
     */
    private void staircase(int bottom, int flights, int ceiling, Painter wall) {
        fill(p(-4, bottom, SHAFT - 4), p(4, ceiling, SHAFT + 4), (x, y, z) -> {
            int r = Math.max(Math.abs(x), Math.abs(z - SHAFT));
            return y == bottom || y == ceiling || r == 4 || r <= 1 && y <= bottom + flights * FLIGHT ? wall.at(x, y, z) : AIR;
        });
        for (int flight = 0; flight < flights; flight++) {
            int side = (flight + 1) % 4, base = bottom + flight * FLIGHT;
            Direction up = Direction.from2DDataValue(side + 3); // side 0 climbs east, then south, west and north
            for (int along = -3; along <= 1; along++) {
                for (int across = -3; across <= -2; across++) {
                    int x = along, z = across;
                    for (int turn = 0; turn < side; turn++) {
                        int old = x;
                        x = -z;
                        z = old;
                    }
                    boolean corner = along < -1;
                    put(x, corner ? base : base + along + 2, SHAFT + z, corner ? tiles() : Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, up));
                }
            }
        }
    }

    /** Corner in which a staircase with this many flights ends, as signs of x and z. */
    private static int[] lastCorner(int flights) { return new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}[(flights + 1) % 4]; }

    private void entrance() {
        int top = layout.flights() * FLIGHT;
        int[] corner = lastCorner(layout.flights());
        // Clear the ground above, then lay the floor of the ruin and its foundations.
        fill(p(-5, top + 1, SHAFT - 5), p(5, top + 5, SHAFT + 5), Blocks.AIR.defaultBlockState());
        staircase(0, layout.flights(), top + 1, this::masonry);
        fill(p(-5, top, SHAFT - 5), p(5, top + 1, SHAFT + 5), (x, y, z) -> {
            int dz = z - SHAFT, r = Math.max(Math.abs(x), Math.abs(dz));
            boolean landing = x * corner[0] >= 2 && x * corner[0] <= 3 && dz * corner[1] >= 2 && dz * corner[1] <= 3;
            if (y == top) return r >= 4 || r <= 1 ? masonry(x, y, z) : landing ? tiles() : null; // null: the last step
            // A low parapet around the hole, open where the stairs arrive.
            boolean open = x * corner[0] >= 2 && dz * corner[1] >= 2 || layout.noise(x, 0, dz, 20) < 0.15f;
            return r == 4 && !open || r == 0 ? masonry(x, y, z) : Blocks.AIR.defaultBlockState();
        });
        for (int x = -5; x <= 5; x++) for (int z = SHAFT - 5; z <= SHAFT + 5; z++) if (Math.max(Math.abs(x), Math.abs(z - SHAFT)) == 5) foundation(x, top - 1, z);
        // Broken pillars; two of them still keep a rune.
        int i = 0;
        for (int[] c : new int[][]{{-5, -5}, {5, -5}, {5, 5}, {-5, 5}}) {
            int height = 1 + (int) (layout.noise(c[0], 0, c[1], 21) * 5);
            for (int y = 1; y <= height; y++) put(c[0], top + y, SHAFT + c[1], masonry(c[0], top + y, c[1]));
            if (i++ % 2 == 0) put(c[0], top + 1, SHAFT + c[1], rune(Affinity.byIndex((int) (layout.noise(c[0], 1, c[1], 22) * 5))));
        }
        put(0, top + 2, SHAFT, rune(Affinity.byIndex((int) Math.floorMod(layout.seed(), 5L))));
        fill(p(-1, 1, SHAFT - 5), p(1, 3, SHAFT - 4), AIR);
        put(-2, 2, SHAFT + 4, rune(Affinity.LIGHTNING));
        for (int y = 5; y < top - 1; y += 6) put(0, y, SHAFT - 1, rune(Affinity.byIndex(y / 6)));
    }

    private void foundation(int x, int y, int z) {
        BlockPos.MutableBlockPos pos = layout.hall().offset(x, y, z).mutable();
        for (int i = 0; i < 12 && box.isInside(pos); i++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            if (!isReplaceableByStructures(state) && !state.canBeReplaced() && !state.is(BlockTags.LEAVES)) return;
            level.setBlock(pos, masonry(x, pos.getY(), z), 2);
        }
    }

    // ------------------------------------------------------------------ hall

    private void hall() {
        int wall = HALL + 1;
        fill(p(-wall, -1, -wall), p(wall, HALL_HEIGHT + 1, wall), (x, y, z) -> {
            if (y == -1) return Math.abs(x) <= 1 && z >= -2 && z <= 5 ? null : masonry(x, y, z); // the stairs of the chamber pass there
            boolean shell = Math.abs(x) == wall || Math.abs(z) == wall || y == HALL_HEIGHT + 1;
            if (shell) return masonry(x, y, z);
            if (y > 0) return AIR;
            double r = Math.sqrt(x * x + z * z);
            return r < 9.5 && r > 8.5 ? primordial() : layout.noise(x, y, z, 2) < 0.12f ? masonry(x, y, z) : tiles();
        });
        // Pillars, some of them broken
        for (int x : new int[]{-13, -7, 7, 13}) for (int z : new int[]{-13, 13}) pillar(x, z);
        for (int x : new int[]{-13, 13}) for (int z : new int[]{-6, 6}) pillar(x, z);
        // The five symbols around the closed gate
        for (Affinity affinity : Affinity.values()) {
            BlockPos symbol = layout.symbol(affinity).subtract(layout.hall());
            put(symbol.below(2), primordial());
            put(symbol.below(), rune(affinity));
        }
        for (BlockPos gate : layout.gate()) put(gate.subtract(layout.hall()), primordial());
        // Way to the entrance
        fill(p(-1, 1, wall), p(1, 3, wall), AIR);
        for (int[] c : new int[][]{{-18, -18}, {18, -18}, {-9, 18}, {9, 18}, {-10, -10}, {10, -10}, {-10, 10}, {10, 10}}) {
            put(c[0], 1, c[1], tiles());
            put(c[0], 2, c[1], brazier(Affinity.byIndex((int) (layout.noise(c[0], 0, c[1], 3) * 5))));
        }
    }

    private void pillar(int x, int z) {
        boolean broken = layout.noise(x, 0, z, 4) < 0.25f;
        int height = broken ? 3 + (int) (layout.noise(x, 1, z, 4) * 5) : HALL_HEIGHT;
        fill(p(x, 1, z), p(x + 1, height, z + 1), this::masonry);
    }

    // ------------------------------------------------------------------ chamber of the boss

    private void arena() {
        // Stairs under the gate, a passage south and a second shaft down to the chamber
        fill(p(-2, PASSAGE - 1, -3), p(2, -1, SHAFT - 4), (x, y, z) -> {
            int step = Math.max(PASSAGE, -2 - z);
            if (z == -3 || Math.abs(x) == 2) return y <= step + 5 ? primordial() : null;
            if (y < step) return primordial();
            if (y == step) return z < 6 && step < 0 && step > PASSAGE ? Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH) : z == -2 ? AIR : tiles();
            if (y <= step + 4) return AIR;
            return y == step + 5 ? primordial() : null;
        });
        staircase(ARENA_FLOOR, (PASSAGE - ARENA_FLOOR) / FLIGHT, -2, (x, y, z) -> primordial());
        // Landing that joins the last corner (south-west) to the passage on the north side
        fill(p(-3, PASSAGE, SHAFT - 3), p(-2, PASSAGE, SHAFT + 3), tiles());
        fill(p(-3, PASSAGE, SHAFT - 3), p(1, PASSAGE, SHAFT - 2), tiles());
        fill(p(-1, PASSAGE + 1, SHAFT - 4), p(1, PASSAGE + 4, SHAFT - 4), AIR);

        int edge = ARENA_RADIUS + 2;
        fill(p(-edge, ARENA_FLOOR - 1, -edge), p(edge, PASSAGE - 2, edge), (x, y, z) -> {
            double r = Math.sqrt(x * x + z * z);
            if (r > edge + 0.5) return null;
            int up = y - ARENA_FLOOR;
            if (up <= 0) {
                boolean ring = Math.abs(r - 5) < 0.5 || Math.abs(r - 12) < 0.5;
                return up == 0 && ring ? tiles() : primordial();
            }
            double dome = r > ARENA_RADIUS ? 0 : 6 + 9 * Math.sqrt(1 - r * r / ((ARENA_RADIUS + 0.5) * (ARENA_RADIUS + 0.5)));
            return up <= dome ? AIR : layout.noise(x, y, z, 5) < 0.3f ? masonry(x, y, z) : primordial();
        });
        fill(p(-1, ARENA_FLOOR + 1, ARENA_RADIUS - 1), p(1, ARENA_FLOOR + 3, SHAFT - 4), AIR);
        fill(p(-1, ARENA_FLOOR, ARENA_RADIUS), p(1, ARENA_FLOOR, SHAFT - 4), tiles());
        for (Affinity affinity : Affinity.values()) {
            double angle = Math.PI * 2 * affinity.ordinal() / 5 - Math.PI / 2; // none in front of the door
            int x = (int) Math.round(Math.cos(angle) * 14), z = (int) Math.round(Math.sin(angle) * 14);
            for (int y = 1; y <= 5; y++) put(x, ARENA_FLOOR + y, z, y == 2 || y == 4 ? rune(affinity) : primordial());
            put(x, ARENA_FLOOR + 6, z, brazier(affinity));
            put((int) Math.round(Math.cos(angle) * 5), ARENA_FLOOR, (int) Math.round(Math.sin(angle) * 5), rune(affinity));
        }
        // Runes on the wall, so that the edge of the chamber can be seen; the sixth place is the door.
        for (int i = 0; i < 10; i++) {
            if (i == 5) continue;
            double angle = Math.PI * 2 * i / 10 - Math.PI / 2;
            put((int) Math.round(Math.cos(angle) * 18.4), ARENA_FLOOR + 3, (int) Math.round(Math.sin(angle) * 18.4), rune(Affinity.byIndex(i / 2)));
        }
        boss(Affinity.byIndex((int) Math.floorMod(layout.seed(), 5L)));
    }

    // ------------------------------------------------------------------ wings

    /** Builds one wing in its local coordinates: s sideways, y up, d forward. */
    private final class WingBuilder {
        /** Vertical gaps of the bridges in the air wing are never wider than a plain jump. */
        private static final float BROKEN = 0.6f;
        private final Wing wing;
        private final Affinity affinity;
        private final TempleMaze maze;
        /** Cells whose center is taken by something. */
        private final List<Cell> taken = new ArrayList<>(List.of(TempleMaze.ENTRY, TempleMaze.EXIT));

        WingBuilder(Wing wing) {
            this.wing = wing;
            this.affinity = wing.affinity();
            if (ElementalTemplePiece.this.maze == null) ElementalTemplePiece.this.maze = new TempleMaze(layout, affinity);
            this.maze = ElementalTemplePiece.this.maze;
        }

        private void set(int s, int y, int d, BlockState state) { put(wing.at(s, y, d), state); }
        private void area(int s0, int y0, int d0, int s1, int y1, int d1, Painter painter) { fill(wing.at(s0, y0, d0), wing.at(s1, y1, d1), painter); }
        private void area(int s0, int y0, int d0, int s1, int y1, int d1, BlockState state) { fill(wing.at(s0, y0, d0), wing.at(s1, y1, d1), state); }

        /** Position seen from a cell: {@code out} blocks from its center toward a side and {@code across} along the wall. */
        private void set(Cell cell, int side, int out, int across, int y, BlockState state) {
            int sign = side % 2 == 0 ? 1 : -1;
            if (side < TempleMaze.AHEAD) set(cell.s() + sign * out, y, cell.d() + across, state);
            else set(cell.s() + across, y, cell.d() + sign * out, state);
        }

        private Direction direction(int side) {
            Direction positive = side < TempleMaze.AHEAD ? wing.side() : wing.forward();
            return side % 2 == 0 ? positive : positive.getOpposite();
        }

        private float noise(Cell cell, int salt) { return layout.noise(cell.c(), part, cell.r(), salt); }

        void build() {
            // Walls first: neighbours share them, and the ceilings are not equally high.
            for (Room room : maze.rooms()) shell(room);
            for (Room room : maze.rooms()) hollow(room);
            corridor(MAZE_END, ROOM_C);
            room(WALL_C, ROOM_C, ROOM_C_END, 0, 8);
            area(-2, 1, ROOM_C, 2, 4, ROOM_C, AIR);
            area(-2, 0, 0, 2, 0, 0, this::floor);
            area(-2, 1, 0, 2, 4, 0, AIR);
            // Seen from the hall, the runes tell where each door leads.
            for (int s : new int[]{-3, 3}) for (int y : new int[]{1, 3}) set(s, y, 0, rune(affinity));
            set(0, 5, 0, rune(affinity));

            for (Room room : maze.rooms()) {
                if (pit(room)) bridges(room);
                else if (room.chamber()) chamber(room);
                else if (room.kind() == '.') passage(room);
            }
            for (Cell cell : maze.cells()) {
                for (int side : new int[]{TempleMaze.RIGHT, TempleMaze.AHEAD}) if (maze.open(cell, side)) door(cell, side);
            }
            for (Room room : maze.rooms()) runes(room);
            for (Room room : maze.rooms()) {
                if (room.kind() == 's') secretRoom(room.from());
                if (room.kind() == 't') treasureRoom(room.from());
            }
            sealRoom();
            chests();
            creatures();
        }

        // --- shells

        /** The chambers of the air wing have no floor, only bridges. */
        private boolean pit(Room room) { return affinity == Affinity.AIR && room.chamber(); }

        private int ceiling(Room room) {
            if (room.kind() == 's' || room.kind() == 't') return 5;
            int higher = room.chamber() ? room.kind() % 2 * 2 : 0;
            return higher + switch (affinity) {
                case FIRE -> room.chamber() ? 9 : 6;
                case ICE -> room.chamber() ? 8 : 6;
                case AIR -> room.chamber() ? 13 : 7;
                case EARTH -> room.chamber() ? 7 : 5;
                case LIGHTNING -> room.chamber() ? 10 : 6;
            };
        }

        private void shell(Room room) {
            boolean plain = room.kind() == 's' || room.kind() == 't';
            area(room.from().s() - 3, (pit(room) ? PIT : 0) - 1, room.from().d() - 3, room.to().s() + 3, ceiling(room), room.to().d() + 3, (x, y, z) -> {
                // The first wall is that of the hall, as far as it goes.
                if (Math.max(Math.abs(x), Math.abs(z)) == HALL + 1 && y >= -1) return null;
                return plain ? masonry(x, y, z) : wall(x, y, z);
            });
        }

        private void hollow(Room room) {
            int s0 = room.from().s() - 2, d0 = room.from().d() - 2, s1 = room.to().s() + 2, d1 = room.to().d() + 2, floor = pit(room) ? PIT : 0;
            area(s0, floor, d0, s1, floor, d1, this::floor);
            area(s0, floor + 1, d0, s1, ceiling(room) - 1, d1, AIR);
        }

        private void door(Cell cell, int side) {
            Cell next = cell.next(side);
            char a = maze.kind(cell), b = maze.kind(next);
            if (a == 's' || b == 's') {
                // Closed by cracked bricks under a rune
                for (int y = 1; y <= 2; y++) set(cell, side, 3, 0, y, ModBlocks.CRACKED_ARCANE_BRICKS.get().defaultBlockState());
                set(cell, side, 3, 0, 3, rune(affinity));
                return;
            }
            if (a == 't' || b == 't') {
                for (int y = 1; y <= 2; y++) set(cell, side, 3, 0, y, AIR);
                return;
            }
            // Some passages widen into each other, which hides the grid.
            boolean wide = a == '.' && b == '.' && layout.noise(cell.c(), side, cell.r(), 30 + part) < 0.45f;
            int reach = wide ? 2 : 1, height = affinity == Affinity.EARTH || !wide && noise(cell, 31) < 0.5f ? 3 : 4;
            for (int across = -reach; across <= reach; across++) {
                BlockPos at = side == TempleMaze.RIGHT ? wing.at(cell.s() + 3, 0, cell.d() + across) : wing.at(cell.s() + across, 0, cell.d() + 3);
                put(at, floor(at.getX(), 0, at.getZ()));
                for (int y = 1; y <= height; y++) put(at.above(y), AIR);
            }
        }

        /** They light the closed walls: all of those of a chamber, one in each passage. */
        private void runes(Room room) {
            if (room.kind() == 's' || room.kind() == 't') return;
            for (Cell cell : room.cells()) {
                int first = (int) (noise(cell, 32) * 4);
                for (int i = 0; i < 4; i++) {
                    int side = (first + i) % 4;
                    if (maze.open(cell, side) || maze.joined(cell, side) || cell.r() == 0 && side == TempleMaze.BACK || cell.equals(TempleMaze.EXIT) && side == TempleMaze.AHEAD) continue;
                    set(cell, side, 3, 0, 3, rune(affinity));
                    if (pit(room)) set(cell, side, 3, 0, PIT + 3, rune(affinity));
                    if (!room.chamber()) break;
                }
            }
        }

        /** Wall in which patches of the theme show through the masonry. */
        private BlockState wall(int x, int y, int z) {
            if (layout.noise(x >> 1, y >> 1, z >> 1, 6) > 0.45f) return masonry(x, y, z);
            float n = layout.noise(x, y, z, 7);
            return (switch (affinity) {
                case FIRE -> n < 0.4f ? Blocks.BLACKSTONE : n < 0.8f ? Blocks.POLISHED_BASALT : Blocks.MAGMA_BLOCK;
                case ICE -> n < 0.5f ? Blocks.PACKED_ICE : n < 0.7f ? Blocks.BLUE_ICE : Blocks.CALCITE;
                case AIR -> n < 0.5f ? Blocks.SMOOTH_QUARTZ : n < 0.85f ? Blocks.QUARTZ_BRICKS : Blocks.WHITE_STAINED_GLASS;
                case EARTH -> n < 0.35f ? Blocks.DEEPSLATE : n < 0.6f ? Blocks.TUFF : n < 0.8f ? Blocks.STONE : Blocks.MOSS_BLOCK;
                case LIGHTNING -> n < 0.5f ? Blocks.WAXED_CUT_COPPER : n < 0.8f ? Blocks.WAXED_EXPOSED_CUT_COPPER : Blocks.WAXED_OXIDIZED_CUT_COPPER;
            }).defaultBlockState();
        }

        private BlockState floor(int x, int y, int z) {
            float n = layout.noise(x, y, z, 8);
            if (n < 0.35f) return tiles();
            return (switch (affinity) {
                case FIRE -> n < 0.45f ? Blocks.MAGMA_BLOCK : n < 0.75f ? Blocks.SMOOTH_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS;
                case ICE -> n < 0.7f ? Blocks.SNOW_BLOCK : n < 0.9f ? Blocks.PACKED_ICE : Blocks.CALCITE;
                case AIR -> n < 0.8f ? Blocks.SMOOTH_QUARTZ : Blocks.QUARTZ_BRICKS;
                case EARTH -> n < 0.6f ? Blocks.MOSS_BLOCK : n < 0.8f ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF;
                case LIGHTNING -> n < 0.8f ? Blocks.WAXED_CUT_COPPER : Blocks.WAXED_WEATHERED_CUT_COPPER;
            }).defaultBlockState();
        }

        /** Closed box; wall, ceiling and the two ends are where the blocks of the shell go. */
        private void room(int wall, int from, int to, int floor, int ceiling) {
            area(-wall, floor - 1, from, wall, ceiling, to, this::wall);
            area(-wall + 1, floor, from + 1, wall - 1, floor, to - 1, this::floor);
            area(-wall + 1, floor + 1, from + 1, wall - 1, ceiling - 1, to - 1, AIR);
            for (int d = from + 3; d < to; d += 6) for (int s : new int[]{-wall, wall}) set(s, 3, d, rune(affinity));
        }

        private void corridor(int from, int to) {
            area(-3, -1, from, 3, 5, to, this::wall);
            area(-2, 0, from, 2, 0, to, this::floor);
            area(-2, 1, from, 2, 4, to, AIR);
        }

        // --- themes. Lanes three blocks wide through the centers of the cells always stay clear.

        private void passage(Room room) {
            Cell cell = room.from();
            int top = ceiling(room) - 1;
            for (int cs = -2; cs <= 2; cs += 4) for (int cd = -2; cd <= 2; cd += 4) {
                int s = cell.s() + cs, d = cell.d() + cd;
                float n = layout.noise(s, part, d, 33);
                switch (affinity) {
                    case FIRE -> {
                        if (n < 0.25f) set(s, 0, d, Blocks.LAVA.defaultBlockState());
                        else if (n < 0.5f) column(s, d, 1 + (int) (n * 16 - 4), Blocks.BASALT.defaultBlockState());
                    }
                    // Rounded corners: a cave of ice
                    case ICE -> { if (n < 0.75f) column(s, d, n < 0.55f ? top : 2, (n < 0.2f ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState()); }
                    case AIR -> { if (n < 0.3f) column(s, d, top, Blocks.QUARTZ_PILLAR.defaultBlockState()); }
                    case EARTH -> {
                        if (n < 0.1f) {
                            set(s, 1, d, Blocks.AMETHYST_BLOCK.defaultBlockState());
                            set(s, 2, d, Blocks.AMETHYST_CLUSTER.defaultBlockState());
                        } else if (n < 0.55f) column(s, d, 1 + (int) (n * 6), (n < 0.3f ? Blocks.TUFF : Blocks.DRIPSTONE_BLOCK).defaultBlockState());
                    }
                    case LIGHTNING -> {
                        if (n < 0.25f) {
                            column(s, d, 2, Blocks.WAXED_COPPER_BLOCK.defaultBlockState());
                            set(s, 3, d, Blocks.LIGHTNING_ROD.defaultBlockState());
                        }
                    }
                }
            }
            if (affinity == Affinity.LIGHTNING && noise(cell, 34) < 0.35f) lamp(cell, top + 1);
            if (affinity == Affinity.EARTH) roots(room);
        }

        private void column(int s, int d, int height, BlockState state) { for (int y = 1; y <= height; y++) set(s, y, d, state); }
        private void lamp(Cell cell, int y) { set(cell.s(), y, cell.d(), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true)); }

        private void roots(Room room) {
            int ceiling = ceiling(room);
            for (int s = room.from().s() - 2; s <= room.to().s() + 2; s++) for (int d = room.from().d() - 2; d <= room.to().d() + 2; d++) {
                if (layout.noise(s, d, part, 16) >= 0.12f) continue;
                set(s, ceiling, d, Blocks.ROOTED_DIRT.defaultBlockState());
                set(s, ceiling - 1, d, Blocks.HANGING_ROOTS.defaultBlockState());
            }
        }

        /** Something stands wherever four cells of the chamber meet. */
        private void chamber(Room room) {
            int top = ceiling(room) - 1;
            for (int c = room.from().c(); c < room.to().c(); c++) for (int r = room.from().r(); r < room.to().r(); r++) {
                int s = c * TempleMaze.CELL + 3, d = r * TempleMaze.CELL + 6;
                float n = layout.noise(s, part, d, 35);
                if (n < 0.3f) {
                    set(s, 1, d, tiles());
                    set(s, 2, d, brazier(affinity));
                    continue;
                }
                switch (affinity) {
                    case FIRE -> {
                        area(s - 1, 0, d - 1, s + 1, 0, d + 1, Blocks.LAVA.defaultBlockState());
                        for (int y = 0; y <= (n < 0.65f ? top : 4); y++) set(s, y, d, Blocks.BASALT.defaultBlockState());
                    }
                    case ICE -> {
                        for (int x = s - 1; x <= s + 1; x++) for (int z = d - 1; z <= d + 1; z++) {
                            float ice = layout.noise(x, part, z, 36);
                            column(x, z, x == s && z == d ? top : (int) (ice * 6), (ice < 0.3f ? Blocks.BLUE_ICE : ice < 0.8f ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState());
                        }
                    }
                    case EARTH -> area(s - 1, 1, d - 1, s + 1, top, d + 1, (x, y, z) -> layout.noise(x, y, z, 15) < 0.35f ? Blocks.DEEPSLATE.defaultBlockState() : masonry(x, y, z));
                    case LIGHTNING -> {
                        area(s - 1, 1, d - 1, s + 1, 1, d + 1, tiles());
                        for (int y = 2; y <= 6; y++) set(s, y, d, Blocks.WAXED_COPPER_BLOCK.defaultBlockState());
                        set(s, 7, d, Blocks.LIGHTNING_ROD.defaultBlockState());
                    }
                    default -> {}
                }
            }
            if (affinity == Affinity.EARTH) roots(room);
            if (affinity != Affinity.LIGHTNING) return;
            for (Cell cell : room.cells()) lamp(cell, top + 1);
            // The great conductor, in the middle of the largest chambers
            if (room.to().c() - room.from().c() < 2 || room.to().r() - room.from().r() < 2) return;
            Cell middle = new Cell(room.from().c() + 1, room.from().r() + 1);
            taken.add(middle);
            for (int y = 1; y <= 8; y++) set(middle.s(), y, middle.d(), Blocks.WAXED_COPPER_BLOCK.defaultBlockState());
            set(middle.s(), 9, middle.d(), Blocks.LIGHTNING_ROD.defaultBlockState());
            for (int side = 0; side < 4; side++) for (int y : new int[]{4, 7}) set(middle, side, 1, 0, y, Blocks.AMETHYST_BLOCK.defaultBlockState());
        }

        /**
         * Platforms joined by bridges, many of them broken: two blocks are missing at most. Falling is not deadly, and
         * there is a ladder under every door, so whoever falls comes out somewhere, though maybe not where they meant.
         */
        private void bridges(Room room) {
            BlockState quartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
            for (Cell cell : room.cells()) {
                area(cell.s() - 1, 0, cell.d() - 1, cell.s() + 1, 0, cell.d() + 1, quartz);
                for (int y = 1; y < ceiling(room); y++) set(cell.s() + 1, y, cell.d() + 1, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
                for (int side = 0; side < 4; side++) {
                    if (maze.joined(cell, side) && side % 2 == 0) {
                        boolean broken = layout.noise(cell.c(), side, cell.r(), 37) < BROKEN;
                        for (int out = broken ? 4 : 2; out <= 4; out++) for (int across = -1; across <= 1; across++) set(cell, side, out, across, 0, floor(cell.s() + out, side, cell.d() + across));
                    } else if (maze.open(cell, side)) {
                        for (int across = -1; across <= 1; across++) for (int y = PIT + 1; y <= 0; y++) set(cell, side, 2, across, y, y == 0 ? quartz : wall(cell.s() + across, y, cell.d() + side));
                        // Each side uses another corner of the cell.
                        int corner = side == TempleMaze.RIGHT || side == TempleMaze.BACK ? 1 : -1;
                        Direction facing = side < TempleMaze.AHEAD ? wing.forward() : wing.side();
                        for (int y = PIT + 1; y <= 0; y++) set(cell, side, 2, 2 * corner, y, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, corner > 0 ? facing : facing.getOpposite()));
                    }
                }
            }
        }

        // --- rooms with a purpose

        private void sealRoom() {
            area(-2, 0, SEAL_AT - 2, 2, 0, SEAL_AT + 2, primordial());
            set(0, 1, SEAL_AT, primordial());
            set(0, 2, SEAL_AT, ModBlocks.SEALS.get(affinity).get().defaultBlockState());
            for (int s : new int[]{-4, 4}) for (int d : new int[]{62, 68}) {
                set(s, 1, d, tiles());
                set(s, 2, d, brazier(affinity));
            }
            for (int s : new int[]{-2, 0, 2}) set(s, 4, ROOM_C_END, rune(affinity));
            ElementalTemplePiece.this.chest(wing.at(-5, 1, 70), wing.forward().getOpposite(), affinity.getSerializedName());
        }

        /** Side with the only door of a cell. */
        private int entrance(Cell cell) {
            for (int side = 0; side < 4; side++) if (maze.open(cell, side)) return side;
            throw new IllegalStateException("Closed cell");
        }

        private void secretRoom(Cell cell) {
            int door = entrance(cell);
            set(cell, door ^ 1, 3, 0, 3, rune(affinity));
            chest(cell, door ^ 1, 0, "secret_" + affinity.getSerializedName());
        }

        private void treasureRoom(Cell cell) {
            int back = entrance(cell) ^ 1;
            for (int across = -2; across <= 2; across += 4) {
                set(cell, back, 2, across, 1, tiles());
                set(cell, back, 2, across, 2, brazier(affinity));
            }
            for (int across : new int[]{-1, 1}) chest(cell, back, across, "treasure_" + affinity.getSerializedName());
        }

        /** Against the wall on one side of a cell. */
        private void chest(Cell cell, int side, int across, String loot) {
            int sign = side % 2 == 0 ? 2 : -2;
            BlockPos at = side < TempleMaze.AHEAD ? wing.at(cell.s() + sign, 1, cell.d() + across) : wing.at(cell.s() + across, 1, cell.d() + sign);
            ElementalTemplePiece.this.chest(at, direction(side).getOpposite(), loot);
        }

        /** Rewards wait at the dead ends first, and then anywhere off the way. */
        private void chests() {
            List<Cell> cells = new ArrayList<>();
            for (Room room : maze.rooms()) if (room.kind() == '.' && !taken.contains(room.from()) && doors(room.from()) < 4) cells.add(room.from());
            cells.sort(Comparator.comparingInt(this::doors).thenComparing(cell -> noise(cell, 38)));
            for (Cell cell : cells.subList(0, 3)) {
                taken.add(cell);
                int side = entrance(cell) ^ 1;
                while (maze.open(cell, side)) side = (side + 1) % 4;
                chest(cell, side, 0, affinity.getSerializedName());
            }
            for (Room room : maze.rooms()) {
                if (!pit(room)) continue;
                ElementalTemplePiece.this.chest(wing.at(room.from().s(), PIT + 1, room.from().d()), wing.forward(), affinity.getSerializedName());
                return;
            }
        }

        private int doors(Cell cell) {
            int doors = 0;
            for (int side = 0; side < 4; side++) if (maze.open(cell, side)) doors++;
            return doors;
        }

        /** The first inhabitants; later ones come as {@link TempleSpawns} says. */
        private void creatures() {
            List<Cell> passages = new ArrayList<>(), chambers = new ArrayList<>();
            for (Room room : maze.rooms()) {
                if (room.kind() != '.' && !room.chamber()) continue;
                for (Cell cell : room.cells()) if (!taken.contains(cell)) (room.chamber() ? chambers : passages).add(cell);
            }
            passages.sort(Comparator.comparing(cell -> noise(cell, 39)));
            chambers.sort(Comparator.comparing(cell -> noise(cell, 39)));
            EntityType<? extends Mob> wisp = ModEntities.WISPS.get(affinity).get();
            for (Cell cell : passages.subList(0, 3)) mob(wisp, wing.at(cell.s(), 2, cell.d()), affinity);
            for (Cell cell : chambers.subList(0, 2)) mob(wisp, wing.at(cell.s(), 3, cell.d()), affinity);
            boolean earth = affinity == Affinity.EARTH;
            EntityType<? extends Mob> guard = earth ? ModEntities.GOLEM.get() : ModEntities.GUARDIAN.get();
            for (Cell cell : chambers.subList(2, earth ? 3 : 4)) mob(guard, wing.at(cell.s(), 1, cell.d()), affinity);
            mob(guard, wing.at(0, 1, 63), affinity);
        }
    }
}
