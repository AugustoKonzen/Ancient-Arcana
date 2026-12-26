package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.SarcophagusBlock;
import com.ancientarcana.block.SarcophagusBlockEntity;
import com.ancientarcana.block.SoulBrazierBlock;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModStructures;
import com.ancientarcana.worldgen.CryptLayout.Flight;
import com.ancientarcana.worldgen.CryptLayout.Region;
import com.ancientarcana.worldgen.CryptLayout.Room;
import com.ancientarcana.worldgen.CryptLayout.Rotunda;
import com.ancientarcana.worldgen.CryptLayout.Space;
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
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.common.world.PieceBeardifierModifier;

import java.util.Arrays;
import java.util.List;

import static com.ancientarcana.worldgen.CryptLayout.*;

/**
 * The Forgotten Crypt in two parts: what lies under the ground, and the mausoleum with its graves. As in the other dungeons,
 * {@link #postProcess} runs once per chunk, so blocks only depend on the stored layout and on their position.
 */
public final class CryptPiece extends StructurePiece implements PieceBeardifierModifier {
    /** In the order in which they are built. */
    public enum Part {
        UNDERGROUND(-REACH, DEEPEST, NORTH, REACH, -1, SOUTH), MAUSOLEUM(-24, 0, 20, 24, CryptPiece.TOP, 62);

        private final int[] box;
        Part(int... box) { this.box = box; }
    }

    /** Highest block above the surface. */
    static final int TOP = 13;
    /** How far trees reach out of their chunk. */
    private static final int OVERHANG = 7;
    /** Walls of the mausoleum. */
    private static final int WALL = 7, BACK = 27, FRONT = 45;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final CryptLayout layout;
    private final Part part;

    // Only valid during postProcess.
    private WorldGenLevel level;
    private BoundingBox box;
    private RandomSource random;
    /** The chunk being generated, in local coordinates. */
    private int minX, maxX, minZ, maxZ;

    private CryptPiece(CryptLayout layout, Part part) {
        super(ModStructures.CRYPT_PIECE.get(), 0, BoundingBox.fromCorners(layout.at(part.box[0], part.box[1], part.box[2]), layout.at(part.box[3], part.box[4], part.box[5])));
        this.layout = layout;
        this.part = part;
    }

