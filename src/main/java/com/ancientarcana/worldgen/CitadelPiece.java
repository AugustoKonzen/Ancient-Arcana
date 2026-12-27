package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.ThroneBlock;
import com.ancientarcana.block.ThroneBlockEntity;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.CitadelBlocks;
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
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.common.world.PieceBeardifierModifier;
import net.minecraftforge.registries.RegistryObject;

import static com.ancientarcana.worldgen.CitadelLayout.*;

/**
 * The whole Arcane Citadel. As in the dungeons, {@link #postProcess} runs once per chunk, so blocks only depend on the stored layout and on
 * their position; the only thing asked to the world is where the ground is, always within the chunk.
 */
public final class CitadelPiece extends StructurePiece implements PieceBeardifierModifier {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** Blocks climbed in each turn of a spiral, and the room over each step. */
    private static final int PITCH = 5, HEADROOM = 4;
    private static final double SPIRAL = 3.7;
    /** How far a tree can reach from its chunk. */
    private static final int SPILL = 6;

    private final CitadelLayout layout;

    // Only valid during postProcess.
    private WorldGenLevel level;
    private BoundingBox box;
    private RandomSource random;
    /** The chunk being generated, in local coordinates. */
    private int minX, maxX, minZ, maxZ;

    public CitadelPiece(CitadelLayout layout) {
        super(ModStructures.CITADEL_PIECE.get(), 0, BoundingBox.fromCorners(layout.at(-REACH, DEEPEST, NORTH), layout.at(REACH, TOP, SOUTH)));
        this.layout = layout;
    }

    public CitadelPiece(CompoundTag tag) {
        super(ModStructures.CITADEL_PIECE.get(), tag);
        layout = CitadelLayout.load(tag.getCompound("Layout"));
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) { tag.put("Layout", layout.save()); }

    public CitadelLayout layout() { return layout; }

