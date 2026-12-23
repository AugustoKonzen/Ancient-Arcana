package com.ancientarcana.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything is in a Ruined Sanctuary. Local coordinates have the nave at the origin, the entrance at positive z and
 * the boss at negative z; the whole building is then turned by the rotation.
 *
 * @param origin block of the floor under the middle of the closed door
 */
public record SanctuaryLayout(BlockPos origin, Rotation rotation, long seed) {
    /** Half width and height of the monumental door, which is in the wall at {@link #GATE_Z}. */
    static final int GATE_HALF = 3, GATE_HEIGHT = 9, GATE_Z = -1;
    /** Center of the arena, on the z axis, and its radius inside the walls. */
    static final int ARENA_Z = -28, ARENA_RADIUS = 20;
    /** Center of the bell tower, and the floor from which the bell is reached. */
    static final int TOWER_X = -35, TOWER_Z = -10, BELFRY = 44;

    public BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(rotation)); }

    public BlockPos local(BlockPos world) {
        return world.subtract(origin).rotate(switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        });
    }

    public BlockPos entrance() { return at(0, 1, 52); }
    public BlockPos bell() { return at(TOWER_X, BELFRY + 2, TOWER_Z); }
    public BlockPos altar() { return at(0, 1, ARENA_Z); }
    /** Where the boss waits, or returns. */
    public BlockPos throne() { return at(0, 1, ARENA_Z - 6); }

    public List<BlockPos> gate() {
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = -GATE_HALF; x <= GATE_HALF; x++) for (int y = 1; y <= GATE_HEIGHT; y++) blocks.add(at(x, y, GATE_Z));
        return blocks;
    }

    /** The runes that answer to the bell: around it, along the nave and on both sides of the door. */
    public List<BlockPos> runes() {
        List<BlockPos> blocks = new ArrayList<>();
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{10, 18, 26, 34}) blocks.add(at(side * 2, 0, z));
            for (int y : new int[]{2, 5, 8}) blocks.add(at(side * (GATE_HALF + 1), y, GATE_Z));
            for (int z : new int[]{-3, 3}) blocks.add(at(TOWER_X + side * 3, BELFRY, TOWER_Z + z));
        }
        blocks.add(at(0, GATE_HEIGHT + 1, GATE_Z));
        return blocks;
    }

    /** Deterministic value in [0, 1) for a local position; salt separates independent decisions. */
    float noise(int x, int y, int z, int salt) { return new TempleLayout(BlockPos.ZERO, 0, seed).noise(x, y, z, salt); }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Origin", NbtUtils.writeBlockPos(origin));
        tag.putInt("Rotation", rotation.ordinal());
        tag.putLong("Seed", seed);
        return tag;
    }

    public static SanctuaryLayout load(CompoundTag tag) {
        return new SanctuaryLayout(NbtUtils.readBlockPos(tag.getCompound("Origin")), Rotation.values()[Math.floorMod(tag.getInt("Rotation"), 4)], tag.getLong("Seed"));
    }
}
