package com.ancientarcana.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Front of energy that advances in a straight line. It is made of lanes less than a block apart, and each one stops at the first whole
 * block it finds, so that a pillar shelters whoever is behind it and nobody else. Nobody is struck twice.
 */
public final class EnergyWave {
    private static final double SPACING = 0.9;

    private final ServerLevel level;
    private final Vec3 origin, forward, right, up;
    private final double width, height;
    private final int columns, rows;
    /** How far each lane got; infinite while nothing has stopped it. */
    private final double[] stopped;
    private final Set<UUID> struck = new HashSet<>();
    private double distance;

    /** @param origin middle of the front at its start */
    public EnergyWave(ServerLevel level, Vec3 origin, Vec3 direction, double width, double height) {
        this.level = level;
        this.origin = origin;
        this.width = width;
        this.height = height;
        forward = direction.normalize();
        Vec3 side = forward.cross(new Vec3(0, 1, 0));
        right = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        up = right.cross(forward);
        columns = lanes(width);
        rows = lanes(height);
        stopped = new double[columns * rows];
        for (int i = 0; i < stopped.length; i++) {
            // One that would begin on the other side of a wall never does.
            stopped[i] = Cover.first(level, origin, start(i)) == null ? Double.POSITIVE_INFINITY : 0;
        }
    }

    private static int lanes(double size) { return Math.max(1, Mth.ceil(size / SPACING - 1.0E-6)) | 1; }
    private static double offset(int lane, int lanes, double size) { return (lane + 0.5) / lanes * size - size / 2; }
    private Vec3 start(int lane) { return at(0, offset(lane % columns, columns, width), offset(lane / columns, rows, height)); }

    public Vec3 at(double ahead, double side, double above) { return origin.add(forward.scale(ahead)).add(right.scale(side)).add(up.scale(above)); }
    public double distance() { return distance; }

    /** Goes on. @return those it found on the way for the first time */
    public Set<LivingEntity> advance(double by, Predicate<LivingEntity> filter) {
        double from = distance;
        distance += by;
        double wide = width / columns / 2, high = height / rows / 2;
        Set<LivingEntity> found = new LinkedHashSet<>();
        AABB around = new AABB(at(from, 0, 0), at(distance, 0, 0)).inflate(Math.max(width, height) / 2 + 1);
        var near = level.getEntitiesOfClass(LivingEntity.class, around, e -> !struck.contains(e.getUUID()) && filter.test(e));
        for (int i = 0; i < stopped.length; i++) {
            if (stopped[i] < from) continue;
            Vec3 start = start(i), a = start.add(forward.scale(from)), b = start.add(forward.scale(distance)), wall = Cover.first(level, a, b);
            if (wall != null) {
                b = wall;
                stopped[i] = from + wall.distanceTo(a);
            }
            for (LivingEntity e : near) {
                AABB box = e.getBoundingBox().inflate(wide, high, wide);
                if (!found.contains(e) && (box.contains(a) || box.clip(a, b).isPresent())) found.add(e);
            }
        }
        found.forEach(e -> struck.add(e.getUUID()));
        return found;
    }

    /** Whether any lane at that part of the width, from -1 to 1, got that far. */
    public boolean reaches(double side, double ahead) {
        int column = Mth.clamp((int) ((side + 1) / 2 * columns), 0, columns - 1);
        for (int row = 0; row < rows; row++) if (stopped[row * columns + column] >= ahead) return true;
        return false;
    }

    /** One bit for each column that is still advancing. */
    public int alive() {
        int bits = 0;
        for (int i = 0; i < stopped.length; i++) if (stopped[i] == Double.POSITIVE_INFINITY) bits |= 1 << i % columns;
        return bits;
    }

    public int columns() { return columns; }

    /** What stops the great abilities: whole blocks, and not fences, slabs or glass panes. */
    public static final class Cover {
        private Cover() {}

        /** Where a straight line meets the first whole block, or null. */
        @javax.annotation.Nullable
        public static Vec3 first(Level level, Vec3 from, Vec3 to) {
            if (from.distanceToSqr(to) < 1.0E-8) return isWhole(level, BlockPos.containing(from)) ? from : null;
            return BlockGetter.<Vec3, Level>traverseBlocks(from, to, level, (l, pos) -> isWhole(l, pos) ? new AABB(pos).clip(from, to).orElse(from) : null, l -> null);
        }

        private static boolean isWhole(Level level, BlockPos pos) { return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos); }

        /** Whether whole blocks hide all of the body from a point. */
        public static boolean hides(Level level, Vec3 from, LivingEntity entity) {
            AABB box = entity.getBoundingBox();
            Vec3 middle = box.getCenter();
            for (double y : new double[]{box.minY + 0.1, middle.y, box.maxY - 0.1}) if (first(level, from, new Vec3(middle.x, y, middle.z)) == null) return false;
            return true;
        }
    }
}
