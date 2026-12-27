package com.ancientarcana.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Rotation;

import javax.annotation.Nullable;

/**
 * Plan of an Arcane Citadel. Local coordinates have the pavement of the courtyard at y 0 and the bridge at positive z; everything is then
 * turned by the rotation. From the bridge the way goes up: courtyard, hall, archives and foundry at its sides, causeway, and the arena over
 * all of it. A second way climbs inside, under the arena.
 *
 * @param origin block of the pavement in the middle of the building
 */
public record CitadelLayout(BlockPos origin, Rotation rotation, long seed) {
    public enum Region { BASTION, HALL, ARCHIVES, FOUNDRY, CAUSEWAY, ARENA }

    /** Half of the width, and the extent from the arena to the bridge. */
    static final int REACH = 67, NORTH = -78, SOUTH = 78;
    /** How far the foundations may go down, and the highest spire. */
    static final int DEEPEST = -44, TOP = 72;
    /** Floors of the galleries, the terraces and the arena. */
    static final int GALLERY = 10, UPPER = 20, TERRACE = 24, ARENA = 30;
    /** Middle and half of the side of the arena. */
    static final int ARENA_Z = -40, ARENA_HALF = 37;

    // ------------------------------------------------------------------ places

    public BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(rotation)); }

    public BlockPos local(BlockPos world) {
        return world.subtract(origin).rotate(switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        });
    }

    /** End of the bridge, where the island begins. */
    public BlockPos entrance() { return at(0, 1, SOUTH - 1); }
    public BlockPos throne() { return at(-32, ARENA + 3, ARENA_Z); }
    public Direction throneFacing() { return rotation.rotate(Direction.EAST); }
    /** Where the master of the citadel waits. */
    public BlockPos stand() { return at(-24, ARENA + 1, ARENA_Z); }

    /** Region of a place within the building, or null outside of it. */
    @Nullable
    static Region regionAt(BlockPos local) {
        int x = local.getX(), y = local.getY(), z = local.getZ();
        if (Math.abs(x) > REACH || z < NORTH || z > SOUTH || y < -8 || y > TOP) return null;
        if (z > 30) return Region.BASTION;
        if (z >= -2) return x < -23 ? Region.ARCHIVES : x > 23 ? Region.FOUNDRY : Region.HALL;
        if (Math.abs(x) <= ARENA_HALF + 3 && y >= ARENA - 2) return Region.ARENA;
        return Region.CAUSEWAY;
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

    public static CitadelLayout load(CompoundTag tag) {
        return new CitadelLayout(NbtUtils.readBlockPos(tag.getCompound("Origin")), Rotation.values()[Math.floorMod(tag.getInt("Rotation"), 4)], tag.getLong("Seed"));
    }
}
