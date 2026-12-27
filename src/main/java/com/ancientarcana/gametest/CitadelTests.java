package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ArcaneCreature;
import com.ancientarcana.entity.FirstArcanist;
import com.ancientarcana.registry.CitadelBlocks;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.worldgen.CitadelData;
import com.ancientarcana.worldgen.CitadelLayout;
import com.ancientarcana.worldgen.CitadelPiece;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static com.ancientarcana.gametest.AncientArcanaTests.*;
import static com.ancientarcana.gametest.TempleTests.*;

/** The Arcane Citadel: that it can be walked, what it holds, its throne, and where in The Arcane Beyond it is found. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CitadelTests {
    private static final String ARENA = "gametest/arena";

    private CitadelTests() {}

    // ------------------------------------------------------------------ structure

    /** Where someone who only walks, jumps one block and does not get hurt by falling can go: no gaps are crossed. */
    static Set<BlockPos> walk(ServerLevel level, BlockPos start, AABB area) {
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        Deque<BlockPos> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = at.relative(dir);
                if (!free(level, next) || !free(level, next.above())) {
                    if (!free(level, at.above(2)) || !free(level, next.above()) || !free(level, next.above(2))) continue;
                    next = next.above();
                }
                int fall = 0;
                while (!grounded(level, next) && fall++ < 3) next = next.below();
                if (!grounded(level, next) || !area.contains(Vec3.atCenterOf(next)) || !seen.add(next)) continue;
                open.add(next);
            }
            // Ladders
            for (BlockPos next : List.of(at.above(), at.below())) if (level.getBlockState(at).is(Blocks.LADDER) || level.getBlockState(at.below()).is(Blocks.LADDER)) if (free(level, next) && grounded(level, next) && seen.add(next)) open.add(next);
        }
        return seen;
    }

    private static Iterable<BlockPos> blocks(AABB area) { return BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.maxY, area.maxZ)); }

    private static AABB build(ServerLevel level, CitadelLayout layout) {
        CitadelPiece piece = new CitadelPiece(layout);
        AABB all = AABB.of(piece.getBoundingBox());
        List<ChunkPos> chunks = hold(level, all, true);
        Collections.shuffle(chunks, new Random(layout.seed()));
        for (ChunkPos chunk : chunks) {
            BoundingBox box = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
            new CitadelPiece(layout).postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(chunk.toLong()), box, chunk, layout.origin());
        }
        return all;
    }

    private static void demolish(ServerLevel level, CitadelLayout layout, AABB area) {
        CitadelData.get(level).forget(layout.origin());
        level.getEntitiesOfClass(Mob.class, area.inflate(60).expandTowards(0, -300, 0), m -> m instanceof ArcaneCreature).forEach(Entity::discard);
        for (BlockPos p : blocks(area.inflate(1))) {
            if (level.getBlockState(p).isAir()) continue;
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) chest.setLootTable(null, 0);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
        hold(level, area, false);
    }

    static void inspect(ServerLevel level, CitadelLayout layout, AABB area, String where) {
        Set<BlockPos> reached = walk(level, layout.entrance(), area.inflate(4));
        Map<String, Integer> tables = new TreeMap<>(), creatures = new TreeMap<>();
        List<BlockPos> thrones = new ArrayList<>(), unreachable = new ArrayList<>(), hidden = new ArrayList<>();
        for (BlockPos p : blocks(area)) {
            BlockState state = level.getBlockState(p);
            check(!state.is(Blocks.SPAWNER) && (state.isAir() || state.getDestroySpeed(level, p) >= 0), "Not allowed here: " + state);
            if (state.is(CitadelBlocks.THRONE_OF_CONVERGENCE.get())) thrones.add(p.immutable());
            if (!state.is(Blocks.CHEST)) continue;
            String table = level.getBlockEntity(p).saveWithoutMetadata().getString("LootTable");
            tables.merge(table.substring(table.lastIndexOf('/') + 1), 1, Integer::sum);
            check(!level.getBlockState(p.above()).isRedstoneConductor(level, p.above()), "The chest at " + layout.local(p) + " cannot be opened" + where);
            if (Direction.Plane.HORIZONTAL.stream().map(p::relative).noneMatch(reached::contains)) hidden.add(layout.local(p));
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m instanceof ArcaneCreature)) {
            creatures.merge(mob.getType().toShortString(), 1, Integer::sum);
            BlockPos at = layout.local(mob.blockPosition());
            check(level.noCollision(mob), mob.getType().toShortString() + " is stuck at " + at + where);
            check(mob.isPersistenceRequired(), mob.getType().toShortString() + " would leave" + where);
            if (!TempleTests.near(reached, mob.blockPosition())) unreachable.add(at);
        }
        LogUtils.getLogger().info("CITADEL{}: {} places, chests {} hidden {}, creatures {}, unreachable {}", where, reached.size(), tables, hidden, creatures, unreachable);
        check(TempleTests.near(reached, layout.throne()) && TempleTests.near(reached, layout.stand()), "The arena cannot be reached on foot" + where);
        for (int[] spot : new int[][]{{12, 11, 2}, {-45, 1, 14}, {32, 1, 12}}) check(TempleTests.near(reached, layout.at(spot[0], spot[1], spot[2])), "Cannot walk to " + java.util.Arrays.toString(spot) + where);
        check(thrones.equals(List.of(layout.throne())), "Thrones: " + thrones + where);
        check(unreachable.isEmpty(), "Creatures out of the way: " + unreachable + where);
        for (String region : List.of("bastion", "archives", "foundry", "causeway")) check(tables.getOrDefault(region, 0) >= 2 && tables.get(region) <= 4, "Chests: " + tables + where);
        check(tables.getOrDefault("treasure", 0) >= 4 && hidden.size() <= 4, "Treasures: " + tables + ", hidden " + hidden + where);
        check(creatures.keySet().containsAll(Set.of("rift_wraith", "astral_sentinel", "convergence_mage", "arcane_colossus")), "Creatures: " + creatures + where);
        // The floor where they will fight, and the way back
        int solid = 0, total = 0;
        for (int x = -33; x <= 33; x++) for (int z = -73; z <= -7; z++) {
            total++;
            for (int y = 29; y <= 33; y++) if (reached.contains(layout.at(x, y, z))) {
                solid++;
                break;
            }
        }
        check(solid > total * 0.8, "Only " + solid + " of " + total + " places of the arena can be stood on" + where);
        BlockPos top = BlockPos.betweenClosedStream(layout.stand().offset(-2, -2, -2), layout.stand().offset(2, 1, 2)).filter(reached::contains).findFirst().orElseThrow().immutable();
        check(walk(level, top, area.inflate(4)).contains(layout.entrance()), "No way back from the arena" + where);
    }

    private static void inTheSky(GameTestHelper helper, long seed, Rotation rotation) {
        ServerLevel level = helper.getLevel();
        CitadelLayout layout = new CitadelLayout(helper.absolutePos(BlockPos.ZERO).atY(200), rotation, seed);
        AABB area = build(level, layout);
        try {
            inspect(level, layout, area, ", seed " + seed + " " + rotation);
        } catch (RuntimeException e) {
            demolish(level, layout, area);
            throw e;
        }
        // Its master comes by itself, once.
        helper.runAfterDelay(30, () -> {
            try {
                master(level, layout);
            } finally {
                demolish(level, layout, area);
            }
            helper.succeed();
        });
    }

    static void master(ServerLevel level, CitadelLayout layout) {
        List<FirstArcanist> masters = level.getEntitiesOfClass(FirstArcanist.class, new AABB(layout.stand()).inflate(20));
        check(masters.size() == 1 && masters.get(0).blockPosition().closerThan(layout.stand(), 3), "Masters of the citadel: " + masters);
        check(masters.get(0).getMainHandItem().is(ModItems.GODSLAYER.get()) && level.noCollision(masters.get(0)), "The master is stuck, or holds " + masters.get(0).getMainHandItem());
        check(CitadelData.get(level).refusal(level, layout.throne()) == CitadelData.Refusal.BOSS_ALIVE, "The throne would answer already");
    }

    @GameTest(template = ARENA, batch = "citadel1", timeoutTicks = 400) public static void citadelCanBeWalked(GameTestHelper helper) { inTheSky(helper, 12345, Rotation.NONE); }
    @GameTest(template = ARENA, batch = "citadel2", timeoutTicks = 400) public static void citadelCanBeWalkedTurned(GameTestHelper helper) { inTheSky(helper, -987654321012L, Rotation.CLOCKWISE_90); }
    @GameTest(template = ARENA, batch = "citadel3", timeoutTicks = 400) public static void citadelCanBeWalkedBackwards(GameTestHelper helper) { inTheSky(helper, 77, Rotation.CLOCKWISE_180); }
    @GameTest(template = ARENA, batch = "citadel4", timeoutTicks = 400) public static void citadelCanBeWalkedOnceMore(GameTestHelper helper) { inTheSky(helper, 4242424242L, Rotation.COUNTERCLOCKWISE_90); }
}
