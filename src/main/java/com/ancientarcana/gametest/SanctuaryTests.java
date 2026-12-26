package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.RadiantRuneBlock;
import com.ancientarcana.entity.FallenArchangel;
import com.ancientarcana.entity.LightCreature;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import com.ancientarcana.worldgen.SanctuaryData;
import com.ancientarcana.worldgen.SanctuaryLayout;
import com.ancientarcana.worldgen.SanctuaryPiece;
import com.ancientarcana.worldgen.SanctuaryStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ancientarcana.gametest.AncientArcanaTests.*;
import static com.ancientarcana.gametest.TempleTests.*;

/** The Ruined Sanctuary: its building, bell, door, altar, creatures and loot. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SanctuaryTests {
    // ------------------------------------------------------------------ structure

    private static AABB build(ServerLevel level, SanctuaryLayout layout, List<BoundingBox> parts) {
        AABB all = null;
        for (SanctuaryPiece piece : SanctuaryPiece.all(layout)) {
            BoundingBox box = piece.getBoundingBox();
            parts.add(box);
            all = all == null ? AABB.of(box) : all.minmax(AABB.of(box));
        }
        // Chunk by chunk and in any order, so that a dependency between chunks would show.
        List<ChunkPos> chunks = hold(level, all, true);
        java.util.Collections.shuffle(chunks, new java.util.Random(layout.seed()));
        for (ChunkPos chunk : chunks) {
            BoundingBox box = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
            for (SanctuaryPiece piece : SanctuaryPiece.all(layout)) {
                if (piece.getBoundingBox().intersects(box)) piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(chunk.toLong()), box, chunk, layout.origin());
            }
        }
        return new AABB(all.minX - 2, all.minY - 14, all.minZ - 2, all.maxX + 2, all.maxY + 2, all.maxZ + 10);
    }

    private static Iterable<BlockPos> blocks(AABB area) { return BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.maxY, area.maxZ)); }

    private static void demolish(ServerLevel level, SanctuaryLayout layout, AABB area) {
        SanctuaryData.get(level).forget(layout.origin());
        level.getEntitiesOfClass(Mob.class, area.inflate(40).expandTowards(0, -300, 0), m -> m instanceof LightCreature).forEach(Entity::discard); // some may have left, or fallen
        for (BlockPos p : blocks(area)) {
            if (level.getBlockState(p).isAir()) continue;
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) chest.setLootTable(null, 0);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
        hold(level, area.inflate(-2, 0, -2), false);
    }

    private static BlockPos step(SanctuaryLayout layout, BlockPos world) { return layout.local(world); }

    private static void checkSanctuary(GameTestHelper helper, long seed, Rotation rotation) {
        ServerLevel level = helper.getLevel();
        SanctuaryLayout layout = new SanctuaryLayout(helper.absolutePos(BlockPos.ZERO).atY(200), rotation, seed);
        List<BoundingBox> parts = new ArrayList<>();
        AABB area = build(level, layout, parts);
        String where = ", seed " + seed + " " + rotation;
        try {
            BlockPos start = layout.entrance();
            Set<BlockPos> reached = explore(level, parts, start);
            check(reached.size() > 3000, "Only " + reached.size() + " places can be reached" + where);

            List<BlockPos> bells = new ArrayList<>(), altars = new ArrayList<>(), chests = new ArrayList<>();
            Map<String, Integer> tables = new HashMap<>(), hidden = new HashMap<>(), creatures = new HashMap<>();
            int gate = 0, lit = 0;
            for (BlockPos p : blocks(area)) {
                BlockState state = level.getBlockState(p);
                check(!state.is(Blocks.SPAWNER), "A spawner at " + step(layout, p));
                check(state.isAir() || state.getDestroySpeed(level, p) >= 0, "Unbreakable: " + state);
                if (state.is(ModBlocks.BELL_OF_DAWN.get())) bells.add(p.immutable());
                if (state.is(ModBlocks.RADIANT_ALTAR.get())) altars.add(p.immutable());
                if (state.is(ModBlocks.SANCTUM_GATE.get())) gate++;
                if (state.is(ModBlocks.RADIANT_RUNE.get()) && state.getValue(RadiantRuneBlock.LIT)) lit++;
                if (state.is(Blocks.CHEST)) chests.add(p.immutable());
            }
            check(bells.equals(List.of(layout.bell())) && altars.equals(List.of(layout.altar())), "Bells " + bells + ", altars " + altars + where);
            check(gate == 63 && layout.gate().size() == 63 && layout.gate().stream().allMatch(p -> level.getBlockState(p).is(ModBlocks.SANCTUM_GATE.get())), "Gate blocks: " + gate + where);
            for (BlockPos rune : layout.runes()) check(level.getBlockState(rune).is(ModBlocks.RADIANT_RUNE.get()), "No linked rune at " + step(layout, rune) + where);
            check(lit == 0, "Runes lit from the start");

            for (BlockPos p : chests) {
                String table = level.getBlockEntity(p).saveWithoutMetadata().getString("LootTable");
                table = table.substring(table.lastIndexOf('/') + 1);
                tables.merge(table, 1, Integer::sum);
                check(!level.getBlockState(p.above()).isRedstoneConductor(level, p.above()), "The chest at " + step(layout, p) + " cannot be opened" + where);
                if (Direction.Plane.HORIZONTAL.stream().map(p::relative).noneMatch(reached::contains)) {
                    hidden.merge(table, 1, Integer::sum);
                    check(Set.of(new BlockPos(-35, 1, -15), new BlockPos(44, 1, 15)).contains(step(layout, p)), "The chest at " + step(layout, p) + " cannot be reached" + where);
                }
            }
            check(hidden.equals(Map.of("mercy", 1, "purity", 1)), "Secret rooms: " + hidden + where);
            check(tables.equals(Map.of("mercy", 4, "purity", 5, "resolve", 3, "treasure", 3)), "Chests: " + tables + where);

            for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m instanceof LightCreature)) {
                creatures.merge(mob.getType().toShortString(), 1, Integer::sum);
                check(level.noCollision(mob), mob.getType().toShortString() + " is stuck at " + step(layout, mob.blockPosition()) + where);
                BlockPos ground = mob.blockPosition();
                while (!grounded(level, ground) && ground.getY() > area.minY) ground = ground.below();
                check(ground.getY() > area.minY + 5, mob.getType().toShortString() + " would fall out from " + step(layout, mob.blockPosition()) + where);
            }
            check(creatures.keySet().equals(Set.of("radiant_spirit", "fallen_guardian", "cathedral_sentinel", "lost_acolyte")) && creatures.get("cathedral_sentinel") == 3, "Creatures: " + creatures + where);

            check(TempleTests.near(reached, layout.bell()), "The bell cannot be reached" + where);
            check(explore(level, parts, reached.stream().filter(p -> p.distManhattan(layout.bell()) <= 4).findFirst().orElseThrow()).contains(start), "No way down from the bell" + where);
            check(!TempleTests.near(reached, layout.altar()) && !TempleTests.near(reached, layout.throne()), "The sanctum is open from the start" + where);
            check(new AABB(layout.throne()).inflate(1, 0, 1).expandTowards(0, 6, 0).getYsize() > 6 && level.noCollision(new AABB(layout.throne()).inflate(1.5, 0, 1.5).expandTowards(0, 6, 0)), "No room for the boss" + where);

            // Some of the door mined, and something else built in it
            SanctuaryData data = SanctuaryData.get(level);
            check(data.byBell(layout.bell()) != null && data.byAltar(layout.altar()) != null, "The sanctuary was not written down" + where);
            BlockPos built = layout.gate().get(4), mined = layout.gate().get(12), rune = layout.runes().get(0);
            level.setBlockAndUpdate(built, Blocks.OAK_PLANKS.defaultBlockState());
            level.removeBlock(mined, false);
            level.removeBlock(rune, false);
            BlockPos apart = layout.at(-3, 4, 47); // decorative, not linked
            ServerPlayer player = player(helper);
            var hit = new BlockHitResult(Vec3.atCenterOf(layout.bell()), Direction.UP, layout.bell(), false);
            level.getBlockState(layout.bell()).use(level, player, InteractionHand.MAIN_HAND, hit);
            check(data.byBell(layout.bell()).isGateOpened() && data.byBell(layout.bell()).pendingBlocks() == 0, "The bell opened nothing" + where);
            check(!data.ring(level, layout.bell()), "It opened twice");
            level.getBlockState(layout.bell()).use(level, player, InteractionHand.MAIN_HAND, hit);
            player.discard();
            for (BlockPos p : layout.gate()) check(p.equals(built) ? level.getBlockState(p).is(Blocks.OAK_PLANKS) : level.getBlockState(p).isAir(), "Left in the door: " + level.getBlockState(p));
            for (BlockPos p : layout.runes()) check(p.equals(rune) ? level.getBlockState(p).isAir() : level.getBlockState(p).getValue(RadiantRuneBlock.LIT), "Rune after the bell: " + level.getBlockState(p));
            check(level.getBlockState(apart).is(ModBlocks.RADIANT_RUNE.get()) && !level.getBlockState(apart).getValue(RadiantRuneBlock.LIT), "An unrelated rune changed");
            check(level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(ModBlocks.SANCTUM_GATE.get().asItem())).isEmpty(), "The door dropped its blocks");
            Set<BlockPos> after = explore(level, parts, start);
            check(TempleTests.near(after, layout.throne()), "The sanctum cannot be reached with the door open" + where);
            check(explore(level, parts, layout.throne()).contains(start), "No way back from the sanctum" + where);
        } finally {
            demolish(level, layout, area);
        }
        helper.succeed();
    }

    // One at a time: they share the same place in the sky.
    @GameTest(template = ARENA, batch = "sanctuary1") public static void sanctuaryCanBeExplored(GameTestHelper helper) { checkSanctuary(helper, 12345, Rotation.NONE); }
    @GameTest(template = ARENA, batch = "sanctuary2") public static void sanctuaryCanBeExploredAgain(GameTestHelper helper) { checkSanctuary(helper, -987654321012L, Rotation.CLOCKWISE_90); }
    @GameTest(template = ARENA, batch = "sanctuary3") public static void sanctuaryCanBeExploredOnceMore(GameTestHelper helper) { checkSanctuary(helper, 77, Rotation.CLOCKWISE_180); }
    @GameTest(template = ARENA, batch = "sanctuary4") public static void sanctuaryCanBeExploredALastTime(GameTestHelper helper) { checkSanctuary(helper, 4242424242L, Rotation.COUNTERCLOCKWISE_90); }

    /** Asks the real generator, the way /locate does. */
    @GameTest(template = ARENA, batch = "sanctuary5", timeoutTicks = 400)
    public static void sanctuaryFindsPlacesInTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SanctuaryStructure.KEY);
        check(structure != null, "The structure is not registered");
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(AncientArcana.id("ruined_sanctuaries"));
        check(set != null && set.structures().get(0).structure().value() == structure, "The structure set is wrong");
        var preset = level.registryAccess().registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL);
        var generator = preset.value().createWorldDimensions().overworld();
        var settings = level.registryAccess().registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);
        var random = net.minecraft.world.level.levelgen.RandomState.create(settings, level.registryAccess().lookupOrThrow(Registries.NOISE), 42);
        int found = 0, tried = 200;
        for (int i = 0; i < tried; i++) {
            ChunkPos chunk = new ChunkPos((i % 20 - 10) * 37, (i / 20 - 5) * 37);
            var start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), random, level.getStructureManager(), 42, chunk, 0, level, structure.biomes()::contains);
            if (!start.isValid()) continue;
            found++;
            for (var piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                check(Math.abs(SectionDistance.of(box.minX(), chunk.x)) <= 8 && Math.abs(SectionDistance.of(box.maxX(), chunk.x)) <= 8
                        && Math.abs(SectionDistance.of(box.minZ(), chunk.z)) <= 8 && Math.abs(SectionDistance.of(box.maxZ(), chunk.z)) <= 8, "Farther than structures may reach: " + box);
            }
        }
        org.slf4j.LoggerFactory.getLogger(SanctuaryTests.class).info("Ruined Sanctuary: {} of {} candidate places are suitable", found, tried);
        check(found >= tried / 25, "Only " + found + " of " + tried + " places are suitable");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "sanctuary6", timeoutTicks = 200)
    public static void creaturesLiveInTheirParts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SanctuaryLayout layout = new SanctuaryLayout(helper.absolutePos(BlockPos.ZERO).atY(200), Rotation.NONE, 5);
        AABB area = build(level, layout, new ArrayList<>());
        level.getEntitiesOfClass(Mob.class, area).forEach(Entity::discard);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(SanctuaryStructure.KEY);
        ChunkPos origin = new ChunkPos(layout.origin());
        var pieces = new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.copyOf(SanctuaryPiece.all(layout)));
        level.getChunk(origin.x, origin.z).setStartForStructure(structure, new net.minecraft.world.level.levelgen.structure.StructureStart(structure, origin, 0, pieces));
        Map<BlockPos, Set<String>> expected = new HashMap<>();
        expected.put(layout.at(-30, 1, 10), Set.of("radiant_spirit", "fallen_guardian"));
        expected.put(layout.at(17, -8, 17), Set.of("lost_acolyte", "fallen_guardian"));
        expected.put(layout.at(16, 1, 20), Set.of("lost_acolyte", "fallen_guardian"));
        expected.put(layout.at(30, 1, -20), Set.of("cathedral_sentinel", "fallen_guardian"));
        expected.put(layout.throne(), Set.of());
        expected.put(layout.entrance(), Set.of());
        helper.runAfterDelay(60, () -> {
        expected.keySet().stream().filter(pos -> layout.local(pos).getX() > 0).forEach(pos -> awaitShade(level, pos));
        try {
            level.getEntitiesOfClass(Mob.class, area).forEach(Entity::discard); // those that already came
            expected.forEach((pos, types) -> {
                level.getChunkAt(pos).addReferenceForStructure(structure, origin.toLong());
                var category = net.minecraft.world.entity.MobCategory.MONSTER;
                var list = net.minecraftforge.event.ForgeEventFactory.getPotentialSpawns(level, category, pos,
                        level.getChunkSource().getGenerator().getMobsAt(level.getBiome(pos), level.structureManager(), category, pos));
                Set<String> found = new HashSet<>();
                list.unwrap().forEach(data -> found.add(data.type.toShortString()));
                check(found.equals(types), "At " + step(layout, pos) + ": " + found);
            });
            // They do not pile up.
            BlockPos crowd = layout.at(-30, 1, 10);
            for (int i = 0; i < com.ancientarcana.config.AAConfig.SANCTUARY_SPAWN_LIMIT.get(); i++) {
                Mob mob = ModEntities.FALLEN_GUARDIAN.get().create(level);
                mob.moveTo(Vec3.atBottomCenterOf(crowd));
                level.addFreshEntity(mob);
            }
            var category = net.minecraft.world.entity.MobCategory.MONSTER;
            check(net.minecraftforge.event.ForgeEventFactory.getPotentialSpawns(level, category, crowd, level.getChunkSource().getGenerator().getMobsAt(level.getBiome(crowd), level.structureManager(), category, crowd)).isEmpty(), "They pile up");
        } finally {
            expected.keySet().forEach(pos -> level.getChunkAt(pos).setAllReferences(Map.of()));
            level.getChunk(origin.x, origin.z).setAllStarts(Map.of());
            demolish(level, layout, area);
        }
        helper.succeed();
        });
    }

    // ------------------------------------------------------------------ what is remembered

    private static SanctuaryData copy(SanctuaryData data) { return SanctuaryData.load(data.save(new CompoundTag())); }

    /** The bell of a far sanctuary, whose chunks are not loaded, and two sanctuaries at once. */
    @GameTest(template = ARENA)
    public static void theDoorWaitsForItsChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SanctuaryLayout far = new SanctuaryLayout(new BlockPos(200000, 80, 200000), Rotation.NONE, 1), other = new SanctuaryLayout(new BlockPos(210000, 80, 200000), Rotation.CLOCKWISE_90, 2);
        SanctuaryData data = new SanctuaryData();
        data.register(far);
        data.register(other);
        check(data.ring(level, far.bell()) && !data.ring(level, far.bell()), "The door must open once");
        data.register(far);
        SanctuaryData loaded = copy(data);
        check(loaded.byBell(far.bell()).isGateOpened() && loaded.byBell(far.bell()).pendingBlocks() == far.gate().size() + far.runes().size(), "Pending changes were lost");
        check(!loaded.byBell(other.bell()).isGateOpened(), "Another sanctuary opened");
        check(!loaded.ring(level, far.bell()) && !loaded.ring(level, far.altar()), "It opened again after loading");
        check(level.getChunkSource().getChunkNow(far.origin().getX() >> 4, far.origin().getZ() >> 4) == null, "It keeps chunks loaded");
        helper.succeed();
    }

    /** The first boss, once; its death; the offering; the ritual. The door has nothing to do with it. */
    @GameTest(template = ARENA, timeoutTicks = 1000, batch = "radiant_altar")
    public static void theRadiantAltar(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        // Throne at (12, 2, 6), altar at (12, 2, 12)
        BlockPos altar = helper.absolutePos(new BlockPos(12, 2, 12));
        SanctuaryLayout layout = new SanctuaryLayout(altar.offset(0, -1, 28), Rotation.NONE, 3);
        check(layout.altar().equals(altar), "Wrong place: " + layout.altar());
        level.setBlockAndUpdate(altar, ModBlocks.RADIANT_ALTAR.get().defaultBlockState());
        SanctuaryData data = SanctuaryData.get(level);
        var hit = new BlockHitResult(Vec3.atCenterOf(altar), Direction.UP, altar, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SACRED_OFFERING.get(), 5));
        Runnable use = () -> level.getBlockState(altar).use(level, player, InteractionHand.MAIN_HAND, hit);
        use.run();
        check(player.getMainHandItem().getCount() == 5, "An altar without a sanctuary took the offering");
        data.register(layout);
        check(data.refusal(level, altar) == SanctuaryData.Refusal.BOSS_ALIVE, "The altar answers before the first encounter");
        data.tickAltar(level, altar);
        for (int i = 0; i < 5; i++) data.tickAltar(level, altar);
        List<FallenArchangel> bosses = bosses(helper);
        check(bosses.size() == 1 && bosses.get(0).getUUID().equals(data.byAltar(altar).boss()), "First encounter: " + bosses);
        FallenArchangel first = bosses.get(0);
        // Gone from sight is not dead.
        CompoundTag saved = new CompoundTag();
        first.saveWithoutId(saved);
        SanctuaryData reloaded = copy(data);
        reloaded.tickAltar(level, altar);
        check(bosses(helper).size() == 1 && reloaded.refusal(level, altar) == SanctuaryData.Refusal.BOSS_ALIVE, "Loading repeats the first encounter");
        use.run();
        check(player.getMainHandItem().getCount() == 5, "The altar took an offering with the boss alive");

        // Killed far from the arena and without its altar
        level.removeBlock(altar, false);
        first.setPos(first.getX() + 60, first.getY(), first.getZ());
        FallenArchangel same = ModEntities.FALLEN_ARCHANGEL.get().create(level);
        same.load(saved);
        check(same.getHealth() == same.getMaxHealth(), "The boss is not saved");
        first.hurt(player.damageSources().playerAttack(player), 100000);
        check(first.isDeadOrDying() && data.byAltar(altar).boss() == null, "Its death was not noticed");
        first.discard();
        check(data.refusal(level, altar) == SanctuaryData.Refusal.RESTING, "The altar does not rest");
        helper.runAfterDelay(20, () -> {
            check(level.getBlockState(altar).is(ModBlocks.RADIANT_ALTAR.get()), "The altar did not come back");
            use.run();
            check(player.getMainHandItem().getCount() == 5, "The altar took an offering while it rests");
        });
        helper.runAfterDelay(SanctuaryData.REST_TICKS + 5, () -> {
            check(!data.byAltar(altar).isGateOpened(), "The door opened by itself");
            use.run();
            use.run();
            check(player.getMainHandItem().getCount() == 4 && data.byAltar(altar).isRitualActive() && copy(data).byAltar(altar).isRitualActive(), "Offerings left: " + player.getMainHandItem().getCount());
            // Broken in the middle: the offering returns, and putting it back does not continue anything.
            level.removeBlock(altar, false);
            check(!data.byAltar(altar).isRitualActive() && level.getEntitiesOfClass(ItemEntity.class, new AABB(altar).inflate(2), e -> e.getItem().is(ModItems.SACRED_OFFERING.get())).size() == 1, "The offering was lost");
            level.getEntitiesOfClass(ItemEntity.class, new AABB(altar).inflate(2)).forEach(Entity::discard);
            level.setBlockAndUpdate(altar, ModBlocks.RADIANT_ALTAR.get().defaultBlockState());
            use.run();
            check(player.getMainHandItem().getCount() == 3, "The new altar does not answer");
            for (int i = 0; i < SanctuaryData.RITUAL_TICKS + 10; i++) data.tickAltar(level, altar);
            check(bosses(helper).size() == 1 && bosses(helper).get(0).getHealth() == bosses(helper).get(0).getMaxHealth() && !bosses(helper).get(0).isUnbound(), "Bosses after the ritual: " + bosses(helper));
            use.run();
            check(player.getMainHandItem().getCount() == 3, "Two bosses at once");
            bosses(helper).forEach(Entity::discard);
            data.forget(layout.origin());
            level.removeBlock(altar, false);
            finish(helper, player);
        });
    }

    private static List<FallenArchangel> bosses(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(FallenArchangel.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(40), Entity::isAlive);
    }

    // ------------------------------------------------------------------ creatures

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "light_creatures")
    public static void theFaithfulFight(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        List<Mob> mobs = List.of(helper.spawn(ModEntities.RADIANT_SPIRIT.get(), 13, 3, 12), helper.spawn(ModEntities.FALLEN_GUARDIAN.get(), 9, 2, 10),
                helper.spawn(ModEntities.CATHEDRAL_SENTINEL.get(), 9, 2, 15), helper.spawn(ModEntities.LOST_ACOLYTE.get(), 13, 2, 9));
        double[][] stats = {{24, 0}, {44, 8}, {80, 12}, {30, 2}};
        int[] experience = {5, 10, 18, 7};
        for (int i = 0; i < 4; i++) {
            Mob mob = mobs.get(i);
            near(mob.getMaxHealth(), stats[i][0], mob + " health");
            near(mob.getAttributeValue(Attributes.ARMOR), stats[i][1], mob + " armor");
            check(mob.getExperienceReward() == experience[i], mob + " gives " + mob.getExperienceReward());
            check((mob.getMobType() == MobType.UNDEAD) == (i == 3), "Only the acolyte is undead");
        }
        Set<String> hits = new HashSet<>();
        Set<Integer> attackers = new HashSet<>();
        helper.onEachTick(() -> {
            player.doTick();
            if (player.getLastDamageSource() != null && player.getLastDamageSource().getEntity() != null) {
                hits.add(player.getLastDamageSource().getMsgId());
                attackers.add(player.getLastDamageSource().getEntity().getId());
            }
            Vec3 middle = helper.absoluteVec(new Vec3(5, 2, 12));
            if (player.distanceToSqr(middle) > 49) player.teleportTo(middle.x, middle.y, middle.z);
        });
        helper.runAfterDelay(360, () -> {
            for (Mob mob : mobs) {
                check(mob.isAlive() && mob.getHealth() == mob.getMaxHealth(), mob + " was hurt by " + mob.getLastDamageSource());
                check(attackers.contains(mob.getId()), mob + " never hurt the player: " + hits);
            }
            check(hits.contains("ancientarcana.light") && hits.contains("mob"), "Kinds of damage: " + hits);
            mobs.forEach(Entity::discard);
            finish(helper, player);
        });
    }

    /** Every attack, one by one, on a target that stays. */
    @GameTest(template = ARENA, timeoutTicks = 700, batch = "archangel1")
    public static void theArchangelsAttacks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        FallenArchangel boss = helper.spawn(ModEntities.FALLEN_ARCHANGEL.get(), 13, 2, 12);
        near(boss.getMaxHealth(), 400, "health");
        check(boss.getMobType() != MobType.UNDEAD, "The archangel is undead");
        LivingEntity victim = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 10.5f, 2, 12.5f);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        Object[][] expected = {{FallenArchangel.Action.SLASH, 12.0}, {FallenArchangel.Action.LANCE, 14.0}, {FallenArchangel.Action.PILLARS, 18.0}, {FallenArchangel.Action.SWEEP, 10.0}, {FallenArchangel.Action.BEAM, 24.0}};
        var sequence = helper.startSequence();
        // It never acts by itself in this test.
        helper.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            boss.pause();
            if (boss.action() == FallenArchangel.Action.NONE) {
                Vec3 at = helper.absoluteVec(new Vec3(13.5, 2, 12.5)), there = helper.absoluteVec(new Vec3(10.5, 2, 12.5));
                boss.setPos(at.x, at.y, at.z);
                victim.setPos(there.x, there.y, there.z);
                victim.setDeltaMovement(Vec3.ZERO);
            }
        });
        for (Object[] attack : expected) {
            FallenArchangel.Action action = (FallenArchangel.Action) attack[0];
            sequence.thenExecute(() -> {
                victim.setHealth(1000);
                victim.invulnerableTime = 0;
                victim.removeAllEffects();
                boss.begin(action);
            }).thenIdle(85).thenExecute(() -> {
                double lost = 1000 - victim.getHealth();
                check(Math.abs(lost - (double) attack[1]) < 0.1, action + " dealt " + lost);
                boolean corrupts = action == FallenArchangel.Action.LANCE || action == FallenArchangel.Action.PILLARS;
                check(victim.hasEffect(ModEffects.CORRUPTION.get()) == corrupts, action + " and Corruption");
            });
        }
        sequence.thenExecute(() -> {
            boss.setHealth(150);
            boss.begin(FallenArchangel.Action.RECOVERY);
        }).thenIdle(70).thenExecute(() -> {
            near(boss.getHealth(), 166, "after its recovery");
            check(boss.isUnbound(), "It did not change below half its health");
            boss.setHealth(390);
            boss.begin(FallenArchangel.Action.RECOVERY);
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().magic(), 60);
        }).thenIdle(70).thenExecute(() -> {
            near(boss.getHealth(), 330, "after an interrupted recovery");
            check(boss.isUnbound(), "It went back to the first phase");
            boss.begin(FallenArchangel.Action.BARRIER);
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().magic(), 100);
            near(boss.getHealth(), 265, "behind the barrier");
        }).thenIdle(85).thenExecute(() -> {
            check(!boss.hasBarrier(), "The barrier does not end");
            for (Element element : Element.values()) {
                boss.invulnerableTime = 0;
                float before = boss.getHealth();
                boss.hurt(Targeting.damage(element, player, player), 10);
                check(boss.getHealth() < before, "Immune to " + element);
            }
            boss.discard();
            victim.discard();
            player.discard();
        }).thenSucceed();
    }

    /** Left to itself it fights, uses everything, and leaves the core. */
    @GameTest(template = ARENA, timeoutTicks = 1500, batch = "archangel2")
    public static void theArchangelFights(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        FallenArchangel boss = helper.spawn(ModEntities.FALLEN_ARCHANGEL.get(), 14, 2, 12);
        Set<FallenArchangel.Action> seen = new HashSet<>();
        int[] air = {0, 0};
        helper.onEachTick(() -> {
            seen.add(boss.action());
            if (boss.hasBarrier()) seen.add(FallenArchangel.Action.BARRIER);
            if (boss.isAlive()) air[boss.isFlyingLow() ? 1 : 0]++;
            check(boss.getY() < helper.absolutePos(BlockPos.ZERO).getY() + 12, "It flies too high");
            player.doTick();
            if (helper.getTick() % 100 == 0 && boss.isAlive()) {
                boss.invulnerableTime = 0;
                boss.hurt(player.damageSources().playerAttack(player), 20);
            }
            Vec3 middle = helper.absoluteVec(new Vec3(6, 2, 12));
            if (player.distanceToSqr(middle) > 81) player.teleportTo(middle.x, middle.y, middle.z);
        });
        helper.runAfterDelay(1400, () -> {
            check(boss.isAlive() && boss.getTarget() == player, "The boss lost interest");
            check(seen.containsAll(Set.of(FallenArchangel.Action.SLASH, FallenArchangel.Action.LANCE, FallenArchangel.Action.PILLARS, FallenArchangel.Action.BEAM)), "It only used " + seen);
            check(air[1] > 60 && air[0] > air[1], "Ticks on the ground and in the air: " + air[0] + ", " + air[1]);
            check(player.getHealth() < 850, "The fight was harmless: " + player.getHealth());
            org.slf4j.LoggerFactory.getLogger(SanctuaryTests.class).info("Fallen Archangel: {} damage in 1400 ticks on an unarmored target that hardly moves; it used {}", 1000 - player.getHealth(), seen);
            boss.invulnerableTime = 0;
            boss.hurt(player.damageSources().playerAttack(player), 100000);
            check(boss.isDeadOrDying(), "The boss does not die");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(6));
            check(drops.stream().filter(e -> e.getItem().is(ModItems.RADIANT_CORE.get())).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Drops: " + drops);
            check(drops.stream().noneMatch(e -> e.getItem().is(ModItems.SUNBLADE.get())), "It dropped its sword");
            boss.discard();
            finish(helper, player);
        });
    }

    // ------------------------------------------------------------------ loot

    @GameTest(template = ARENA)
    public static void lightLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Item essence = ModItems.RADIANT_ESSENCE.get(), feather = ModItems.SACRED_FEATHER.get(), fragment = ModItems.SANCTIFIED_FRAGMENT.get(), crystal = ModItems.RADIANT_CRYSTAL.get();
        chance(level, "entities/radiant_spirit", essence, 0.6, 1, 2);
        chance(level, "entities/radiant_spirit", feather, 0.25, 1, 1);
        chance(level, "entities/fallen_guardian", fragment, 0.2, 1, 1);
        chance(level, "entities/cathedral_sentinel", fragment, 0.45, 1, 2);
        chance(level, "entities/cathedral_sentinel", crystal, 0.08, 1, 1);
        chance(level, "entities/lost_acolyte", essence, 0.5, 1, 1);
        chance(level, "entities/lost_acolyte", Items.BONE, 0.6, 1, 3);
        chance(level, "entities/fallen_archangel", ModItems.RADIANT_CORE.get(), 1, 1, 1);
        chance(level, "entities/fallen_archangel", essence, 1, 8, 16);
        chance(level, "entities/fallen_archangel", feather, 1, 3, 6);
        chance(level, "entities/fallen_archangel", crystal, 1, 1, 1);
        String chests = "chests/ruined_sanctuary/";
        for (String wing : List.of("mercy", "purity", "resolve")) {
            chance(level, chests + wing, essence, 1, 2, 5);
            chance(level, chests + wing, Items.DIAMOND, 0.15, 1, 2);
            chance(level, chests + wing, crystal, 0, 0, 0);
        }
        chance(level, chests + "purity", Items.GHAST_TEAR, 0.2, 1, 1);
        chance(level, chests + "resolve", Items.SHIELD, 0.2, 1, 1);
        chance(level, chests + "treasure", essence, 1, 5, 10);
        chance(level, chests + "treasure", crystal, 0.5, 1, 2);
        chance(level, chests + "treasure", Items.ENCHANTED_BOOK, 0.35, 1, 1);
        for (String table : List.of("mercy", "purity", "resolve", "treasure")) {
            chance(level, chests + table, ModItems.RADIANT_CORE.get(), 0, 0, 0);
            chance(level, chests + table, ModItems.SUNBLADE.get(), 0, 0, 0);
        }
        helper.succeed();
    }
}
