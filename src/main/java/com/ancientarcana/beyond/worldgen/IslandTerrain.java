package com.ancientarcana.beyond.worldgen;

import net.minecraft.util.Mth;

/**
 * Shape of the Arcane Beyond: one continent per cell of a wide grid, with smaller islands in the space between them. Everything
 * is a function of the seed and the coordinates, so chunks can be generated in any order.
 */
final class IslandTerrain {
    /** Noise around zero, mostly within -1..1. Coordinates are in blocks. */
    interface Noise { double at(double x, double y, double z); }

    static final int CONTINENT_CELL = 384, ISLAND_CELL = 112, REGION_CELL = 210;
    private static final int CONTINENT_JITTER = 100, REGION_BLEND = 34;
    /** Share of each biome, in the order of the values of {@link #REGION_VALUES}. */
    private static final double[] REGION_SHARES = {0.35, 0.25, 0.25, 0.15};
    /** Temperature by which the biome source knows each region. */
    private static final double[] REGION_VALUES = {-0.75, -0.25, 0.25, 0.75};
    static final int PLAINS = 0, GROVE = 1, HIGHLANDS = 2, BASIN = 3;

    /** One mass of land over a column: ground between two heights. */
    private record Mass(double top, double bottom, double inner, boolean continent) {}

    /** What does not depend on the height. */
    static final class Column {
        private int x, z;
        private Mass[] masses;
        private double[] regions;
        /** Height of the closest surface, even just outside of its border. */
        private double surface;
    }

    private final Noise shape, detail, caves;
    private final long seed;
    private final ThreadLocal<Column> last = new ThreadLocal<>();

    IslandTerrain(Noise shape, Noise detail, Noise caves) {
        this.shape = shape;
        this.detail = detail;
        this.caves = caves;
        // The noises are the only thing the game seeds for us.
        long s = 0;
        for (int i = 1; i <= 4; i++) s = s * 0x5DEECE66DL + Double.doubleToLongBits(shape.at(i * 1013.7, i * 57.3, i * -733.1));
        seed = s;
    }

    // ------------------------------------------------------------------ outputs

    /** Positive inside of the ground. */
    double density(int x, int y, int z) {
        Column column = column(x, z);
        double best = -1;
        for (Mass mass : column.masses) {
            double depth = Math.min(mass.top - y, y - mass.bottom);
            if (depth < -24) continue;
            double rough = 2 + 9 * column.regions[HIGHLANDS] + 2.5 * column.regions[BASIN];
            // Overhangs hang from the sides and the base; the ground people walk on stays readable.
            double d = depth + detail.at(x, y * 1.4, z) * rough * Mth.clamp(mass.inner * 4, 0.3, 1);
            if (mass.bottom > y - 14) d += Math.abs(detail.at(x * 0.8 + 900, 0, z * 0.8)) * 5 - 2;
            if (d > 0 && mass.top - mass.bottom > 26) d = Math.min(d, hollow(x, y, z, mass));
            best = Math.max(best, d / 16);
        }
        return Mth.clamp(best, -1, 1);
    }

    /** Distance to the closest cave wall; negative within a cave. The base of the island is never opened. */
    private double hollow(int x, int y, int z, Mass mass) {
        double aboveBase = y - mass.bottom - 12, below = mass.top - y;
        if (aboveBase <= 0) return 64;
        double chamber = (0.62 - caves.at(x, y * 1.7, z)) * 26;
        double a = caves.at(x * 1.3 + 5000, y * 1.6, z * 1.3), b = caves.at(x * 1.3, y * 1.6 + 3000, z * 1.3 - 5000);
        double tunnel = (Math.max(Math.abs(a), Math.abs(b)) - 0.085) * 40;
        // Only a few of them reach the surface.
        double roof = 7 - below + (shape.at(x * 1.5 + 7000, 0, z * 1.5) > 0.45 ? -9 : 0);
        return Math.max(Math.min(chamber, tunnel), Math.max(roof, 6 - aboveBase));
    }

    double region(int x, int z) {
        double[] regions = column(x, z).regions;
        int best = 0;
        for (int i = 1; i < regions.length; i++) if (regions[i] > regions[best]) best = i;
        return REGION_VALUES[best];
    }

    /** Falls with the height; crosses the threshold of the game for "preliminary surface" at the ground level. */
    double surface(int x, int y, int z) { return Mth.clamp((column(x, z).surface - y) / 16 + 0.390625, -1, 1); }

    // ------------------------------------------------------------------ columns

    private Column column(int x, int z) {
        Column column = last.get();
        if (column == null) last.set(column = new Column());
        else if (column.masses != null && column.x == x && column.z == z) return column;
        column.x = x;
        column.z = z;
        column.regions = regions(x, z);
        fill(column, x, z);
        return column;
    }

