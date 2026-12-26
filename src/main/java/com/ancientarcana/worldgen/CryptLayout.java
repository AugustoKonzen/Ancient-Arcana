package com.ancientarcana.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Rotation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Plan of a Forgotten Crypt. Local coordinates have the surface at y 0 and the door of the mausoleum at positive z; everything
 * is then turned by the rotation. The rooms are the empty {@link Space}s: whatever surrounds one, and is not in another, is wall.
 *
 * @param origin block of the surface over the chasm that joins the three levels
 */
public record CryptLayout(BlockPos origin, Rotation rotation, long seed) {
    public enum Region { HALL, ARCHIVE, OSSUARY, CHAMBER }

    /** Floors of the three levels, and of the last chamber. */
    static final int HALL = -16, ARCHIVE = -29, OSSUARY = -44, CHAMBER = -48;
    static final int CHAMBER_Z = 33;
    private static final double CHAMBER_RADIUS = 21.3;
    static final int REACH = 51, NORTH = -47, SOUTH = 55, DEEPEST = -51;

    sealed interface Space {
        Region region();
        /** Bounds of the empty part: least x, y, z and greatest x, y, z. */
        int[] box();
        boolean contains(int x, int y, int z);
    }

    record Room(Region region, int... box) implements Space {
        @Override
        public boolean contains(int x, int y, int z) { return x >= box[0] && y >= box[1] && z >= box[2] && x <= box[3] && y <= box[4] && z <= box[5]; }
    }

    /** Goes down one block for each one it advances along z from its first step; {@code top} is the floor it leaves. */
    record Flight(Region region, int x0, int x1, int z, int direction, int top, int steps) implements Space {
        private static final int HEADROOM = 5;

        /** Height of the step itself. */
        int step(int z) { return top - (z - this.z) * direction; }

        @Override
        public int[] box() {
            int end = z + (steps - 1) * direction;
            return new int[]{x0, top - steps + 1, Math.min(z, end), x1, top + HEADROOM, Math.max(z, end)};
        }

        @Override
        public boolean contains(int x, int y, int z) {
            int i = (z - this.z) * direction;
            return x >= x0 && x <= x1 && i >= 0 && i < steps && y >= step(z) && y <= step(z) + HEADROOM;
        }
    }

    /** The last chamber, round and vaulted. */
    record Rotunda(Region region) implements Space {
        @Override public int[] box() { return new int[]{-21, CHAMBER + 1, CHAMBER_Z - 21, 21, CHAMBER + 16, CHAMBER_Z + 21}; }

        @Override
        public boolean contains(int x, int y, int z) {
            double r = Math.hypot(x, z - CHAMBER_Z);
            return y > CHAMBER && r <= CHAMBER_RADIUS && y <= CHAMBER + 14 + 2.5 * Math.sqrt(1 - r * r / 460);
        }
    }

    static final List<Space> SPACES = new ArrayList<>();
    /** Way in from the surface. */
    static final Flight DESCENT = new Flight(Region.HALL, -2, 2, 35, -1, 0, -HALL);
    static final List<Flight> FLIGHTS;

    /** A room by its floor, height and extent. */
    private static void room(Region region, int floor, int height, int x0, int z0, int x1, int z1) { SPACES.add(new Room(region, x0, floor + 1, z0, x1, floor + height, z1)); }