    public CryptPiece(CompoundTag tag) {
        super(ModStructures.CRYPT_PIECE.get(), tag);
        layout = CryptLayout.load(tag.getCompound("Layout"));
        part = Part.valueOf(tag.getString("Part"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.put("Layout", layout.save());
        tag.putString("Part", part.name());
    }

    public static List<CryptPiece> all(CryptLayout layout) { return Arrays.stream(Part.values()).map(p -> new CryptPiece(layout, p)).toList(); }

    public CryptLayout layout() { return layout; }
    public Part part() { return part; }

    /** Only the ground around the mausoleum is levelled; the rest is dug. */
    @Override public TerrainAdjustment getTerrainAdjustment() { return part == Part.MAUSOLEUM ? TerrainAdjustment.BEARD_THIN : TerrainAdjustment.NONE; }
    @Override public int getGroundLevelDelta() { return 0; }

    @Override
    public BoundingBox getBeardifierBox() {
        return part == Part.MAUSOLEUM ? BoundingBox.fromCorners(layout.at(-WALL - 1, 1, BACK - 1), layout.at(WALL + 1, TOP, FRONT + 5)) : getBoundingBox();
    }

    // ------------------------------------------------------------------ primitives

    private interface Painter {
        /** Null leaves the block alone. */
        BlockState at(int x, int y, int z);
    }

    private void set(int x, int y, int z, BlockState state) {
        BlockPos pos = layout.at(x, y, z);
        if (!box.isInside(pos)) return;
        level.setBlock(pos, state.rotate(layout.rotation()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        // Bars, walls and fences join their neighbors when the chunk is loaded.
        if ((state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock) && level.getChunk(pos) instanceof ProtoChunk chunk) chunk.markPosForPostprocessing(pos);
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

    private float noise(int x, int y, int z, int salt) { return layout.noise(x, y, z, salt); }

    private static BlockState bricks() { return ModBlocks.NECROTIC_BRICKS.get().defaultBlockState(); }
    private static BlockState cracked() { return ModBlocks.CRACKED_NECROTIC_BRICKS.get().defaultBlockState(); }
    private static BlockState stone() { return ModBlocks.NECROTIC_STONE.get().defaultBlockState(); }
    private static BlockState rune() { return ModBlocks.SOUL_RUNE.get().defaultBlockState(); }
    private static BlockState bone(Direction.Axis axis) { return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis); }
    private static BlockState stairs(Block block, Direction up) { return block.defaultBlockState().setValue(StairBlock.FACING, up); }

    private BlockState masonry(Region region, int x, int y, int z) {
        float n = noise(x, y, z, 1);
        if (n < 0.42f) return bricks();
        if (n < 0.58f) return cracked();
        if (n < 0.66f) return stone();
        Block other = switch (region) {
            case HALL -> n < 0.85f ? Blocks.DEEPSLATE_BRICKS : n < 0.94f ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.TUFF;
            case ARCHIVE -> n < 0.85f ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES;
            case OSSUARY -> n < 0.82f ? Blocks.BONE_BLOCK : n < 0.93f ? Blocks.BLACKSTONE : Blocks.TUFF;
            case CHAMBER -> n < 0.9f ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
        };
        return other.defaultBlockState();
    }

    private BlockState floor(Region region, int x, int y, int z) {
        float n = noise(x, y, z, 2);
        boolean even = (x + z & 1) == 0;
        return switch (region) {
            case HALL -> (n < 0.12f ? Blocks.COBBLED_DEEPSLATE : n < 0.2f ? Blocks.CRACKED_DEEPSLATE_TILES : even ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
            case ARCHIVE -> n < 0.1f ? cracked() : even ? stone() : Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case OSSUARY -> n < 0.3f ? Blocks.SOUL_SOIL.defaultBlockState() : n < 0.42f ? bone(n < 0.36f ? Direction.Axis.X : Direction.Axis.Z) : (n < 0.75f ? Blocks.BLACKSTONE : Blocks.TUFF).defaultBlockState();
            case CHAMBER -> n < 0.1f ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : even ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : stone();
        };
    }

    /** Hangs from the ceiling; {@code y} is the height of the light. */
    private void lantern(int x, int y, int z, int ceiling) {
        set(x, y, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int i = y + 1; i < ceiling; i++) set(x, i, z, Blocks.CHAIN);
    }

    private void brazier(int x, int y, int z) { set(x, y, z, ModBlocks.SOUL_BRAZIER.get().defaultBlockState().setValue(SoulBrazierBlock.LIT, true)); }

    private void candles(int x, int y, int z) {
        set(x, y, z, Blocks.PURPLE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + (int) (noise(x, y, z, 3) * 4)).setValue(CandleBlock.LIT, true));
    }

    private void column(int x, int y0, int y1, int z, Region region) {
        for (int y = y0; y <= y1; y++) set(x, y, z, y == y0 || y == y1 ? stone() : region == Region.OSSUARY ? bone(Direction.Axis.Y) : y - y0 == 2 ? rune() : masonry(region, x, y, z));
    }

    private void chest(int x, int y, int z, Direction facing, String loot) {
        createChest(level, box, random, layout.at(x, y, z), loot(loot), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, layout.rotation().rotate(facing)));
    }

    public static ResourceLocation loot(String name) { return AncientArcana.id("chests/forgotten_crypt/" + name); }

    /** A sarcophagus by the place of its head, and the direction of its feet. */
    private void sarcophagus(int x, int y, int z, Direction feet) { sarcophagus(ModBlocks.FUNERARY_SARCOPHAGUS.get(), x, y, z, feet); }

    private void sarcophagus(SarcophagusBlock block, int x, int y, int z, Direction feet) {
        BlockState head = block.defaultBlockState().setValue(SarcophagusBlock.FACING, feet);
        set(x, y, z, head);
        set(x + feet.getStepX(), y, z + feet.getStepZ(), head.setValue(SarcophagusBlock.HEAD, false));
    }

    /** One whose tenant is not at rest; it counts among the first inhabitants. */
    private void ambush(int x, int y, int z, Direction feet, EntityType<? extends Mob> type) {
        sarcophagus(x, y, z, feet);
        BlockPos pos = layout.at(x, y, z);
        if (box.isInside(pos) && noise(x, y, z, 4) < AAConfig.CRYPT_DENSITY.get() && level.getBlockEntity(pos) instanceof SarcophagusBlockEntity entity) entity.hide(type);
    }

    /** The first inhabitants; how many depends on the config. Later ones come as {@link CryptSpawns} says. */
    private void mob(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos pos = layout.at(x, y, z);
        if (!box.isInside(pos)) return;
        int count = (int) (AAConfig.CRYPT_DENSITY.get() + noise(x, y, z, 5));
        for (int i = 0; i < count; i++) {
            Mob mob = type.create(level.getLevel());
            if (mob == null) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextInt(360), 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
            mob.setPersistenceRequired();
            level.addFreshEntityWithPassengers(mob);
        }
    }

    private void soul(int x, int y, int z) { mob(ModEntities.RESTLESS_SOUL.get(), x, y, z); }
    private void knight(int x, int y, int z) { mob(ModEntities.CRYPT_KNIGHT.get(), x, y, z); }
    private void stalker(int x, int y, int z) { mob(ModEntities.GRAVE_STALKER.get(), x, y, z); }
    private void colossus(int x, int y, int z) { mob(ModEntities.BONE_COLOSSUS.get(), x, y, z); }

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
        if (part == Part.MAUSOLEUM) {
            mausoleum();
            graves();
            clearOvergrowth();
        } else {
            dig();
            chasm();
            hall();
            archive();
            ossuary();
            chamber();
        }
        this.level = null;
        this.random = null;
    }

    // ------------------------------------------------------------------ digging

    private void dig() {
        for (Space space : SPACES) {
            int[] b = space.box();
            Region region = space.region();
            fill(b[0] - 1, b[1] - 1, b[2] - 1, b[3] + 1, b[4] + 1, b[5] + 1, (x, y, z) -> {
                if (space.contains(x, y, z)) return AIR;
                if (!(space instanceof Room) && !touches(space, x, y, z) || isOpen(x, y, z)) return null;
                return space.contains(x, y + 1, z) ? floor(region, x, y, z) : masonry(region, x, y, z);
            });
        }
        for (Flight flight : FLIGHTS) {
            int[] b = flight.box();
            for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) set(x, flight.step(z), z, stairs(Blocks.DEEPSLATE_BRICK_STAIRS, flight.direction() < 0 ? Direction.SOUTH : Direction.NORTH));
            for (int z = b[2] + 3; z <= b[5]; z += 6) for (int x : new int[]{b[0] - 1, b[3] + 1}) set(x, flight.step(z) + 3, z, rune());
        }
        // Lights over every room, except where its ceiling is open
        for (Space space : SPACES) {
            if (!(space instanceof Room room)) continue;
            int[] b = room.box();
            int width = b[3] - b[0] + 1, depth = b[5] - b[2] + 1, columns = Math.max(1, Math.round(width / 8f)), rows = Math.max(1, Math.round(depth / 8f));
            for (int i = 0; i < columns; i++) for (int j = 0; j < rows; j++) {
                int x = b[0] + (int) ((i + 0.5f) * width / columns), z = b[2] + (int) ((j + 0.5f) * depth / rows);
                if (!isOpen(x, b[4] + 1, z)) lantern(x, Math.min(b[4], b[1] + 4), z, b[4] + 1);
            }
        }
    }

    private static boolean touches(Space space, int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) if (space.contains(x + dx, y + dy, z + dz)) return true;
        return false;
    }

