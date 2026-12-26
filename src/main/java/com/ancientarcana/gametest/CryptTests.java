package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.SarcophagusBlock;
import com.ancientarcana.block.SarcophagusBlockEntity;
import com.ancientarcana.effect.SoulFrailtyEffect;
import com.ancientarcana.entity.AncientLich;
import com.ancientarcana.entity.DarkCreature;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import com.ancientarcana.worldgen.CryptData;
import com.ancientarcana.worldgen.CryptLayout;
import com.ancientarcana.worldgen.CryptPiece;
import com.ancientarcana.worldgen.CryptStructure;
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

/** The Forgotten Crypt: its levels, sarcophagi, creatures, lord and loot. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CryptTests {
    // ------------------------------------------------------------------ structure

    private static AABB build(ServerLevel level, CryptLayout layout, List<BoundingBox> parts) {
        AABB all = null;
        for (CryptPiece piece : CryptPiece.all(layout)) {
            BoundingBox box = piece.getBoundingBox();
            parts.add(box);
            all = all == null ? AABB.of(box) : all.minmax(AABB.of(box));
        }
        // Chunk by chunk and in any order, so that a dependency between chunks would show.
        List<ChunkPos> chunks = hold(level, all, true);
        java.util.Collections.shuffle(chunks, new java.util.Random(layout.seed()));
        for (ChunkPos chunk : chunks) {
            BoundingBox box = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
            for (CryptPiece piece : CryptPiece.all(layout)) {
                if (piece.getBoundingBox().intersects(box)) piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(chunk.toLong()), box, chunk, layout.origin());
            }
        }
        return new AABB(all.minX - 2, all.minY - 4, all.minZ - 2, all.maxX + 2, all.maxY + 2, all.maxZ + 4);
    }

    private static Iterable<BlockPos> blocks(AABB area) { return BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.maxY, area.maxZ)); }

    private static void demolish(ServerLevel level, CryptLayout layout, AABB area) {
        CryptData.get(level).forget(layout.origin());
        level.getEntitiesOfClass(Mob.class, area.inflate(40).expandTowards(0, -300, 0), m -> m instanceof DarkCreature).forEach(Entity::discard); // some may have left, or fallen
        for (BlockPos p : blocks(area)) {
            if (level.getBlockState(p).isAir()) continue;
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) chest.setLootTable(null, 0);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
        hold(level, area.inflate(-2, 0, -2), false);
    }

    private static void checkCrypt(GameTestHelper helper, long seed, Rotation rotation) {
        ServerLevel level = helper.getLevel();
        CryptLayout layout = new CryptLayout(helper.absolutePos(BlockPos.ZERO).atY(200), rotation, seed);
        List<BoundingBox> parts = new ArrayList<>();
        AABB area = build(level, layout, parts);
        String where = ", seed " + seed + " " + rotation;
        try {
            BlockPos start = layout.entrance();
            Set<BlockPos> reached = explore(level, parts, start);
            check(reached.size() > 3000, "Only " + reached.size() + " places can be reached" + where);

            List<BlockPos> ancient = new ArrayList<>(), chests = new ArrayList<>();
            Map<String, Integer> tables = new HashMap<>(), creatures = new HashMap<>();
            Set<BlockPos> hidden = new HashSet<>();
            int inhabited = 0;
            for (BlockPos p : blocks(area)) {
                BlockState state = level.getBlockState(p);
                check(!state.is(Blocks.SPAWNER), "A spawner at " + layout.local(p));
                check(state.isAir() || state.getDestroySpeed(level, p) >= 0, "Unbreakable: " + state);
                if (state.is(Blocks.CHEST)) chests.add(p.immutable());
                if (!(state.getBlock() instanceof SarcophagusBlock)) continue;
                boolean head = state.getValue(SarcophagusBlock.HEAD);
                BlockPos other = head ? p.relative(state.getValue(SarcophagusBlock.FACING)) : p.relative(state.getValue(SarcophagusBlock.FACING).getOpposite());
                check(level.getBlockState(other) == state.setValue(SarcophagusBlock.HEAD, !head), "Half a sarcophagus at " + layout.local(p) + where);
                if (state.is(ModBlocks.ANCIENT_SARCOPHAGUS.get()) && head) ancient.add(p.immutable());
                if (head && level.getBlockEntity(p) instanceof SarcophagusBlockEntity entity && entity.isInhabited()) inhabited++;
            }
            check(ancient.equals(List.of(layout.sarcophagus())), "Sarcophagi of the lich: " + ancient + where);
            check(inhabited > 0 && inhabited < 12, "Inhabited: " + inhabited + where);
            for (BlockPos p : layout.braziers()) check(level.getBlockState(p).is(ModBlocks.SOUL_BRAZIER.get()) && !level.getBlockState(p).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT), "Brazier: " + level.getBlockState(p));

            for (BlockPos p : chests) {
                String table = level.getBlockEntity(p).saveWithoutMetadata().getString("LootTable");
                table = table.substring(table.lastIndexOf('/') + 1);
                tables.merge(table, 1, Integer::sum);
                check(!level.getBlockState(p.above()).isRedstoneConductor(level, p.above()), "The chest at " + layout.local(p) + " cannot be opened" + where);
                if (Direction.Plane.HORIZONTAL.stream().map(p::relative).noneMatch(reached::contains)) hidden.add(layout.local(p));
            }
            check(hidden.equals(Set.of(new BlockPos(-15, -15, -29), new BlockPos(-46, -28, -25), new BlockPos(29, -43, 23))), "Secret rooms: " + hidden + where);
            check(tables.equals(Map.of("hall", 4, "archive", 4, "ossuary", 5, "treasure", 3)), "Chests: " + tables + where);

            for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m instanceof DarkCreature)) {
                creatures.merge(mob.getType().toShortString(), 1, Integer::sum);
                check(level.noCollision(mob), mob.getType().toShortString() + " is stuck at " + layout.local(mob.blockPosition()) + where);
                BlockPos ground = mob.blockPosition();
                while (!grounded(level, ground) && ground.getY() > area.minY) ground = ground.below();
                check(ground.getY() > area.minY + 5, mob.getType().toShortString() + " would fall out from " + layout.local(mob.blockPosition()) + where);
            }
            check(creatures.keySet().equals(Set.of("restless_soul", "crypt_knight", "grave_stalker", "bone_colossus")), "Creatures: " + creatures + where);

            // Down to the lord of the crypt and back, with nothing to open or mine
            check(TempleTests.near(reached, layout.sarcophagus()), "The last chamber cannot be reached" + where);
            BlockPos bottom = reached.stream().filter(p -> p.distManhattan(layout.sarcophagus()) <= 4).findFirst().orElseThrow();
            check(explore(level, parts, bottom).contains(start), "No way back from the last chamber" + where);
            check(CryptData.get(level).bySarcophagus(layout.sarcophagus()) != null, "The crypt was not written down" + where);
        } finally {
            demolish(level, layout, area);
        }
        helper.succeed();
    }

    // One at a time: they share the same place in the sky.
    @GameTest(template = ARENA, batch = "crypt1") public static void cryptCanBeExplored(GameTestHelper helper) { checkCrypt(helper, 12345, Rotation.NONE); }
    @GameTest(template = ARENA, batch = "crypt2") public static void cryptCanBeExploredAgain(GameTestHelper helper) { checkCrypt(helper, -987654321012L, Rotation.CLOCKWISE_90); }
    @GameTest(template = ARENA, batch = "crypt3") public static void cryptCanBeExploredOnceMore(GameTestHelper helper) { checkCrypt(helper, 77, Rotation.CLOCKWISE_180); }
    @GameTest(template = ARENA, batch = "crypt4") public static void cryptCanBeExploredALastTime(GameTestHelper helper) { checkCrypt(helper, 4242424242L, Rotation.COUNTERCLOCKWISE_90); }

    /** Asks the real generator, the way /locate does. */
    @GameTest(template = ARENA, batch = "crypt5", timeoutTicks = 400)
    public static void cryptFindsPlacesInTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CryptStructure.KEY);
        check(structure != null, "The structure is not registered");
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(AncientArcana.id("forgotten_crypts"));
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
                check(piece.getBoundingBox().minY() > -60, "Below the world: " + piece.getBoundingBox());
                BoundingBox box = piece.getBoundingBox();
                check(Math.abs(SectionDistance.of(box.minX(), chunk.x)) <= 8 && Math.abs(SectionDistance.of(box.maxX(), chunk.x)) <= 8
                        && Math.abs(SectionDistance.of(box.minZ(), chunk.z)) <= 8 && Math.abs(SectionDistance.of(box.maxZ(), chunk.z)) <= 8, "Farther than structures may reach: " + box);
            }
        }
        org.slf4j.LoggerFactory.getLogger(CryptTests.class).info("Forgotten Crypt: {} of {} candidate places are suitable", found, tried);
        check(found >= tried / 25, "Only " + found + " of " + tried + " places are suitable");
        helper.succeed();
    }

    private static Set<String> spawns(ServerLevel level, BlockPos pos) {
        var category = net.minecraft.world.entity.MobCategory.MONSTER;
        Set<String> found = new HashSet<>();
        net.minecraftforge.event.ForgeEventFactory.getPotentialSpawns(level, category, pos, level.getChunkSource().getGenerator().getMobsAt(level.getBiome(pos), level.structureManager(), category, pos))
                .unwrap().forEach(data -> found.add(data.type.toShortString()));
        return found;
    }

    /** As in the other dungeons they come by themselves, each one to its levels. */
    @GameTest(template = ARENA, batch = "crypt6", timeoutTicks = 200)
    public static void theDeadRiseInTheirLevels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryptLayout layout = new CryptLayout(helper.absolutePos(BlockPos.ZERO).atY(200), Rotation.NONE, 5);
        AABB area = build(level, layout, new ArrayList<>());
        level.getEntitiesOfClass(Mob.class, area).forEach(Entity::discard);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(CryptStructure.KEY);
        ChunkPos origin = new ChunkPos(layout.origin());
        var pieces = new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.copyOf(CryptPiece.all(layout)));
        level.getChunk(origin.x, origin.z).setStartForStructure(structure, new net.minecraft.world.level.levelgen.structure.StructureStart(structure, origin, 0, pieces));
        // One place of each level: beside some chest
        Map<BlockPos, Set<String>> expected = new HashMap<>();
        BlockPos hall = layout.at(-20, -15, -40), archive = layout.at(-22, -28, 13), ossuary = layout.at(44, -43, 17);
        expected.put(hall, Set.of("crypt_knight", "grave_stalker"));
        expected.put(archive, Set.of("crypt_knight", "restless_soul"));
        expected.put(ossuary, Set.of("crypt_knight", "grave_stalker", "bone_colossus"));
        expected.put(layout.sarcophagus().above(2), Set.of());
        expected.put(layout.entrance(), Set.of());
        helper.runAfterDelay(20, () -> {
        try {
            level.getEntitiesOfClass(Mob.class, area).forEach(Entity::discard); // those that already came
            expected.forEach((pos, types) -> {
                level.getChunkAt(pos).addReferenceForStructure(structure, origin.toLong());
                check(level.getBlockState(pos).isAir(), "Not empty: " + layout.local(pos));
                check(spawns(level, pos).equals(types), "At " + layout.local(pos) + ": " + spawns(level, pos));
            });
            for (EntityType<? extends Mob> type : List.of(ModEntities.CRYPT_KNIGHT.get(), ModEntities.GRAVE_STALKER.get()))
                check(net.minecraft.world.entity.SpawnPlacements.checkSpawnRules(type, level, net.minecraft.world.entity.MobSpawnType.NATURAL, hall, level.random), type + " cannot rise in its own level");
            for (int i = 0; i < com.ancientarcana.config.AAConfig.CRYPT_SPAWN_LIMIT.get(); i++) {
                Mob mob = ModEntities.CRYPT_KNIGHT.get().create(level);
                mob.moveTo(Vec3.atBottomCenterOf(hall));
                level.addFreshEntity(mob);
            }
            check(spawns(level, hall).isEmpty(), "They pile up");
        } finally {
            expected.keySet().forEach(pos -> level.getChunkAt(pos).setAllReferences(Map.of()));
            level.getChunk(origin.x, origin.z).setAllStarts(Map.of());
            demolish(level, layout, area);
        }
        helper.succeed();
        });
    }

    // ------------------------------------------------------------------ sarcophagi

    private static void place(ServerLevel level, SarcophagusBlock block, BlockPos head, Direction feet) {
        BlockState state = block.defaultBlockState().setValue(SarcophagusBlock.FACING, feet).setValue(SarcophagusBlock.HEAD, true);
        level.setBlock(head, state, 2 | 16);
        level.setBlock(head.relative(feet), state.setValue(SarcophagusBlock.HEAD, false), 3);
    }

    private static CryptData copy(CryptData data) { return CryptData.load(data.save(new CompoundTag())); }

    /** Somebody waits inside: a warning first, only once, and never when it is broken. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "ambush")
    public static void theDeadLeaveTheirSarcophagi(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos near = helper.absolutePos(new BlockPos(6, 2, 12)), far = helper.absolutePos(new BlockPos(20, 2, 12));
        for (BlockPos p : List.of(near, far)) {
            place(level, ModBlocks.FUNERARY_SARCOPHAGUS.get(), p, Direction.SOUTH);
            ((SarcophagusBlockEntity) level.getBlockEntity(p)).hide(ModEntities.GRAVE_STALKER.get());
        }
        var saved = level.getBlockEntity(far).saveWithoutMetadata();
        var loaded = new SarcophagusBlockEntity(far, level.getBlockState(far));
        loaded.load(saved);
        check(loaded.isInhabited(), "Who waits is not saved");
        Vec3 beside = helper.absoluteVec(new Vec3(4.5, 2, 12.5));
        player.teleportTo(beside.x, beside.y, beside.z);
        helper.onEachTick(player::doTick);
        java.util.function.Supplier<List<Mob>> stalkers = () -> level.getEntitiesOfClass(Mob.class, new AABB(near).inflate(30), m -> m.getType() == ModEntities.GRAVE_STALKER.get());
        helper.runAfterDelay(10, () -> check(stalkers.get().isEmpty(), "It came without a warning"));
        helper.runAfterDelay(60, () -> {
            check(stalkers.get().size() == 1, "Came out: " + stalkers.get());
            check(level.getBlockState(near).getValue(SarcophagusBlock.OPEN) && !((SarcophagusBlockEntity) level.getBlockEntity(near)).isInhabited(), "Not open: " + level.getBlockState(near));
            check(((SarcophagusBlockEntity) level.getBlockEntity(far)).isInhabited(), "A distant one opened");
            stalkers.get().forEach(Entity::discard);
        });
        helper.runAfterDelay(160, () -> {
            check(stalkers.get().isEmpty(), "It came out again");
            for (BlockPos p : List.of(near, far)) level.removeBlock(p, false);
            check(level.getBlockState(near.south()).isAir(), "Half of it is still there");
            finish(helper, player);
        });
    }

    private static List<AncientLich> bosses(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(AncientLich.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(60), Entity::isAlive);
    }

    /** It wakes once; dies; answers to offerings; and nothing is lost when it is broken. */
    @GameTest(template = ARENA, timeoutTicks = 1500, batch = "ancient_sarcophagus")
    public static void theAncientSarcophagus(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        ServerLevel level = helper.getLevel();
        BlockPos head = helper.absolutePos(new BlockPos(12, 2, 12));
        CryptLayout origin = new CryptLayout(BlockPos.ZERO, Rotation.NONE, 3);
        CryptLayout layout = new CryptLayout(head.subtract(origin.sarcophagus()), Rotation.NONE, 3);
        check(layout.sarcophagus().equals(head), "Wrong place: " + layout.sarcophagus());
        CryptData data = CryptData.get(level);
        var hit = new BlockHitResult(Vec3.atCenterOf(head), Direction.UP, head, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NECROTIC_OFFERING.get(), 5));
        Runnable use = () -> level.getBlockState(head).use(level, player, InteractionHand.MAIN_HAND, hit);
        place(level, ModBlocks.ANCIENT_SARCOPHAGUS.get(), head, Direction.SOUTH);
        use.run();
        check(player.getMainHandItem().getCount() == 5 && bosses(helper).isEmpty(), "One without a crypt answered");

        data.register(layout);
        check(data.refusal(level, head) == null, "Asleep and refusing: " + data.refusal(level, head));
        use.run();
        check(player.getMainHandItem().getCount() == 5, "The first awakening has a price");
        check(data.refusal(level, head) == CryptData.Refusal.RITUAL && !data.awaken(level, head), "It can wake twice");
        use.run();
        check(copy(data).refusal(level, head) == CryptData.Refusal.RITUAL, "The awakening is not saved");
        AncientLich[] first = new AncientLich[1];
        CompoundTag saved = new CompoundTag();
        helper.runAfterDelay(CryptData.AWAKENING_TICKS - 20, () -> check(bosses(helper).isEmpty(), "It came too soon"));
        int awake = CryptData.AWAKENING_TICKS + 20;
        helper.runAfterDelay(awake, () -> {
            check(bosses(helper).size() == 1, "First encounter: " + bosses(helper));
            first[0] = bosses(helper).get(0);
            first[0].saveWithoutId(saved);
            check(data.refusal(level, head) == CryptData.Refusal.BOSS_ALIVE && copy(data).refusal(level, head) == CryptData.Refusal.BOSS_ALIVE, "Awake, and " + data.refusal(level, head));
            use.run();
            check(player.getMainHandItem().getCount() == 5, "It took an offering with the lich alive");
            // Killed far away and without its sarcophagus
            level.removeBlock(head, false);
            first[0].setPos(first[0].getX() + 30, first[0].getY() + 5, first[0].getZ());
            first[0].hurt(player.damageSources().playerAttack(player), 100000);
            check(first[0].isDeadOrDying() && data.refusal(level, head) == CryptData.Refusal.RESTING, "Its death was not noticed: " + data.refusal(level, head));
            first[0].discard();
            place(level, ModBlocks.ANCIENT_SARCOPHAGUS.get(), head, Direction.SOUTH);
            data.sarcophagusPlaced(level, head);
            use.run();
            check(player.getMainHandItem().getCount() == 5, "It took an offering while it rests");
        });
        int rested = awake + CryptData.REST_TICKS + 10;
        helper.runAfterDelay(rested, () -> {
            check(bosses(helper).isEmpty(), "It came back by itself");
            use.run();
            use.run();
            check(player.getMainHandItem().getCount() == 4 && data.refusal(level, head) == CryptData.Refusal.RITUAL, "Offerings left: " + player.getMainHandItem().getCount());
            level.removeBlock(head, false);
            var back = level.getEntitiesOfClass(ItemEntity.class, new AABB(head).inflate(3), e -> e.getItem().is(ModItems.NECROTIC_OFFERING.get()));
            check(back.size() == 1 && data.refusal(level, head) == null, "The offering was lost: " + back + ", " + data.refusal(level, head));
            back.forEach(Entity::discard);
            place(level, ModBlocks.ANCIENT_SARCOPHAGUS.get(), head, Direction.SOUTH);
            data.sarcophagusPlaced(level, head);
            use.run();
            check(player.getMainHandItem().getCount() == 3, "The new one does not answer");
        });
        helper.runAfterDelay(rested + CryptData.RITUAL_TICKS + 20, () -> {
            check(bosses(helper).size() == 1 && bosses(helper).get(0).getHealth() == 400 && !bosses(helper).get(0).isUnbound(), "After the ritual: " + bosses(helper));
            use.run();
            check(player.getMainHandItem().getCount() == 3, "Two at once");
            bosses(helper).forEach(Entity::discard);
            data.forget(layout.origin());
            level.removeBlock(head, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(head).inflate(40)).forEach(Entity::discard);
            finish(helper, player);
        });
    }

    /** Whoever digs down to it and breaks it wakes the lich as well, once, and only that one. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "broken_sarcophagus")
    public static void breakingItWakesTheLich(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos head = helper.absolutePos(new BlockPos(12, 2, 12));
        CryptLayout layout = new CryptLayout(head.subtract(new CryptLayout(BlockPos.ZERO, Rotation.NONE, 3).sarcophagus()), Rotation.NONE, 3), far = new CryptLayout(new BlockPos(200000, 80, 200000), Rotation.CLOCKWISE_90, 4);
        CryptData data = CryptData.get(level);
        place(level, ModBlocks.ANCIENT_SARCOPHAGUS.get(), head, Direction.SOUTH);
        data.register(layout);
        data.register(far);
        level.destroyBlock(head.south(), true); // by its foot
        check(level.getBlockState(head).isAir(), "Half of it is still there");
        int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(head).inflate(4), e -> e.getItem().is(ModBlocks.ANCIENT_SARCOPHAGUS.get().asItem())).size();
        helper.runAfterDelay(CryptData.AWAKENING_TICKS + 40, () -> {
            check(dropped == 1, "Dropped " + dropped);
            check(bosses(helper).size() == 1 && data.refusal(level, head) == CryptData.Refusal.BOSS_ALIVE, "Woken: " + bosses(helper));
            check(data.refusal(level, far.sarcophagus()) == null, "Another crypt woke up");
            bosses(helper).forEach(Entity::discard);
            data.forget(layout.origin());
            data.forget(far.origin());
            level.getEntitiesOfClass(ItemEntity.class, new AABB(head).inflate(40)).forEach(Entity::discard);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ creatures

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "dark_creatures")
    public static void theDeadFight(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        List<Mob> mobs = List.of(helper.spawn(ModEntities.RESTLESS_SOUL.get(), 13, 3, 12), helper.spawn(ModEntities.CRYPT_KNIGHT.get(), 9, 2, 10),
                helper.spawn(ModEntities.GRAVE_STALKER.get(), 9, 2, 15), helper.spawn(ModEntities.BONE_COLOSSUS.get(), 13, 2, 9));
        double[][] stats = {{26, 0}, {46, 8}, {32, 3}, {85, 12}};
        for (int i = 0; i < 4; i++) {
            Mob mob = mobs.get(i);
            near(mob.getMaxHealth(), stats[i][0], mob + " health");
            near(mob.getAttributeValue(Attributes.ARMOR), stats[i][1], mob + " armor");
            check((mob.getMobType() == MobType.UNDEAD) == (i > 0), "Only the soul is not undead");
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
            check(hits.contains("ancientarcana.darkness") && hits.contains("mob"), "Kinds of damage: " + hits);
            mobs.forEach(Entity::discard);
            finish(helper, player);
        });
    }

    /** Every attack, one by one, on a target that stays. */
    @GameTest(template = ARENA, timeoutTicks = 1200, batch = "lich1")
    public static void theLichsAttacks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        AncientLich boss = helper.spawn(ModEntities.ANCIENT_LICH.get(), 13, 2, 12);
        near(boss.getMaxHealth(), 400, "health");
        check(boss.getMobType() == MobType.UNDEAD, "The lich is not undead");
        LivingEntity victim = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 10.5f, 2, 12.5f);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        Object[][] expected = {{AncientLich.Action.STRIKE, 9.0}, {AncientLich.Action.BARRAGE, 7 + 2 * 7 * 1.08}, {AncientLich.Action.GRASP, 14.0}, {AncientLich.Action.DRAIN, 24.0}, {AncientLich.Action.COLLAPSE, 20.0}};
        var sequence = helper.startSequence();
        helper.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            boss.pause();
            Vec3 at = helper.absoluteVec(new Vec3(13.5, 2, 12.5)), there = helper.absoluteVec(new Vec3(10.5, 2, 12.5));
            if (boss.action() == AncientLich.Action.NONE) boss.setPos(at.x, at.y, at.z);
            victim.setPos(there.x, there.y, there.z);
            victim.setDeltaMovement(Vec3.ZERO);
        });
        for (Object[] attack : expected) {
            AncientLich.Action action = (AncientLich.Action) attack[0];
            sequence.thenExecute(() -> {
                victim.removeAllEffects();
                victim.setHealth(1000);
                victim.invulnerableTime = 0;
                boss.setHealth(300);
                boss.begin(action);
            }).thenIdle(90).thenExecute(() -> {
                double lost = 1000 - victim.getHealth();
                check(Math.abs(lost - (double) attack[1]) < 0.1, action + " dealt " + lost);
                near(boss.getHealth(), action == AncientLich.Action.DRAIN ? 312 : 300, "the lich after " + action);
                if (action == AncientLich.Action.GRASP) check(victim.hasEffect(ModEffects.SOUL_FRAILTY.get()), "No Soul Frailty");
            });
        }
        sequence.thenExecute(() -> {
            victim.setHealth(1000);
            boss.setHealth(300);
            boss.begin(AncientLich.Action.DRAIN);
        }).thenIdle(25).thenExecute(() -> {
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().magic(), 60);
        }).thenIdle(65).thenExecute(() -> {
            check(boss.getHealth() < 245 && victim.getHealth() > 990, "The drain was not interrupted: " + boss.getHealth() + ", " + victim.getHealth());
            boss.setHealth(300);
            boss.begin(AncientLich.Action.WARD);
        }).thenIdle(15).thenExecute(() -> {
            check(boss.hasWard(), "No ward");
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().magic(), 100);
            near(boss.getHealth(), 235, "behind the ward");
            int left = boss.wardTicks();
            boss.crackWard();
            check(boss.wardTicks() == left - 10, "Life Drain does not wear it out");
        }).thenIdle(105).thenExecute(() -> {
            check(!boss.hasWard(), "The ward does not end");
            check(!boss.isUnbound(), "It changed too soon");
            for (Element element : Element.values()) {
                boss.invulnerableTime = 0;
                float before = boss.getHealth();
                boss.hurt(Targeting.damage(element, player, player), 1);
                check(boss.getHealth() < before, "Immune to " + element);
            }
            boss.begin(AncientLich.Action.RAISE);
        }).thenIdle(45).thenExecute(() -> {
            check(boss.servants().size() == 3, "Raised " + boss.servants().size());
            for (var id : boss.servants()) {
                Mob servant = (Mob) helper.getLevel().getEntity(id);
                check(servant instanceof DarkCreature dark && dark.isSpectral(), "Not spectral: " + servant);
                near(servant.getMaxHealth(), servant.getType() == ModEntities.CRYPT_KNIGHT.get() ? 27.6 : 15.6, "health of " + servant);
                servant.invulnerableTime = 0;
                check(!servant.isAlliedTo(victim), "Its servants spare the target");
            }
            boss.setHealth(150);
        }).thenIdle(5).thenExecute(() -> {
            check(boss.isUnbound() && boss.barName().getString().contains("Unbound"), "It did not change: " + boss.barName().getString());
            boss.begin(AncientLich.Action.RAISE);
        }).thenIdle(45).thenExecute(() -> {
            check(boss.servants().size() == AncientLich.MAX_SERVANTS, "Servants: " + boss.servants().size());
            boss.setHealth(390);
        }).thenIdle(3).thenExecute(() -> {
            check(boss.isUnbound(), "It went back to the first phase");
            List<Entity> servants = boss.servants().stream().map(id -> helper.getLevel().getEntity(id)).toList();
            boss.invulnerableTime = 0;
            boss.hurt(player.damageSources().playerAttack(player), 100000);
            check(boss.isDeadOrDying(), "It does not die");
            helper.runAfterDelay(25, () -> check(servants.stream().noneMatch(e -> e != null && e.isAlive()), "Its servants outlive it: " + servants));
        }).thenIdle(30).thenExecute(() -> {
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(14));
            check(drops.stream().filter(e -> e.getItem().is(ModItems.SOUL_CORE.get())).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Drops: " + drops);
            check(drops.stream().noneMatch(e -> e.getItem().is(ModItems.NECROTIC_FRAGMENT.get()) && e.getItem().getCount() > 4), "The servants left something");
            victim.discard();
            player.discard();
        }).thenSucceed();
    }

    /** Left to itself it keeps some distance and uses everything. */
    @GameTest(template = ARENA, timeoutTicks = 1900, batch = "lich2")
    public static void theLichFights(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);
        player.setHealth(2000);
        AncientLich boss = helper.spawn(ModEntities.ANCIENT_LICH.get(), 14, 2, 12);
        Set<AncientLich.Action> seen = new HashSet<>();
        int[] most = {0};
        helper.onEachTick(() -> {
            seen.add(boss.action());
            most[0] = Math.max(most[0], boss.servants().size());
            player.doTick();
            if (helper.getTick() % 100 == 0 && boss.isAlive()) {
                boss.invulnerableTime = 0;
                boss.hurt(player.damageSources().playerAttack(player), 15);
            }
            Vec3 middle = helper.absoluteVec(new Vec3(6, 2, 12));
            if (player.distanceToSqr(middle) > 81) player.teleportTo(middle.x, middle.y, middle.z);
        });
        helper.runAfterDelay(1800, () -> {
            check(boss.isAlive() && boss.getTarget() == player, "The boss lost interest");
            check(seen.containsAll(Set.of(AncientLich.Action.BARRAGE, AncientLich.Action.GRASP, AncientLich.Action.DRAIN, AncientLich.Action.RAISE, AncientLich.Action.COLLAPSE)), "It only used " + seen);
            check(most[0] > 0 && most[0] <= AncientLich.MAX_SERVANTS, "Servants at once: " + most[0]);
            check(player.getHealth() < 1850, "The fight was harmless: " + player.getHealth());
            org.slf4j.LoggerFactory.getLogger(CryptTests.class).info("Ancient Lich: {} damage in 1800 ticks on an unarmored target that hardly moves, health left {}, at most {} servants; it used {}", 2000 - player.getHealth(), boss.getHealth(), most[0], seen);
            boss.discard();
            helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(20), m -> m instanceof DarkCreature).forEach(Entity::discard);
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA)
    public static void soulFrailty(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob source = helper.spawnWithNoFreeWill(EntityType.HUSK, 9.5f, 2, 12.5f);
        for (int hits = 1; hits <= 5; hits++) {
            SoulFrailtyEffect.add(player, source);
            double more = 100 + 8 * Math.min(3, hits);
            near(net.minecraftforge.common.ForgeHooks.onLivingHurt(player, Targeting.damage(Element.DARKNESS, source, source), 100), more, "darkness after " + hits);
            near(net.minecraftforge.common.ForgeHooks.onLivingHurt(player, Targeting.damage(Element.FIRE, source, source), 100), 100, "fire after " + hits);
        }
        check(player.getEffect(ModEffects.SOUL_FRAILTY.get()).getDuration() == 360, "The duration is not renewed");
        player.curePotionEffects(new ItemStack(Items.MILK_BUCKET));
        check(!player.hasEffect(ModEffects.SOUL_FRAILTY.get()), "Milk does not remove it");
        SoulFrailtyEffect.add(player, source);
        master(player).setMana(1000);
        player.setXRot(90);
        check(cast(player, "purification") && !player.hasEffect(ModEffects.SOUL_FRAILTY.get()), "Purification does not remove it");
        finish(helper, player);
    }

    // ------------------------------------------------------------------ loot

    @GameTest(template = ARENA)
    public static void darkLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Item essence = ModItems.DARK_ESSENCE.get(), shard = ModItems.SOUL_SHARD.get(), bone = ModItems.CURSED_BONE.get(), fragment = ModItems.NECROTIC_FRAGMENT.get(), crystal = ModItems.SOUL_CRYSTAL.get();
        chance(level, "entities/restless_soul", essence, 0.6, 1, 2);
        chance(level, "entities/crypt_knight", essence, 1, 1, 3);
        chance(level, "entities/grave_stalker", essence, 0.75, 1, 2);
        chance(level, "entities/bone_colossus", crystal, 0.08, 1, 1);
        chance(level, "entities/ancient_lich", ModItems.SOUL_CORE.get(), 1, 1, 1);
        chance(level, "entities/ancient_lich", essence, 1, 8, 16);
        chance(level, "entities/ancient_lich", bone, 1, 3, 6);
        String chests = "chests/forgotten_crypt/";
        for (String part : List.of("hall", "archive", "ossuary")) {
            chance(level, chests + part, essence, 1, 2, 5);
            chance(level, chests + part, crystal, 0, 0, 0);
        }
        chance(level, chests + "hall", Items.BONE, 0.7, 3, 8);
        chance(level, chests + "treasure", essence, 1, 5, 10);
        chance(level, chests + "treasure", fragment, 1, 2, 4);
        chance(level, chests + "treasure", shard, 0.8, 2, 4);
        chance(level, chests + "treasure", bone, 0.8, 2, 4);
        for (String table : List.of("hall", "archive", "ossuary", "treasure")) {
            chance(level, chests + table, ModItems.SOUL_CORE.get(), 0, 0, 0);
            chance(level, chests + table, ModItems.SOULREAPER.get(), 0, 0, 0);
        }
        helper.succeed();
    }
}
