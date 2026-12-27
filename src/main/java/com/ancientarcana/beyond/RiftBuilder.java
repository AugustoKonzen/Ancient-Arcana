package com.ancientarcana.beyond;

import com.ancientarcana.beyond.RiftData.Endpoint;
import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Finds, builds and mends the ends of portals, and the places next to them where one can stand. */
public final class RiftBuilder {
    /** Half width of the platform, and how far it goes behind the altar and beyond the frame. */
    private static final int HALF = 4, BACK = -2, FRONT = 8;
    private static final int STEP = 24, RINGS = 14, DISTANCE = 32;

    private RiftBuilder() {}

    // ------------------------------------------------------------------ place

    /** Flat ground close to the same coordinates, asked to the generator without generating anything. Falls back to a platform in the open. */
    @Nullable
    public static Endpoint reserve(ServerLevel beyond, BlockPos origin, Direction facing, RiftData data) {
        BlockPos center = beyond.getWorldBorder().clampToBounds(origin.getX(), 0, origin.getZ());
        BlockPos open = null;
        for (int ring = 0; ring <= RINGS; ring++) for (int i = -ring; i <= ring; i++) for (int j = -ring; j <= ring; j += Math.abs(i) == ring || ring == 0 ? 1 : 2 * ring) {
            BlockPos at = center.offset(i * STEP, 0, j * STEP);
            if (!beyond.getWorldBorder().isWithinBounds(at) || isTaken(at, data)) continue;
            if (open == null) open = at;
            int y = height(beyond, at);
            if (y < 40 || y > 260) continue;
            boolean flat = true;
            for (int x = -HALF; flat && x <= HALF; x += 2 * HALF) for (int z = BACK; flat && z <= FRONT; z += FRONT - BACK) {
                flat = Math.abs(height(beyond, ConvergenceStructure.FRAME.at(at, facing, new BlockPos(x, 0, z))) - y) <= 3;
            }
            if (flat) return new Endpoint(RiftData.BEYOND, at.atY(y), facing, ConvergenceStructure.FRAME, true);
        }
        return open == null ? null : new Endpoint(RiftData.BEYOND, open.atY(140), facing, ConvergenceStructure.FRAME, true);
    }

    private static int height(ServerLevel level, BlockPos at) {
        return level.getChunkSource().getGenerator().getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
    }

    private static boolean isTaken(BlockPos at, RiftData data) {
        for (RiftData.Portal portal : data.portals()) {
            if (Math.max(Math.abs(portal.destination.altar.getX() - at.getX()), Math.abs(portal.destination.altar.getZ() - at.getZ())) < DISTANCE) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ building

    /** Builds the far end, closed. It rises above anything that is not natural ground. */
    static void build(ServerLevel level, Endpoint end, RiftData data) {
        int limit = level.getMaxBuildHeight() - 10;
        BlockPos planned = end.altar;
        while (end.altar.getY() < limit && !isWild(level, end)) end.altar = end.altar.above();
        // Nowhere up to the sky: there is only what is above the ground left.
        if (end.altar.getY() >= limit) end.altar = planned.atY(Math.min(limit, level.getHeight(Heightmap.Types.WORLD_SURFACE, planned.getX(), planned.getZ()) + 2));
        for (int x = -HALF; x <= HALF; x++) for (int z = BACK; z <= FRONT; z++) {
            for (int y = 6; y >= 0; y--) {
                BlockPos pos = end.at(x, y, z);
                if (isNatural(level, pos) && !level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        layFloor(level, end);
        mend(level, end);
        data.setDirty();
    }

    /** Whether the whole place, and a little around it, is as the world made it, without water to let loose. */
    private static boolean isWild(ServerLevel level, Endpoint end) {
        for (int x = -HALF - 1; x <= HALF + 1; x++) for (int z = BACK - 1; z <= FRONT + 1; z++) for (int y = -1; y <= 6; y++) {
            BlockPos pos = end.at(x, y, z);
            if (!isNatural(level, pos) || y >= 0 && !level.getFluidState(pos).isEmpty()) return false;
        }
        return true;
    }

    private static boolean isNatural(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(ModTags.BEYOND_NATURAL) || state.is(Blocks.WATER) || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /** Arcane Stone wherever the platform has nothing to stand on. */
    private static void layFloor(ServerLevel level, Endpoint end) {
        for (int x = -HALF; x <= HALF; x++) for (int z = BACK; z <= FRONT; z++) {
            BlockPos pos = end.at(x, -1, z);
            BlockState state = level.getBlockState(pos);
            if (state.canBeReplaced() || state.is(ModTags.BEYOND_NATURAL) && !state.isFaceSturdy(level, pos, Direction.UP)) level.setBlock(pos, BeyondBlocks.ARCANE_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Puts back altar and frame of a conjured end where there is room for them, and never over somebody's blocks. What it places drops nothing. */
    static void mend(ServerLevel level, Endpoint end) {
        for (ConvergenceStructure.Part part : end.shape.parts()) {
            BlockPos pos = end.at(part.offset());
            BlockState state = level.getBlockState(pos);
            if (!part.matches(state) && state.canBeReplaced()) level.setBlock(pos, part.state(end.facing).setValue(ConvergenceStoneBlock.BOUND, true), Block.UPDATE_ALL);
        }
    }

    // ------------------------------------------------------------------ arrival

    record Spot(Vec3 pos, float yaw) {}

    /** Where to come out of an end, looking away from it, or null if no place around is safe. */
    @Nullable
    static Spot arrival(ServerLevel level, Endpoint end) {
        Spot spot = beside(level, end);
        if (spot == null && end.conjured) {
            layFloor(level, end);
            spot = beside(level, end);
        }
        if (spot != null) return spot;
        BlockPos usual = end.shape.exits().get(0);
        Vec3 around = around(level, end.at(usual), 12);
        return around == null ? null : new Spot(around, end.shape.away(usual, end.facing).toYRot());
    }

    @Nullable
    private static Spot beside(ServerLevel level, Endpoint end) {
        for (BlockPos exit : end.shape.exits()) for (int y : new int[]{0, -1, 1}) {
            BlockPos feet = end.at(exit.above(y));
            if (isSafe(level, feet, 3)) return new Spot(Vec3.atBottomCenterOf(feet), end.shape.away(exit, end.facing).toYRot());
        }
        return null;
    }

    /** Closest safe place around a point. */
    @Nullable
    static Vec3 around(ServerLevel level, BlockPos center, int radius) {
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if ((best == null || pos.distSqr(center) < best.distSqr(center)) && isSafe(level, pos, 2)) best = pos.immutable();
        }
        return best == null ? null : Vec3.atBottomCenterOf(best);
    }

    private static boolean isSafe(ServerLevel level, BlockPos feet, int height) {
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS) || !level.getWorldBorder().isWithinBounds(feet)) return false;
        for (int y = 0; y < height; y++) {
            BlockState state = level.getBlockState(feet.above(y));
            if (!state.getFluidState().isEmpty() || state.is(BeyondBlocks.ARCANE_RIFT.get()) || state.is(net.minecraft.tags.BlockTags.FIRE) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH)
                    || !state.getCollisionShape(level, feet.above(y)).isEmpty()) return false;
        }
        return level.noCollision(EntityType.PLAYER.getAABB(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5));
    }
}