    // ------------------------------------------------------------------ chasm

    /** Two bridges at different heights, a way down along the walls and a pool that forgives those who jump. */
    private void chasm() {
        fill(-2, HALL - 1, -16, 2, HALL, 2, (x, y, z) -> y == HALL ? Math.abs(x) == 2 ? bricks() : floor(Region.HALL, x, y, z) : Math.floorMod(z, 6) < 2 ? masonry(Region.HALL, x, y, z) : null);
        fill(-2, HALL + 1, -16, 2, HALL + 1, 2, (x, y, z) -> Math.abs(x) == 2 ? parapet(x, y, z) : null);
        fill(-9, ARCHIVE - 1, -9, 9, ARCHIVE, -5, (x, y, z) -> y == ARCHIVE ? z == -9 || z == -5 ? bricks() : floor(Region.ARCHIVE, x, y, z) : Math.floorMod(x, 6) < 2 ? masonry(Region.ARCHIVE, x, y, z) : null);
        fill(-9, ARCHIVE + 1, -9, 9, ARCHIVE + 1, -5, (x, y, z) -> z == -9 || z == -5 ? parapet(x, y, z) : null);
        for (int y : new int[]{HALL + 1, ARCHIVE + 1}) {
            boolean hall = y == HALL + 1;
            fill(-10, y, -17, 10, y, 3, (x, h, z) -> {
                boolean edge = Math.abs(x) == 10 || z == -17 || z == 3;
                boolean bridge = hall ? Math.abs(x) <= 1 : z >= -8 && z <= -6;
                return !edge || bridge || !hall && x == -10 && z == -12 ? null : parapet(x, h, z);
            });
        }

        // From the ring of the hall to the one of the archive, and from there to the bones
        for (int y = ARCHIVE + 1; y <= HALL; y++) {
            set(12, y, 0, masonry(Region.ARCHIVE, 12, y, 0));
            set(11, y, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        }
        set(12, HALL + 1, 0, rune());
        for (int y = OSSUARY + 1; y <= ARCHIVE; y++) {
            set(-10, y, -12, masonry(Region.OSSUARY, -10, y, -12));
            set(-9, y, -12, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        }

        fill(2, OSSUARY - 3, -15, 8, OSSUARY, -11, (x, y, z) -> {
            boolean rim = x == 2 || x == 8 || z == -15 || z == -11 || y == OSSUARY - 3;
            return rim ? stone() : Blocks.WATER.defaultBlockState();
        });
        for (int[] corner : new int[][]{{2, -15}, {8, -15}, {2, -11}, {8, -11}}) set(corner[0], OSSUARY, corner[1], rune());
        for (int[] heap : new int[][]{{-13, -18, 4}, {13, -18, 3}, {-13, 2, 3}, {13, 2, 4}, {-5, -1, 2}}) heap(heap[0], OSSUARY + 1, heap[1], heap[2]);
        for (int side : new int[]{-1, 1}) {
            brazier(side * 4, OSSUARY + 1, 5);
            brazier(side * 15, HALL + 1, -20);
            brazier(side * 15, ARCHIVE + 1, -20);
        }
        knight(-13, HALL + 1, -12);
        knight(13, HALL + 1, -14);
        soul(-13, ARCHIVE + 2, -16);
        soul(13, ARCHIVE + 2, 1);
        stalker(-6, OSSUARY + 1, -19);
        stalker(6, OSSUARY + 1, -4);
        stalker(-14, OSSUARY + 1, -6);
    }

    private BlockState parapet(int x, int y, int z) { return noise(x, y, z, 6) < 0.25f ? null : Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(); }

    /** Bones thrown on a pile. */
    private void heap(int cx, int floor, int cz, int radius) {
        fill(cx - radius, floor, cz - radius, cx + radius, floor + radius - 1, cz + radius, (x, y, z) -> {
            if (Math.hypot(x - cx, z - cz) + (y - floor) * 1.3 + noise(x, 0, z, 7) > radius) return null;
            float n = noise(x, y, z, 8);
            return n < 0.7f ? bone(n < 0.25f ? Direction.Axis.X : n < 0.5f ? Direction.Axis.Y : Direction.Axis.Z) : Blocks.SOUL_SOIL.defaultBlockState();
        });
    }

    // ------------------------------------------------------------------ Hall of the Dead

    private void hall() {
        int y = HALL + 1;
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{12, 17}) column(side * 9, y, HALL + 7, z, Region.HALL);
            brazier(side * 11, y, 18);
        }
        // Long galleries: tombs against both walls, with half columns between them
        int[] outerWest = {-36, -30, -18, -12, -2}, outerEast = {-36, -24, -12, 0, 6}, inner = {-28, -22, -2, 4};
        for (int side : new int[]{-1, 1}) {
            Direction in = side < 0 ? Direction.EAST : Direction.WEST;
            for (int z : side < 0 ? outerWest : outerEast) sarcophagus(side * 46, y, z, in);
            for (int z : inner) sarcophagus(side * 34, y, z, in.getOpposite());
            for (int z : new int[]{-39, -33, -27, -21, -15, 3, 9}) {
                if (side < 0 && z == 9 || side > 0 && z == -21) continue;
                column(side * 46, y, HALL + 7, z, Region.HALL);
            }
            for (int z : new int[]{-25, -19, -12, 1, 7}) column(side * 34, y, HALL + 7, z, Region.HALL);
            for (int z : new int[]{-32, -8, 11}) candles(side * 45, y, z);
        }
        ambush(-46, y, -24, Direction.EAST, ModEntities.GRAVE_STALKER.get());
        ambush(-46, y, 14, Direction.EAST, ModEntities.CRYPT_KNIGHT.get());
        ambush(46, y, -30, Direction.WEST, ModEntities.CRYPT_KNIGHT.get());
        ambush(46, y, 13, Direction.WEST, ModEntities.GRAVE_STALKER.get());

        // The procession
        for (int x = -30; x <= 30; x += 6) for (int z : new int[]{-40, -35}) if (Math.abs(x) > 3) column(x, y, HALL + 7, z, Region.HALL);
        for (int x : new int[]{-27, -15, -9, 9, 15}) sarcophagus(x, y, -42, Direction.SOUTH);
        ambush(27, y, -42, Direction.SOUTH, ModEntities.GRAVE_STALKER.get());
        fill(-2, y, -42, 2, y, -41, (x, h, z) -> z == -42 || Math.abs(x) < 2 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : null);
        candles(-2, y + 1, -42);
        candles(2, y + 1, -42);
        set(0, y + 3, -43, rune());
        set(0, y + 1, -42, Blocks.SKELETON_SKULL);
        chest(-20, y, -42, Direction.SOUTH, "hall");

        // Side crypts
        for (int side : new int[]{-1, 1}) {
            int middle = side * 26;
            for (int x : new int[]{middle - 5, middle + 5}) for (int z : new int[]{0, 5}) sarcophagus(x, y, z, x < middle ? Direction.EAST : Direction.WEST);
            candles(middle - 5, y, 8);
            candles(middle + 5, y, 8);
            chest(middle, y, -1, Direction.SOUTH, "hall");
            set(middle, y + 3, -2, rune());
        }
        ambush(-31, y, -25, Direction.EAST, ModEntities.CRYPT_KNIGHT.get());
        sarcophagus(-31, y, -21, Direction.EAST);
        sarcophagus(-31, y, -17, Direction.EAST);
        fill(-23, y, -24, -21, y, -17, (x, h, z) -> x == -22 && z % 2 != 0 ? Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState() : null);
        for (int z : new int[]{-26, -20, -14}) set(-21, y, z, Blocks.DECORATED_POT);
        // Treasure of the hall
        for (int x : new int[]{21, 31}) for (int z : new int[]{-24, -16}) brazier(x, y, z);
        sarcophagus(26, y, -26, Direction.SOUTH);
        chest(23, y, -27, Direction.SOUTH, "treasure");
        for (int x : new int[]{21, 29, 31}) set(x, y, -27, Blocks.DECORATED_POT);
        set(26, y + 3, -28, rune());
        // Behind the wall of the procession
        for (int h = 0; h < 2; h++) set(-11, y + h, -32, cracked());
        set(-11, y + 2, -32, rune());
        chest(-15, y, -29, Direction.EAST, "hall");
        candles(-15, y, -27);
        cobwebs(-45, y, -41, 45, HALL + 7, 18);

        knight(-4, y, 14);
        knight(5, y, 12);
        knight(-40, y, -10);
        stalker(-40, y, -30);
        stalker(-41, y, 6);
        knight(40, y, -12);
        stalker(40, y, -35);
        stalker(39, y, 8);
        stalker(-12, y, -37);
        knight(12, y, -38);
        stalker(-26, y, -16);
        stalker(-25, y, -23);
        knight(24, y, -18);
        knight(28, y, -20);
    }

