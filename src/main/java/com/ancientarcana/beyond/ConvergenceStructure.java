package com.ancientarcana.beyond;

import com.ancientarcana.registry.BeyondBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Shapes of the places where a rift can open: one definition for the ritual, the portals, the projection and the plans of the grimoire.
 * Local coordinates start at the altar, with Y upwards.
 */
public enum ConvergenceStructure {
    /**
     * The round altar of the ritual, 11 blocks wide. The way in is from the south, the side without a
     * pedestal; the whole may be turned to any side, however the altar was placed. The rift opens over the altar, without a frame.
     */
    CIRCLE(-1),
    /**
     * an altar before a vertical frame, which stands ahead of it (+Z). It is what the magic builds on the other side, and how
     * the first portals were made; no ritual accepts it anymore.
     */
    FRAME(1);

    public enum Kind {
        ALTAR(BeyondBlocks.CONVERGENCE_ALTAR), PEDESTAL(BeyondBlocks.CORE_PEDESTAL), STONE(BeyondBlocks.CONVERGENCE_STONE), BRICKS(BeyondBlocks.CONVERGENCE_BRICKS),
        RUNE(BeyondBlocks.CONVERGENCE_RUNE), PILLAR(BeyondBlocks.CONVERGENCE_PILLAR), SLAB(BeyondBlocks.CONVERGENCE_SLAB);

        private final Supplier<? extends Block> block;

        Kind(Supplier<? extends Block> block) { this.block = block; }

        public Block block() { return block.get(); }
    }

    /** A block to be built. */
    public record Part(BlockPos offset, Kind kind) {
        /** What belongs here, for display and for repairs. */
        public BlockState state(Direction facing) {
            BlockState state = kind.block().defaultBlockState();
            return kind == Kind.ALTAR ? state.setValue(ConvergenceAltarBlock.FACING, facing) : state;
        }

        /** How the altar itself is turned makes no difference. */
        public boolean matches(BlockState state) {
            if (!state.is(kind.block())) return false;
            return switch (kind) {
                case SLAB -> state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
                case PILLAR -> state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y;
                default -> true;
            };
        }
    }

    /** The pedestals of the circle. Any Core may be on any of them. */
    public static final List<BlockPos> PEDESTALS = List.of(new BlockPos(-3, 0, 0), new BlockPos(0, 0, -3), new BlockPos(3, 0, 0));

    private final int depth;
    private final List<Part> parts = new ArrayList<>();
    private final List<BlockPos> interior = new ArrayList<>(), access = new ArrayList<>(), exits = new ArrayList<>();
    private final Set<BlockPos> volume = new HashSet<>();

    ConvergenceStructure(int depth) { this.depth = depth; }

    static {
        CIRCLE.layCircle();
        FRAME.layFrame();
        for (ConvergenceStructure shape : values()) {
            shape.parts.forEach(p -> shape.volume.add(p.offset));
            shape.volume.addAll(shape.interior);
        }
    }

    private void layCircle() {
        for (int z = -5; z <= 5; z++) for (int x = -5; x <= 5; x++) if (Math.abs(x) + Math.abs(z) <= 8) add(x, -2, z, Kind.BRICKS);
        for (int z = -4; z <= 4; z++) for (int x = -4; x <= 4; x++) {
            int ax = Math.abs(x), az = Math.abs(z);
            if (ax + az > 6) continue;
            boolean rim = ax == 4 || az == 4 || ax + az == 6, rune = ax % 2 == 0 && az % 2 == 0 && Math.max(ax, az) == 2;
            add(x, -1, z, rim ? Kind.STONE : rune ? Kind.RUNE : Kind.BRICKS);
        }
        add(0, 0, 0, Kind.ALTAR);
        PEDESTALS.forEach(p -> parts.add(new Part(p, Kind.PEDESTAL)));
        for (int y = 0; y <= 2; y++) for (int z = -3; z <= 3; z += 6) for (int x = -3; x <= 3; x += 6) add(x, y, z, y == 2 ? Kind.SLAB : Kind.PILLAR);
        for (int y = 1; y <= 4; y++) for (int x = -1; x <= 1; x++) interior.add(new BlockPos(x, y, 0));
        for (int z = 1; z <= 2; z++) for (int y = 0; y <= 1; y++) access.add(new BlockPos(0, y, z));
        for (int[] at : new int[][]{{0, 3}, {1, 3}, {-1, 3}, {0, 2}, {0, 4}, {1, 2}, {-1, 2}, {0, -2}, {1, -2}, {-1, -2}}) exits.add(new BlockPos(at[0], 0, at[1]));
    }

