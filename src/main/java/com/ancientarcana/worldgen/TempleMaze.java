package com.ancientarcana.worldgen;

import com.ancientarcana.elemental.Affinity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The labyrinth between the hall and the seal of a wing. The outline and the chambers come from a drawing, two for each
 * element, and the passages are drawn by lot; the seed always gives the same result.
 */
public final class TempleMaze {
    /** Distance between the centers of two cells; the walls are shared, so each is five blocks wide inside. */
    static final int CELL = 6, ROWS = 9, COLUMNS = 7;
    /** Column of the drawings that lies on the axis of the wing. */
    private static final int AXIS = 2;
    /** Cells crossed on the shortest way to the seal; a straight line would take nine. */
    static final int SHORTEST = 15;

    /** Sides of a cell. The opposite of each one is {@code side ^ 1}. */
    static final int RIGHT = 0, LEFT = 1, AHEAD = 2, BACK = 3;
    private static final int[][] STEP = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * From the hall, above, to the seal, below. Dot: passage; letters: chambers, always rectangular; s: secret room;
     * t: treasure room, when there is one; underscore: solid ground. Both ends of the axis must be passages.
     */
    private static final Map<Affinity, String[]> PLANS = new EnumMap<>(Map.of(
            Affinity.FIRE, new String[]{
                    "__...__ .AAA.._ .AAA..s ....... _.BBB.t _.BBB.. _.BBB.. ....... __..___",
                    "__..___ ....AA_ .s..AA. ....AA. BB..... BB..CC_ BB..CCt ....... __...__"},
            Affinity.ICE, new String[]{
                    "_..____ ....__s .AA.... .AA..BB ...__BB CC.._.. CC..... _...t__ __..___",
                    "__.____ _...AA_ ....AA. s.BBB.. ..BBB._ _.....t __CC... _.CC... _...___"},
            Affinity.AIR, new String[]{
                    "_...___ .AAA.__ .AAA.__ .AAAs__ .....__ BB...__ BB.CC__ t..CC__ _...___",
                    "__.____ ..AA.__ ..AA.__ BB...__ BB..s__ BB.CC__ ...CC__ t..CC__ _..____"},
            Affinity.EARTH, new String[]{
                    "__..... _...... ..AA..s ..AA... ....... .t.BB.. ...BB.. ....... _...___",
                    "_....__ _...AA. ....AA. BB..... BB._..s ...CCC. .._CCC. t...... _....__"},
            Affinity.LIGHTNING, new String[]{
                    "_....__ _...... ....... ..AAA.. ..AAA.s ..AAA.. ......t ....... __...__",
                    "__...__ _AA..._ .AA.BB. ....BB. ..._... .CCC... sCCC.DD ..._.DD __..t__"}));

    /** c: columns to the side of the axis; r: rows away from the hall. */
    record Cell(int c, int r) {
        /** Center, in the coordinates of the wing. */
        int s() { return c * CELL; }
        int d() { return r * CELL + CELL / 2; }
        Cell next(int side) { return new Cell(c + STEP[side][0], r + STEP[side][1]); }
        private int column() { return c + AXIS; }
    }

    /** A chamber or a single passage cell: the rectangle between two cells. */
    record Room(char kind, Cell from, Cell to) {
        boolean chamber() { return isChamber(kind); }
        List<Cell> cells() {
            List<Cell> cells = new ArrayList<>();
            for (int r = from.r; r <= to.r; r++) for (int c = from.c; c <= to.c; c++) cells.add(new Cell(c, r));
            return cells;
        }
    }

    static final Cell ENTRY = new Cell(0, 0), EXIT = new Cell(0, ROWS - 1);

    private final char[][] plan = new char[ROWS][];
    private boolean[][][] open;
    private final List<Room> rooms = new ArrayList<>();
    private final Random random;

    public TempleMaze(TempleLayout layout, Affinity affinity) {
        random = new Random((long) (layout.noise(affinity.ordinal(), 1, 0, 91) * (1 << 24)) << 24 | (long) (layout.noise(affinity.ordinal(), 2, 0, 91) * (1 << 24)));
        random.nextInt();
        String[] rows = PLANS.get(affinity)[layout.noise(affinity.ordinal(), 3, 0, 91) < 0.5f ? 0 : 1].split(" ");
        for (int r = 0; r < ROWS; r++) plan[r] = rows[r].replace('t', layout.hasTreasure(affinity) ? 't' : '_').toCharArray();

        boolean[][][] best = null;
        int longest = -1;
        for (int attempt = 0; attempt < 200 && longest < SHORTEST; attempt++) {
            open = new boolean[ROWS][COLUMNS][4];
            connect();
            int steps = steps();
            if (steps <= longest) continue;
            longest = steps;
            best = open;
        }
        open = best;
        addLoops(Math.min(longest, SHORTEST));
        for (Cell cell : cells()) if (kind(cell) == 's' || kind(cell) == 't') attach(cell);

        for (Cell cell : cells()) {
            if (joined(cell, LEFT) || joined(cell, BACK)) continue;
            Cell to = cell;
            while (joined(to, RIGHT)) to = to.next(RIGHT);
            while (joined(to, AHEAD)) to = to.next(AHEAD);
            rooms.add(new Room(kind(cell), cell, to));
        }
    }