    /** In the corners between walls and ceiling. */
    private void cobwebs(int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(x0, y1 - 1, z0, x1, y1, z1, (x, y, z) -> noise(x, y, z, 9) < 0.06f && isOpen(x, y, z) && !isOpen(x, y1 + 1, z) && (!isOpen(x - 1, y, z) || !isOpen(x + 1, y, z) || !isOpen(x, y, z - 1) || !isOpen(x, y, z + 1)) ? Blocks.COBWEB.defaultBlockState() : null);
    }

    // ------------------------------------------------------------------ Archive of Souls

    private void shelves(int x0, int x1, int z, int height) {
        fill(x0, ARCHIVE + 1, z, x1, ARCHIVE + height, z, (x, y, w) -> {
            float n = noise(x, y, w, 10);
            if (n < (y - ARCHIVE) * 0.06f) return n < 0.03f ? Blocks.COBWEB.defaultBlockState() : null;
            return x == x0 || x == x1 ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState();
        });
    }

    private void crystal(int x, int y, int z) {
        set(x, y, z, Blocks.AMETHYST_BLOCK);
        set(x, y + 1, z, Blocks.AMETHYST_CLUSTER);
    }

    private void archive() {
        int y = ARCHIVE + 1;
        // Library
        for (int z : new int[]{-17, -13, -1, 3, 7, 11}) {
            shelves(-43, -35, z, 5);
            shelves(-31, -23, z, 5);
        }
        for (int z : new int[]{-15, 1, 9}) set(-33, y, z, Blocks.LECTERN);
        for (int z : new int[]{-19, -11, -3, 5, 15}) crystal(-21, y, z);
        for (int x : new int[]{-43, -37, -31, -23}) candles(x, y, 16);
        for (int x : new int[]{-40, -28}) column(x, y, ARCHIVE + 9, -10, Region.ARCHIVE);
        for (int x : new int[]{-40, -28}) column(x, y, ARCHIVE + 9, -4, Region.ARCHIVE);
        chest(-20, y, 13, Direction.WEST, "archive");
        // A study behind the last shelf
        fill(-46, y, -20, -38, y + 3, -20, (x, h, z) -> x == -42 ? null : Blocks.BOOKSHELF.defaultBlockState());
        for (int h = 0; h < 2; h++) set(-42, y + h, -21, cracked());
        set(-42, y + 2, -21, rune());
        for (int x : new int[]{-46, -45, -39, -38}) fill(x, y, -28, x, y + 2, -28, Blocks.BOOKSHELF.defaultBlockState());
        set(-42, y, -28, Blocks.LECTERN);
        candles(-46, y, -22);
        chest(-46, y, -25, Direction.EAST, "archive");

        // Laboratory
        for (int x : new int[]{24, 30, 36, 42}) {
            fill(x, y, -16, x + 2, y, -15, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            float n = noise(x, 0, 0, 11);
            set(x, y + 1, -15, n < 0.4f ? Blocks.BREWING_STAND.defaultBlockState() : n < 0.7f ? Blocks.SKELETON_SKULL.defaultBlockState() : AIR);
            candles(x + 2, y + 1, -16);
        }
        for (int x : new int[]{26, 38}) set(x, y, -20, Blocks.CAULDRON);
        for (int x : new int[]{23, 32, 41}) crystal(x, y, -11);
        fill(36, y, -5, 40, y, -3, (x, h, z) -> x == 36 || x == 40 || z == -5 || z == -3 ? stone() : Blocks.CRYING_OBSIDIAN.defaultBlockState());
        fill(21, y, -20, 24, y + 3, -20, Blocks.BOOKSHELF.defaultBlockState());
        for (int z : new int[]{-13, -2}) for (int x : new int[]{28, 44}) column(x, y, ARCHIVE + 9, z, Region.ARCHIVE);
        chest(46, y, -14, Direction.WEST, "archive");

        // Empty cells
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        fill(21, y, 12, 40, y + 5, 12, (x, h, z) -> (x == 24 || x == 31 || x == 37) && h < y + 2 ? null : h > y + 2 ? masonry(Region.ARCHIVE, x, h, z) : bars);
        fill(36, y, 8, 46, y + 5, 8, (x, h, z) -> (x == 38 || x == 44) && h < y + 2 ? null : h > y + 2 ? masonry(Region.ARCHIVE, x, h, z) : bars);
        for (int x : new int[]{20, 27, 34, 40}) fill(x, y, 12, x, y + 5, 16, (w, h, z) -> masonry(Region.ARCHIVE, w, h, z));
        for (int x : new int[]{36, 41}) fill(x, y, 4, x, y + 5, 8, (w, h, z) -> masonry(Region.ARCHIVE, w, h, z));
        set(23, y, 15, Blocks.SKELETON_SKULL);
        set(29, y, 16, Blocks.CHAIN);
        set(43, y, 5, Blocks.COBWEB);
        chest(39, y, 5, Direction.SOUTH, "archive");

        // Forbidden stacks
        for (int z : new int[]{-41, -37, -33}) {
            shelves(-26, -18, z, 7);
            shelves(-13, -5, z, 7);
            shelves(5, 13, z, 7);
            shelves(18, 26, z, 7);
        }
        for (int side : new int[]{-1, 1}) {
            brazier(side * 3, y, -43);
            crystal(side * 28, y, -43);
        }
        fill(-1, y, -44, 1, y, -44, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        set(0, y + 3, -45, rune());
        set(0, y, -42, Blocks.LECTERN);
        chest(-30, y, -36, Direction.EAST, "treasure");
        set(-31, y + 3, -36, rune());
        cobwebs(-46, y, -44, 46, ARCHIVE + 9, 16);

        soul(-33, y + 1, 5);
        soul(-33, y + 1, -11);
        soul(-26, y + 1, -8);
        soul(-45, y + 1, 1);
        knight(-38, y, -7);
        knight(-22, y, 1);
        soul(27, y + 1, -8);
        soul(40, y + 1, -9);
        knight(34, y, -11);
        soul(31, y + 1, 10);
        knight(42, y, 10);
        soul(-15, y + 1, -35);
        soul(15, y + 1, -39);
        soul(0, y + 1, -36);
        knight(-8, y, -30);
        knight(10, y, -30);
    }

    // ------------------------------------------------------------------ Ossuary Depths

    private void ossuary() {
        int y = OSSUARY + 1;
        // West: a trench full of bones, two bridges and stairs to climb out of it at both ends
        for (int z0 : new int[]{-9, 6}) fill(-38, OSSUARY - 1, z0, -31, OSSUARY, z0 + 3, (x, h, z) -> h == OSSUARY ? floor(Region.OSSUARY, x, h, z) : x < -36 || x > -33 ? bricks() : null);
        for (int k = 1; k <= 6; k++) for (int x = 0; x < 3; x++) {
            int step = OSSUARY - 6 + k;
            fill(-38 + x, OSSUARY - 5, 12 + k, -38 + x, step - 1, 12 + k, stone());
            set(-38 + x, step, 12 + k, stairs(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.SOUTH));
            fill(-33 + x, OSSUARY - 5, -16 - k, -33 + x, step - 1, -16 - k, stone());
            set(-33 + x, step, -16 - k, stairs(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.NORTH));
        }
        heap(-33, OSSUARY - 5, 0, 3);
        heap(-36, OSSUARY - 5, -14, 3);
        heap(-43, y, -19, 4);
        heap(-25, y, 14, 4);
        chest(-32, OSSUARY - 5, 17, Direction.NORTH, "ossuary");
        for (int z : new int[]{-14, 2, 13}) for (int x : new int[]{-42, -27}) column(x, y, OSSUARY + 12, z, Region.OSSUARY);
        for (int z : new int[]{-3, 9}) brazier(-23, y, z);
        brazier(-45, y, 3);

        // East: the ribs of something that was brought here whole
        for (int z = -18; z <= 14; z += 4) for (int degrees = 0; degrees <= 180; degrees += 4) {
            double angle = Math.toRadians(degrees);
            int x = 34 + (int) Math.round(Math.cos(angle) * 8), h = y + (int) Math.round(Math.sin(angle) * 9);
            if (noise(z, degrees / 40, 0, 12) > 0.12f || degrees < 30 || degrees > 150) set(x, h, z, bone(h > y + 7 ? Direction.Axis.X : Direction.Axis.Y));
        }
        fill(33, y + 9, -20, 35, y + 9, 16, (x, h, z) -> x == 34 || Math.floorMod(z, 4) == 2 ? bone(Direction.Axis.Z) : null);
        heap(43, y, 7, 3);
        heap(24, y, -19, 3);
        sarcophagus(46, y, -16, Direction.WEST);
        sarcophagus(46, y, -11, Direction.WEST);
        chest(46, y, 17, Direction.WEST, "ossuary");
        for (int z : new int[]{-13, 1, 16}) brazier(23, y, z);
        // Hidden under the last rib
        for (int h = 0; h < 2; h++) set(34, y + h, 19, cracked());
        set(34, y + 2, 19, rune());
        chest(29, y, 23, Direction.EAST, "ossuary");
        sarcophagus(38, y, 25, Direction.NORTH);
        candles(31, y, 26);

        // North: the crypts of those who mattered
        for (int x : new int[]{-24, -12, 12, 24}) for (int z : new int[]{-42, -34}) {
            fill(x - 1, y, z - 1, x + 1, OSSUARY + 12, z + 1, (w, h, v) -> {
                boolean core = w == x && v == z;
                return !core && w != x && v != z ? null : h == y + 2 && !core ? rune() : core ? bone(Direction.Axis.Y) : masonry(Region.OSSUARY, w, h, v);
            });
        }
        for (int x : new int[]{-18, 0, 18}) {
            sarcophagus(x, y, -46, Direction.SOUTH);
            brazier(x + 2, y, -46);
        }
        heap(-32, y, -33, 2);
        heap(32, y, -33, 2);
        chest(6, y, -46, Direction.SOUTH, "ossuary");
        for (int side : new int[]{-1, 1}) {
            sarcophagus(side * 42, y, -46, Direction.SOUTH);
            brazier(side * 46, y, -46);
            brazier(side * 46, y, -34);
        }
        chest(-46, y, -40, Direction.EAST, "treasure");
        chest(46, y, -40, Direction.WEST, "ossuary");
        set(-47, y + 2, -40, rune());

        colossus(-42, y, -4);
        knight(-26, y, -10);
        stalker(-24, y, 5);
        stalker(-34, OSSUARY - 5, 5);
        colossus(34, y, 2);
        knight(29, y, -9);
        stalker(38, y, -14);
        colossus(0, y, -38);
        knight(-17, y, -36);
        knight(17, y, -40);
        stalker(6, y, -33);
        colossus(-42, y, -39);
        stalker(-40, y, -35);
        knight(41, y, -37);
        stalker(43, y, -42);
    }

    // ------------------------------------------------------------------ Sepulchral Chamber

    private void chamber() {
        int y = CHAMBER + 1;
        fill(-21, CHAMBER, CHAMBER_Z - 21, 21, CHAMBER, CHAMBER_Z + 21, (x, h, z) -> {
            double r = Math.hypot(x, z - CHAMBER_Z);
            return Math.abs(r - 9) < 0.5 || Math.abs(r - 18) < 0.5 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : null;
        });
        // Dais with one step around it
        fill(-5, y, CHAMBER_Z - 5, 5, y, CHAMBER_Z + 5, (x, h, z) -> {
            double r = Math.hypot(x, z - CHAMBER_Z);
            return r > 5.3 ? null : r > 4.2 ? Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState() : Math.abs(r - 3) < 0.5 ? stone() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        });
        for (int[] corner : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) set(corner[0], y, CHAMBER_Z + corner[1], rune());
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * (2 * i + 1) / 8;
            int px = (int) Math.round(Math.cos(angle) * 14), pz = CHAMBER_Z + (int) Math.round(Math.sin(angle) * 14);
            boolean broken = noise(i, 0, 0, 13) < 0.25f;
            fill(px - 1, y, pz - 1, px + 1, broken ? y + 4 : CHAMBER + 16, pz + 1, (x, h, z) -> {
                boolean core = x == px && z == pz;
                return !core && x != px && z != pz ? null : h == y + 2 && !core ? rune() : core ? bone(Direction.Axis.Y) : masonry(Region.CHAMBER, x, h, z);
            });
            int lx = (int) Math.round(Math.cos(angle) * 8), lz = CHAMBER_Z + (int) Math.round(Math.sin(angle) * 8);
            lantern(lx, y + 4, lz, CHAMBER + 17);
            double beside = Math.PI * i / 4;
            int wx = (int) Math.round(Math.cos(beside) * 16), wz = CHAMBER_Z + (int) Math.round(Math.sin(beside) * 16), above = CHAMBER + 5;
            while (isOpen(wx, above, wz)) above++;
            lantern(wx, y + 4, wz, above);
        }
        // The court around its lord; the way in is to the north.
        for (int x : new int[]{-1, 1}) {
            Direction in = x < 0 ? Direction.EAST : Direction.WEST;
            for (int dz : new int[]{-6, 0, 6}) sarcophagus(x * 19, y, CHAMBER_Z + dz, in);
            sarcophagus(x * 6, y, CHAMBER_Z + 19, Direction.NORTH);
            candles(x * 19, y, CHAMBER_Z - 3);
            candles(x * 19, y, CHAMBER_Z + 3);
        }
        for (BlockPos pos : layout.braziers()) if (box.isInside(pos)) level.setBlock(pos, ModBlocks.SOUL_BRAZIER.get().defaultBlockState().setValue(SoulBrazierBlock.LIT, false), Block.UPDATE_CLIENTS);
        sarcophagus(ModBlocks.ANCIENT_SARCOPHAGUS.get(), 0, y + 1, CHAMBER_Z - 1, Direction.SOUTH);
        BlockPos head = layout.sarcophagus();
        if (box.isInside(head) && level.getBlockEntity(head) instanceof SarcophagusBlockEntity entity) entity.link(layout);
    }

    // ------------------------------------------------------------------ surface

    private void mausoleum() {
        for (int x = Math.max(-WALL, minX); x <= Math.min(WALL, maxX); x++) for (int z = Math.max(BACK, minZ); z <= Math.min(FRONT + 4, maxZ); z++) foundation(x, z);
        fill(-WALL - 1, 1, BACK - 1, WALL + 1, TOP, FRONT + 5, AIR);
        fill(-WALL, 0, BACK, WALL, 9, FRONT, (x, y, z) -> {
            boolean stairs = DESCENT.contains(x, y, z);
            if (y == 0) return stairs ? null : floor(Region.HALL, x, y, z);
            if (Math.abs(x) == WALL || z == BACK || z == FRONT) return y <= 6 + noise(Math.floorDiv(x, 2), 0, Math.floorDiv(z, 2), 14) * 3 ? masonry(Region.HALL, x, y, z) : null;
            // What is left of the vault
            return y >= 7 && y - 7 == (WALL - Math.abs(x)) / 3 && layout.noise(Math.floorDiv(x, 3), 0, Math.floorDiv(z, 3), 15) > 0.35f ? masonry(Region.HALL, x, y, z) : null;
        });
        fill(-1, 1, FRONT, 1, 4, FRONT, (x, y, z) -> y == 4 && x != 0 ? null : AIR);
        set(0, 6, FRONT, rune());
        for (int x : new int[]{-2, 2}) set(x, 3, FRONT, rune());
        // Rail around the stairs
        fill(-3, 1, 29, 3, 1, 35, (x, y, z) -> Math.abs(x) == 3 || z == 29 ? Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState() : null);
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{31, 41}) sarcophagus(side * 6, 1, z, Direction.SOUTH);
            brazier(side * 6, 1, 38);
            brazier(side * 6, 1, 44);
            // Porch
            for (int z : new int[]{FRONT + 3}) column(side * 5, 1, 7, z, Region.HALL);
            column(side * 2, 1, 7, FRONT + 3, Region.HALL);
        }
        fill(-6, 0, FRONT + 1, 6, 0, FRONT + 4, (x, y, z) -> floor(Region.HALL, x, y, z));
        fill(-6, 8, FRONT + 1, 6, 8, FRONT + 4, (x, y, z) -> noise(Math.floorDiv(x, 2), 1, z, 16) < 0.3f ? null : masonry(Region.HALL, x, y, z));
        fill(-4, 9, FRONT, 4, 11, FRONT + 3, (x, y, z) -> Math.abs(x) <= 4 - (y - 9) * 2 && noise(x, y, z, 16) > 0.15f ? masonry(Region.HALL, x, y, z) : null);
        for (int side : new int[]{-1, 1}) set(side * 3, 7, FRONT + 4, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int i = 1; i <= 4; i++) for (int x = -2; x <= 2; x++) {
            BlockPos pos = layout.at(x, 1 - i, FRONT + 4 + i);
            if (box.isInside(pos) && level.getBlockState(pos).canBeReplaced()) set(x, 1 - i, FRONT + 4 + i, stairs(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.NORTH));
        }
    }

    private void foundation(int x, int z) {
        BlockPos.MutableBlockPos pos = layout.at(x, -1, z).mutable();
        if (!box.isInside(pos)) return;
        for (int i = 1; i <= 12; i++, pos.move(Direction.DOWN)) {
            if (isOpen(x, -i, z)) return;
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() && !state.isAir() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) return;
            level.setBlock(pos, masonry(Region.HALL, x, -i, z), Block.UPDATE_CLIENTS);
        }
    }

    /** Rows of graves that follow the ground, inside what remains of a fence. */
    private void graves() {
        for (int x = Math.max(-22, minX); x <= Math.min(22, maxX); x++) for (int z = Math.max(22, minZ); z <= Math.min(60, maxZ); z++) {
            boolean building = Math.abs(x) <= WALL + 2 && z >= BACK - 2 && z <= FRONT + 6;
            if (building || Math.abs(x) <= 2 && z > FRONT) continue;
            boolean fence = Math.abs(x) == 22 || z == 22 || z == 60;
            boolean head = Math.floorMod(x, 4) == 0 && Math.floorMod(z, 5) == 0, body = Math.floorMod(x, 4) == 0 && Math.floorMod(z, 5) == 1;
            int grave = Math.floorMod(z, 5) == 1 ? z - 1 : z;
            if (!fence && !((head || body) && noise(x, 0, grave, 17) < 0.6f)) continue;
            BlockPos column = layout.at(x, 0, z);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - layout.origin().getY();
            BlockState under = level.getBlockState(layout.at(x, ground - 1, z));
            if (Math.abs(ground) > 6 || !under.is(BlockTags.DIRT) && !under.is(BlockTags.SAND) && !under.is(BlockTags.BASE_STONE_OVERWORLD)) continue;
            float n = noise(x, 1, z, 17);
            if (fence) {
                boolean post = Math.floorMod(x + z, 8) == 0;
                if (n < 0.65f || post) set(x, ground, z, post ? Blocks.DEEPSLATE_BRICK_WALL : Blocks.IRON_BARS);
                if (post && n < 0.3f) set(x, ground + 1, z, Blocks.SOUL_LANTERN);
            } else if (head) {
                set(x, ground, z, n < 0.4f ? Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState() : n < 0.7f ? stone() : Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                if (n > 0.55f && n < 0.65f) candles(x, ground + 1, z);
            } else {
                set(x, ground - 1, z, n < 0.6f ? Blocks.PODZOL : Blocks.COARSE_DIRT);
                set(x, ground, z, n < 0.15f ? Blocks.ALLIUM.defaultBlockState() : n < 0.4f ? Blocks.DEAD_BUSH.defaultBlockState() : AIR);
            }
        }
    }

    /** Chunks decorated later let their trees lean into the mausoleum; each one tidies up what it left beyond its border. */
    private void clearOvergrowth() {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BoundingBox own = getBeardifierBox();
        for (int x = Math.max(own.minX(), box.minX() - OVERHANG); x <= Math.min(own.maxX(), box.maxX() + OVERHANG); x++) for (int z = Math.max(own.minZ(), box.minZ() - OVERHANG); z <= Math.min(own.maxZ(), box.maxZ() + OVERHANG); z++) {
            if (box.isInside(pos.set(x, box.minY(), z))) continue;
            for (int y = own.minY(); y <= own.maxY(); y++) {
                BlockState state = level.getBlockState(pos.setY(y));
                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.getBlock() instanceof HugeMushroomBlock || state.is(Blocks.VINE)) level.setBlock(pos, AIR, Block.UPDATE_CLIENTS);
            }
        }
    }
}
