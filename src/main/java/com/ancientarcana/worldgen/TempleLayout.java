package com.ancientarcana.worldgen;

import com.ancientarcana.elemental.Affinity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything is in an Elemental Temple. The hall is at the origin; five wings leave it, the entrance shaft comes
 * down on its south side and the chamber of the boss lies below, reached through the gate in the middle of the hall.
 *
 * @param hall    block under the center of the floor of the hall
 * @param flights sides of the entrance staircase, each rising {@link #FLIGHT} blocks
 */
public record TempleLayout(BlockPos hall, int flights, long seed) {
    /** Half size of the hall, inside its walls. */
    public static final int HALL = 19, HALL_HEIGHT = 12;
    /** Distance of the center of both staircases to the center of the hall. */
    public static final int SHAFT = 25;
    /** Blocks climbed on each side of a square staircase. */
    public static final int FLIGHT = 3;
    public static final int ARENA_FLOOR = -26, ARENA_RADIUS = 18, PASSAGE = -8;
    /** Depth of the pits of the air wing. */
    public static final int PIT = -7;

    // Forward distances in a wing, measured from the wall of the hall: the maze, a corridor and the room of the seal.
    static final int MAZE_END = TempleMaze.ROWS * TempleMaze.CELL, ROOM_C = 59, ROOM_C_END = 71;
    /** Sideways reach of the maze, and half width of the room of the seal. */
    static final int MAZE_LEFT = 15, MAZE_RIGHT = 27, WALL_C = 7;
    static final int SEAL_AT = 67;

    /** Local axes of a wing: forward leads away from the hall, side points away from the other wings. */
    public record Wing(Affinity affinity, Direction forward, Direction side, int offset) {
        /** Position relative to the hall. */
        BlockPos at(int s, int y, int d) {
            // The offset is along X and only used by the two wings that share the south wall.
            return new BlockPos(offset + side.getStepX() * s + forward.getStepX() * (HALL + 1 + d), y, side.getStepZ() * s + forward.getStepZ() * (HALL + 1 + d));
        }
    }

    public static final List<Wing> WINGS = List.of(
            new Wing(Affinity.FIRE, Direction.WEST, Direction.NORTH, 0),
            new Wing(Affinity.ICE, Direction.EAST, Direction.NORTH, 0),
            new Wing(Affinity.AIR, Direction.NORTH, Direction.EAST, 0),
            new Wing(Affinity.EARTH, Direction.SOUTH, Direction.WEST, -16),
            new Wing(Affinity.LIGHTNING, Direction.SOUTH, Direction.EAST, 16));

    public static Wing wing(Affinity affinity) { return WINGS.get(affinity.ordinal()); }

    /** Entrance on the surface, relative to the hall. */
    public BlockPos entrance() { return hall.offset(0, flights * FLIGHT, SHAFT); }

    public BlockPos seal(Affinity affinity) { return hall.offset(wing(affinity).at(0, 2, SEAL_AT)); }

    /** Top of the pillar of the hall that shows the symbol of an affinity; its flame burns when the seal is broken. */
    public BlockPos symbol(Affinity affinity) {
        return hall.offset(switch (affinity) {
            case FIRE -> new BlockPos(-6, 3, -2);
            case ICE -> new BlockPos(6, 3, -2);
            case AIR -> new BlockPos(0, 3, -6);
            case EARTH -> new BlockPos(-4, 3, 5);
            case LIGHTNING -> new BlockPos(4, 3, 5);
        });
    }

    /** Blocks that close the way down. */
    public List<BlockPos> gate() {
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -2; z <= 2; z++) blocks.add(hall.offset(x, 0, z));
        return blocks;
    }

    /** Where the boss waits. */
    public BlockPos throne() { return hall.offset(0, ARENA_FLOOR + 1, 0); }

    /** Better than half of the wings have a treasure room, and every temple has at least one. */
    public boolean hasTreasure(Affinity affinity) {
        return Math.floorMod(seed, 5) == affinity.ordinal() || noise(affinity.ordinal(), 0, 0, 90) < 0.55f;
    }

    /** Deterministic value in [0, 1) for a position relative to the hall; salt separates independent decisions. */
    float noise(int x, int y, int z, int salt) {
        long h = seed ^ (x * 341873128712L + z * 132897987541L + y * 42317861L + salt * 9176201L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) >>> 40) / (float) (1 << 24);
    }
}