    private void fill(Column column, int x, int z) {
        double coast = shape.at(x * 1.6, 0, z * 1.6), hills = shape.at(x * 1.3 + 3000, 0, z * 1.3), bumps = detail.at(x * 0.7, 500, z * 0.7);
        double ridge = 1 - Math.min(1, Math.abs(shape.at(x * 1.5 - 4000, 0, z * 1.5 + 900)) * 2.2);
        double[] r = column.regions;
        double relief = r[PLAINS] * (hills * 9 + bumps * 1.5) + r[GROVE] * (hills * 12 + bumps * 2)
                + r[HIGHLANDS] * (8 + 74 * ridge * ridge * (0.65 + 0.35 * hills) + bumps * 6) + r[BASIN] * (-15 + hills * 6 + bumps * 2);

        java.util.ArrayList<Mass> masses = new java.util.ArrayList<>(2);
        double closest = Double.NEGATIVE_INFINITY;
        column.surface = 0;
        int cx = Math.floorDiv(x, CONTINENT_CELL), cz = Math.floorDiv(z, CONTINENT_CELL);
        for (int i = cx - 1; i <= cx + 1; i++) for (int j = cz - 1; j <= cz + 1; j++) {
            double inner = continent(i, j, x, z) + coast * 0.33;
            double base = 114 + 36 * random(i, j, 5), top = base + relief * smooth(inner / 0.4) - 7 * square(1 - Mth.clamp(inner / 0.3, 0, 1));
            if (inner > closest) {
                closest = inner;
                column.surface = top;
            }
            if (inner <= 0) continue;
            double thickness = 58 + 50 * random(i, j, 6);
            double root = Math.pow(Mth.clamp(inner / 0.85, 0, 1), 0.75) * (0.85 + 0.3 * shape.at(x * 2.2 + 1500, 0, z * 2.2));
            masses.add(new Mass(top, base - 5 - thickness * root - Math.min(0, relief * 0.4), inner, true));
        }

        int sx = Math.floorDiv(x, ISLAND_CELL), sz = Math.floorDiv(z, ISLAND_CELL);
        for (int i = sx - 1; i <= sx + 1; i++) for (int j = sz - 1; j <= sz + 1; j++) {
            if (random(i, j, 20) > 0.8) continue;
            double radius = 13 + 32 * square(random(i, j, 23)) + 6 * random(i, j, 24);
            double px = (i + 0.15 + 0.7 * random(i, j, 21)) * ISLAND_CELL, pz = (j + 0.15 + 0.7 * random(i, j, 22)) * ISLAND_CELL;
            double distance = Math.hypot(x - px, z - pz) / radius;
            if (distance > 1.7 || isNearContinent(px, pz, radius)) continue;
            double inner = 1 - distance + coast * 0.25 + bumps * 0.12;
            double base = 104 + 58 * random(i, j, 25), top = base + relief * 0.3 * smooth(inner / 0.6) - 4 * square(1 - Mth.clamp(inner / 0.35, 0, 1));
            if (inner > closest) {
                closest = inner;
                column.surface = top;
            }
            if (inner > 0) masses.add(new Mass(top, base - 3 - (10 + radius * 0.85) * Math.pow(Math.min(1, inner), 0.8), inner, false));
        }
        column.masses = masses.toArray(Mass[]::new);
    }

    /** 1 at the center of the continent of a cell, 0 at its average border. */
    private double continent(int i, int j, double x, double z) {
        double px = (i + 0.5) * CONTINENT_CELL + (random(i, j, 1) - 0.5) * CONTINENT_JITTER, pz = (j + 0.5) * CONTINENT_CELL + (random(i, j, 2) - 0.5) * CONTINENT_JITTER;
        double angle = random(i, j, 3) * Math.PI, stretch = 0.84 + 0.36 * random(i, j, 4), radius = 112 + 56 * random(i, j, 7);
        double dx = x - px, dz = z - pz, u = (dx * Math.cos(angle) + dz * Math.sin(angle)) * stretch, v = (dz * Math.cos(angle) - dx * Math.sin(angle)) / stretch;
        return 1 - Math.sqrt(u * u + v * v) / radius;
    }

    /** Small islands keep some distance from the continents. */
    private boolean isNearContinent(double x, double z, double radius) {
        int cx = Mth.floor(x / CONTINENT_CELL), cz = Mth.floor(z / CONTINENT_CELL);
        double coast = shape.at(x * 1.6, 0, z * 1.6) * 0.33;
        for (int i = cx - 1; i <= cx + 1; i++) for (int j = cz - 1; j <= cz + 1; j++) if (continent(i, j, x, z) + coast > -(radius + 16) / 140) return true;
        return false;
    }

    /** Weight of each region over a column: one of them is 1 except close to the borders. */
    private double[] regions(int x, int z) {
        double wx = x + shape.at(x * 2 + 200, 0, z * 2) * 34, wz = z + shape.at(x * 2, 0, z * 2 - 8200) * 34;
        int cx = Mth.floor(wx / REGION_CELL), cz = Mth.floor(wz / REGION_CELL);
        double[] distances = new double[9];
        double least = Double.MAX_VALUE;
        for (int k = 0; k < 9; k++) {
            int i = cx + k % 3 - 1, j = cz + k / 3 - 1;
            distances[k] = Math.hypot((i + 0.1 + 0.8 * random(i, j, 40)) * REGION_CELL - wx, (j + 0.1 + 0.8 * random(i, j, 41)) * REGION_CELL - wz);
            least = Math.min(least, distances[k]);
        }
        double[] weights = new double[REGION_SHARES.length];
        double total = 0;
        for (int k = 0; k < 9; k++) {
            double weight = square(Math.max(0, 1 - (distances[k] - least) / (2 * REGION_BLEND)));
            if (weight == 0) continue;
            double pick = random(cx + k % 3 - 1, cz + k / 3 - 1, 42);
            int region = 0;
            while (region < REGION_SHARES.length - 1 && pick >= REGION_SHARES[region]) pick -= REGION_SHARES[region++];
            weights[region] += weight;
            total += weight;
        }
        for (int i = 0; i < weights.length; i++) weights[i] /= total;
        return weights;
    }

    /** From 0 to 1, always the same for a cell and a purpose. */
    private double random(int i, int j, int salt) {
        long h = seed ^ i * 0x9E3779B97F4A7C15L ^ Long.rotateLeft(j * 0xC2B2AE3D27D4EB4FL, 31) ^ salt * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) * 0x1.0p-53;
    }

    private static double square(double v) { return v * v; }

    private static double smooth(double v) {
        double t = Mth.clamp(v, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
