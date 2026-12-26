package com.ancientarcana.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.OptionalDouble;

public final class Ground {
    private Ground() {}

    /** Height of the walkable surface closest to y in the given column, searching up and down. */
    public static OptionalDouble find(Level level, double x, double y, double z, int reach) {
        BlockPos start = BlockPos.containing(x, y + 0.01, z);
        for (int d = 0; d <= reach; d++) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                BlockPos below = start.above(d * sign).below();
                VoxelShape shape = level.getBlockState(below).getCollisionShape(level, below);
                VoxelShape above = level.getBlockState(below.above()).getCollisionShape(level, below.above());
                if (!shape.isEmpty() && above.isEmpty()) return OptionalDouble.of(below.getY() + shape.max(net.minecraft.core.Direction.Axis.Y));
                if (d == 0) break;
            }
        }
        // Slabs, carpets and similar partial blocks at feet level
        VoxelShape feet = level.getBlockState(start).getCollisionShape(level, start);
        return feet.isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(start.getY() + feet.max(net.minecraft.core.Direction.Axis.Y));
    }

    /** Closest place around a block where such a creature can stand, or null. {@code visible} leaves out what is behind a wall. */
    @Nullable
    public static Vec3 free(ServerLevel level, EntityType<?> type, BlockPos center, int radius, boolean visible) {
        Vec3 from = Vec3.atBottomCenterOf(center).add(0, 1.5, 0), best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -3, -radius), center.offset(radius, 2, radius))) {
            Vec3 at = Vec3.atBottomCenterOf(pos);
            // Better beside it than on it, or on something else
            double distance = at.subtract(from).horizontalDistance() + Math.abs(at.y - center.getY()) * 2 + (pos.getY() > center.getY() ? 4 : 0);
            if (distance >= least || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !level.noCollision(type.getAABB(at.x, at.y, at.z))) continue;
            if (visible && level.clip(new ClipContext(from, at.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getType() != HitResult.Type.MISS) continue;
            least = distance;
            best = at;
        }
        return best;
    }
}