    static {
        // The chasm, open through the three levels
        room(Region.OSSUARY, OSSUARY, 36, -9, -16, 9, 2);

        // Hall of the Dead: a ring around the chasm and three galleries around the ring
        room(Region.HALL, HALL, 7, -12, 10, 12, 19);
        room(Region.HALL, HALL, 7, -17, -22, 17, 6);
        room(Region.HALL, HALL, 7, -46, -42, -34, 19);
        room(Region.HALL, HALL, 7, 34, -42, 46, 19);
        room(Region.HALL, HALL, 7, -34, -42, 34, -33);
        for (int side : new int[]{-1, 1}) {
            passage(Region.HALL, HALL, side * 12, 13, side * 34, 16);
            passage(Region.HALL, HALL, side * 17, -9, side * 34, -6);
            // Side crypts
            room(Region.HALL, HALL, 5, side < 0 ? -31 : 21, -1, side < 0 ? -21 : 31, 9);
            room(Region.HALL, HALL, 5, side < 0 ? -31 : 21, -27, side < 0 ? -21 : 31, -13);
            passage(Region.HALL, HALL, side * 25, 9, side * 27, 13);
            passage(Region.HALL, HALL, side * 25, -13, side * 27, -9);
        }
        passage(Region.HALL, HALL, -2, 6, 2, 10);
        passage(Region.HALL, HALL, -2, -33, 2, -22);
        passage(Region.HALL, HALL, -27, -33, -25, -27);
        room(Region.HALL, HALL, 4, -16, -31, -6, -26); // hidden

        // Archive of Souls
        room(Region.ARCHIVE, ARCHIVE, 9, -17, -22, 17, 6);
        room(Region.ARCHIVE, ARCHIVE, 9, -46, -20, -20, 16);
        room(Region.ARCHIVE, ARCHIVE, 9, 20, -20, 46, -1);
        room(Region.ARCHIVE, ARCHIVE, 6, 20, 4, 46, 16);
        room(Region.ARCHIVE, ARCHIVE, 9, -30, -44, 30, -28);
        passage(Region.ARCHIVE, ARCHIVE, -20, -9, -17, -5);
        passage(Region.ARCHIVE, ARCHIVE, 17, -9, 20, -5);
        passage(Region.ARCHIVE, ARCHIVE, 17, 4, 20, 6);
        passage(Region.ARCHIVE, ARCHIVE, 30, -1, 34, 4);
        passage(Region.ARCHIVE, ARCHIVE, -2, -28, 2, -22);
        passage(Region.ARCHIVE, ARCHIVE, -29, -28, -25, -20);
        passage(Region.ARCHIVE, ARCHIVE, 25, -28, 29, -20);
        room(Region.ARCHIVE, ARCHIVE, 5, -46, -28, -38, -22); // hidden

        // Ossuary Depths
        room(Region.OSSUARY, OSSUARY, 12, -17, -22, 17, 6);
        room(Region.OSSUARY, OSSUARY, 12, -46, -22, -22, 18);
        room(Region.OSSUARY, OSSUARY, 12, 22, -22, 46, 18);
        room(Region.OSSUARY, OSSUARY, 12, -34, -46, 34, -30);
        room(Region.OSSUARY, OSSUARY - 6, 6, -38, -22, -31, 18); // burial trench
        room(Region.OSSUARY, OSSUARY, 6, -46, -46, -38, -34);
        room(Region.OSSUARY, OSSUARY, 6, 38, -46, 46, -34);
        for (int side : new int[]{-1, 1}) {
            passage(Region.OSSUARY, OSSUARY, side * 17, -10, side * 22, -5);
            passage(Region.OSSUARY, OSSUARY, side * 28, -30, side * 32, -22);
            passage(Region.OSSUARY, OSSUARY, side * 34, -42, side * 38, -39);
        }
        passage(Region.OSSUARY, OSSUARY, -3, -30, 3, -22);
        room(Region.OSSUARY, OSSUARY, 5, 29, 20, 39, 26); // hidden

        // Sepulchral Chamber
        room(Region.OSSUARY, OSSUARY, 7, -3, 5, 3, 7);
        SPACES.add(new Rotunda(Region.CHAMBER));

        // Stairs, each with its landings
        FLIGHTS = List.of(DESCENT, new Flight(Region.HALL, -50, -48, 7, -1, HALL, HALL - ARCHIVE), new Flight(Region.HALL, 48, 50, -17, 1, HALL, HALL - ARCHIVE),
                new Flight(Region.ARCHIVE, -50, -48, 12, -1, ARCHIVE, ARCHIVE - OSSUARY), new Flight(Region.ARCHIVE, 48, 50, 13, -1, ARCHIVE, ARCHIVE - OSSUARY),
                new Flight(Region.CHAMBER, -3, 3, 8, 1, OSSUARY, OSSUARY - CHAMBER));
        SPACES.addAll(FLIGHTS);
        landing(Region.HALL, HALL, -1, 8);
        landing(Region.ARCHIVE, ARCHIVE, -1, -8);
        landing(Region.HALL, HALL, 1, -20);
        landing(Region.ARCHIVE, ARCHIVE, 1, -4);
        landing(Region.ARCHIVE, ARCHIVE, -1, 13);
        landing(Region.OSSUARY, OSSUARY, -1, -5);
        landing(Region.ARCHIVE, ARCHIVE, 1, 14);
        landing(Region.OSSUARY, OSSUARY, 1, -4);
    }

    private static void passage(Region region, int floor, int xa, int z0, int xb, int z1) { room(region, floor, 5, Math.min(xa, xb), z0, Math.max(xa, xb), z1); }
    private static void landing(Region region, int floor, int side, int z) { passage(region, floor, side * 47, z, side * 50, z + 2); }

    static boolean isOpen(int x, int y, int z) {
        for (Space space : SPACES) if (space.contains(x, y, z)) return true;
        return false;
    }

    /** Region of an empty place, or null for solid ground. */
    @Nullable
    static Region regionAt(BlockPos local) {
        for (Space space : SPACES) if (space.contains(local.getX(), local.getY(), local.getZ())) return space.region();
        return null;
    }

    // ------------------------------------------------------------------ places

    public BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(rotation)); }

    public BlockPos local(BlockPos world) {
        return world.subtract(origin).rotate(switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        });
    }

    public BlockPos entrance() { return at(0, 1, 47); }
    /** Head of the sarcophagus of the Lich, on its dais; the foot is one block to the south. */
    public BlockPos sarcophagus() { return at(0, CHAMBER + 2, CHAMBER_Z - 1); }

    /** Braziers that answer to the awakening. */
    public List<BlockPos> braziers() {
        List<BlockPos> blocks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * i / 4;
            blocks.add(at((int) Math.round(Math.cos(angle) * 9), CHAMBER + 1, CHAMBER_Z + (int) Math.round(Math.sin(angle) * 9)));
        }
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

    public static CryptLayout load(CompoundTag tag) {
        return new CryptLayout(NbtUtils.readBlockPos(tag.getCompound("Origin")), Rotation.values()[Math.floorMod(tag.getInt("Rotation"), 4)], tag.getLong("Seed"));
    }
}