    private static boolean isChamber(char kind) { return kind >= 'A' && kind <= 'Z'; }

    char kind(Cell cell) {
        return cell.r < 0 || cell.r >= ROWS || cell.column() < 0 || cell.column() >= COLUMNS ? '_' : plan[cell.r][cell.column()];
    }

    /** Whether the cell belongs to the ways everybody can take. */
    private boolean passable(Cell cell) { return kind(cell) == '.' || isChamber(kind(cell)); }

    /** Everything that is built. */
    List<Cell> cells() {
        List<Cell> cells = new ArrayList<>();
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLUMNS; c++) if (plan[r][c] != '_') cells.add(new Cell(c - AXIS, r));
        return cells;
    }

    List<Room> rooms() { return rooms; }
    /** Both cells are part of the same chamber. */
    boolean joined(Cell cell, int side) { return isChamber(kind(cell)) && kind(cell.next(side)) == kind(cell); }
    /** There is a door on that side; those of secret and treasure rooms count. */
    boolean open(Cell cell, int side) { return kind(cell) != '_' && open[cell.r][cell.column()][side]; }

    private void open(Cell cell, int side, boolean value) {
        Cell next = cell.next(side);
        open[cell.r][cell.column()][side] = value;
        open[next.r][next.column()][side ^ 1] = value;
    }

    private record Door(Cell cell, int side) {}

    /** Doors that could be opened between passages and chambers, in random order. */
    private List<Door> doors(List<Cell> cells) {
        List<Door> doors = new ArrayList<>();
        for (Cell cell : cells) for (int side = 0; side < 4; side++) {
            if (passable(cell) && passable(cell.next(side)) && !joined(cell, side)) doors.add(new Door(cell, side));
        }
        Collections.shuffle(doors, random);
        return doors;
    }

    /** Cells of the chamber, or just the cell. */
    private List<Cell> whole(Cell cell) { return isChamber(kind(cell)) ? cells().stream().filter(c -> kind(c) == kind(cell)).toList() : List.of(cell); }

    /** Walks at random until everything is connected by exactly one way. */
    private void connect() {
        List<Cell> visited = new ArrayList<>(List.of(ENTRY));
        Deque<List<Cell>> path = new ArrayDeque<>(List.of(List.of(ENTRY)));
        while (!path.isEmpty()) {
            Door door = doors(path.peek()).stream().filter(d -> !visited.contains(d.cell.next(d.side))).findFirst().orElse(null);
            if (door == null) {
                path.pop();
                continue;
            }
            open(door.cell, door.side, true);
            List<Cell> next = whole(door.cell.next(door.side));
            visited.addAll(next);
            path.push(next);
        }
    }

    /** A few more doors, so that a wrong turn does not always mean walking back; never a short cut to the seal. */
    private void addLoops(int shortest) {
        int loops = 2 + random.nextInt(2);
        for (Door door : doors(cells())) {
            if (loops == 0) return;
            if (open(door.cell, door.side)) continue;
            open(door.cell, door.side, true);
            if (steps() < shortest) open(door.cell, door.side, false);
            else loops--;
        }
    }

    private void attach(Cell cell) {
        List<Integer> sides = new ArrayList<>(List.of(RIGHT, LEFT, AHEAD, BACK));
        sides.removeIf(side -> kind(cell.next(side)) != '.');
        open(cell, sides.get(random.nextInt(sides.size())), true);
    }

    /** Cells on the shortest way from the hall to the seal, both ends included; 0 if there is none. */
    int steps() {
        int[][] distance = new int[ROWS][COLUMNS];
        for (int[] row : distance) Arrays.fill(row, 0);
        Deque<Cell> queue = new ArrayDeque<>(List.of(ENTRY));
        distance[ENTRY.r][ENTRY.column()] = 1;
        while (!queue.isEmpty()) {
            Cell cell = queue.poll();
            for (int side = 0; side < 4; side++) {
                if (!open(cell, side) && !joined(cell, side)) continue;
                Cell next = cell.next(side);
                if (distance[next.r][next.column()] != 0) continue;
                distance[next.r][next.column()] = distance[cell.r][cell.column()] + 1;
                queue.add(next);
            }
        }
        return distance[EXIT.r][EXIT.column()];
    }

    public int stepsToSeal() { return steps(); }

    /** Drawing of the doors, to compare labyrinths. */
    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        for (Cell cell : cells()) for (int side = 0; side < 4; side++) text.append(open(cell, side) ? 1 : 0);
        return text.toString();
    }
}
