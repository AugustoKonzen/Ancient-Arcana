package com.ancientarcana.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;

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
}