    /** The ground comes up to the pavement and opens over it, so that the building does not end in cliffs. */
    @Override public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.BEARD_THIN; }
    @Override public int getGroundLevelDelta() { return 0; }
    @Override public BoundingBox getBeardifierBox() { return BoundingBox.fromCorners(layout.at(-REACH + 4, 1, NORTH + 6), layout.at(REACH - 4, ARENA, SOUTH)); }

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
    private void open(int x0, int y0, int z0, int x1, int y1, int z1) { fill(x0, y0, z0, x1, y1, z1, AIR); }
    private float noise(int x, int y, int z, int salt) { return layout.noise(x, y, z, salt); }

    private static BlockState of(RegistryObject<? extends Block> block) { return block.get().defaultBlockState(); }
    private static BlockState bricks() { return of(CitadelBlocks.CITADEL_BRICKS); }
    private static BlockState chiseled() { return of(CitadelBlocks.CHISELED_CITADEL_BRICKS); }
    private static BlockState rune() { return of(CitadelBlocks.TRIUNE_RUNE); }
    private static BlockState spire() { return of(CitadelBlocks.ARCANE_SPIRE); }
    private static BlockState crystal() { return of(BeyondBlocks.ARCANE_CRYSTAL_BLOCK); }
    private static BlockState rail() { return of(CitadelBlocks.CITADEL_BRICK_WALL); }
    private static BlockState stairs(Direction up) { return of(CitadelBlocks.CITADEL_BRICK_STAIRS).setValue(StairBlock.FACING, up); }

    /** Walls: the same stone everywhere, older or darker depending on the place. */
    private BlockState masonry(int x, int y, int z) {
        float n = noise(x, y, z, 1);
        if (n < 0.62f) return bricks();
        if (n < 0.76f) return of(CitadelBlocks.CRACKED_CITADEL_BRICKS);
        if (n < 0.87f) return of(CitadelBlocks.CITADEL_STONE);
        return of(z < -2 ? BeyondBlocks.VOIDSTONE_BRICKS : BeyondBlocks.ARCANE_STONE_BRICKS);
    }

    private BlockState pavement(int x, int y, int z) {
        if (noise(x, y, z, 2) < 0.1f) return of(CitadelBlocks.CRACKED_CITADEL_BRICKS);
        if (Math.floorMod(x, 8) == 0 || Math.floorMod(z, 8) == 0) return of(BeyondBlocks.VOIDSTONE_BRICKS);
        return (x + z & 1) == 0 ? of(BeyondBlocks.POLISHED_ARCANE_STONE) : of(CitadelBlocks.CITADEL_STONE);
    }

    /** A closed room by its outer walls: {@code floor} and {@code ceiling} are blocks of it. */
    private void room(int x0, int floor, int z0, int x1, int ceiling, int z1, int wall) {
        fill(x0, floor, z0, x1, ceiling, z1, (x, y, z) -> {
            boolean side = x < x0 + wall || x > x1 - wall || z < z0 + wall || z > z1 - wall;
            if (y == floor && !side) return pavement(x, y, z);
            return side || y == ceiling || y == floor ? masonry(x, y, z) : AIR;
        });
    }

    /** Inner floor with a hole in the middle and a rail around the hole. */
    private void gallery(int x0, int z0, int x1, int z1, int y, int hx0, int hz0, int hx1, int hz1) {
        fill(x0, y, z0, x1, y + 1, z1, (x, h, z) -> {
            boolean hole = x >= hx0 && x <= hx1 && z >= hz0 && z <= hz1;
            if (h == y) return hole ? null : pavement(x, h, z);
            boolean rim = !hole && x >= hx0 - 1 && x <= hx1 + 1 && z >= hz0 - 1 && z <= hz1 + 1;
            return rim ? rail() : null;
        });
    }

    /** Straight stairs. The first step is at (x or z) = start, on the floor {@code y}; they climb towards {@code up}, solid below down to {@code base}. */
    private void flight(int across0, int across1, int start, int y, int steps, Direction up, int base) {
        for (int i = 0; i < steps; i++) for (int a = across0; a <= across1; a++) {
            int x = up.getAxis() == Direction.Axis.X ? start + i * up.getStepX() : a, z = up.getAxis() == Direction.Axis.X ? a : start + i * up.getStepZ(), h = y + 1 + i;
            if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
            for (int b = base; b < h; b++) set(x, b, z, masonry(x, b, z));
            set(x, h, z, stairs(up));
            for (int b = h + 1; b <= h + HEADROOM; b++) set(x, b, z, AIR);
        }
    }

    /**
     * Spiral of slabs around a column, from the floor {@code y0} to the floor {@code y1}, which must be whole turns apart. It is a ramp: each
     * place has a height given by its angle, so there is nothing to jump. Clears what it needs, the floors it crosses included.
     */
    private void spiral(int cx, int cz, int y0, int y1) {
        int r = (int) Math.ceil(SPIRAL), height = y1 - y0;
        for (int x = Math.max(cx - r, minX); x <= Math.min(cx + r, maxX); x++) for (int z = Math.max(cz - r, minZ); z <= Math.min(cz + r, maxZ); z++) {
            double distance = Math.hypot(x - cx, z - cz);
            if (distance > SPIRAL) continue;
            if (distance < 1) {
                for (int y = y0 + 1; y <= y1 + 2; y++) set(x, y, z, y == y1 + 2 ? rune() : y % 3 == 0 ? spire() : masonry(x, y, z));
                continue;
            }
            for (int y = y0 + 1; y <= y1 + HEADROOM; y++) set(x, y, z, AIR);
            double turn = Math.atan2(z - cz, x - cx) / (Math.PI * 2);
            for (double climbed = (turn < 0 ? turn + 1 : turn) * PITCH; climbed <= height + PITCH; climbed += PITCH) {
                double step = Math.round(climbed * 2) / 2.0;
                int y = y0 + 1 + (int) Math.floor(step);
                BlockState slab = of(CitadelBlocks.CITADEL_BRICK_SLAB);
                if (step > height) {
                    // The last landing, over the first steps of the turn below
                    if (climbed - PITCH < height - HEADROOM) set(x, y1, z, bricks());
                } else if (step == Math.floor(step)) {
                    if (step > 0) set(x, y - 1, z, slab.setValue(SlabBlock.TYPE, SlabType.TOP));
                } else set(x, y, z, slab);
            }
        }
    }

    private void column(int x, int y0, int y1, int z) {
        for (int y = y0; y <= y1; y++) set(x, y, z, y == y0 || y == y1 ? chiseled() : (y - y0) % 7 == 3 ? rune() : spire());
    }

    /** Hangs from the ceiling; {@code y} is the height of the light. */
    private void lantern(int x, int y, int z, int ceiling) {
        set(x, y, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int i = y + 1; i < ceiling; i++) set(x, i, z, Blocks.CHAIN);
    }

    private void cluster(int x, int y, int z) { set(x, y, z, of(BeyondBlocks.ARCANE_CRYSTAL_CLUSTER)); }

    private void chest(int x, int y, int z, Direction facing, String loot) {
        createChest(level, box, random, layout.at(x, y, z), loot(loot), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, layout.rotation().rotate(facing)));
    }

    public static ResourceLocation loot(String name) { return AncientArcana.id("chests/arcane_citadel/" + name); }

    /** The only inhabitants the citadel will ever have; how many depends on the config. */
    private void mob(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos pos = layout.at(x, y, z);
        if (!box.isInside(pos)) return;
        int count = (int) (AAConfig.CITADEL_DENSITY.get() + noise(x, y, z, 5));
        for (int i = 0; i < count; i++) {
            Mob mob = type.create(level.getLevel());
            if (mob == null) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextInt(360), 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
            mob.setPersistenceRequired();
            level.addFreshEntityWithPassengers(mob);
        }
    }

    private void wraith(int x, int y, int z) { mob(ModEntities.RIFT_WRAITH.get(), x, y, z); }
    private void sentinel(int x, int y, int z) { mob(ModEntities.ASTRAL_SENTINEL.get(), x, y, z); }
    private void mage(int x, int y, int z) { mob(ModEntities.CONVERGENCE_MAGE.get(), x, y, z); }
    private void colossus(int x, int y, int z) { mob(ModEntities.ARCANE_COLOSSUS.get(), x, y, z); }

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
        ground();
        bastion();
        hall();
        archives();
        foundry();
        undercroft();
        causeway();
        arena();
        doors();
        inhabitants();
        this.level = null;
        this.random = null;
    }

    // ------------------------------------------------------------------ ground

    /** What stands on the island itself, and not on arches. */
    private static boolean isBuilt(int x, int z) {
        if (z >= 31) return Math.abs(x) <= 57 && z <= 62 || Math.abs(x) <= 9;
        if (z >= -2) return Math.abs(x) <= 64;
        return Math.abs(x) <= 33 && z >= -33 || x >= 42 && x <= 64 && z >= -28 && z <= -10;
    }

    /** Levels the place, and carries every wall down to the island, or to a hanging root where the island ends. */
    private void ground() {
        for (int x = Math.max(minX, -REACH); x <= Math.min(maxX, REACH); x++) for (int z = Math.max(minZ, NORTH); z <= Math.min(maxZ, SOUTH); z++) {
            boolean built = isBuilt(x, z), dug = z >= 63 && z <= 72 && Math.abs(x) <= 56;
            boolean solid = isGround(x, 0, z);
            for (int y = 1; y <= 34; y++) if (!level.getBlockState(layout.at(x, y, z)).isAir()) set(x, y, z, AIR);
            if (built) {
                set(x, 0, z, pavement(x, 0, z));
                foundation(x, -1, z);
            } else if (!dug && solid) set(x, 0, z, of(BeyondBlocks.ARCANE_GRASS_BLOCK));
        }
        // Trees of this chunk may have grown into those of its neighbours that are already built. The shelves of the archives have logs too.
        for (int x = box.minX() - SPILL; x <= box.maxX() + SPILL; x++) for (int z = box.minZ() - SPILL; z <= box.maxZ() + SPILL; z++) {
            if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) continue;
            BlockPos at = layout.local(new BlockPos(x, 0, z));
            if (Math.abs(at.getX()) > REACH || at.getZ() < NORTH || at.getZ() > SOUTH) continue;
            for (int y = 1; y <= 40; y++) {
                BlockPos pos = new BlockPos(x, layout.origin().getY() + y, z);
                BlockState state = level.getBlockState(pos);
                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) && regionAt(at) != CitadelLayout.Region.ARCHIVES) level.setBlock(pos, AIR, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private boolean isGround(int x, int y, int z) {
        BlockPos pos = layout.at(x, y, z);
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(level, pos);
    }

    private void foundation(int x, int top, int z) {
        int ground = top;
        while (ground > DEEPEST && !isGround(x, ground, z)) ground--;
        int bottom = ground > DEEPEST ? ground + 1 : top - 4 - (int) (9 * noise(x >> 2, 0, z >> 2, 3) + 3 * noise(x, 0, z, 3));
        for (int y = top; y >= bottom; y--) set(x, y, z, masonry(x, y, z));
    }

    /** Pillar of the arches, down to the island or to nothing. */
    private void pier(int x0, int z0, int x1, int z1, int top) {
        for (int x = Math.max(x0, minX); x <= Math.min(x1, maxX); x++) for (int z = Math.max(z0, minZ); z <= Math.min(z1, maxZ); z++) foundation(x, top, z);
    }

    // ------------------------------------------------------------------ Outer Bastion

    private void bastion() {
        // Dry moat, with a way out at each end
        fill(-56, -8, 63, 56, 0, 72, (x, y, z) -> {
            boolean rim = Math.abs(x) == 56 || z == 63 || z == 72 || y == -8;
            return rim ? masonry(x, y, z) : AIR;
        });
        for (int x = Math.max(-56, minX); x <= Math.min(56, maxX); x++) for (int z = Math.max(63, minZ); z <= Math.min(72, maxZ); z++) foundation(x, -9, z);
        for (int side : new int[]{-1, 1}) {
            for (int y = -7; y <= 0; y++) set(side * 54, y, 71, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
            for (int x : new int[]{14, 23, 37, 46}) {
                set(side * x, -7, 65 + x % 6, crystal());
                cluster(side * x, -6, 65 + x % 6);
            }
        }
        // Bridge on three arches
        fill(-5, -7, 63, 5, 0, 72, (x, y, z) -> {
            int span = Math.floorMod(z - 62, 5);
            return y >= -1 || span == 0 || y >= -3 && (span == 1 || span == 4) ? masonry(x, y, z) : null;
        });
        fill(-5, 0, 62, 5, 1, SOUTH, (x, y, z) -> y == 0 ? pavement(x, y, z) : Math.abs(x) == 5 && noise(x, y, z, 6) > 0.12f ? rail() : null);
        for (int side : new int[]{-1, 1}) for (int z : new int[]{74, 77}) {
            column(side * 7, 1, z == 77 ? 9 : 6, z);
            set(side * 7, z == 77 ? 10 : 7, z, crystal());
        }

        // Curtain wall and its two sides: whoever walks on it goes over the courtyard
        fill(-57, 1, 57, 57, 12, 61, (x, y, z) -> wall(x, y, z, z == 57 || z == 61, z == 61, x));
        for (int side : new int[]{-1, 1}) fill(side < 0 ? -57 : 53, 1, 31, side < 0 ? -53 : 57, 12, 58, (x, y, z) -> z > 57 && y > GALLERY ? null : wall(x, y, z, Math.abs(x) == 57 || Math.abs(x) == 53, Math.abs(x) == 57, z));
        // Gate, whose lintel lost a part
        fill(-4, 1, 56, 4, 8, 62, (x, y, z) -> y <= 8 - Math.max(0, Math.abs(x) - 2) ? AIR : null);
        fill(-3, 1, 60, 3, 8, 60, (x, y, z) -> x < -1 && y > 1 + Math.abs(x + 3) && y < 8 ? Blocks.IRON_BARS.defaultBlockState() : null);
        tower(-11, 59, 6, 17, true);
        tower(11, 59, 6, 32, false);
        tower(-55, 59, 5, 19, false);
        tower(55, 59, 5, 24, false);

        // Courtyard
        for (int side : new int[]{-1, 1}) {
            for (int z = 35; z <= 53; z += 9) {
                boolean broken = noise(side, 0, z, 7) < 0.4f;
                column(side * 16, 1, broken ? 4 : 11, z);
                if (!broken) set(side * 16, 12, z, crystal());
                else for (int i = 1; i <= 4; i++) set(side * (16 + i), 1, z + i % 2, of(CitadelBlocks.CRACKED_CITADEL_BRICKS));
            }
            // Guardhouses
            int x0 = side < 0 ? -52 : 38, x1 = side < 0 ? -38 : 52;
            room(x0, 0, 42, x1, 8, 56, 1);
            fill(x0, 9, 42, x1, 9, 56, (x, y, z) -> (x == x0 || x == x1 || z == 42 || z == 56) && (x + z & 1) == 0 ? rail() : null);
            open(side * 45 - 1, 1, 42, side * 45 + 1, 4, 42);
            for (int x = x0 + 2; x <= x1 - 2; x += 4) set(x, 1, 55, Blocks.POLISHED_BLACKSTONE_BRICKS);
            for (int x = x0 + 2; x <= x1 - 2; x += 4) set(x, 2, 55, noise(x, 2, 55, 8) < 0.5f ? Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true) : AIR);
            lantern(side * 45, 5, 49, 8);
            set(side * 40, 1, 44, Blocks.SMITHING_TABLE);
            set(side * 50, 1, 44, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR));
        }
        chest(-50, 1, 53, Direction.EAST, "bastion");
        chest(50, 1, 53, Direction.WEST, "bastion");
        // Fountain of the three schools, dry
        fill(-5, 1, 40, 5, 2, 50, (x, y, z) -> {
            double r = Math.hypot(x, z - 45);
            return r > 5.4 ? null : y == 1 ? r > 4.2 ? bricks() : of(BeyondBlocks.VOIDSTONE_BRICKS) : r < 1.2 ? rune() : r < 3 && noise(x, y, z, 9) < 0.3f ? of(BeyondBlocks.ARCANE_CRYSTAL_CLUSTER) : null;
        });
        for (int y = 3; y <= 7; y++) set(0, y, 45, y == 7 ? crystal() : spire());
    }

    /** One of the walls people walk on: the walk is at the height of the galleries. */
    private BlockState wall(int x, int y, int z, boolean edge, boolean outer, int along) {
        if (y < GALLERY) return masonry(x, y, z);
        if (y == GALLERY) return pavement(x, y, z);
        if (!edge) return null;
        boolean fallen = noise(along >> 2, 0, x >> 5, 10) < 0.18f;
        return fallen ? null : y == GALLERY + 1 ? outer ? bricks() : rail() : outer && Math.floorMod(along, 3) != 0 ? bricks() : null;
    }

    /** Round tower with a spiral up to the wall, and further up for the highest. */
    private void tower(int cx, int cz, int radius, int top, boolean ruined) {
        fill(cx - radius - 1, 1, cz - radius - 1, cx + radius + 1, top + 3, cz + radius + 1, (x, y, z) -> {
            double r = Math.hypot(x - cx, z - cz);
            if (r > radius + 0.4) return r <= radius + 1.3 && !ruined && (y == top || y == top + 1) ? bricks() : null;
            if (ruined && y > GALLERY + 3 && y > GALLERY + 3 + 5 * noise(x >> 1, 0, z >> 1, 11)) return null;
            if (r > radius - 1.1) return y <= top ? masonry(x, y, z) : (x + z & 1) == 0 && !ruined ? bricks() : null;
            return y == GALLERY || y == top && !ruined ? pavement(x, y, z) : AIR;
        });
        if (radius >= 6) spiral(cx, cz, 0, ruined ? GALLERY : top >= 30 ? UPPER : GALLERY);
        if (top < 30) return;
        // The room under the roof keeps what the guards were guarding
        fill(cx - radius, UPPER, cz - radius, cx + radius, UPPER, cz + radius, (x, y, z) -> Math.hypot(x - cx, z - cz) <= radius - 1.1 && Math.hypot(x - cx, z - cz) > SPIRAL ? pavement(x, y, z) : null);
        for (int[] window : new int[][]{{0, radius}, {radius, 0}, {0, -radius}}) open(cx + window[0], UPPER + 2, cz + window[1], cx + window[0], UPPER + 4, cz + window[1]);
        chest(cx + 4, UPPER + 1, cz - 1, Direction.WEST, "treasure");
        spire(cx, top + 1, cz, 13, 5);
    }

    /** Pointed roof that ends in light. */
    private void spire(int cx, int y0, int cz, int height, double radius) {
        int r = (int) Math.ceil(radius);
        fill(cx - r, y0, cz - r, cx + r, y0 + height, cz + r, (x, y, z) -> {
            double d = Math.max(Math.abs(x - cx), Math.abs(z - cz)) * 0.5 + Math.hypot(x - cx, z - cz) * 0.5, left = radius * (1 - (double) (y - y0) / height);
            return d > left + 0.3 ? null : y > y0 + height - 3 ? crystal() : d > left - 0.9 ? noise(x, y, z, 12) < 0.12f ? rune() : of(BeyondBlocks.VOIDSTONE_BRICKS) : spire();
        });
    }

    // ------------------------------------------------------------------ Hall of Convergence

    private void hall() {
        room(-23, 0, -2, 23, 34, 30, 2);
        gallery(-21, 0, 21, 28, GALLERY, -15, 5, 15, 23);
        gallery(-21, 0, 21, 28, UPPER, -15, 5, 15, 23);
        // Up to the first gallery in the middle, and from there at both sides
        open(-4, GALLERY + 1, 4, 4, GALLERY + 1, 4);
        flight(-4, 4, 14, 0, 10, Direction.NORTH, 0);
        for (int side : new int[]{-1, 1}) {
            int x0 = side < 0 ? -21 : 19, x1 = side < 0 ? -19 : 21;
            open(x0, UPPER, 9, x1, UPPER, 20);
            flight(x0, x1, 20, GALLERY, 10, Direction.NORTH, GALLERY + 1);
            fill(x0, UPPER, 9, x1, UPPER, 10, (x, y, z) -> pavement(x, y, z));
            fill(side * 18, UPPER + 1, 10, side * 18, UPPER + 1, 20, rail());
            fill(x0, UPPER + 1, 21, x1, UPPER + 1, 21, rail());
            for (int z : new int[]{5, 14, 23}) {
                column(side * 16, 1, 33, z);
                set(side * 16, GALLERY, z, chiseled());
                set(side * 16, UPPER, z, chiseled());
            }
            // Tall windows
            for (int z : new int[]{4, 9, 19, 24}) fill(side * 23, 24, z, side * 23, 31, z + 1, Blocks.PURPLE_STAINED_GLASS_PANE.defaultBlockState());
            for (int x : new int[]{8, 13}) fill(side * x, 13, 29, side * x + 1, 18, 30, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
        }
        // The three schools, on the floor under what holds them together
        fill(-12, 0, 15, 12, 0, 27, (x, y, z) -> {
            double r = Math.hypot(x, z - 21);
            if (r > 6.4) return null;
            if (r > 5.4 || r < 1.4) return rune();
            double angle = (Math.toDegrees(Math.atan2(z - 21, x)) + 360) % 360;
            Block[] schools = r > 3.4 ? new Block[]{Blocks.ORANGE_GLAZED_TERRACOTTA, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.CRYING_OBSIDIAN} : new Block[]{Blocks.COPPER_BLOCK, Blocks.GOLD_BLOCK, Blocks.SCULK};
            return schools[(int) (angle / 120)].defaultBlockState();
        });
        // The crystal that still hangs
        fill(-5, 16, 9, 5, 29, 19, (x, y, z) -> {
            double d = (Math.abs(x) + Math.abs(z - 14)) / 4.2 + Math.abs(y - 22) / 6.8;
            return d < 0.72 ? of(BeyondBlocks.ARCANE_CRYSTAL_BLOCK) : d < 1 ? noise(x, y, z, 13) < 0.3f ? Blocks.AMETHYST_BLOCK.defaultBlockState() : crystal() : null;
        });
        for (int y = 29; y < 34; y++) set(0, y, 14, Blocks.CHAIN);
        for (int[] at : new int[][]{{-11, 9}, {11, 9}, {-11, 19}, {11, 19}, {0, 26}, {0, 2}}) lantern(at[0], 24, at[1], 34);
        for (int side : new int[]{-1, 1}) for (int z : new int[]{2, 26}) for (int y : new int[]{0, GALLERY, UPPER}) lantern(side * 18, y + 5, z, y == UPPER ? 34 : y + 10);
        chest(-20, 1, 1, Direction.EAST, "hall");
        chest(20, GALLERY + 1, 1, Direction.WEST, "hall");
        chest(0, UPPER + 1, 1, Direction.SOUTH, "hall");

        // Stepped roof and the highest spire
        fill(-23, 35, -2, 23, 48, 30, (x, y, z) -> {
            int in = (y - 35) * 3 / 2, dx = 23 - in - Math.abs(x), dz = 16 - in - Math.abs(z - 14);
            return dx < 0 || dz < 0 ? null : dx < 2 || dz < 2 ? (y & 3) == 0 && (x + z) % 5 == 0 ? rune() : of(BeyondBlocks.VOIDSTONE_BRICKS) : null;
        });
        spire(0, 45, 14, 26, 6);
        for (int side : new int[]{-1, 1}) for (int z : new int[]{0, 28}) spire(side * 21, 35, z, 13, 2.4);
    }

    // ------------------------------------------------------------------ Archives of Eternity

    private void shelves(int x0, int x1, int y, int z, int height) {
        fill(x0, y, z, x1, y + height - 1, z, (x, h, w) -> {
            float n = noise(x, h, w, 14);
            return x == x0 || x == x1 ? of(BeyondBlocks.ASTRAL_LOG) : n < (h - y) * 0.05f ? n < 0.03f ? Blocks.COBWEB.defaultBlockState() : null : Blocks.BOOKSHELF.defaultBlockState();
        });
    }

    private void archives() {
        room(-64, 0, -2, -26, 30, 30, 2);
        gallery(-62, 0, -28, 28, GALLERY, -52, 8, -38, 20);
        gallery(-62, 0, -28, 28, UPPER, -52, 8, -38, 20);
        for (int y : new int[]{1, GALLERY + 1, UPPER + 1}) {
            for (int x : new int[]{-53, -37}) for (int z : new int[]{7, 21}) column(x, y, y + 8, z);
            // Against the walls and in rows, with room to walk behind
            for (int z = 24; z <= 27; z += 3) {
                shelves(-50, -44, y, z, 5);
                shelves(-41, -34, y, z, 5);
            }
            for (int z = 1; z <= 4; z += 3) shelves(-52, -39, y, z, z == 1 ? 7 : 4);
            for (int z = 10; z <= 18; z += 4) shelves(-61, -56, y, z, 5);
            for (int x : new int[]{-60, -45, -31}) lantern(x, y + 5, x == -45 ? 5 : 14, y + 9);
            for (int x : new int[]{-58, -45, -31}) lantern(x, y + 5, 26, y + 9);
            set(-54, y, 14, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST));
        }
        // Laboratory below, observatory above
        for (int x : new int[]{-49, -45, -41}) {
            set(x, 1, 12, Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(x, 2, 12, x == -45 ? Blocks.BREWING_STAND : Blocks.AMETHYST_CLUSTER);
            set(x, 1, 16, x == -45 ? Blocks.CAULDRON : Blocks.ENCHANTING_TABLE);
        }
        for (int i = 0; i < 5; i++) {
            set(-33 - i, UPPER + 1 + i, 18 - i, i == 4 ? Blocks.AMETHYST_BLOCK.defaultBlockState() : of(BeyondBlocks.ARCANIUM_BLOCK));
            if (i < 3) set(-33, UPPER + 1, 17 - i, Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        for (int y : new int[]{1, GALLERY + 1}) for (int z : new int[]{11, 17}) {
            set(-30, y, z, Blocks.CARTOGRAPHY_TABLE);
            set(-32, y, z, Blocks.AMETHYST_BLOCK);
            set(-32, y + 1, z, Blocks.AMETHYST_CLUSTER);
        }
        // Dome over the well
        fill(-56, 30, 4, -34, 41, 24, (x, y, z) -> {
            double r = Math.sqrt(square(x + 45) + square(z - 14) + square((y - 30) * 1.1));
            if (y == 30) return Math.hypot(x + 45, z - 14) < 8.6 ? AIR : null;
            return r < 9 || r > 10.2 ? null : (x + 45) % 5 == 0 || (z - 14) % 5 == 0 ? bricks() : Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        });
        for (int y = 41; y <= 47; y++) set(-45, y, 14, y == 47 ? crystal() : spire());
        for (int[] corner : new int[][]{{-62, 0}, {-62, 28}, {-28, 28}, {-28, 0}}) spire(corner[0], 31, corner[1], 12 + (int) (9 * noise(corner[0], 0, corner[1], 15)), 2.6);
        for (int z : new int[]{5, 14, 22}) for (int y : new int[]{4, 14, 24}) fill(-64, y, z, -63, y + 3, z + 1, Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
        spiral(-33, 5, 0, UPPER);
        spiral(-57, 5, 0, UPPER);
        chest(-61, 1, 27, Direction.EAST, "archives");
        chest(-29, GALLERY + 1, 10, Direction.WEST, "archives");
        chest(-61, GALLERY + 1, 27, Direction.EAST, "archives");
        chest(-61, UPPER + 1, 13, Direction.EAST, "archives");

        // A study out of the plan, behind the tall shelf of the first gallery: whoever walks behind it finds the door
        room(-52, GALLERY, -10, -39, GALLERY + 7, -2, 1);
        fill(-52, GALLERY - 6, -10, -39, GALLERY - 1, -3, (x, y, z) -> z >= -3 - (y - GALLERY + 7) ? masonry(x, y, z) : null);
        for (int x = -51; x <= -40; x++) if (x < -47 || x > -44) fill(x, GALLERY + 1, -9, x, GALLERY + 4, -9, Blocks.BOOKSHELF.defaultBlockState());
        set(-46, GALLERY + 1, -6, Blocks.LECTERN);
        lantern(-45, GALLERY + 5, -6, GALLERY + 7);
        chest(-45, GALLERY + 1, -9, Direction.SOUTH, "treasure");
        cluster(-51, GALLERY + 1, -4);
    }

    private static double square(double v) { return v * v; }

    // ------------------------------------------------------------------ Foundry of the Beyond

    private void foundry() {
        room(26, 0, -2, 64, UPPER, 30, 2);
        gallery(28, 0, 62, 28, GALLERY, 36, 8, 54, 20);
        // Casting pit
        fill(35, -7, 7, 55, 0, 21, (x, y, z) -> x == 35 || x == 55 || z == 7 || z == 21 ? y == 0 ? null : masonry(x, y, z) : y == -7 ? noise(x, y, z, 16) < 0.25f ? Blocks.MAGMA_BLOCK.defaultBlockState() : of(BeyondBlocks.VOIDSTONE_BRICKS) : AIR);
        for (int x = Math.max(35, minX); x <= Math.min(55, maxX); x++) for (int z = Math.max(7, minZ); z <= Math.min(21, maxZ); z++) foundation(x, -8, z);
        flight(37, 39, 13, -7, 6, Direction.NORTH, -7);
        flight(51, 53, 15, -7, 6, Direction.SOUTH, -7);
        fill(35, 1, 7, 55, 1, 21, (x, y, z) -> (x == 35 || x == 55 || z == 7 || z == 21) && !(z == 7 && x >= 37 && x <= 39) && !(z == 21 && x >= 51 && x <= 53) ? rail() : null);
        // The great mould, and what fed it
        fill(42, -6, 11, 48, -3, 17, (x, y, z) -> x > 42 && x < 48 && z > 11 && z < 17 ? y == -6 ? of(BeyondBlocks.VOIDSTONE_BRICKS) : y == -5 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : AIR : y == -3 && (x + z & 1) == 0 ? null : masonry(x, y, z));
        for (int y = 0; y <= UPPER - 1; y++) set(45, y, 14, y < 3 ? of(BeyondBlocks.AETHERIUM_BLOCK) : Blocks.CHAIN.defaultBlockState());
        for (int x : new int[]{42, 45, 48}) {
            fill(x - 1, 1, 0, x + 1, 5, 2, (a, y, z) -> z == 2 && a == x && y < 3 ? Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.SOUTH) : y == 5 && a != x ? null : masonry(a, y, z));
            set(x, 1, 25, Blocks.ANVIL);
            set(x, 1, 27, Blocks.LAVA_CAULDRON);
        }
        // Chambers of crystal in the galleries
        for (int[] at : new int[][]{{60, 14}, {60, 17}, {30, 16}, {42, 26}, {48, 26}, {42, 2}, {48, 2}}) {
            set(at[0], GALLERY + 1, at[1], crystal());
            set(at[0], GALLERY + 2, at[1], noise(at[0], 0, at[1], 17) < 0.5f ? crystal() : AIR);
            cluster(at[0], GALLERY + (noise(at[0], 0, at[1], 17) < 0.5f ? 3 : 2), at[1]);
        }
        for (int x : new int[]{34, 56}) for (int z : new int[]{6, 22}) {
            column(x, 1, 9, z);
            column(x, 11, 19, z);
        }
        for (int x : new int[]{31, 45, 59}) for (int z : new int[]{14, 25}) if (x != 45 || z != 14) for (int y : new int[]{5, 15}) lantern(x, y, z, y + 5);
        // Store
        fill(50, 1, 23, 62, 9, 28, (x, y, z) -> x == 50 || z == 23 ? masonry(x, y, z) : null);
        open(55, 1, 23, 56, 3, 23);
        for (int x : new int[]{52, 54, 60}) set(x, 1, 28, Blocks.BARREL);
        chest(61, 1, 26, Direction.WEST, "treasure");
        chest(58, 1, 28, Direction.NORTH, "foundry");
        chest(29, 1, 27, Direction.EAST, "foundry");
        chest(61, GALLERY + 1, 25, Direction.WEST, "foundry");
        chest(37, -6, 19, Direction.EAST, "foundry");
        spiral(33, 5, 0, UPPER);
        spiral(58, 5, 0, UPPER);

        // The roof is the first terrace of the causeway
        fill(26, UPPER, -2, 64, UPPER + 2, 30, (x, y, z) -> {
            boolean edge = x == 26 || x == 64 || z == -2 || z == 30;
            return y == UPPER ? Math.hypot(x - 33, z - 5) <= SPIRAL || Math.hypot(x - 58, z - 5) <= SPIRAL ? null : pavement(x, y, z) : !edge ? null : y == UPPER + 1 ? bricks() : (x + z) % 3 != 0 ? rail() : null;
        });
        for (int[] at : new int[][]{{42, 1}, {48, 1}}) {
            fill(at[0] - 1, UPPER + 1, at[1] - 1, at[0] + 1, UPPER + 12, at[1] + 1, (x, y, z) -> x == at[0] && z == at[1] ? y > UPPER + 10 ? Blocks.MAGMA_BLOCK.defaultBlockState() : spire() : masonry(x, y, z));
        }
        for (int[] at : new int[][]{{38, 14}, {52, 14}, {38, 25}, {52, 25}}) {
            column(at[0], UPPER + 1, UPPER + 5, at[1]);
            set(at[0], UPPER + 6, at[1], crystal());
        }
        spire(62, UPPER + 1, 28, 16, 2.6);
    }

    // ------------------------------------------------------------------ under the arena

    private void undercroft() {
        room(-33, 0, -33, 33, 14, -2, 2);
        for (int x = -24; x <= 24; x += 8) for (int z = -26; z <= -8; z += 9) {
            column(x, 1, 13, z);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) set(x + d[0], 13, z + d[1], bricks());
        }
        for (int x = -28; x <= 28; x += 8) for (int z : new int[]{-30, -17, -5}) lantern(x, 8, z, 14);
        spiral(-29, -9, 0, 15);
        // Shaft up to the arena
        fill(-34, 14, -14, -24, ARENA, -4, (x, y, z) -> {
            double r = Math.hypot(x + 29, z + 9);
            return r > 5.4 ? null : r > SPIRAL ? masonry(x, y, z) : null;
        });
        spiral(-29, -9, 0, ARENA);
        // What was left behind by those who built it
        fill(20, 1, -32, 31, 13, -24, (x, y, z) -> x == 20 || z == -24 ? masonry(x, y, z) : AIR);
        for (int y = 1; y <= 2; y++) set(26, y, -24, of(CitadelBlocks.CRACKED_CITADEL_BRICKS));
        set(26, 3, -24, rune());
        chest(30, 1, -30, Direction.WEST, "treasure");
        set(22, 1, -31, crystal());
        cluster(22, 2, -31);
        lantern(26, 6, -29, 14);
        chest(0, 1, -31, Direction.SOUTH, "causeway");
    }

    // ------------------------------------------------------------------ Ascendant Causeway

    private void causeway() {
        // First bridge, from the roof of the foundry
        fill(49, UPPER - 2, -10, 57, UPPER + 1, -2, (x, y, z) -> y == UPPER + 1 ? (x == 49 || x == 57) && z < -2 ? rail() : null : y == UPPER ? pavement(x, y, z) : y == UPPER - 1 || Math.abs(z + 6) > 1 ? masonry(x, y, z) : null);
        open(50, UPPER + 1, -2, 56, UPPER + 2, -2);

        // Tower of the elite, over its vault
        fill(42, 1, -28, 64, GALLERY, -10, (x, y, z) -> masonry(x, y, z));
        room(42, GALLERY, -28, 64, UPPER, -10, 2);
        room(42, UPPER, -28, 64, 33, -10, 2);
        fill(42, 34, -28, 64, 36, -10, (x, y, z) -> (x < 44 || x > 62 || z < -26 || z > -12) && (y < 36 || (x + z & 1) == 0) ? bricks() : null);
        for (int x : new int[]{47, 59}) for (int z : new int[]{-23, -15}) column(x, UPPER + 1, 32, z);
        for (int x : new int[]{53, 45, 61}) lantern(x, UPPER + 8, -19, 33);
        for (int z : new int[]{-24, -19, -14}) fill(64, UPPER + 4, z, 64, UPPER + 9, z, Blocks.PURPLE_STAINED_GLASS_PANE.defaultBlockState());
        spiral(47, -19, GALLERY, UPPER);
        lantern(56, GALLERY + 6, -19, UPPER);
        for (int x : new int[]{52, 60}) cluster(x, GALLERY + 1, -25);
        chest(61, GALLERY + 1, -19, Direction.WEST, "treasure");
        chest(61, UPPER + 1, -13, Direction.WEST, "causeway");
        chest(45, UPPER + 1, -25, Direction.EAST, "causeway");
        for (int[] corner : new int[][]{{43, -27}, {63, -27}, {63, -11}, {43, -11}}) spire(corner[0], 36, corner[1], 11 + (int) (8 * noise(corner[0], 0, corner[1], 15)), 2.6);
        open(50, UPPER + 1, -11, 56, UPPER + 6, -10);
        open(50, UPPER + 1, -28, 56, UPPER + 6, -27);

        // High terrace, on arches
        for (int x0 : new int[]{42, 52, 61}) for (int z0 : new int[]{-52, -43, -34}) pier(x0, z0, x0 + 3, z0 + 2, TERRACE - 3);
        fill(42, TERRACE - 3, -52, 64, TERRACE + 2, -33, (x, y, z) -> {
            boolean edge = x == 64 || z == -52 || x == 42 && (z < -45 || z > -35) || z == -33 && (x < 49 || x > 57);
            if (y == TERRACE) return pavement(x, y, z);
            if (y == TERRACE + 1) return edge ? bricks() : null;
            if (y == TERRACE + 2) return edge && (x + z) % 3 != 0 ? rail() : null;
            return y == TERRACE - 1 || edge || (x - 42) % 10 < 4 && Math.floorMod(z + 52, 9) < 3 ? masonry(x, y, z) : null;
        });
        fill(49, UPPER - 1, -32, 57, UPPER, -29, (x, y, z) -> masonry(x, y, z));
        flight(50, 56, -29, UPPER, 4, Direction.NORTH, UPPER - 1);
        for (int z = -32; z <= -29; z++) for (int x : new int[]{49, 57}) for (int y = UPPER + 1; y <= UPPER - z - 27; y++) set(x, y, z, y == UPPER - z - 27 ? rail() : bricks());
        for (int[] at : new int[][]{{49, -48}, {57, -48}, {49, -37}, {61, -37}}) {
            column(at[0], TERRACE + 1, TERRACE + 7, at[1]);
            set(at[0], TERRACE + 8, at[1], crystal());
        }
        spire(61, TERRACE + 1, -49, 30, 3.2);
        chest(62, TERRACE + 1, -45, Direction.WEST, "causeway");

        // Last stairs, under a roof
        fill(38, TERRACE - 1, -45, 46, TERRACE + 6, -35, (x, y, z) -> y <= Math.min(ARENA, ARENA + 41 - x) - 1 && (y >= TERRACE - 1) ? masonry(x, y, z) : null);
        flight(-44, -36, 46, TERRACE, 6, Direction.WEST, TERRACE);
        fill(37, ARENA - 2, -45, 40, ARENA, -35, (x, y, z) -> y == ARENA ? pavement(x, y, z) : masonry(x, y, z));
        pier(38, -45, 41, -43, TERRACE - 2);
        pier(38, -37, 41, -35, TERRACE - 2);
        for (int z : new int[]{-45, -35}) {
            for (int x = 38; x <= 46; x++) set(x, Math.min(ARENA, ARENA + 41 - x) + 1, z, rail());
            for (int x : new int[]{39, 46}) column(x, Math.min(ARENA, ARENA + 41 - x) + 1, ARENA + 8, z);
        }
        fill(38, ARENA + 9, -46, 47, ARENA + 12, -34, (x, y, z) -> Math.abs(z + 40) == 6 - (y - ARENA - 9) * 2 || Math.abs(z + 40) == 5 - (y - ARENA - 9) * 2 || y == ARENA + 12 && z == -40 ? of(BeyondBlocks.VOIDSTONE_BRICKS) : null);
    }

    // ------------------------------------------------------------------ Throne of Eternity

    /** A square without its corners. */
    private static boolean isArena(int x, int z, int less) {
        int a = Math.abs(x), b = Math.abs(z - ARENA_Z), half = ARENA_HALF - less;
        return a <= half && b <= half && a + b <= half * 2 - 10 + less;
    }

    private void arena() {
        // Arches all around, and pillars under the middle
        for (int side : new int[]{-1, 1}) for (int i = -30; i <= 30; i += 12) {
            int edge = side < 0 ? -ARENA_HALF : ARENA_HALF - 3;
            if (Math.abs(i) < 30 || side < 0) pier(edge, ARENA_Z + i - 1, edge + 3, ARENA_Z + i + 2, ARENA - 3);
            if (side < 0) pier(i - 1, ARENA_Z - ARENA_HALF, i + 2, ARENA_Z - ARENA_HALF + 3, ARENA - 3);
        }
        for (int x = -18; x <= 18; x += 12) for (int z : new int[]{-62, -48}) pier(x - 1, z - 1, x + 1, z + 1, ARENA - 3);
        for (int x = -24; x <= 24; x += 12) for (int z : new int[]{-29, -10}) fill(x - 1, 15, z - 1, x + 1, ARENA - 3, z + 1, (a, y, b) -> masonry(a, y, b));
        fill(-ARENA_HALF, ARENA - 5, ARENA_Z - ARENA_HALF, ARENA_HALF, ARENA + 2, ARENA_Z + ARENA_HALF, (x, y, z) -> {
            if (!isArena(x, z, 0) || Math.hypot(x + 29, z + 9) <= SPIRAL) return null;
            boolean edge = !isArena(x, z, 1);
            if (y == ARENA) return deck(x, z);
            if (y > ARENA) {
                if (!edge || x > 30 && z >= -44 && z <= -36) return null;
                // Whoever falls, falls
                return noise(x >> 2, 0, z >> 2, 18) < 0.22f ? null : y == ARENA + 1 ? bricks() : (x + z & 1) == 0 ? rail() : null;
            }
            int span = Math.floorMod(Math.abs(x) >= ARENA_HALF - 3 ? z - ARENA_Z + 1 : x + 1, 12);
            return y >= ARENA - 2 || !isArena(x, z, 3) && (y == ARENA - 3 || span < 5 || span > 10) ? masonry(x, y, z) : null;
        });
        // Cover that can be broken: eight pillars and four buttresses
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * (i + 0.5) / 8;
            int cx = (int) Math.round(Math.cos(angle) * 21), cz = ARENA_Z + (int) Math.round(Math.sin(angle) * 21), top = ARENA + 7 + (int) (8 * noise(i, 0, 0, 19));
            fill(cx - 1, ARENA + 1, cz - 1, cx + 1, top, cz + 1, (x, y, z) -> x == cx && z == cz ? spire() : y == ARENA + 1 ? chiseled() : y == ARENA + 4 && (x == cx || z == cz) ? rune() : y > top - 2 && noise(x, y, z, 20) < 0.5f ? null : masonry(x, y, z));
        }
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            int cx = sx * 11, cz = ARENA_Z + sz * 29;
            fill(cx - 3, ARENA + 1, cz - 1, cx + 3, ARENA + 4, cz + 1, (x, y, z) -> z == cz && y <= ARENA + 4 - Math.max(0, Math.abs(x - cx) - 1) || y == ARENA + 1 && Math.abs(x - cx) == 1 ? masonry(x, y, z) : null);
        }
        // Lights at the corners
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            int cx = sx * 29, cz = ARENA_Z + sz * 29;
            if (sx < 0 && sz > 0) continue; // the way up from below
            spire(cx, ARENA + 1, cz, 18 + (int) (8 * noise(sx, 0, sz, 21)), 2.6);
        }
        // Turret of the inner way
        fill(-34, ARENA + 1, -14, -24, ARENA + 6, -4, (x, y, z) -> {
            double r = Math.hypot(x + 29, z + 9);
            return r <= 5.4 && r > SPIRAL ? y > ARENA + 4 && noise(x, y, z, 22) < 0.5f ? null : masonry(x, y, z) : null;
        });

        throne();
    }

    private BlockState deck(int x, int z) {
        double r = Math.hypot(x, z - ARENA_Z);
        for (int ring : new int[]{8, 18, 30}) if (Math.abs(r - ring) < 0.55) return (x + z) % 3 == 0 ? rune() : of(BeyondBlocks.VOIDSTONE_BRICKS);
        if (r < 1.5) return rune();
        // Three lines, one for each school, from the center to the last circle
        double angle = Math.atan2(z - ARENA_Z, x);
        for (int i = 0; i < 3; i++) if (r > 8 && r < 30 && Math.abs(Math.sin(angle - Math.PI * 2 * i / 3)) * r < 0.6 && Math.cos(angle - Math.PI * 2 * i / 3) > 0) return chiseled();
        return pavement(x, ARENA, z);
    }

    /** Two steps, the seat, and the broken crown behind it, which is seen from far away. */
    private void throne() {
        for (int step = 1; step <= 2; step++) {
            int s = step, x1 = -26 - s, half = 9 - s * 2;
            fill(-36, ARENA + s, ARENA_Z - half, x1, ARENA + s, ARENA_Z + half, (x, y, z) -> x == x1 ? stairs(Direction.WEST) : z == ARENA_Z - half ? stairs(Direction.SOUTH) : z == ARENA_Z + half ? stairs(Direction.NORTH) : pavement(x, y, z));
        }
        BlockPos at = layout.throne();
        set(-32, ARENA + 3, ARENA_Z, of(CitadelBlocks.THRONE_OF_CONVERGENCE).setValue(ThroneBlock.FACING, Direction.EAST));
        if (box.isInside(at) && level.getBlockEntity(at) instanceof ThroneBlockEntity entity) entity.link(layout);
        for (int side : new int[]{-1, 1}) {
            column(-33, ARENA + 3, ARENA + 8, ARENA_Z + side * 4);
            set(-33, ARENA + 9, ARENA_Z + side * 4, crystal());
        }
        fill(-37, ARENA + 1, ARENA_Z - 14, -36, ARENA + 34, ARENA_Z + 14, (x, y, z) -> {
            int side = Math.abs(z - ARENA_Z), up = y - ARENA;
            double ring = Math.hypot(side, up - 13);
            // Wall, circle of light and five blades over it
            if (Math.abs(ring - 7) < 0.6) return x == -36 ? rune() : bricks();
            if (ring < 6.4) return ring < 1.5 || side == 0 || up == 13 ? x == -37 ? crystal() : null : null;
            if (up <= 14 && side <= 11) return masonry(x, y, z);
            int blade = side <= 2 ? 34 : side >= 5 && side <= 7 ? 28 : side >= 9 && side <= 11 ? 22 : 0, middle = side <= 2 ? 0 : side <= 7 ? 6 : 10;
            return up <= blade - Math.abs(side - middle) * 4 && ring > 6 ? up > blade - 5 ? crystal() : of(BeyondBlocks.VOIDSTONE_BRICKS) : null;
        });
    }

    // ------------------------------------------------------------------ ways between regions

    private void doors() {
        // Main door of the hall
        fill(-4, 1, 29, 4, 9, 30, (x, y, z) -> y <= 9 - Math.max(0, Math.abs(x) - 1) ? AIR : null);
        for (int side : new int[]{-1, 1}) {
            int a = side < 0 ? -28 : 21, b = side < 0 ? -21 : 28;
            corridor(a, 0, 10, b, 14);
            corridor(a, GALLERY, 23, b, 26);
            corridor(a, UPPER, 23, b, 26);
            // From the walls to the galleries
            int x = side * 55;
            open(x - 1, GALLERY + 1, 29, x + 1, GALLERY + 3, 31);
            fill(x - 1, GALLERY, 29, x + 1, GALLERY, 31, (w, y, z) -> pavement(w, y, z));
            open(x - 1, GALLERY + 1, 54, x + 1, GALLERY + 3, 60);
            // Not through the stairs of the towers, one of which goes on
            fill(side < 0 ? -52 : 5, GALLERY + 1, 58, side < 0 ? -5 : 52, GALLERY + 3, 60, (w, y, z) -> Math.hypot(Math.abs(w) - 11, z - 59) > SPIRAL ? AIR : null);
            spiralDoor(side * 11);
        }
        fill(-5, GALLERY, 58, 5, GALLERY, 60, (x, y, z) -> pavement(x, y, z));
        // Out to the terrace over the foundry there is no more hall
        open(26, UPPER + 1, 23, 29, UPPER + 4, 26);
        // To the study
        open(-46, GALLERY + 1, -2, -45, GALLERY + 3, -1);
        // Under the arena
        open(-3, 1, -3, 3, 5, -1);
        fill(-3, 0, -3, 3, 0, -1, (x, y, z) -> pavement(x, y, z));
        // Between the shaft and the undercroft, and out of the turret
        open(-25, 1, -10, -23, 3, -8);
        open(-25, ARENA + 1, -11, -23, ARENA + 3, -8);
        open(-31, ARENA + 1, -16, -28, ARENA + 3, -12);
    }

    /** From the towers to the courtyard and to the walk of the wall. */
    private void spiralDoor(int cx) {
        open(cx - 1, 1, 52, cx + 1, 3, 55);
        open(cx - 7, GALLERY + 1, 58, cx - 4, GALLERY + 3, 60);
        open(cx + 4, GALLERY + 1, 58, cx + 7, GALLERY + 3, 60);
    }

    /** Walled passage along x between two buildings. */
    private void corridor(int x0, int floor, int z0, int x1, int z1) {
        fill(x0, floor, z0 - 1, x1, floor + 5, z1 + 1, (x, y, z) -> {
            boolean gap = Math.abs(x) > 23 && Math.abs(x) < 26;
            if (y == floor) return pavement(x, y, z);
            if (z < z0 || z > z1 || y == floor + 5) return gap ? masonry(x, y, z) : null;
            return AIR;
        });
        if (floor > 0) return;
        for (int x : new int[]{x0 < 0 ? -25 : 24}) fill(x, 1, z0 - 1, x + 1, 4, z1 + 1, (a, y, z) -> z < z0 || z > z1 ? masonry(a, y, z) : null);
    }

    // ------------------------------------------------------------------ inhabitants

    private void inhabitants() {
        int g = GALLERY + 1, u = UPPER + 1;
        wraith(-24, 1, 38);
        wraith(22, 1, 50);
        wraith(8, 1, 36);
        sentinel(-8, 1, 53);
        sentinel(9, 1, 40);
        sentinel(-30, 1, 48);
        sentinel(45, 1, 50);
        wraith(-45, 1, 50);
        sentinel(-30, g, 59);
        sentinel(32, g, 59);
        wraith(15, u, 59);

        sentinel(-10, 1, 10);
        sentinel(10, 1, 18);
        mage(0, 1, 24);
        sentinel(-18, g, 24);
        mage(12, g, 2);
        mage(-12, u, 2);
        sentinel(18, u, 25);

        wraith(-33, 1, 14);
        mage(-45, 1, 14);
        wraith(-60, 1, 22);
        wraith(-54, g, 22);
        mage(-34, g, 13);
        wraith(-48, g, 6);
        mage(-55, u, 14);
        wraith(-36, u, 22);
        mage(-45, u, 22);

        colossus(39, 1, 24);
        sentinel(32, 1, 12);
        sentinel(58, 1, 14);
        wraith(40, -6, 17);
        colossus(59, g, 20);
        sentinel(32, g, 20);
        sentinel(45, g, 4);
        sentinel(40, u, 18);
        mage(54, u, 8);

        colossus(53, u, -20);
        mage(57, u, -24);
        mage(50, u, -14);
        wraith(56, g, -15);
        mage(52, TERRACE + 1, -40);
        mage(56, TERRACE + 1, -46);
        sentinel(54, TERRACE + 1, -36);

        sentinel(-12, 1, -12);
        sentinel(12, 1, -21);
        colossus(4, 1, -21);
        mage(-20, 1, -21);
        wraith(17, 1, -12);
    }
}