    private void layFrame() {
        add(0, 0, 0, Kind.ALTAR);
        for (int y = 0; y <= 5; y++) for (int x = -2; x <= 2; x++) {
            if (y == 0 || y == 5 || Math.abs(x) == 2) add(x, y, 3, Kind.STONE);
            else interior.add(new BlockPos(x, y, 3));
        }
        for (int[] at : new int[][]{{0, 5}, {1, 5}, {-1, 5}, {0, 6}, {0, 4}, {0, 1}, {1, 1}, {-1, 1}, {2, 1}, {-2, 1}}) exits.add(new BlockPos(at[0], 0, at[1]));
    }

    private void add(int x, int y, int z, Kind kind) { parts.add(new Part(new BlockPos(x, y, z), kind)); }

    // ------------------------------------------------------------------ shape

    /** Everything that must be there, from the ground up. */
    public List<Part> parts() { return parts; }
    public int count(Kind kind) { return (int) parts.stream().filter(p -> p.kind == kind).count(); }
    /** Where the rift opens. */
    public List<BlockPos> interior() { return interior; }
    /** What must be passable besides the rift. */
    public List<BlockPos> access() { return access; }
    /** Where to come out, best first. */
    List<BlockPos> exits() { return exits; }

    /** Where someone at one of the exits looks, with their back to the rift. */
    Direction away(BlockPos exit, Direction facing) { return exit.getZ() > interior.get(0).getZ() == depth > 0 ? facing : facing.getOpposite(); }

    public BlockPos at(BlockPos altar, Direction facing, BlockPos local) {
        return altar.relative(facing, depth * local.getZ()).relative(facing.getCounterClockWise(), depth * local.getX()).above(local.getY());
    }

    /** The opposite of {@link #at}. */
    private BlockPos local(BlockPos altar, Direction facing, BlockPos pos) {
        BlockPos d = pos.subtract(altar);
        Direction side = facing.getCounterClockWise();
        return new BlockPos(depth * (d.getX() * side.getStepX() + d.getZ() * side.getStepZ()), d.getY(), depth * (d.getX() * facing.getStepX() + d.getZ() * facing.getStepZ()));
    }

    /** Whether the position belongs to a structure, the space of its rift included. */
    boolean covers(BlockPos altar, Direction facing, BlockPos pos) { return altar.distManhattan(pos) <= 12 && volume.contains(local(altar, facing, pos)); }

    boolean isPart(BlockPos altar, Direction facing, BlockPos pos) { return covers(altar, facing, pos) && !encloses(altar, facing, pos); }

    boolean encloses(BlockPos altar, Direction facing, BlockPos pos) { return altar.distManhattan(pos) <= 12 && interior.contains(local(altar, facing, pos)); }

    // ------------------------------------------------------------------ in the world

    /** The first part that is not as it should, or null. */
    @Nullable
    public Part firstWrong(BlockGetter level, BlockPos altar, Direction facing) {
        for (Part part : parts) if (!part.matches(level.getBlockState(at(altar, facing, part.offset)))) return part;
        return null;
    }

    public int countWrong(BlockGetter level, BlockPos altar, Direction facing) {
        int wrong = 0;
        for (Part part : parts) if (!part.matches(level.getBlockState(at(altar, facing, part.offset)))) wrong++;
        return wrong;
    }

    /** The side to which what was built is turned: that with the least left to do. */
    public Direction orientation(BlockGetter level, BlockPos altar, Direction preferred) {
        Direction best = preferred;
        int least = countWrong(level, altar, preferred);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (least == 0) break;
            int wrong = countWrong(level, altar, side);
            if (wrong < least) {
                least = wrong;
                best = side;
            }
        }
        return best;
    }

    public boolean isComplete(BlockGetter level, BlockPos altar, Direction facing) { return firstWrong(level, altar, facing) == null; }

    /** The first block, other than the rift itself, where the rift should be, or null. */
    @Nullable
    public BlockPos firstObstacle(BlockGetter level, BlockPos altar, Direction facing) {
        for (BlockPos local : interior) {
            BlockPos pos = at(altar, facing, local);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(BeyondBlocks.ARCANE_RIFT.get())) return pos;
        }
        return null;
    }

    /** The first block in the way to the altar, or null. */
    @Nullable
    public BlockPos firstBarrier(BlockGetter level, BlockPos altar, Direction facing) {
        for (BlockPos local : access) {
            BlockPos pos = at(altar, facing, local);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return pos;
        }
        return null;
    }
}
